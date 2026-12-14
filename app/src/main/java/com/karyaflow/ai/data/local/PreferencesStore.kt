package com.karyaflow.ai.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.karyaflow.ai.domain.model.AspectRatioOption
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.DramaBgmMood
import com.karyaflow.ai.domain.model.DramaSeriesProfile
import com.karyaflow.ai.domain.model.GeminiVoiceOption
import com.karyaflow.ai.domain.model.MasterStoryBlueprint
import com.karyaflow.ai.domain.model.NichePreset
import com.karyaflow.ai.domain.model.SCENE_COUNT_OPTIONS
import com.karyaflow.ai.domain.model.SalesProductBrief
import com.karyaflow.ai.domain.model.SavedDramaProjectSummary
import com.karyaflow.ai.domain.model.ScheduleSlot
import com.karyaflow.ai.domain.model.ScheduleSlotStatus
import com.karyaflow.ai.domain.model.StoryGenre
import com.karyaflow.ai.domain.model.VideoIdea
import org.json.JSONArray
import java.io.File
import java.util.Locale

class PreferencesStore(context: Context) {
    private val appContext = context.applicationContext

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("karyaflow_prefs", Context.MODE_PRIVATE)

    private val securePrefs: SharedPreferences by lazy {
        runCatching {
            val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences.create(
                "karyaflow_secure_prefs",
                masterKeyAlias,
                appContext,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            appContext.getSharedPreferences("karyaflow_secure_fallback", Context.MODE_PRIVATE)
        }
    }

    var selectedAspectRatio: String
        get() = AspectRatioOption.fromCode(prefs.getString(KEY_ASPECT_RATIO, AspectRatioOption.VERTICAL_9_16.code)).code
        set(value) = prefs.edit().putString(KEY_ASPECT_RATIO, AspectRatioOption.fromCode(value).code).apply()

    var selectedGenre: StoryGenre
        get() = StoryGenre.fromName(prefs.getString(KEY_STORY_GENRE, StoryGenre.DRAMA_ID.name))
        set(value) = prefs.edit().putString(KEY_STORY_GENRE, value.name).apply()

    fun hasStoredGenre(): Boolean = !prefs.getString(KEY_STORY_GENRE, null).isNullOrBlank()

    var dramaSeriesProfile: DramaSeriesProfile
        get() {
            val rawCast = prefs.getString(KEY_DRAMA_CAST_MEMBERS, null)
            val parsedCast = if (!rawCast.isNullOrBlank()) {
                runCatching {
                    val arr = JSONArray(rawCast)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.optString(i).trim()
                            if (item.isNotBlank()) add(item)
                        }
                    }.take(5)
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            return DramaSeriesProfile(
                seriesTitle = prefs.getString(KEY_DRAMA_SERIES_TITLE, "") ?: "",
                episodeNumber = prefs.getInt(KEY_DRAMA_EPISODE_NUMBER, 1).coerceAtLeast(1),
                synopsis = prefs.getString(KEY_DRAMA_SYNOPSIS, "") ?: "",
                characterBible = prefs.getString(KEY_DRAMA_CHARACTER_BIBLE, "") ?: "",
                lastCliffhangerSummary = prefs.getString(KEY_DRAMA_LAST_CLIFFHANGER, "") ?: "",
                mainLocation = prefs.getString(KEY_DRAMA_MAIN_LOCATION, "") ?: "",
                castMembers = parsedCast,
                includeBackgroundExtras = prefs.getBoolean(KEY_DRAMA_INCLUDE_EXTRAS, true)
            )
        }
        set(value) {
            val castArr = JSONArray()
            value.castMembers.filter { it.isNotBlank() }.take(5).forEach { castArr.put(it.trim()) }
            prefs.edit()
                .putString(KEY_DRAMA_SERIES_TITLE, value.seriesTitle.trim())
                .putInt(KEY_DRAMA_EPISODE_NUMBER, value.episodeNumber.coerceAtLeast(1))
                .putString(KEY_DRAMA_SYNOPSIS, value.synopsis.trim())
                .putString(KEY_DRAMA_CHARACTER_BIBLE, value.characterBible.trim())
                .putString(KEY_DRAMA_LAST_CLIFFHANGER, value.lastCliffhangerSummary.trim())
                .putString(KEY_DRAMA_MAIN_LOCATION, value.mainLocation.trim())
                .putString(KEY_DRAMA_CAST_MEMBERS, castArr.toString())
                .putBoolean(KEY_DRAMA_INCLUDE_EXTRAS, value.includeBackgroundExtras)
                .apply()
        }

    var activeProjectId: String
        get() = ProjectStoragePaths.getActiveProjectId(appContext)
        set(value) {
            ProjectStoragePaths.setActiveProjectId(appContext, value)
        }

    var selectedBgmMood: DramaBgmMood
        get() = DramaBgmMood.fromCode(prefs.getString(KEY_DRAMA_BGM_MODE, DramaBgmMood.TEGANG_MISTERI.code))
        set(value) = prefs.edit().putString(KEY_DRAMA_BGM_MODE, value.code).apply()

    var customBgmUri: String?
        get() = prefs.getString(KEY_CUSTOM_BGM_URI, null)?.takeIf { it.isNotBlank() }
        set(value) {
            if (value.isNullOrBlank()) {
                prefs.edit().remove(KEY_CUSTOM_BGM_URI).apply()
            } else {
                prefs.edit().putString(KEY_CUSTOM_BGM_URI, value).apply()
            }
        }

    private fun blueprintFileFor(projectId: String = activeProjectId): File =
        ProjectStoragePaths.getBlueprintFile(appContext, projectId)

    var masterStoryBlueprint: MasterStoryBlueprint?
        get() = runCatching {
            val pid = activeProjectId
            val bpFile = blueprintFileFor(pid)
            if (!bpFile.exists()) return@runCatching null
            val raw = bpFile.readText(Charsets.UTF_8)
            val parsed = JsonMapper.jsonToMasterBlueprint(raw) ?: return@runCatching null
            ProjectStoragePaths.hydrateBlueprintAssetPaths(appContext, parsed, pid)
        }.getOrNull()
        set(value) {
            runCatching {
                val pid = activeProjectId
                val bpFile = blueprintFileFor(pid)
                if (value == null) {
                    if (bpFile.exists()) bpFile.delete()
                } else {
                    val hydrated = ProjectStoragePaths.hydrateBlueprintAssetPaths(appContext, value, pid)
                    val json = JsonMapper.masterBlueprintToJson(hydrated)
                    if (json.isBlank()) {
                        if (bpFile.exists()) bpFile.delete()
                    } else {
                        bpFile.parentFile?.mkdirs()
                        val tmp = File(bpFile.parentFile, "master_blueprint_90.tmp")
                        tmp.writeText(json, Charsets.UTF_8)
                        if (!tmp.renameTo(bpFile)) {
                            bpFile.writeText(json, Charsets.UTF_8)
                            tmp.delete()
                        }
                        writeProjectMeta(pid, hydrated, dramaSeriesProfile.episodeNumber)
                    }
                }
            }
        }

    private fun writeProjectMeta(
        projectId: String,
        blueprint: MasterStoryBlueprint?,
        activeEpisodeNumber: Int
    ) {
        runCatching {
            val profile = dramaSeriesProfile
            val title = blueprint?.seriesTitle?.trim().orEmpty()
                .ifBlank { profile.seriesTitle.trim() }
                .ifBlank { "Serial Drama (${projectId.takeLast(6)})" }
            val genreName = blueprint?.genreName?.trim().orEmpty()
                .ifBlank { selectedGenre.name }
            val premise = blueprint?.mainPremise?.trim().orEmpty()
                .ifBlank { profile.synopsis.trim() }
            val mainLoc = blueprint?.mainLocation?.trim().orEmpty()
                .ifBlank { profile.mainLocation.trim() }
            val cast = blueprint?.castMembers?.ifEmpty { profile.castMembers } ?: profile.castMembers
            val hydrated = blueprint?.let { ProjectStoragePaths.hydrateBlueprintAssetPaths(appContext, it, projectId) }
            val projectDir = ProjectStoragePaths.getProjectDir(appContext, projectId)
            val diskFiles = projectDir.listFiles().orEmpty()
            val savedDiskAssets = diskFiles.count {
                val lower = it.name.lowercase(Locale.US)
                it.isFile && it.length() > 1_024L &&
                    (lower.startsWith("master_char_") || lower.startsWith("master_loc_"))
            }
            val savedAssetCount = hydrated?.masterVisualAssets?.count {
                it.localImagePath.isNotBlank() && File(it.localImagePath).exists()
            }?.coerceAtLeast(savedDiskAssets) ?: savedDiskAssets
            val totalAssetCount = hydrated?.masterVisualAssets?.size ?: savedAssetCount
            val existingMetaFile = ProjectStoragePaths.getProjectMetaFile(appContext, projectId)
            val existingMeta = if (existingMetaFile.exists()) {
                runCatching { JsonMapper.jsonToProjectMeta(existingMetaFile.readText(Charsets.UTF_8)) }.getOrNull()
            } else null
            val createdAt = existingMeta?.createdAtMillis?.takeIf { it > 0L }
                ?: blueprint?.createdAtMillis?.takeIf { it > 0L }
                ?: System.currentTimeMillis()

            val summary = SavedDramaProjectSummary(
                projectId = projectId,
                seriesTitle = title,
                genreName = genreName,
                activeEpisodeNumber = activeEpisodeNumber.coerceAtLeast(1),
                mainPremise = premise,
                mainLocation = mainLoc,
                castMembers = cast,
                savedAssetCount = savedAssetCount,
                totalAssetCount = totalAssetCount,
                createdAtMillis = createdAt,
                updatedAtMillis = System.currentTimeMillis()
            )
            existingMetaFile.parentFile?.mkdirs()
            existingMetaFile.writeText(JsonMapper.projectMetaToJson(summary), Charsets.UTF_8)
        }
    }

    fun syncActiveProjectMeta() {
        val bp = masterStoryBlueprint
        val profile = dramaSeriesProfile
        if (bp != null || profile.seriesTitle.isNotBlank() || profile.characterBible.isNotBlank()) {
            writeProjectMeta(activeProjectId, bp, profile.episodeNumber)
        }
    }

    fun listSavedDramaProjects(): List<SavedDramaProjectSummary> {
        val currentPid = activeProjectId
        syncActiveProjectMeta()
        val rootDir = ProjectStoragePaths.getProjectsRootDir(appContext)
        val projectDirs = rootDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        return projectDirs.mapNotNull { dir ->
            val pid = dir.name
            val metaFile = ProjectStoragePaths.getProjectMetaFile(appContext, pid)
            val bpFile = blueprintFileFor(pid)
            val diskFiles = dir.listFiles().orEmpty()
            val hasMedia = diskFiles.any {
                val lower = it.name.lowercase(Locale.US)
                lower.startsWith("master_char_") || lower.startsWith("master_loc_")
            }
            if (!metaFile.exists() && !bpFile.exists() && !hasMedia && pid != currentPid) {
                return@mapNotNull null
            }
            val parsedMeta = if (metaFile.exists()) {
                runCatching { JsonMapper.jsonToProjectMeta(metaFile.readText(Charsets.UTF_8)) }.getOrNull()
            } else null

            val parsedBp = if (bpFile.exists()) {
                runCatching { JsonMapper.jsonToMasterBlueprint(bpFile.readText(Charsets.UTF_8)) }
                    .getOrNull()
                    ?.let { ProjectStoragePaths.hydrateBlueprintAssetPaths(appContext, it, pid) }
            } else null

            val savedDiskAssets = diskFiles.count {
                val lower = it.name.lowercase(Locale.US)
                it.isFile && it.length() > 1_024L &&
                    (lower.startsWith("master_char_") || lower.startsWith("master_loc_"))
            }
            val resolvedTitle = parsedBp?.seriesTitle?.takeIf { it.isNotBlank() }
                ?: parsedMeta?.seriesTitle?.takeIf { it.isNotBlank() }
                ?: if (pid == currentPid && dramaSeriesProfile.seriesTitle.isNotBlank()) {
                    dramaSeriesProfile.seriesTitle
                } else {
                    "Proyek Drama Baru"
                }
            val shouldInclude = parsedMeta != null || parsedBp != null || hasMedia ||
                (pid == currentPid && dramaSeriesProfile.seriesTitle.isNotBlank())
            if (!shouldInclude) return@mapNotNull null

            val totalAssets = parsedBp?.masterVisualAssets?.size ?: parsedMeta?.totalAssetCount ?: savedDiskAssets
            val savedAssets = parsedBp?.masterVisualAssets?.count {
                it.localImagePath.isNotBlank() && File(it.localImagePath).exists()
            }?.coerceAtLeast(savedDiskAssets) ?: savedDiskAssets

            SavedDramaProjectSummary(
                projectId = pid,
                seriesTitle = resolvedTitle,
                genreName = parsedBp?.genreName?.ifBlank { parsedMeta?.genreName ?: selectedGenre.name }
                    ?: parsedMeta?.genreName ?: selectedGenre.name,
                activeEpisodeNumber = if (pid == currentPid) {
                    dramaSeriesProfile.episodeNumber
                } else {
                    parsedMeta?.activeEpisodeNumber ?: 1
                },
                mainPremise = parsedBp?.mainPremise?.ifBlank { parsedMeta?.mainPremise.orEmpty() }
                    ?: parsedMeta?.mainPremise.orEmpty(),
                mainLocation = parsedBp?.mainLocation?.ifBlank { parsedMeta?.mainLocation.orEmpty() }
                    ?: parsedMeta?.mainLocation.orEmpty(),
                castMembers = parsedBp?.castMembers?.ifEmpty { parsedMeta?.castMembers.orEmpty() }
                    ?: parsedMeta?.castMembers.orEmpty(),
                savedAssetCount = savedAssets,
                totalAssetCount = totalAssets,
                createdAtMillis = parsedMeta?.createdAtMillis ?: parsedBp?.createdAtMillis ?: dir.lastModified(),
                updatedAtMillis = parsedMeta?.updatedAtMillis ?: dir.lastModified()
            )
        }.sortedByDescending { it.updatedAtMillis }
    }

    fun createNewIsolatedProject(keepGenre: Boolean = true): String {
        syncActiveProjectMeta()
        val current = dramaSeriesProfile
        val activeBp = masterStoryBlueprint
        recordDramaCastAndTitleForExclusion(
            seriesTitle = current.seriesTitle,
            castMembers = current.castMembers,
            blueprint = activeBp
        )
        val newId = ProjectStoragePaths.allocateNewProjectId()
        activeProjectId = newId
        val edit = prefs.edit()
            .putInt(KEY_DRAMA_EPISODE_NUMBER, 1)
            .remove(KEY_DRAMA_SERIES_TITLE)
            .remove(KEY_DRAMA_SYNOPSIS)
            .remove(KEY_DRAMA_CHARACTER_BIBLE)
            .remove(KEY_DRAMA_LAST_CLIFFHANGER)
            .remove(KEY_DRAMA_MAIN_LOCATION)
            .remove(KEY_DRAMA_CAST_MEMBERS)
        if (!keepGenre) {
            edit.putString(KEY_STORY_GENRE, StoryGenre.DRAMA_ID.name)
        }
        edit.apply()
        return newId
    }

    fun switchActiveProject(targetProjectId: String): MasterStoryBlueprint? {
        val cleanTarget = ProjectStoragePaths.sanitizeId(targetProjectId)
        if (cleanTarget != activeProjectId) {
            syncActiveProjectMeta()
            activeProjectId = cleanTarget
        }
        val metaFile = ProjectStoragePaths.getProjectMetaFile(appContext, cleanTarget)
        val meta = if (metaFile.exists()) {
            runCatching { JsonMapper.jsonToProjectMeta(metaFile.readText(Charsets.UTF_8)) }.getOrNull()
        } else null
        val bp = masterStoryBlueprint

        val genreRaw = bp?.genreName?.takeIf { it.isNotBlank() } ?: meta?.genreName
        if (!genreRaw.isNullOrBlank()) {
            selectedGenre = StoryGenre.fromName(genreRaw)
        }

        if (bp != null) {
            val activeEp = (meta?.activeEpisodeNumber ?: 1).coerceAtLeast(1)
            val outline = bp.episodes.firstOrNull { it.episodeNumber == activeEp }
            val bible = bp.characterBible.ifBlank {
                buildString {
                    if (bp.castMembers.isNotEmpty()) append("Cast: ${bp.castMembers.joinToString("; ")}. ")
                    if (bp.mainLocation.isNotBlank()) append("Location: ${bp.mainLocation}.")
                }.trim()
            }
            dramaSeriesProfile = dramaSeriesProfile.copy(
                seriesTitle = bp.seriesTitle,
                episodeNumber = activeEp,
                synopsis = outline?.coreSummary?.ifBlank { bp.mainPremise } ?: bp.mainPremise,
                characterBible = bible,
                lastCliffhangerSummary = outline?.cliffhanger.orEmpty(),
                mainLocation = bp.mainLocation,
                castMembers = bp.castMembers
            )
        } else if (meta != null) {
            dramaSeriesProfile = dramaSeriesProfile.copy(
                seriesTitle = meta.seriesTitle,
                episodeNumber = meta.activeEpisodeNumber.coerceAtLeast(1),
                synopsis = meta.mainPremise,
                mainLocation = meta.mainLocation,
                castMembers = meta.castMembers
            )
        } else {
            prefs.edit()
                .putInt(KEY_DRAMA_EPISODE_NUMBER, 1)
                .remove(KEY_DRAMA_SERIES_TITLE)
                .remove(KEY_DRAMA_SYNOPSIS)
                .remove(KEY_DRAMA_CHARACTER_BIBLE)
                .remove(KEY_DRAMA_LAST_CLIFFHANGER)
                .remove(KEY_DRAMA_MAIN_LOCATION)
                .remove(KEY_DRAMA_CAST_MEMBERS)
                .apply()
        }
        return bp
    }

    fun deleteSavedProject(targetProjectId: String): String {
        val cleanTarget = ProjectStoragePaths.sanitizeId(targetProjectId)
        val wasActive = (cleanTarget == activeProjectId)
        runCatching {
            ProjectStoragePaths.getProjectDir(appContext, cleanTarget).deleteRecursively()
        }
        if (!wasActive) {
            return activeProjectId
        }
        val remaining = listSavedDramaProjects().filterNot { it.projectId == cleanTarget }
        val nextTarget = remaining.firstOrNull()?.projectId ?: ProjectStoragePaths.allocateNewProjectId()
        switchActiveProject(nextTarget)
        return nextTarget
    }

    var burnSubtitleOverlay: Boolean
        get() = prefs.getBoolean(KEY_BURN_SUBTITLE_OVERLAY, true)
        set(value) = prefs.edit().putBoolean(KEY_BURN_SUBTITLE_OVERLAY, value).apply()

    var autoHybridMode: Boolean
        get() = prefs.getBoolean(KEY_AUTO_HYBRID_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_HYBRID_MODE, value).apply()

    var audienceTarget: AudienceTarget
        get() = AudienceTarget.fromCode(prefs.getString(KEY_AUDIENCE_TARGET, AudienceTarget.INDONESIA.code))
        set(value) = prefs.edit().putString(KEY_AUDIENCE_TARGET, value.code).apply()

    var selectedSceneCount: Int
        get() {
            val stored = prefs.getInt(KEY_SELECTED_SCENE_COUNT, 6)
            return if (stored in SCENE_COUNT_OPTIONS) stored else 6
        }
        set(value) {
            val valid = if (value in SCENE_COUNT_OPTIONS) value else 6
            prefs.edit().putInt(KEY_SELECTED_SCENE_COUNT, valid).apply()
        }

    var sceneDurationSeconds: Int
        get() {
            val defaultDur = if (contentGoal == ContentGoal.DRAMA_SERIES) 10 else 5
            val stored = prefs.getInt(KEY_SCENE_DURATION_SECONDS, defaultDur)
            return if (stored == 10 || stored == 5) stored else defaultDur
        }
        set(value) {
            val safe = if (value == 10) 10 else 5
            prefs.edit().putInt(KEY_SCENE_DURATION_SECONDS, safe).apply()
        }

    var isGlobalVoEnabled: Boolean
        get() = prefs.getBoolean(KEY_IS_GLOBAL_VO_ENABLED, contentGoal != ContentGoal.DRAMA_SERIES)
        set(value) = prefs.edit().putBoolean(KEY_IS_GLOBAL_VO_ENABLED, value).apply()

    var selectedVoiceOption: GeminiVoiceOption
        get() = GeminiVoiceOption.fromVoiceName(prefs.getString(KEY_GEMINI_VOICE, GeminiVoiceOption.AOEDE.voiceName))
        set(value) = prefs.edit().putString(KEY_GEMINI_VOICE, value.voiceName).apply()

    var recentIdeaHistory: List<String>
        get() {
            val raw = prefs.getString(KEY_RECENT_IDEA_HISTORY, null) ?: return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotBlank()) add(item)
                    }
                }.take(15)
            }.getOrDefault(emptyList())
        }
        set(value) {
            val arr = JSONArray()
            value.filter { it.isNotBlank() }.distinct().take(15).forEach { arr.put(it) }
            prefs.edit().putString(KEY_RECENT_IDEA_HISTORY, arr.toString()).apply()
        }

    fun recordRecentIdeas(ideas: List<VideoIdea>) {
        if (ideas.isEmpty()) return
        val newEntries = ideas.mapNotNull { idea ->
            val title = idea.title.trim()
            val hook = idea.hookAngle.trim()
            if (title.isBlank()) null else "$title | Hook: $hook"
        }
        val merged = (newEntries + recentIdeaHistory).distinct().take(15)
        recentIdeaHistory = merged
    }

    var recentUsedDramaNames: List<String>
        get() {
            val raw = prefs.getString(KEY_RECENT_DRAMA_NAMES, null) ?: return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotBlank()) add(item)
                    }
                }.take(24)
            }.getOrDefault(emptyList())
        }
        set(value) {
            val arr = JSONArray()
            value.filter { it.isNotBlank() }.distinct().take(24).forEach { arr.put(it) }
            prefs.edit().putString(KEY_RECENT_DRAMA_NAMES, arr.toString()).apply()
        }

    fun recordDramaCastAndTitleForExclusion(
        seriesTitle: String,
        castMembers: List<String>,
        blueprint: MasterStoryBlueprint? = null
    ) {
        val extracted = buildList {
            seriesTitle.trim().takeIf { it.isNotBlank() }?.let { add(it) }
            blueprint?.seriesTitle?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
            (castMembers + (blueprint?.castMembers ?: emptyList())).forEach { entry ->
                val cleanName = entry.substringBefore("(").substringBefore(":").trim()
                if (cleanName.isNotBlank()) add(cleanName)
            }
        }
        if (extracted.isEmpty()) return
        recentUsedDramaNames = (extracted + recentUsedDramaNames).distinct().take(24)
    }

    fun buildPreviousDramaExclusionHint(): String {
        val current = dramaSeriesProfile
        val bp = masterStoryBlueprint
        val combined = buildList {
            current.seriesTitle.trim().takeIf { it.isNotBlank() }?.let { add(it) }
            bp?.seriesTitle?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
            (current.castMembers + (bp?.castMembers ?: emptyList())).forEach { entry ->
                val cleanName = entry.substringBefore("(").substringBefore(":").trim()
                if (cleanName.isNotBlank()) add(cleanName)
            }
            addAll(recentUsedDramaNames)
        }.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(24)
        return combined.joinToString(", ")
    }

    var selectedNichePreset: String
        get() = prefs.getString(KEY_NICHE_PRESET, NichePreset.TECH.label) ?: NichePreset.TECH.label
        set(value) = prefs.edit().putString(KEY_NICHE_PRESET, value).apply()

    var customNicheText: String
        get() = prefs.getString(KEY_CUSTOM_NICHE, "Kuliner UMKM & Resep Kilat") ?: "Kuliner UMKM & Resep Kilat"
        set(value) = prefs.edit().putString(KEY_CUSTOM_NICHE, value).apply()

    var isDemoMode: Boolean
        get() = prefs.getBoolean(KEY_DEMO_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DEMO_MODE, value).apply()

    var autoSelectBestIdea: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SELECT_BEST_IDEA, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SELECT_BEST_IDEA, value).apply()

    var contentGoal: ContentGoal
        get() = ContentGoal.fromName(prefs.getString(KEY_CONTENT_GOAL, ContentGoal.EDUCATION_VIRAL.name))
        set(value) = prefs.edit().putString(KEY_CONTENT_GOAL, value.name).apply()

    var selectedMode: String
        get() {
            val defaultMode = if (contentGoal == ContentGoal.DRAMA_SERIES) "Drama Series" else contentGoal.label
            return prefs.getString(KEY_SELECTED_MODE, defaultMode) ?: defaultMode
        }
        set(value) = prefs.edit().putString(KEY_SELECTED_MODE, value).apply()

    var salesProductName: String
        get() = prefs.getString(KEY_SALES_PRODUCT_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SALES_PRODUCT_NAME, value).apply()

    var salesMainBenefitPromo: String
        get() = prefs.getString(KEY_SALES_BENEFIT_PROMO, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SALES_BENEFIT_PROMO, value).apply()

    var salesTargetProblem: String
        get() = prefs.getString(KEY_SALES_TARGET_PROBLEM, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SALES_TARGET_PROBLEM, value).apply()

    var autoDriveBackup: Boolean
        get() = prefs.getBoolean(KEY_AUTO_DRIVE_BACKUP, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_DRIVE_BACKUP, value).apply()

    var driveFolderUri: String?
        get() = prefs.getString(KEY_DRIVE_FOLDER_URI, null)
        set(value) = prefs.edit().putString(KEY_DRIVE_FOLDER_URI, value).apply()

    var autoDeleteDriveEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_DELETE_DRIVE_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_DELETE_DRIVE_ENABLED, value).apply()

    var lastDriveCleanupTimestamp: Long
        get() = prefs.getLong(KEY_LAST_DRIVE_CLEANUP_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_DRIVE_CLEANUP_AT, value).apply()

    var lastDriveCleanupDeletedCount: Int
        get() = prefs.getInt(KEY_LAST_DRIVE_CLEANUP_COUNT, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_DRIVE_CLEANUP_COUNT, value).apply()

    var driveAccessToken: String
        get() = securePrefs.getString(KEY_DRIVE_ACCESS_TOKEN, "") ?: ""
        set(value) = securePrefs.edit().putString(KEY_DRIVE_ACCESS_TOKEN, value.trim()).apply()

    var modelPhotoUri: String?
        get() = prefs.getString(KEY_MODEL_PHOTO_URI, null)
        set(value) = prefs.edit().putString(KEY_MODEL_PHOTO_URI, value).apply()

    var productPhotoUris: List<String>
        get() {
            val raw = prefs.getString(KEY_PRODUCT_PHOTO_URIS, null) ?: return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i)
                        if (item.isNotBlank()) add(item)
                    }
                }.take(3)
            }.getOrDefault(emptyList())
        }
        set(value) {
            val arr = JSONArray()
            value.filter { it.isNotBlank() }.distinct().take(3).forEach { arr.put(it) }
            prefs.edit().putString(KEY_PRODUCT_PHOTO_URIS, arr.toString()).apply()
        }

    var scheduleAutoUploadEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCHEDULE_AUTO_UPLOAD, true)
        set(value) = prefs.edit().putBoolean(KEY_SCHEDULE_AUTO_UPLOAD, value).apply()

    var webhookUrl: String
        get() = prefs.getString(KEY_WEBHOOK_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_WEBHOOK_URL, value.trim()).apply()

    fun getSlotStatus(slot: ScheduleSlot): ScheduleSlotStatus {
        val statusText = prefs.getString("${KEY_SLOT_STATUS_PREFIX}${slot.slotNumber}", "Siap Tayang")
            ?: "Siap Tayang"
        val lastTriggered = prefs.getString("${KEY_SLOT_LAST_PREFIX}${slot.slotNumber}", "") ?: ""
        val webhookSent = prefs.getBoolean("${KEY_SLOT_WEBHOOK_PREFIX}${slot.slotNumber}", false)
        return ScheduleSlotStatus(
            slot = slot,
            statusText = statusText,
            lastTriggeredLabel = lastTriggered,
            webhookSent = webhookSent
        )
    }

    fun getAllSlotStatuses(): List<ScheduleSlotStatus> =
        ScheduleSlot.entries.map { getSlotStatus(it) }

    fun setSlotStatus(
        slot: ScheduleSlot,
        statusText: String,
        lastTriggeredLabel: String,
        webhookSent: Boolean
    ) {
        prefs.edit()
            .putString("${KEY_SLOT_STATUS_PREFIX}${slot.slotNumber}", statusText)
            .putString("${KEY_SLOT_LAST_PREFIX}${slot.slotNumber}", lastTriggeredLabel)
            .putBoolean("${KEY_SLOT_WEBHOOK_PREFIX}${slot.slotNumber}", webhookSent)
            .apply()
    }

    fun getEffectiveNiche(): String {
        return if (selectedNichePreset == NichePreset.CUSTOM.label) {
            customNicheText.ifBlank { NichePreset.TECH.label }
        } else {
            selectedNichePreset
        }
    }

    fun getSalesBrief(): SalesProductBrief {
        return SalesProductBrief(
            productName = salesProductName,
            mainBenefitPromo = salesMainBenefitPromo,
            targetProblem = salesTargetProblem
        )
    }

    var metaAiLoginEmail: String
        get() = securePrefs.getString(KEY_META_LOGIN_EMAIL, "") ?: ""
        set(value) = securePrefs.edit().putString(KEY_META_LOGIN_EMAIL, value.trim()).apply()

    var metaAiLoginPassword: String
        get() = securePrefs.getString(KEY_META_LOGIN_PASSWORD, "") ?: ""
        set(value) = securePrefs.edit().putString(KEY_META_LOGIN_PASSWORD, value).apply()

    fun saveMetaAiLoginCredentials(email: String, password: String) {
        securePrefs.edit()
            .putString(KEY_META_LOGIN_EMAIL, email.trim())
            .putString(KEY_META_LOGIN_PASSWORD, password)
            .apply()
    }

    fun clearMetaAiLoginCredentials() {
        securePrefs.edit()
            .remove(KEY_META_LOGIN_EMAIL)
            .remove(KEY_META_LOGIN_PASSWORD)
            .apply()
    }

    fun clearActiveProjectDraft() {
        val current = dramaSeriesProfile
        val activeBp = masterStoryBlueprint
        recordDramaCastAndTitleForExclusion(
            seriesTitle = current.seriesTitle,
            castMembers = current.castMembers,
            blueprint = activeBp
        )
        val pid = activeProjectId
        masterStoryBlueprint = null
        runCatching {
            ProjectStoragePaths.getProjectDir(appContext, pid).deleteRecursively()
        }
        activeProjectId = ProjectStoragePaths.allocateNewProjectId()
        prefs.edit()
            .remove(KEY_DRAMA_SERIES_TITLE)
            .putInt(KEY_DRAMA_EPISODE_NUMBER, 1)
            .remove(KEY_DRAMA_SYNOPSIS)
            .remove(KEY_DRAMA_CHARACTER_BIBLE)
            .remove(KEY_DRAMA_LAST_CLIFFHANGER)
            .remove(KEY_DRAMA_MAIN_LOCATION)
            .remove(KEY_DRAMA_CAST_MEMBERS)
            .remove(KEY_SALES_PRODUCT_NAME)
            .remove(KEY_SALES_BENEFIT_PROMO)
            .remove(KEY_SALES_TARGET_PROBLEM)
            .remove(KEY_MODEL_PHOTO_URI)
            .remove(KEY_PRODUCT_PHOTO_URIS)
            .apply()
    }

    fun clearActiveEpisodeScriptCache() {
        prefs.edit()
            .remove(KEY_DRAMA_SERIES_TITLE)
            .remove(KEY_DRAMA_SYNOPSIS)
            .remove(KEY_DRAMA_CHARACTER_BIBLE)
            .remove(KEY_DRAMA_LAST_CLIFFHANGER)
            .remove(KEY_DRAMA_MAIN_LOCATION)
            .remove(KEY_DRAMA_CAST_MEMBERS)
            .apply()
    }

    fun resetDramaStoryToEpisode1() {
        val current = dramaSeriesProfile
        val activeBp = masterStoryBlueprint
        if (activeBp != null || current.seriesTitle.isNotBlank()) {
            createNewIsolatedProject(keepGenre = true)
            return
        }
        prefs.edit()
            .putInt(KEY_DRAMA_EPISODE_NUMBER, 1)
            .remove(KEY_DRAMA_SERIES_TITLE)
            .remove(KEY_DRAMA_SYNOPSIS)
            .remove(KEY_DRAMA_CHARACTER_BIBLE)
            .remove(KEY_DRAMA_LAST_CLIFFHANGER)
            .remove(KEY_DRAMA_MAIN_LOCATION)
            .remove(KEY_DRAMA_CAST_MEMBERS)
            .apply()
    }

    companion object {
        private const val KEY_ASPECT_RATIO = "selected_aspect_ratio"
        private const val KEY_STORY_GENRE = "selected_story_genre"
        private const val KEY_DRAMA_SERIES_TITLE = "drama_series_title"
        private const val KEY_DRAMA_EPISODE_NUMBER = "drama_episode_number"
        private const val KEY_DRAMA_SYNOPSIS = "drama_synopsis"
        private const val KEY_DRAMA_CHARACTER_BIBLE = "drama_character_bible"
        private const val KEY_DRAMA_LAST_CLIFFHANGER = "drama_last_cliffhanger"
        private const val KEY_DRAMA_MAIN_LOCATION = "drama_main_location"
        private const val KEY_DRAMA_CAST_MEMBERS = "drama_cast_members"
        private const val KEY_DRAMA_INCLUDE_EXTRAS = "drama_include_extras"
        private const val KEY_RECENT_DRAMA_NAMES = "recent_used_drama_names"
        private const val KEY_BURN_SUBTITLE_OVERLAY = "burn_subtitle_overlay"
        private const val KEY_AUDIENCE_TARGET = "audience_target"
        private const val KEY_SELECTED_SCENE_COUNT = "selected_scene_count"
        private const val KEY_SCENE_DURATION_SECONDS = "scene_duration_seconds"
        private const val KEY_IS_GLOBAL_VO_ENABLED = "is_global_vo_enabled"
        private const val KEY_GEMINI_VOICE = "gemini_voice_option"
        private const val KEY_RECENT_IDEA_HISTORY = "recent_idea_history_15"
        private const val KEY_NICHE_PRESET = "niche_preset"
        private const val KEY_CUSTOM_NICHE = "custom_niche"
        private const val KEY_DEMO_MODE = "demo_mode"
        private const val KEY_AUTO_SELECT_BEST_IDEA = "auto_select_best_idea"
        private const val KEY_CONTENT_GOAL = "content_goal"
        private const val KEY_SELECTED_MODE = "selected_mode"
        private const val KEY_SALES_PRODUCT_NAME = "sales_product_name"
        private const val KEY_SALES_BENEFIT_PROMO = "sales_benefit_promo"
        private const val KEY_SALES_TARGET_PROBLEM = "sales_target_problem"
        private const val KEY_AUTO_DRIVE_BACKUP = "auto_drive_backup"
        private const val KEY_DRIVE_FOLDER_URI = "drive_folder_uri"
        private const val KEY_AUTO_DELETE_DRIVE_ENABLED = "auto_delete_drive_48h_enabled"
        private const val KEY_LAST_DRIVE_CLEANUP_AT = "last_drive_cleanup_at_ms"
        private const val KEY_LAST_DRIVE_CLEANUP_COUNT = "last_drive_cleanup_deleted_count"
        private const val KEY_DRIVE_ACCESS_TOKEN = "drive_oauth_access_token"
        private const val KEY_MODEL_PHOTO_URI = "model_photo_uri"
        private const val KEY_PRODUCT_PHOTO_URIS = "product_photo_uris"
        private const val KEY_SCHEDULE_AUTO_UPLOAD = "schedule_auto_upload_enabled"
        private const val KEY_WEBHOOK_URL = "webhook_url"
        private const val KEY_SLOT_STATUS_PREFIX = "slot_status_"
        private const val KEY_SLOT_LAST_PREFIX = "slot_last_"
        private const val KEY_SLOT_WEBHOOK_PREFIX = "slot_webhook_"
        private const val KEY_META_LOGIN_EMAIL = "meta_ai_login_email"
        private const val KEY_META_LOGIN_PASSWORD = "meta_ai_login_password"
        private const val KEY_AUTO_HYBRID_MODE = "auto_hybrid_flow_meta_mode"
        private const val KEY_DRAMA_BGM_MODE = "drama_bgm_mood"
        private const val KEY_CUSTOM_BGM_URI = "drama_custom_bgm_uri"
    }
}
