import { GoogleGenAI } from "@google/genai";
import "dotenv/config";
import express from "express";
import dns from "node:dns/promises";
import fs from "node:fs";
import net from "node:net";
import path from "node:path";
import { createServer as createViteServer } from "vite";

const PORT = Number(process.env.PORT) || 3000;
const app = express();
app.use(express.json({ limit: "1mb" }));

const ANDROID_FILES_ALLOWLIST = [
  "settings.gradle.kts",
  "build.gradle.kts",
  "gradle/libs.versions.toml",
  "app/build.gradle.kts",
  "app/src/main/AndroidManifest.xml",
  ".github/workflows/build-apk.yml",
  "app/src/main/java/com/karyaflow/ai/MainActivity.kt",
  "app/src/main/java/com/karyaflow/ai/KaryaFlowApplication.kt",
  "app/src/main/java/com/karyaflow/ai/domain/model/WorkflowModels.kt",
  "app/src/main/java/com/karyaflow/ai/data/local/entity/Entities.kt",
  "app/src/main/java/com/karyaflow/ai/data/local/dao/Daos.kt",
  "app/src/main/java/com/karyaflow/ai/data/local/KaryaFlowDatabase.kt",
  "app/src/main/java/com/karyaflow/ai/data/local/PreferencesStore.kt",
  "app/src/main/java/com/karyaflow/ai/data/local/JsonMapper.kt",
  "app/src/main/java/com/karyaflow/ai/data/remote/GeminiService.kt",
  "app/src/main/java/com/karyaflow/ai/data/repository/KaryaFlowRepository.kt",
  "app/src/main/java/com/karyaflow/ai/schedule/DailyScheduleManager.kt",
  "app/src/main/java/com/karyaflow/ai/schedule/DailyScheduleReceiver.kt",
  "app/src/main/java/com/karyaflow/ai/schedule/ScheduleUploadWorker.kt",
  "app/src/main/java/com/karyaflow/ai/schedule/BootCompletedReceiver.kt",
  "app/src/main/java/com/karyaflow/ai/util/VideoProductionManager.kt",
  "app/src/main/java/com/karyaflow/ai/ui/theme/Theme.kt",
  "app/src/main/java/com/karyaflow/ai/ui/KaryaFlowViewModel.kt",
  "app/src/main/java/com/karyaflow/ai/ui/KaryaFlowDashboardScreen.kt",
  "app/src/main/java/com/karyaflow/ai/ui/components/WorkspaceBottomPanel.kt",
  "app/src/main/java/com/karyaflow/ai/ui/components/MetaAiWebViewPanel.kt",
  "app/src/main/java/com/karyaflow/ai/ui/components/ExoVideoPlayer.kt"
];

function getGeminiClient(): GoogleGenAI | null {
  const apiKey = process.env.GEMINI_API_KEY?.trim();
  if (!apiKey || apiKey === "MY_GEMINI_API_KEY") return null;
  return new GoogleGenAI({
    apiKey,
    httpOptions: {
      headers: {
        "User-Agent": "aistudio-build",
      },
    },
  });
}

app.get("/api/android-files", (_req, res) => {
  const rootDir = process.cwd();
  const files = ANDROID_FILES_ALLOWLIST.map((relPath) => {
    const resolved = path.resolve(rootDir, relPath);
    if (!resolved.startsWith(rootDir + path.sep)) {
      return null;
    }
    if (!fs.existsSync(resolved)) {
      return null;
    }
    return {
      path: relPath,
      content: fs.readFileSync(resolved, "utf-8"),
    };
  }).filter(Boolean);

  res.json({ files });
});

const PHOTOREALISTIC_KEYWORDS =
  "Photorealistic raw candid footage, real Indonesian person, natural skin texture with pores, shot on 35mm lens, natural lighting, slight handheld camera movement, 4k realistic video, no 3D render, no cartoon, no CGI";

const DEFAULT_MASTER_VISUAL_ANCHOR =
  "Indonesian young person in early 20s, short textured black hair, wearing a clean navy blue crewneck t-shirt and dark grey chinos, seated in a warm sunlit modern minimalist Indonesian workspace with light wooden desk and indoor green plant, natural warm daylight from side window, 35mm lens, candid angle";

function ensurePhotorealisticPrompt(prompt: string): string {
  const cleaned = prompt.trim();
  if (cleaned.toLowerCase().includes("photorealistic raw candid footage")) {
    return cleaned;
  }
  const base = cleaned.endsWith(",") ? cleaned.slice(0, -1).trim() : cleaned;
  return `${base}, ${PHOTOREALISTIC_KEYWORDS}`;
}

function buildConsistentVisualPrompt(
  rawPrompt: string,
  masterVisualAnchor = DEFAULT_MASTER_VISUAL_ANCHOR,
  sceneIndex = 1
): string {
  const anchor = (masterVisualAnchor || DEFAULT_MASTER_VISUAL_ANCHOR).trim().replace(/\.$/, "");
  let base = rawPrompt.trim();
  base = base.replace(/^Vertical 9:16 aspect ratio,?\s*/i, "");
  base = base.replace(/,?\s*Photorealistic raw candid footage.*$/i, "").trim();
  base = base.replace(/^Master Visual Anchor:?\s*[^.]+\.\s*/i, "").trim();
  base = base.replace(/^Continuing smoothly from previous scene[^:]*:\s*/i, "").trim();

  const transition =
    sceneIndex > 1
      ? `Continuing smoothly from Scene ${sceneIndex - 1} end position with exact same character, identical outfit, same room, and consistent lighting angle: `
      : "Scene 1 Hook setup: ";

  return `Vertical 9:16 aspect ratio, Master Visual Anchor: ${anchor}. ${transition}${base}, ${PHOTOREALISTIC_KEYWORDS}`;
}

app.post("/api/studio/generate", async (req, res) => {
  const ai = getGeminiClient();
  if (!ai) {
    res.status(503).json({
      error: "GEMINI_API_KEY belum dikonfigurasi. Gunakan Mode Demo atau atur GEMINI_API_KEY di Settings > Secrets.",
    });
    return;
  }

  const {
    action,
    niche,
    contentGoal,
    salesBrief,
    insightContext,
    idea,
    revisionNote,
    script,
    referenceSummary,
  } = req.body ?? {};
  const safeNiche = typeof niche === "string" && niche.trim() ? niche.trim() : "Teknologi & HP";
  const isSales = contentGoal === "sales_affiliate";
  const hasModelPhoto = Boolean(referenceSummary?.hasModelPhoto);
  const productPhotoCount = isSales && typeof referenceSummary?.productPhotoCount === "number"
    ? Math.max(0, Math.min(3, referenceSummary.productPhotoCount))
    : 0;
  const productName = typeof salesBrief?.productName === "string" && salesBrief.productName.trim()
    ? salesBrief.productName.trim()
    : `Produk Unggulan (${safeNiche})`;
  const benefitPromo = typeof salesBrief?.mainBenefitPromo === "string" && salesBrief.mainBenefitPromo.trim()
    ? salesBrief.mainBenefitPromo.trim()
    : "Promo spesial & bergaransi";
  const targetProblem = typeof salesBrief?.targetProblem === "string" && salesBrief.targetProblem.trim()
    ? salesBrief.targetProblem.trim()
    : `Masalah harian calon pembeli di niche ${safeNiche}`;

  let prompt = "";
  if (action === "ideas") {
    const modeDirective = isSales
      ? `MODE: KONTEN JUALAN (PRODUK & AFFILIATE).
Produk/Jasa: "${productName}" | Keunggulan/Promo: "${benefitPromo}" | Target/Masalah: "${targetProblem}".
Fokus hasilkan 5 sudut pandang jualan soft-selling & hard-selling:
1. Problem-Agitate-Solve
2. Review Jujur
3. Sebelum vs Sesudah
4. Unboxing / Demo Hasil
5. Promo Terbatas`
      : `MODE: KONTEN BIASA (EDUKASI & VIRAL).
Fokus menghasilkan 5 ide yang memancing rasa penasaran tinggi, share, save, dan komentar aktif.`;

    prompt = `Kamu adalah Kepala Strategi Konten AI di KARYAFLOW AI.
Buat tepat 5 ide video pendek vertikal (TikTok / Reels / Shorts) berbahasa Indonesia untuk niche: "${safeNiche}".
${modeDirective}
Konteks analisa sebelumnya: ${typeof insightContext === "string" && insightContext ? insightContext : "Belum ada data sebelumnya."}
Balas HANYA dalam JSON array of objects:
[{"id":"idea_1","title":"Judul singkat","hookAngle":"Hook 3 detik pertama","angleTag":"Problem-Agitate-Solve / Edukasi"}]`;
  } else if (action === "script") {
    const modelDirective = hasModelPhoto
      ? `Pada Scene 1, 2, dan 6, WAJIB sertakan di visualPrompt: "Keep the exact same face, hairstyle, skin tone, and character identity matching the attached Model reference photo".`
      : `Gunakan deskripsi manusia Indonesia nyata yang natural & fotorealistik pada Scene 1, 2, dan 6.`;
    const productDirective =
      isSales && productPhotoCount > 0
        ? `Pada Scene 3, 4, 5, dan 6, WAJIB sertakan di visualPrompt: "Keep the exact shape, color, texture, label, and packaging 100% identical to the attached real Product reference photo(s) without distortion".`
        : "";

    const formulaDirective = isSales
      ? `MODE: KONTEN JUALAN (PRODUK & AFFILIATE).
Produk: "${productName}" | Keunggulan/Promo: "${benefitPromo}" | Masalah: "${targetProblem}".
WAJIB gunakan formula copywriting jualan TEPAT 30 DETIK (6 Scene × 5 detik):
- Scene 1 (00:00 - 00:05) Hook: Sentuh langsung masalah "${targetProblem}".
- Scene 2 (00:05 - 00:10) Masalah & Solusi: Perkenalkan "${productName}".
- Scene 3 (00:10 - 00:15) Demonstrasi Produk: Tunjukkan aksi/fitur nyata "${productName}".
- Scene 4 (00:15 - 00:20) Bukti Nyata: Highlight keunggulan "${benefitPromo}".
- Scene 5 (00:20 - 00:25) Hasil Harian: Nyaman dipakai sehari-hari.
- Scene 6 (00:25 - 00:30) CTA: "Klik Keranjang Kuning sekarang atau chat WA di bio mumpung promo masih aktif!".`
      : `MODE: KONTEN BIASA (EDUKASI & VIRAL).
WAJIB gunakan formula TEPAT 30 DETIK (6 Scene × 5 detik):
- Scene 1 (00:00 - 00:05) Hook: Kalimat pembuka memancing rasa penasaran.
- Scene 2 (00:05 - 00:10) Masalah Umum: Kebiasaan keliru di "${safeNiche}".
- Scene 3 (00:10 - 00:15) Langkah 1: Penjelasan praktis pertama.
- Scene 4 (00:15 - 00:20) Langkah 2: Detail teknik/fakta penting.
- Scene 5 (00:20 - 00:25) Hasil Nyata: Dampak positif harian.
- Scene 6 (00:25 - 00:30) CTA: Ajakan Follow, Simpan, dan Komentar.`;

    prompt = `Kamu adalah Penulis Naskah, Sutradara Visual, + Editor Self-Critique AI untuk video pendek TEPAT 30 DETIK (6 Scene × 5 detik, rasio 9:16).
Niche: "${safeNiche}"
Judul: "${idea?.title ?? ""}"
Hook: "${idea?.hookAngle ?? ""}"
${formulaDirective}
${modelDirective}
${productDirective}
Catatan revisi: ${revisionNote ? revisionNote : "Tidak ada."}

KONSISTENSI VISUAL MASTER ANCHOR (WAJIB):
1. Tentukan satu "masterVisualAnchor" di awal: deskripsikan secara spesifik satu karakter utama (usia, gaya rambut, pakaian warna/jenis tertentu) dan ruangan/lokasi kerja/rumah minimalis Indonesia yang SAMA PERSIS untuk Scene 1 sampai 6 dalam Bahasa Inggris.
2. Suntikkan deskripsi Master Visual Anchor tersebut ke setiap "visualPrompt" Scene 1..6 dengan instruksi transisi aksi berlanjut yang konsisten tanpa mengubah wajah, pakaian, atau ruangan.

ATURAN WAJIB SETIAP SCENE (1..6):
1. Wajib hasilkan TEPAT 6 objek dalam array "scenes".
2. "timeWindow": wajib tepat "00:00 - 00:05", "00:05 - 00:10", "00:10 - 00:15", "00:15 - 00:20", "00:20 - 00:25", "00:25 - 00:30".
3. "voiceOverLine": WAJIB dialog / narasi Voice Over Bahasa Indonesia siap diucapkan pengisi suara (MINIMAL 10–15 kata per scene, DILARANG KOSONG atau hanya deskripsi aksi).
4. "visualPrompt": WAJIB prompt sinematik Bahasa Inggris rasio 9:16 bergaya B-Roll (NO talking head, NO lip-sync) dimulai dengan "Vertical 9:16 aspect ratio" + "${PHOTOREALISTIC_KEYWORDS}".

Balas HANYA dalam JSON object valid:
{"masterVisualAnchor":"Indonesian young person in early 20s, short textured black hair, wearing navy blue crewneck t-shirt...","hook":"...","body":"...","cta":"...","selfCritiqueNote":"...","estimatedSeconds":30,"scenes":[{"sceneIndex":1,"timeWindow":"00:00 - 00:05","roleLabel":"Hook","voiceOverLine":"Dialog VO Bahasa Indonesia minimal 10-15 kata...","visualPrompt":"Vertical 9:16 aspect ratio, Master Visual Anchor: ... Scene 1 Hook setup: ..., ${PHOTOREALISTIC_KEYWORDS}"}]}`;
  } else if (action === "production") {
    if (Array.isArray(script?.scenes) && script.scenes.length === 6) {
      const defaultTimes = [
        "00:00 - 00:05",
        "00:05 - 00:10",
        "00:10 - 00:15",
        "00:15 - 00:20",
        "00:20 - 00:25",
        "00:25 - 00:30",
      ];
      const defaultRoles = ["Hook", "Masalah & Solusi", "Demonstrasi", "Bukti Nyata", "Hasil Harian", "CTA"];
      const hasProduct = isSales && productPhotoCount > 0;
      const anchor =
        typeof script?.masterVisualAnchor === "string" && script.masterVisualAnchor.trim()
          ? script.masterVisualAnchor.trim()
          : DEFAULT_MASTER_VISUAL_ANCHOR;

      const resolveRefTypeForScene = (sceneIndex: number) => {
        if (isSales) {
          if (hasModelPhoto && hasProduct) return "MODEL_AND_PRODUCT";
          if (hasModelPhoto) return "MODEL";
          if (hasProduct) return "PRODUCT";
          return "";
        }
        return sceneIndex === 1 ? (hasModelPhoto ? "MODEL" : "") : "CONTINUITY_FRAME";
      };

      const preserved = script.scenes.map((item: Record<string, unknown>, idx: number) => {
        const sceneIndex = idx + 1;
        return {
          ...item,
          sceneIndex,
          timeWindow:
            typeof item?.timeWindow === "string" && item.timeWindow.trim()
              ? item.timeWindow.trim()
              : defaultTimes[idx],
          durationSec: 5,
          roleLabel:
            typeof item?.roleLabel === "string" && item.roleLabel.trim()
              ? item.roleLabel.trim()
              : defaultRoles[idx],
          referenceType: resolveRefTypeForScene(sceneIndex),
          visualPrompt: buildConsistentVisualPrompt(String(item?.visualPrompt ?? ""), anchor, sceneIndex),
        };
      });
      res.json({ data: preserved });
      return;
    }

    const modelDirective = hasModelPhoto
      ? `REFERENSI FOTO MODEL DIUNGGAH:
- Pada Scene 1, Scene 2 (Hook), dan Scene 6 (CTA), WAJIB sertakan instruksi Bahasa Inggris: "Keep the exact same face, hairstyle, skin tone, and character identity matching the attached Model reference photo" agar wajah karakter konsisten 100%.`
      : `TIDAK ADA FOTO MODEL DIUNGGAH:
- Gunakan deskripsi manusia Indonesia nyata yang natural & fotorealistik pada Scene 1, 2, dan 6.`;

    const productDirective =
      isSales && productPhotoCount > 0
        ? `REFERENSI FOTO PRODUK ASLI DIUNGGAH (${productPhotoCount} foto):
- Pada Scene 3, Scene 4, Scene 5, dan Scene 6, WAJIB sertakan instruksi Bahasa Inggris: "Keep the exact shape, color, texture, label, and packaging 100% identical to the attached real Product reference photo(s) without distortion".`
        : "";

    const visualDirective = isSales
      ? `MODE: KONTEN JUALAN (PRODUK & AFFILIATE) — WAJIB 6 SCENE × 5 DETIK = 30 DETIK UTUH.
- Scene 1 (00:00 - 00:05 · Hook): orang mengalami masalah "${targetProblem}" dengan ekspresi kaget/kesal melihat HP.
- Scene 2 (00:05 - 00:10 · Masalah & Solusi): karakter melihat dan memegang produk "${productName}".
- Scene 3 (00:10 - 00:15 · Demonstrasi Produk): close-up produk "${productName}" menonjolkan keunggulan "${benefitPromo}".
- Scene 4 (00:15 - 00:20 · Bukti Nyata): perbandingan nyata sebelum vs sesudah memakai "${productName}".
- Scene 5 (00:20 - 00:25 · Hasil Harian): produk "${productName}" digunakan dalam aktivitas sehari-hari yang nyaman.
- Scene 6 (00:25 - 00:30 · CTA): karakter yang sama tersenyum puas dan meyakinkan sambil memegang produk (tanpa bicara ke kamera).`
      : `MODE: KONTEN BIASA (EDUKASI & VIRAL) — WAJIB 6 SCENE × 5 DETIK = 30 DETIK UTUH.
- Scene 1 (00:00 - 00:05 · Hook): ekspresi kaget/penasaran melihat layar HP terkait "${safeNiche}".
- Scene 2 (00:05 - 00:10 · Masalah Umum): karakter yang sama memperhatikan kondisi masalah di "${safeNiche}".
- Scene 3 (00:10 - 00:15 · Langkah 1): langkah praktis pertama dalam aktivitas nyata.
- Scene 4 (00:15 - 00:20 · Langkah 2): close-up detail proses/bukti nyata di dunia asli.
- Scene 5 (00:20 - 00:25 · Hasil Nyata): hasil perubahan positif yang terlihat jelas.
- Scene 6 (00:25 - 00:30 · CTA): karakter yang sama tersenyum puas dan meyakinkan sambil memegang HP/catatan (tanpa bicara ke kamera).`;

    prompt = `Buat TEPAT 6 adegan video vertikal 9:16 (masing-masing 5 detik, total 30 detik utuh tanpa slow-motion/looping) untuk Meta AI berdasarkan naskah ini.
Niche: "${safeNiche}", Judul: "${idea?.title ?? ""}", Hook: "${script?.hook ?? ""}", Body: "${script?.body ?? ""}", CTA: "${script?.cta ?? ""}".
${visualDirective}
${modelDirective}
${productDirective}

ATURAN WAJIB VISUAL PROMPT:
1. JUMLAH & DURASI: Wajib tepat 6 scene (sceneIndex 1..6), masing-masing durationSec = 5.
2. HINDARI LIP-SYNC KAKU (GAYA B-ROLL CINEMATIC): Audio memakai Voice Over TTS terpisah 30 detik, jadi karakter DILARANG berbicara langsung menghadap kamera (no talking head, no lip-sync). Arahkan karakter melakukan aksi nyata natural sesuai naskah.
3. DIALOG VO WAJIB LENGKAP: Setiap "voiceOverLine" wajib minimal 10–15 kata Bahasa Indonesia siap diucapkan pengisi suara.
4. KATA KUNCI WAJIB: Setiap "visualPrompt" dalam Bahasa Inggris WAJIB dimulai dengan "Vertical 9:16 aspect ratio" dan WAJIB menyertakan persis kata kunci ini: "${PHOTOREALISTIC_KEYWORDS}".

Balas HANYA dalam JSON array (TEPAT 6 item):
[{"sceneIndex":1,"timeWindow":"00:00 - 00:05","roleLabel":"Hook","visualPrompt":"Vertical 9:16 aspect ratio, ..., ${PHOTOREALISTIC_KEYWORDS}","voiceOverLine":"Kalimat ucapan VO 5 detik Bahasa Indonesia minimal 10-15 kata...","durationSec":5}]`;
  } else if (action === "captions") {
    const captionDirective = isSales
      ? `MODE: KONTEN JUALAN (PRODUK & AFFILIATE).
Buat TEPAT 1 caption jualan terbaik lintas platform (Facebook Reels, TikTok, YouTube Shorts) untuk "${productName}" lengkap dengan poin manfaat ("${benefitPromo}"), ajakan beli urgency, dan hashtag jualan/affiliate.`
      : `MODE: KONTEN BIASA (EDUKASI & VIRAL).
Buat TEPAT 1 caption terbaik paling memancing klik, diskusi, share, dan komentar untuk Facebook Reels, TikTok, dan YouTube Shorts + hashtag relevan.`;

    prompt = `${captionDirective}
Niche: "${safeNiche}", Judul: "${idea?.title ?? ""}", CTA: "${script?.cta ?? ""}".
Balas HANYA dalam JSON array (TEPAT 1 item terbaik):
[{"label":"Caption Terbaik Otomatis","caption":"...","hashtags":"#..."}]`;
  } else {
    res.status(400).json({ error: "Action tidak dikenali." });
    return;
  }

  try {
    const response = await ai.models.generateContent({
      model: "gemini-4-hydrogen",
      contents: prompt,
      config: {
        responseMimeType: "application/json",
      },
    });
    const text = (response.text ?? "").trim();
    const parsed = JSON.parse(text);
    const defaultTimes = [
      "00:00 - 00:05",
      "00:05 - 00:10",
      "00:10 - 00:15",
      "00:15 - 00:20",
      "00:20 - 00:25",
      "00:25 - 00:30",
    ];
    const defaultRoles = ["Hook", "Masalah & Solusi", "Demonstrasi", "Bukti Nyata", "Hasil Harian", "CTA"];
    const resolveRefType = (sceneIndex: number): "MODEL" | "PRODUCT" | "MODEL_AND_PRODUCT" | "CONTINUITY_FRAME" | "" => {
      const hasProduct = isSales && productPhotoCount > 0;
      if (isSales) {
        if (hasModelPhoto && hasProduct) return "MODEL_AND_PRODUCT";
        if (hasModelPhoto) return "MODEL";
        if (hasProduct) return "PRODUCT";
        return "";
      }
      return sceneIndex === 1 ? (hasModelPhoto ? "MODEL" : "") : "CONTINUITY_FRAME";
    };

    let normalized = parsed;
    if (action === "script" && parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
      const anchor =
        typeof parsed.masterVisualAnchor === "string" && parsed.masterVisualAnchor.trim()
          ? parsed.masterVisualAnchor.trim()
          : DEFAULT_MASTER_VISUAL_ANCHOR;
      const rawScenes = Array.isArray(parsed.scenes) ? parsed.scenes.slice(0, 6) : [];
      const normalizedScenes = rawScenes.map((item: Record<string, unknown>, idx: number) => {
        const sceneIndex = idx + 1;
        return {
          sceneIndex,
          timeWindow:
            typeof item?.timeWindow === "string" && item.timeWindow.trim()
              ? item.timeWindow.trim()
              : defaultTimes[idx],
          roleLabel:
            typeof item?.roleLabel === "string" && item.roleLabel.trim()
              ? item.roleLabel.trim()
              : defaultRoles[idx],
          voiceOverLine: String(item?.voiceOverLine ?? "").trim(),
          visualPrompt: buildConsistentVisualPrompt(String(item?.visualPrompt ?? ""), anchor, sceneIndex),
          durationSec: 5,
          referenceType: resolveRefType(sceneIndex),
        };
      });
      normalized = {
        ...parsed,
        masterVisualAnchor: anchor,
        hook:
          typeof parsed.hook === "string" && parsed.hook.trim()
            ? parsed.hook.trim()
            : normalizedScenes[0]?.voiceOverLine ?? "",
        body:
          typeof parsed.body === "string" && parsed.body.trim()
            ? parsed.body.trim()
            : normalizedScenes.slice(1, 5).map((s: { voiceOverLine: string }) => s.voiceOverLine).join(" "),
        cta:
          typeof parsed.cta === "string" && parsed.cta.trim()
            ? parsed.cta.trim()
            : normalizedScenes[normalizedScenes.length - 1]?.voiceOverLine ?? "",
        estimatedSeconds: 30,
        scenes: normalizedScenes,
      };
    } else if (action === "production" && Array.isArray(parsed)) {
      const anchor =
        typeof script?.masterVisualAnchor === "string" && script.masterVisualAnchor.trim()
          ? script.masterVisualAnchor.trim()
          : DEFAULT_MASTER_VISUAL_ANCHOR;
      normalized = parsed.slice(0, 6).map((item, idx) => {
        const sceneIndex = idx + 1;
        return {
          ...item,
          sceneIndex,
          timeWindow:
            typeof item?.timeWindow === "string" && item.timeWindow.trim()
              ? item.timeWindow.trim()
              : defaultTimes[idx],
          durationSec: 5,
          roleLabel:
            typeof item?.roleLabel === "string" && item.roleLabel.trim()
              ? item.roleLabel.trim()
              : defaultRoles[idx],
          referenceType: resolveRefType(sceneIndex),
          visualPrompt: buildConsistentVisualPrompt(String(item?.visualPrompt ?? ""), anchor, sceneIndex),
        };
      });
    } else if (action === "captions" && Array.isArray(parsed)) {
      normalized = parsed.slice(0, 1).map((item) => ({
        ...item,
        label: "Caption Terbaik Otomatis",
      }));
    }
    res.json({ data: normalized });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memanggil Gemini API.";
    res.status(500).json({ error: message });
  }
});

function isPrivateOrBlockedIp(ip: string): boolean {
  if (net.isIPv4(ip)) {
    const parts = ip.split(".").map((n) => Number(n));
    if (parts.length !== 4 || parts.some((n) => Number.isNaN(n))) return true;
    const [a, b] = parts;
    if (a === 0 || a === 10 || a === 127) return true;
    if (a === 169 && b === 254) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 100 && b >= 64 && b <= 127) return true;
    if (a >= 224) return true;
    return false;
  }
  const normalized = ip.toLowerCase();
  if (normalized === "::1" || normalized === "::") return true;
  if (normalized.startsWith("fc") || normalized.startsWith("fd")) return true;
  if (normalized.startsWith("fe80")) return true;
  if (normalized.startsWith("::ffff:")) {
    return isPrivateOrBlockedIp(normalized.slice(7));
  }
  return false;
}

async function validatePublicHttpsWebhook(rawUrl: string): Promise<URL> {
  let parsed: URL;
  try {
    parsed = new URL(rawUrl);
  } catch {
    throw new Error("Format Webhook URL tidak valid.");
  }
  if (parsed.protocol !== "https:") {
    throw new Error("Webhook URL wajib menggunakan HTTPS (https://...).");
  }
  const hostname = parsed.hostname.toLowerCase();
  if (
    !hostname ||
    hostname === "localhost" ||
    hostname.endsWith(".local") ||
    hostname.endsWith(".internal")
  ) {
    throw new Error("Host webhook lokal/internal tidak diizinkan.");
  }
  if (net.isIP(hostname) && isPrivateOrBlockedIp(hostname)) {
    throw new Error("Alamat IP privat/loopback tidak diizinkan untuk webhook.");
  }
  const resolved = await dns.lookup(hostname, { all: true });
  if (!resolved.length || resolved.some((entry) => isPrivateOrBlockedIp(entry.address))) {
    throw new Error("Tujuan webhook mengarah ke alamat jaringan privat yang tidak diizinkan.");
  }
  return parsed;
}

app.post("/api/webhook/dispatch", async (req, res) => {
  const { webhookUrl, payload } = req.body ?? {};
  if (typeof webhookUrl !== "string" || !webhookUrl.trim()) {
    res.status(400).json({ error: "Webhook URL kosong." });
    return;
  }
  try {
    const safeUrl = await validatePublicHttpsWebhook(webhookUrl.trim());
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 12000);
    try {
      const upstream = await fetch(safeUrl.toString(), {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload ?? {}),
        redirect: "error",
        signal: controller.signal,
      });
      res.json({
        ok: upstream.ok,
        status: upstream.status,
      });
    } finally {
      clearTimeout(timer);
    }
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal mengirim webhook.";
    res.status(400).json({ error: message });
  }
});

async function start() {
  if (process.env.NODE_ENV !== "production") {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: "spa",
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(process.cwd(), "dist");
    app.use(express.static(distDir));
    app.get("/{*path}", (_req, res) => {
      res.sendFile(path.join(distDir, "index.html"));
    });
  }

  app.listen(PORT, "0.0.0.0", () => {
    console.log(`KARYAFLOW AI server listening on http://0.0.0.0:${PORT}`);
  });
}

start();
