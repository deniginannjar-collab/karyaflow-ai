export type ContentGoal = "education_viral" | "sales_affiliate" | "drama_series";
export type AudienceTarget = "ID" | "US";
export type GeminiVoiceOption = "Aoede" | "Puck" | "Zephyr";
export type AspectRatioCode = "9:16" | "16:9";
export type StoryGenreId =
  | "DRAMA_ID"
  | "KDRAMA"
  | "ACTION"
  | "HORROR"
  | "ANIMATION_3D"
  | "COMEDY";

export const SCENE_COUNT_OPTIONS = [3, 4, 6, 8, 10, 12] as const;

export const ASPECT_RATIO_OPTIONS: {
  id: AspectRatioCode;
  label: string;
  shortLabel: string;
  promptPrefix: string;
  captionSafeZone: string;
  resolutionLabel: string;
}[] = [
  {
    id: "9:16",
    label: "Vertikal 9:16 (TikTok / Reels / Shorts)",
    shortLabel: "9:16 Vertikal",
    promptPrefix: "Vertical 9:16 portrait aspect ratio, framed for mobile vertical screen, ",
    captionSafeZone: "lower-center vertical safe zone",
    resolutionLabel: "1080 × 1920",
  },
  {
    id: "16:9",
    label: "Horizontal 16:9 (YouTube / Facebook Landscape)",
    shortLabel: "16:9 Horizontal",
    promptPrefix: "Horizontal 16:9 widescreen cinema aspect ratio, wide cinematic framing, ",
    captionSafeZone: "bottom-center widescreen safe zone",
    resolutionLabel: "1920 × 1080",
  },
];

export interface StoryGenreDef {
  id: StoryGenreId;
  label: string;
  stylePrompt: string;
  bgmMood: string;
  ttsMoodId: string;
  ttsMoodEn: string;
  isAnimated3D: boolean;
}

export const STORY_GENRES: StoryGenreDef[] = [
  {
    id: "DRAMA_ID",
    label: "Drama Indonesia",
    stylePrompt:
      "cinematic Indonesian family/romantic TV drama photography, warm emotional lighting, expressive authentic Indonesian faces, 35mm lens shallow depth of field",
    bgmMood: "warm emotional acoustic piano and gentle Indonesian strings instrumental mood",
    ttsMoodId:
      "Penuh penghayatan emosional ala film drama Indonesia yang hangat, dramatis, dan menyentuh",
    ttsMoodEn: "Warm, heartfelt cinematic drama storytelling tone with expressive emotional pacing",
    isAnimated3D: false,
  },
  {
    id: "KDRAMA",
    label: "Drama Korea (K-Drama)",
    stylePrompt:
      "Korean drama (K-Drama) cinematic aesthetic, soft pastel golden-hour rim light, clean romantic urban atmosphere, 50mm anamorphic bokeh, expressive glances",
    bgmMood: "romantic sentimental K-Drama OST piano and delicate strings instrumental mood",
    ttsMoodId:
      "Gaya penceritaan K-Drama yang lembut, romantis, penuh ketegangan hati, dan ekspresif",
    ttsMoodEn: "Sentimental K-Drama OST narration tone with intimate emotional cadence",
    isAnimated3D: false,
  },
  {
    id: "ACTION",
    label: "Film Action / Laga",
    stylePrompt:
      "high-octane theatrical action cinema look, dynamic tracking camera motion, dramatic high-contrast teal-amber lighting, crisp motion detail, intense expressions",
    bgmMood: "intense rhythmic cinematic action percussion and dark bass pulse instrumental mood",
    ttsMoodId:
      "Tegas, cepat, penuh adrenalin, berwibawa, dan memacu ketegangan ala trailer film laga",
    ttsMoodEn: "Bold, urgent theatrical action trailer voice with high intensity and punch",
    isAnimated3D: false,
  },
  {
    id: "HORROR",
    label: "Horor / Misteri",
    stylePrompt:
      "eerie atmospheric mystery thriller cinematography, moody low-key shadows, cold moonlit blue & dim amber corridor light, suspenseful slow camera push-in",
    bgmMood: "eerie tense mystery suspense drone and subtle haunting strings instrumental mood",
    ttsMoodId: "Pelan, mencekam, misterius, berbisik penuh ketegangan ala cerita horor malam",
    ttsMoodEn: "Low, eerie suspenseful mystery voice with chilling deliberate pauses",
    isAnimated3D: false,
  },
  {
    id: "ANIMATION_3D",
    label: "Animasi 3D Sinematik",
    stylePrompt:
      "High-end 3D CGI cinematic animated movie style, Pixar and DreamWorks inspired expressive characters, rich volumetric lighting, finely detailed 3D textures, vibrant colors, 4k CGI animation, no live-action",
    bgmMood: "whimsical sweeping orchestral cinematic 3D animated film score instrumental mood",
    ttsMoodId:
      "Hidup, ekspresif, ceria dan imajinatif ala pengisi suara film animasi 3D layar lebar",
    ttsMoodEn: "Vibrant expressive theatrical 3D animated movie storyteller voice",
    isAnimated3D: true,
  },
  {
    id: "COMEDY",
    label: "Komedi / Sketsa",
    stylePrompt:
      "bright lively modern comedy sketch cinematography, vibrant crisp indoor/outdoor daylight, expressive comedic timing and reaction shots, natural handheld punch",
    bgmMood: "lighthearted bouncy playful pizzicato comedy sketch instrumental mood",
    ttsMoodId: "Santai, jenaka, ekspresif, penuh energi komedi sketsa yang mengundang tawa",
    ttsMoodEn: "Upbeat, witty comedic sketch timing with playful expressive inflection",
    isAnimated3D: false,
  },
];

export function getGenreDef(genreId?: StoryGenreId | string): StoryGenreDef {
  return STORY_GENRES.find((g) => g.id === genreId) ?? STORY_GENRES[0];
}

export function getAspectOption(code?: AspectRatioCode | string) {
  return ASPECT_RATIO_OPTIONS.find((a) => a.id === code) ?? ASPECT_RATIO_OPTIONS[0];
}

export interface DramaSeriesProfile {
  seriesTitle: string;
  episodeNumber: number;
  synopsis: string;
  characterBible: string;
  lastCliffhangerSummary: string;
}

export const AUDIENCE_TARGETS: {
  id: AudienceTarget;
  label: string;
  subtitle: string;
  geo: "ID" | "US";
}[] = [
  {
    id: "ID",
    label: "Target Indonesia",
    subtitle: "Bahasa Indonesia • Trends ID",
    geo: "ID",
  },
  {
    id: "US",
    label: "Target Luar Negeri / Global",
    subtitle: "100% Native English • Trends US",
    geo: "US",
  },
];

export const GEMINI_VOICE_OPTIONS: {
  id: GeminiVoiceOption;
  label: string;
  tone: string;
}[] = [
  { id: "Aoede", label: "Aoede", tone: "Warm & Natural Female" },
  { id: "Puck", label: "Puck", tone: "Energetic & Conversational" },
  { id: "Zephyr", label: "Zephyr", tone: "Clear & Informative" },
];

export interface TrendingTopic {
  title: string;
  approxTraffic: string;
  pubDate: string;
}

export interface SalesProductBrief {
  productName: string;
  mainBenefitPromo: string;
  targetProblem: string;
}

export const CONTENT_GOALS: { id: ContentGoal; label: string }[] = [
  { id: "education_viral", label: "Konten Biasa (Edukasi & Viral)" },
  { id: "sales_affiliate", label: "Konten Jualan (Produk & Affiliate)" },
  { id: "drama_series", label: "Drama Series (1 Menit / 6×10s)" },
];

export interface VideoIdea {
  id: string;
  title: string;
  hookAngle: string;
  angleTag: string;
  trendSource?: string;
}

export interface VideoScript {
  hook: string;
  body: string;
  cta: string;
  selfCritiqueNote: string;
  estimatedSeconds: number;
  scenes?: ScenePrompt[];
  masterVisualAnchor?: string;
  cliffhangerSummary?: string;
}

export type SceneReferenceType = "MODEL" | "PRODUCT" | "MODEL_AND_PRODUCT" | "CONTINUITY_FRAME" | "";

export interface ScenePrompt {
  sceneIndex: number;
  timeWindow?: string;
  visualPrompt: string;
  voiceOverLine: string;
  durationSec: number;
  roleLabel?: string;
  referenceType?: SceneReferenceType;
}

export function defaultTimeWindow(sceneIndex: number, durationSec = 5): string {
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

export interface CaptionOption {
  label: string;
  caption: string;
  hashtags: string;
}

export interface AnalyticsInsight {
  id: string;
  niche: string;
  ideaTitle: string;
  views: number;
  likes: number;
  notes: string;
  createdAt: string;
}

export interface WorkflowCardDef {
  stepNumber: number;
  title: string;
  description: string;
  isHumanCheckpoint: boolean;
}

export interface ScheduleSlotDef {
  slotNumber: number;
  title: string;
  periodName: string;
  hour: number;
  minute: number;
  timeLabel: string;
}

export const DAILY_SCHEDULE_SLOTS: ScheduleSlotDef[] = [
  { slotNumber: 1, title: "Slot 1 — Jadwal Pagi", periodName: "Pagi", hour: 6, minute: 0, timeLabel: "06:00 WIB" },
  { slotNumber: 2, title: "Slot 2 — Jadwal Siang", periodName: "Siang", hour: 13, minute: 0, timeLabel: "13:00 WIB" },
  { slotNumber: 3, title: "Slot 3 — Jadwal Sore", periodName: "Sore", hour: 18, minute: 0, timeLabel: "18:00 WIB" },
];

export interface SocialPlatformDef {
  id: "facebook" | "tiktok" | "youtube";
  label: string;
  packageName: string;
  btnBg: string;
}

export const SOCIAL_PLATFORMS: SocialPlatformDef[] = [
  { id: "facebook", label: "Facebook", packageName: "com.facebook.katana", btnBg: "bg-[#1877F2] hover:bg-[#166FE5]" },
  { id: "tiktok", label: "TikTok", packageName: "com.zhiliaoapp.musically", btnBg: "bg-[#111827] hover:bg-[#1F2937]" },
  { id: "youtube", label: "YouTube", packageName: "com.google.android.youtube", btnBg: "bg-[#DC2626] hover:bg-[#B91C1C]" },
];

export const WORKFLOW_STEPS: WorkflowCardDef[] = [
  { stepNumber: 1, title: "Konsep", description: "Pengaturan studio & riset tren", isHumanCheckpoint: false },
  { stepNumber: 2, title: "Tren", description: "Kurasi ide & sudut pandang viral", isHumanCheckpoint: false },
  { stepNumber: 3, title: "Naskah", description: "Penulisan & kalibrasi alur adegan", isHumanCheckpoint: false },
  { stepNumber: 4, title: "Review", description: "Tinjau naskah sebelum produksi", isHumanCheckpoint: true },
  { stepNumber: 5, title: "Produksi", description: "Render adegan, VO & subtitle", isHumanCheckpoint: false },
  { stepNumber: 6, title: "Pratinjau", description: "Tinjau kualitas video akhir", isHumanCheckpoint: true },
  { stepNumber: 7, title: "Publikasi", description: "Jadwal rilis 06:00 • 13:00 • 18:00 WIB", isHumanCheckpoint: false },
  { stepNumber: 8, title: "Analisa", description: "Catatan metrik & insight tayangan", isHumanCheckpoint: false },
];

export const NICHE_PRESETS = [
  "Teknologi & HP",
  "Motivasi & Bisnis",
  "Fakta Unik",
  "Custom Niche",
] as const;

export function buildDemoDramaBible(
  niche: string,
  genreId: StoryGenreId = "DRAMA_ID",
  audienceTarget: AudienceTarget = "ID",
  existing?: DramaSeriesProfile,
  isNextEpisode = false
): DramaSeriesProfile {
  const genre = getGenreDef(genreId);
  const nextEp = isNextEpisode ? Math.max(1, (existing?.episodeNumber || 1) + 1) : existing?.episodeNumber || 1;
  if (existing?.seriesTitle?.trim() && existing?.characterBible?.trim()) {
    return {
      ...existing,
      episodeNumber: nextEp,
    };
  }

  const isEnglish = audienceTarget === "US";
  const seriesTitle = isEnglish
    ? genre.isAnimated3D
      ? "Chronicles of the Clockwork Lantern"
      : genreId === "HORROR"
      ? "Echoes of Room 404"
      : genreId === "ACTION"
      ? "Shadow Courier Protocol"
      : "Beneath the City Lights"
    : genre.isAnimated3D
    ? "Lentera Ajaib Nusantara"
    : genreId === "HORROR"
    ? "Misteri Kontrakan Nomor 9"
    : genreId === "ACTION"
    ? "Jejak Kurir Bayangan"
    : genreId === "COMEDY"
    ? "Kantor Tanpa Tanggal Merah"
    : "Janji di Stasiun Terakhir";

  const synopsis = isEnglish
    ? `A gripping ${genre.label} 1-minute micro-series centered around ${niche}, where a hidden truth inside an ordinary day changes two lives forever.`
    : `Serial micro-drama 1 menit bergenre ${genre.label} bertema ${niche} tentang rahasia mendadak yang menguji kepercayaan dan tekad para tokohnya di setiap episode.`;

  const characterBible = genre.isAnimated3D
    ? "Nala (curious 22-year-old 3D CGI hero, expressive amber eyes, teal hooded jacket, glowing brass satchel) & Bimo (loyal tall partner in mustard scarf) inside a luminous floating sky-market workshop at golden twilight, 3D CGI Pixar-inspired animation."
    : "Raka (26-year-old lead, neat dark parted hair, wearing a charcoal linen overshirt over white tee and silver wristwatch) and Naya (24-year-old partner, shoulder-length dark hair, beige trench coat) inside a warm rain-streaked glass cafe & twilight city street, consistent warm key light.";

  return {
    seriesTitle,
    episodeNumber: nextEp,
    synopsis,
    characterBible,
    lastCliffhangerSummary: existing?.lastCliffhangerSummary || "",
  };
}

export function buildDemoIdeas(
  niche: string,
  insights: AnalyticsInsight[],
  contentGoal: ContentGoal = "education_viral",
  salesBrief?: SalesProductBrief,
  audienceTarget: AudienceTarget = "ID",
  trendingTopics: TrendingTopic[] = [],
  genreId: StoryGenreId = "DRAMA_ID",
  dramaProfile?: DramaSeriesProfile
): VideoIdea[] {
  const topTrend = trendingTopics[0];
  const genre = getGenreDef(genreId);
  const trendLabel = (idx: number) => {
    const topic = trendingTopics[idx % Math.max(1, trendingTopics.length)];
    if (topic?.title) {
      return topic.approxTraffic
        ? `Google Trends ${audienceTarget} — ${topic.title} (${topic.approxTraffic})`
        : `Google Trends ${audienceTarget} — ${topic.title}`;
    }
    return audienceTarget === "US" ? "Google Trends Global (US)" : "Google Trends Indonesia";
  };

  if (contentGoal === "drama_series") {
    const ep = dramaProfile?.episodeNumber || 1;
    const titleBase = dramaProfile?.seriesTitle?.trim() || (audienceTarget === "US" ? "Beneath the City Lights" : "Janji di Stasiun Terakhir");
    if (audienceTarget === "US") {
      return [
        {
          id: "idea_1",
          title: `${titleBase} — Episode ${ep}: The Unsent Voice Note`,
          hookAngle: "She heard her own secret inside a stranger's phone at midnight.",
          angleTag: `${genre.label} • Ep ${ep}`,
          trendSource: trendLabel(0),
        },
        {
          id: "idea_2",
          title: `${titleBase} — Episode ${ep}: Door Locked From Inside`,
          hookAngle: "Nobody left the hallway, yet the envelope vanished in three seconds.",
          angleTag: `${genre.label} • Ep ${ep}`,
          trendSource: trendLabel(1),
        },
        {
          id: "idea_3",
          title: `${titleBase} — Episode ${ep}: Five Minutes Before Midnight`,
          hookAngle: "One wrong name on the contract exposed five years of lies.",
          angleTag: `${genre.label} • Ep ${ep}`,
          trendSource: trendLabel(2),
        },
        {
          id: "idea_4",
          title: `${titleBase} — Episode ${ep}: The Rain Never Stopped`,
          hookAngle: "He walked back into the cafe holding the exact key she threw away.",
          angleTag: `${genre.label} • Ep ${ep}`,
          trendSource: trendLabel(3),
        },
        {
          id: "idea_5",
          title: `${titleBase} — Episode ${ep}: Witness on Platform Two`,
          hookAngle: "When the train doors closed, the only witness smiled straight at the camera.",
          angleTag: `${genre.label} • Ep ${ep}`,
          trendSource: trendLabel(4),
        },
      ];
    }
    return [
      {
        id: "idea_1",
        title: `${titleBase} — Episode ${ep}: Pesan Suara yang Salah Kirim`,
        hookAngle: "Satu rekaman berdurasi lima detik membongkar kebohongan yang disimpan bertahun-tahun.",
        angleTag: `${genre.label} • Ep ${ep}`,
        trendSource: trendLabel(0),
      },
      {
        id: "idea_2",
        title: `${titleBase} — Episode ${ep}: Amplop di Meja Kosong`,
        hookAngle: "Pintu terkunci dari dalam, tapi surat perjanjian itu mendadak berganti nama.",
        angleTag: `${genre.label} • Ep ${ep}`,
        trendSource: trendLabel(1),
      },
      {
        id: "idea_3",
        title: `${titleBase} — Episode ${ep}: Lima Menit Sebelum Hujan Reda`,
        hookAngle: "Dia datang tepat sebelum tanda tangan, membawa bukti yang tak pernah diduga.",
        angleTag: `${genre.label} • Ep ${ep}`,
        trendSource: trendLabel(2),
      },
      {
        id: "idea_4",
        title: `${titleBase} — Episode ${ep}: Kunci Lama di Kafe Sudut`,
        hookAngle: "Benda yang dikira sudah hilang dua tahun lalu justru muncul di saku jaketnya.",
        angleTag: `${genre.label} • Ep ${ep}`,
        trendSource: trendLabel(3),
      },
      {
        id: "idea_5",
        title: `${titleBase} — Episode ${ep}: Saksi di Peron Dua`,
        hookAngle: "Tepat saat kereta berangkat, orang yang paling dia cari menatap balik dari balik kaca.",
        angleTag: `${genre.label} • Ep ${ep}`,
        trendSource: trendLabel(4),
      },
    ];
  }

  if (audienceTarget === "US") {
    const hint = insights[0] ? ` (Follow-up to '${insights[0].ideaTitle}')` : "";
    const trendPhrase = topTrend?.title ? ` — ${topTrend.title} Trend` : "";
    if (contentGoal === "sales_affiliate") {
      const product = salesBrief?.productName.trim() || `Featured ${niche} Gear`;
      const benefit = salesBrief?.mainBenefitPromo.trim() || "fast daily results & warranty";
      const problem = salesBrief?.targetProblem.trim() || "wasted time every single morning";
      return [
        {
          id: "idea_1",
          title: `How ${product} Fixes ${problem} in Seconds${hint}`,
          hookAngle: `Still dealing with ${problem}? Watch what happens when you switch to this!`,
          angleTag: "Problem-Agitate-Solve",
          trendSource: trendLabel(0),
        },
        {
          id: "idea_2",
          title: `Honest 7-Day Review of ${product}${trendPhrase}`,
          hookAngle: `I was skeptical at first, until ${benefit} completely changed my routine.`,
          angleTag: "Honest Review",
          trendSource: trendLabel(1),
        },
        {
          id: "idea_3",
          title: `Before vs After Using ${product}: See the Real Difference`,
          hookAngle: `Watch the side-by-side comparison right on camera in under 15 seconds.`,
          angleTag: "Before vs After",
          trendSource: trendLabel(2),
        },
        {
          id: "idea_4",
          title: `Hands-On Demo: Why ${product} Is Going Viral Right Now`,
          hookAngle: `Fresh out of the box—let's put ${benefit} to a real-world stress test.`,
          angleTag: "Hands-On Demo",
          trendSource: trendLabel(3),
        },
        {
          id: "idea_5",
          title: `Don't Miss Today's ${product} Deal Before Stock Runs Out`,
          hookAngle: `Grab ${benefit} today while the link in bio is still active!`,
          angleTag: "Limited Offer",
          trendSource: trendLabel(4),
        },
      ];
    }

    return [
      {
        id: "idea_1",
        title: `3 Hidden ${niche} Habits That Save Hours Every Week${trendPhrase}${hint}`,
        hookAngle: "Stop scrolling—90% of people overlook this tiny daily shift!",
        angleTag: "Quick Tutorial",
        trendSource: trendLabel(0),
      },
      {
        id: "idea_2",
        title: `Why ${topTrend?.title || niche} Is Taking Over Feeds Right Now`,
        hookAngle: "Everyone is talking about it, but nobody explains the real reason why.",
        angleTag: "Trend Breakdown",
        trendSource: trendLabel(1),
      },
      {
        id: "idea_3",
        title: `Budget vs Pro Setup in ${niche}: Real Side-by-Side Test`,
        hookAngle: "Can a simple everyday workflow really beat expensive pro gear?",
        angleTag: "Comparison",
        trendSource: trendLabel(2),
      },
      {
        id: "idea_4",
        title: `The #1 Mistake Beginners Make With ${niche}`,
        hookAngle: "This one common habit silently ruins your results—fix it in 10 seconds.",
        angleTag: "Myth vs Fact",
        trendSource: trendLabel(3),
      },
      {
        id: "idea_5",
        title: `Try This 15-Second ${niche} Experiment Today`,
        hookAngle: "Look closely at the result when we flip just one core setting.",
        angleTag: "Experiment",
        trendSource: trendLabel(4),
      },
    ];
  }

  const hint = insights[0] ? ` (Lanjutan '${insights[0].ideaTitle}')` : "";
  const trendSuffix = topTrend?.title ? ` (Tren: ${topTrend.title})` : "";

  if (contentGoal === "sales_affiliate") {
    const product = salesBrief?.productName.trim() || `Produk Unggulan ${niche}`;
    const benefit = salesBrief?.mainBenefitPromo.trim() || "hemat waktu & bergaransi";
    const problem = salesBrief?.targetProblem.trim() || "masalah harian yang bikin repot";
    return [
      {
        id: "idea_1",
        title: `Solusi Cepat ${problem} Pakai ${product}${hint}`,
        hookAngle: `Masih sering pusing gara-gara ${problem}? Ini jalan keluar tercepatnya!`,
        angleTag: "Problem-Agitate-Solve",
        trendSource: trendLabel(0),
      },
      {
        id: "idea_2",
        title: `Review Jujur ${product} Setelah Pemakaian Nyata${trendSuffix}`,
        hookAngle: `Awalnya ragu, tapi pas tahu ${benefit} langsung nggak mau ganti!`,
        angleTag: "Review Jujur",
        trendSource: trendLabel(1),
      },
      {
        id: "idea_3",
        title: `Sebelum vs Sesudah Pakai ${product}: Bedanya Kelihatan Banget`,
        hookAngle: `Lihat perbandingan langsung sebelum dan sesudah pakai ${product} dalam 15 detik!`,
        angleTag: "Sebelum vs Sesudah",
        trendSource: trendLabel(2),
      },
      {
        id: "idea_4",
        title: `Demo & Unboxing ${product} — Sekeren Ini Ternyata!`,
        hookAngle: `Baru datang langsung kita tes fitur utamanya: beneran ${benefit}!`,
        angleTag: "Unboxing / Demo",
        trendSource: trendLabel(3),
      },
      {
        id: "idea_5",
        title: `Promo Terbatas ${product}: Jangan Sampai Kehabisan Hari Ini`,
        hookAngle: `Khusus hari ini lagi ada ${benefit}—cek keranjang sebelum stok habis!`,
        angleTag: "Promo Terbatas",
        trendSource: trendLabel(4),
      },
    ];
  }

  if (niche.toLowerCase().includes("teknologi")) {
    return [
      { id: "idea_1", title: `3 Setting HP Android yang Bikin Baterai Awet 2x Lipat${trendSuffix}${hint}`, hookAngle: "Jangan charger sembarangan sebelum cek 1 menu tersembunyi ini!", angleTag: "Tutorial Cepat", trendSource: trendLabel(0) },
      { id: "idea_2", title: "HP Rp2 Jutaan vs Flagship: Kamera Malamnya Bikin Kaget", hookAngle: "Tes langsung di minim cahaya—hasilnya hampir nggak kelihatan beda!", angleTag: "Perbandingan", trendSource: trendLabel(1) },
      { id: "idea_3", title: "Cara Hapus File Sampah Tersembunyi Tanpa Aplikasi Tambahan", hookAngle: "Memori penuh padahal foto sedikit? Ini biang keroknya.", angleTag: "Edukasi", trendSource: trendLabel(2) },
      { id: "idea_4", title: "Fitur AI Gratis di HP yang Jarang Dipakai Padahal Keren", hookAngle: "Cukup 10 detik ubah foto biasa jadi kualitas studio.", angleTag: "Tips AI", trendSource: trendLabel(3) },
      { id: "idea_5", title: "Kesalahan Fatal Saat Beli Kabel Charger Murah", hookAngle: "Bukan cuma lambat, komponen ini yang diam-diam rusak duluan.", angleTag: "Mitos vs Fakta", trendSource: trendLabel(4) },
    ];
  }
  if (niche.toLowerCase().includes("motivasi")) {
    return [
      { id: "idea_1", title: `Aturan 15 Menit Sehari untuk Bangun Bisnis Sampingan${trendSuffix}${hint}`, hookAngle: "Nggak perlu resign dulu—mulai dari 15 menit setelah kerja.", angleTag: "Strategi", trendSource: trendLabel(0) },
      { id: "idea_2", title: "Kenapa Bisnis Kecil Ramai Tapi Untungnya Tipis?", hookAngle: "Omzet gede belum tentu cuan kalau 1 pos biaya ini bocor.", angleTag: "Studi Kasus", trendSource: trendLabel(1) },
      { id: "idea_3", title: "3 Kalimat Closing yang Bikin Pembeli Nggak Jadi Nunda", hookAngle: "Ganti kata 'tertarik?' dengan pertanyaan sederhana ini.", angleTag: "Sales Script", trendSource: trendLabel(2) },
      { id: "idea_4", title: "Cara Mulai Konten Jualan Meski Masih Malu di Depan Kamera", hookAngle: "Format tanpa wajah ini justru paling gampang tembus FYP.", angleTag: "Pemula", trendSource: trendLabel(3) },
      { id: "idea_5", title: "Kebiasaan Pagi Pengusaha Konsisten Tanpa Burnout", hookAngle: "Bukan bangun jam 4 pagi, tapi fokus di 1 hal terpenting.", angleTag: "Mindset", trendSource: trendLabel(4) },
    ];
  }
  return [
    { id: "idea_1", title: `Fakta Unik ${niche} yang Baru Terungkap Tahun Ini${trendSuffix}${hint}`, hookAngle: "99% orang masih percaya versi lamanya, padahal faktanya begini!", angleTag: "Fakta Unik", trendSource: trendLabel(0) },
    { id: "idea_2", title: `3 Rahasia Kecil di Balik ${niche} Sehari-hari`, hookAngle: "Hal sepele yang sering kamu lihat tiap hari ternyata punya fungsi ini.", angleTag: "Edukasi", trendSource: trendLabel(1) },
    { id: "idea_3", title: `Kenapa ${niche} Bisa Viral Cepat di Awal Bulan?`, hookAngle: "Pola sederhana ini dipakai kreator top buat narik penonton baru.", angleTag: "Analisis", trendSource: trendLabel(2) },
    { id: "idea_4", title: `Eksperimen Singkat Seputar ${niche}`, hookAngle: "Kita buktikan langsung apakah trik ini beneran berhasil.", angleTag: "Eksperimen", trendSource: trendLabel(3) },
    { id: "idea_5", title: `Mitos vs Fakta ${niche} yang Sering Bikin Salah Paham`, hookAngle: "Jangan langsung percaya sebelum dengar penjelasan singkat ini.", angleTag: "Mitos vs Fakta", trendSource: trendLabel(4) },
  ];
}

export const PHOTOREALISTIC_KEYWORDS =
  "Photorealistic raw candid footage, real person, natural skin texture with pores, shot on 35mm lens, natural lighting, slight handheld camera movement, 4k realistic video, no 3D render, no cartoon, no CGI";

export const ANIMATION_3D_KEYWORDS =
  "High-end 3D CGI cinematic animated movie style, Pixar and DreamWorks inspired expressive characters, rich volumetric lighting, finely detailed 3D textures, vibrant colors, 4k CGI animation, no live-action";

export const DEFAULT_MASTER_VISUAL_ANCHOR =
  "Young adult in early 20s, short textured dark hair, wearing a clean navy blue crewneck t-shirt and dark grey chinos, seated in a warm sunlit modern minimalist workspace with light wooden desk and indoor green plant, natural warm daylight from side window, 35mm lens, candid angle";

export function visualStyleKeywords(genreId: StoryGenreId = "DRAMA_ID"): string {
  const genre = getGenreDef(genreId);
  if (genre.isAnimated3D) {
    return ANIMATION_3D_KEYWORDS;
  }
  return `${genre.stylePrompt}, ${PHOTOREALISTIC_KEYWORDS}`;
}

export function buildConsistentVisualPrompt(
  rawPrompt: string,
  masterVisualAnchor = DEFAULT_MASTER_VISUAL_ANCHOR,
  sceneIndex = 1,
  aspectRatio: AspectRatioCode = "9:16",
  genreId: StoryGenreId = "DRAMA_ID"
): string {
  const aspect = getAspectOption(aspectRatio);
  const styleKw = visualStyleKeywords(genreId);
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

  return `${aspect.promptPrefix}Master Visual Anchor: ${anchor}. ${transition}${base}, ${styleKw}`;
}

export function summarizeSceneWords(scene: Pick<ScenePrompt, "voiceOverLine" | "roleLabel" | "sceneIndex">): string {
  const words = scene.voiceOverLine
    .replace(/[^\p{L}\p{N}\s'-]/gu, " ")
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 6);
  if (words.length >= 1) {
    return words.join(" ").replace(/"/g, "");
  }
  return (scene.roleLabel?.trim() || `Scene ${scene.sceneIndex} Highlight`).replace(/"/g, "");
}

export function appendMetaAiAudioAndCaption(
  prompt: string,
  scene: ScenePrompt,
  aspectRatio: AspectRatioCode = "9:16",
  genreId: StoryGenreId = "DRAMA_ID"
): string {
  const summary = summarizeSceneWords(scene);
  const cleaned = prompt.trim().replace(/[,\s]+$/, "");
  if (cleaned.toLowerCase().includes("soft ambient instrumental background music")) {
    return cleaned;
  }
  const aspect = getAspectOption(aspectRatio);
  const genre = getGenreDef(genreId);
  return `${cleaned}, with soft ambient instrumental background music (${genre.bgmMood}, no singing, no voiceover), and clean bold social media caption text at the ${aspect.captionSafeZone} reading: "${summary}"`;
}

export interface ProductionReferenceSummary {
  hasModelPhoto?: boolean;
  productPhotoCount?: number;
}

export function resolveSceneReferenceType(
  sceneIndex: number,
  contentGoal: ContentGoal,
  hasModelPhoto: boolean,
  productPhotoCount: number
): SceneReferenceType {
  const hasProduct = contentGoal === "sales_affiliate" && productPhotoCount > 0;
  if (contentGoal === "sales_affiliate") {
    if (hasModelPhoto && hasProduct) return "MODEL_AND_PRODUCT";
    if (hasModelPhoto) return "MODEL";
    if (hasProduct) return "PRODUCT";
    return "";
  }
  return sceneIndex === 1 ? (hasModelPhoto ? "MODEL" : "") : "CONTINUITY_FRAME";
}

export function buildDemoScript(
  niche: string,
  idea: VideoIdea,
  revisionNote?: string,
  contentGoal: ContentGoal = "education_viral",
  salesBrief?: SalesProductBrief,
  refs?: ProductionReferenceSummary,
  sceneCount = 6,
  audienceTarget: AudienceTarget = "ID",
  aspectRatio: AspectRatioCode = "9:16",
  genreId: StoryGenreId = "DRAMA_ID",
  dramaProfile?: DramaSeriesProfile
): VideoScript {
  const isDrama = contentGoal === "drama_series";
  const safeCount = isDrama ? 6 : Math.max(3, Math.min(12, Math.round(sceneCount)));
  const perSceneSec = isDrama ? 10 : 5;
  const totalSeconds = safeCount * perSceneSec;
  const rev = revisionNote?.trim() ? ` (${revisionNote.trim()})` : "";
  const isSales = contentGoal === "sales_affiliate";
  const isEnglish = audienceTarget === "US";
  const genre = getGenreDef(genreId);
  const product = salesBrief?.productName.trim() || (isEnglish ? `Featured ${niche} Gear` : `Produk Unggulan ${niche}`);
  const problem = salesBrief?.targetProblem.trim() || (isEnglish ? "daily time-wasting hassle" : "masalah harian yang bikin boros waktu");

  const ep = dramaProfile?.episodeNumber || 1;
  const masterAnchor =
    (isDrama && dramaProfile?.characterBible?.trim()) ||
    DEFAULT_MASTER_VISUAL_ANCHOR;

  const draftHook = isDrama
    ? isEnglish
      ? ep > 1 && dramaProfile?.lastCliffhangerSummary
        ? `Seconds after last episode's shock—${dramaProfile.lastCliffhangerSummary} Now, ${idea.hookAngle}`
        : `Nobody inside the hallway expected the lights to cut out while the locked folder slid across the table toward Raka.`
      : ep > 1 && dramaProfile?.lastCliffhangerSummary
      ? `Melanjutkan detik menegangkan episode lalu—${dramaProfile.lastCliffhangerSummary} Kini kebenaran baru justru terungkap.`
      : `Di sudut kafe yang mendadak sepi malam itu, layar ponsel di atas meja menyala menampilkan pesan suara yang seharusnya tidak pernah terkirim.`
    : isEnglish
    ? isSales
      ? `${idea.hookAngle} If you are tired of ${problem}, watch this quick breakdown right now.`
      : `${idea.hookAngle} Most people miss this simple ${niche} habit every single day.`
    : isSales
    ? `${idea.hookAngle} Kalau kamu sering kesal gara-gara ${problem}, tonton video singkat ini sampai selesai.`
    : `${idea.hookAngle} Banyak orang belum sadar kalau kebiasaan kecil di topik ${niche} ini sering bikin rugi.`;

  const draftCta = isDrama
    ? isEnglish
      ? `Just when Raka reached for the evidence, the heavy steel door clicked shut—leaving a stranger's silhouette waiting in Episode ${ep + 1}.`
      : `Tepat saat tangan Raka menyentuh amplop bukti itu, pintu besi ruangan mendadak terkunci dan bayangan misterius muncul di Episode ${ep + 1}.`
    : isEnglish
    ? isSales
      ? "Today's limited offer is still live while stock lasts, so tap the link in bio and grab yours right now!"
      : "Save this video so you can test it later, hit follow for daily breakdowns, and drop your thoughts in the comments!"
    : isSales
    ? "Mumpung promo hari ini masih aktif dan stoknya aman, buruan klik Keranjang Kuning atau hubungi link bio sekarang!"
    : "Simpan video ini sekarang biar nggak lupa, tekan follow, lalu tulis di komentar poin mana yang mau kamu coba!";

  const cliffhangerSummary = isDrama
    ? isEnglish
      ? `Episode ${ep} ends with the steel door locking and a mysterious witness stepping out of the shadows with the real key.`
      : `Episode ${ep} berhenti tepat saat pintu ruangan terkunci dari luar dan sosok misterius muncul membawa kunci cadangan asli.`
    : "";

  const selfCritiqueNote = isDrama
    ? isEnglish
      ? `Showrunner (${totalSeconds}s): Episode ${ep} complete with 6×10s ${genre.label} scenes (${aspectRatio}), 22–26 word narration beats, and cliffhanger bridge to Episode ${ep + 1}.`
      : `Showrunner (${totalSeconds}s): Naskah Drama Series Episode ${ep} selesai (6 Adegan × 10 Detik, ${genre.label}, ${aspectRatio}) dengan kunci tokoh & cliffhanger ke Episode ${ep + 1}.`
    : isEnglish
    ? `AI Editor (${totalSeconds}s · ${aspectRatio}): Complete ${safeCount}-scene × 5s native English script (${genre.label}) with photorealistic Meta AI prompts.`
    : isSales
    ? `AI Copywriter (${totalSeconds}s · ${aspectRatio}): Naskah lengkap ${safeCount} Scene × 5 detik (${genre.label}) dengan dialog VO & prompt visual Meta AI (${product}).`
    : `AI Editor (${totalSeconds}s · ${aspectRatio}): Naskah lengkap ${safeCount} Scene × 5 detik (${genre.label}); dialog VO natural & prompt B-Roll sinematik.`;

  const baseScript: VideoScript = {
    hook: draftHook,
    body: "",
    cta: draftCta,
    selfCritiqueNote,
    estimatedSeconds: totalSeconds,
    masterVisualAnchor: masterAnchor,
    cliffhangerSummary,
  };

  const scenes = buildDemoScenes(
    niche,
    idea,
    baseScript,
    contentGoal,
    salesBrief,
    refs,
    rev,
    safeCount,
    audienceTarget,
    aspectRatio,
    genreId,
    dramaProfile
  );

  return {
    hook: scenes[0].voiceOverLine,
    body: scenes.slice(1, Math.max(2, scenes.length - 1)).map((s) => s.voiceOverLine).join(" "),
    cta: scenes[scenes.length - 1].voiceOverLine,
    selfCritiqueNote,
    estimatedSeconds: totalSeconds,
    scenes,
    masterVisualAnchor: masterAnchor,
    cliffhangerSummary,
  };
}

export function buildDemoScenes(
  niche: string,
  idea: VideoIdea,
  script: VideoScript,
  contentGoal: ContentGoal = "education_viral",
  salesBrief?: SalesProductBrief,
  refs?: ProductionReferenceSummary,
  revisionTail = "",
  sceneCount = 6,
  audienceTarget: AudienceTarget = "ID",
  aspectRatio: AspectRatioCode = "9:16",
  genreId: StoryGenreId = "DRAMA_ID",
  dramaProfile?: DramaSeriesProfile
): ScenePrompt[] {
  const isDrama = contentGoal === "drama_series";
  const safeCount = isDrama ? 6 : Math.max(3, Math.min(12, Math.round(sceneCount)));
  const perSceneSec = isDrama ? 10 : 5;
  const hasModelPhoto = Boolean(refs?.hasModelPhoto);
  const productPhotoCount = refs?.productPhotoCount ?? 0;
  const hasProduct = contentGoal === "sales_affiliate" && productPhotoCount > 0;
  const masterAnchor =
    script.masterVisualAnchor?.trim() ||
    (isDrama && dramaProfile?.characterBible?.trim()) ||
    DEFAULT_MASTER_VISUAL_ANCHOR;
  const isEnglish = audienceTarget === "US";
  const ep = dramaProfile?.episodeNumber || 1;

  const modelIdentityLock = hasModelPhoto
    ? "Use attached Model reference photo — maintain exact same face, hairstyle, skin tone, and character identity, "
    : "";
  const productLock = hasProduct
    ? "Use attached real Product reference photo(s) — preserve 100% original shape, color, texture, and packaging without distortion, "
    : "";

  if (isDrama) {
    const dramaBeats = isEnglish
      ? [
          {
            role: "Hook Konflik",
            vo:
              script.hook.trim() ||
              `Seconds after the cafe lights flickered, Naya froze as the unlocked tablet flashed an unknown timestamp from three years ago on screen.${revisionTail}`,
            vis: `${modelIdentityLock}dramatic opening shot inside the same rain-streaked venue as the lead character freezes looking down at a glowing screen in tense silence, no lip-sync`,
          },
          {
            role: "Reaksi & Emosi",
            vo: `Raka slowly lowered his umbrella at the glass entrance, realizing every excuse he had rehearsed in silence had just fallen apart before his eyes.`,
            vis: `close-up emotional reaction shot focusing on widened eyes and shallow breath under warm rim light, rain glistening on jacket shoulder, no lip-sync`,
          },
          {
            role: "Konflik Memanas",
            vo: `Instead of walking out, Naya slid the torn envelope across the wooden table and asked calmly why his own signature stood at the bottom page.`,
            vis: `medium two-shot tension build across the wooden table as a hand pushes a torn kraft envelope forward slowly, intense eye contact, no lip-sync`,
          },
          {
            role: "Titik Balik",
            vo: `Raka flipped the sheet face up, revealing a faint watermark timestamp proving neither of them was actually inside the archive room that Tuesday night.`,
            vis: `dramatic over-the-shoulder close-up as fingers flip the document revealing a faint glowing stamp under warm lamp light, camera pushing in smoothly`,
          },
          {
            role: "Klimaks",
            vo: `Suddenly footsteps echoed down the back corridor while the security monitor flickered, warning them someone else already knew they opened the sealed file together.`,
            vis: `fast dynamic tracking shot pivoting toward the shadowy back hallway doorway as warm light flickers sharply, urgent dramatic tension`,
          },
          {
            role: "Cliffhanger Menggantung",
            vo:
              script.cta.trim() ||
              `Right as Raka reached the steel handle, the hallway lock snapped shut from outside while a familiar voice whispered—wait until Episode ${ep + 1}.`,
            vis: `suspenseful closing close-up of a mysterious silhouette holding a brass key behind frosted glass before cutting to black, dramatic atmosphere`,
          },
        ]
      : [
          {
            role: "Hook Konflik",
            vo:
              script.hook.trim() ||
              `Tepat saat lampu kafe meredup karena hujan deras, Naya membeku menatap layar ponsel yang tiba-tiba memutar rekaman suara tiga tahun lalu.${revisionTail}`,
            vis: `${modelIdentityLock}dramatic opening shot inside the rain-streaked cafe as lead character freezes looking down at a glowing phone on the wooden table, no lip-sync`,
          },
          {
            role: "Reaksi & Emosi",
            vo: `Raka perlahan menurunkan payungnya di ambang pintu kaca, menyadari semua alasan yang dia susun sepanjang malam baru saja runtuh seketika.`,
            vis: `emotional close-up reaction shot showing tense eyes and stunned stillness under warm side window rim light, raindrops on coat shoulder, no lip-sync`,
          },
          {
            role: "Konflik Memanas",
            vo: `Alih-alih pergi meninggalkan meja, Naya mendorong amplop robek ke tengah dan menanyakan kenapa tanda tangan Raka tercantum paling bawah di berkas itu.`,
            vis: `medium tense shot across the wooden table as a hand slides a torn kraft envelope forward firmly, dramatic facial expressions, no lip-sync`,
          },
          {
            role: "Titik Balik",
            vo: `Raka membalik halaman terakhir berkas itu hingga tampak cap air tanggal yang membuktikan bukan dirinya yang berada di ruang arsip malam itu.`,
            vis: `dramatic over-the-shoulder close-up as fingers flip the page revealing a glowing faded watermark stamp under warm lamp light, smooth push-in`,
          },
          {
            role: "Klimaks",
            vo: `Mendadak langkah kaki berat terdengar dari lorong belakang bersamaan layar CCTV berkedip, menandakan ada orang ketiga yang mengawasi mereka sejak awal.`,
            vis: `dynamic tracking shot turning sharply toward the dim back corridor door as overhead warm bulb flickers, palpable climax tension`,
          },
          {
            role: "Cliffhanger Menggantung",
            vo:
              script.cta.trim() ||
              `Tepat ketika tangan Raka menyentuh gagang pintu besi, kunci berputar dari luar dan bayangan bertudung tersenyum dingin—bersambung ke Episode ${ep + 1}.`,
            vis: `cliffhanger close-up of a mysterious silhouette holding a spare brass key behind frosted corridor glass as shadows lengthen, dramatic freeze-hold`,
          },
        ];

    return dramaBeats.map((beat, idx) => {
      const sceneIndex = idx + 1;
      return {
        sceneIndex,
        timeWindow: defaultTimeWindow(sceneIndex, perSceneSec),
        roleLabel: beat.role,
        referenceType: resolveSceneReferenceType(sceneIndex, contentGoal, hasModelPhoto, productPhotoCount),
        visualPrompt: buildConsistentVisualPrompt(beat.vis, masterAnchor, sceneIndex, aspectRatio, genreId),
        voiceOverLine: beat.vo,
        durationSec: perSceneSec,
      };
    });
  }

  const productName = salesBrief?.productName.trim() || (isEnglish ? `featured ${niche} product` : `Produk Unggulan ${niche}`);
  const benefitText = salesBrief?.mainBenefitPromo.trim() || (isEnglish ? "fast reliable performance and warranty" : "proses cepat, praktis, dan bergaransi resmi");
  const problemText = salesBrief?.targetProblem.trim() || (isEnglish ? "everyday workflow friction at home" : "masalah harian yang bikin boros waktu");

  const middleBeats = contentGoal === "sales_affiliate"
    ? isEnglish
      ? [
          { role: "Problem & Solution", vo: `Stop wasting effort on outdated methods when you can immediately rely on ${productName} every morning.${revisionTail}`, vis: `${modelIdentityLock}candid B-roll of the same person picking up and inspecting ${productName} naturally indoors, no talking head, no lip-sync` },
          { role: "Product Demo", vo: `The standout reason creators love it is ${benefitText} without forcing you to spend extra money.`, vis: `${productLock}close-up B-roll demonstrating key feature of ${productName} highlighting ${benefitText} in motion, no lip-sync` },
          { role: "Real Proof", vo: "Take a closer look at this side-by-side difference before and after trying it on a real table.", vis: `${productLock}natural before-and-after B-roll comparison showing ${productName} solving ${problemText} smoothly on a sunlit table` },
          { role: "Daily Comfort", vo: "Every part of your daily routine instantly feels smoother, lighter, and way more predictable from day one.", vis: `${productLock}everyday candid B-roll showing comfortable stress-free daily use of ${productName} in warm window light` },
          { role: "Speed Test", vo: "Even during busy rush hours, the setup takes under a minute and keeps everything tidy on your desk.", vis: `${productLock}over-the-shoulder B-roll timing real fast everyday setup with ${productName}, focused hands` },
          { role: "Build Detail", vo: "Notice how solid the finish feels in hand so it holds up cleanly after weeks of regular use.", vis: `${productLock}macro B-roll panning gently across textures and craftsmanship of ${productName} in soft daylight` },
        ]
      : [
          { role: "Masalah & Solusi", vo: `Stop buang tenaga pakai cara lama yang ribet, sekarang kamu bisa langsung andalkan ${productName} setiap hari.${revisionTail}`, vis: `${modelIdentityLock}candid B-roll of the same person picking up and inspecting ${productName} naturally indoors, no talking head, no lip-sync` },
          { role: "Demonstrasi Produk", vo: `Yang bikin banyak orang langsung suka karena punya keunggulan nyata yaitu ${benefitText} tanpa keluar biaya besar.`, vis: `${productLock}candid close-up B-roll demonstrating key feature of ${productName} highlighting ${benefitText} during real use, no lip-sync` },
          { role: "Bukti Nyata", vo: "Coba lihat perbedaannya sebelum dan sesudah dipakai, cara pakainya super simpel dan hasilnya langsung rapi banget.", vis: `${productLock}natural before-and-after B-roll comparison showing ${productName} solving ${problemText} smoothly on a sunlit table` },
          { role: "Hasil Harian", vo: "Aktivitas harian jadi jauh lebih hemat waktu, lebih tenang, dan kualitasnya beneran terasa sejak hari pertama.", vis: `${productLock}everyday candid B-roll showing comfortable stress-free daily use of ${productName} at home` },
          { role: "Uji Praktis", vo: "Bahkan saat jadwal lagi padat-padatnya, alat ini tetap praktis dipakai dalam hitungan detik tanpa bikin berantakan.", vis: `${productLock}over-the-shoulder candid B-roll showing effortless everyday routine with ${productName}` },
          { role: "Detail Kualitas", vo: "Dari dekat juga kelihatan bahannya kokoh dan rapi, jadi awet dipakai jangka panjang di rumah.", vis: `${productLock}close-up B-roll gliding gently over authentic texture and durable details of ${productName}` },
        ]
    : isEnglish
    ? [
        { role: "Common Mistake", vo: `Most beginners in ${niche} stay stuck repeating old routines that burn time with very little payoff.${revisionTail}`, vis: `${modelIdentityLock}candid B-roll of the same person pausing during a busy routine related to ${niche}, natural daylight, no lip-sync` },
        { role: "Step 1", vo: "First, identify the real bottleneck behind your workflow before copying random trending shortcuts online.", vis: `natural over-the-shoulder B-roll showing hands setting up step one for ${niche} at a sunlit wooden desk, no lip-sync` },
        { role: "Step 2", vo: "Second, flip one core setting that immediately cuts friction and keeps your daily output crisp.", vis: `close-up candid B-roll of fingers adjusting settings cleanly in sunlit workspace lighting, no talking head` },
        { role: "Real Outcome", vo: "Stick with this simple adjustment for just one week and the improvement shows up almost immediately.", vis: `candid B-roll showing smooth organized workflow results in real life, relaxed natural motion, no lip-sync` },
        { role: "Pro Tip", vo: "Pair that habit with a quick two-minute evening reset so tomorrow morning starts completely stress-free.", vis: `wide candid B-roll tidying notes and smartphone beside a sunlit window, calm pacing, no lip-sync` },
        { role: "Key Proof", vo: "Even a side-by-side check proves how much smoother your results look without working any harder.", vis: `split-focus B-roll comparing messy notes vs clean tidy workspace result, natural 35mm depth of field` },
      ]
    : [
        { role: "Masalah Umum", vo: `Faktanya banyak pemula di topik ${niche} masih terjebak kebiasaan lama yang bikin tenaga habis tapi hasilnya lambat.${revisionTail}`, vis: `${modelIdentityLock}candid B-roll of the same person pausing during a busy daily routine related to ${niche}, natural daylight, no lip-sync` },
        { role: "Langkah 1", vo: "Langkah pertama yang wajib kamu ubah adalah mengenali akar masalahnya dulu sebelum asal meniru trik yang lagi ramai.", vis: `natural over-the-shoulder B-roll showing hands demonstrating the first practical step for ${niche} at a sunlit desk, no lip-sync` },
        { role: "Langkah 2", vo: "Kedua, langsung terapkan satu pengaturan inti yang paling berpengaruh supaya proses harianmu jauh lebih ringan.", vis: `close-up candid B-roll of fingers tapping a smartphone and adjusting settings cleanly in real-world room lighting, no lip-sync` },
        { role: "Hasil Nyata", vo: "Kalau dilakukan konsisten seminggu saja, perubahan hasilnya langsung kelihatan jelas dan kerjaanmu jauh lebih santai.", vis: `candid B-roll showing clear visible improvement and smooth workflow results in daily life, relaxed natural motion` },
        { role: "Tips Tambahan", vo: "Jangan lupa cek ulang dua menit sebelum mulai biar ritme harianmu tetap stabil tanpa hambatan kecil.", vis: `wide candid B-roll organizing workspace notes beside a sunlit window, natural motion, no lip-sync` },
        { role: "Perbandingan", vo: "Coba bandingkan langsung cara lama dengan trik ini—bedanya langsung terasa di hasil akhir yang rapi.", vis: `close-up B-roll showing tidy before-and-after workspace results, natural 35mm lighting` },
      ];

  const scenes: ScenePrompt[] = [];
  for (let i = 1; i <= safeCount; i++) {
    const timeWindow = defaultTimeWindow(i, 5);
    const refType = resolveSceneReferenceType(i, contentGoal, hasModelPhoto, productPhotoCount);

    if (i === 1) {
      scenes.push({
        sceneIndex: 1,
        timeWindow,
        roleLabel: "Hook",
        referenceType: refType,
        visualPrompt: buildConsistentVisualPrompt(
          `${modelIdentityLock}candid B-roll of a person reacting with genuine surprise while looking at a glowing smartphone screen on a sunlit desk, not speaking to camera, no lip-sync, topic: ${idea.title}`,
          masterAnchor,
          1,
          aspectRatio,
          genreId
        ),
        voiceOverLine:
          script.hook.trim() ||
          (isEnglish
            ? `Ever feel like your ${niche} results are stuck even after trying dozens of random tips?`
            : `Pernah nggak kamu merasa hasil di topik ${niche} masih mentok padahal sudah coba macam-macam cara?`),
        durationSec: 5,
      });
    } else if (i === safeCount) {
      scenes.push({
        sceneIndex: safeCount,
        timeWindow,
        roleLabel: "CTA",
        referenceType: refType,
        visualPrompt: buildConsistentVisualPrompt(
          `${modelIdentityLock}${productLock}candid lifestyle B-roll of the satisfied character smiling warmly and nodding convincingly while holding ${contentGoal === "sales_affiliate" ? productName : "a smartphone or notebook"} by a sunlit window, mouth closed, no lip-sync`,
          masterAnchor,
          safeCount,
          aspectRatio,
          genreId
        ),
        voiceOverLine:
          script.cta.trim() ||
          (isEnglish
            ? "Save this video right now, hit follow for more daily breakdowns, and comment what you want next!"
            : "Simpan video ini sekarang biar nggak lupa, tekan follow, lalu tulis di komentar poin mana yang mau kamu coba!"),
        durationSec: 5,
      });
    } else {
      const beat = middleBeats[(i - 2) % middleBeats.length];
      scenes.push({
        sceneIndex: i,
        timeWindow,
        roleLabel: `${beat.role}${i - 2 >= middleBeats.length ? ` #${i - 1}` : ""}`,
        referenceType: refType,
        visualPrompt: buildConsistentVisualPrompt(beat.vis, masterAnchor, i, aspectRatio, genreId),
        voiceOverLine: beat.vo,
        durationSec: 5,
      });
    }
  }

  return scenes;
}

export function buildSrtFromScenes(scenes: ScenePrompt[]): string {
  let cursor = 0;
  const fmt = (sec: number) => {
    const h = String(Math.floor(sec / 3600)).padStart(2, "0");
    const m = String(Math.floor((sec % 3600) / 60)).padStart(2, "0");
    const s = String(sec % 60).padStart(2, "0");
    return `${h}:${m}:${s},000`;
  };
  return scenes
    .map((sc, idx) => {
      const start = fmt(cursor);
      cursor += Math.max(5, sc.durationSec);
      const end = fmt(cursor);
      return `${idx + 1}\n${start} --> ${end}\n${sc.voiceOverLine}`;
    })
    .join("\n\n");
}

export function buildDemoCaptions(
  niche: string,
  idea: VideoIdea,
  contentGoal: ContentGoal = "education_viral",
  salesBrief?: SalesProductBrief,
  audienceTarget: AudienceTarget = "ID",
  genreId: StoryGenreId = "DRAMA_ID",
  dramaProfile?: DramaSeriesProfile
): CaptionOption[] {
  const tag = niche.toLowerCase().replace(/[^a-z0-9]/g, "") || "creator";
  const genre = getGenreDef(genreId);
  const genreTag = genre.label.toLowerCase().replace(/[^a-z0-9]/g, "") || "drama";

  if (contentGoal === "drama_series") {
    const ep = dramaProfile?.episodeNumber || 1;
    if (audienceTarget === "US") {
      return [
        {
          label: "Best Auto-Caption (English)",
          caption: `${idea.title}\nWait until that final second—who really had the spare key?!\nFollow & turn on notifications so you don't miss Episode ${ep + 1} tomorrow 👇`,
          hashtags: `#microdrama #${genreTag} #series #episode${ep} #cliffhanger #reels #shorts`,
        },
      ];
    }
    return [
      {
        label: "Caption Terbaik Otomatis",
        caption: `${idea.title}\nDetik terakhirnya bikin merinding—siapa sebenarnya yang pegang kunci itu?!\nFollow & nyalakan lonceng biar nggak ketinggalan Episode ${ep + 1} besok 👇`,
        hashtags: `#dramaseri #${genreTag} #episode${ep} #karyaflowai #fyp #reelsindo #shortsindonesia`,
      },
    ];
  }

  if (audienceTarget === "US") {
    if (contentGoal === "sales_affiliate") {
      const product = salesBrief?.productName.trim() || "Featured Gear";
      const benefit = salesBrief?.mainBenefitPromo.trim() || "Limited-time savings & warranty";
      const problem = salesBrief?.targetProblem.trim() || "daily frustration";
      return [
        {
          label: "Best Auto-Caption (English)",
          caption: `Tired of ${problem}? Upgrade your daily setup with ${product}!\n✅ ${benefit}\n✅ Easy, reliable, and built for everyday life\n\nLimited stock available—tap the link in bio today before the offer ends!`,
          hashtags: `#tiktokmademebuyit #reels #youtubeshorts #${tag} #musthave #dailyfinds`,
        },
      ];
    }
    return [
      {
        label: "Best Auto-Caption (English)",
        caption: `${idea.title} 👀 Save this so you can try it later! Step two is the one almost everyone overlooks—which part helped you most? Drop a comment below 👇`,
        hashtags: `#${tag} #fyp #reels #youtubeshorts #productivity #tipsandtricks`,
      },
    ];
  }

  if (contentGoal === "sales_affiliate") {
    const product = salesBrief?.productName.trim() || "Produk Pilihan";
    const benefit = salesBrief?.mainBenefitPromo.trim() || "Promo spesial & garansi resmi";
    const problem = salesBrief?.targetProblem.trim() || "masalah harian kamu";
    return [
      {
        label: "Caption Terbaik Otomatis",
        caption: `Capek sama ${problem}? Saatnya pindah ke ${product}!\n✅ ${benefit}\n✅ Praktis & terbukti aman\n\nStok promo hari ini terbatas—klik Keranjang Kuning / Link di Bio atau chat WA sekarang sebelum kehabisan!`,
        hashtags: `#keranjangkuning #racuntiktok #reelsfb #youtubeshorts #${tag} #promo`,
      },
    ];
  }

  return [
    {
      label: "Caption Terbaik Otomatis",
      caption: `${idea.title} 👀 Simpan dulu biar gampang dipraktekin! Poin kedua sering banget kelewat—menurutmu mana yang paling kepake? Tulis di komentar 👇`,
      hashtags: `#${tag} #karyaflowai #tipsindonesia #fyp #reelsindo #shortsindonesia`,
    },
  ];
}
