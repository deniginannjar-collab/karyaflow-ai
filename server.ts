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

function getTtsClient(): GoogleGenAI | null {
  const apiKey = process.env.GEMINI_API_KEY?.trim();
  if (!apiKey || apiKey === "MY_GEMINI_API_KEY") return null;
  return new GoogleGenAI({
    apiKey,
    apiVersion: "v1beta",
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

interface ParsedTrendTopic {
  title: string;
  approxTraffic: string;
  pubDate: string;
}

function decodeXmlEntities(raw: string): string {
  return raw
    .replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1")
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, "\"")
    .replace(/&#39;/g, "'")
    .trim();
}

function parseGoogleTrendsRssXml(xml: string): ParsedTrendTopic[] {
  const items: ParsedTrendTopic[] = [];
  const itemMatches = xml.match(/<item\b[\s\S]*?<\/item>/gi) ?? [];
  for (const block of itemMatches) {
    const titleMatch = block.match(/<title[^>]*>([\s\S]*?)<\/title>/i);
    const trafficMatch = block.match(/<ht:approx_traffic[^>]*>([\s\S]*?)<\/ht:approx_traffic>/i);
    const pubDateMatch = block.match(/<pubDate[^>]*>([\s\S]*?)<\/pubDate>/i);
    const title = titleMatch ? decodeXmlEntities(titleMatch[1]) : "";
    if (!title) continue;
    items.push({
      title,
      approxTraffic: trafficMatch ? decodeXmlEntities(trafficMatch[1]) : "",
      pubDate: pubDateMatch ? decodeXmlEntities(pubDateMatch[1]) : "",
    });
    if (items.length >= 15) break;
  }
  return items;
}

app.get("/api/trends", async (req, res) => {
  const geo = req.query.geo === "US" ? "US" : "ID";
  const url =
    geo === "US"
      ? "https://trends.google.com/trending/rss?geo=US"
      : "https://trends.google.co.id/trending/rss?geo=ID";

  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 12000);
    try {
      const upstream = await fetch(url, {
        headers: {
          "User-Agent": "Mozilla/5.0 (compatible; KARYAFLOW-AI/1.0)",
          Accept: "application/rss+xml, application/xml, text/xml",
        },
        signal: controller.signal,
      });
      if (!upstream.ok) {
        res.status(502).json({ error: `Google Trends RSS HTTP ${upstream.status}`, topics: [] });
        return;
      }
      const xml = await upstream.text();
      const topics = parseGoogleTrendsRssXml(xml);
      res.json({ geo, topics });
    } finally {
      clearTimeout(timer);
    }
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gagal memuat Google Trends RSS.";
    res.status(502).json({ error: message, topics: [] });
  }
});

const PHOTOREALISTIC_KEYWORDS =
  "Photorealistic raw candid footage, real person, natural skin texture with pores, shot on 35mm lens, natural lighting, slight handheld camera movement, 4k realistic video, no 3D render, no cartoon, no CGI";

const ANIMATION_3D_KEYWORDS =
  "High-end 3D CGI cinematic animated movie style, Pixar and DreamWorks inspired expressive characters, rich volumetric lighting, finely detailed 3D textures, vibrant colors, 4k CGI animation, no live-action";

const DEFAULT_MASTER_VISUAL_ANCHOR =
  "Young adult in early 20s, short textured dark hair, wearing a clean navy blue crewneck t-shirt and dark grey chinos, seated in a warm sunlit modern minimalist workspace with light wooden desk and indoor green plant, natural warm daylight from side window, 35mm lens, candid angle";

const GENRE_META: Record<
  string,
  { label: string; stylePrompt: string; bgmMood: string; ttsId: string; ttsEn: string; isAnimated3D: boolean }
> = {
  DRAMA_ID: {
    label: "Drama Indonesia",
    stylePrompt:
      "cinematic Indonesian family/romantic TV drama photography, warm emotional lighting, expressive authentic Indonesian faces, 35mm lens shallow depth of field",
    bgmMood: "warm emotional acoustic piano and gentle Indonesian strings instrumental mood",
    ttsId: "Penuh penghayatan emosional ala film drama Indonesia yang hangat, dramatis, dan menyentuh",
    ttsEn: "Warm, heartfelt cinematic drama storytelling tone with expressive emotional pacing",
    isAnimated3D: false,
  },
  KDRAMA: {
    label: "Drama Korea (K-Drama)",
    stylePrompt:
      "Korean drama (K-Drama) cinematic aesthetic, soft pastel golden-hour rim light, clean romantic urban atmosphere, 50mm anamorphic bokeh, expressive glances",
    bgmMood: "romantic sentimental K-Drama OST piano and delicate strings instrumental mood",
    ttsId: "Gaya penceritaan K-Drama yang lembut, romantis, penuh ketegangan hati, dan ekspresif",
    ttsEn: "Sentimental K-Drama OST narration tone with intimate emotional cadence",
    isAnimated3D: false,
  },
  ACTION: {
    label: "Film Action / Laga",
    stylePrompt:
      "high-octane theatrical action cinema look, dynamic tracking camera motion, dramatic high-contrast teal-amber lighting, crisp motion detail, intense expressions",
    bgmMood: "intense rhythmic cinematic action percussion and dark bass pulse instrumental mood",
    ttsId: "Tegas, cepat, penuh adrenalin, berwibawa, dan memacu ketegangan ala trailer film laga",
    ttsEn: "Bold, urgent theatrical action trailer voice with high intensity and punch",
    isAnimated3D: false,
  },
  HORROR: {
    label: "Horor / Misteri",
    stylePrompt:
      "eerie atmospheric mystery thriller cinematography, moody low-key shadows, cold moonlit blue & dim amber corridor light, suspenseful slow camera push-in",
    bgmMood: "eerie tense mystery suspense drone and subtle haunting strings instrumental mood",
    ttsId: "Pelan, mencekam, misterius, berbisik penuh ketegangan ala cerita horor malam",
    ttsEn: "Low, eerie suspenseful mystery voice with chilling deliberate pauses",
    isAnimated3D: false,
  },
  ANIMATION_3D: {
    label: "Animasi 3D Sinematik",
    stylePrompt: ANIMATION_3D_KEYWORDS,
    bgmMood: "whimsical sweeping orchestral cinematic 3D animated film score instrumental mood",
    ttsId: "Hidup, ekspresif, ceria dan imajinatif ala pengisi suara film animasi 3D layar lebar",
    ttsEn: "Vibrant expressive theatrical 3D animated movie storyteller voice",
    isAnimated3D: true,
  },
  COMEDY: {
    label: "Komedi / Sketsa",
    stylePrompt:
      "bright lively modern comedy sketch cinematography, vibrant crisp indoor/outdoor daylight, expressive comedic timing and reaction shots, natural handheld punch",
    bgmMood: "lighthearted bouncy playful pizzicato comedy sketch instrumental mood",
    ttsId: "Santai, jenaka, ekspresif, penuh energi komedi sketsa yang mengundang tawa",
    ttsEn: "Upbeat, witty comedic sketch timing with playful expressive inflection",
    isAnimated3D: false,
  },
};

function resolveGenreMeta(storyGenre?: string) {
  return GENRE_META[String(storyGenre || "DRAMA_ID").toUpperCase()] ?? GENRE_META.DRAMA_ID;
}

function defaultTimeWindow(sceneIndex: number, durationSec = 5): string {
  const step = Math.max(5, durationSec);
  const start = Math.max(0, (sceneIndex - 1) * step);
  const end = start + step;
  const fmt = (sec: number) => {
    const m = String(Math.floor(sec / 60)).padStart(2, "0");
    const s = String(sec % 60).padStart(2, "0");
    return `${m}:${s}`;
  };
  return `${fmt(start)} - ${fmt(end)}`;
}

function buildConsistentVisualPrompt(
  rawPrompt: string,
  masterVisualAnchor = DEFAULT_MASTER_VISUAL_ANCHOR,
  sceneIndex = 1,
  aspectRatio = "9:16",
  storyGenre = "DRAMA_ID"
): string {
  const isLandscape = aspectRatio === "16:9";
  const aspectPrefix = isLandscape
    ? "Horizontal 16:9 widescreen cinema aspect ratio, wide cinematic framing, "
    : "Vertical 9:16 portrait aspect ratio, framed for mobile vertical screen, ";
  const genre = resolveGenreMeta(storyGenre);
  const styleKw = genre.isAnimated3D
    ? ANIMATION_3D_KEYWORDS
    : `${genre.stylePrompt}, ${PHOTOREALISTIC_KEYWORDS}`;
  const anchor = (masterVisualAnchor || DEFAULT_MASTER_VISUAL_ANCHOR).trim().replace(/\.$/, "");
  let base = rawPrompt.trim();
  base = base.replace(/^(Vertical 9:16|Horizontal 16:9)[^,]*aspect ratio,?\s*(framed[^,]*,\s*|wide cinematic framing,?\s*)?/i, "");
  base = base.replace(/,?\s*(Photorealistic raw candid footage|High-end 3D CGI cinematic).*$/i, "").trim();
  base = base.replace(/^Master Visual Anchor:?\s*[^.]+\.\s*/i, "").trim();
  base = base.replace(/^Continuing smoothly from previous scene[^:]*:\s*/i, "").trim();
  base = base.replace(/^Continuing smoothly from Scene \d+[^:]*:\s*/i, "").trim();
  base = base.replace(/^Scene 1 Hook setup:\s*/i, "").trim();

  const transition =
    sceneIndex > 1
      ? `Continuing smoothly from Scene ${sceneIndex - 1} end position with exact same character, identical outfit, same room, and consistent lighting angle: `
      : "Scene 1 Hook setup: ";

  return `${aspectPrefix}Master Visual Anchor: ${anchor}. ${transition}${base}, ${styleKw}`;
}

function extractJsonPayload(rawText: string): unknown {
  const cleaned = rawText
    .replace(/^```json\s*/i, "")
    .replace(/^```\s*/i, "")
    .replace(/```\s*$/i, "")
    .trim();
  try {
    return JSON.parse(cleaned);
  } catch {
    const arrStart = cleaned.indexOf("[");
    const arrEnd = cleaned.lastIndexOf("]");
    const objStart = cleaned.indexOf("{");
    const objEnd = cleaned.lastIndexOf("}");
    if (arrStart !== -1 && arrEnd > arrStart && (objStart === -1 || arrStart < objStart)) {
      return JSON.parse(cleaned.slice(arrStart, arrEnd + 1));
    }
    if (objStart !== -1 && objEnd > objStart) {
      return JSON.parse(cleaned.slice(objStart, objEnd + 1));
    }
    throw new Error("Respons Gemini tidak berisi JSON valid.");
  }
}

function wrapPcmAsWav(pcm: Buffer, sampleRate = 24000, channels = 1, bitsPerSample = 16): Buffer {
  const byteRate = (sampleRate * channels * bitsPerSample) / 8;
  const blockAlign = (channels * bitsPerSample) / 8;
  const dataSize = pcm.length;
  const header = Buffer.alloc(44);
  header.write("RIFF", 0);
  header.writeUInt32LE(36 + dataSize, 4);
  header.write("WAVE", 8);
  header.write("fmt ", 12);
  header.writeUInt32LE(16, 16);
  header.writeUInt16LE(1, 20);
  header.writeUInt16LE(channels, 22);
  header.writeUInt32LE(sampleRate, 24);
  header.writeUInt32LE(byteRate, 28);
  header.writeUInt16LE(blockAlign, 32);
  header.writeUInt16LE(bitsPerSample, 34);
  header.write("data", 36);
  header.writeUInt32LE(dataSize, 40);
  return Buffer.concat([header, pcm]);
}

app.post("/api/tts", async (req, res) => {
  const ttsAi = getTtsClient();
  if (!ttsAi) {
    res.status(503).json({ error: "GEMINI_API_KEY belum dikonfigurasi." });
    return;
  }
  const { text, voiceName, audienceTarget, storyGenre } = req.body ?? {};
  const safeText = typeof text === "string" ? text.trim() : "";
  if (!safeText) {
    res.status(400).json({ error: "Teks Voice-Over kosong." });
    return;
  }
  const safeVoice =
    voiceName === "Puck" || voiceName === "Zephyr" || voiceName === "Aoede"
      ? voiceName
      : "Aoede";
  const genre = resolveGenreMeta(typeof storyGenre === "string" ? storyGenre : "DRAMA_ID");
  const ttsStyle =
    audienceTarget === "US"
      ? `${genre.ttsEn}, natural native American English voiceover`
      : `${genre.ttsId}, intonasi Bahasa Indonesia yang natural dan jelas`;

  try {
    const response = await ttsAi.models.generateContent({
      model: "gemini-3.8-flash-lite-tts",
      contents: [
        {
          role: "user",
          parts: [
            {
              text: safeText,
              speechMetadata: {
                style: ttsStyle,
              },
            } as Record<string, unknown>,
          ],
        },
      ],
      config: {
        responseModalities: ["AUDIO"],
        speechConfig: {
          voiceConfig: {
            prebuiltVoiceConfig: {
              voiceName: safeVoice,
            },
          },
        },
      } as Record<string, unknown>,
    });

    const parts = response.candidates?.[0]?.content?.parts ?? [];
    const inlineAudio = parts.find((p) => p.inlineData?.data)?.inlineData;
    if (!inlineAudio?.data) {
      res.status(502).json({ error: "Gemini TTS tidak mengembalikan audio." });
      return;
    }

    const mime = inlineAudio.mimeType || "audio/wav";
    const rawBuf = Buffer.from(inlineAudio.data, "base64");
    const isWav = mime.includes("wav") || rawBuf.subarray(0, 4).toString("ascii") === "RIFF";
    const wavBuf = isWav ? rawBuf : wrapPcmAsWav(rawBuf);
    res.json({
      audioBase64: wavBuf.toString("base64"),
      mimeType: "audio/wav",
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Gemini TTS gagal.";
    res.status(502).json({ error: message });
  }
});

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
    audienceTarget,
    aspectRatio,
    storyGenre,
    dramaProfile,
    sceneCount,
    trendingTopics,
    recentIdeaHistory,
    salesBrief,
    insightContext,
    idea,
    revisionNote,
    script,
    referenceSummary,
  } = req.body ?? {};

  const safeNiche = typeof niche === "string" && niche.trim() ? niche.trim() : "Teknologi & HP";
  const isSales = contentGoal === "sales_affiliate";
  const isDrama = contentGoal === "drama_series";
  const isEnglish = audienceTarget === "US";
  const safeAspectRatio = aspectRatio === "16:9" ? "16:9" : "9:16";
  const aspectLabel = safeAspectRatio === "16:9" ? "Horizontal 16:9 landscape" : "Vertical 9:16 portrait";
  const genre = resolveGenreMeta(typeof storyGenre === "string" ? storyGenre : "DRAMA_ID");
  const safeSceneCount = isDrama
    ? 6
    : typeof sceneCount === "number" && Number.isFinite(sceneCount)
    ? Math.max(3, Math.min(12, Math.round(sceneCount)))
    : 6;
  const perSceneDuration = isDrama ? 10 : 5;
  const totalSeconds = safeSceneCount * perSceneDuration;
  const hasModelPhoto = Boolean(referenceSummary?.hasModelPhoto);
  const productPhotoCount =
    isSales && typeof referenceSummary?.productPhotoCount === "number"
      ? Math.max(0, Math.min(3, referenceSummary.productPhotoCount))
      : 0;
  const productName =
    typeof salesBrief?.productName === "string" && salesBrief.productName.trim()
      ? salesBrief.productName.trim()
      : isEnglish
      ? `Featured ${safeNiche} Product`
      : `Produk Unggulan (${safeNiche})`;
  const benefitPromo =
    typeof salesBrief?.mainBenefitPromo === "string" && salesBrief.mainBenefitPromo.trim()
      ? salesBrief.mainBenefitPromo.trim()
      : isEnglish
      ? "special offer & official warranty"
      : "Promo spesial & bergaransi";
  const targetProblem =
    typeof salesBrief?.targetProblem === "string" && salesBrief.targetProblem.trim()
      ? salesBrief.targetProblem.trim()
      : isEnglish
      ? `everyday pain points in ${safeNiche}`
      : `Masalah harian calon pembeli di niche ${safeNiche}`;

  const trendsList: ParsedTrendTopic[] = Array.isArray(trendingTopics) ? trendingTopics.slice(0, 15) : [];
  const trendsSummary =
    trendsList.length > 0
      ? trendsList
          .map((t) => (t.approxTraffic ? `- ${t.title} (${t.approxTraffic})` : `- ${t.title}`))
          .join("\n")
      : isEnglish
      ? "No cached RSS trends; use live Google Search Grounding."
      : "Belum ada cache RSS; gunakan Google Search Grounding real-time.";

  const blacklistList: string[] = Array.isArray(recentIdeaHistory)
    ? recentIdeaHistory.filter((x): x is string => typeof x === "string" && x.trim().length > 0).slice(0, 15)
    : [];
  const blacklistText =
    blacklistList.length > 0
      ? blacklistList.map((t, idx) => `${idx + 1}. ${t}`).join("\n")
      : isEnglish
      ? "None yet."
      : "Belum ada.";

  const languageStrictRule = isEnglish
    ? `STRICT LANGUAGE RULE:
Target audience is GLOBAL / INTERNATIONAL (Native English). You MUST write 100% of titles, hooks, angle tags, role labels, voiceOverLine dialogues, selfCritiqueNote, cliffhangerSummary, and captions in natural native English. ZERO Indonesian words or mixed language allowed.`
    : `ATURAN BAHASA INDONESIA:
Target audiens adalah INDONESIA. Tulis judul, hook, roleLabel, voiceOverLine, selfCritiqueNote, cliffhangerSummary, dan caption dalam Bahasa Indonesia natural yang conversational (prompt visual Meta AI tetap Bahasa Inggris sinematik).`;

  const useGrounding = action === "ideas" || action === "script";
  let prompt = "";

  if (action === "drama_bible") {
    prompt = `You are Showrunner & Series Creator at KARYAFLOW AI.
${languageStrictRule}
Create an original serialized 1-minute micro-drama series concept for genre: "${genre.label}" and theme/niche: "${safeNiche}".
Aspect Ratio: ${aspectLabel}.
Requirements:
1. "seriesTitle": short catchy episodic title.
2. "synopsis": 2 crisp sentences setting up the ongoing mystery/conflict.
3. "characterBible": detailed ENGLISH description of 2 recurring leads (exact names, ages, hairstyles, outfits with colors, signature room/location, lighting aesthetic matching "${genre.label}").
Reply ONLY with valid JSON object:
{"seriesTitle":"...","synopsis":"...","characterBible":"..."}`;
  } else if (action === "ideas") {
    const modeDirective = isDrama
      ? `MODE: SERIALIZED 1-MINUTE DRAMA SERIES (${genre.label}).
Series: "${dramaProfile?.seriesTitle || safeNiche}" — Episode ${dramaProfile?.episodeNumber || 1}.
Generate 5 gripping episode concepts.`
      : isSales
      ? `MODE: SALES / AFFILIATE VIDEO.
Product: "${productName}" | Key Benefit: "${benefitPromo}" | Pain Point: "${targetProblem}".
Cover 5 distinct angles: Problem-Agitate-Solve, Honest Review, Before vs After, Hands-On Demo, Limited Offer.`
      : `MODE: EDUCATION & VIRAL SHORT VIDEO (${genre.label}).
Focus on fresh viral hooks, high saves/shares, and non-repetitive discoveries.`;

    prompt = `You are Head of Content Strategy at KARYAFLOW AI.
${languageStrictRule}
Use Google Search Grounding + live Google Trends data below to generate EXACTLY 5 fresh ${aspectLabel} video ideas (${safeSceneCount} scenes × ${perSceneDuration}s = ${totalSeconds}s) for niche: "${safeNiche}" (${genre.label}).
${modeDirective}

LIVE GOOGLE TRENDS (${isEnglish ? "US / Global" : "Indonesia"}):
${trendsSummary}

ANTI-MONOTON BLACKLIST (DO NOT REPEAT OR CLOSELY PARAPHRASE ANY OF THESE ${blacklistList.length} RECENT IDEAS):
${blacklistText}

Previous analytics context: ${typeof insightContext === "string" && insightContext ? insightContext : "None."}

Reply ONLY with valid JSON array (no markdown fences):
[{"id":"idea_1","title":"Fresh compelling title","hookAngle":"3-second scroll-stopping hook","angleTag":"Angle tag","trendSource":"Google Trends / Search evidence"}]`;
  } else if (action === "script") {
    const modelDirective = hasModelPhoto
      ? `On Scene 1, 2, and ${safeSceneCount}, include in visualPrompt: "Keep the exact same face, hairstyle, skin tone, and character identity matching the attached Model reference photo".`
      : `Describe consistent recurring human/3D characters in visualPrompt.`;
    const productDirective =
      isSales && productPhotoCount > 0
        ? `On Scenes 3..${safeSceneCount}, include in visualPrompt: "Keep the exact shape, color, texture, label, and packaging 100% identical to the attached real Product reference photo(s) without distortion".`
        : "";

    const dramaRoles = ["Hook Konflik", "Reaksi & Emosi", "Konflik Memanas", "Titik Balik", "Klimaks", "Cliffhanger Menggantung"];
    const timeSlotsDesc = Array.from({ length: safeSceneCount }, (_, idx) => {
      const n = idx + 1;
      const role = isDrama
        ? dramaRoles[idx] ?? `Adegan ${n}`
        : n === 1
        ? "Hook"
        : n === safeSceneCount
        ? "CTA"
        : `Beat ${n}`;
      return `Scene ${n} (${defaultTimeWindow(n, perSceneDuration)}) ${role}`;
    }).join(", ");

    const dramaBibleBlock = isDrama
      ? `
DRAMA SERIES 1-MINUTE MODE (EPISODE ${dramaProfile?.episodeNumber || 1}):
Series Title: "${dramaProfile?.seriesTitle || idea?.title || safeNiche}"
Synopsis: "${dramaProfile?.synopsis || ""}"
Locked Character Bible (MUST use as masterVisualAnchor): "${dramaProfile?.characterBible || ""}"
Previous Episode Cliffhanger (continue directly if non-empty): "${dramaProfile?.lastCliffhangerSummary || "None (Pilot Episode 1)"}"
DRAMATURGY:
- Scene 1: Hook Konflik (00:00-00:10)
- Scene 2: Reaksi & Emosi (00:10-00:20)
- Scene 3: Konflik Memanas (00:20-00:30)
- Scene 4: Titik Balik (00:30-00:40)
- Scene 5: Klimaks (00:40-00:50)
- Scene 6: Cliffhanger Menggantung (00:50-01:00)
Also return "cliffhangerSummary" (1-2 sentences summarizing the final suspense moment so Episode ${(dramaProfile?.episodeNumber || 1) + 1} continues seamlessly).`
      : "";

    const wordsTarget = isDrama ? "22–26 natural spoken words (for a 10-second scene)" : "10–15 natural spoken words (for a 5-second scene)";

    prompt = `You are Scriptwriter, Visual Director & Self-Critique AI Editor for a ${aspectLabel} video of EXACTLY ${totalSeconds} SECONDS (${safeSceneCount} scenes × ${perSceneDuration}s each), Genre: ${genre.label}.
${languageStrictRule}
Niche: "${safeNiche}"
Title: "${idea?.title ?? ""}"
Hook: "${idea?.hookAngle ?? ""}"
Mode: ${isDrama ? "Serialized 1-Minute Drama Series" : isSales ? `Sales/Affiliate for "${productName}" (${benefitPromo}, solving "${targetProblem}")` : "Education/Viral"}
${dramaBibleBlock}
${modelDirective}
${productDirective}
Revision note: ${revisionNote ? revisionNote : "None."}

SCENE STRUCTURE (${safeSceneCount} SCENES):
${timeSlotsDesc}

MASTER VISUAL ANCHOR CONSISTENCY (MANDATORY):
1. Define one detailed "masterVisualAnchor" in English (${isDrama && dramaProfile?.characterBible ? "preserving the locked Character Bible" : "describing character age, hair, exact outfit colors, room/location, lighting"}).
2. Inject the exact same "masterVisualAnchor" into all ${safeSceneCount} scene visualPrompts with smooth continuous transitions.

MANDATORY PER-SCENE RULES (1..${safeSceneCount}):
1. Generate EXACTLY ${safeSceneCount} objects in "scenes".
2. Each "voiceOverLine" MUST be ${wordsTarget} in ${isEnglish ? "100% native English" : "natural conversational Indonesian"} (NEVER empty).
3. Each "visualPrompt" MUST be English ${genre.label} visual direction matching ${aspectLabel} (NO talking head, NO lip-sync) with style: "${genre.stylePrompt}".

Reply ONLY with valid JSON object (no markdown fences):
{"masterVisualAnchor":"...","cliffhangerSummary":"...","hook":"...","body":"...","cta":"...","selfCritiqueNote":"...","estimatedSeconds":${totalSeconds},"scenes":[{"sceneIndex":1,"timeWindow":"${defaultTimeWindow(1, perSceneDuration)}","roleLabel":"${isDrama ? "Hook Konflik" : "Hook"}","voiceOverLine":"...","visualPrompt":"..."}]}`;
  } else if (action === "production") {
    if (Array.isArray(script?.scenes) && script.scenes.length > 0) {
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

      const preserved = script.scenes.slice(0, safeSceneCount).map((item: Record<string, unknown>, idx: number) => {
        const sceneIndex = idx + 1;
        return {
          ...item,
          sceneIndex,
          timeWindow:
            typeof item?.timeWindow === "string" && item.timeWindow.trim()
              ? item.timeWindow.trim()
              : defaultTimeWindow(sceneIndex, perSceneDuration),
          durationSec: perSceneDuration,
          roleLabel:
            typeof item?.roleLabel === "string" && item.roleLabel.trim()
              ? item.roleLabel.trim()
              : sceneIndex === 1
              ? "Hook"
              : sceneIndex === safeSceneCount
              ? "CTA"
              : `Scene ${sceneIndex}`,
          referenceType: resolveRefTypeForScene(sceneIndex),
          visualPrompt: buildConsistentVisualPrompt(
            String(item?.visualPrompt ?? ""),
            anchor,
            sceneIndex,
            safeAspectRatio,
            String(storyGenre || "DRAMA_ID")
          ),
        };
      });
      res.json({ data: preserved });
      return;
    }

    prompt = `Create EXACTLY ${safeSceneCount} ${aspectLabel} video scenes (${perSceneDuration}s each, total ${totalSeconds}s) for Meta AI in ${genre.label} style.
${languageStrictRule}
Niche: "${safeNiche}", Title: "${idea?.title ?? ""}", Hook: "${script?.hook ?? ""}", Body: "${script?.body ?? ""}", CTA: "${script?.cta ?? ""}".
Reply ONLY with valid JSON array of ${safeSceneCount} items:
[{"sceneIndex":1,"timeWindow":"${defaultTimeWindow(1, perSceneDuration)}","roleLabel":"Hook","visualPrompt":"...","voiceOverLine":"...","durationSec":${perSceneDuration}}]`;
  } else if (action === "captions") {
    prompt = `${languageStrictRule}
Create EXACTLY 1 best high-converting cross-platform caption (Facebook Reels, TikTok, YouTube Shorts) + relevant hashtags.
Mode: ${isDrama ? `Serialized Micro-Drama Episode ${dramaProfile?.episodeNumber || 1} (${genre.label})` : isSales ? `Sales for "${productName}" (${benefitPromo})` : `Education/Viral (${genre.label})`}
Niche: "${safeNiche}", Title: "${idea?.title ?? ""}", CTA: "${script?.cta ?? ""}".
Reply ONLY with valid JSON array (1 item):
[{"label":"${isEnglish ? "Best Auto-Caption" : "Caption Terbaik Otomatis"}","caption":"...","hashtags":"#..."}]`;
  } else {
    res.status(400).json({ error: "Action tidak dikenali." });
    return;
  }

  try {
    let rawText = "";
    if (useGrounding) {
      try {
        const grounded = await ai.models.generateContent({
          model: "gemini-4-hydrogen",
          contents: prompt,
          config: {
            tools: [{ googleSearch: {} }],
          },
        });
        rawText = (grounded.text ?? "").trim();
      } catch {
        // Fallback below if grounding tool is unavailable in this environment
      }
    }

    if (!rawText) {
      const response = await ai.models.generateContent({
        model: "gemini-4-hydrogen",
        contents: prompt,
        config: {
          responseMimeType: "application/json",
        },
      });
      rawText = (response.text ?? "").trim();
    }

    const parsed = extractJsonPayload(rawText) as Record<string, unknown> & {
      masterVisualAnchor?: string;
      cliffhangerSummary?: string;
      scenes?: Record<string, unknown>[];
      hook?: string;
      body?: string;
      cta?: string;
    };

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

    let normalized: unknown = parsed;
    if (action === "script" && parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
      const anchor =
        typeof parsed.masterVisualAnchor === "string" && parsed.masterVisualAnchor.trim()
          ? parsed.masterVisualAnchor.trim()
          : (isDrama && dramaProfile?.characterBible) || DEFAULT_MASTER_VISUAL_ANCHOR;
      const rawScenes = Array.isArray(parsed.scenes) ? parsed.scenes.slice(0, safeSceneCount) : [];
      const normalizedScenes = rawScenes.map((item, idx) => {
        const sceneIndex = idx + 1;
        return {
          sceneIndex,
          timeWindow:
            typeof item?.timeWindow === "string" && item.timeWindow.trim()
              ? item.timeWindow.trim()
              : defaultTimeWindow(sceneIndex, perSceneDuration),
          roleLabel:
            typeof item?.roleLabel === "string" && item.roleLabel.trim()
              ? item.roleLabel.trim()
              : sceneIndex === 1
              ? "Hook"
              : sceneIndex === safeSceneCount
              ? "CTA"
              : `Scene ${sceneIndex}`,
          voiceOverLine: String(item?.voiceOverLine ?? "").trim(),
          visualPrompt: buildConsistentVisualPrompt(
            String(item?.visualPrompt ?? ""),
            anchor,
            sceneIndex,
            safeAspectRatio,
            String(storyGenre || "DRAMA_ID")
          ),
          durationSec: perSceneDuration,
          referenceType: resolveRefType(sceneIndex),
        };
      });
      normalized = {
        ...parsed,
        masterVisualAnchor: anchor,
        cliffhangerSummary: typeof parsed.cliffhangerSummary === "string" ? parsed.cliffhangerSummary.trim() : "",
        hook:
          typeof parsed.hook === "string" && parsed.hook.trim()
            ? parsed.hook.trim()
            : normalizedScenes[0]?.voiceOverLine ?? "",
        body:
          typeof parsed.body === "string" && parsed.body.trim()
            ? parsed.body.trim()
            : normalizedScenes.slice(1, Math.max(2, normalizedScenes.length - 1)).map((s) => s.voiceOverLine).join(" "),
        cta:
          typeof parsed.cta === "string" && parsed.cta.trim()
            ? parsed.cta.trim()
            : normalizedScenes[normalizedScenes.length - 1]?.voiceOverLine ?? "",
        estimatedSeconds: (normalizedScenes.length || safeSceneCount) * perSceneDuration,
        scenes: normalizedScenes,
      };
    } else if (action === "production" && Array.isArray(parsed)) {
      const anchor =
        typeof script?.masterVisualAnchor === "string" && script.masterVisualAnchor.trim()
          ? script.masterVisualAnchor.trim()
          : DEFAULT_MASTER_VISUAL_ANCHOR;
      normalized = parsed.slice(0, safeSceneCount).map((item, idx) => {
        const sceneIndex = idx + 1;
        return {
          ...item,
          sceneIndex,
          timeWindow:
            typeof item?.timeWindow === "string" && item.timeWindow.trim()
              ? item.timeWindow.trim()
              : defaultTimeWindow(sceneIndex, perSceneDuration),
          durationSec: perSceneDuration,
          roleLabel:
            typeof item?.roleLabel === "string" && item.roleLabel.trim()
              ? item.roleLabel.trim()
              : sceneIndex === 1
              ? "Hook"
              : sceneIndex === safeSceneCount
              ? "CTA"
              : `Scene ${sceneIndex}`,
          referenceType: resolveRefType(sceneIndex),
          visualPrompt: buildConsistentVisualPrompt(
            String(item?.visualPrompt ?? ""),
            anchor,
            sceneIndex,
            safeAspectRatio,
            String(storyGenre || "DRAMA_ID")
          ),
        };
      });
    } else if (action === "captions" && Array.isArray(parsed)) {
      normalized = parsed.slice(0, 1).map((item) => ({
        ...item,
        label: isEnglish ? "Best Auto-Caption" : "Caption Terbaik Otomatis",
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
