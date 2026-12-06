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

function ensurePhotorealisticPrompt(prompt: string): string {
  const cleaned = prompt.trim();
  if (cleaned.toLowerCase().includes("photorealistic raw candid footage")) {
    return cleaned;
  }
  const base = cleaned.endsWith(",") ? cleaned.slice(0, -1).trim() : cleaned;
  return `${base}, ${PHOTOREALISTIC_KEYWORDS}`;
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
    const formulaDirective = isSales
      ? `MODE: KONTEN JUALAN (PRODUK & AFFILIATE).
Produk: "${productName}" | Keunggulan/Promo: "${benefitPromo}" | Masalah: "${targetProblem}".
WAJIB gunakan formula copywriting jualan berdurasi tepat 30 detik (6 Scene × 5 detik):
- Scene 1 Hook Masalah (0-5 dtk)
- Scene 2-5 Isi/Demonstrasi Produk (5-25 dtk)
- Scene 6 CTA Keras (25-30 dtk): "Klik Keranjang Kuning / Hubungi WA Sekarang".`
      : `MODE: KONTEN BIASA (EDUKASI & VIRAL).
WAJIB gunakan formula berdurasi tepat 30 detik (6 Scene × 5 detik):
- Scene 1 Hook (0-5 dtk)
- Scene 2-5 Isi/Demonstrasi (5-25 dtk)
- Scene 6 CTA Follow & Komentar (25-30 dtk).`;

    prompt = `Kamu adalah Penulis Naskah + Editor Self-Critique AI untuk video pendek TEPAT 30 DETIK (6 Scene × 5 detik, rasio 9:16).
Niche: "${safeNiche}"
Judul: "${idea?.title ?? ""}"
Hook: "${idea?.hookAngle ?? ""}"
${formulaDirective}
Catatan revisi: ${revisionNote ? revisionNote : "Tidak ada."}
Balas HANYA dalam JSON object:
{"hook":"...","body":"...","cta":"...","selfCritiqueNote":"...","estimatedSeconds":30}`;
  } else if (action === "production") {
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
- Scene 1 (Hook 0-5d): orang mengalami masalah "${targetProblem}" dengan ekspresi kaget/kesal melihat HP.
- Scene 2 (Isi/Demo 1 · 5-10d): karakter melihat dan memegang produk "${productName}".
- Scene 3 (Isi/Demo 2 · 10-15d): close-up produk "${productName}" menonjolkan keunggulan "${benefitPromo}".
- Scene 4 (Isi/Demo 3 · 15-20d): perbandingan nyata sebelum vs sesudah memakai "${productName}".
- Scene 5 (Isi/Demo 4 · 20-25d): produk "${productName}" digunakan dalam aktivitas sehari-hari yang nyaman.
- Scene 6 (CTA 25-30d): karakter yang sama tersenyum puas dan meyakinkan sambil memegang produk (tanpa bicara ke kamera).`
      : `MODE: KONTEN BIASA (EDUKASI & VIRAL) — WAJIB 6 SCENE × 5 DETIK = 30 DETIK UTUH.
- Scene 1 (Hook 0-5d): ekspresi kaget/penasaran melihat layar HP terkait "${safeNiche}".
- Scene 2 (Isi/Demo 1 · 5-10d): karakter yang sama memperhatikan kondisi masalah di "${safeNiche}".
- Scene 3 (Isi/Demo 2 · 10-15d): langkah praktis pertama dalam aktivitas nyata.
- Scene 4 (Isi/Demo 3 · 15-20d): close-up detail proses/bukti nyata di dunia asli.
- Scene 5 (Isi/Demo 4 · 20-25d): hasil perubahan positif yang terlihat jelas.
- Scene 6 (CTA 25-30d): karakter yang sama tersenyum puas dan meyakinkan sambil memegang HP/catatan (tanpa bicara ke kamera).`;

    prompt = `Buat TEPAT 6 adegan video vertikal 9:16 (masing-masing 5 detik, total 30 detik utuh tanpa slow-motion/looping) untuk Meta AI berdasarkan naskah ini.
Niche: "${safeNiche}", Judul: "${idea?.title ?? ""}", Hook: "${script?.hook ?? ""}", Body: "${script?.body ?? ""}", CTA: "${script?.cta ?? ""}".
${visualDirective}
${modelDirective}
${productDirective}

ATURAN WAJIB VISUAL PROMPT:
1. JUMLAH & DURASI: Wajib tepat 6 scene (sceneIndex 1..6), masing-masing durationSec = 5. Scene 1 = Hook, Scene 2-5 = Isi/Demonstrasi, Scene 6 = CTA.
2. HINDARI LIP-SYNC KAKU (GAYA B-ROLL CINEMATIC): Audio memakai Voice Over TTS terpisah 30 detik, jadi karakter DILARANG berbicara langsung menghadap kamera (no talking head, no lip-sync). Arahkan karakter melakukan aksi nyata natural sesuai naskah.
3. KATA KUNCI WAJIB: Setiap "visualPrompt" dalam Bahasa Inggris WAJIB dimulai dengan "Vertical 9:16 aspect ratio" dan WAJIB menyertakan persis kata kunci ini: "${PHOTOREALISTIC_KEYWORDS}".

Balas HANYA dalam JSON array (TEPAT 6 item):
[{"sceneIndex":1,"roleLabel":"Hook (0-5d)","visualPrompt":"Vertical 9:16 aspect ratio, ..., ${PHOTOREALISTIC_KEYWORDS}","voiceOverLine":"Kalimat VO 5 detik Bahasa Indonesia","durationSec":5}]`;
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
    const defaultRoles = [
      "Hook (0–5d)",
      "Isi / Demo 1 (5–10d)",
      "Isi / Demo 2 (10–15d)",
      "Isi / Demo 3 (15–20d)",
      "Isi / Demo 4 (20–25d)",
      "CTA (25–30d)",
    ];
    let normalized = parsed;
    if (action === "script" && parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
      normalized = { ...parsed, estimatedSeconds: 30 };
    } else if (action === "production" && Array.isArray(parsed)) {
      normalized = parsed.slice(0, 6).map((item, idx) => {
        const sceneIndex = idx + 1;
        const hasProduct = isSales && productPhotoCount > 0;
        let referenceType: "MODEL" | "PRODUCT" | "MODEL_AND_PRODUCT" | "" = "";
        if (sceneIndex === 1 || sceneIndex === 2) {
          referenceType = hasModelPhoto ? "MODEL" : "";
        } else if (sceneIndex >= 3 && sceneIndex <= 5) {
          referenceType = hasProduct ? "PRODUCT" : "";
        } else if (sceneIndex === 6) {
          if (hasModelPhoto && hasProduct) referenceType = "MODEL_AND_PRODUCT";
          else if (hasModelPhoto) referenceType = "MODEL";
          else if (hasProduct) referenceType = "PRODUCT";
        }
        return {
          ...item,
          sceneIndex,
          durationSec: 5,
          roleLabel:
            typeof item?.roleLabel === "string" && item.roleLabel.trim()
              ? item.roleLabel.trim()
              : defaultRoles[idx],
          referenceType,
          visualPrompt: ensurePhotorealisticPrompt(String(item?.visualPrompt ?? "")),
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
