import { useEffect, useMemo, useRef, useState } from "react";
import {
  AlarmClock,
  BellRing,
  Check,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Clapperboard,
  Clock,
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
  Monitor,
  Package,
  Play,
  RefreshCw,
  Share2,
  SlidersHorizontal,
  Smartphone,
  Square,
  TrendingUp,
  User,
  Volume2,
  X,
} from "lucide-react";
import {
  ASPECT_RATIO_OPTIONS,
  AUDIENCE_TARGETS,
  AnalyticsInsight,
  AspectRatioCode,
  AudienceTarget,
  CONTENT_GOALS,
  CaptionOption,
  ContentGoal,
  DAILY_SCHEDULE_SLOTS,
  DEFAULT_MASTER_VISUAL_ANCHOR,
  DramaSeriesProfile,
  GEMINI_VOICE_OPTIONS,
  GeminiVoiceOption,
  NICHE_PRESETS,
  SCENE_COUNT_OPTIONS,
  SOCIAL_PLATFORMS,
  STORY_GENRES,
  SalesProductBrief,
  ScenePrompt,
  ScheduleSlotDef,
  SocialPlatformDef,
  StoryGenreId,
  TrendingTopic,
  VideoIdea,
  VideoScript,
  WORKFLOW_STEPS,
  appendMetaAiAudioAndCaption,
  buildConsistentVisualPrompt,
  buildDemoCaptions,
  buildDemoDramaBible,
  buildDemoIdeas,
  buildDemoScenes,
  buildDemoScript,
  buildSrtFromScenes,
  defaultTimeWindow,
  getAspectOption,
  getGenreDef,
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
  audienceTarget: AudienceTarget;
  selectedAspectRatio: AspectRatioCode;
  selectedGenre: StoryGenreId;
  selectedSceneCount: number;
  selectedVoiceOption: GeminiVoiceOption;
  contentGoal: ContentGoal;
  dramaSeriesProfile: DramaSeriesProfile;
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

const DEFAULT_DRAMA_PROFILE: DramaSeriesProfile = {
  seriesTitle: "",
  episodeNumber: 1,
  synopsis: "",
  characterBible: "",
  lastCliffhangerSummary: "",
};

const DEFAULT_STUDIO_STATE: StudioState = {
  audienceTarget: "ID",
  selectedAspectRatio: "9:16",
  selectedGenre: "DRAMA_ID",
  selectedSceneCount: 6,
  selectedVoiceOption: "Aoede",
  contentGoal: "education_viral",
  dramaSeriesProfile: DEFAULT_DRAMA_PROFILE,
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
        dramaSeriesProfile: {
          ...DEFAULT_DRAMA_PROFILE,
          ...(parsed.dramaSeriesProfile ?? {}),
        },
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
const RECENT_IDEAS_STORAGE_KEY = "karyaflow_recent_ideas_v1";

function loadInitialRecentIdeas(): string[] {
  try {
    const raw = localStorage.getItem(RECENT_IDEAS_STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed)) {
        return parsed.filter((x): x is string => typeof x === "string" && x.trim().length > 0).slice(0, 15);
      }
    }
  } catch {
    // Ignore malformed local storage
  }
  return [];
}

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
  const [isStudioConfigExpanded, setIsStudioConfigExpanded] = useState(true);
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
  const [trendingTopics, setTrendingTopics] = useState<TrendingTopic[]>([]);
  const [isLoadingTrends, setIsLoadingTrends] = useState(false);
  const [trendsFilterByNiche, setTrendsFilterByNiche] = useState(false);
  const [trendsError, setTrendsError] = useState<string | null>(null);
  const [recentIdeaHistory, setRecentIdeaHistory] = useState<string[]>(loadInitialRecentIdeas);
  const audioPlayerRef = useRef<HTMLAudioElement | null>(null);

  useEffect(() => {
    setIsStudioConfigExpanded(state.activeStep === 1);
  }, [state.activeStep]);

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

  useEffect(() => {
    try {
      localStorage.setItem(RECENT_IDEAS_STORAGE_KEY, JSON.stringify(recentIdeaHistory.slice(0, 15)));
    } catch {
      // Ignore storage quota issues
    }
  }, [recentIdeaHistory]);

  async function fetchTrendingTopics(geo: AudienceTarget) {
    setIsLoadingTrends(true);
    setTrendsError(null);
    try {
      const res = await fetch(`/api/trends?geo=${geo}`);
      const json = await res.json();
      if (!res.ok) {
        throw new Error(json.error || "Gagal memuat Google Trends RSS.");
      }
      setTrendingTopics(Array.isArray(json.topics) ? json.topics : []);
    } catch (err) {
      setTrendsError(err instanceof Error ? err.message : "Gagal memuat Google Trends.");
    } finally {
      setIsLoadingTrends(false);
    }
  }

  useEffect(() => {
    fetchTrendingTopics(state.audienceTarget);
  }, [state.audienceTarget]);

  const effectiveNiche = useMemo(() => {
    if (state.nichePreset === "Custom Niche") {
      return state.customNiche.trim() || "Teknologi & HP";
    }
    return state.nichePreset;
  }, [state.nichePreset, state.customNiche]);

  const filteredTrends = useMemo(() => {
    if (!trendsFilterByNiche) return trendingTopics;
    const tokens = effectiveNiche
      .toLowerCase()
      .split(/[\s&/,_-]+/)
      .filter((t) => t.length >= 3);
    if (tokens.length === 0) return trendingTopics;
    const matched = trendingTopics.filter((topic) =>
      tokens.some((tok) => topic.title.toLowerCase().includes(tok))
    );
    return matched.length > 0 ? matched : trendingTopics;
  }, [trendingTopics, trendsFilterByNiche, effectiveNiche]);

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

  async function handleGenerateDramaEpisode(isNextEpisode: boolean) {
    setErrorMsg(null);
    setStatusMsg(null);
    setIsLoading(true);
    const currentProfile = state.dramaSeriesProfile;
    const prevCliffhanger =
      state.script?.cliffhangerSummary?.trim() || currentProfile.lastCliffhangerSummary;
    const targetEpisode = isNextEpisode
      ? Math.max(2, (currentProfile.episodeNumber || 1) + 1)
      : Math.max(1, currentProfile.episodeNumber || 1);
    const activeGenre = getGenreDef(state.selectedGenre);

    setLoadingMsg(
      isNextEpisode
        ? `Menyusun lanjutan otomatis Episode ${targetEpisode} (${activeGenre.label} · 60s)...`
        : `Membuat Character Bible & naskah Episode ${targetEpisode} (${activeGenre.label} · 6×10s = 60s)...`
    );

    try {
      let profile: DramaSeriesProfile = {
        ...currentProfile,
        episodeNumber: targetEpisode,
        lastCliffhangerSummary: isNextEpisode ? prevCliffhanger : currentProfile.lastCliffhangerSummary,
      };

      if (!profile.seriesTitle.trim() || !profile.characterBible.trim()) {
        const bibleRes = await callStudioApi<Pick<DramaSeriesProfile, "seriesTitle" | "synopsis" | "characterBible">>(
          {
            action: "drama_bible",
            niche: effectiveNiche,
            contentGoal: "drama_series",
            audienceTarget: state.audienceTarget,
            aspectRatio: state.selectedAspectRatio,
            storyGenre: state.selectedGenre,
          },
          () =>
            buildDemoDramaBible(
              effectiveNiche,
              state.selectedGenre,
              state.audienceTarget,
              profile,
              false
            )
        );
        profile = {
          ...profile,
          seriesTitle: bibleRes.seriesTitle || profile.seriesTitle,
          synopsis: bibleRes.synopsis || profile.synopsis,
          characterBible: bibleRes.characterBible || profile.characterBible,
        };
      }

      const epIdea: VideoIdea = {
        id: `drama_ep_${targetEpisode}`,
        title: `${profile.seriesTitle || "Drama Series"} — Episode ${targetEpisode}`,
        hookAngle: isNextEpisode && profile.lastCliffhangerSummary
          ? profile.lastCliffhangerSummary
          : profile.synopsis || `Opening Hook Episode ${targetEpisode}`,
        angleTag: `${activeGenre.label} • Ep ${targetEpisode}`,
        trendSource: `${activeGenre.label} (${state.selectedAspectRatio})`,
      };

      const referenceSummary = {
        hasModelPhoto: modelPhoto !== null,
        productPhotoCount: 0,
      };

      const script = await callStudioApi<VideoScript>(
        {
          action: "script",
          niche: effectiveNiche,
          contentGoal: "drama_series",
          audienceTarget: state.audienceTarget,
          aspectRatio: state.selectedAspectRatio,
          storyGenre: state.selectedGenre,
          dramaProfile: profile,
          sceneCount: 6,
          trendingTopics,
          idea: epIdea,
          referenceSummary,
        },
        () =>
          buildDemoScript(
            effectiveNiche,
            epIdea,
            undefined,
            "drama_series",
            state.salesBrief,
            referenceSummary,
            6,
            state.audienceTarget,
            state.selectedAspectRatio,
            state.selectedGenre,
            profile
          )
      );

      const updatedProfile: DramaSeriesProfile = {
        ...profile,
        lastCliffhangerSummary: script.cliffhangerSummary?.trim() || profile.lastCliffhangerSummary,
      };

      setAutoRunning(false);
      setActiveMetaScene(1);
      setSelectedClipScene(1);
      setState((prev) => ({
        ...prev,
        contentGoal: "drama_series",
        selectedSceneCount: 6,
        dramaSeriesProfile: updatedProfile,
        ideas: [epIdea],
        selectedIdea: epIdea,
        script,
        scenes: [],
        srtContent: "",
        downloadedScenes: [],
        finalVideoFileName: null,
        captions: [],
        activeStep: 4,
      }));
      setStatusMsg(
        `Naskah Episode ${targetEpisode} (${updatedProfile.seriesTitle}) · 6 Adegan × 10 Detik = 60 Detik (${state.selectedAspectRatio}) siap dicek di Langkah 4!`
      );
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Gagal membuat episode Drama Series.");
    } finally {
      setIsLoading(false);
    }
  }

  async function handleStartDailyCycle() {
    if (state.contentGoal === "drama_series") {
      await handleGenerateDramaEpisode(false);
      return;
    }
    setErrorMsg(null);
    setStatusMsg(null);
    setIsLoading(true);
    const scCount = state.selectedSceneCount || 6;
    const totalSeconds = scCount * 5;
    setLoadingMsg(
      `Karyawan AI sedang meriset 5 ide video (${effectiveNiche} · ${getGenreDef(state.selectedGenre).label} · ${state.selectedAspectRatio})...`
    );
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
          audienceTarget: state.audienceTarget,
          aspectRatio: state.selectedAspectRatio,
          storyGenre: state.selectedGenre,
          dramaProfile: state.dramaSeriesProfile,
          sceneCount: scCount,
          trendingTopics,
          recentIdeaHistory,
          salesBrief: state.salesBrief,
          insightContext: insightSummary,
        },
        () =>
          buildDemoIdeas(
            effectiveNiche,
            state.insights,
            state.contentGoal,
            state.salesBrief,
            state.audienceTarget,
            trendingTopics,
            state.selectedGenre,
            state.dramaSeriesProfile
          )
      );

      if (ideas.length > 0) {
        setRecentIdeaHistory((prev) =>
          Array.from(new Set([...ideas.map((i) => i.title), ...prev])).slice(0, 15)
        );
      }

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
        setLoadingMsg(`Langkah 2 selesai · Menulis & memeriksa naskah ${scCount} Scene (${totalSeconds}s)...`);
        const script = await callStudioApi<VideoScript>(
          {
            action: "script",
            niche: effectiveNiche,
            contentGoal: state.contentGoal,
            audienceTarget: state.audienceTarget,
            aspectRatio: state.selectedAspectRatio,
            storyGenre: state.selectedGenre,
            dramaProfile: state.dramaSeriesProfile,
            sceneCount: scCount,
            trendingTopics,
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
              referenceSummary,
              scCount,
              state.audienceTarget,
              state.selectedAspectRatio,
              state.selectedGenre,
              state.dramaSeriesProfile
            )
        );
        setState((prev) => ({
          ...prev,
          selectedIdea: bestIdea,
          script,
          activeStep: 4,
        }));
        setStatusMsg(
          `Ide #1 dipilih otomatis & naskah ${scCount} Scene (${totalSeconds}s) selesai diperiksa AI. Menunggu persetujuanmu di Langkah 4.`
        );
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
    const isDrama = state.contentGoal === "drama_series";
    const scCount = isDrama ? 6 : state.selectedSceneCount || 6;
    const perSceneSec = isDrama ? 10 : 5;
    const totalSeconds = scCount * perSceneSec;
    setLoadingMsg(`Menulis naskah ${totalSeconds} detik (${scCount} Scene × ${perSceneSec} detik) lalu diperiksa mandiri oleh AI...`);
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
          audienceTarget: state.audienceTarget,
          aspectRatio: state.selectedAspectRatio,
          storyGenre: state.selectedGenre,
          dramaProfile: state.dramaSeriesProfile,
          sceneCount: scCount,
          trendingTopics,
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
            referenceSummary,
            scCount,
            state.audienceTarget,
            state.selectedAspectRatio,
            state.selectedGenre,
            state.dramaSeriesProfile
          )
      );
      setState((prev) => ({
        ...prev,
        selectedIdea: idea,
        script,
        dramaSeriesProfile:
          isDrama && script.cliffhangerSummary?.trim()
            ? { ...prev.dramaSeriesProfile, lastCliffhangerSummary: script.cliffhangerSummary.trim() }
            : prev.dramaSeriesProfile,
        activeStep: 4,
      }));
      setStatusMsg(`Naskah ${scCount} Scene (${totalSeconds}s) selesai diperiksa AI. Menunggu persetujuanmu di Langkah 4.`);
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
            .slice(1, Math.max(2, updatedScenes.length - 1))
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
    const isDrama = state.contentGoal === "drama_series";
    const scCount = isDrama ? 6 : state.script.scenes?.length || state.selectedSceneCount || 6;
    const perSceneSec = isDrama ? 10 : 5;
    const totalSeconds = scCount * perSceneSec;
    setLoadingMsg(
      `Menyiapkan ${scCount} prompt visual Meta AI ${state.selectedAspectRatio} (${perSceneSec} detik/scene = ${totalSeconds} detik), Voice-Over Gemini & .SRT...`
    );
    const referenceSummary = {
      hasModelPhoto: modelPhoto !== null,
      productPhotoCount: state.contentGoal === "sales_affiliate" ? productPhotos.length : 0,
    };
    try {
      const hasEditedScenes =
        Array.isArray(state.script.scenes) && state.script.scenes.length >= 3;

      const rawScenes = hasEditedScenes
        ? state.script.scenes!
        : await callStudioApi<ScenePrompt[]>(
            {
              action: "production",
              niche: effectiveNiche,
              contentGoal: state.contentGoal,
              audienceTarget: state.audienceTarget,
              aspectRatio: state.selectedAspectRatio,
              storyGenre: state.selectedGenre,
              dramaProfile: state.dramaSeriesProfile,
              sceneCount: scCount,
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
                referenceSummary,
                "",
                scCount,
                state.audienceTarget,
                state.selectedAspectRatio,
                state.selectedGenre,
                state.dramaSeriesProfile
              )
          );
      const anchor =
        state.script.masterVisualAnchor?.trim() ||
        (isDrama && state.dramaSeriesProfile.characterBible?.trim()) ||
        DEFAULT_MASTER_VISUAL_ANCHOR;
      const scenes = rawScenes.map((sc, idx) => {
        const dur = isDrama ? 10 : sc.durationSec || 5;
        return {
          ...sc,
          sceneIndex: idx + 1,
          timeWindow: sc.timeWindow || defaultTimeWindow(idx + 1, dur),
          durationSec: dur,
          visualPrompt: buildConsistentVisualPrompt(
            sc.visualPrompt,
            anchor,
            idx + 1,
            state.selectedAspectRatio,
            state.selectedGenre
          ),
        };
      });
      const srtContent = buildSrtFromScenes(scenes);
      setSelectedClipScene(1);
      setActiveMetaScene(1);
      setState((prev) => ({
        ...prev,
        scenes,
        srtContent,
        downloadedScenes: [],
        finalVideoFileName: null,
        dramaSeriesProfile:
          isDrama && state.script?.cliffhangerSummary?.trim()
            ? { ...prev.dramaSeriesProfile, lastCliffhangerSummary: state.script.cliffhangerSummary.trim() }
            : prev.dramaSeriesProfile,
        activeStep: 5,
      }));
      setIsFullScreenMeta(true);
      setStatusMsg(
        `Naskah disetujui! Produksi lama dibersihkan & membuka Meta AI Studio (${scenes.length} Scene × ${perSceneSec}s = ${totalSeconds}s · ${state.selectedAspectRatio}, antrean berurutan ketat)...`
      );
      setTimeout(() => {
        runAutoPromptWithScenes(scenes);
      }, 650);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : "Gagal membuat paket produksi.");
    } finally {
      setIsLoading(false);
    }
  }

  async function handleToggleSpeech() {
    if (!state.script) return;
    if (isSpeaking) {
      if (audioPlayerRef.current) {
        audioPlayerRef.current.pause();
        audioPlayerRef.current = null;
      }
      if ("speechSynthesis" in window) {
        window.speechSynthesis.cancel();
      }
      setIsSpeaking(false);
      return;
    }

    const text =
      state.scenes.length > 0
        ? state.scenes.map((s) => s.voiceOverLine).join(". ")
        : `${state.script.hook}. ${state.script.body}. ${state.script.cta}`;
    if (!text.trim()) return;

    setIsSpeaking(true);
    if (!state.isDemoMode) {
      try {
        const res = await fetch("/api/tts", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({
            text,
            voiceName: state.selectedVoiceOption,
            audienceTarget: state.audienceTarget,
            storyGenre: state.selectedGenre,
          }),
        });
        const json = await res.json();
        if (res.ok && json.audioBase64) {
          const audio = new Audio(`data:${json.mimeType || "audio/wav"};base64,${json.audioBase64}`);
          audioPlayerRef.current = audio;
          audio.onended = () => {
            setIsSpeaking(false);
            audioPlayerRef.current = null;
          };
          audio.onerror = () => {
            setIsSpeaking(false);
            audioPlayerRef.current = null;
          };
          await audio.play();
          return;
        }
      } catch {
        // Fall through to browser Web Speech fallback
      }
    }

    if (!("speechSynthesis" in window)) {
      setIsSpeaking(false);
      return;
    }
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = state.audienceTarget === "US" ? "en-US" : "id-ID";
    utterance.onend = () => setIsSpeaking(false);
    utterance.onerror = () => setIsSpeaking(false);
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
    const scCount = state.scenes.length || state.selectedSceneCount || 6;
    setAutoRunning(false);
    setActiveMetaScene(1);
    setSelectedClipScene(1);
    setState((prev) => ({
      ...prev,
      downloadedScenes: [],
      finalVideoFileName: null,
    }));
    setStatusMsg(
      `Produksi direset dari nol: daftar klip dikosongkan (0/${scCount} Scene), file sementara lama dihapus, dan obrolan Meta AI dimuat ulang.`
    );
  }

  function runAutoPromptWithScenes(targetScenes: ScenePrompt[]) {
    if (targetScenes.length === 0) return;
    const perSceneSec = targetScenes[0]?.durationSec || (state.contentGoal === "drama_series" ? 10 : 5);
    const totalSeconds = targetScenes.reduce((acc, s) => acc + (s.durationSec || perSceneSec), 0);
    const hasModel = modelPhoto !== null;
    const hasProduct = state.contentGoal === "sales_affiliate" && productPhotos.length > 0;
    setAutoRunning(true);
    setState((prev) => ({ ...prev, downloadedScenes: [], finalVideoFileName: null }));
    setStatusMsg(
      `Antrean Berurutan Ketat aktif: mengirim Scene 1/${targetScenes.length} (${state.selectedAspectRatio} · ${getGenreDef(state.selectedGenre).label}) & menunggu selesai...`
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
          `Semua ${targetScenes.length} klip asli (${perSceneSec} detik/klip) tersimpan berurutan sebagai karyaflow_scene_1..${targetScenes.length}.mp4. Klik Gabungkan Media3 untuk membuat video utuh ${totalSeconds} detik (${state.selectedAspectRatio}).`
        );
      }
    };

    setTimeout(() => runStep(0), 650);
  }

  function handleRunAutoPromptSimulation() {
    runAutoPromptWithScenes(state.scenes);
  }

  function handleMergeFinal30sSimulation() {
    const isDrama = state.contentGoal === "drama_series";
    const scCount = state.scenes.length || (isDrama ? 6 : state.selectedSceneCount) || 6;
    const perSceneSec = state.scenes[0]?.durationSec || (isDrama ? 10 : 5);
    const totalSeconds = scCount * perSceneSec;
    if (state.downloadedScenes.length < scCount) {
      setErrorMsg(`Unduh lengkap ${scCount} klip scene (karyaflow_scene_1..${scCount}.mp4) terlebih dahulu sebelum menggabungkan.`);
      return;
    }
    setErrorMsg(null);
    setIsMergingFinal(true);
    setStatusMsg(
      `Media3 Transformer sedang menggabungkan ${scCount} klip (backsound ${getGenreDef(state.selectedGenre).label} 20%) + Voice Over Gemini ${state.selectedVoiceOption} 100% menjadi 1 video ${state.selectedAspectRatio} (${totalSeconds} detik)...`
    );
    setTimeout(() => {
      const fileName = `FINAL_${totalSeconds}s_${Date.now()}.mp4`;
      setIsMergingFinal(false);
      setSelectedClipScene(0);
      setState((prev) => ({
        ...prev,
        finalVideoFileName: fileName,
        activeStep: 6,
      }));
      setStatusMsg(
        `Video final ${totalSeconds} detik (${state.selectedAspectRatio}) selesai digabung: Movies/KARYAFLOW_AI/${fileName}${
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
          audienceTarget: state.audienceTarget,
          aspectRatio: state.selectedAspectRatio,
          storyGenre: state.selectedGenre,
          dramaProfile: state.dramaSeriesProfile,
          salesBrief: state.salesBrief,
          idea: state.selectedIdea,
          script: state.script,
        },
        () =>
          buildDemoCaptions(
            effectiveNiche,
            state.selectedIdea!,
            state.contentGoal,
            state.salesBrief,
            state.audienceTarget,
            state.selectedGenre,
            state.dramaSeriesProfile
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

    const isDrama = state.contentGoal === "drama_series";
    const scCount = state.scenes.length || (isDrama ? 6 : state.selectedSceneCount) || 6;
    const perSceneSec = state.scenes[0]?.durationSec || (isDrama ? 10 : 5);
    const totalSeconds = scCount * perSceneSec;
    const videoFileName = state.finalVideoFileName || `FINAL_${totalSeconds}s.mp4`;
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
              aspectRatio: state.selectedAspectRatio,
              storyGenre: state.selectedGenre,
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
      `Waktunya Tayang Slot ${slot.periodName} (${slot.timeLabel})! Video ${totalSeconds} detik (${state.selectedAspectRatio}) siap di-upload ke Facebook, TikTok & YouTube. Caption tersalin ke Clipboard${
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
    <div className="min-h-screen bg-[#0B0F19] text-[#F8FAFC] antialiased">
      {/* Top Bar Contract: 3 clean single-line zones separated by gap-8 */}
      <header className="sticky top-0 z-30 border-b border-[#232D45] bg-[#0B0F19]/90 backdrop-blur-md">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-8 px-4 py-2.5 sm:px-6">
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setViewMode("studio");
            }}
            className="whitespace-nowrap shrink-0 text-base font-extrabold tracking-tight text-[#F8FAFC]"
          >
            KARYAFLOW STUDIO
          </a>

          <nav className="flex items-center gap-6 text-sm font-medium">
            <button
              type="button"
              onClick={() => setViewMode("studio")}
              className={`min-h-[44px] whitespace-nowrap shrink-0 border-b-2 px-1 transition-colors ${
                viewMode === "studio"
                  ? "border-[#6366F1] text-[#F8FAFC] font-semibold"
                  : "border-transparent text-[#94A3B8] hover:text-[#F8FAFC]"
              }`}
            >
              Studio
            </button>
            <button
              type="button"
              onClick={() => setViewMode("android")}
              className={`min-h-[44px] whitespace-nowrap shrink-0 border-b-2 px-1 transition-colors ${
                viewMode === "android"
                  ? "border-[#6366F1] text-[#F8FAFC] font-semibold"
                  : "border-transparent text-[#94A3B8] hover:text-[#F8FAFC]"
              }`}
            >
              Android Source
            </button>
          </nav>

          <div className="shrink-0">
            <button
              type="button"
              onClick={handleStartDailyCycle}
              disabled={isLoading}
              className="min-h-[44px] whitespace-nowrap shrink-0 rounded-xl bg-[#6366F1] px-4 py-2 text-xs font-semibold text-[#F8FAFC] transition-colors hover:bg-[#5558E6] disabled:opacity-60"
            >
              {state.contentGoal === "drama_series"
                ? `Buat Ep ${state.dramaSeriesProfile.episodeNumber}`
                : "Mulai Produksi"}
            </button>
          </div>
        </div>
      </header>

      {viewMode === "android" ? (
        <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6">
          <div className="mb-6 flex flex-col justify-between gap-4 rounded-2xl border border-[#232D45] bg-[#131A2B] p-5 sm:flex-row sm:items-center">
            <div>
              <h1 className="text-lg font-bold text-[#F8FAFC]">
                Native Android Source (Kotlin + Jetpack Compose + Material 3 + Room)
              </h1>
              <p className="mt-1 text-sm text-[#94A3B8]">
                Dark Studio Pro v1.0.21 — Gradle, Room, Gemini REST client, Media3 ExoPlayer, Meta AI WebView &amp; GitHub Actions APK workflow.
              </p>
            </div>
            <div className="shrink-0 font-mono text-xs text-[#06B6D4]">
              gradle :app:assembleDebug
            </div>
          </div>

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
            <aside className="rounded-2xl border border-[#232D45] bg-[#131A2B] p-3 lg:col-span-4">
              <div className="px-3 py-2 text-xs font-semibold text-[#94A3B8]">
                File Proyek ({androidFiles.length})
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
                          ? "bg-[#1B2540] border border-[#6366F1] font-semibold text-[#F8FAFC]"
                          : "border border-transparent text-[#94A3B8] hover:bg-[#0E1422] hover:text-[#F8FAFC]"
                      }`}
                    >
                      <Code2 className="h-4 w-4 shrink-0 opacity-75" />
                      <span className="truncate font-mono">{file.path}</span>
                    </button>
                  );
                })}
              </div>
            </aside>

            <section className="overflow-hidden rounded-2xl border border-[#232D45] bg-[#131A2B] lg:col-span-8">
              <div className="flex items-center justify-between border-b border-[#232D45] px-4 py-3">
                <span className="truncate font-mono text-xs font-semibold text-[#F8FAFC]">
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
                  className="flex min-h-[40px] items-center gap-1.5 rounded-lg border border-[#232D45] bg-[#0E1422] px-3 py-1.5 text-xs font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                >
                  {copiedCode ? (
                    <Check className="h-3.5 w-3.5 text-[#10B981]" />
                  ) : (
                    <Copy className="h-3.5 w-3.5" />
                  )}
                  <span>{copiedCode ? "Tersalin" : "Salin Kode"}</span>
                </button>
              </div>
              <pre className="max-h-[620px] overflow-auto bg-[#0B0F19] p-4 font-mono text-xs leading-relaxed text-[#E2E8F0]">
                <code>{activeAndroidFile?.content || ""}</code>
              </pre>
            </section>
          </div>
        </main>
      ) : (
        <main id="top" className="mx-auto max-w-7xl px-4 pb-24 pt-5 sm:px-6 lg:pb-10">
          {/* Studio Spec Bar & Workspace Switches */}
          <div className="mb-4 flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
            <div className="space-y-0.5">
              <h1 className="text-xl font-extrabold tracking-tight text-[#F8FAFC] sm:text-2xl [text-wrap:balance]">
                Studio Produksi Video
              </h1>
              <div className="flex flex-wrap items-center gap-2 text-xs text-[#94A3B8] tabular-nums">
                <span className="font-semibold text-[#06B6D4]">
                  {state.selectedAspectRatio}
                </span>
                <span aria-hidden="true">•</span>
                <span>
                  {state.contentGoal === "drama_series"
                    ? `${getGenreDef(state.selectedGenre).label} • 6x10s (60s)`
                    : `${effectiveNiche} • ${state.selectedSceneCount}x5s`}
                </span>
                <span aria-hidden="true">•</span>
                <span className="font-mono text-[11px] whitespace-nowrap">v1.0.21</span>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-4">
              <label className="flex min-h-[44px] cursor-pointer items-center gap-2.5 text-xs font-semibold text-[#94A3B8]">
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
                  className={`relative inline-flex h-6 w-11 items-center rounded-full border transition-colors ${
                    state.autoSelectBestIdea
                      ? "border-[#6366F1] bg-[#6366F1]"
                      : "border-[#232D45] bg-[#131A2B]"
                  }`}
                >
                  <span
                    className={`inline-block h-4 w-4 transform rounded-full bg-[#F8FAFC] transition-transform ${
                      state.autoSelectBestIdea ? "translate-x-5.5" : "translate-x-1"
                    }`}
                  />
                </button>
              </label>

              <label className="flex min-h-[44px] cursor-pointer items-center gap-2.5 text-xs font-semibold text-[#94A3B8]">
                <span>{state.isDemoMode ? "Mode Demo" : "Gemini Live"}</span>
                <button
                  type="button"
                  role="switch"
                  aria-checked={!state.isDemoMode}
                  onClick={() =>
                    setState((prev) => ({ ...prev, isDemoMode: !prev.isDemoMode }))
                  }
                  className={`relative inline-flex h-6 w-11 items-center rounded-full border transition-colors ${
                    !state.isDemoMode
                      ? "border-[#10B981] bg-[#10B981]"
                      : "border-[#F59E0B]/60 bg-[#F59E0B]/20"
                  }`}
                >
                  <span
                    className={`inline-block h-4 w-4 transform rounded-full bg-[#F8FAFC] transition-transform ${
                      !state.isDemoMode ? "translate-x-5.5" : "translate-x-1"
                    }`}
                  />
                </button>
              </label>
            </div>
          </div>

          {/* Horizontal Pipeline Stepper */}
          <div className="mb-5 rounded-2xl border border-[#232D45] bg-[#131A2B] p-2.5">
            <div className="flex items-center gap-1.5 overflow-x-auto">
              {WORKFLOW_STEPS.map((step, index) => {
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
                  <div key={step.stepNumber} className="flex shrink-0 items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() =>
                        setState((prev) => ({ ...prev, activeStep: step.stepNumber }))
                      }
                      className={`flex min-h-[44px] shrink-0 items-center gap-2 whitespace-nowrap rounded-xl border px-3 py-2 text-xs font-semibold transition-colors ${
                        isActive
                          ? isCheckpoint
                            ? "border-[#F59E0B] bg-[#1B2540] text-[#F8FAFC]"
                            : "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                          : isCompleted
                          ? "border-[#10B981]/40 bg-[#0E1422] text-[#F8FAFC] hover:border-[#10B981]"
                          : "border-[#232D45] bg-[#0E1422] text-[#94A3B8] hover:border-[#334155] hover:text-[#F8FAFC]"
                      }`}
                    >
                      <span
                        className={`inline-flex h-5 w-5 shrink-0 items-center justify-center rounded-full text-[11px] font-bold tabular-nums ${
                          isActive
                            ? isCheckpoint
                              ? "bg-[#F59E0B] text-[#0B0F19]"
                              : "bg-[#6366F1] text-[#F8FAFC]"
                            : isCompleted
                            ? "bg-[#10B981]/20 text-[#10B981]"
                            : "bg-[#131A2B] text-[#94A3B8]"
                        }`}
                      >
                        {isCompleted ? <Check className="h-3 w-3" /> : step.stepNumber}
                      </span>
                      <span>{step.title}</span>
                    </button>
                    {index < WORKFLOW_STEPS.length - 1 && (
                      <div
                        aria-hidden="true"
                        className={`h-px w-3 shrink-0 ${
                          isCompleted ? "bg-[#10B981]/60" : "bg-[#232D45]"
                        }`}
                      />
                    )}
                  </div>
                );
              })}
            </div>
          </div>

          <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-12">
            {/* Left Column: Collapsible Studio Configuration & Active Summary */}
            <section className="space-y-4 lg:col-span-7">
              <div className="overflow-hidden rounded-2xl border border-[#232D45] bg-[#131A2B]">
                <button
                  type="button"
                  onClick={() => setIsStudioConfigExpanded((prev) => !prev)}
                  className="flex min-h-[56px] w-full items-center justify-between gap-3 px-4 py-3 text-left transition-colors hover:bg-[#1B2540]/60"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border border-[#232D45] bg-[#0E1422] text-[#06B6D4]">
                      <SlidersHorizontal className="h-4 w-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-sm font-bold text-[#F8FAFC]">
                        Konfigurasi Studio
                      </div>
                      <div className="truncate text-xs text-[#94A3B8]">
                        {state.contentGoal === "drama_series"
                          ? `Drama Series · ${state.selectedAspectRatio} · ${getGenreDef(state.selectedGenre).label} · 6x10s (60s)`
                          : `${CONTENT_GOALS.find((g) => g.id === state.contentGoal)?.label} · ${state.selectedAspectRatio} · ${effectiveNiche} · ${state.selectedSceneCount}x5s`}
                      </div>
                    </div>
                  </div>
                  {isStudioConfigExpanded ? (
                    <ChevronUp className="h-4 w-4 shrink-0 text-[#94A3B8]" />
                  ) : (
                    <ChevronDown className="h-4 w-4 shrink-0 text-[#94A3B8]" />
                  )}
                </button>

                {isStudioConfigExpanded && (
                  <div className="space-y-4 border-t border-[#232D45] p-4">
                    {/* Mode Produksi */}
                    <div>
                      <div className="mb-2 text-xs font-semibold text-[#94A3B8]">
                        Mode Produksi
                      </div>
                      <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
                        {CONTENT_GOALS.map((goal) => {
                          const active = state.contentGoal === goal.id;
                          return (
                            <button
                              key={goal.id}
                              type="button"
                              onClick={() =>
                                setState((prev) => ({
                                  ...prev,
                                  contentGoal: goal.id,
                                  selectedSceneCount:
                                    goal.id === "drama_series" ? 6 : prev.selectedSceneCount,
                                }))
                              }
                              className={`min-h-[48px] rounded-xl border px-3 py-2 text-left text-xs font-bold transition-colors ${
                                active
                                  ? "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                                  : "border-[#232D45] bg-[#0E1422] text-[#94A3B8] hover:border-[#334155] hover:text-[#F8FAFC]"
                              }`}
                            >
                              {goal.label}
                            </button>
                          );
                        })}
                      </div>
                    </div>

                    {/* Orientasi Layar & Target Audiens */}
                    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                      <div>
                        <div className="mb-2 text-xs font-semibold text-[#94A3B8]">
                          Orientasi Layar ({getAspectOption(state.selectedAspectRatio).shortLabel})
                        </div>
                        <div className="grid grid-cols-1 gap-2">
                          {ASPECT_RATIO_OPTIONS.map((aspect) => {
                            const active = state.selectedAspectRatio === aspect.id;
                            return (
                              <button
                                key={aspect.id}
                                type="button"
                                onClick={() =>
                                  setState((prev) => ({
                                    ...prev,
                                    selectedAspectRatio: aspect.id,
                                  }))
                                }
                                className={`flex min-h-[48px] items-center gap-2.5 rounded-xl border px-3 py-2 text-left transition-colors ${
                                  active
                                    ? "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                                    : "border-[#232D45] bg-[#0E1422] text-[#94A3B8] hover:border-[#334155] hover:text-[#F8FAFC]"
                                }`}
                              >
                                {aspect.id === "9:16" ? (
                                  <Smartphone className="h-4 w-4 shrink-0 text-[#06B6D4]" />
                                ) : (
                                  <Monitor className="h-4 w-4 shrink-0 text-[#06B6D4]" />
                                )}
                                <div className="min-w-0">
                                  <div className="truncate text-xs font-bold">{aspect.label}</div>
                                  <div className="text-[11px] text-[#94A3B8] tabular-nums">
                                    {aspect.resolutionLabel}
                                  </div>
                                </div>
                              </button>
                            );
                          })}
                        </div>
                      </div>

                      <div>
                        <div className="mb-2 text-xs font-semibold text-[#94A3B8]">
                          Target Pasar &amp; Bahasa
                        </div>
                        <div className="grid grid-cols-1 gap-2">
                          {AUDIENCE_TARGETS.map((target) => {
                            const active = state.audienceTarget === target.id;
                            return (
                              <button
                                key={target.id}
                                type="button"
                                onClick={() =>
                                  setState((prev) => ({ ...prev, audienceTarget: target.id }))
                                }
                                className={`min-h-[48px] rounded-xl border px-3 py-2 text-left transition-colors ${
                                  active
                                    ? "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                                    : "border-[#232D45] bg-[#0E1422] text-[#94A3B8] hover:border-[#334155] hover:text-[#F8FAFC]"
                                }`}
                              >
                                <div className="text-xs font-bold">{target.label}</div>
                                <div className="text-[11px] text-[#94A3B8]">{target.subtitle}</div>
                              </button>
                            );
                          })}
                        </div>
                      </div>
                    </div>

                    {/* Genre (HANYA untuk Drama Series) */}
                    {state.contentGoal === "drama_series" && (
                      <div>
                        <div className="mb-2 text-xs font-semibold text-[#94A3B8]">
                          Genre Film / Drama ({getGenreDef(state.selectedGenre).label})
                        </div>
                        <div className="flex flex-wrap gap-2">
                          {STORY_GENRES.map((genre) => {
                            const active = state.selectedGenre === genre.id;
                            return (
                              <button
                                key={genre.id}
                                type="button"
                                onClick={() =>
                                  setState((prev) => ({ ...prev, selectedGenre: genre.id }))
                                }
                                className={`min-h-[44px] whitespace-nowrap rounded-xl border px-3 py-2 text-xs font-semibold transition-colors ${
                                  active
                                    ? "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                                    : "border-[#232D45] bg-[#0E1422] text-[#94A3B8] hover:border-[#334155] hover:text-[#F8FAFC]"
                                }`}
                              >
                                {genre.label}
                              </button>
                            );
                          })}
                        </div>
                      </div>
                    )}

                    {/* Durasi Drama Series vs Jumlah Scene & Suara VO Reguler */}
                    {state.contentGoal === "drama_series" ? (
                      <div>
                        <div className="mb-2 text-xs font-semibold text-[#94A3B8]">
                          Durasi Drama Series (Terkunci 60s)
                        </div>
                        <div className="rounded-xl border border-[#6366F1]/40 bg-[#1B2540] px-3 py-2.5 text-xs font-semibold text-[#F8FAFC] tabular-nums">
                          Terkunci: 6 Adegan × 10 Detik = 60 Detik (VO Global Nonaktif)
                        </div>
                      </div>
                    ) : (
                      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                        <div>
                          <div className="mb-2 text-xs font-semibold text-[#94A3B8]">
                            {`Jumlah Scene (${state.selectedSceneCount} × 5s = ${
                              state.selectedSceneCount * 5
                            }s)`}
                          </div>
                          <div className="flex flex-wrap gap-1.5">
                            {SCENE_COUNT_OPTIONS.map((count) => {
                              const active = state.selectedSceneCount === count;
                              return (
                                <button
                                  key={count}
                                  type="button"
                                  onClick={() =>
                                    setState((prev) => ({ ...prev, selectedSceneCount: count }))
                                  }
                                  className={`min-h-[44px] whitespace-nowrap rounded-xl border px-3 py-2 text-xs font-semibold tabular-nums transition-colors ${
                                    active
                                      ? "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                                      : "border-[#232D45] bg-[#0E1422] text-[#94A3B8] hover:text-[#F8FAFC]"
                                  }`}
                                >
                                  {count} ({count * 5}s)
                                </button>
                              );
                            })}
                          </div>
                        </div>

                        <div>
                          <div className="mb-2 text-xs font-semibold text-[#94A3B8]">
                            Suara Voice-Over Gemini
                          </div>
                          <div className="flex flex-wrap gap-1.5">
                            {GEMINI_VOICE_OPTIONS.map((voice) => {
                              const active = state.selectedVoiceOption === voice.id;
                              return (
                                <button
                                  key={voice.id}
                                  type="button"
                                  onClick={() =>
                                    setState((prev) => ({
                                      ...prev,
                                      selectedVoiceOption: voice.id,
                                    }))
                                  }
                                  className={`min-h-[44px] rounded-xl border px-3 py-2 text-xs font-semibold transition-colors ${
                                    active
                                      ? "border-[#06B6D4] bg-[#1B2540] text-[#F8FAFC]"
                                      : "border-[#232D45] bg-[#0E1422] text-[#94A3B8] hover:text-[#F8FAFC]"
                                  }`}
                                >
                                  {voice.label} · {voice.tone}
                                </button>
                              );
                            })}
                          </div>
                        </div>
                      </div>
                    )}

                    {/* Drama Series Character Bible */}
                    {state.contentGoal === "drama_series" && (
                      <div className="space-y-3 rounded-xl border border-[#232D45] bg-[#0E1422] p-3.5">
                        <div className="flex items-center justify-between gap-2">
                          <div>
                            <div className="text-xs font-bold text-[#F8FAFC]">
                              Character Bible &amp; Lokasi Tetap
                            </div>
                            <div className="text-[11px] text-[#94A3B8]">
                              Dikunci untuk konsistensi episode · Episode {state.dramaSeriesProfile.episodeNumber}
                            </div>
                          </div>
                          <span className="font-mono text-xs font-bold text-[#06B6D4] tabular-nums">
                            EP {state.dramaSeriesProfile.episodeNumber}
                          </span>
                        </div>

                        <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
                          <div className="sm:col-span-2">
                            <label className="mb-1 block text-[11px] font-semibold text-[#94A3B8]">
                              Judul Series
                            </label>
                            <input
                              type="text"
                              value={state.dramaSeriesProfile.seriesTitle}
                              onChange={(e) =>
                                setState((prev) => ({
                                  ...prev,
                                  dramaSeriesProfile: {
                                    ...prev.dramaSeriesProfile,
                                    seriesTitle: e.target.value,
                                  },
                                }))
                              }
                              placeholder='Contoh: "Janji di Stasiun Terakhir"'
                              className="min-h-[44px] w-full rounded-xl border border-[#232D45] bg-[#131A2B] px-3 py-2 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                            />
                          </div>
                          <div>
                            <label className="mb-1 block text-[11px] font-semibold text-[#94A3B8]">
                              Episode ke-
                            </label>
                            <input
                              type="number"
                              min={1}
                              value={state.dramaSeriesProfile.episodeNumber}
                              onChange={(e) =>
                                setState((prev) => ({
                                  ...prev,
                                  dramaSeriesProfile: {
                                    ...prev.dramaSeriesProfile,
                                    episodeNumber: Math.max(1, Number(e.target.value) || 1),
                                  },
                                }))
                              }
                              className="min-h-[44px] w-full rounded-xl border border-[#232D45] bg-[#131A2B] px-3 py-2 text-xs tabular-nums text-[#F8FAFC] focus:border-[#6366F1] focus:outline-none"
                            />
                          </div>
                        </div>

                        <div>
                          <label className="mb-1 block text-[11px] font-semibold text-[#94A3B8]">
                            Sinopsis Cerita Bersambung
                          </label>
                          <textarea
                            rows={2}
                            value={state.dramaSeriesProfile.synopsis}
                            onChange={(e) =>
                              setState((prev) => ({
                                ...prev,
                                dramaSeriesProfile: {
                                  ...prev.dramaSeriesProfile,
                                  synopsis: e.target.value,
                                },
                              }))
                            }
                            placeholder="Kosongkan agar dibuat otomatis oleh AI bersama Character Bible."
                            className="w-full rounded-xl border border-[#232D45] bg-[#131A2B] px-3 py-2 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                          />
                        </div>

                        <div>
                          <label className="mb-1 block text-[11px] font-semibold text-[#94A3B8]">
                            Character Bible &amp; Lokasi Tetap (Inggris untuk Meta AI)
                          </label>
                          <textarea
                            rows={2}
                            value={state.dramaSeriesProfile.characterBible}
                            onChange={(e) =>
                              setState((prev) => ({
                                ...prev,
                                dramaSeriesProfile: {
                                  ...prev.dramaSeriesProfile,
                                  characterBible: e.target.value,
                                },
                              }))
                            }
                            placeholder="Deskripsi wajah, pakaian tetap, warna, dan lokasi adegan..."
                            className="w-full rounded-xl border border-[#232D45] bg-[#131A2B] px-3 py-2 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                          />
                        </div>

                        {state.dramaSeriesProfile.lastCliffhangerSummary && (
                          <div className="rounded-xl border border-[#F59E0B]/40 bg-[#F59E0B]/10 px-3 py-2 text-[11px] text-[#FDE68A]">
                            <span className="font-bold text-[#F59E0B]">
                              Cliffhanger Sebelumnya:{" "}
                            </span>
                            {state.dramaSeriesProfile.lastCliffhangerSummary}
                          </div>
                        )}

                        <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                          <button
                            type="button"
                            onClick={() => handleGenerateDramaEpisode(false)}
                            disabled={isLoading}
                            className="min-h-[44px] rounded-xl bg-[#6366F1] px-3 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6] disabled:opacity-60"
                          >
                            Buat Episode {state.dramaSeriesProfile.episodeNumber}
                          </button>
                          <button
                            type="button"
                            onClick={() => handleGenerateDramaEpisode(true)}
                            disabled={isLoading}
                            className="min-h-[44px] rounded-xl border border-[#6366F1] bg-[#1B2540] px-3 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#232F52] disabled:opacity-60"
                          >
                            Lanjut Episode {state.dramaSeriesProfile.episodeNumber + 1}
                          </button>
                        </div>
                      </div>
                    )}

                    {/* Sales Product Brief */}
                    {state.contentGoal === "sales_affiliate" && (
                      <div className="grid grid-cols-1 gap-2.5 rounded-xl border border-[#232D45] bg-[#0E1422] p-3.5">
                        <div>
                          <label className="mb-1 block text-[11px] font-semibold text-[#94A3B8]">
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
                            placeholder='Contoh: "TWS Bluetooth Bass"'
                            className="min-h-[44px] w-full rounded-xl border border-[#232D45] bg-[#131A2B] px-3 py-2 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                          />
                        </div>
                        <div>
                          <label className="mb-1 block text-[11px] font-semibold text-[#94A3B8]">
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
                            placeholder='Contoh: "Gratis ongkir, garansi 1 tahun"'
                            className="min-h-[44px] w-full rounded-xl border border-[#232D45] bg-[#131A2B] px-3 py-2 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                          />
                        </div>
                        <div>
                          <label className="mb-1 block text-[11px] font-semibold text-[#94A3B8]">
                            Masalah Target Pembeli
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
                            placeholder='Contoh: "Suara pecah & baterai cepat habis"'
                            className="min-h-[44px] w-full rounded-xl border border-[#232D45] bg-[#131A2B] px-3 py-2 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                          />
                        </div>
                      </div>
                    )}

                    {/* Reference Photo Uploads (HANYA untuk Konten Biasa & Konten Jualan) */}
                    {state.contentGoal !== "drama_series" && (
                    <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                      <div
                        className={`rounded-xl border bg-[#0E1422] p-3 transition-colors ${
                          modelPhoto ? "border-[#6366F1]" : "border-[#232D45]"
                        }`}
                      >
                        <input
                          ref={modelPhotoInputRef}
                          type="file"
                          accept="image/*"
                          onChange={handleModelPhotoSelect}
                          className="hidden"
                        />
                        <div className="flex items-center gap-1.5 text-xs font-bold text-[#F8FAFC]">
                          <User className="h-3.5 w-3.5 text-[#06B6D4]" />
                          <span>Foto Model (Opsional)</span>
                        </div>
                        <p className="mt-0.5 text-[11px] text-[#94A3B8]">
                          Referensi konsistensi wajah di Scene 1
                        </p>

                        {modelPhoto ? (
                          <div className="mt-2 space-y-2">
                            <div className="relative overflow-hidden rounded-xl border border-[#232D45]">
                              <img
                                src={modelPhoto.dataUrl}
                                alt={modelPhoto.name}
                                className="h-24 w-full object-cover"
                              />
                              <button
                                type="button"
                                onClick={() => {
                                  setModelPhoto(null);
                                  setStatusMsg("Foto Model dihapus.");
                                }}
                                aria-label="Hapus foto model"
                                className="absolute right-1.5 top-1.5 flex h-7 w-7 items-center justify-center rounded-md bg-[#0B0F19]/85 text-[#F8FAFC] hover:bg-[#0B0F19]"
                              >
                                <X className="h-3.5 w-3.5" />
                              </button>
                            </div>
                            <button
                              type="button"
                              onClick={() => modelPhotoInputRef.current?.click()}
                              className="min-h-[40px] w-full rounded-lg border border-[#232D45] bg-[#131A2B] px-2.5 py-1 text-[11px] font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                            >
                              Ganti Foto Model
                            </button>
                          </div>
                        ) : (
                          <button
                            type="button"
                            onClick={() => modelPhotoInputRef.current?.click()}
                            className="mt-2.5 flex min-h-[44px] w-full items-center justify-center gap-1.5 rounded-xl border border-dashed border-[#334155] bg-[#131A2B] px-3 py-2 text-xs font-semibold text-[#06B6D4] hover:border-[#6366F1]"
                          >
                            <ImageIcon className="h-3.5 w-3.5" />
                            <span>Pilih Foto Model</span>
                          </button>
                        )}
                      </div>

                      {state.contentGoal === "sales_affiliate" && (
                        <div
                          className={`rounded-xl border bg-[#0E1422] p-3 transition-colors ${
                            productPhotos.length > 0 ? "border-[#6366F1]" : "border-[#232D45]"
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
                          <div className="flex items-center gap-1.5 text-xs font-bold text-[#F8FAFC]">
                            <Package className="h-3.5 w-3.5 text-[#06B6D4]" />
                            <span>Foto Produk ({productPhotos.length}/3)</span>
                          </div>
                          <p className="mt-0.5 text-[11px] text-[#94A3B8]">
                            Disuntik ke seluruh adegan produk
                          </p>

                          {productPhotos.length > 0 ? (
                            <div className="mt-2 space-y-2">
                              <div className="grid grid-cols-3 gap-1.5">
                                {productPhotos.map((item) => (
                                  <div
                                    key={item.id}
                                    className="relative overflow-hidden rounded-lg border border-[#232D45] bg-[#131A2B]"
                                  >
                                    <img
                                      src={item.dataUrl}
                                      alt={item.name}
                                      className="h-16 w-full object-cover"
                                    />
                                    <button
                                      type="button"
                                      onClick={() =>
                                        setProductPhotos((prev) =>
                                          prev.filter((p) => p.id !== item.id)
                                        )
                                      }
                                      aria-label={`Hapus ${item.name}`}
                                      className="absolute right-1 top-1 flex h-6 w-6 items-center justify-center rounded bg-[#0B0F19]/85 text-[#F8FAFC]"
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
                                    className="min-h-[40px] flex-1 rounded-lg border border-[#232D45] bg-[#131A2B] px-2 py-1 text-[11px] font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                                  >
                                    + Tambah
                                  </button>
                                )}
                                <button
                                  type="button"
                                  onClick={() => setProductPhotos([])}
                                  className="min-h-[40px] flex-1 rounded-lg border border-[#232D45] bg-[#131A2B] px-2 py-1 text-[11px] font-semibold text-[#94A3B8] hover:text-[#F8FAFC]"
                                >
                                  Hapus Semua
                                </button>
                              </div>
                            </div>
                          ) : (
                            <button
                              type="button"
                              onClick={() => productPhotosInputRef.current?.click()}
                              className="mt-2.5 flex min-h-[44px] w-full items-center justify-center gap-1.5 rounded-xl border border-dashed border-[#334155] bg-[#131A2B] px-3 py-2 text-xs font-semibold text-[#06B6D4] hover:border-[#6366F1]"
                            >
                              <ImageIcon className="h-3.5 w-3.5" />
                              <span>Pilih 1–3 Foto Produk</span>
                            </button>
                          )}
                        </div>
                      )}
                    </div>
                    )}

                    {/* Niche Selection (HANYA untuk Konten Biasa & Konten Jualan) */}
                    {state.contentGoal !== "drama_series" && (
                    <div>
                      <div className="mb-2 text-xs font-semibold text-[#94A3B8]">
                        Topik / Niche Konten
                      </div>
                      <div className="flex flex-wrap gap-2">
                        {NICHE_PRESETS.map((preset) => {
                          const selected = state.nichePreset === preset;
                          return (
                            <button
                              key={preset}
                              type="button"
                              onClick={() =>
                                setState((prev) => ({ ...prev, nichePreset: preset }))
                              }
                              className={`min-h-[44px] whitespace-nowrap rounded-xl border px-3.5 py-2 text-xs font-semibold transition-colors ${
                                selected
                                  ? "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                                  : "border-[#232D45] bg-[#0E1422] text-[#94A3B8] hover:text-[#F8FAFC]"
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
                          placeholder="Tulis niche kamu (misal: Review Kopi Lokal)"
                          className="mt-2.5 min-h-[44px] w-full rounded-xl border border-[#232D45] bg-[#0E1422] px-3.5 py-2 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                        />
                      )}
                    </div>
                    )}

                    {/* Webhook URL */}
                    <div>
                      <label className="mb-1.5 block text-xs font-semibold text-[#94A3B8]">
                        Webhook URL (Make.com / n8n) — Opsional
                      </label>
                      <input
                        type="url"
                        value={state.webhookUrl}
                        onChange={(e) =>
                          setState((prev) => ({ ...prev, webhookUrl: e.target.value }))
                        }
                        placeholder="https://hook.eu1.make.com/..."
                        className="min-h-[44px] w-full rounded-xl border border-[#232D45] bg-[#0E1422] px-3 py-2 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                      />
                    </div>

                    <button
                      type="button"
                      onClick={handleStartDailyCycle}
                      disabled={isLoading}
                      className="min-h-[48px] w-full rounded-xl bg-[#6366F1] px-5 py-3 text-sm font-bold text-[#F8FAFC] transition-colors hover:bg-[#5558E6] disabled:opacity-60"
                    >
                      {isLoading
                        ? "Memproses Produksi..."
                        : state.contentGoal === "drama_series"
                        ? `Buat Episode ${state.dramaSeriesProfile.episodeNumber}`
                        : "Mulai Riset & Produksi"}
                    </button>
                  </div>
                )}
              </div>

              {/* Active Project Overview Card when Config is Collapsed */}
              {!isStudioConfigExpanded && (
                <div className="rounded-2xl border border-[#232D45] bg-[#131A2B] p-4 space-y-3">
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-2 text-xs font-bold text-[#06B6D4]">
                      <Clapperboard className="h-4 w-4" />
                      <span>Ringkasan Proyek Aktif</span>
                    </div>
                    <span className="text-xs font-semibold text-[#94A3B8] tabular-nums">
                      Langkah {activeStepDef.stepNumber}/8
                    </span>
                  </div>
                  <div className="text-sm font-bold text-[#F8FAFC]">
                    {state.selectedIdea?.title || `${effectiveNiche} (${getGenreDef(state.selectedGenre).label})`}
                  </div>
                  {state.selectedIdea?.hookAngle && (
                    <p className="text-xs text-[#94A3B8]">“{state.selectedIdea.hookAngle}”</p>
                  )}
                  <div className="flex flex-wrap items-center gap-3 pt-1 text-xs text-[#94A3B8] tabular-nums">
                    <span>{getAspectOption(state.selectedAspectRatio).label}</span>
                    <span aria-hidden="true">·</span>
                    <span>
                      Klip: {state.downloadedScenes.length}/{state.scenes.length || state.selectedSceneCount}
                    </span>
                    {state.finalVideoFileName && (
                      <>
                        <span aria-hidden="true">·</span>
                        <span className="font-semibold text-[#10B981]">Final Siap</span>
                      </>
                    )}
                  </div>
                </div>
              )}

              {errorMsg && (
                <div className="rounded-xl border border-[#EF4444]/50 bg-[#EF4444]/10 px-4 py-3 text-xs font-medium text-[#FCA5A5]">
                  {errorMsg}
                </div>
              )}

              {statusMsg && (
                <div className="rounded-xl border border-[#06B6D4]/40 bg-[#06B6D4]/10 px-4 py-3 text-xs font-medium text-[#E0F2FE]">
                  {statusMsg}
                </div>
              )}

              {isLoading && (
                <div className="flex items-center gap-3 rounded-2xl border border-[#6366F1]/50 bg-[#1B2540] px-4 py-3 text-xs font-semibold text-[#F8FAFC]">
                  <span className="h-4 w-4 animate-spin rounded-full border-2 border-[#06B6D4] border-t-transparent" />
                  <span>{loadingMsg}</span>
                </div>
              )}
            </section>

            {/* Right Column: Interactive Step Workspace */}
            <aside className="rounded-2xl border border-[#232D45] bg-[#131A2B] p-5 lg:sticky lg:top-20 lg:col-span-5">
              <div className="flex items-center gap-3 border-b border-[#232D45] pb-4">
                <span
                  className={`inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-xl text-sm font-extrabold tabular-nums ${
                    activeStepDef.isHumanCheckpoint
                      ? "bg-[#F59E0B] text-[#0B0F19]"
                      : "bg-[#6366F1] text-[#F8FAFC]"
                  }`}
                >
                  {activeStepDef.stepNumber}
                </span>
                <div>
                  <h2 className="text-sm font-bold text-[#F8FAFC]">
                    Langkah {activeStepDef.stepNumber}: {activeStepDef.title}
                  </h2>
                  <p className="text-xs text-[#94A3B8]">
                    {activeStepDef.isHumanCheckpoint
                      ? "Menunggu tinjauan & persetujuan"
                      : activeStepDef.description}
                  </p>
                </div>
              </div>

              <div className="mt-4 space-y-4">
                {(state.activeStep === 1 || state.activeStep === 2) && (
                  <>
                    <div className="space-y-2.5 rounded-xl border border-[#232D45] bg-[#0E1422] p-3">
                      <div className="flex items-center justify-between gap-2">
                        <div className="flex items-center gap-2">
                          <TrendingUp className="h-4 w-4 text-[#06B6D4]" />
                          <div>
                            <div className="text-xs font-bold text-[#F8FAFC]">
                              Google Trends ({state.audienceTarget === "US" ? "Global / US" : "Indonesia"})
                            </div>
                            <div className="text-[11px] text-[#94A3B8] tabular-nums">
                              {trendingTopics.length} topik naik
                            </div>
                          </div>
                        </div>
                        <button
                          type="button"
                          disabled={isLoadingTrends}
                          onClick={() => fetchTrendingTopics(state.audienceTarget)}
                          className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg border border-[#232D45] bg-[#131A2B] px-2.5 py-1 text-[11px] font-semibold text-[#F8FAFC] hover:border-[#6366F1] disabled:opacity-60"
                        >
                          <RefreshCw
                            className={`h-3 w-3 ${isLoadingTrends ? "animate-spin" : ""}`}
                          />
                          <span>Refresh</span>
                        </button>
                      </div>

                      <div>
                        <button
                          type="button"
                          onClick={() => setTrendsFilterByNiche((prev) => !prev)}
                          className={`min-h-[36px] rounded-lg border px-2.5 py-1 text-[11px] font-semibold transition-colors ${
                            trendsFilterByNiche
                              ? "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                              : "border-[#232D45] bg-[#131A2B] text-[#94A3B8]"
                          }`}
                        >
                          Filter Niche: {effectiveNiche}
                        </button>
                      </div>

                      {trendsError && trendingTopics.length === 0 ? (
                        <div className="text-[11px] text-[#94A3B8]">{trendsError}</div>
                      ) : filteredTrends.length > 0 ? (
                        <div className="flex flex-wrap gap-x-3 gap-y-1.5 text-[11px] text-[#94A3B8]">
                          {filteredTrends.slice(0, 12).map((topic, idx) => (
                            <span key={`${topic.title}_${idx}`} className="inline-flex items-center gap-1">
                              <span className="text-[#F8FAFC]">{topic.title}</span>
                              {topic.approxTraffic && (
                                <span className="font-mono text-[10px] text-[#10B981]">
                                  {topic.approxTraffic}
                                </span>
                              )}
                              {idx < Math.min(12, filteredTrends.length) - 1 && (
                                <span aria-hidden="true" className="text-[#334155]">
                                  ·
                                </span>
                              )}
                            </span>
                          ))}
                        </div>
                      ) : null}
                    </div>

                    {state.ideas.length === 0 ? (
                      <div className="space-y-3">
                        <p className="text-xs leading-relaxed text-[#94A3B8]">
                          {state.contentGoal === "drama_series"
                            ? `Mode Drama Series aktif (6 Adegan × 10 Detik = 60s · ${state.selectedAspectRatio} · ${getGenreDef(state.selectedGenre).label}).`
                            : `Siap meriset 5 ide video (${state.selectedSceneCount} Scene = ${state.selectedSceneCount * 5}s · ${state.selectedAspectRatio}) untuk niche ${effectiveNiche}.`}
                        </p>
                        <button
                          type="button"
                          onClick={handleStartDailyCycle}
                          className="min-h-[44px] w-full rounded-xl bg-[#6366F1] px-4 py-2.5 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6]"
                        >
                          {state.contentGoal === "drama_series"
                            ? `Buat Episode ${state.dramaSeriesProfile.episodeNumber}`
                            : "Hasilkan 5 Ide Tren"}
                        </button>
                      </div>
                    ) : (
                      <div className="space-y-2.5">
                        <p className="text-xs text-[#94A3B8]">
                          Ketuk salah satu ide untuk langsung menulis naskah:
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
                                  ? "border-[#6366F1] bg-[#1B2540]"
                                  : "border-[#232D45] bg-[#0E1422] hover:border-[#6366F1]/60"
                              }`}
                            >
                              <div className="mb-1 flex items-center justify-between text-[11px] font-semibold">
                                <span className="text-[#06B6D4]">
                                  Ide #{idx + 1} · {idea.angleTag}
                                </span>
                                {selected ? (
                                  <span className="text-[#10B981]">Dipilih</span>
                                ) : idx === 0 ? (
                                  <span className="text-[#F59E0B]">Skor #1</span>
                                ) : null}
                              </div>
                              <div className="text-sm font-bold text-[#F8FAFC]">{idea.title}</div>
                              <div className="mt-1 text-xs text-[#94A3B8]">
                                Hook: “{idea.hookAngle}”
                              </div>
                              {idea.trendSource && (
                                <div className="mt-1.5 text-[11px] font-medium text-[#10B981]">
                                  Sumber: {idea.trendSource}
                                </div>
                              )}
                            </button>
                          );
                        })}
                      </div>
                    )}
                  </>
                )}

                {(state.activeStep === 3 || state.activeStep === 4) && (() => {
                  const isDrama = state.contentGoal === "drama_series";
                  const scCount =
                    state.script?.scenes?.length || (isDrama ? 6 : state.selectedSceneCount);
                  const perSceneSec = state.script?.scenes?.[0]?.durationSec || (isDrama ? 10 : 5);
                  const totalSec = scCount * perSceneSec;
                  return (
                    <>
                      {!state.script ? (
                        <p className="text-xs leading-relaxed text-[#94A3B8]">
                          Pilih ide di Langkah 2 terlebih dahulu untuk menyusun naskah {totalSec} detik ({scCount} Scene × {perSceneSec}s).
                        </p>
                      ) : (
                        <div className="space-y-3">
                          <div className="text-xs font-bold text-[#06B6D4] tabular-nums">
                            Naskah {scCount} Scene × {perSceneSec}s = {totalSec}s ·{" "}
                            {state.selectedAspectRatio} · {getGenreDef(state.selectedGenre).label}
                          </div>

                          {state.script.masterVisualAnchor && (
                            <div className="rounded-xl border border-[#06B6D4]/40 bg-[#0E1422] p-3 text-[11px]">
                              <div className="font-bold text-[#06B6D4]">
                                Master Visual Anchor (Konsistensi Scene 1–{scCount})
                              </div>
                              <div className="mt-1 leading-relaxed text-[#E2E8F0]">
                                {state.script.masterVisualAnchor}
                              </div>
                            </div>
                          )}

                          {state.script.scenes && state.script.scenes.length > 0 ? (
                            <div className="space-y-2.5">
                              {state.script.scenes.map((sc) => {
                                const timeLabel =
                                  sc.timeWindow ||
                                  defaultTimeWindow(sc.sceneIndex, sc.durationSec || perSceneSec);
                                const wordCount = sc.voiceOverLine
                                  .trim()
                                  .split(/\s+/)
                                  .filter(Boolean).length;
                                const isWordGood = isDrama
                                  ? wordCount >= 18 && wordCount <= 32
                                  : wordCount >= 10;
                                const refLabel =
                                  sc.referenceType === "MODEL"
                                    ? "Foto Model"
                                    : sc.referenceType === "PRODUCT"
                                    ? "Foto Produk"
                                    : sc.referenceType === "MODEL_AND_PRODUCT"
                                    ? "Model + Produk"
                                    : sc.referenceType === "CONTINUITY_FRAME"
                                    ? `Frame Akhir #${sc.sceneIndex - 1}`
                                    : getGenreDef(state.selectedGenre).isAnimated3D
                                    ? "Animasi 3D"
                                    : "B-Roll Sinematik";

                                return (
                                  <div
                                    key={sc.sceneIndex}
                                    className="space-y-2 rounded-xl border border-[#232D45] bg-[#0E1422] p-3 text-xs"
                                  >
                                    <div className="flex flex-wrap items-center justify-between gap-1.5">
                                      <span className="font-bold text-[#F8FAFC] tabular-nums">
                                        {String(sc.sceneIndex).padStart(2, "0")} · {timeLabel} —{" "}
                                        {sc.roleLabel || `Adegan ${sc.sceneIndex}`}
                                      </span>
                                      <span className="text-[11px] font-semibold text-[#06B6D4]">
                                        {refLabel}
                                      </span>
                                    </div>

                                    <div>
                                      <div className="mb-1 flex items-center justify-between">
                                        <span className="text-[11px] font-semibold text-[#94A3B8]">
                                          Narasi VO ({state.audienceTarget === "US" ? "English" : "Indonesia"})
                                        </span>
                                        <span
                                          className={`text-[11px] font-bold tabular-nums ${
                                            isWordGood ? "text-[#10B981]" : "text-[#F59E0B]"
                                          }`}
                                        >
                                          {wordCount} kata{isDrama ? " (target 22–26)" : ""}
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
                                        className="w-full rounded-lg border border-[#232D45] bg-[#131A2B] px-2.5 py-1.5 text-xs text-[#F8FAFC] focus:border-[#6366F1] focus:outline-none"
                                      />
                                    </div>

                                    <div>
                                      <label className="mb-1 block text-[11px] font-semibold text-[#94A3B8]">
                                        Prompt Visual Meta AI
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
                                        className="w-full rounded-lg border border-[#232D45] bg-[#131A2B] px-2.5 py-1.5 text-[11px] text-[#CBD5E1] focus:border-[#6366F1] focus:outline-none"
                                      />
                                    </div>
                                  </div>
                                );
                              })}
                            </div>
                          ) : (
                            <div className="space-y-2.5 rounded-xl border border-[#232D45] bg-[#0E1422] p-3.5 text-xs">
                              <div>
                                <div className="font-bold text-[#94A3B8]">
                                  SCENE 1 · HOOK (0–{perSceneSec}s)
                                </div>
                                <p className="mt-0.5 text-sm text-[#F8FAFC]">{state.script.hook}</p>
                              </div>
                              <div>
                                <div className="font-bold text-[#94A3B8]">
                                  SCENE 2–{Math.max(2, scCount - 1)} · ISI
                                </div>
                                <p className="mt-0.5 text-sm text-[#F8FAFC]">{state.script.body}</p>
                              </div>
                              <div>
                                <div className="font-bold text-[#94A3B8]">
                                  SCENE {scCount} · PENUTUP
                                </div>
                                <p className="mt-0.5 text-sm text-[#F8FAFC]">{state.script.cta}</p>
                              </div>
                            </div>
                          )}

                          {state.script.cliffhangerSummary && (
                            <div className="rounded-xl border border-[#6366F1]/40 bg-[#1B2540] p-3 text-xs">
                              <div className="font-bold text-[#F8FAFC]">
                                Cliffhanger Episode {state.dramaSeriesProfile.episodeNumber}
                              </div>
                              <p className="mt-1 text-[#CBD5E1]">{state.script.cliffhangerSummary}</p>
                            </div>
                          )}

                          <div className="rounded-xl border border-[#F59E0B]/40 bg-[#F59E0B]/10 p-3 text-xs text-[#FDE68A]">
                            <div className="font-bold text-[#F59E0B]">Catatan Kalibrasi AI</div>
                            <p className="mt-1">{state.script.selfCritiqueNote}</p>
                          </div>

                          <input
                            type="text"
                            value={revisionNote}
                            onChange={(e) => setRevisionNote(e.target.value)}
                            placeholder="Catatan revisi opsional..."
                            className="min-h-[44px] w-full rounded-xl border border-[#232D45] bg-[#0E1422] px-3 py-2 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                          />

                          <div className="grid grid-cols-2 gap-2.5">
                            <button
                              type="button"
                              onClick={() =>
                                state.selectedIdea &&
                                handleSelectIdea(state.selectedIdea, revisionNote)
                              }
                              className="flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border border-[#232D45] bg-[#0E1422] px-3 py-2 text-xs font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                            >
                              <RefreshCw className="h-3.5 w-3.5" />
                              <span>Buat Ulang</span>
                            </button>
                            <button
                              type="button"
                              onClick={handleApproveScript}
                              className="flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl bg-[#6366F1] px-3 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6]"
                            >
                              <Check className="h-3.5 w-3.5" />
                              <span>Setuju &amp; Produksi</span>
                            </button>
                          </div>

                          {isDrama && (
                            <button
                              type="button"
                              onClick={() => handleGenerateDramaEpisode(true)}
                              disabled={isLoading}
                              className="min-h-[44px] w-full rounded-xl border border-[#6366F1] bg-[#1B2540] px-3 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#232F52] disabled:opacity-60"
                            >
                              Lanjut Episode {state.dramaSeriesProfile.episodeNumber + 1}
                            </button>
                          )}
                        </div>
                      )}
                    </>
                  );
                })()}

                {state.activeStep === 5 && (() => {
                  const isDrama = state.contentGoal === "drama_series";
                  const scCount = state.scenes.length || (isDrama ? 6 : state.selectedSceneCount);
                  const perSceneSec = state.scenes[0]?.durationSec || (isDrama ? 10 : 5);
                  const totalSec = scCount * perSceneSec;
                  return (
                    <>
                      {state.scenes.length === 0 ? (
                        <p className="text-xs leading-relaxed text-[#94A3B8]">
                          Setujui naskah di Langkah 4 untuk membuat {scCount} prompt visual {state.selectedAspectRatio} ({totalSec}s), Voice-Over Gemini ({state.selectedVoiceOption}), dan subtitle .SRT.
                        </p>
                      ) : (
                        <div className="space-y-3.5">
                          {/* Timeline Editor Scene Cards */}
                          <div className="space-y-2 rounded-xl border border-[#232D45] bg-[#0E1422] p-3">
                            <div className="flex items-center justify-between text-xs">
                              <span className="font-bold text-[#F8FAFC]">
                                Timeline Produksi ({scCount} Adegan · {totalSec}s)
                              </span>
                              <span className="font-mono text-[11px] font-semibold text-[#06B6D4] tabular-nums">
                                {state.downloadedScenes.length}/{scCount} Siap
                              </span>
                            </div>

                            {state.scenes.map((sc) => {
                              const ready = state.downloadedScenes.includes(sc.sceneIndex);
                              const isCurrent = autoRunning && activeMetaScene === sc.sceneIndex;
                              const timeLabel =
                                sc.timeWindow ||
                                defaultTimeWindow(sc.sceneIndex, sc.durationSec || perSceneSec);
                              const progressPct = ready ? 100 : isCurrent ? 55 : 10;
                              return (
                                <div
                                  key={sc.sceneIndex}
                                  className={`space-y-1.5 rounded-xl border p-2.5 text-xs ${
                                    ready
                                      ? "border-[#10B981]/50 bg-[#131A2B]"
                                      : isCurrent
                                      ? "border-[#6366F1] bg-[#1B2540]"
                                      : "border-[#232D45] bg-[#131A2B]"
                                  }`}
                                >
                                  <div className="flex items-center justify-between gap-2">
                                    <div className="flex items-center gap-2 min-w-0">
                                      <span className="inline-flex h-6 w-6 shrink-0 items-center justify-center rounded-lg bg-[#0B0F19] font-mono text-[11px] font-bold text-[#06B6D4] tabular-nums">
                                        {String(sc.sceneIndex).padStart(2, "0")}
                                      </span>
                                      <div className="min-w-0">
                                        <div className="truncate font-semibold text-[#F8FAFC]">
                                          {sc.roleLabel || `Scene ${sc.sceneIndex}`}
                                        </div>
                                        <div className="font-mono text-[10px] text-[#94A3B8] tabular-nums">
                                          {timeLabel}
                                        </div>
                                      </div>
                                    </div>
                                    <span
                                      className={`inline-flex shrink-0 items-center gap-1 text-[11px] font-semibold ${
                                        ready
                                          ? "text-[#10B981]"
                                          : isCurrent
                                          ? "text-[#F59E0B]"
                                          : "text-[#94A3B8]"
                                      }`}
                                    >
                                      {ready ? (
                                        <CheckCircle2 className="h-3.5 w-3.5" />
                                      ) : (
                                        <Clock className="h-3.5 w-3.5" />
                                      )}
                                      <span>
                                        {ready ? "Siap" : isCurrent ? "Merender" : "Menunggu"}
                                      </span>
                                    </span>
                                  </div>
                                  <div className="h-1.5 w-full overflow-hidden rounded-full bg-[#0B0F19]">
                                    <div
                                      className={`h-full rounded-full transition-all duration-300 ${
                                        ready
                                          ? "bg-[#10B981]"
                                          : isCurrent
                                          ? "bg-[#6366F1]"
                                          : "bg-[#232D45]"
                                      }`}
                                      style={{ width: `${progressPct}%` }}
                                    />
                                  </div>
                                </div>
                              );
                            })}
                          </div>

                          <button
                            type="button"
                            onClick={async () => {
                              const allText = state.scenes
                                .map((sc) => {
                                  const t =
                                    sc.timeWindow ||
                                    defaultTimeWindow(sc.sceneIndex, sc.durationSec || perSceneSec);
                                  const r = sc.roleLabel ? ` — ${sc.roleLabel}` : "";
                                  return `Scene ${sc.sceneIndex} (${t})${r}\n[VO]: ${sc.voiceOverLine}\n[Prompt Meta AI]: ${appendMetaAiAudioAndCaption(sc.visualPrompt, sc, state.selectedAspectRatio, state.selectedGenre)}`;
                                })
                                .join("\n\n");
                              const ok = await copyCaptionSafely(allText);
                              setStatusMsg(
                                ok
                                  ? `Semua ${state.scenes.length} Prompt disalin ke Clipboard.`
                                  : "Gagal menyalin prompt."
                              );
                            }}
                            className="flex min-h-[44px] w-full items-center justify-center gap-1.5 rounded-xl border border-[#6366F1] bg-[#1B2540] px-3 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#232F52]"
                          >
                            <Copy className="h-3.5 w-3.5" />
                            <span>Salin Semua Prompt ({state.scenes.length} Scene)</span>
                          </button>

                          {/* Expandable / Detailed Prompts */}
                          <div className="space-y-2">
                            {state.scenes.map((sc) => {
                              const timeLabel =
                                sc.timeWindow ||
                                defaultTimeWindow(sc.sceneIndex, sc.durationSec || perSceneSec);
                              return (
                                <div
                                  key={sc.sceneIndex}
                                  className="space-y-2 rounded-xl border border-[#232D45] bg-[#0E1422] p-3 text-xs"
                                >
                                  <div className="flex items-center justify-between gap-2">
                                    <span className="font-bold text-[#06B6D4] tabular-nums">
                                      Scene {sc.sceneIndex} ({timeLabel})
                                      {sc.roleLabel ? ` — ${sc.roleLabel}` : ""}
                                    </span>
                                    <button
                                      type="button"
                                      onClick={async () => {
                                        const ok = await copyCaptionSafely(
                                          appendMetaAiAudioAndCaption(
                                            sc.visualPrompt,
                                            sc,
                                            state.selectedAspectRatio,
                                            state.selectedGenre
                                          )
                                        );
                                        setStatusMsg(
                                          ok
                                            ? `Prompt Scene ${sc.sceneIndex} disalin.`
                                            : `Gagal menyalin Prompt Scene ${sc.sceneIndex}.`
                                        );
                                      }}
                                      className="inline-flex min-h-[32px] items-center gap-1 rounded-lg border border-[#232D45] bg-[#131A2B] px-2.5 py-1 text-[11px] font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                                    >
                                      <Copy className="h-3 w-3" />
                                      <span>Salin</span>
                                    </button>
                                  </div>
                                  <p className="text-[#F8FAFC]">
                                    <span className="font-bold text-[#94A3B8]">VO: </span>
                                    {sc.voiceOverLine}
                                  </p>
                                  <p className="text-[11px] leading-relaxed text-[#94A3B8]">
                                    {sc.visualPrompt}
                                  </p>
                                </div>
                              );
                            })}
                          </div>

                          <div className="grid grid-cols-2 gap-2">
                            <button
                              type="button"
                              onClick={handleToggleSpeech}
                              className="flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border border-[#232D45] bg-[#0E1422] px-3 py-2 text-xs font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                            >
                              {isSpeaking ? (
                                <Square className="h-3.5 w-3.5 text-[#EF4444]" />
                              ) : (
                                <Volume2 className="h-3.5 w-3.5 text-[#06B6D4]" />
                              )}
                              <span>
                                {isSpeaking ? "Stop VO" : `Putar VO (${state.selectedVoiceOption})`}
                              </span>
                            </button>
                            <button
                              type="button"
                              onClick={handleDownloadSrt}
                              className="flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border border-[#232D45] bg-[#0E1422] px-3 py-2 text-xs font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                            >
                              <Download className="h-3.5 w-3.5 text-[#06B6D4]" />
                              <span>Unduh .SRT</span>
                            </button>
                          </div>

                          {/* Auto-Backup SAF */}
                          <div className="rounded-xl border border-[#232D45] bg-[#0E1422] p-3 text-xs">
                            <div className="flex items-center justify-between gap-2">
                              <div>
                                <div className="font-semibold text-[#F8FAFC]">
                                  Auto-Backup Google Drive (SAF)
                                </div>
                                <div className="text-[11px] text-[#94A3B8]">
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
                                className={`relative inline-flex h-6 w-11 items-center rounded-full border transition-colors ${
                                  state.autoDriveBackup
                                    ? "border-[#6366F1] bg-[#6366F1]"
                                    : "border-[#232D45] bg-[#131A2B]"
                                }`}
                              >
                                <span
                                  className={`inline-block h-4 w-4 transform rounded-full bg-[#F8FAFC] transition-transform ${
                                    state.autoDriveBackup ? "translate-x-5.5" : "translate-x-1"
                                  }`}
                                />
                              </button>
                            </div>
                          </div>

                          {/* Auto-Login Meta AI */}
                          <div
                            className={`rounded-xl border text-xs transition-colors ${
                              metaLoginEmail && metaLoginPassword
                                ? "border-[#10B981]/50 bg-[#10B981]/10"
                                : "border-[#232D45] bg-[#0E1422]"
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
                                      ? "text-[#10B981]"
                                      : "text-[#06B6D4]"
                                  }`}
                                />
                                <div>
                                  <div className="font-bold text-[#F8FAFC]">
                                    Auto-Login Meta AI (Lokal)
                                  </div>
                                  <div className="text-[11px] text-[#94A3B8]">
                                    {metaLoginEmail && metaLoginPassword
                                      ? "Tersimpan lokal di perangkat"
                                      : "Opsional · Simpan kredensial lokal"}
                                  </div>
                                </div>
                              </div>
                              {isAutoLoginExpanded ? (
                                <ChevronUp className="h-4 w-4 shrink-0 text-[#94A3B8]" />
                              ) : (
                                <ChevronDown className="h-4 w-4 shrink-0 text-[#94A3B8]" />
                              )}
                            </button>

                            {isAutoLoginExpanded && (
                              <form
                                onSubmit={handleSaveMetaLoginLocal}
                                className="space-y-2.5 rounded-b-xl border-t border-[#232D45] bg-[#131A2B] p-3"
                              >
                                <p className="text-[11px] leading-relaxed text-[#94A3B8]">
                                  Tersimpan lokal di perangkat (Android menggunakan{" "}
                                  <span className="font-mono">EncryptedSharedPreferences</span>).
                                </p>
                                <div>
                                  <label className="mb-1 block text-[11px] font-semibold text-[#94A3B8]">
                                    Email / Username Meta
                                  </label>
                                  <input
                                    type="text"
                                    autoComplete="off"
                                    value={metaEmailInput}
                                    onChange={(e) => setMetaEmailInput(e.target.value)}
                                    placeholder="nama@email.com"
                                    className="min-h-[40px] w-full rounded-lg border border-[#232D45] bg-[#0E1422] px-2.5 py-1.5 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                                  />
                                </div>
                                <div>
                                  <label className="mb-1 block text-[11px] font-semibold text-[#94A3B8]">
                                    Password
                                  </label>
                                  <div className="relative">
                                    <input
                                      type={showMetaPassword ? "text" : "password"}
                                      autoComplete="off"
                                      value={metaPasswordInput}
                                      onChange={(e) => setMetaPasswordInput(e.target.value)}
                                      placeholder="Password akun Meta/FB/IG"
                                      className="min-h-[40px] w-full rounded-lg border border-[#232D45] bg-[#0E1422] py-1.5 pl-2.5 pr-10 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                                    />
                                    <button
                                      type="button"
                                      onClick={() => setShowMetaPassword((prev) => !prev)}
                                      aria-label={
                                        showMetaPassword ? "Sembunyikan" : "Lihat password"
                                      }
                                      className="absolute right-1.5 top-1/2 flex h-8 w-8 -translate-y-1/2 items-center justify-center rounded-md text-[#94A3B8] hover:text-[#F8FAFC]"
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
                                    className="min-h-[40px] flex-1 rounded-lg bg-[#6366F1] px-3 py-1.5 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6]"
                                  >
                                    Simpan Lokal
                                  </button>
                                  {metaLoginEmail && metaLoginPassword && (
                                    <button
                                      type="button"
                                      onClick={handleClearMetaLoginLocal}
                                      className="min-h-[40px] rounded-lg border border-[#232D45] bg-[#0E1422] px-3 py-1.5 text-xs font-semibold text-[#94A3B8] hover:text-[#F8FAFC]"
                                    >
                                      Hapus
                                    </button>
                                  )}
                                </div>
                              </form>
                            )}
                          </div>

                          {/* Meta AI Controls & Merge */}
                          <div className="space-y-2.5 rounded-xl border border-[#232D45] bg-[#0E1422] p-3">
                            <div className="flex flex-wrap items-center justify-between gap-2 text-xs font-bold text-[#F8FAFC]">
                              <span>Meta AI Studio &amp; Penggabung Video</span>
                              <button
                                type="button"
                                onClick={() => setIsFullScreenMeta(true)}
                                className="inline-flex min-h-[36px] items-center gap-1 text-[#06B6D4] hover:underline"
                              >
                                <Maximize2 className="h-3.5 w-3.5" />
                                <span>Layar Penuh</span>
                              </button>
                            </div>

                            <div className="flex flex-wrap gap-2">
                              <button
                                type="button"
                                onClick={handleRunAutoPromptSimulation}
                                disabled={autoRunning || isMergingFinal}
                                className="flex min-h-[44px] flex-1 items-center justify-center gap-2 rounded-xl bg-[#6366F1] px-3 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6] disabled:opacity-60"
                              >
                                <Play className="h-3.5 w-3.5" />
                                <span>
                                  {autoRunning
                                    ? `Antrean Scene ${activeMetaScene}/${state.scenes.length}...`
                                    : `Jalankan Auto-Prompt (${state.scenes.length})`}
                                </span>
                              </button>
                              <button
                                type="button"
                                onClick={handleResetProductionSimulation}
                                className="inline-flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border border-[#232D45] bg-[#131A2B] px-3 py-2 text-xs font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                              >
                                <RefreshCw className="h-3.5 w-3.5" />
                                <span>Reset</span>
                              </button>
                            </div>

                            <button
                              type="button"
                              onClick={handleMergeFinal30sSimulation}
                              disabled={
                                state.downloadedScenes.length < scCount ||
                                isMergingFinal ||
                                autoRunning
                              }
                              className="flex min-h-[44px] w-full items-center justify-center gap-2 rounded-xl border border-[#06B6D4]/50 bg-[#1B2540] px-3 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#232F52] disabled:opacity-50"
                            >
                              <span>
                                {isMergingFinal
                                  ? `Menggabungkan ${scCount} Klip + VO + Backsound 20%...`
                                  : `Gabungkan Klip + VO + Backsound 20% (${totalSec}s)`}
                              </span>
                            </button>

                            {state.finalVideoFileName && (
                              <div className="flex items-center gap-2 rounded-lg border border-[#10B981]/50 bg-[#10B981]/10 px-3 py-2 font-mono text-[11px] font-semibold text-[#10B981]">
                                <FolderCheck className="h-4 w-4 shrink-0" />
                                <span className="truncate">
                                  Movies/KARYAFLOW_AI/{state.finalVideoFileName}
                                </span>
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
                            className="min-h-[44px] w-full rounded-xl bg-[#6366F1] px-4 py-2.5 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6]"
                          >
                            Lanjut Pratinjau Video
                          </button>
                        </div>
                      )}
                    </>
                  );
                })()}

                {state.activeStep === 6 && (() => {
                  const isDrama = state.contentGoal === "drama_series";
                  const scCount = state.scenes.length || (isDrama ? 6 : state.selectedSceneCount);
                  const perSceneSec = state.scenes[0]?.durationSec || (isDrama ? 10 : 5);
                  const totalSec = scCount * perSceneSec;
                  const isLandscape = state.selectedAspectRatio === "16:9";
                  const resLabel = getAspectOption(state.selectedAspectRatio).resolutionLabel;
                  return (
                    <div className="space-y-3.5">
                      {(state.scenes.length > 0 || state.finalVideoFileName) && (
                        <div className="flex flex-wrap gap-1.5">
                          {state.finalVideoFileName && (
                            <button
                              type="button"
                              onClick={() => setSelectedClipScene(0)}
                              className={`min-h-[40px] rounded-xl border px-3 py-1.5 text-xs font-bold tabular-nums ${
                                selectedClipScene === 0
                                  ? "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                                  : "border-[#232D45] bg-[#0E1422] text-[#94A3B8] hover:text-[#F8FAFC]"
                              }`}
                            >
                              Final {totalSec}s
                            </button>
                          )}
                          {state.scenes.map((sc) => (
                            <button
                              key={sc.sceneIndex}
                              type="button"
                              onClick={() => setSelectedClipScene(sc.sceneIndex)}
                              className={`min-h-[40px] rounded-xl border px-2.5 py-1.5 text-xs font-semibold tabular-nums ${
                                selectedClipScene === sc.sceneIndex
                                  ? "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                                  : "border-[#232D45] bg-[#0E1422] text-[#94A3B8] hover:text-[#F8FAFC]"
                              }`}
                            >
                              {String(sc.sceneIndex).padStart(2, "0")} ({sc.durationSec || perSceneSec}s)
                            </button>
                          ))}
                        </div>
                      )}

                      <div
                        className={`mx-auto flex flex-col items-center justify-between rounded-2xl border border-[#232D45] bg-[#0B0F19] p-4 text-center text-[#F8FAFC] ${
                          isLandscape ? "aspect-video w-full" : "aspect-[9/16] max-h-[320px]"
                        }`}
                      >
                        <span className="break-all font-mono text-[11px] text-[#94A3B8]">
                          {selectedClipScene === 0 && state.finalVideoFileName
                            ? `Movies/KARYAFLOW_AI/${state.finalVideoFileName}`
                            : `Movies/KARYAFLOW_AI/karyaflow_scene_${selectedClipScene}.mp4`}
                        </span>
                        <div className="space-y-2 px-2">
                          <div className="text-sm font-bold text-[#06B6D4]">
                            {selectedClipScene === 0 && state.finalVideoFileName
                              ? `Video Final ${totalSec}s (${scCount} × ${perSceneSec}s + VO + Backsound 20%)`
                              : `Scene ${String(selectedClipScene).padStart(2, "0")} · ${perSceneSec}s · ${state.selectedAspectRatio}`}
                          </div>
                          <p className="line-clamp-5 text-xs leading-relaxed text-[#CBD5E1]">
                            {selectedClipScene === 0 && state.script
                              ? `${state.script.hook} ${state.script.body} ${state.script.cta}`
                              : state.scenes.find((s) => s.sceneIndex === selectedClipScene)
                                  ?.voiceOverLine ||
                                `Selesaikan produksi ${scCount} scene di Langkah 5 untuk memutar pratinjau.`}
                          </p>
                        </div>
                        <span className="font-mono text-[10px] text-[#64748B] tabular-nums">
                          {selectedClipScene === 0 && state.finalVideoFileName
                            ? `${resLabel} · 30fps · ${totalSec}.0s (Media3)`
                            : `${resLabel} · 30fps · ${perSceneSec}.0s`}
                        </span>
                      </div>

                      <div className="grid grid-cols-2 gap-2.5">
                        <button
                          type="button"
                          onClick={() => setState((prev) => ({ ...prev, activeStep: 5 }))}
                          className="min-h-[44px] rounded-xl border border-[#232D45] bg-[#0E1422] px-3 py-2 text-xs font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                        >
                          Ulangi Produksi
                        </button>
                        <button
                          type="button"
                          onClick={handleApproveVideo}
                          className="min-h-[44px] rounded-xl bg-[#10B981] px-3 py-2 text-xs font-bold text-[#0B0F19] hover:bg-[#059669]"
                        >
                          Setuju Tayang
                        </button>
                      </div>
                    </div>
                  );
                })()}

                {state.activeStep === 7 && (
                  <div className="space-y-3">
                    <div
                      className={`rounded-xl border p-3 text-xs transition-colors ${
                        state.scheduleAutoUploadEnabled
                          ? "border-[#6366F1] bg-[#1B2540]"
                          : "border-[#232D45] bg-[#0E1422]"
                      }`}
                    >
                      <div className="flex items-start justify-between gap-3">
                        <div className="flex items-start gap-2">
                          <AlarmClock className="mt-0.5 h-4 w-4 shrink-0 text-[#06B6D4]" />
                          <div>
                            <div className="font-bold text-[#F8FAFC]">
                              Jadwal Rilis 3x Sehari (06:00, 13:00, 18:00)
                            </div>
                            <div className="mt-0.5 text-[11px] text-[#94A3B8]">
                              {state.scheduleAutoUploadEnabled
                                ? "Pengingat & webhook harian WIB aktif."
                                : "Jadwal otomatis nonaktif."}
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
                          className={`relative mt-0.5 inline-flex h-6 w-11 shrink-0 items-center rounded-full border transition-colors ${
                            state.scheduleAutoUploadEnabled
                              ? "border-[#6366F1] bg-[#6366F1]"
                              : "border-[#232D45] bg-[#131A2B]"
                          }`}
                        >
                          <span
                            className={`inline-block h-4 w-4 transform rounded-full bg-[#F8FAFC] transition-transform ${
                              state.scheduleAutoUploadEnabled ? "translate-x-5.5" : "translate-x-1"
                            }`}
                          />
                        </button>
                      </div>
                    </div>

                    <div className="rounded-xl border border-[#10B981]/40 bg-[#10B981]/10 px-3 py-2.5 text-xs">
                      <div className="font-bold text-[#10B981] tabular-nums">
                        Video Siap Publikasi (
                        {(state.scenes.length ||
                          (state.contentGoal === "drama_series" ? 6 : state.selectedSceneCount)) *
                          (state.scenes[0]?.durationSec ||
                            (state.contentGoal === "drama_series" ? 10 : 5))}
                        s · {state.selectedAspectRatio})
                      </div>
                      <div className="mt-0.5 break-all font-mono text-[11px] text-[#A7F3D0]">
                        Movies/KARYAFLOW_AI/
                        {state.finalVideoFileName ||
                          `FINAL_${
                            (state.scenes.length ||
                              (state.contentGoal === "drama_series"
                                ? 6
                                : state.selectedSceneCount)) *
                            (state.scenes[0]?.durationSec ||
                              (state.contentGoal === "drama_series" ? 10 : 5))
                          }s.mp4`}
                      </div>
                    </div>

                    {state.captions.length === 0 ? (
                      <div className="rounded-xl border border-[#232D45] bg-[#0E1422] p-3 text-xs text-[#94A3B8]">
                        Setujui video di Langkah 6 untuk membuat 1 caption &amp; hashtag otomatis.
                      </div>
                    ) : (
                      (() => {
                        const best = state.captions[0];
                        const fullText = `${best.caption}\n\n${best.hashtags}`;
                        return (
                          <div className="space-y-2 rounded-xl border border-[#232D45] bg-[#0E1422] p-3 text-xs">
                            <div className="flex items-center justify-between gap-2">
                              <span className="font-bold text-[#06B6D4]">Caption Siap Pakai</span>
                              <span className="text-[11px] font-semibold text-[#10B981]">
                                {captionAutoCopied ? "Tersalin" : "Siap Tempel"}
                              </span>
                            </div>
                            <p className="whitespace-pre-line text-[#F8FAFC]">{best.caption}</p>
                            <p className="text-[#94A3B8]">{best.hashtags}</p>
                            <button
                              type="button"
                              onClick={async () => {
                                const ok = await copyCaptionSafely(fullText);
                                setCaptionAutoCopied(ok);
                                if (ok) setStatusMsg("Caption tersalin ke Clipboard.");
                              }}
                              className="flex min-h-[40px] w-full items-center justify-center gap-1.5 rounded-lg border border-[#232D45] bg-[#131A2B] px-2.5 py-1.5 font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                            >
                              <Copy className="h-3.5 w-3.5" />
                              <span>
                                {captionAutoCopied ? "Salin Ulang Caption" : "Salin Caption"}
                              </span>
                            </button>
                          </div>
                        );
                      })()
                    )}

                    <div className="space-y-2.5">
                      <div className="text-xs font-bold text-[#F8FAFC]">
                        Slot Jadwal Harian (06:00 · 13:00 · 18:00 WIB)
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
                            className="space-y-2.5 rounded-xl border border-[#232D45] bg-[#0E1422] p-3 text-xs"
                          >
                            <div className="flex items-center justify-between gap-2">
                              <span className="font-bold text-[#F8FAFC]">{slot.title}</span>
                              <span className="font-mono text-[11px] font-bold text-[#F59E0B] tabular-nums">
                                {slot.timeLabel}
                              </span>
                            </div>

                            <div
                              className={`text-[11px] font-medium ${
                                slotState.webhookSent ? "text-[#10B981]" : "text-[#94A3B8]"
                              }`}
                            >
                              <span className="font-mono">{targetFile}</span> ·{" "}
                              {slotState.statusText}
                              {slotState.lastTriggeredLabel
                                ? ` (${slotState.lastTriggeredLabel})`
                                : ""}
                            </div>

                            {captionPreview && (
                              <div className="line-clamp-2 text-[11px] text-[#94A3B8]">
                                “{captionPreview}”
                              </div>
                            )}

                            <div className="grid grid-cols-3 gap-1.5">
                              {SOCIAL_PLATFORMS.map((platform) => (
                                <button
                                  key={platform.id}
                                  type="button"
                                  onClick={() => handleShareToPlatform(slot, platform)}
                                  className={`flex min-h-[40px] items-center justify-center gap-1 rounded-lg px-2 py-1.5 text-[11px] font-bold text-white transition-colors ${platform.btnBg}`}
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
                              className="flex min-h-[40px] w-full items-center justify-center gap-1.5 rounded-lg border border-[#232D45] bg-[#131A2B] px-2.5 py-1.5 text-[11px] font-semibold text-[#F8FAFC] hover:border-[#6366F1] disabled:opacity-60"
                            >
                              <BellRing className="h-3.5 w-3.5 text-[#06B6D4]" />
                              <span>
                                {isBusy
                                  ? "Mengirim..."
                                  : state.webhookUrl.trim()
                                  ? `Uji Notifikasi & Webhook (${slot.timeLabel})`
                                  : `Uji Notifikasi ${slot.timeLabel} + Salin Caption`}
                              </span>
                            </button>
                          </div>
                        );
                      })}
                    </div>

                    <button
                      type="button"
                      onClick={() => setState((prev) => ({ ...prev, activeStep: 8 }))}
                      className="min-h-[44px] w-full rounded-xl border border-[#232D45] bg-[#0E1422] px-3 py-2 text-xs font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
                    >
                      Sudah Tayang · Catat Analisa
                    </button>

                    {state.contentGoal === "drama_series" && (
                      <button
                        type="button"
                        onClick={() => handleGenerateDramaEpisode(true)}
                        disabled={isLoading}
                        className="min-h-[44px] w-full rounded-xl bg-[#6366F1] px-3 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6] disabled:opacity-60"
                      >
                        Lanjut Episode {state.dramaSeriesProfile.episodeNumber + 1}
                      </button>
                    )}
                  </div>
                )}

                {state.activeStep === 8 && (
                  <form onSubmit={handleSaveAnalytics} className="space-y-3">
                    <p className="text-xs text-[#94A3B8]">
                      Catat metrik video ini sebagai referensi produksi berikutnya:
                    </p>
                    <div className="grid grid-cols-2 gap-2.5">
                      <input
                        type="number"
                        min={0}
                        value={viewsInput}
                        onChange={(e) => setViewsInput(e.target.value)}
                        placeholder="Views (misal: 14500)"
                        className="min-h-[44px] rounded-xl border border-[#232D45] bg-[#0E1422] px-3 py-2 text-xs tabular-nums text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                      />
                      <input
                        type="number"
                        min={0}
                        value={likesInput}
                        onChange={(e) => setLikesInput(e.target.value)}
                        placeholder="Likes (misal: 920)"
                        className="min-h-[44px] rounded-xl border border-[#232D45] bg-[#0E1422] px-3 py-2 text-xs tabular-nums text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                      />
                    </div>
                    <textarea
                      rows={2}
                      value={notesInput}
                      onChange={(e) => setNotesInput(e.target.value)}
                      placeholder="Catatan evaluasi (hook, komentar, jam tayang)..."
                      className="w-full rounded-xl border border-[#232D45] bg-[#0E1422] px-3 py-2 text-xs text-[#F8FAFC] placeholder-[#64748B] focus:border-[#6366F1] focus:outline-none"
                    />
                    <button
                      type="submit"
                      className="min-h-[44px] w-full rounded-xl bg-[#6366F1] px-4 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6]"
                    >
                      Simpan Insight Analisa
                    </button>

                    {state.contentGoal === "drama_series" && (
                      <button
                        type="button"
                        onClick={() => handleGenerateDramaEpisode(true)}
                        disabled={isLoading}
                        className="min-h-[44px] w-full rounded-xl border border-[#6366F1] bg-[#1B2540] px-4 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#232F52] disabled:opacity-60"
                      >
                        Lanjut Episode {state.dramaSeriesProfile.episodeNumber + 1}
                      </button>
                    )}

                    {state.insights.length > 0 && (
                      <div className="space-y-2 border-t border-[#232D45] pt-3">
                        <div className="text-xs font-bold text-[#F8FAFC]">
                          Riwayat Insight ({state.insights.length})
                        </div>
                        {state.insights.slice(0, 4).map((ins) => (
                          <div
                            key={ins.id}
                            className="rounded-xl border border-[#232D45] bg-[#0E1422] p-2.5 text-xs"
                          >
                            <div className="font-semibold text-[#F8FAFC]">
                              {ins.ideaTitle} · {ins.niche}
                            </div>
                            <div className="mt-0.5 text-[#94A3B8] tabular-nums">
                              {ins.views.toLocaleString("id-ID")} views ·{" "}
                              {ins.likes.toLocaleString("id-ID")} likes — {ins.notes}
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

          {/* Mobile Sticky Bottom Contextual Action Bar */}
          <div className="fixed inset-x-0 bottom-0 z-30 border-t border-[#232D45] bg-[#0B0F19]/95 px-4 py-2.5 backdrop-blur-md lg:hidden">
            {state.activeStep === 1 && (
              <button
                type="button"
                onClick={handleStartDailyCycle}
                disabled={isLoading}
                className="min-h-[48px] w-full rounded-xl bg-[#6366F1] px-4 py-2.5 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6] disabled:opacity-60"
              >
                {state.contentGoal === "drama_series"
                  ? `Buat Episode ${state.dramaSeriesProfile.episodeNumber}`
                  : "Mulai Riset & Produksi"}
              </button>
            )}
            {state.activeStep === 2 && (
              <button
                type="button"
                onClick={() => {
                  const first = state.ideas[0];
                  if (first) handleSelectIdea(first);
                  else handleStartDailyCycle();
                }}
                disabled={isLoading}
                className="min-h-[48px] w-full rounded-xl bg-[#6366F1] px-4 py-2.5 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6] disabled:opacity-60"
              >
                {state.ideas.length > 0 ? "Pilih Ide #1 & Tulis Naskah" : "Hasilkan 5 Ide Tren"}
              </button>
            )}
            {(state.activeStep === 3 || state.activeStep === 4) && (
              <button
                type="button"
                onClick={handleApproveScript}
                disabled={!state.script || isLoading}
                className="min-h-[48px] w-full rounded-xl bg-[#6366F1] px-4 py-2.5 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6] disabled:opacity-60"
              >
                Setuju &amp; Mulai Produksi
              </button>
            )}
            {state.activeStep === 5 && (
              <button
                type="button"
                onClick={() => {
                  if (state.finalVideoFileName) {
                    setSelectedClipScene(0);
                    setState((prev) => ({ ...prev, activeStep: 6 }));
                  } else if (
                    state.downloadedScenes.length >=
                    (state.scenes.length || state.selectedSceneCount)
                  ) {
                    handleMergeFinal30sSimulation();
                  } else {
                    setIsFullScreenMeta(true);
                  }
                }}
                className="min-h-[48px] w-full rounded-xl bg-[#6366F1] px-4 py-2.5 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6]"
              >
                {state.finalVideoFileName
                  ? "Lanjut Pratinjau Video"
                  : state.downloadedScenes.length >=
                      (state.scenes.length || state.selectedSceneCount) && state.scenes.length > 0
                  ? "Gabungkan Klip Final"
                  : "Buka Meta AI Studio"}
              </button>
            )}
            {state.activeStep === 6 && (
              <button
                type="button"
                onClick={handleApproveVideo}
                disabled={isLoading}
                className="min-h-[48px] w-full rounded-xl bg-[#10B981] px-4 py-2.5 text-xs font-bold text-[#0B0F19] hover:bg-[#059669] disabled:opacity-60"
              >
                Setuju Tayang
              </button>
            )}
            {state.activeStep === 7 && (
              <button
                type="button"
                onClick={() => setState((prev) => ({ ...prev, activeStep: 8 }))}
                className="min-h-[48px] w-full rounded-xl bg-[#6366F1] px-4 py-2.5 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6]"
              >
                Lanjut Catat Analisa
              </button>
            )}
            {state.activeStep === 8 && (
              <button
                type="button"
                onClick={() => setState((prev) => ({ ...prev, activeStep: 1 }))}
                className="min-h-[48px] w-full rounded-xl bg-[#1B2540] border border-[#6366F1] px-4 py-2.5 text-xs font-bold text-[#F8FAFC]"
              >
                Buat Siklus Baru
              </button>
            )}
          </div>
        </main>
      )}

      {isFullScreenMeta && (
        <div className="fixed inset-0 z-50 flex flex-col bg-[#0B0F19] text-[#F8FAFC]">
          <div className="flex items-center justify-between border-b border-[#232D45] bg-[#131A2B] px-4 py-3">
            <div>
              <div className="text-sm font-bold text-[#F8FAFC]">
                Meta AI Studio (Layar Penuh)
              </div>
              <div className="text-xs text-[#94A3B8]">
                {metaProgress > 0 && metaProgress < 100
                  ? `Memuat https://www.meta.ai (${metaProgress}%)...`
                  : "WebView Android memuat meta.ai dengan Chrome User-Agent & sesi persisten."}
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-1.5">
              <button
                type="button"
                onClick={() => setIsZoomed70((prev) => !prev)}
                className={`flex min-h-[36px] items-center gap-1 rounded-lg px-2.5 py-1 text-[11px] font-bold transition-colors ${
                  isZoomed70
                    ? "bg-[#F59E0B] text-[#0B0F19]"
                    : "border border-[#232D45] bg-[#0E1422] text-[#F8FAFC] hover:border-[#6366F1]"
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
                className="flex min-h-[36px] items-center gap-1 rounded-lg bg-[#F59E0B] px-2.5 py-1 text-[11px] font-bold text-[#0B0F19] hover:bg-[#D97706]"
              >
                <span>▼ Gulir Bawah</span>
              </button>
              <a
                href="https://www.meta.ai"
                target="_blank"
                rel="noopener noreferrer"
                className="flex min-h-[36px] items-center gap-1 rounded-lg border border-[#232D45] bg-[#0E1422] px-2.5 py-1 text-[11px] font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
              >
                <ExternalLink className="h-3 w-3" />
                <span>Chrome</span>
              </a>
              <button
                type="button"
                onClick={() => setShowMetaControls((prev) => !prev)}
                className="flex min-h-[36px] items-center gap-1 rounded-lg border border-[#232D45] bg-[#0E1422] px-2.5 py-1 text-[11px] font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
              >
                <span>{showMetaControls ? "Tutup Panel ▲" : "Panel Kontrol ▼"}</span>
              </button>
              <button
                type="button"
                onClick={() => {
                  setMetaProgress(25);
                  setTimeout(() => setMetaProgress(75), 220);
                  setTimeout(() => setMetaProgress(100), 480);
                }}
                aria-label="Muat Ulang Meta AI"
                className="flex min-h-[40px] items-center gap-1 rounded-lg border border-[#232D45] bg-[#0E1422] px-2.5 py-1.5 text-xs font-semibold text-[#F8FAFC] hover:border-[#6366F1]"
              >
                <RefreshCw className="h-3.5 w-3.5" />
                <span>Muat Ulang</span>
              </button>
              <button
                type="button"
                onClick={() => setIsFullScreenMeta(false)}
                aria-label="Tutup Layar Penuh"
                className="flex min-h-[44px] min-w-[44px] items-center justify-center rounded-lg text-[#94A3B8] hover:bg-[#1B2540] hover:text-[#F8FAFC]"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
          </div>

          {metaProgress > 0 && metaProgress < 100 && (
            <div className="h-1 w-full bg-[#131A2B]">
              <div
                className="h-1 bg-[#6366F1] transition-all"
                style={{ width: `${metaProgress}%` }}
              />
            </div>
          )}

          {showMetaControls && state.scenes.length > 0 && (
            <div className="border-b border-[#232D45] bg-[#0E1422] px-4 py-2.5">
              <div className="mx-auto flex max-w-4xl flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap gap-1.5">
                  {state.scenes.map((sc) => (
                    <button
                      key={sc.sceneIndex}
                      type="button"
                      onClick={() => setActiveMetaScene(sc.sceneIndex)}
                      className={`min-h-[36px] rounded-lg border px-2.5 py-1 text-xs font-semibold tabular-nums ${
                        activeMetaScene === sc.sceneIndex
                          ? "border-[#6366F1] bg-[#1B2540] text-[#F8FAFC]"
                          : "border-[#232D45] bg-[#131A2B] text-[#94A3B8] hover:text-[#F8FAFC]"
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
                    className="flex min-h-[36px] items-center gap-1.5 rounded-lg bg-[#F59E0B] px-3 py-1.5 text-xs font-bold text-[#0B0F19] hover:bg-[#D97706] disabled:opacity-60"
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
                        state.scenes.find((s) => s.sceneIndex === activeMetaScene) ??
                        state.scenes[0];
                      if (!target) return;
                      const ok = await copyCaptionSafely(
                        appendMetaAiAudioAndCaption(
                          target.visualPrompt,
                          target,
                          state.selectedAspectRatio,
                          state.selectedGenre
                        )
                      );
                      setStatusMsg(
                        ok
                          ? `Prompt Scene ${target.sceneIndex} disalin ke Clipboard.`
                          : `Prompt Scene ${target.sceneIndex} siap dipakai.`
                      );
                    }}
                    className="flex min-h-[36px] items-center gap-1.5 rounded-lg bg-[#6366F1] px-3 py-1.5 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6]"
                  >
                    <Copy className="h-3.5 w-3.5" />
                    <span>Tempel Prompt Scene {activeMetaScene}</span>
                  </button>
                </div>
              </div>
            </div>
          )}

          <div className="flex flex-1 flex-col items-center justify-center gap-4 bg-[#0B0F19] p-6 text-center">
            <div className="max-w-md rounded-xl border border-[#6366F1]/40 bg-[#1B2540] px-4 py-3 text-xs font-medium text-[#E2E8F0]">
              Zero-Click Auto-Start Aktif: di Android APK, menekan <strong>Setuju &amp; Produksi</strong> otomatis membuka layar penuh Meta AI Studio dan mengeksekusi antrean {state.scenes.length || state.selectedSceneCount} prompt berurutan.
            </div>
            {metaLoginEmail && metaLoginPassword && (
              <div className="max-w-md rounded-xl border border-[#10B981]/40 bg-[#10B981]/10 px-4 py-2.5 text-xs font-medium text-[#A7F3D0]">
                Auto-Fill Login Meta AI Aktif (lokal): kolom login terisi otomatis dan sesi disimpan via <span className="font-mono">CookieManager.flush()</span>.
              </div>
            )}
            <p className="max-w-md text-sm text-[#94A3B8]">
              Browser keamanan memblokir meta.ai di dalam iframe web. Pada APK Android KARYAFLOW STUDIO (v1.0.18), <span className="font-mono text-[#06B6D4]">MetaAiWebViewPanel.kt</span> menjalankan WebView asli berlayar penuh.
            </p>
            <a
              href="https://www.meta.ai"
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex min-h-[44px] items-center gap-2 rounded-xl bg-[#6366F1] px-4 py-2 text-xs font-bold text-[#F8FAFC] hover:bg-[#5558E6]"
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
