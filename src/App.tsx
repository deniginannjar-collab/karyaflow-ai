import { useEffect, useMemo, useRef, useState } from "react";
import {
  AlarmClock,
  BellRing,
  Check,
  ChevronDown,
  ChevronUp,
  Code2,
  Copy,
  Download,
  ExternalLink,
  Eye,
  EyeOff,
  FolderCheck,
  Image as ImageIcon,
  Lock,
  Maximize2,
  Package,
  Play,
  RefreshCw,
  Share2,
  Square,
  User,
  Volume2,
  X,
} from "lucide-react";
import {
  AnalyticsInsight,
  CONTENT_GOALS,
  CaptionOption,
  ContentGoal,
  DAILY_SCHEDULE_SLOTS,
  NICHE_PRESETS,
  SOCIAL_PLATFORMS,
  SalesProductBrief,
  ScenePrompt,
  ScheduleSlotDef,
  SocialPlatformDef,
  VideoIdea,
  VideoScript,
  WORKFLOW_STEPS,
  DEFAULT_MASTER_VISUAL_ANCHOR,
  buildConsistentVisualPrompt,
  buildDemoCaptions,
  buildDemoIdeas,
  buildDemoScenes,
  buildDemoScript,
  buildSrtFromScenes,
  defaultTimeWindow,
} from "./data/demoStudioData";

interface AndroidFileEntry {
  path: string;
  content: string;
}

interface SlotStatusEntry {
  statusText: string;
  lastTriggeredLabel: string;
  webhookSent: boolean;
}

interface StudioState {
  contentGoal: ContentGoal;
  salesBrief: SalesProductBrief;
  nichePreset: string;
  customNiche: string;
  isDemoMode: boolean;
  autoSelectBestIdea: boolean;
  scheduleAutoUploadEnabled: boolean;
  webhookUrl: string;
  slotStatuses: Record<number, SlotStatusEntry>;
  activeStep: number;
  ideas: VideoIdea[];
  selectedIdea: VideoIdea | null;
  script: VideoScript | null;
  scenes: ScenePrompt[];
  srtContent: string;
  downloadedScenes: number[];
  finalVideoFileName: string | null;
  autoDriveBackup: boolean;
  driveFolderName: string;
  captions: CaptionOption[];
  insights: AnalyticsInsight[];
}

const STORAGE_KEY = "karyaflow_studio_state_v1";

const DEFAULT_SLOT_STATUSES: Record<number, SlotStatusEntry> = {
  1: { statusText: "Siap Tayang", lastTriggeredLabel: "", webhookSent: false },
  2: { statusText: "Siap Tayang", lastTriggeredLabel: "", webhookSent: false },
  3: { statusText: "Siap Tayang", lastTriggeredLabel: "", webhookSent: false },
};

const DEFAULT_STUDIO_STATE: StudioState = {
  contentGoal: "education_viral",
  salesBrief: {
    productName: "",
    mainBenefitPromo: "",
    targetProblem: "",
  },
  nichePreset: "Teknologi & HP",
  customNiche: "Kuliner UMKM & Resep Kilat",
  isDemoMode: true,
  autoSelectBestIdea: true,
  scheduleAutoUploadEnabled: true,
  webhookUrl: "",
  slotStatuses: DEFAULT_SLOT_STATUSES,
  activeStep: 1,
  ideas: [],
  selectedIdea: null,
  script: null,
  scenes: [],
  srtContent: "",
  downloadedScenes: [],
  finalVideoFileName: null,
  autoDriveBackup: false,
  driveFolderName: "Belum dipilih",
  captions: [],
  insights: [],
};

function loadInitialState(): StudioState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<StudioState>;
      return {
        ...DEFAULT_STUDIO_STATE,
        ...parsed,
        slotStatuses: {
          ...DEFAULT_SLOT_STATUSES,
          ...(parsed.slotStatuses ?? {}),
        },
      };
    }
  } catch {
    // Ignore malformed local storage
  }
  return DEFAULT_STUDIO_STATE;
}

interface RefPhotoItem {
  id: string;
  name: string;
  dataUrl: string;
}

const REF_PHOTOS_STORAGE_KEY = "karyaflow_ref_photos_v1";

function loadInitialRefPhotos(): { modelPhoto: RefPhotoItem | null; productPhotos: RefPhotoItem[] } {
  try {
    const raw = localStorage.getItem(REF_PHOTOS_STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as {
        modelPhoto?: RefPhotoItem | null;
        productPhotos?: RefPhotoItem[];
      };
      return {
        modelPhoto: parsed.modelPhoto ?? null,
        productPhotos: Array.isArray(parsed.productPhotos) ? parsed.productPhotos.slice(0, 3) : [],
      };
    }
  } catch {
    // Ignore malformed ref storage
  }
  return { modelPhoto: null, productPhotos: [] };
}

const META_LOGIN_STORAGE_KEY = "karyaflow_meta_local_creds_v1";

function loadInitialMetaLogin(): { email: string; password: string } {
  try {
    const raw = localStorage.getItem(META_LOGIN_STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as { email?: string; password?: string };
      return {
        email: typeof parsed.email === "string" ? parsed.email : "",
        password: typeof parsed.password === "string" ? parsed.password : "",
      };
    }
  } catch {
    // Ignore malformed local storage
  }
  return { email: "", password: "" };
}

function resizeImageToDataUrl(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error("Gagal membaca file gambar."));
    reader.onload = () => {
      const src = typeof reader.result === "string" ? reader.result : "";
      if (!src) {
        reject(new Error("Data gambar kosong."));
        return;
      }
      const img = new Image();
      img.onload = () => {
        const maxSide = 480;
        const scale = Math.min(1, maxSide / Math.max(img.width, img.height));
        const canvas = document.createElement("canvas");
        canvas.width = Math.max(1, Math.round(img.width * scale));
        canvas.height = Math.max(1, Math.round(img.height * scale));
        const ctx = canvas.getContext("2d");
        if (!ctx) {
          resolve(src);
          return;
        }
        ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
        resolve(canvas.toDataURL("image/jpeg", 0.82));
      };
      img.onerror = () => resolve(src);
      img.src = src;
    };
    reader.readAsDataURL(file);
  });
}

export default function App() {
  const initialRefs = useMemo(() => loadInitialRefPhotos(), []);
  const initialMetaLogin = useMemo(() => loadInitialMetaLogin(), []);
  const [viewMode, setViewMode] = useState<"studio" | "android">("studio");
  const [state, setState] = useState<StudioState>(loadInitialState);
  const [revisionNote, setRevisionNote] = useState("");
  const [isLoading, setIsLoading] = useState(false);
  const [loadingMsg, setLoadingMsg] = useState("");
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [isSpeaking, setIsSpeaking] = useState(false);
  const [isFullScreenMeta, setIsFullScreenMeta] = useState(false);
  const [showMetaControls, setShowMetaControls] = useState(true);
  const [isZoomed70, setIsZoomed70] = useState(false);
  const [activeMetaScene, setActiveMetaScene] = useState(1);
  const [metaProgress, setMetaProgress] = useState(0);
  const [autoRunning, setAutoRunning] = useState(false);
  const [isAutoLoginExpanded, setIsAutoLoginExpanded] = useState(false);
  const [metaLoginEmail, setMetaLoginEmail] = useState(initialMetaLogin.email);
  const [metaLoginPassword, setMetaLoginPassword] = useState(initialMetaLogin.password);
  const [metaEmailInput, setMetaEmailInput] = useState(initialMetaLogin.email);
  const [metaPasswordInput, setMetaPasswordInput] = useState(initialMetaLogin.password);
  const [showMetaPassword, setShowMetaPassword] = useState(false);
  const [isMergingFinal, setIsMergingFinal] = useState(false);
  const [captionAutoCopied, setCaptionAutoCopied] = useState(false);
  const [triggeringSlotNum, setTriggeringSlotNum] = useState<number | null>(null);
  const [selectedClipScene, setSelectedClipScene] = useState<number>(1);
  const [viewsInput, setViewsInput] = useState("");
  const [likesInput, setLikesInput] = useState("");
  const [notesInput, setNotesInput] = useState("");
  const [modelPhoto, setModelPhoto] = useState<RefPhotoItem | null>(initialRefs.modelPhoto);
  const [productPhotos, setProductPhotos] = useState<RefPhotoItem[]>(initialRefs.productPhotos);
  const modelPhotoInputRef = useRef<HTMLInputElement | null>(null);
  const productPhotosInputRef = useRef<HTMLInputElement | null>(null);

  const [androidFiles, setAndroidFiles] = useState<AndroidFileEntry[]>([]);
  const [selectedFilePath, setSelectedFilePath] = useState<string>("");
  const [copiedCode, setCopiedCode] = useState(false);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch {
      // Ignore storage quota issues
    }
  }, [state]);

  useEffect(() => {
    try {
      localStorage.setItem(
        REF_PHOTOS_STORAGE_KEY,
        JSON.stringify({ modelPhoto, productPhotos })
      );
    } catch {
      // Ignore storage quota issues
    }
  }, [modelPhoto, productPhotos]);

  useEffect(() => {
    if (viewMode === "android" && androidFiles.length === 0) {
      fetch("/api/android-files")
        .then((res) => res.json())
        .then((payload) => {
          const list = (payload.files ?? []) as AndroidFileEntry[];
          setAndroidFiles(list);
          if (list.length > 0) {
            setSelectedFilePath(list[0].path);
          }
        })
        .catch(() => {
          setErrorMsg("Gagal memuat daftar file Kotlin Android.");
        });
    }
  }, [viewMode, androidFiles.length]);

  const effectiveNiche = useMemo(() => {
    if (state.nichePreset === "Custom Niche") {
      return state.customNiche.trim() || "Teknologi & HP";
    }
    return state.nichePreset;
  }, [state.nichePreset, state.customNiche]);

  const activeStepDef = WORKFLOW_STEPS.find((s) => s.stepNumber === state.activeStep) ?? WORKFLOW_STEPS[0];

  async function callStudioApi<T>(payload: Record<string, unknown>, demoFallback: () => T): Promise<T> {
    if (state.isDemoMode) {
      await new Promise((r) => setTimeout(r, 400));
      return demoFallback();
    }
    const res = await fetch("/api/studio/generate", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    });
    const json = await res.json();
    if (!res.ok) {
      throw new Error(json.error || "Terjadi kesalahan saat memanggil Gemini API.");
    }
    return json.data as T;
  }

  async function handleStartDailyCycle() {
    setErrorMsg(null);
    setStatusMsg(null);
    setIsLoading(true);
    setLoadingMsg(`Karyawan AI sedang meriset 5 ide video (${effectiveNiche})...`);
    try {
      const insightSummary = state.insights
        .slice(0, 3)
        .map((i) => `- ${i.ideaTitle}: ${i.views} views, ${i.likes} likes (${i.notes})`)
        .join("\n");

      const ideas = await callStudioApi<VideoIdea[]>(
        {
          action: "ideas",
          niche: effectiveNiche,
          contentGoal: state.contentGoal,
          salesBrief: state.salesBrief,
          insightContext: insightSummary,
        },
        () => buildDemoIdeas(effectiveNiche, state.insights, state.contentGoal, state.salesBrief)
      );

      setAutoRunning(false);
      setActiveMetaScene(1);
      setSelectedClipScene(1);
      setState((prev) => ({
        ...prev,
        activeStep: 2,
        ideas,
        selectedIdea: null,
        script: null,
        scenes: [],
        srtContent: "",
        downloadedScenes: [],
        finalVideoFileName: null,
        captions: [],
      }));

      if (state.autoSelectBestIdea && ideas.length > 0) {
        const bestIdea = ideas[0];
        const referenceSummary = {
          hasModelPhoto: modelPhoto !== null,
          productPhotoCount: state.contentGoal === "sales_affiliate" ? productPhotos.length : 0,
        };
        setStatusMsg("5 ide siap. Auto-Pilih Ide memilih Ide #1 dalam 1 detik...");
        setLoadingMsg("Auto-Pilih Ide: memilih Ide #1 (skor viral tertinggi)...");
        await new Promise((r) => setTimeout(r, 1000));
        setState((prev) => ({ ...prev, selectedIdea: bestIdea, activeStep: 3 }));
        setLoadingMsg("Langkah 2 selesai · Menulis & memeriksa naskah (Langkah 3)...");
        const script = await callStudioApi<VideoScript>(
          {
            action: "script",
            niche: effectiveNiche,
            contentGoal: state.contentGoal,
            salesBrief: state.salesBrief,
            idea: bestIdea,
            referenceSummary,
          },
          () =>
            buildDemoScript(
              effectiveNiche,
              bestIdea,
              undefined,
              state.contentGoal,
              state.salesBrief,
              referenceSummary
            )
        );
        setState((prev) => ({
          ...prev,
          selectedIdea: bestIdea,
          script,
          activeStep: 4,
        }));
        setStatusMsg("Ide #1 dipilih otomatis & naskah selesai diperiksa AI. Menunggu persetujuanmu di Langkah 4.");
      } else {
        setStatusMsg("5 ide video siap dipilih di Langkah 2.");
      }
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Gagal menghasilkan ide.");
    } finally {
      setIsLoading(false);
    }
  }

  async function handleSelectIdea(idea: VideoIdea, customNote?: string) {
    setErrorMsg(null);
    setStatusMsg(null);
    setIsLoading(true);
    setLoadingMsg("Menulis naskah 30 detik (6 Scene × 5 detik) lalu diperiksa mandiri oleh AI...");
    setState((prev) => ({ ...prev, selectedIdea: idea, activeStep: 3 }));
    const referenceSummary = {
      hasModelPhoto: modelPhoto !== null,
      productPhotoCount: state.contentGoal === "sales_affiliate" ? productPhotos.length : 0,
    };
    try {
      const script = await callStudioApi<VideoScript>(
        {
          action: "script",
          niche: effectiveNiche,
          contentGoal: state.contentGoal,
          salesBrief: state.salesBrief,
          idea,
          revisionNote: customNote,
          referenceSummary,
        },
        () =>
          buildDemoScript(
            effectiveNiche,
            idea,
            customNote,
            state.contentGoal,
            state.salesBrief,
            referenceSummary
          )
      );
      setState((prev) => ({
        ...prev,
        selectedIdea: idea,
        script,
        activeStep: 4,
      }));
      setStatusMsg("Naskah selesai diperiksa AI. Menunggu persetujuanmu di Langkah 4.");
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Gagal membuat naskah.");
    } finally {
      setIsLoading(false);
    }
  }

  function handleUpdateScriptScene(
    sceneIndex: number,
    field: "voiceOverLine" | "visualPrompt",
    value: string
  ) {
    setState((prev) => {
      if (!prev.script || !prev.script.scenes || prev.script.scenes.length === 0) {
        return prev;
      }
      const updatedScenes = prev.script.scenes.map((sc) =>
        sc.sceneIndex === sceneIndex ? { ...sc, [field]: value } : sc
      );
      return {
        ...prev,
        script: {
          ...prev.script,
          hook: updatedScenes[0]?.voiceOverLine ?? prev.script.hook,
          body: updatedScenes
            .slice(1, 5)
            .map((s) => s.voiceOverLine)
            .join(" "),
          cta: updatedScenes[updatedScenes.length - 1]?.voiceOverLine ?? prev.script.cta,
          scenes: updatedScenes,
        },
      };
    });
  }

  async function handleApproveScript() {
    if (!state.selectedIdea || !state.script) return;
    setErrorMsg(null);
    setStatusMsg(null);
    setIsLoading(true);
    setLoadingMsg("Menyiapkan 6 prompt visual Meta AI 9:16 (5 detik/scene = 30 detik), Voice-Over & .SRT...");
    const referenceSummary = {
      hasModelPhoto: modelPhoto !== null,
      productPhotoCount: state.contentGoal === "sales_affiliate" ? productPhotos.length : 0,
    };
    try {
      const hasEditedSixScenes =
        Array.isArray(state.script.scenes) && state.script.scenes.length === 6;

      const rawScenes = hasEditedSixScenes
        ? state.script.scenes!
        : await callStudioApi<ScenePrompt[]>(
            {
              action: "production",
              niche: effectiveNiche,
              contentGoal: state.contentGoal,
              salesBrief: state.salesBrief,
              idea: state.selectedIdea,
              script: state.script,
              referenceSummary,
            },
            () =>
              buildDemoScenes(
                effectiveNiche,
                state.selectedIdea!,
                state.script!,
                state.contentGoal,
                state.salesBrief,
                referenceSummary
              )
          );
      const anchor = state.script.masterVisualAnchor?.trim() || DEFAULT_MASTER_VISUAL_ANCHOR;
      const scenes = rawScenes.map((sc, idx) => ({
        ...sc,
        sceneIndex: idx + 1,
        timeWindow: sc.timeWindow || defaultTimeWindow(idx + 1),
        durationSec: 5,
        visualPrompt: buildConsistentVisualPrompt(sc.visualPrompt, anchor, idx + 1),
      }));
      const srtContent = buildSrtFromScenes(scenes);
      setSelectedClipScene(1);
      setActiveMetaScene(1);
      setState((prev) => ({
        ...prev,
        scenes,
        srtContent,
        downloadedScenes: [],
        finalVideoFileName: null,
        activeStep: 5,
      }));
      setIsFullScreenMeta(true);
      setStatusMsg("Naskah disetujui! Produksi lama dibersihkan & membuka Meta AI Studio (antrean berurutan ketat)...");
      setTimeout(() => {
        runAutoPromptWithScenes(scenes);
      }, 650);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Gagal membuat paket produksi.");
    } finally {
      setIsLoading(false);
    }
  }

  function handleToggleSpeech() {
    if (!state.script || !("speechSynthesis" in window)) return;
    if (isSpeaking) {
      window.speechSynthesis.cancel();
      setIsSpeaking(false);
      return;
    }
    const text =
      state.scenes.length > 0
        ? state.scenes.map((s) => s.voiceOverLine).join(". ")
        : `${state.script.hook}. ${state.script.body}. ${state.script.cta}`;
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = "id-ID";
    utterance.onend = () => setIsSpeaking(false);
    utterance.onerror = () => setIsSpeaking(false);
    setIsSpeaking(true);
    window.speechSynthesis.speak(utterance);
  }

  function handleDownloadSrt() {
    if (!state.srtContent) return;
    const blob = new Blob([state.srtContent], { type: "text/plain;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "karyaflow_subtitle.srt";
    a.click();
    URL.revokeObjectURL(url);
  }

  async function handleModelPhotoSelect(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    try {
      const dataUrl = await resizeImageToDataUrl(file);
      setModelPhoto({ id: `${Date.now()}`, name: file.name, dataUrl });
      setStatusMsg(
        `Foto Model "${file.name}" disimpan. Akan disuntikkan otomatis ke Scene 1, 2, dan 6 di Meta AI.`
      );
    } catch {
      setErrorMsg("Gagal memproses foto model.");
    }
  }

  async function handleProductPhotosSelect(e: React.ChangeEvent<HTMLInputElement>) {
    const files = Array.from(e.target.files ?? []);
    e.target.value = "";
    if (files.length === 0) return;
    const remaining = Math.max(1, 3 - productPhotos.length);
    const chosen = files.slice(0, remaining);
    try {
      const loaded = await Promise.all(
        chosen.map(async (f, idx) => ({
          id: `${Date.now()}_${idx}`,
          name: f.name,
          dataUrl: await resizeImageToDataUrl(f),
        }))
      );
      const next = [...productPhotos, ...loaded].slice(0, 3);
      setProductPhotos(next);
      setStatusMsg(
        `${next.length} Foto Produk Asli siap disuntikkan otomatis ke Scene 3, 4, 5, dan 6.`
      );
    } catch {
      setErrorMsg("Gagal memproses foto produk.");
    }
  }

  function handleResetProductionSimulation() {
    setAutoRunning(false);
    setActiveMetaScene(1);
    setSelectedClipScene(1);
    setState((prev) => ({
      ...prev,
      downloadedScenes: [],
      finalVideoFileName: null,
    }));
    setStatusMsg(
      "Produksi direset dari nol: daftar klip dikosongkan (0/6 Scene), file sementara lama dihapus, dan obrolan Meta AI dimuat ulang."
    );
  }

  function runAutoPromptWithScenes(targetScenes: ScenePrompt[]) {
    if (targetScenes.length === 0) return;
    const hasModel = modelPhoto !== null;
    const hasProduct = state.contentGoal === "sales_affiliate" && productPhotos.length > 0;
    setAutoRunning(true);
    setState((prev) => ({ ...prev, downloadedScenes: [], finalVideoFileName: null }));
    setStatusMsg(
      `Antrean Berurutan Ketat aktif: mengirim Scene 1/${targetScenes.length} & menunggu selesai sebelum lanjut Scene berikutnya...`
    );

    const runStep = (idx: number) => {
      if (idx >= targetScenes.length) return;
      const scene = targetScenes[idx];
      setActiveMetaScene(scene.sceneIndex);

      const sceneInjectionInfo =
        state.contentGoal === "sales_affiliate"
          ? [
              hasModel ? `Foto Model (${modelPhoto.name})` : "",
              hasProduct ? `${productPhotos.length} Foto Produk Asli` : "",
            ]
              .filter(Boolean)
              .join(" + ") || "Master Visual Anchor"
          : scene.sceneIndex === 1
          ? hasModel
            ? `Foto Model (${modelPhoto.name})`
            : "Master Visual Anchor"
          : `last_frame.jpg (sambung frame akhir Scene ${scene.sceneIndex - 1})`;

      setState((prev) => ({
        ...prev,
        downloadedScenes: Array.from(new Set([...prev.downloadedScenes, scene.sceneIndex])).sort(
          (a, b) => a - b
        ),
      }));

      if (idx < targetScenes.length - 1) {
        setStatusMsg(
          `Scene ${scene.sceneIndex} terunduh (${sceneInjectionInfo}) → ekstrak last_frame.jpg & jeda 2 detik sebelum Scene ${scene.sceneIndex + 1}...`
        );
        setTimeout(() => runStep(idx + 1), 650);
      } else {
        setAutoRunning(false);
        setStatusMsg(
          `Semua ${targetScenes.length} klip asli (5 detik/klip) tersimpan berurutan sebagai karyaflow_scene_1..6.mp4 di Movies/KARYAFLOW_AI/. Klik Gabungkan Media3 untuk membuat video utuh 30 detik.`
        );
      }
    };

    setTimeout(() => runStep(0), 650);
  }

  function handleRunAutoPromptSimulation() {
    runAutoPromptWithScenes(state.scenes);
  }

  function handleMergeFinal30sSimulation() {
    if (state.downloadedScenes.length < 6) {
      setErrorMsg("Unduh lengkap 6 klip scene (karyaflow_scene_1..6.mp4) terlebih dahulu sebelum menggabungkan.");
      return;
    }
    setErrorMsg(null);
    setIsMergingFinal(true);
    setStatusMsg(
      "Media3 Transformer sedang menggabungkan 6 klip (5 detik asli) + audio Voice Over TTS menjadi 1 video vertikal 9:16 (30 detik)..."
    );
    setTimeout(() => {
      const fileName = `FINAL_30s_${Date.now()}.mp4`;
      setIsMergingFinal(false);
      setSelectedClipScene(0);
      setState((prev) => ({
        ...prev,
        finalVideoFileName: fileName,
        activeStep: 6,
      }));
      setStatusMsg(
        `Video final 30 detik (9:16) selesai digabung: Movies/KARYAFLOW_AI/${fileName}${
          state.autoDriveBackup ? ` + backup ke ${state.driveFolderName}` : ""
        }.`
      );
    }, 900);
  }

  function handleSaveMetaLoginLocal(e: React.FormEvent) {
    e.preventDefault();
    const trimmedEmail = metaEmailInput.trim();
    if (!trimmedEmail || !metaPasswordInput) {
      setErrorMsg("Isi Email / Username dan Password terlebih dahulu sebelum menyimpan di HP.");
      return;
    }
    setErrorMsg(null);
    setMetaLoginEmail(trimmedEmail);
    setMetaLoginPassword(metaPasswordInput);
    try {
      localStorage.setItem(
        META_LOGIN_STORAGE_KEY,
        JSON.stringify({ email: trimmedEmail, password: metaPasswordInput })
      );
    } catch {
      // Ignore storage quota issues
    }
    setStatusMsg(
      "Akun Auto-Login Meta AI tersimpan lokal di perangkat. Saat halaman login Meta / FB / IG muncul di WebView, form akan terisi otomatis."
    );
  }

  function handleClearMetaLoginLocal() {
    setMetaLoginEmail("");
    setMetaLoginPassword("");
    setMetaEmailInput("");
    setMetaPasswordInput("");
    try {
      localStorage.removeItem(META_LOGIN_STORAGE_KEY);
    } catch {
      // Ignore storage errors
    }
    setStatusMsg("Data akun Auto-Login Meta AI dihapus dari penyimpanan lokal.");
  }

  function copyCaptionSafely(text: string): Promise<boolean> {
    if (!text.trim() || !navigator.clipboard?.writeText) {
      return Promise.resolve(false);
    }
    return navigator.clipboard
      .writeText(text)
      .then(() => true)
      .catch(() => false);
  }

  async function handleApproveVideo() {
    if (!state.selectedIdea || !state.script) return;
    setErrorMsg(null);
    setIsLoading(true);
    setLoadingMsg("Menyiapkan 1 Caption Terbaik Otomatis & 3 slot jadwal tayang (06:00, 13:00, 18:00 WIB)...");
    try {
      const captions = await callStudioApi<CaptionOption[]>(
        {
          action: "captions",
          niche: effectiveNiche,
          contentGoal: state.contentGoal,
          salesBrief: state.salesBrief,
          idea: state.selectedIdea,
          script: state.script,
        },
        () =>
          buildDemoCaptions(
            effectiveNiche,
            state.selectedIdea!,
            state.contentGoal,
            state.salesBrief
          )
      );
      const best = captions[0];
      const fullText = best ? `${best.caption}\n\n${best.hashtags}`.trim() : "";
      const copied = await copyCaptionSafely(fullText);
      setCaptionAutoCopied(copied);
      setState((prev) => ({
        ...prev,
        captions: captions.slice(0, 1),
        activeStep: 7,
      }));
      setStatusMsg(
        copied
          ? "Video disetujui! Caption terbaik otomatis tersalin ke Clipboard & 3 slot jadwal tayang siap."
          : "Video disetujui! 1 Caption terbaik & 3 slot jadwal tayang (06:00, 13:00, 18:00 WIB) siap."
      );
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Gagal membuat caption.");
    } finally {
      setIsLoading(false);
    }
  }

  function formatWibNow(): string {
    return (
      new Intl.DateTimeFormat("id-ID", {
        timeZone: "Asia/Jakarta",
        hour: "2-digit",
        minute: "2-digit",
        day: "2-digit",
        month: "short",
      }).format(new Date()) + " WIB"
    );
  }

  async function handleTriggerSlotSimulation(slot: ScheduleSlotDef) {
    setErrorMsg(null);
    setTriggeringSlotNum(slot.slotNumber);
    const best = state.captions[0];
    const fullCaption = best
      ? `${best.caption}\n\n${best.hashtags}`.trim()
      : state.selectedIdea?.title || `Video ${effectiveNiche}`;
    const copied = await copyCaptionSafely(fullCaption);
    if (copied) setCaptionAutoCopied(true);

    const videoFileName = state.finalVideoFileName || "FINAL_30s.mp4";
    const trimmedWebhook = state.webhookUrl.trim();
    let webhookSent = false;
    let webhookNote = "";

    if (trimmedWebhook) {
      try {
        const res = await fetch("/api/webhook/dispatch", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            webhookUrl: trimmedWebhook,
            payload: {
              event: "karyaflow_scheduled_upload",
              slotNumber: slot.slotNumber,
              slotTitle: slot.title,
              slotPeriod: slot.periodName,
              scheduleTimeWib: slot.timeLabel,
              niche: effectiveNiche,
              ideaTitle: state.selectedIdea?.title || `Video ${effectiveNiche}`,
              videoFileName,
              caption: best?.caption || "",
              hashtags: best?.hashtags || "",
              fullCaption,
              platforms: ["facebook", "tiktok", "youtube"],
              triggeredAt: formatWibNow(),
            },
          }),
        });
        const data = await res.json();
        if (!res.ok || !data.ok) {
          webhookNote = data.error ? ` (${data.error})` : ` (HTTP ${data.status ?? res.status})`;
        } else {
          webhookSent = true;
        }
      } catch {
        webhookNote = " (gagal menghubungi webhook)";
      }
    }

    const nowLabel = formatWibNow();
    setState((prev) => ({
      ...prev,
      slotStatuses: {
        ...prev.slotStatuses,
        [slot.slotNumber]: {
          statusText: webhookSent
            ? "Webhook Terkirim • Siap Upload"
            : "Notifikasi Terkirim • Siap Upload",
          lastTriggeredLabel: nowLabel,
          webhookSent,
        },
      },
    }));

    setStatusMsg(
      `Waktunya Tayang Slot ${slot.periodName} (${slot.timeLabel})! Video 30 detik siap di-upload ke Facebook, TikTok & YouTube. Caption tersalin ke Clipboard${
        webhookSent ? " & Webhook Make.com/n8n berhasil dikirim." : webhookNote ? `. Webhook belum terkirim${webhookNote}.` : "."
      }`
    );
    setTriggeringSlotNum(null);
  }

  async function handleShareToPlatform(slot: ScheduleSlotDef, platform: SocialPlatformDef) {
    const best = state.captions[0];
    const fullCaption = best
      ? `${best.caption}\n\n${best.hashtags}`.trim()
      : state.selectedIdea?.title || `Video ${effectiveNiche}`;
    const copied = await copyCaptionSafely(fullCaption);
    if (copied) setCaptionAutoCopied(true);
    const videoFileName = state.finalVideoFileName || "FINAL_30s.mp4";
    const nowLabel = formatWibNow();

    setState((prev) => ({
      ...prev,
      slotStatuses: {
        ...prev.slotStatuses,
        [slot.slotNumber]: {
          statusText: `Dibuka ke ${platform.label}`,
          lastTriggeredLabel: nowLabel,
          webhookSent: prev.slotStatuses[slot.slotNumber]?.webhookSent ?? false,
        },
      },
    }));

    setStatusMsg(
      `Caption tersalin ke Clipboard! Di Android APK, Intent.ACTION_SEND (video/mp4 · ${videoFileName}) langsung membuka ${platform.label} (${platform.packageName}) dengan fallback chooser standar jika belum terpasang.`
    );
  }

  function handleSaveAnalytics(e: React.FormEvent) {
    e.preventDefault();
    const newInsight: AnalyticsInsight = {
      id: `${Date.now()}`,
      niche: effectiveNiche,
      ideaTitle: state.selectedIdea?.title || `Video ${effectiveNiche}`,
      views: Number(viewsInput) || 0,
      likes: Number(likesInput) || 0,
      notes: notesInput.trim() || "Performa stabil.",
      createdAt: new Date().toLocaleDateString("id-ID", { day: "2-digit", month: "short" }),
    };
    setState((prev) => ({
      ...prev,
      insights: [newInsight, ...prev.insights].slice(0, 12),
    }));
    setViewsInput("");
    setLikesInput("");
    setNotesInput("");
    setStatusMsg("Insight tersimpan! AI akan memakai data ini untuk ide besok.");
  }

  const activeAndroidFile = androidFiles.find((f) => f.path === selectedFilePath) ?? androidFiles[0];

  return (
    <div className="min-h-screen bg-[#F3F4F6] text-[#111827]">
      <header className="sticky top-0 z-30 border-b border-[#E5E7EB] bg-white/95 backdrop-blur-md">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-8 px-4 py-3 sm:px-6">
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setViewMode("studio");
            }}
            className="whitespace-nowrap shrink-0 text-base font-extrabold tracking-tight text-[#0A2558]"
          >
            KARYAFLOW AI
          </a>

          <nav className="flex items-center gap-6 text-sm font-medium">
            <button
              type="button"
              onClick={() => setViewMode("studio")}
              className={`min-h-[44px] whitespace-nowrap shrink-0 border-b-2 px-1 transition-colors ${
                viewMode === "studio"
                  ? "border-[#0A2558] text-[#0A2558] font-semibold"
                  : "border-transparent text-[#6B7280] hover:text-[#111827]"
              }`}
            >
              Studio Interaktif
            </button>
            <button
              type="button"
              onClick={() => setViewMode("android")}
              className={`min-h-[44px] whitespace-nowrap shrink-0 border-b-2 px-1 transition-colors ${
                viewMode === "android"
                  ? "border-[#0A2558] text-[#0A2558] font-semibold"
                  : "border-transparent text-[#6B7280] hover:text-[#111827]"
              }`}
            >
              Kode Android (Kotlin)
            </button>
          </nav>

          <div className="shrink-0">
            <button
              type="button"
              onClick={handleStartDailyCycle}
              disabled={isLoading}
              className="min-h-[44px] whitespace-nowrap shrink-0 rounded-xl bg-[#0A2558] px-4 py-2 text-xs font-semibold text-white transition-colors hover:bg-[#0D3275] disabled:opacity-60"
            >
              Mulai Siklus
            </button>
          </div>
        </div>
      </header>

      {viewMode === "android" ? (
        <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6">
          <div className="mb-6 flex flex-col justify-between gap-4 rounded-2xl border border-[#E5E7EB] bg-white p-5 sm:flex-row sm:items-center">
            <div>
              <h1 className="text-lg font-bold text-[#111827]">
                Proyek Native Android (Kotlin + Jetpack Compose + Material 3 + Room)
              </h1>
              <p className="mt-1 text-sm text-[#6B7280]">
                Semua file Gradle, Room, Gemini REST client, Media3 ExoPlayer, Meta AI WebView + JS Bridge, dan GitHub Actions APK workflow sudah siap di root repositori.
              </p>
            </div>
            <div className="shrink-0 font-mono text-xs text-[#0A2558]">
              gradle :app:assembleDebug
            </div>
          </div>

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <aside className="rounded-2xl border border-[#E5E7EB] bg-white p-3 lg:col-span-4">
              <div className="px-3 py-2 text-xs font-semibold text-[#6B7280]">
                Daftar File Proyek ({androidFiles.length})
              </div>
              <div className="max-h-[620px] space-y-1 overflow-y-auto">
                {androidFiles.map((file) => {
                  const active = activeAndroidFile?.path === file.path;
                  return (
                    <button
                      key={file.path}
                      type="button"
                      onClick={() => setSelectedFilePath(file.path)}
                      className={`flex min-h-[44px] w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs transition-colors ${
                        active
                          ? "bg-[#0A2558] font-semibold text-white"
                          : "text-[#111827] hover:bg-[#F3F4F6]"
                      }`}
                    >
                      <Code2 className="h-4 w-4 shrink-0 opacity-75" />
                      <span className="truncate font-mono">{file.path}</span>
                    </button>
                  );
                })}
              </div>
            </aside>

            <section className="overflow-hidden rounded-2xl border border-[#E5E7EB] bg-white lg:col-span-8">
              <div className="flex items-center justify-between border-b border-[#E5E7EB] px-4 py-3">
                <span className="truncate font-mono text-xs font-semibold text-[#111827]">
                  {activeAndroidFile?.path || "Memuat..."}
                </span>
                <button
                  type="button"
                  onClick={() => {
                    if (!activeAndroidFile) return;
                    navigator.clipboard.writeText(activeAndroidFile.content);
                    setCopiedCode(true);
                    setTimeout(() => setCopiedCode(false), 1600);
                  }}
                  className="flex min-h-[40px] items-center gap-1.5 rounded-lg border border-[#E5E7EB] px-3 py-1.5 text-xs font-semibold text-[#111827] hover:bg-[#F3F4F6]"
                >
                  {copiedCode ? <Check className="h-3.5 w-3.5 text-[#059669]" /> : <Copy className="h-3.5 w-3.5" />}
                  <span>{copiedCode ? "Tersalin" : "Salin Kode"}</span>
                </button>
              </div>
              <pre className="max-h-[620px] overflow-auto bg-[#0F172A] p-4 font-mono text-xs leading-relaxed text-[#E2E8F0]">
                <code>{activeAndroidFile?.content || ""}</code>
              </pre>
            </section>
          </div>
        </main>
      ) : (
        <main id="top" className="mx-auto max-w-7xl px-4 py-6 sm:px-6">
          <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-12">
            {/* Left Column: Main Android Dashboard View */}
            <section className="space-y-5 lg:col-span-7">
              <div className="space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div className="flex items-center gap-3">
                    <span className="inline-block rounded-lg bg-[#0A2558] px-3 py-1 text-xs font-extrabold tracking-wide text-white">
                      KARYAFLOW AI
                    </span>
                    <span className="text-xs font-medium text-[#6B7280]">
                      Studio Konten Otomatis · Karyawan AI Harian
                    </span>
                  </div>

                  <div className="flex flex-wrap items-center gap-4">
                    <label className="flex min-h-[44px] cursor-pointer items-center gap-2 text-xs font-semibold text-[#4B5563]">
                      <span>Auto-Pilih Ide</span>
                      <button
                        type="button"
                        role="switch"
                        aria-checked={state.autoSelectBestIdea}
                        onClick={() =>
                          setState((prev) => ({
                            ...prev,
                            autoSelectBestIdea: !prev.autoSelectBestIdea,
                          }))
                        }
                        className={`relative inline-flex h-5 w-9 items-center rounded-full transition-colors ${
                          state.autoSelectBestIdea ? "bg-[#0A2558]" : "bg-[#D1D5DB]"
                        }`}
                      >
                        <span
                          className={`inline-block h-3.5 w-3.5 transform rounded-full bg-white transition-transform ${
                            state.autoSelectBestIdea ? "translate-x-4.5" : "translate-x-1"
                          }`}
                        />
                      </button>
                    </label>

                    <label className="flex min-h-[44px] cursor-pointer items-center gap-2 text-xs font-semibold text-[#4B5563]">
                      <span>{state.isDemoMode ? "Mode Demo (Offline)" : "Gemini Live"}</span>
                      <button
                        type="button"
                        role="switch"
                        aria-checked={state.isDemoMode}
                        onClick={() =>
                          setState((prev) => ({ ...prev, isDemoMode: !prev.isDemoMode }))
                        }
                        className={`relative inline-flex h-5 w-9 items-center rounded-full transition-colors ${
                          state.isDemoMode ? "bg-[#F59E0B]" : "bg-[#0A2558]"
                        }`}
                      >
                        <span
                          className={`inline-block h-3.5 w-3.5 transform rounded-full bg-white transition-transform ${
                            state.isDemoMode ? "translate-x-4.5" : "translate-x-1"
                          }`}
                        />
                      </button>
                    </label>
                  </div>
                </div>

                <h1 className="max-w-2xl text-2xl font-bold leading-tight text-[#111827] sm:text-3xl [text-wrap:balance]">
                  Studio konten yang jalan tiap hari.{" "}
                  <span className="font-extrabold text-[#0A2558]">Kamu tinggal cek.</span>
                </h1>

                <p className="max-w-2xl text-sm leading-relaxed text-[#4B5563]">
                  Tiap karyawan AI pegang satu tugas. Kamu cuma turun tangan di dua titik cek, sekitar 15 menit sehari.
                </p>

                {/* Pemilih Mode Tujuan Konten (di atas pilihan Niche) */}
                <div className="space-y-2.5 pt-1">
                  <div className="grid grid-cols-1 gap-1.5 rounded-2xl border border-[#E5E7EB] bg-white p-1.5 sm:grid-cols-2">
                    {CONTENT_GOALS.map((goal) => {
                      const active = state.contentGoal === goal.id;
                      return (
                        <button
                          key={goal.id}
                          type="button"
                          onClick={() =>
                            setState((prev) => ({ ...prev, contentGoal: goal.id }))
                          }
                          className={`min-h-[44px] rounded-xl px-3.5 py-2 text-xs font-bold transition-colors ${
                            active
                              ? "bg-[#0A2558] text-white shadow-xs"
                              : "text-[#111827] hover:bg-[#F3F4F6]"
                          }`}
                        >
                          {goal.label}
                        </button>
                      );
                    })}
                  </div>

                  {state.contentGoal === "sales_affiliate" && (
                    <div className="grid grid-cols-1 gap-2 rounded-2xl border border-[#E5E7EB] bg-white p-3.5">
                      <div>
                        <label className="mb-1 block text-[11px] font-semibold text-[#4B5563]">
                          Nama Produk / Jasa
                        </label>
                        <input
                          type="text"
                          value={state.salesBrief.productName}
                          onChange={(e) =>
                            setState((prev) => ({
                              ...prev,
                              salesBrief: { ...prev.salesBrief, productName: e.target.value },
                            }))
                          }
                          placeholder='Contoh: "Servis HP Antar Jemput" atau "TWS Bluetooth Bass"'
                          className="min-h-[42px] w-full rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs text-[#111827] focus:border-[#0A2558] focus:outline-none"
                        />
                      </div>
                      <div>
                        <label className="mb-1 block text-[11px] font-semibold text-[#4B5563]">
                          Keunggulan Utama / Promo
                        </label>
                        <input
                          type="text"
                          value={state.salesBrief.mainBenefitPromo}
                          onChange={(e) =>
                            setState((prev) => ({
                              ...prev,
                              salesBrief: {
                                ...prev.salesBrief,
                                mainBenefitPromo: e.target.value,
                              },
                            }))
                          }
                          placeholder='Contoh: "Gratis jemput, selesai hari ini, garansi"'
                          className="min-h-[42px] w-full rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs text-[#111827] focus:border-[#0A2558] focus:outline-none"
                        />
                      </div>
                      <div>
                        <label className="mb-1 block text-[11px] font-semibold text-[#4B5563]">
                          Target Pembeli / Masalah yang Diselesaikan
                        </label>
                        <input
                          type="text"
                          value={state.salesBrief.targetProblem}
                          onChange={(e) =>
                            setState((prev) => ({
                              ...prev,
                              salesBrief: { ...prev.salesBrief, targetProblem: e.target.value },
                            }))
                          }
                          placeholder='Contoh: "HP rusak tapi malas keluar rumah"'
                          className="min-h-[42px] w-full rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs text-[#111827] focus:border-[#0A2558] focus:outline-none"
                        />
                      </div>
                    </div>
                  )}
                  {/* Dua Kotak Unggah Referensi Gambar (Berdampingan: Model & Produk) */}
                  <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                    {/* Slot A: Foto Model / Wajah (Opsional) - selalu tersedia */}
                    <div
                      className={`rounded-2xl border bg-white p-3 transition-colors ${
                        modelPhoto ? "border-[#0A2558]" : "border-[#E5E7EB]"
                      }`}
                    >
                      <input
                        ref={modelPhotoInputRef}
                        type="file"
                        accept="image/*"
                        onChange={handleModelPhotoSelect}
                        className="hidden"
                      />
                      <div className="flex items-center gap-1.5 text-xs font-bold text-[#111827]">
                        <User className="h-3.5 w-3.5 text-[#0A2558]" />
                        <span>Foto Model / Wajah (Opsional)</span>
                      </div>
                      <p className="mt-0.5 text-[11px] text-[#6B7280]">
                        Wajah konsisten di Scene 1, 2 & 6
                      </p>

                      {modelPhoto ? (
                        <div className="mt-2 space-y-2">
                          <div className="relative overflow-hidden rounded-xl border border-[#E5E7EB]">
                            <img
                              src={modelPhoto.dataUrl}
                              alt={modelPhoto.name}
                              className="h-24 w-full object-cover"
                            />
                            <button
                              type="button"
                              onClick={() => {
                                setModelPhoto(null);
                                setStatusMsg(
                                  "Foto Model dihapus. AI akan memakai deskripsi manusia Indonesia realistis."
                                );
                              }}
                              aria-label="Hapus foto model"
                              className="absolute right-1.5 top-1.5 flex h-6 w-6 items-center justify-center rounded-md bg-[#111827]/80 text-white hover:bg-[#111827]"
                            >
                              <X className="h-3.5 w-3.5" />
                            </button>
                          </div>
                          <button
                            type="button"
                            onClick={() => modelPhotoInputRef.current?.click()}
                            className="min-h-[36px] w-full rounded-lg border border-[#D1D5DB] bg-[#F9FAFB] px-2.5 py-1 text-[11px] font-semibold text-[#111827] hover:bg-[#F3F4F6]"
                          >
                            Ganti Foto Model
                          </button>
                        </div>
                      ) : (
                        <button
                          type="button"
                          onClick={() => modelPhotoInputRef.current?.click()}
                          className="mt-2.5 flex min-h-[40px] w-full items-center justify-center gap-1.5 rounded-xl border border-dashed border-[#CBD5E1] bg-[#F9FAFB] px-3 py-2 text-xs font-semibold text-[#0A2558] hover:border-[#0A2558]"
                        >
                          <ImageIcon className="h-3.5 w-3.5" />
                          <span>Pilih Foto Model</span>
                        </button>
                      )}
                    </div>

                    {/* Slot B: Foto Produk Asli (1-3 Foto) - khusus mode Konten Jualan */}
                    {state.contentGoal === "sales_affiliate" && (
                      <div
                        className={`rounded-2xl border bg-white p-3 transition-colors ${
                          productPhotos.length > 0 ? "border-[#0A2558]" : "border-[#E5E7EB]"
                        }`}
                      >
                        <input
                          ref={productPhotosInputRef}
                          type="file"
                          accept="image/*"
                          multiple
                          onChange={handleProductPhotosSelect}
                          className="hidden"
                        />
                        <div className="flex items-center gap-1.5 text-xs font-bold text-[#111827]">
                          <Package className="h-3.5 w-3.5 text-[#0A2558]" />
                          <span>Foto Produk Asli (1–3 Foto)</span>
                        </div>
                        <p className="mt-0.5 text-[11px] text-[#6B7280]">
                          Disuntik ke Scene 3, 4, 5 & 6 ({productPhotos.length}/3)
                        </p>

                        {productPhotos.length > 0 ? (
                          <div className="mt-2 space-y-2">
                            <div className="grid grid-cols-3 gap-1.5">
                              {productPhotos.map((item) => (
                                <div
                                  key={item.id}
                                  className="relative overflow-hidden rounded-lg border border-[#E5E7EB] bg-[#F3F4F6]"
                                >
                                  <img
                                    src={item.dataUrl}
                                    alt={item.name}
                                    className="h-16 w-full object-cover"
                                  />
                                  <button
                                    type="button"
                                    onClick={() =>
                                      setProductPhotos((prev) => prev.filter((p) => p.id !== item.id))
                                    }
                                    aria-label={`Hapus ${item.name}`}
                                    className="absolute right-1 top-1 flex h-5 w-5 items-center justify-center rounded bg-[#111827]/80 text-white"
                                  >
                                    <X className="h-3 w-3" />
                                  </button>
                                </div>
                              ))}
                            </div>
                            <div className="flex gap-1.5">
                              {productPhotos.length < 3 && (
                                <button
                                  type="button"
                                  onClick={() => productPhotosInputRef.current?.click()}
                                  className="min-h-[36px] flex-1 rounded-lg border border-[#D1D5DB] bg-[#F9FAFB] px-2 py-1 text-[11px] font-semibold text-[#111827] hover:bg-[#F3F4F6]"
                                >
                                  + Tambah
                                </button>
                              )}
                              <button
                                type="button"
                                onClick={() => setProductPhotos([])}
                                className="min-h-[36px] flex-1 rounded-lg border border-[#D1D5DB] bg-[#F9FAFB] px-2 py-1 text-[11px] font-semibold text-[#6B7280] hover:text-[#111827]"
                              >
                                Hapus Semua
                              </button>
                            </div>
                          </div>
                        ) : (
                          <button
                            type="button"
                            onClick={() => productPhotosInputRef.current?.click()}
                            className="mt-2.5 flex min-h-[40px] w-full items-center justify-center gap-1.5 rounded-xl border border-dashed border-[#CBD5E1] bg-[#F9FAFB] px-3 py-2 text-xs font-semibold text-[#0A2558] hover:border-[#0A2558]"
                          >
                            <ImageIcon className="h-3.5 w-3.5" />
                            <span>Pilih 1–3 Foto Produk</span>
                          </button>
                        )}
                      </div>
                    )}
                  </div>
                </div>

                <div className="flex flex-wrap gap-2 pt-1">
                  {NICHE_PRESETS.map((preset) => {
                    const selected = state.nichePreset === preset;
                    return (
                      <button
                        key={preset}
                        type="button"
                        onClick={() => setState((prev) => ({ ...prev, nichePreset: preset }))}
                        className={`min-h-[44px] whitespace-nowrap rounded-xl border px-3.5 py-2 text-xs font-semibold transition-colors ${
                          selected
                            ? "border-[#0A2558] bg-[#0A2558] text-white"
                            : "border-[#E5E7EB] bg-white text-[#111827] hover:bg-[#F9FAFB]"
                        }`}
                      >
                        {preset}
                      </button>
                    );
                  })}
                </div>

                {state.nichePreset === "Custom Niche" && (
                  <input
                    type="text"
                    value={state.customNiche}
                    onChange={(e) =>
                      setState((prev) => ({ ...prev, customNiche: e.target.value }))
                    }
                    placeholder="Tulis niche kamu (misal: Review Kopi Lokal & Cafe)"
                    className="min-h-[44px] w-full rounded-xl border border-[#D1D5DB] bg-white px-3.5 py-2 text-sm text-[#111827] focus:border-[#0A2558] focus:outline-none"
                  />
                )}

                <div className="rounded-2xl border border-[#E5E7EB] bg-white p-3">
                  <label className="mb-1 block text-[11px] font-semibold text-[#4B5563]">
                    Webhook URL (Make.com / n8n) — Opsional
                  </label>
                  <input
                    type="url"
                    value={state.webhookUrl}
                    onChange={(e) =>
                      setState((prev) => ({ ...prev, webhookUrl: e.target.value }))
                    }
                    placeholder="https://hook.eu1.make.com/... atau https://n8n.domainmu.com/webhook/..."
                    className="min-h-[40px] w-full rounded-xl border border-[#D1D5DB] px-3 py-1.5 text-xs text-[#111827] focus:border-[#0A2558] focus:outline-none"
                  />
                  <p className="mt-1 text-[10px] text-[#6B7280]">
                    Opsional: kirim otomatis jadwal 06:00, 13:00, dan 18:00 WIB ke Make.com / n8n di latar belakang.
                  </p>
                </div>

                <button
                  type="button"
                  onClick={handleStartDailyCycle}
                  disabled={isLoading}
                  className="min-h-[48px] w-full rounded-2xl bg-[#0A2558] px-5 py-3 text-sm font-bold text-white shadow-sm transition-colors hover:bg-[#0D3275] disabled:opacity-60"
                >
                  {isLoading ? "Memproses Siklus AI..." : "Mulai Siklus Hari Ini"}
                </button>
              </div>

              {errorMsg && (
                <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-xs font-medium text-red-700">
                  {errorMsg}
                </div>
              )}

              {statusMsg && (
                <div className="rounded-xl border border-blue-200 bg-blue-50 px-4 py-3 text-xs font-medium text-[#0A2558]">
                  {statusMsg}
                </div>
              )}

              {isLoading && (
                <div className="flex items-center gap-3 rounded-2xl border border-[#E5E7EB] bg-white px-4 py-3 text-xs font-semibold text-[#111827]">
                  <span className="h-4 w-4 animate-spin rounded-full border-2 border-[#0A2558] border-t-transparent" />
                  <span>{loadingMsg}</span>
                </div>
              )}

              {/* 2-Column x 4-Row Interactive Workflow Grid */}
              <div className="grid grid-cols-2 gap-3">
                {WORKFLOW_STEPS.map((step) => {
                  const isActive = state.activeStep === step.stepNumber;
                  const isCheckpoint = step.isHumanCheckpoint;
                  const isCompleted =
                    (step.stepNumber === 1 && state.ideas.length > 0 && state.activeStep > 1) ||
                    (step.stepNumber === 2 && state.selectedIdea !== null && state.activeStep > 2) ||
                    (step.stepNumber === 3 && state.script !== null && state.activeStep > 3) ||
                    (step.stepNumber === 4 && state.scenes.length > 0 && state.activeStep > 4) ||
                    (step.stepNumber === 5 && state.scenes.length > 0 && state.activeStep > 5) ||
                    (step.stepNumber === 6 && state.captions.length > 0 && state.activeStep > 6) ||
                    (step.stepNumber === 7 && state.captions.length > 0 && state.activeStep > 7);

                  return (
                    <button
                      key={step.stepNumber}
                      type="button"
                      onClick={() =>
                        setState((prev) => ({ ...prev, activeStep: step.stepNumber }))
                      }
                      className={`flex min-h-[116px] flex-col justify-between rounded-[16px] border p-3.5 text-left transition-all ${
                        isCheckpoint
                          ? `bg-[#0A2558] text-white ${
                              isActive
                                ? "border-[#F59E0B] ring-2 ring-[#F59E0B]/40"
                                : "border-[#0A2558]"
                            }`
                          : `bg-white text-[#111827] shadow-xs ${
                              isActive
                                ? "border-[#0A2558] ring-2 ring-[#0A2558]/20"
                                : "border-[#E5E7EB] hover:border-[#CBD5E1]"
                            }`
                      }`}
                    >
                      <div className="flex w-full items-center justify-between">
                        <span
                          className={`inline-flex h-7 w-7 items-center justify-center rounded-lg text-xs font-extrabold tabular-nums ${
                            isCheckpoint
                              ? "bg-[#F59E0B] text-[#111827]"
                              : "bg-[#E5E7EB] text-[#111827]"
                          }`}
                        >
                          {step.stepNumber}
                        </span>
                        {isActive ? (
                          <span
                            className={`text-[11px] font-bold ${
                              isCheckpoint ? "text-[#F59E0B]" : "text-[#0A2558]"
                            }`}
                          >
                            Aktif
                          </span>
                        ) : isCompleted ? (
                          <span
                            className={`text-[11px] font-bold ${
                              isCheckpoint ? "text-[#F59E0B]" : "text-[#059669]"
                            }`}
                          >
                            Selesai
                          </span>
                        ) : null}
                      </div>

                      <div className="space-y-0.5">
                        <div className="text-sm font-bold leading-snug">{step.title}</div>
                        <div
                          className={`text-xs leading-snug ${
                            isCheckpoint ? "text-[#D1D5DB]" : "text-[#6B7280]"
                          }`}
                        >
                          {step.description}
                        </div>
                      </div>
                    </button>
                  );
                })}
              </div>

              <div className="flex items-center gap-2.5 text-xs font-medium text-[#4B5563]">
                <span className="inline-block h-3.5 w-3.5 shrink-0 rounded bg-[#0A2558]" />
                <span>Titik cek: tidak ada yang tayang tanpa persetujuanmu.</span>
              </div>
            </section>

            {/* Right Column: Interactive Bottom Workspace Panel */}
            <aside className="rounded-2xl border border-[#E5E7EB] bg-white p-5 shadow-xs lg:sticky lg:top-20 lg:col-span-5">
              <div className="flex items-center gap-3 border-b border-[#E5E7EB] pb-4">
                <span
                  className={`inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-lg text-sm font-extrabold tabular-nums ${
                    activeStepDef.isHumanCheckpoint
                      ? "bg-[#F59E0B] text-[#111827]"
                      : "bg-[#0A2558] text-white"
                  }`}
                >
                  {activeStepDef.stepNumber}
                </span>
                <div>
                  <h2 className="text-sm font-bold text-[#111827]">
                    Ruang Kerja Langkah {activeStepDef.stepNumber}: {activeStepDef.title}
                  </h2>
                  <p className="text-xs text-[#6B7280]">
                    {activeStepDef.isHumanCheckpoint
                      ? "Titik Cek Manusia · Menunggu persetujuanmu"
                      : activeStepDef.description}
                  </p>
                </div>
              </div>

              <div className="mt-4 space-y-4">
                {(state.activeStep === 1 || state.activeStep === 2) && (
                  <>
                    {state.ideas.length === 0 ? (
                      <div className="space-y-3">
                        <p className="text-sm text-[#4B5563]">
                          Klik tombol <strong>Mulai Siklus Hari Ini</strong> untuk menghasilkan 5 ide video pendek sesuai niche <strong>{effectiveNiche}</strong>.
                        </p>
                        <button
                          type="button"
                          onClick={handleStartDailyCycle}
                          className="min-h-[44px] w-full rounded-xl bg-[#0A2558] px-4 py-2.5 text-xs font-bold text-white"
                        >
                          Kirim 5 Ide Pagi Sekarang
                        </button>
                      </div>
                    ) : (
                      <div className="space-y-2.5">
                        <p className="text-xs font-medium text-[#6B7280]">
                          {state.autoSelectBestIdea
                            ? "Auto-Pilih Ide aktif: Ide #1 (skor viral tertinggi) dipilih otomatis setelah jeda 1 detik, atau ketuk ide lain secara manual:"
                            : "Ketuk 1 ide di bawah untuk langsung menulis & memeriksa naskah otomatis:"}
                        </p>
                        {state.ideas.map((idea, idx) => {
                          const selected = state.selectedIdea?.id === idea.id;
                          return (
                            <button
                              key={idea.id}
                              type="button"
                              onClick={() => handleSelectIdea(idea)}
                              className={`w-full rounded-xl border p-3.5 text-left transition-colors ${
                                selected
                                  ? "border-[#0A2558] bg-[#EEF2FF]"
                                  : "border-[#E5E7EB] bg-[#F9FAFB] hover:border-[#0A2558]"
                              }`}
                            >
                              <div className="mb-1 flex items-center justify-between text-[11px] font-semibold text-[#0A2558]">
                                <span>
                                  Ide #{idx + 1} · {idea.angleTag}
                                </span>
                                {selected ? (
                                  <span className="text-[#059669]">
                                    {idx === 0 && state.autoSelectBestIdea
                                      ? "Skor Tertinggi · Auto-Dipilih"
                                      : "Dipilih"}
                                  </span>
                                ) : idx === 0 ? (
                                  <span className="text-[#D97706]">Skor Viral #1</span>
                                ) : null}
                              </div>
                              <div className="text-sm font-bold text-[#111827]">{idea.title}</div>
                              <div className="mt-1 text-xs text-[#6B7280]">
                                Hook: “{idea.hookAngle}”
                              </div>
                            </button>
                          );
                        })}
                      </div>
                    )}
                  </>
                )}

                {(state.activeStep === 3 || state.activeStep === 4) && (
                  <>
                    {!state.script ? (
                      <p className="text-sm text-[#6B7280]">
                        Pilih salah satu ide di Langkah 2 terlebih dahulu agar AI dapat menulis dan memeriksa naskah 30 detik (6 Scene × 5 detik).
                      </p>
                    ) : (
                      <div className="space-y-3">
                        <div className="text-xs font-bold text-[#0A2558] tabular-nums">
                          Naskah Lengkap 6 Scene × 5 Detik = {state.script.estimatedSeconds} Detik (Bisa Dibaca & Diedit)
                        </div>

                        {state.script.masterVisualAnchor && (
                          <div className="rounded-xl border border-[#BFDBFE] bg-[#EFF6FF] p-2.5 text-[11px]">
                            <div className="font-bold text-[#0A2558]">
                              Master Visual Anchor (Kunci Konsistensi Scene 1–6)
                            </div>
                            <div className="mt-0.5 text-[#1F2937]">{state.script.masterVisualAnchor}</div>
                          </div>
                        )}

                        {state.script.scenes && state.script.scenes.length > 0 ? (
                          <div className="space-y-2.5">
                            {state.script.scenes.map((sc) => {
                              const timeLabel = sc.timeWindow || defaultTimeWindow(sc.sceneIndex);
                              const wordCount = sc.voiceOverLine
                                .trim()
                                .split(/\s+/)
                                .filter(Boolean).length;
                              const refLabel =
                                sc.referenceType === "MODEL"
                                  ? "Ref: Foto Model"
                                  : sc.referenceType === "PRODUCT"
                                  ? "Ref: Foto Produk"
                                  : sc.referenceType === "MODEL_AND_PRODUCT"
                                  ? "Ref: Model + Produk"
                                  : sc.referenceType === "CONTINUITY_FRAME"
                                  ? `Ref: Frame Akhir Scene ${sc.sceneIndex - 1}`
                                  : "B-Roll Realistis";

                              return (
                                <div
                                  key={sc.sceneIndex}
                                  className="space-y-2 rounded-xl border border-[#E5E7EB] bg-[#F9FAFB] p-3 text-xs"
                                >
                                  <div className="flex flex-wrap items-center justify-between gap-1.5">
                                    <span className="font-bold text-[#0A2558] tabular-nums">
                                      Scene {sc.sceneIndex} ({timeLabel}) — {sc.roleLabel || `Adegan ${sc.sceneIndex}`}
                                    </span>
                                    <span
                                      className={`rounded-md px-1.5 py-0.5 text-[10px] font-semibold ${
                                        sc.referenceType
                                          ? "bg-[#DBEAFE] text-[#0A2558]"
                                          : "bg-[#E5E7EB] text-[#4B5563]"
                                      }`}
                                    >
                                      {refLabel}
                                    </span>
                                  </div>

                                  <div>
                                    <div className="mb-1 flex items-center justify-between">
                                      <span className="text-[11px] font-bold text-[#111827]">
                                        Dialog / Narasi VO (Indonesia)
                                      </span>
                                      <span
                                        className={`text-[10px] font-bold tabular-nums ${
                                          wordCount >= 10 ? "text-[#059669]" : "text-[#D97706]"
                                        }`}
                                      >
                                        {wordCount} kata
                                      </span>
                                    </div>
                                    <textarea
                                      rows={2}
                                      value={sc.voiceOverLine}
                                      onChange={(e) =>
                                        handleUpdateScriptScene(
                                          sc.sceneIndex,
                                          "voiceOverLine",
                                          e.target.value
                                        )
                                      }
                                      className="w-full rounded-lg border border-[#D1D5DB] bg-white px-2.5 py-1.5 text-xs text-[#111827] focus:border-[#0A2558] focus:outline-none"
                                    />
                                  </div>

                                  <div>
                                    <label className="mb-1 block text-[11px] font-bold text-[#111827]">
                                      Prompt Visual Meta AI (Inggris)
                                    </label>
                                    <textarea
                                      rows={3}
                                      value={sc.visualPrompt}
                                      onChange={(e) =>
                                        handleUpdateScriptScene(
                                          sc.sceneIndex,
                                          "visualPrompt",
                                          e.target.value
                                        )
                                      }
                                      className="w-full rounded-lg border border-[#D1D5DB] bg-white px-2.5 py-1.5 text-[11px] text-[#374151] focus:border-[#0A2558] focus:outline-none"
                                    />
                                  </div>
                                </div>
                              );
                            })}
                          </div>
                        ) : (
                          <div className="space-y-2.5 rounded-xl border border-[#E5E7EB] bg-[#F9FAFB] p-3.5 text-xs">
                            <div>
                              <div className="font-bold text-[#6B7280]">SCENE 1 · HOOK (0–5 dtk)</div>
                              <p className="mt-0.5 text-sm text-[#111827]">{state.script.hook}</p>
                            </div>
                            <div>
                              <div className="font-bold text-[#6B7280]">SCENE 2–5 · ISI / DEMO (5–25 dtk)</div>
                              <p className="mt-0.5 text-sm text-[#111827]">{state.script.body}</p>
                            </div>
                            <div>
                              <div className="font-bold text-[#6B7280]">SCENE 6 · CTA (25–30 dtk)</div>
                              <p className="mt-0.5 text-sm text-[#111827]">{state.script.cta}</p>
                            </div>
                          </div>
                        )}

                        <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
                          <div className="font-bold">Pemeriksaan Mandiri AI (Self-Critique)</div>
                          <p className="mt-1">{state.script.selfCritiqueNote}</p>
                        </div>

                        <input
                          type="text"
                          value={revisionNote}
                          onChange={(e) => setRevisionNote(e.target.value)}
                          placeholder="Catatan revisi opsional jika ingin buat ulang..."
                          className="min-h-[44px] w-full rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs text-[#111827] focus:border-[#0A2558] focus:outline-none"
                        />

                        <div className="grid grid-cols-2 gap-2.5">
                          <button
                            type="button"
                            onClick={() =>
                              state.selectedIdea && handleSelectIdea(state.selectedIdea, revisionNote)
                            }
                            className="flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border border-[#D1D5DB] bg-white px-3 py-2 text-xs font-semibold text-[#111827] hover:bg-[#F9FAFB]"
                          >
                            <RefreshCw className="h-3.5 w-3.5" />
                            <span>Buat Ulang</span>
                          </button>
                          <button
                            type="button"
                            onClick={handleApproveScript}
                            className="flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl bg-[#0A2558] px-3 py-2 text-xs font-bold text-white hover:bg-[#0D3275]"
                          >
                            <Check className="h-3.5 w-3.5" />
                            <span>Setuju Naskah</span>
                          </button>
                        </div>
                      </div>
                    )}
                  </>
                )}

                {state.activeStep === 5 && (
                  <>
                    {state.scenes.length === 0 ? (
                      <p className="text-sm text-[#6B7280]">
                        Setujui naskah di Langkah 4 terlebih dahulu untuk membuat 6 prompt visual Meta AI 9:16 (5 detik/scene = 30 detik), Voice-Over, dan file subtitle .SRT.
                      </p>
                    ) : (
                      <div className="space-y-3.5">
                        <div className="space-y-2.5">
                          <div className="text-xs font-bold text-[#111827]">
                            1. Daftar Prompt Siap Salin (6 Scene × 5 Detik = 30 Detik, 9:16)
                          </div>

                          <button
                            type="button"
                            onClick={async () => {
                              const allText = state.scenes
                                .map((sc) => {
                                  const t = sc.timeWindow || defaultTimeWindow(sc.sceneIndex);
                                  const r = sc.roleLabel ? ` — ${sc.roleLabel}` : "";
                                  return `Scene ${sc.sceneIndex} (${t})${r}\n[VO]: ${sc.voiceOverLine}\n[Prompt Meta AI]: ${sc.visualPrompt}`;
                                })
                                .join("\n\n");
                              const ok = await copyCaptionSafely(allText);
                              setStatusMsg(
                                ok
                                  ? "Semua 6 Prompt + Dialog VO berhasil disalin ke Clipboard!"
                                  : "Gagal menyalin semua prompt."
                              );
                            }}
                            className="flex min-h-[40px] w-full items-center justify-center gap-1.5 rounded-xl border border-[#0A2558] bg-[#EEF2FF] px-3 py-2 text-xs font-bold text-[#0A2558] hover:bg-[#E0E7FF]"
                          >
                            <Copy className="h-3.5 w-3.5" />
                            <span>Salin Semua Prompt (6 Scene)</span>
                          </button>

                          {state.scenes.map((sc) => {
                            const timeLabel = sc.timeWindow || defaultTimeWindow(sc.sceneIndex);
                            const refLabel =
                              sc.referenceType === "MODEL"
                                ? "Ref: Foto Model"
                                : sc.referenceType === "PRODUCT"
                                ? "Ref: Foto Produk Asli"
                                : sc.referenceType === "MODEL_AND_PRODUCT"
                                ? "Ref: Foto Model + Produk"
                                : "Photorealistic Otomatis";
                            return (
                              <div
                                key={sc.sceneIndex}
                                className="space-y-2 rounded-xl border border-[#E5E7EB] bg-[#F9FAFB] p-3 text-xs"
                              >
                                <div className="flex flex-wrap items-center justify-between gap-1.5">
                                  <span className="font-bold text-[#0A2558] tabular-nums">
                                    Scene {sc.sceneIndex} ({timeLabel})
                                    {sc.roleLabel ? ` — ${sc.roleLabel}` : ""}
                                  </span>
                                  <span
                                    className={`rounded-md px-1.5 py-0.5 text-[10px] font-semibold ${
                                      sc.referenceType
                                        ? "bg-[#DBEAFE] text-[#0A2558]"
                                        : "bg-[#E5E7EB] text-[#4B5563]"
                                    }`}
                                  >
                                    {refLabel}
                                  </span>
                                </div>
                                <p className="font-medium text-[#111827]">
                                  <span className="font-bold text-[#0A2558]">VO:</span> {sc.voiceOverLine}
                                </p>
                                <p className="text-[11px] leading-relaxed text-[#4B5563]">
                                  <span className="font-bold text-[#111827]">Prompt Meta AI:</span>{" "}
                                  {sc.visualPrompt}
                                </p>
                                <button
                                  type="button"
                                  onClick={async () => {
                                    const ok = await copyCaptionSafely(sc.visualPrompt);
                                    setStatusMsg(
                                      ok
                                        ? `Prompt Scene ${sc.sceneIndex} berhasil disalin ke Clipboard!`
                                        : `Gagal menyalin Prompt Scene ${sc.sceneIndex}.`
                                    );
                                  }}
                                  className="flex min-h-[36px] w-full items-center justify-center gap-1.5 rounded-lg border border-[#D1D5DB] bg-white px-2.5 py-1.5 text-[11px] font-semibold text-[#111827] hover:bg-[#F3F4F6]"
                                >
                                  <Copy className="h-3.5 w-3.5" />
                                  <span>Salin Prompt</span>
                                </button>
                              </div>
                            );
                          })}
                        </div>

                        <div className="grid grid-cols-2 gap-2">
                          <button
                            type="button"
                            onClick={handleToggleSpeech}
                            className="flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs font-semibold text-[#111827] hover:bg-[#F9FAFB]"
                          >
                            {isSpeaking ? <Square className="h-3.5 w-3.5" /> : <Volume2 className="h-3.5 w-3.5" />}
                            <span>{isSpeaking ? "Stop VO" : "Putar Suara VO"}</span>
                          </button>
                          <button
                            type="button"
                            onClick={handleDownloadSrt}
                            className="flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs font-semibold text-[#111827] hover:bg-[#F9FAFB]"
                          >
                            <Download className="h-3.5 w-3.5" />
                            <span>Unduh .SRT</span>
                          </button>
                        </div>

                        <div className="rounded-xl border border-[#E5E7EB] bg-[#F9FAFB] p-3 text-xs">
                          <div className="flex items-center justify-between">
                            <div>
                              <div className="font-semibold text-[#111827]">
                                Auto-Backup ke Google Drive (SAF)
                              </div>
                              <div className="text-[11px] text-[#6B7280]">
                                Folder: {state.driveFolderName}
                              </div>
                            </div>
                            <button
                              type="button"
                              onClick={() =>
                                setState((prev) => ({
                                  ...prev,
                                  autoDriveBackup: !prev.autoDriveBackup,
                                  driveFolderName: !prev.autoDriveBackup
                                    ? "Google Drive / KARYAFLOW_Backup"
                                    : "Belum dipilih",
                                }))
                              }
                              className={`relative inline-flex h-6 w-11 items-center rounded-full transition-colors ${
                                state.autoDriveBackup ? "bg-[#0A2558]" : "bg-[#D1D5DB]"
                              }`}
                            >
                              <span
                                className={`inline-block h-4 w-4 transform rounded-full bg-white transition-transform ${
                                  state.autoDriveBackup ? "translate-x-6" : "translate-x-1"
                                }`}
                              />
                            </button>
                          </div>
                        </div>

                        <div className="space-y-1.5 rounded-xl border border-[#E5E7EB] bg-[#F9FAFB] p-3 text-xs">
                          <div className="font-bold text-[#111827]">
                            Referensi Otomatis Meta AI (onShowFileChooser)
                          </div>
                          <div className={modelPhoto ? "text-[11px] font-medium text-[#059669]" : "text-[11px] text-[#6B7280]"}>
                            {modelPhoto
                              ? `✓ Foto Model (${modelPhoto.name}) → otomatis disuntikkan ke Scene 1, 2 & 6`
                              : "• Foto Model kosong → memakai deskripsi manusia Indonesia realistis"}
                          </div>
                          {state.contentGoal === "sales_affiliate" && (
                            <div
                              className={
                                productPhotos.length > 0
                                  ? "text-[11px] font-medium text-[#059669]"
                                  : "text-[11px] text-[#6B7280]"
                              }
                            >
                              {productPhotos.length > 0
                                ? `✓ ${productPhotos.length} Foto Produk Asli → otomatis disuntikkan ke Scene 3, 4, 5 & 6`
                                : "• Foto Produk belum dipilih (unggah 1–3 foto di pengaturan atas)"}
                            </div>
                          )}
                        </div>

                        {/* Bagian Lipat: Pengaturan Auto-Login Meta AI (Lokal di HP) */}
                        <div
                          className={`rounded-xl border text-xs transition-colors ${
                            metaLoginEmail && metaLoginPassword
                              ? "border-[#10B981] bg-[#ECFDF5]/60"
                              : "border-[#E5E7EB] bg-[#F9FAFB]"
                          }`}
                        >
                          <button
                            type="button"
                            onClick={() => setIsAutoLoginExpanded((prev) => !prev)}
                            className="flex min-h-[44px] w-full items-center justify-between gap-2 px-3 py-2.5 text-left"
                          >
                            <div className="flex items-center gap-2">
                              <Lock
                                className={`h-4 w-4 shrink-0 ${
                                  metaLoginEmail && metaLoginPassword
                                    ? "text-[#059669]"
                                    : "text-[#0A2558]"
                                }`}
                              />
                              <div>
                                <div className="font-bold text-[#111827]">
                                  Pengaturan Auto-Login Meta AI
                                </div>
                                <div
                                  className={`text-[11px] ${
                                    metaLoginEmail && metaLoginPassword
                                      ? "font-medium text-[#059669]"
                                      : "text-[#6B7280]"
                                  }`}
                                >
                                  {metaLoginEmail && metaLoginPassword
                                    ? "Tersimpan lokal di HP (siap auto-fill halaman login Meta/FB/IG)"
                                    : "Opsional · Simpan lokal di HP agar form login terisi otomatis"}
                                </div>
                              </div>
                            </div>
                            {isAutoLoginExpanded ? (
                              <ChevronUp className="h-4 w-4 shrink-0 text-[#4B5563]" />
                            ) : (
                              <ChevronDown className="h-4 w-4 shrink-0 text-[#4B5563]" />
                            )}
                          </button>

                          {isAutoLoginExpanded && (
                            <form
                              onSubmit={handleSaveMetaLoginLocal}
                              className="space-y-2.5 border-t border-[#E5E7EB] bg-white px-3 py-3 rounded-b-xl"
                            >
                              <p className="text-[11px] leading-relaxed text-[#6B7280]">
                                Data akun hanya disimpan lokal di perangkat (di Android menggunakan{" "}
                                <span className="font-mono">EncryptedSharedPreferences</span>), tidak pernah ditulis di kode sumber atau dikirim ke server.
                              </p>

                              <div>
                                <label className="mb-1 block text-[11px] font-semibold text-[#374151]">
                                  Email / Username Instagram atau Facebook
                                </label>
                                <input
                                  type="text"
                                  autoComplete="off"
                                  value={metaEmailInput}
                                  onChange={(e) => setMetaEmailInput(e.target.value)}
                                  placeholder="nama@email.com atau username_ig"
                                  className="min-h-[40px] w-full rounded-lg border border-[#D1D5DB] px-2.5 py-1.5 text-xs text-[#111827] focus:border-[#0A2558] focus:outline-none"
                                />
                              </div>

                              <div>
                                <label className="mb-1 block text-[11px] font-semibold text-[#374151]">
                                  Password
                                </label>
                                <div className="relative">
                                  <input
                                    type={showMetaPassword ? "text" : "password"}
                                    autoComplete="off"
                                    value={metaPasswordInput}
                                    onChange={(e) => setMetaPasswordInput(e.target.value)}
                                    placeholder="Masukkan password akun Meta/FB/IG"
                                    className="min-h-[40px] w-full rounded-lg border border-[#D1D5DB] py-1.5 pl-2.5 pr-10 text-xs text-[#111827] focus:border-[#0A2558] focus:outline-none"
                                  />
                                  <button
                                    type="button"
                                    onClick={() => setShowMetaPassword((prev) => !prev)}
                                    aria-label={
                                      showMetaPassword ? "Sembunyikan password" : "Lihat password"
                                    }
                                    className="absolute right-1.5 top-1/2 flex h-8 w-8 -translate-y-1/2 items-center justify-center rounded-md text-[#6B7280] hover:bg-[#F3F4F6]"
                                  >
                                    {showMetaPassword ? (
                                      <EyeOff className="h-4 w-4" />
                                    ) : (
                                      <Eye className="h-4 w-4" />
                                    )}
                                  </button>
                                </div>
                              </div>

                              <div className="flex items-center gap-2">
                                <button
                                  type="submit"
                                  className="min-h-[40px] flex-1 rounded-lg bg-[#0A2558] px-3 py-1.5 text-xs font-bold text-white hover:bg-[#0D3275]"
                                >
                                  Simpan di HP
                                </button>
                                {metaLoginEmail && metaLoginPassword && (
                                  <button
                                    type="button"
                                    onClick={handleClearMetaLoginLocal}
                                    className="min-h-[40px] rounded-lg border border-[#D1D5DB] px-3 py-1.5 text-xs font-semibold text-[#374151] hover:bg-[#F3F4F6]"
                                  >
                                    Hapus
                                  </button>
                                )}
                              </div>
                            </form>
                          )}
                        </div>

                        <div className="space-y-2 rounded-xl border border-[#E5E7EB] p-3">
                          <div className="flex flex-wrap items-center justify-between gap-2 text-xs font-bold text-[#111827]">
                            <span>Meta AI WebView & Auto-Downloader</span>
                            <div className="flex items-center gap-3">
                              <a
                                href="https://www.meta.ai"
                                target="_blank"
                                rel="noopener noreferrer"
                                className="inline-flex min-h-[36px] items-center gap-1 text-[#0A2558] hover:underline"
                              >
                                <ExternalLink className="h-3.5 w-3.5" />
                                <span>Login via Chrome</span>
                              </a>
                              <button
                                type="button"
                                onClick={() => setIsFullScreenMeta(true)}
                                className="inline-flex min-h-[36px] items-center gap-1 text-[#0A2558] hover:underline"
                              >
                                <Maximize2 className="h-3.5 w-3.5" />
                                <span>Mode Layar Penuh</span>
                              </button>
                            </div>
                          </div>

                          <div className="flex gap-2">
                            <button
                              type="button"
                              onClick={handleRunAutoPromptSimulation}
                              disabled={autoRunning || isMergingFinal}
                              className="flex min-h-[44px] flex-1 items-center justify-center gap-2 rounded-xl bg-[#0A2558] px-3 py-2 text-xs font-bold text-white hover:bg-[#0D3275] disabled:opacity-60"
                            >
                              <Play className="h-3.5 w-3.5" />
                              <span>
                                {autoRunning
                                  ? `Antrean Ketat Scene ${activeMetaScene}/6...`
                                  : "Jalankan Antrean Ketat (6 Scene)"}
                              </span>
                            </button>
                            <button
                              type="button"
                              onClick={handleResetProductionSimulation}
                              className="inline-flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border border-[#D1D5DB] bg-white px-3 py-2 text-xs font-bold text-[#374151] hover:bg-[#F3F4F6]"
                            >
                              <RefreshCw className="h-3.5 w-3.5" />
                              <span>Reset & Ulangi Produksi</span>
                            </button>
                          </div>

                          <div className="space-y-1 pt-1 text-[11px]">
                            <div className="font-semibold text-[#4B5563]">
                              Kesiapan Klip Asli 5 Detik ({state.downloadedScenes.length}/6 — antrean berurutan & frame continuity):
                            </div>
                            {[1, 2, 3, 4, 5, 6].map((num) => {
                              const ready = state.downloadedScenes.includes(num);
                              return (
                                <div
                                  key={num}
                                  className={`flex items-center gap-1.5 font-mono ${
                                    ready ? "text-[#059669]" : "text-[#9CA3AF]"
                                  }`}
                                >
                                  <FolderCheck className="h-3.5 w-3.5 shrink-0" />
                                  <span>
                                    Movies/KARYAFLOW_AI/karyaflow_scene_{num}.mp4{" "}
                                    {ready ? "(5s siap)" : "(menunggu giliran)"}
                                  </span>
                                </div>
                              );
                            })}
                          </div>

                          <button
                            type="button"
                            onClick={handleMergeFinal30sSimulation}
                            disabled={state.downloadedScenes.length < 6 || isMergingFinal || autoRunning}
                            className="flex min-h-[44px] w-full items-center justify-center gap-2 rounded-xl border border-[#0A2558] bg-[#EEF2FF] px-3 py-2 text-xs font-bold text-[#0A2558] hover:bg-[#E0E7FF] disabled:opacity-50"
                          >
                            <span>
                              {isMergingFinal
                                ? "Menggabungkan 6 Klip + VO TTS (Media3)..."
                                : "Gabungkan 6 Klip + VO TTS (Media3 30 Detik)"}
                            </span>
                          </button>

                          {state.finalVideoFileName && (
                            <div className="rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 font-mono text-[11px] font-semibold text-[#059669]">
                              Video Final 30s Siap: Movies/KARYAFLOW_AI/{state.finalVideoFileName}
                            </div>
                          )}
                        </div>

                        <button
                          type="button"
                          onClick={() => {
                            if (state.finalVideoFileName) {
                              setSelectedClipScene(0);
                            }
                            setState((prev) => ({ ...prev, activeStep: 6 }));
                          }}
                          className="min-h-[44px] w-full rounded-xl bg-[#0A2558] px-4 py-2.5 text-xs font-bold text-white"
                        >
                          Lanjut Cek Video (Titik Cek 2)
                        </button>
                      </div>
                    )}
                  </>
                )}

                {state.activeStep === 6 && (
                  <div className="space-y-3.5">
                    {(state.scenes.length > 0 || state.finalVideoFileName) && (
                      <div className="flex flex-wrap gap-1.5">
                        {state.finalVideoFileName && (
                          <button
                            type="button"
                            onClick={() => setSelectedClipScene(0)}
                            className={`min-h-[36px] rounded-lg border px-2.5 py-1 text-xs font-bold tabular-nums ${
                              selectedClipScene === 0
                                ? "border-[#0A2558] bg-[#0A2558] text-white"
                                : "border-[#E5E7EB] bg-[#F9FAFB] text-[#111827]"
                            }`}
                          >
                            Video Final 30s
                          </button>
                        )}
                        {state.scenes.map((sc) => (
                          <button
                            key={sc.sceneIndex}
                            type="button"
                            onClick={() => setSelectedClipScene(sc.sceneIndex)}
                            className={`min-h-[36px] rounded-lg border px-2.5 py-1 text-xs font-semibold tabular-nums ${
                              selectedClipScene === sc.sceneIndex
                                ? "border-[#0A2558] bg-[#0A2558] text-white"
                                : "border-[#E5E7EB] bg-[#F9FAFB] text-[#111827]"
                            }`}
                          >
                            Scene {sc.sceneIndex} ({sc.durationSec}s)
                          </button>
                        ))}
                      </div>
                    )}

                    <div className="mx-auto flex aspect-[9/16] max-h-[320px] flex-col items-center justify-between rounded-2xl bg-[#0F172A] p-4 text-center text-white">
                      <span className="break-all text-[11px] font-medium text-[#94A3B8]">
                        {selectedClipScene === 0 && state.finalVideoFileName
                          ? `Pratinjau ExoPlayer · Movies/KARYAFLOW_AI/${state.finalVideoFileName}`
                          : `Pratinjau ExoPlayer · Movies/KARYAFLOW_AI/karyaflow_scene_${selectedClipScene}.mp4`}
                      </span>
                      <div className="space-y-2 px-2">
                        <div className="text-sm font-bold text-[#F59E0B]">
                          {selectedClipScene === 0 && state.finalVideoFileName
                            ? "Video Final 30 Detik (6 Scene × 5s + VO TTS) · 9:16"
                            : `Scene ${selectedClipScene} · 5s (Asli) · 9:16`}
                        </div>
                        <p className="line-clamp-5 text-xs leading-relaxed text-[#E2E8F0]">
                          {selectedClipScene === 0 && state.script
                            ? `${state.script.hook} ${state.script.body} ${state.script.cta}`
                            : state.scenes.find((s) => s.sceneIndex === selectedClipScene)?.voiceOverLine ||
                              "Siapkan produksi 6 Scene di Langkah 5 untuk melihat pratinjau klip."}
                        </p>
                      </div>
                      <span className="font-mono text-[10px] text-[#64748B]">
                        {selectedClipScene === 0 && state.finalVideoFileName
                          ? "1080 × 1920 · 30fps · 30.0s (Media3 Transformer)"
                          : "1080 × 1920 · 30fps · 5.0s asli"}
                      </span>
                    </div>

                    <div className="grid grid-cols-2 gap-2.5">
                      <button
                        type="button"
                        onClick={() => setState((prev) => ({ ...prev, activeStep: 5 }))}
                        className="min-h-[44px] rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs font-semibold text-[#111827] hover:bg-[#F9FAFB]"
                      >
                        Ulangi Produksi
                      </button>
                      <button
                        type="button"
                        onClick={handleApproveVideo}
                        className="min-h-[44px] rounded-xl bg-[#0A2558] px-3 py-2 text-xs font-bold text-white hover:bg-[#0D3275]"
                      >
                        Setuju Tayang
                      </button>
                    </div>
                  </div>
                )}

                {state.activeStep === 7 && (
                  <div className="space-y-3">
                    {/* Sakelar Utama: Pengingat & Auto-Upload 3x Sehari (06:00, 13:00, 18:00) */}
                    <div
                      className={`rounded-xl border p-3 text-xs transition-colors ${
                        state.scheduleAutoUploadEnabled
                          ? "border-[#0A2558] bg-[#EEF2FF]"
                          : "border-[#E5E7EB] bg-[#F9FAFB]"
                      }`}
                    >
                      <div className="flex items-start justify-between gap-3">
                        <div className="flex items-start gap-2">
                          <AlarmClock className="mt-0.5 h-4 w-4 shrink-0 text-[#0A2558]" />
                          <div>
                            <div className="font-bold text-[#111827]">
                              Aktifkan Pengingat & Auto-Upload 3x Sehari (06:00, 13:00, 18:00)
                            </div>
                            <div className="mt-0.5 text-[11px] text-[#4B5563]">
                              {state.scheduleAutoUploadEnabled
                                ? "AlarmManager (setExactAndAllowWhileIdle) & WorkManager aktif setiap hari WIB."
                                : "Jadwal otomatis nonaktif — aktifkan untuk notifikasi 3x sehari."}
                            </div>
                          </div>
                        </div>
                        <button
                          type="button"
                          role="switch"
                          aria-checked={state.scheduleAutoUploadEnabled}
                          onClick={() =>
                            setState((prev) => ({
                              ...prev,
                              scheduleAutoUploadEnabled: !prev.scheduleAutoUploadEnabled,
                            }))
                          }
                          className={`relative mt-0.5 inline-flex h-6 w-11 shrink-0 items-center rounded-full transition-colors ${
                            state.scheduleAutoUploadEnabled ? "bg-[#0A2558]" : "bg-[#D1D5DB]"
                          }`}
                        >
                          <span
                            className={`inline-block h-4 w-4 transform rounded-full bg-white transition-transform ${
                              state.scheduleAutoUploadEnabled ? "translate-x-6" : "translate-x-1"
                            }`}
                          />
                        </button>
                      </div>
                    </div>

                    <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-2.5 text-xs">
                      <div className="font-bold text-[#059669]">Antrean Video Siap Upload (30 Detik · 9:16)</div>
                      <div className="mt-0.5 break-all font-mono text-[11px] text-[#065F46]">
                        Movies/KARYAFLOW_AI/{state.finalVideoFileName || "FINAL_30s.mp4"}
                      </div>
                    </div>

                    {state.captions.length === 0 ? (
                      <div className="rounded-xl border border-[#E5E7EB] bg-[#F9FAFB] p-3 text-xs text-[#6B7280]">
                        Setujui video di Langkah 6 untuk meracik <strong>1 Caption Terbaik Otomatis</strong> yang langsung tersalin ke Clipboard HP. Tombol 3 jadwal harian di bawah tetap bisa diuji sekarang.
                      </div>
                    ) : (
                      (() => {
                        const best = state.captions[0];
                        const fullText = `${best.caption}\n\n${best.hashtags}`;
                        return (
                          <div className="space-y-2 rounded-xl border border-[#E5E7EB] bg-[#F9FAFB] p-3 text-xs">
                            <div className="flex items-center justify-between gap-2">
                              <span className="font-bold text-[#0A2558]">
                                1 Caption Terbaik Otomatis
                              </span>
                              <span className="rounded-md bg-emerald-50 px-2 py-0.5 text-[10px] font-bold text-[#059669]">
                                {captionAutoCopied ? "Tersalin ke Clipboard ✓" : "Siap Tempel"}
                              </span>
                            </div>
                            <p className="whitespace-pre-line text-[#111827]">{best.caption}</p>
                            <p className="text-[#6B7280]">{best.hashtags}</p>
                            <button
                              type="button"
                              onClick={async () => {
                                const ok = await copyCaptionSafely(fullText);
                                setCaptionAutoCopied(ok);
                                if (ok) setStatusMsg("Caption terbaik tersalin ulang ke Clipboard.");
                              }}
                              className="flex min-h-[40px] w-full items-center justify-center gap-1.5 rounded-lg border border-[#D1D5DB] bg-white px-2.5 py-1.5 font-semibold text-[#111827] hover:bg-[#F3F4F6]"
                            >
                              <Copy className="h-3.5 w-3.5" />
                              <span>
                                {captionAutoCopied ? "Tersalin ke Clipboard · Salin Ulang" : "Salin Caption ke Clipboard"}
                              </span>
                            </button>
                          </div>
                        );
                      })()
                    )}

                    <div className="space-y-2.5">
                      <div className="text-xs font-bold text-[#111827]">
                        3 Kartu Jadwal Tayang Harian (06:00 · 13:00 · 18:00 WIB)
                      </div>

                      {DAILY_SCHEDULE_SLOTS.map((slot) => {
                        const slotState = state.slotStatuses[slot.slotNumber] ?? {
                          statusText: "Siap Tayang",
                          lastTriggeredLabel: "",
                          webhookSent: false,
                        };
                        const best = state.captions[0];
                        const captionPreview = best
                          ? `${best.caption} ${best.hashtags}`.trim()
                          : state.selectedIdea?.title || "";
                        const targetFile = state.finalVideoFileName || "FINAL_30s.mp4";
                        const isBusy = triggeringSlotNum === slot.slotNumber;

                        return (
                          <div
                            key={slot.slotNumber}
                            className="space-y-2.5 rounded-xl border border-[#E5E7EB] bg-white p-3 text-xs shadow-2xs"
                          >
                            <div className="flex items-center justify-between gap-2">
                              <span className="font-bold text-[#0A2558]">{slot.title}</span>
                              <span className="rounded-md bg-amber-100 px-2 py-0.5 text-[11px] font-extrabold text-amber-900 tabular-nums">
                                {slot.timeLabel}
                              </span>
                            </div>

                            <div
                              className={`text-[11px] font-medium ${
                                slotState.webhookSent ? "text-[#059669]" : "text-[#6B7280]"
                              }`}
                            >
                              Antrean: <span className="font-mono">{targetFile}</span> · {slotState.statusText}
                              {slotState.lastTriggeredLabel ? ` (${slotState.lastTriggeredLabel})` : ""}
                            </div>

                            {captionPreview && (
                              <div className="line-clamp-2 text-[11px] text-[#374151]">
                                Caption otomatis: “{captionPreview}”
                              </div>
                            )}

                            <div className="grid grid-cols-3 gap-1.5">
                              {SOCIAL_PLATFORMS.map((platform) => (
                                <button
                                  key={platform.id}
                                  type="button"
                                  onClick={() => handleShareToPlatform(slot, platform)}
                                  className={`flex min-h-[38px] items-center justify-center gap-1 rounded-lg px-2 py-1.5 text-[11px] font-bold text-white transition-colors ${platform.btnBg}`}
                                >
                                  <Share2 className="h-3 w-3 shrink-0" />
                                  <span>{platform.label}</span>
                                </button>
                              ))}
                            </div>

                            <button
                              type="button"
                              disabled={isBusy}
                              onClick={() => handleTriggerSlotSimulation(slot)}
                              className="flex min-h-[38px] w-full items-center justify-center gap-1.5 rounded-lg border border-[#D1D5DB] bg-[#F9FAFB] px-2.5 py-1.5 text-[11px] font-semibold text-[#111827] hover:bg-[#F3F4F6] disabled:opacity-60"
                            >
                              <BellRing className="h-3.5 w-3.5 text-[#0A2558]" />
                              <span>
                                {isBusy
                                  ? "Mengirim Notifikasi & Webhook..."
                                  : state.webhookUrl.trim()
                                  ? `Uji Notifikasi + Salin Caption + Webhook (${slot.timeLabel})`
                                  : `Uji Notifikasi Jadwal ${slot.timeLabel} + Salin Caption`}
                              </span>
                            </button>
                          </div>
                        );
                      })}
                    </div>

                    <button
                      type="button"
                      onClick={() => setState((prev) => ({ ...prev, activeStep: 8 }))}
                      className="min-h-[44px] w-full rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs font-semibold text-[#111827] hover:bg-[#F9FAFB]"
                    >
                      Sudah Tayang · Catat Analisa (Langkah 8)
                    </button>
                  </div>
                )}

                {state.activeStep === 8 && (
                  <form onSubmit={handleSaveAnalytics} className="space-y-3">
                    <p className="text-xs text-[#6B7280]">
                      Catat performa video ini untuk menjadi bahan riset Karyawan AI di siklus berikutnya:
                    </p>
                    <div className="grid grid-cols-2 gap-2.5">
                      <input
                        type="number"
                        min={0}
                        value={viewsInput}
                        onChange={(e) => setViewsInput(e.target.value)}
                        placeholder="Views (misal: 14500)"
                        className="min-h-[44px] rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs tabular-nums focus:border-[#0A2558] focus:outline-none"
                      />
                      <input
                        type="number"
                        min={0}
                        value={likesInput}
                        onChange={(e) => setLikesInput(e.target.value)}
                        placeholder="Likes (misal: 920)"
                        className="min-h-[44px] rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs tabular-nums focus:border-[#0A2558] focus:outline-none"
                      />
                    </div>
                    <textarea
                      rows={2}
                      value={notesInput}
                      onChange={(e) => setNotesInput(e.target.value)}
                      placeholder="Catatan evaluasi (hook, komentar penonton, jam tayang)..."
                      className="w-full rounded-xl border border-[#D1D5DB] px-3 py-2 text-xs focus:border-[#0A2558] focus:outline-none"
                    />
                    <button
                      type="submit"
                      className="min-h-[44px] w-full rounded-xl bg-[#0A2558] px-4 py-2 text-xs font-bold text-white hover:bg-[#0D3275]"
                    >
                      Simpan Insight Analisa
                    </button>

                    {state.insights.length > 0 && (
                      <div className="space-y-2 border-t border-[#E5E7EB] pt-3">
                        <div className="text-xs font-bold text-[#111827]">
                          Riwayat Insight Tersimpan ({state.insights.length})
                        </div>
                        {state.insights.slice(0, 4).map((ins) => (
                          <div
                            key={ins.id}
                            className="rounded-xl border border-[#E5E7EB] bg-[#F9FAFB] p-2.5 text-xs"
                          >
                            <div className="font-semibold text-[#111827]">
                              {ins.ideaTitle} · {ins.niche}
                            </div>
                            <div className="mt-0.5 text-[#6B7280] tabular-nums">
                              {ins.views.toLocaleString("id-ID")} views · {ins.likes.toLocaleString("id-ID")} likes — {ins.notes}
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </form>
                )}
              </div>
            </aside>
          </div>
        </main>
      )}

      {isFullScreenMeta && (
        <div className="fixed inset-0 z-50 flex flex-col bg-white">
          <div className="flex items-center justify-between bg-[#0A2558] px-4 py-3 text-white">
            <div>
              <div className="text-sm font-bold">Mode Layar Penuh — Meta AI Studio</div>
              <div className="text-xs text-[#D1D5DB]">
                {metaProgress > 0 && metaProgress < 100
                  ? `Memuat https://www.meta.ai (${metaProgress}%)...`
                  : "Di Android APK asli, WebView memuat https://www.meta.ai dengan Chrome User-Agent & CookieManager persisten."}
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-1.5">
              <button
                type="button"
                onClick={() => setIsZoomed70((prev) => !prev)}
                className={`flex min-h-[36px] items-center gap-1 rounded-lg px-2.5 py-1 text-[11px] font-bold transition-colors ${
                  isZoomed70
                    ? "bg-[#F59E0B] text-[#111827]"
                    : "border border-white/30 bg-white/10 text-white hover:bg-white/20"
                }`}
              >
                <span>{isZoomed70 ? "Normal 100%" : "Zoom 70%"}</span>
              </button>
              <button
                type="button"
                onClick={() =>
                  setStatusMsg(
                    "Di Android APK, tombol ▼ Gulir Bawah menjalankan webView.pageDown(true) & window.scrollBy(0, 300) pada seluruh div/iframe agar tombol Verifikasi reCAPTCHA langsung terjangkau."
                  )
                }
                className="flex min-h-[36px] items-center gap-1 rounded-lg bg-[#F59E0B] px-2.5 py-1 text-[11px] font-bold text-[#111827] hover:bg-[#D97706]"
              >
                <span>▼ Gulir Bawah</span>
              </button>
              <a
                href="https://www.meta.ai"
                target="_blank"
                rel="noopener noreferrer"
                className="flex min-h-[36px] items-center gap-1 rounded-lg border border-white/30 bg-white/10 px-2.5 py-1 text-[11px] font-semibold text-white hover:bg-white/20"
              >
                <ExternalLink className="h-3 w-3" />
                <span>Buka di Chrome</span>
              </a>
              <button
                type="button"
                onClick={() => setShowMetaControls((prev) => !prev)}
                className="flex min-h-[36px] items-center gap-1 rounded-lg border border-white/30 bg-white/10 px-2.5 py-1 text-[11px] font-semibold hover:bg-white/20"
              >
                <span>{showMetaControls ? "Sembunyikan Kontrol ▲" : "Tampilkan Kontrol ▼"}</span>
              </button>
              <button
                type="button"
                onClick={() => {
                  setMetaProgress(25);
                  setTimeout(() => setMetaProgress(75), 220);
                  setTimeout(() => setMetaProgress(100), 480);
                }}
                aria-label="Muat Ulang Meta AI"
                className="flex min-h-[40px] items-center gap-1 rounded-lg border border-white/25 px-2.5 py-1.5 text-xs font-semibold hover:bg-white/10"
              >
                <RefreshCw className="h-3.5 w-3.5" />
                <span>Muat Ulang</span>
              </button>
              <button
                type="button"
                onClick={() => setIsFullScreenMeta(false)}
                className="flex min-h-[44px] min-w-[44px] items-center justify-center rounded-lg hover:bg-white/10"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
          </div>

          {metaProgress > 0 && metaProgress < 100 && (
            <div className="h-1 w-full bg-[#E5E7EB]">
              <div
                className="h-1 bg-[#F59E0B] transition-all"
                style={{ width: `${metaProgress}%` }}
              />
            </div>
          )}

          {showMetaControls && state.scenes.length > 0 && (
            <div className="border-b border-[#E5E7EB] bg-[#F9FAFB] px-4 py-2.5">
              <div className="mx-auto flex max-w-4xl flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap gap-1.5">
                  {state.scenes.map((sc) => (
                    <button
                      key={sc.sceneIndex}
                      type="button"
                      onClick={() => setActiveMetaScene(sc.sceneIndex)}
                      className={`min-h-[34px] rounded-lg border px-2.5 py-1 text-xs font-semibold ${
                        activeMetaScene === sc.sceneIndex
                          ? "border-[#0A2558] bg-[#0A2558] text-white"
                          : "border-[#D1D5DB] bg-white text-[#111827]"
                      }`}
                    >
                      Scene {sc.sceneIndex}
                    </button>
                  ))}
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    onClick={handleRunAutoPromptSimulation}
                    disabled={autoRunning}
                    className="flex min-h-[36px] items-center gap-1.5 rounded-lg bg-[#F59E0B] px-3 py-1.5 text-xs font-bold text-[#111827] hover:bg-[#D97706] disabled:opacity-60"
                  >
                    <Play className="h-3.5 w-3.5" />
                    <span>
                      {autoRunning
                        ? "Auto-Prompt Berjalan..."
                        : `Jalankan Auto-Prompt (${state.scenes.length} Scene)`}
                    </span>
                  </button>
                  <button
                    type="button"
                    onClick={async () => {
                      const target =
                        state.scenes.find((s) => s.sceneIndex === activeMetaScene) ?? state.scenes[0];
                      if (!target) return;
                      const ok = await copyCaptionSafely(target.visualPrompt);
                      setStatusMsg(
                        ok
                          ? `Prompt Scene ${target.sceneIndex} ditempel & disalin ke Clipboard! Siap ditempel ke meta.ai.`
                          : `Prompt Scene ${target.sceneIndex} siap dipakai di meta.ai.`
                      );
                    }}
                    className="flex min-h-[36px] items-center gap-1.5 rounded-lg bg-[#0A2558] px-3 py-1.5 text-xs font-bold text-white hover:bg-[#0D3275]"
                  >
                    <Copy className="h-3.5 w-3.5" />
                    <span>Tempel Prompt Scene {activeMetaScene}</span>
                  </button>
                </div>
              </div>
            </div>
          )}

          <div className="flex flex-1 flex-col items-center justify-center gap-4 bg-[#F3F4F6] p-6 text-center">
            <div className="max-w-md rounded-xl border border-blue-200 bg-blue-50 px-4 py-2.5 text-xs font-medium text-[#0A2558]">
              Zero-Click Auto-Start Aktif: di APK Android, menekan <strong>Setuju Naskah</strong> langsung membuka layar penuh Meta AI Studio. Jika kotak input <span className="font-mono">[contenteditable=&quot;true&quot;]</span> terdeteksi, 6 prompt langsung dikirim otomatis via <span className="font-mono">execCommand(&apos;insertText&apos;)</span> setelah jeda 1,5 detik; jika halaman login muncul, Toast pengingat tampil dan auto-prompt lanjut otomatis setelah login.
            </div>
            {metaLoginEmail && metaLoginPassword && (
              <div className="max-w-md rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-xs font-medium text-[#065F46]">
                Auto-Fill Login Meta AI Aktif (lokal): saat halaman login Meta / Facebook / Instagram muncul di WebView Android, kolom email & password otomatis terisi sehingga kamu tinggal menekan tombol Log In (atau selesaikan 2FA) dan sesi tersimpan permanen via <span className="font-mono">CookieManager.flush()</span>.
              </div>
            )}
            <p className="max-w-md text-sm text-[#4B5563]">
              Browser keamanan memblokir meta.ai di dalam iframe web. Pada APK Android KARYAFLOW AI (v1.0.3), `MetaAiWebViewPanel.kt` menjalankan WebView asli berlayar penuh (Chrome User-Agent tanpa `; wv`, `CookieManager`, Auto-Fill Login lokal, Zero-Click Auto-Start 1,5s, `MutationObserver`, & tombol cadangan manual).
            </p>
            <a
              href="https://www.meta.ai"
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex min-h-[44px] items-center gap-2 rounded-xl bg-[#0A2558] px-4 py-2 text-xs font-bold text-white"
            >
              <ExternalLink className="h-4 w-4" />
              <span>Buka meta.ai di Tab Baru</span>
            </a>
          </div>
        </div>
      )}
    </div>
  );
}
