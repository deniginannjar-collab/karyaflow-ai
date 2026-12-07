export type ContentGoal = "education_viral" | "sales_affiliate";

export interface SalesProductBrief {
  productName: string;
  mainBenefitPromo: string;
  targetProblem: string;
}

export const CONTENT_GOALS: { id: ContentGoal; label: string }[] = [
  { id: "education_viral", label: "Konten Biasa (Edukasi & Viral)" },
  { id: "sales_affiliate", label: "Konten Jualan (Produk & Affiliate)" },
];

export interface VideoIdea {
  id: string;
  title: string;
  hookAngle: string;
  angleTag: string;
}

export interface VideoScript {
  hook: string;
  body: string;
  cta: string;
  selfCritiqueNote: string;
  estimatedSeconds: number;
  scenes?: ScenePrompt[];
  masterVisualAnchor?: string;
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

export function defaultTimeWindow(sceneIndex: number): string {
  switch (sceneIndex) {
    case 1:
      return "00:00 - 00:05";
    case 2:
      return "00:05 - 00:10";
    case 3:
      return "00:10 - 00:15";
    case 4:
      return "00:15 - 00:20";
    case 5:
      return "00:20 - 00:25";
    default:
      return "00:25 - 00:30";
  }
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
  { stepNumber: 1, title: "Ide", description: "5 ide video dikirim tiap pagi", isHumanCheckpoint: false },
  { stepNumber: 2, title: "Pilih ide", description: "Ide #1 dipilih otomatis dalam 1 detik", isHumanCheckpoint: false },
  { stepNumber: 3, title: "Naskah", description: "Ditulis lalu diperiksa sendiri oleh AI", isHumanCheckpoint: false },
  { stepNumber: 4, title: "Cek naskah", description: "Tombol setuju atau ulang", isHumanCheckpoint: true },
  { stepNumber: 5, title: "Produksi", description: "Meta AI video 9:16 + suara & teks", isHumanCheckpoint: false },
  { stepNumber: 6, title: "Cek video", description: "Tonton dulu sebelum tayang", isHumanCheckpoint: true },
  { stepNumber: 7, title: "Posting", description: "Jadwal 06:00 • 13:00 • 18:00 WIB", isHumanCheckpoint: false },
  { stepNumber: 8, title: "Analisa", description: "Hasilnya dicatat untuk ide berikutnya", isHumanCheckpoint: false },
];

export const NICHE_PRESETS = [
  "Teknologi & HP",
  "Motivasi & Bisnis",
  "Fakta Unik",
  "Custom Niche",
] as const;

export function buildDemoIdeas(
  niche: string,
  insights: AnalyticsInsight[],
  contentGoal: ContentGoal = "education_viral",
  salesBrief?: SalesProductBrief
): VideoIdea[] {
  const hint = insights[0] ? ` (Lanjutan '${insights[0].ideaTitle}')` : "";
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
      },
      {
        id: "idea_2",
        title: `Review Jujur ${product} Setelah Pemakaian Nyata`,
        hookAngle: `Awalnya ragu, tapi pas tahu ${benefit} langsung nggak mau ganti!`,
        angleTag: "Review Jujur",
      },
      {
        id: "idea_3",
        title: `Sebelum vs Sesudah Pakai ${product}: Bedanya Kelihatan Banget`,
        hookAngle: `Lihat perbandingan langsung sebelum dan sesudah pakai ${product} dalam 15 detik!`,
        angleTag: "Sebelum vs Sesudah",
      },
      {
        id: "idea_4",
        title: `Demo & Unboxing ${product} — Sekeren Ini Ternyata!`,
        hookAngle: `Baru datang langsung kita tes fitur utamanya: beneran ${benefit}!`,
        angleTag: "Unboxing / Demo",
      },
      {
        id: "idea_5",
        title: `Promo Terbatas ${product}: Jangan Sampai Kehabisan Hari Ini`,
        hookAngle: `Khusus hari ini lagi ada ${benefit}—cek keranjang sebelum stok habis!`,
        angleTag: "Promo Terbatas",
      },
    ];
  }

  if (niche.toLowerCase().includes("teknologi")) {
    return [
      { id: "idea_1", title: `3 Setting HP Android yang Bikin Baterai Awet 2x Lipat${hint}`, hookAngle: "Jangan charger sembarangan sebelum cek 1 menu tersembunyi ini!", angleTag: "Tutorial Cepat" },
      { id: "idea_2", title: "HP Rp2 Jutaan vs Flagship: Kamera Malamnya Bikin Kaget", hookAngle: "Tes langsung di minim cahaya—hasilnya hampir nggak kelihatan beda!", angleTag: "Perbandingan" },
      { id: "idea_3", title: "Cara Hapus File Sampah Tersembunyi Tanpa Aplikasi Tambahan", hookAngle: "Memori penuh padahal foto sedikit? Ini biang keroknya.", angleTag: "Edukasi" },
      { id: "idea_4", title: "Fitur AI Gratis di HP yang Jarang Dipakai Padahal Keren", hookAngle: "Cukup 10 detik ubah foto biasa jadi kualitas studio.", angleTag: "Tips AI" },
      { id: "idea_5", title: "Kesalahan Fatal Saat Beli Kabel Charger Murah", hookAngle: "Bukan cuma lambat, komponen ini yang diam-diam rusak duluan.", angleTag: "Mitos vs Fakta" },
    ];
  }
  if (niche.toLowerCase().includes("motivasi")) {
    return [
      { id: "idea_1", title: `Aturan 15 Menit Sehari untuk Bangun Bisnis Sampingan${hint}`, hookAngle: "Nggak perlu resign dulu—mulai dari 15 menit setelah kerja.", angleTag: "Strategi" },
      { id: "idea_2", title: "Kenapa Bisnis Kecil Ramai Tapi Untungnya Tipis?", hookAngle: "Omzet gede belum tentu cuan kalau 1 pos biaya ini bocor.", angleTag: "Studi Kasus" },
      { id: "idea_3", title: "3 Kalimat Closing yang Bikin Pembeli Nggak Jadi Nunda", hookAngle: "Ganti kata 'tertarik?' dengan pertanyaan sederhana ini.", angleTag: "Sales Script" },
      { id: "idea_4", title: "Cara Mulai Konten Jualan Meski Masih Malu di Depan Kamera", hookAngle: "Format tanpa wajah ini justru paling gampang tembus FYP.", angleTag: "Pemula" },
      { id: "idea_5", title: "Kebiasaan Pagi Pengusaha Konsisten Tanpa Burnout", hookAngle: "Bukan bangun jam 4 pagi, tapi fokus di 1 hal terpenting.", angleTag: "Mindset" },
    ];
  }
  return [
    { id: "idea_1", title: `Fakta Unik ${niche} yang Baru Terungkap Tahun Ini${hint}`, hookAngle: "99% orang masih percaya versi lamanya, padahal faktanya begini!", angleTag: "Fakta Unik" },
    { id: "idea_2", title: `3 Rahasia Kecil di Balik ${niche} Sehari-hari`, hookAngle: "Hal sepele yang sering kamu lihat tiap hari ternyata punya fungsi ini.", angleTag: "Edukasi" },
    { id: "idea_3", title: `Kenapa ${niche} Bisa Viral Cepat di Awal Bulan?`, hookAngle: "Pola sederhana ini dipakai kreator top buat narik penonton baru.", angleTag: "Analisis" },
    { id: "idea_4", title: `Eksperimen Singkat 30 Detik Seputar ${niche}`, hookAngle: "Kita buktikan langsung apakah trik ini beneran berhasil.", angleTag: "Eksperimen" },
    { id: "idea_5", title: `Mitos vs Fakta ${niche} yang Sering Bikin Salah Paham`, hookAngle: "Jangan langsung percaya sebelum dengar penjelasan singkat ini.", angleTag: "Mitos vs Fakta" },
  ];
}

export function buildDemoScript(
  niche: string,
  idea: VideoIdea,
  revisionNote?: string,
  contentGoal: ContentGoal = "education_viral",
  salesBrief?: SalesProductBrief,
  refs?: ProductionReferenceSummary
): VideoScript {
  const rev = revisionNote?.trim() ? ` (${revisionNote.trim()})` : "";
  const isSales = contentGoal === "sales_affiliate";
  const product = salesBrief?.productName.trim() || `Produk Unggulan ${niche}`;
  const problem = salesBrief?.targetProblem.trim() || "masalah harian yang bikin boros waktu";

  const draftHook = isSales
    ? `${idea.hookAngle} Kalau kamu sering kesal gara-gara ${problem}, tonton video singkat ini sampai selesai.`
    : `${idea.hookAngle} Banyak orang belum sadar kalau kebiasaan kecil di topik ${niche} ini sering bikin rugi.`;

  const draftCta = isSales
    ? "Mumpung promo hari ini masih aktif dan stoknya aman, buruan klik Keranjang Kuning atau hubungi link bio sekarang!"
    : "Simpan video ini sekarang biar nggak lupa, tekan follow, lalu tulis di komentar poin mana yang mau kamu coba!";

  const selfCritiqueNote = isSales
    ? `AI Copywriter: Naskah lengkap 6 Scene × 5 detik = 30 detik dengan dialog VO 11–16 kata per adegan & prompt visual Meta AI fotorealistik (${product}).`
    : "AI Editor: Naskah lengkap 6 Scene × 5 detik = 30 detik; setiap adegan memiliki dialog VO natural 11–16 kata dan prompt B-Roll sinematik.";

  const baseScript: VideoScript = {
    hook: draftHook,
    body: "",
    cta: draftCta,
    selfCritiqueNote,
    estimatedSeconds: 30,
  };

  const scenes = buildDemoScenes(niche, idea, baseScript, contentGoal, salesBrief, refs, rev);
  return {
    hook: scenes[0].voiceOverLine,
    body: scenes.slice(1, 5).map((s) => s.voiceOverLine).join(" "),
    cta: scenes[5].voiceOverLine,
    selfCritiqueNote,
    estimatedSeconds: 30,
    scenes,
    masterVisualAnchor: DEFAULT_MASTER_VISUAL_ANCHOR,
  };
}

export const PHOTOREALISTIC_KEYWORDS =
  "Photorealistic raw candid footage, real Indonesian person, natural skin texture with pores, shot on 35mm lens, natural lighting, slight handheld camera movement, 4k realistic video, no 3D render, no cartoon, no CGI";

export const DEFAULT_MASTER_VISUAL_ANCHOR =
  "Indonesian young person in early 20s, short textured black hair, wearing a clean navy blue crewneck t-shirt and dark grey chinos, seated in a warm sunlit modern minimalist Indonesian workspace with light wooden desk and indoor green plant, natural warm daylight from side window, 35mm lens, candid angle";

export function ensurePhotorealisticPrompt(prompt: string): string {
  const cleaned = prompt.trim();
  if (cleaned.toLowerCase().includes("photorealistic raw candid footage")) {
    return cleaned;
  }
  const base = cleaned.endsWith(",") ? cleaned.slice(0, -1).trim() : cleaned;
  return `${base}, ${PHOTOREALISTIC_KEYWORDS}`;
}

export function buildConsistentVisualPrompt(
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

export function buildDemoScenes(
  niche: string,
  idea: VideoIdea,
  script: VideoScript,
  contentGoal: ContentGoal = "education_viral",
  salesBrief?: SalesProductBrief,
  refs?: ProductionReferenceSummary,
  revisionTail = ""
): ScenePrompt[] {
  const hasModelPhoto = Boolean(refs?.hasModelPhoto);
  const productPhotoCount = refs?.productPhotoCount ?? 0;
  const hasProduct = contentGoal === "sales_affiliate" && productPhotoCount > 0;
  const masterAnchor = script.masterVisualAnchor?.trim() || DEFAULT_MASTER_VISUAL_ANCHOR;

  const modelIdentityLock = hasModelPhoto
    ? "Use attached Model reference photo — maintain exact same face, hairstyle, skin tone, and character identity, "
    : "";
  const productLock = hasProduct
    ? "Use attached real Product reference photo(s) — preserve 100% original shape, color, texture, and packaging without distortion, "
    : "";

  if (contentGoal === "sales_affiliate") {
    const productId = salesBrief?.productName.trim() || `Produk Unggulan ${niche}`;
    const benefitId = salesBrief?.mainBenefitPromo.trim() || "proses cepat, praktis, dan bergaransi resmi";
    const problemId = salesBrief?.targetProblem.trim() || "masalah harian yang bikin boros waktu";

    const productEn = salesBrief?.productName.trim() || "featured consumer product";
    const benefitEn = salesBrief?.mainBenefitPromo.trim() || "fast guaranteed result";
    const problemEn = salesBrief?.targetProblem.trim() || "daily issue with a device at home";
    return [
      {
        sceneIndex: 1,
        timeWindow: "00:00 - 00:05",
        roleLabel: "Hook",
        referenceType: resolveSceneReferenceType(1, contentGoal, hasModelPhoto, productPhotoCount),
        visualPrompt: buildConsistentVisualPrompt(
          `${modelIdentityLock}candid B-roll action of a person looking at a smartphone screen with a surprised and frustrated expression while experiencing problem: ${problemEn}, not speaking to camera, no talking head, no lip-sync`,
          masterAnchor,
          1
        ),
        voiceOverLine:
          script.hook.trim() ||
          `Masih sering pusing gara-gara ${problemId} tiap hari? Coba deh lihat cara paling gampang buat beresin masalah ini.`,
        durationSec: 5,
      },
      {
        sceneIndex: 2,
        timeWindow: "00:05 - 00:10",
        roleLabel: "Masalah & Solusi",
        referenceType: resolveSceneReferenceType(2, contentGoal, hasModelPhoto, productPhotoCount),
        visualPrompt: buildConsistentVisualPrompt(
          `${modelIdentityLock}candid B-roll of the same person picking up and inspecting ${productEn} naturally indoors, not speaking to camera, no talking head, no lip-sync`,
          masterAnchor,
          2
        ),
        voiceOverLine: `Stop buang tenaga pakai cara lama yang ribet, sekarang kamu bisa langsung andalkan ${productId} setiap hari.${revisionTail}`,
        durationSec: 5,
      },
      {
        sceneIndex: 3,
        timeWindow: "00:10 - 00:15",
        roleLabel: "Demonstrasi Produk",
        referenceType: resolveSceneReferenceType(3, contentGoal, hasModelPhoto, productPhotoCount),
        visualPrompt: buildConsistentVisualPrompt(
          `${productLock}candid close-up B-roll demonstrating key feature of ${productEn} highlighting ${benefitEn} during real everyday use, focused hands in motion, no talking head, no lip-sync`,
          masterAnchor,
          3
        ),
        voiceOverLine: `Yang bikin banyak orang langsung suka karena punya keunggulan nyata yaitu ${benefitId} tanpa harus keluar biaya besar.`,
        durationSec: 5,
      },
      {
        sceneIndex: 4,
        timeWindow: "00:15 - 00:20",
        roleLabel: "Bukti Nyata",
        referenceType: resolveSceneReferenceType(4, contentGoal, hasModelPhoto, productPhotoCount),
        visualPrompt: buildConsistentVisualPrompt(
          `${productLock}natural before-and-after B-roll comparison showing ${productEn} solving ${problemEn} smoothly and cleanly on a sunlit table, person focused on task without speaking to camera`,
          masterAnchor,
          4
        ),
        voiceOverLine: "Coba lihat perbedaannya sebelum dan sesudah dipakai, cara pakainya super simpel dan hasilnya langsung kelihatan rapi banget.",
        durationSec: 5,
      },
      {
        sceneIndex: 5,
        timeWindow: "00:20 - 00:25",
        roleLabel: "Hasil Harian",
        referenceType: resolveSceneReferenceType(5, contentGoal, hasModelPhoto, productPhotoCount),
        visualPrompt: buildConsistentVisualPrompt(
          `${productLock}everyday candid B-roll showing comfortable stress-free daily use of ${productEn} at home, warm natural window daylight, no talking head, no lip-sync`,
          masterAnchor,
          5
        ),
        voiceOverLine: "Aktivitas harian jadi jauh lebih hemat waktu, lebih tenang, dan kualitasnya beneran terasa sejak pemakaian hari pertama.",
        durationSec: 5,
      },
      {
        sceneIndex: 6,
        timeWindow: "00:25 - 00:30",
        roleLabel: "CTA",
        referenceType: resolveSceneReferenceType(6, contentGoal, hasModelPhoto, productPhotoCount),
        visualPrompt: buildConsistentVisualPrompt(
          `${modelIdentityLock}${productLock}candid lifestyle B-roll of the satisfied character smiling warmly and convincingly while holding ${productEn} comfortably by a window, mouth closed without talking to camera, no lip-sync`,
          masterAnchor,
          6
        ),
        voiceOverLine:
          script.cta.trim() ||
          "Mumpung promo hari ini masih aktif dan stoknya aman, buruan klik Keranjang Kuning atau hubungi link bio sekarang!",
        durationSec: 5,
      },
    ];
  }

  return [
    {
      sceneIndex: 1,
      timeWindow: "00:00 - 00:05",
      roleLabel: "Hook",
      referenceType: resolveSceneReferenceType(1, contentGoal, hasModelPhoto, productPhotoCount),
      visualPrompt: buildConsistentVisualPrompt(
        `${modelIdentityLock}candid B-roll of a person reacting with genuine surprise while looking down at a glowing smartphone screen on a wooden desk in an Indonesian home, not talking to camera, no talking head, no lip-sync, topic: ${idea.title}`,
        masterAnchor,
        1
      ),
      voiceOverLine:
        script.hook.trim() ||
        `Pernah nggak kamu merasa hasil di topik ${niche} masih mentok padahal sudah coba macam-macam cara setiap hari?`,
      durationSec: 5,
    },
    {
      sceneIndex: 2,
      timeWindow: "00:05 - 00:10",
      roleLabel: "Masalah Umum",
      referenceType: resolveSceneReferenceType(2, contentGoal, hasModelPhoto, productPhotoCount),
      visualPrompt: buildConsistentVisualPrompt(
        `${modelIdentityLock}candid B-roll of the same person pausing during a busy daily routine related to ${niche} and noticing a common mistake, natural indoor daylight, no talking head, no lip-sync`,
        masterAnchor,
        2
      ),
      voiceOverLine: `Faktanya banyak pemula di topik ${niche} masih terjebak kebiasaan lama yang bikin tenaga habis tapi hasilnya lambat.${revisionTail}`,
      durationSec: 5,
    },
    {
      sceneIndex: 3,
      timeWindow: "00:10 - 00:15",
      roleLabel: "Langkah 1",
      referenceType: resolveSceneReferenceType(3, contentGoal, hasModelPhoto, productPhotoCount),
      visualPrompt: buildConsistentVisualPrompt(
        `natural over-the-shoulder B-roll showing hands demonstrating the first practical step for ${niche} at a sunlit wooden desk, no talking head, no lip-sync`,
        masterAnchor,
        3
      ),
      voiceOverLine: "Langkah pertama yang wajib kamu ubah adalah mengenali akar masalahnya dulu sebelum asal meniru trik yang lagi ramai.",
      durationSec: 5,
    },
    {
      sceneIndex: 4,
      timeWindow: "00:15 - 00:20",
      roleLabel: "Langkah 2",
      referenceType: resolveSceneReferenceType(4, contentGoal, hasModelPhoto, productPhotoCount),
      visualPrompt: buildConsistentVisualPrompt(
        `close-up candid B-roll of fingers tapping a smartphone and adjusting settings cleanly in real-world Indonesian room lighting, focused action without speaking to camera`,
        masterAnchor,
        4
      ),
      voiceOverLine: "Kedua, langsung terapkan satu pengaturan inti yang paling berpengaruh supaya proses harianmu jadi jauh lebih cepat dan ringan.",
      durationSec: 5,
    },
    {
      sceneIndex: 5,
      timeWindow: "00:20 - 00:25",
      roleLabel: "Hasil Nyata",
      referenceType: resolveSceneReferenceType(5, contentGoal, hasModelPhoto, productPhotoCount),
      visualPrompt: buildConsistentVisualPrompt(
        `candid B-roll showing clear visible improvement and smooth workflow results in daily Indonesian life, relaxed natural motion, no talking head, no lip-sync`,
        masterAnchor,
        5
      ),
      voiceOverLine: "Kalau dilakukan konsisten seminggu saja, perubahan hasilnya langsung kelihatan jelas dan kerjaanmu terasa jauh lebih santai.",
      durationSec: 5,
    },
    {
      sceneIndex: 6,
      timeWindow: "00:25 - 00:30",
      roleLabel: "CTA",
      referenceType: resolveSceneReferenceType(6, contentGoal, hasModelPhoto, productPhotoCount),
      visualPrompt: buildConsistentVisualPrompt(
        `${modelIdentityLock}candid B-roll of the satisfied person smiling warmly and nodding convincingly while holding a smartphone or notebook by a sunlit window, mouth closed without talking to camera, no lip-sync`,
        masterAnchor,
        6
      ),
      voiceOverLine:
        script.cta.trim() ||
        "Simpan video ini sekarang biar nggak lupa, tekan follow, lalu tulis di komentar poin mana yang mau kamu coba!",
      durationSec: 5,
    },
  ];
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
  salesBrief?: SalesProductBrief
): CaptionOption[] {
  const tag = niche.toLowerCase().replace(/[^a-z0-9]/g, "");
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
