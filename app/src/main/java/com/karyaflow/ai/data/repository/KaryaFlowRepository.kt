package com.karyaflow.ai.data.repository

import com.karyaflow.ai.data.local.ApiKeyManager
import com.karyaflow.ai.data.local.JsonMapper
import com.karyaflow.ai.data.local.PreferencesStore
import com.karyaflow.ai.data.local.dao.AnalyticsInsightDao
import com.karyaflow.ai.data.local.dao.ContentProjectDao
import com.karyaflow.ai.data.local.entity.AnalyticsInsightEntity
import com.karyaflow.ai.data.local.entity.ContentProjectEntity
import com.karyaflow.ai.data.remote.GeminiService
import com.karyaflow.ai.domain.model.AspectRatioOption
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.CaptionOption
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.DownloadedClip
import com.karyaflow.ai.domain.model.DramaEpisodeOutline
import com.karyaflow.ai.domain.model.DramaSeriesProfile
import com.karyaflow.ai.domain.model.EpisodeProductionStatus
import com.karyaflow.ai.domain.model.GeminiVoiceOption
import com.karyaflow.ai.domain.model.MasterStoryBlueprint
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.StoryGenre
import com.karyaflow.ai.domain.model.TrendingTopic
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.VideoScript
import com.karyaflow.ai.domain.model.resolveDramaActLabel
import com.karyaflow.ai.util.TxtScriptParser
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class KaryaFlowRepository(
    private val projectDao: ContentProjectDao,
    private val analyticsDao: AnalyticsInsightDao,
    val geminiService: GeminiService,
    val preferencesStore: PreferencesStore,
    private val apiKeyManager: ApiKeyManager? = null
) {
    fun observeLatestProject(): Flow<ContentProjectEntity?> = projectDao.observeLatestProject()

    fun observeAllProjects(): Flow<List<ContentProjectEntity>> = projectDao.observeAllProjects()

    fun observeRecentInsights(): Flow<List<AnalyticsInsightEntity>> = analyticsDao.observeRecentInsights()

    val hasGeminiApiKey: Boolean
        get() = apiKeyManager?.hasApiKey() ?: geminiService.hasApiKey

    fun getUserSavedGeminiApiKey(): String = apiKeyManager?.getUserSavedApiKey().orEmpty()

    fun hasUserSavedGeminiApiKey(): Boolean = apiKeyManager?.hasUserSavedApiKey() == true

    fun saveGeminiApiKey(apiKey: String) {
        apiKeyManager?.saveApiKey(apiKey)
    }

    fun clearSavedGeminiApiKey() {
        apiKeyManager?.clearSavedApiKey()
    }

    suspend fun fetchTrendingTopics(audienceTarget: AudienceTarget): Result<List<TrendingTopic>> =
        geminiService.fetchGoogleTrendsRss(audienceTarget)

    suspend fun synthesizeGeminiTtsWav(
        text: String,
        audienceTarget: AudienceTarget,
        voiceOption: GeminiVoiceOption,
        outFile: File,
        storyGenre: StoryGenre = preferencesStore.selectedGenre
    ): Result<File> = geminiService.synthesizeGeminiTtsWav(text, audienceTarget, voiceOption, outFile, storyGenre)

    suspend fun generateDramaSeriesAndDraftEpisode(
        niche: String,
        isNextEpisode: Boolean,
        trendingTopics: List<TrendingTopic>,
        customIdeaInput: String = "",
        useProfileEpisodeAsTarget: Boolean = false
    ): Result<Pair<DramaSeriesProfile, ContentProjectEntity>> {
        val aspectRatio = AspectRatioOption.fromCode(preferencesStore.selectedAspectRatio)
        val genre = preferencesStore.selectedGenre
        val audience = preferencesStore.audienceTarget
        val isDemo = preferencesStore.isDemoMode
        val rawProfile = preferencesStore.dramaSeriesProfile
        val targetEpisode = if (useProfileEpisodeAsTarget) {
            rawProfile.episodeNumber.coerceAtLeast(1)
        } else if (isNextEpisode) {
            rawProfile.episodeNumber.coerceAtLeast(1) + 1
        } else {
            1
        }
        val effectiveIsNextEpisode = targetEpisode >= 2
        val trimmedIdea = customIdeaInput.trim()

        val activeBlueprintBeforeReset = preferencesStore.masterStoryBlueprint
        val isFreshStandaloneEp1 = !effectiveIsNextEpisode && (
            !useProfileEpisodeAsTarget ||
                (activeBlueprintBeforeReset == null && (trimmedIdea.isNotBlank() || rawProfile.characterBible.isBlank()))
            )

        val prevExclusionHint = if (isFreshStandaloneEp1) {
            preferencesStore.buildPreviousDramaExclusionHint().also {
                preferencesStore.resetDramaStoryToEpisode1()
            }
        } else {
            ""
        }

        val currentProfile = if (isFreshStandaloneEp1) {
            DramaSeriesProfile(
                episodeNumber = 1,
                synopsis = trimmedIdea,
                includeBackgroundExtras = rawProfile.includeBackgroundExtras
            )
        } else {
            preferencesStore.dramaSeriesProfile
        }

        val placeholderIdea = VideoIdea(
            id = "drama_ep_$targetEpisode",
            title = if (!effectiveIsNextEpisode && trimmedIdea.isNotBlank()) {
                currentProfile.seriesTitle.ifBlank { trimmedIdea.take(64) }
            } else {
                currentProfile.seriesTitle.ifBlank { "Drama Series Episode $targetEpisode" }
            },
            hookAngle = trimmedIdea.ifBlank { currentProfile.synopsis },
            angleTag = "${genre.label} · Ep $targetEpisode",
            trendSource = "Drama Series 1 Menit (${aspectRatio.code})"
        )

        val profileForGeneration = if (effectiveIsNextEpisode) {
            currentProfile.copy(
                episodeNumber = if (useProfileEpisodeAsTarget) targetEpisode else (targetEpisode - 1).coerceAtLeast(1),
                synopsis = if (trimmedIdea.isNotBlank()) trimmedIdea else currentProfile.synopsis
            )
        } else {
            currentProfile.copy(
                episodeNumber = 1,
                synopsis = if (trimmedIdea.isNotBlank()) trimmedIdea else currentProfile.synopsis,
                lastCliffhangerSummary = ""
            )
        }

        val activeBlueprint = if (isFreshStandaloneEp1) null else preferencesStore.masterStoryBlueprint
        val matchingOutline = activeBlueprint?.episodes?.firstOrNull { it.episodeNumber == targetEpisode }
        val prevOutline = if (effectiveIsNextEpisode) {
            activeBlueprint?.episodes?.firstOrNull { it.episodeNumber == targetEpisode - 1 }
        } else {
            null
        }
        val prevCliffResolved = if (effectiveIsNextEpisode) {
            prevOutline?.generatedScript?.cliffhangerSummary?.ifBlank { null }
                ?: prevOutline?.cliffhanger?.ifBlank { null }
                ?: currentProfile.lastCliffhangerSummary
        } else {
            ""
        }
        val blueprintCtx = matchingOutline?.let { out ->
            buildString {
                appendLine("Act: ${out.actLabel}")
                appendLine("Episode ${out.episodeNumber} Core Story: ${out.coreSummary}")
                if (out.cliffhanger.isNotBlank()) {
                    append("Target Ending Cliffhanger: ${out.cliffhanger}")
                }
            }.trim()
        }.orEmpty()

        val dramaResult = geminiService.generateDramaScript(
            niche = niche,
            audienceTarget = audience,
            idea = placeholderIdea,
            revisionNote = trimmedIdea.takeIf { it.isNotBlank() && effectiveIsNextEpisode },
            trendingTopics = emptyList(),
            recentIdeaHistory = preferencesStore.recentIdeaHistory,
            useDemoMode = isDemo,
            hasModelPhoto = !preferencesStore.modelPhotoUri.isNullOrBlank(),
            aspectRatio = aspectRatio,
            storyGenre = genre,
            dramaSeriesProfile = profileForGeneration.copy(
                lastCliffhangerSummary = prevCliffResolved.ifBlank { profileForGeneration.lastCliffhangerSummary }
            ),
            previousScriptSummary = prevExclusionHint,
            isNextEpisode = if (useProfileEpisodeAsTarget) false else isNextEpisode,
            targetEpisodeOverride = targetEpisode,
            blueprintEpisodeContext = blueprintCtx,
            temperature = 1.15
        )
        val (generatedProfile, script) = dramaResult.getOrElse { return Result.failure(it) }
        if (script.scenes.size < 6) {
            return Result.failure(
                IllegalStateException("Naskah Drama Series belum lengkap (${script.scenes.size}/6 adegan). Silakan coba generate ulang.")
            )
        }

        val scene6Cliff = script.cliffhangerSummary.trim().ifBlank {
            script.scenes.lastOrNull()?.let {
                it.dialogAktor.ifBlank { it.narasiVo.ifBlank { it.voiceOverLine } }.trim()
            }.orEmpty()
        }
        val lockedProfile = if (effectiveIsNextEpisode) {
            generatedProfile.copy(
                seriesTitle = currentProfile.seriesTitle.ifBlank { generatedProfile.seriesTitle },
                episodeNumber = targetEpisode,
                characterBible = currentProfile.characterBible.ifBlank { generatedProfile.characterBible },
                mainLocation = currentProfile.mainLocation.ifBlank { generatedProfile.mainLocation },
                castMembers = currentProfile.castMembers.ifEmpty { generatedProfile.castMembers },
                lastCliffhangerSummary = scene6Cliff.ifBlank { generatedProfile.lastCliffhangerSummary }
            )
        } else {
            generatedProfile.copy(
                episodeNumber = 1,
                lastCliffhangerSummary = scene6Cliff.ifBlank { generatedProfile.lastCliffhangerSummary }
            )
        }

        preferencesStore.contentGoal = ContentGoal.DRAMA_SERIES
        preferencesStore.selectedSceneCount = 6
        preferencesStore.dramaSeriesProfile = lockedProfile

        if (activeBlueprint != null && targetEpisode in 1..activeBlueprint.totalEpisodes) {
            val updatedEpList = activeBlueprint.episodes.map { ep ->
                if (ep.episodeNumber == targetEpisode) {
                    ep.copy(
                        status = if (ep.status == EpisodeProductionStatus.SELESAI) {
                            EpisodeProductionStatus.SELESAI
                        } else {
                            EpisodeProductionStatus.NASKAH_SIAP
                        },
                        generatedScript = script,
                        cliffhanger = scene6Cliff.ifBlank { ep.cliffhanger }
                    )
                } else {
                    ep
                }
            }
            preferencesStore.masterStoryBlueprint = GeminiService.ensureMasterVisualAssets(
                activeBlueprint.copy(episodes = updatedEpList)
            )
        } else if (activeBlueprint == null) {
            val quickBlueprint = GeminiService.ensureMasterVisualAssetsFromState(
                blueprint = null,
                profile = lockedProfile,
                storyGenre = genre
            )?.let { hydratedBp ->
                hydratedBp.copy(
                    episodes = listOf(
                        DramaEpisodeOutline(
                            episodeNumber = lockedProfile.episodeNumber.coerceAtLeast(1),
                            actLabel = resolveDramaActLabel(lockedProfile.episodeNumber.coerceAtLeast(1)),
                            coreSummary = lockedProfile.synopsis,
                            cliffhanger = scene6Cliff,
                            status = EpisodeProductionStatus.NASKAH_SIAP,
                            generatedScript = script
                        )
                    )
                )
            }
            if (quickBlueprint != null) {
                preferencesStore.masterStoryBlueprint = quickBlueprint
            }
        }
        preferencesStore.syncActiveProjectMeta()

        val episodeIdea = VideoIdea(
            id = "drama_ep_${lockedProfile.episodeNumber}",
            title = "${lockedProfile.seriesTitle} — Episode ${lockedProfile.episodeNumber}",
            hookAngle = lockedProfile.synopsis,
            angleTag = "${genre.label} · Ep ${lockedProfile.episodeNumber}",
            trendSource = "Drama Series 1 Menit (${aspectRatio.code})"
        )
        preferencesStore.recordRecentIdeas(listOf(episodeIdea))

        val dateLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val entity = ContentProjectEntity(
            cycleDateLabel = dateLabel,
            niche = niche,
            currentStep = 3,
            ideasJson = JsonMapper.ideasToJson(listOf(episodeIdea)),
            selectedIdeaId = episodeIdea.id,
            scriptJson = JsonMapper.scriptToJson(script),
            isScriptApproved = false
        )
        val id = projectDao.insertProject(entity)
        return Result.success(lockedProfile to entity.copy(id = id))
    }

    suspend fun generateMasterStoryBlueprint90(
        niche: String,
        customIdeaInput: String = "",
        trendingTopics: List<TrendingTopic> = emptyList()
    ): Result<Pair<MasterStoryBlueprint, ContentProjectEntity>> {
        val includeExtras = preferencesStore.dramaSeriesProfile.includeBackgroundExtras
        val previousExclusionHint = preferencesStore.buildPreviousDramaExclusionHint()
        // Kosongkan total state serial/karakter lama sebelum merancang Master Blueprint cerita baru
        preferencesStore.resetDramaStoryToEpisode1()

        val aspectRatio = AspectRatioOption.fromCode(preferencesStore.selectedAspectRatio)
        val genre = preferencesStore.selectedGenre
        val audience = preferencesStore.audienceTarget
        val isDemo = preferencesStore.isDemoMode

        val blueprintResult = geminiService.generateMasterStoryBlueprint90(
            niche = niche,
            storyGenre = genre,
            audienceTarget = audience,
            aspectRatio = aspectRatio,
            customIdeaInput = customIdeaInput,
            trendingTopics = trendingTopics,
            existingProfile = DramaSeriesProfile(includeBackgroundExtras = includeExtras),
            previousCastExclusionHint = previousExclusionHint,
            useDemoMode = isDemo
        )
        val blueprint = blueprintResult.getOrElse { return Result.failure(it) }
        val ep1 = blueprint.episodes.firstOrNull()

        val initialProfile = DramaSeriesProfile(
            seriesTitle = blueprint.seriesTitle,
            episodeNumber = 1,
            synopsis = ep1?.coreSummary?.ifBlank { blueprint.mainPremise } ?: blueprint.mainPremise,
            characterBible = blueprint.characterBible,
            lastCliffhangerSummary = "",
            mainLocation = blueprint.mainLocation,
            castMembers = blueprint.castMembers,
            includeBackgroundExtras = includeExtras
        )

        preferencesStore.contentGoal = ContentGoal.DRAMA_SERIES
        preferencesStore.selectedSceneCount = 6
        preferencesStore.dramaSeriesProfile = initialProfile
        preferencesStore.masterStoryBlueprint = blueprint
        preferencesStore.syncActiveProjectMeta()
        preferencesStore.recordDramaCastAndTitleForExclusion(
            seriesTitle = blueprint.seriesTitle,
            castMembers = blueprint.castMembers,
            blueprint = blueprint
        )

        val ep1Idea = VideoIdea(
            id = "drama_ep_1",
            title = "${blueprint.seriesTitle} — Episode 1",
            hookAngle = ep1?.coreSummary?.ifBlank { blueprint.mainPremise } ?: blueprint.mainPremise,
            angleTag = "${genre.label} · Ep 1/90",
            trendSource = "Master Blueprint 90 Menit (${aspectRatio.code})"
        )
        preferencesStore.recordRecentIdeas(listOf(ep1Idea))

        val dateLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val entity = ContentProjectEntity(
            cycleDateLabel = dateLabel,
            niche = niche,
            currentStep = 3,
            ideasJson = JsonMapper.ideasToJson(listOf(ep1Idea)),
            selectedIdeaId = ep1Idea.id,
            scriptJson = null,
            scenesJson = "[]",
            isScriptApproved = false
        )
        val id = projectDao.insertProject(entity)
        return Result.success(blueprint to entity.copy(id = id))
    }

    suspend fun generateDramaEpisodeFromBlueprint(
        niche: String,
        targetEpisode: Int,
        customDirectionNote: String = ""
    ): Result<Triple<MasterStoryBlueprint, DramaSeriesProfile, ContentProjectEntity>> {
        val currentBlueprint = preferencesStore.masterStoryBlueprint
            ?: return Result.failure(
                IllegalStateException("Master Blueprint 90 Menit belum dibuat. Buat Master Blueprint di Folder 01/02/03 terlebih dahulu.")
            )
        val safeEp = targetEpisode.coerceIn(1, 90)
        val outline = currentBlueprint.episodes.firstOrNull { it.episodeNumber == safeEp }
            ?: DramaEpisodeOutline(
                episodeNumber = safeEp,
                actLabel = resolveDramaActLabel(safeEp),
                coreSummary = currentBlueprint.mainPremise
            )
        val prevOutline = if (safeEp >= 2) {
            currentBlueprint.episodes.firstOrNull { it.episodeNumber == safeEp - 1 }
        } else {
            null
        }
        val prevCliffhanger = if (safeEp >= 2) {
            prevOutline?.generatedScript?.cliffhangerSummary?.trim()?.ifBlank { null }
                ?: prevOutline?.cliffhanger?.trim()?.ifBlank { null }
                ?: preferencesStore.dramaSeriesProfile.lastCliffhangerSummary.trim()
        } else {
            ""
        }

        val aspectRatio = AspectRatioOption.fromCode(preferencesStore.selectedAspectRatio)
        val genre = preferencesStore.selectedGenre
        val audience = preferencesStore.audienceTarget
        val isDemo = preferencesStore.isDemoMode
        val includeExtras = preferencesStore.dramaSeriesProfile.includeBackgroundExtras

        val profileForGen = DramaSeriesProfile(
            seriesTitle = currentBlueprint.seriesTitle,
            episodeNumber = safeEp,
            synopsis = outline.coreSummary.ifBlank { currentBlueprint.mainPremise },
            characterBible = currentBlueprint.characterBible,
            lastCliffhangerSummary = prevCliffhanger,
            mainLocation = currentBlueprint.mainLocation,
            castMembers = currentBlueprint.castMembers,
            includeBackgroundExtras = includeExtras
        )

        val episodeIdea = VideoIdea(
            id = "drama_ep_$safeEp",
            title = "${currentBlueprint.seriesTitle} — Episode $safeEp",
            hookAngle = outline.coreSummary.ifBlank { currentBlueprint.mainPremise },
            angleTag = "${genre.label} · Ep $safeEp/90",
            trendSource = "Master Blueprint 90 Menit (${aspectRatio.code})"
        )

        val blueprintCtx = buildString {
            appendLine("Act: ${outline.actLabel}")
            appendLine("Episode $safeEp Core Story: ${outline.coreSummary}")
            if (outline.cliffhanger.isNotBlank()) {
                appendLine("Target Cliffhanger Ending: ${outline.cliffhanger}")
            }
            if (safeEp >= 2 && prevOutline != null) {
                appendLine("Previous Episode ${safeEp - 1} Summary: ${prevOutline.coreSummary}")
            }
        }.trim()

        val dramaResult = geminiService.generateDramaScript(
            niche = niche,
            audienceTarget = audience,
            idea = episodeIdea,
            revisionNote = customDirectionNote.trim().takeIf { it.isNotBlank() },
            trendingTopics = emptyList(),
            recentIdeaHistory = preferencesStore.recentIdeaHistory,
            useDemoMode = isDemo,
            hasModelPhoto = !preferencesStore.modelPhotoUri.isNullOrBlank(),
            aspectRatio = aspectRatio,
            storyGenre = genre,
            dramaSeriesProfile = profileForGen,
            previousScriptSummary = "",
            isNextEpisode = false,
            targetEpisodeOverride = safeEp,
            blueprintEpisodeContext = blueprintCtx,
            temperature = 1.15
        )
        val (generatedProfile, script) = dramaResult.getOrElse { return Result.failure(it) }
        if (script.scenes.size < 6) {
            return Result.failure(
                IllegalStateException("Naskah Episode $safeEp belum lengkap (${script.scenes.size}/6 adegan). Silakan coba ulang.")
            )
        }

        val scene6Cliff = script.cliffhangerSummary.trim().ifBlank {
            script.scenes.lastOrNull()?.let {
                it.dialogAktor.ifBlank { it.narasiVo.ifBlank { it.voiceOverLine } }.trim()
            }.orEmpty()
        }

        val lockedProfile = profileForGen.copy(
            seriesTitle = currentBlueprint.seriesTitle.ifBlank { generatedProfile.seriesTitle },
            episodeNumber = safeEp,
            synopsis = outline.coreSummary.ifBlank { generatedProfile.synopsis },
            characterBible = currentBlueprint.characterBible.ifBlank { generatedProfile.characterBible },
            mainLocation = currentBlueprint.mainLocation.ifBlank { generatedProfile.mainLocation },
            castMembers = currentBlueprint.castMembers.ifEmpty { generatedProfile.castMembers },
            lastCliffhangerSummary = scene6Cliff.ifBlank { outline.cliffhanger }
        )

        val resolvedEpTitle = outline.episodeTitle.trim().ifBlank {
            script.episodeTitle.trim()
        }
        val finalScriptWithTitle = if (resolvedEpTitle.isNotBlank() && script.episodeTitle.isBlank()) {
            script.copy(episodeTitle = resolvedEpTitle)
        } else {
            script
        }
        val finalEpisodeIdea = if (resolvedEpTitle.isNotBlank()) {
            episodeIdea.copy(title = "${currentBlueprint.seriesTitle} — Episode $safeEp: $resolvedEpTitle")
        } else {
            episodeIdea
        }

        val updatedEpisodes = currentBlueprint.episodes.map { ep ->
            if (ep.episodeNumber == safeEp) {
                ep.copy(
                    episodeTitle = resolvedEpTitle.ifBlank { ep.episodeTitle },
                    status = if (ep.status == EpisodeProductionStatus.SELESAI) {
                        EpisodeProductionStatus.SELESAI
                    } else {
                        EpisodeProductionStatus.NASKAH_SIAP
                    },
                    generatedScript = finalScriptWithTitle,
                    cliffhanger = scene6Cliff.ifBlank { ep.cliffhanger }
                )
            } else {
                ep
            }
        }
        val updatedBlueprint = currentBlueprint.copy(episodes = updatedEpisodes)

        preferencesStore.contentGoal = ContentGoal.DRAMA_SERIES
        preferencesStore.selectedSceneCount = 6
        preferencesStore.dramaSeriesProfile = lockedProfile
        preferencesStore.masterStoryBlueprint = updatedBlueprint
        preferencesStore.syncActiveProjectMeta()
        preferencesStore.recordRecentIdeas(listOf(finalEpisodeIdea))

        val dateLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val entity = ContentProjectEntity(
            cycleDateLabel = dateLabel,
            niche = niche,
            currentStep = 3,
            ideasJson = JsonMapper.ideasToJson(listOf(finalEpisodeIdea)),
            selectedIdeaId = finalEpisodeIdea.id,
            scriptJson = JsonMapper.scriptToJson(finalScriptWithTitle),
            isScriptApproved = false
        )
        val id = projectDao.insertProject(entity)
        return Result.success(Triple(updatedBlueprint, lockedProfile, entity.copy(id = id)))
    }

    suspend fun activateBlueprintEpisode(
        episodeNumber: Int,
        autoApproveForWorkspace: Boolean = false
    ): Result<Pair<DramaSeriesProfile, ContentProjectEntity>> {
        val blueprint = preferencesStore.masterStoryBlueprint
            ?: return Result.failure(IllegalStateException("Master Blueprint belum tersedia."))
        val safeEp = episodeNumber.coerceIn(1, 90)
        val outline = blueprint.episodes.firstOrNull { it.episodeNumber == safeEp }
            ?: return Result.failure(IllegalStateException("Episode $safeEp tidak ditemukan di Blueprint."))
        val script = outline.generatedScript
            ?: return Result.failure(IllegalStateException("Naskah Episode $safeEp belum dibuat. Susun terlebih dahulu."))

        val prevCliff = if (safeEp >= 2) {
            val prevOut = blueprint.episodes.firstOrNull { it.episodeNumber == safeEp - 1 }
            prevOut?.generatedScript?.cliffhangerSummary?.ifBlank { null }
                ?: prevOut?.cliffhanger
                ?: ""
        } else {
            ""
        }

        val activeProfile = DramaSeriesProfile(
            seriesTitle = blueprint.seriesTitle,
            episodeNumber = safeEp,
            synopsis = outline.coreSummary.ifBlank { blueprint.mainPremise },
            characterBible = blueprint.characterBible,
            lastCliffhangerSummary = script.cliffhangerSummary.ifBlank { prevCliff },
            mainLocation = blueprint.mainLocation,
            castMembers = blueprint.castMembers,
            includeBackgroundExtras = preferencesStore.dramaSeriesProfile.includeBackgroundExtras
        )

        preferencesStore.contentGoal = ContentGoal.DRAMA_SERIES
        preferencesStore.selectedSceneCount = 6
        preferencesStore.dramaSeriesProfile = activeProfile
        preferencesStore.syncActiveProjectMeta()

        val aspectRatio = AspectRatioOption.fromCode(preferencesStore.selectedAspectRatio)
        val genre = preferencesStore.selectedGenre
        val epIdea = VideoIdea(
            id = "drama_ep_$safeEp",
            title = "${blueprint.seriesTitle} — Episode $safeEp",
            hookAngle = outline.coreSummary.ifBlank { blueprint.mainPremise },
            angleTag = "${genre.label} · Ep $safeEp/90",
            trendSource = "Master Blueprint 90 Menit (${aspectRatio.code})"
        )

        val dateLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val hydratedScenes = if (autoApproveForWorkspace) script.scenes else emptyList()
        val fullVo = if (autoApproveForWorkspace && hydratedScenes.isNotEmpty()) {
            hydratedScenes.filter { it.voEnabled && it.narasiVo.isNotBlank() }
                .joinToString("\n\n") { it.narasiVo.trim() }
                .ifBlank { hydratedScenes.joinToString("\n\n") { it.dialogAktor.ifBlank { it.voiceOverLine } } }
        } else {
            ""
        }
        val srt = if (autoApproveForWorkspace && hydratedScenes.isNotEmpty()) {
            TxtScriptParser.buildSrtFromScenes(hydratedScenes)
        } else {
            ""
        }
        val entity = ContentProjectEntity(
            cycleDateLabel = dateLabel,
            niche = preferencesStore.getEffectiveNiche(),
            currentStep = if (autoApproveForWorkspace && hydratedScenes.isNotEmpty()) 5 else 3,
            ideasJson = JsonMapper.ideasToJson(listOf(epIdea)),
            selectedIdeaId = epIdea.id,
            scriptJson = JsonMapper.scriptToJson(script),
            scenesJson = if (hydratedScenes.isNotEmpty()) JsonMapper.scenesToJson(hydratedScenes) else "[]",
            voiceOverText = fullVo,
            srtContent = srt,
            isScriptApproved = autoApproveForWorkspace && hydratedScenes.isNotEmpty()
        )
        val id = projectDao.insertProject(entity)
        return Result.success(activeProfile to entity.copy(id = id))
    }

    suspend fun insertCleanProjectPlaceholderForSwitch(
        niche: String = preferencesStore.getEffectiveNiche(),
        step: Int = 1
    ): ContentProjectEntity {
        val dateLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val entity = ContentProjectEntity(
            cycleDateLabel = dateLabel,
            niche = niche,
            currentStep = step.coerceIn(1, 8),
            ideasJson = "[]",
            selectedIdeaId = null,
            scriptJson = null,
            scenesJson = "[]",
            voiceOverText = "",
            srtContent = "",
            downloadedClipsJson = "[]",
            finalVideoUri = null,
            finalVideoFileName = null,
            captionsJson = "[]",
            isScriptApproved = false,
            isVideoApproved = false
        )
        val id = projectDao.insertProject(entity)
        return entity.copy(id = id)
    }

    fun markBlueprintEpisodeStatus(
        episodeNumber: Int,
        status: EpisodeProductionStatus
    ): MasterStoryBlueprint? {
        val blueprint = preferencesStore.masterStoryBlueprint ?: return null
        val updated = blueprint.copy(
            episodes = blueprint.episodes.map { ep ->
                if (ep.episodeNumber == episodeNumber) ep.copy(status = status) else ep
            }
        )
        preferencesStore.masterStoryBlueprint = updated
        return updated
    }

    suspend fun clearDramaProjectDraftForNewEpisode(project: ContentProjectEntity?): ContentProjectEntity? {
        if (project == null) return null
        val cleared = project.copy(
            ideasJson = "[]",
            selectedIdeaId = null,
            scriptJson = null,
            scenesJson = "[]",
            voiceOverText = "",
            srtContent = "",
            downloadedClipsJson = "[]",
            finalVideoUri = null,
            finalVideoFileName = null,
            captionsJson = "[]",
            isScriptApproved = false,
            isVideoApproved = false,
            currentStep = 3,
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(cleared)
        return cleared
    }

    suspend fun startDailyCycle(
        niche: String,
        trendingTopics: List<TrendingTopic>
    ): Result<ContentProjectEntity> {
        val recentInsights = analyticsDao.getTopRecentInsights()
        val goal = preferencesStore.contentGoal
        val effectiveSceneCount = if (goal == ContentGoal.DRAMA_SERIES) 6 else preferencesStore.selectedSceneCount
        val ideasResult = geminiService.generateDailyIdeas(
            niche = niche,
            contentGoal = goal,
            salesBrief = preferencesStore.getSalesBrief(),
            audienceTarget = preferencesStore.audienceTarget,
            sceneCount = effectiveSceneCount,
            trendingTopics = trendingTopics,
            recentIdeaHistory = preferencesStore.recentIdeaHistory,
            recentInsights = recentInsights,
            useDemoMode = preferencesStore.isDemoMode,
            aspectRatio = AspectRatioOption.fromCode(preferencesStore.selectedAspectRatio),
            storyGenre = preferencesStore.selectedGenre,
            dramaSeriesProfile = preferencesStore.dramaSeriesProfile
        )
        return ideasResult.map { ideas ->
            preferencesStore.recordRecentIdeas(ideas)
            val dateLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
            val entity = ContentProjectEntity(
                cycleDateLabel = dateLabel,
                niche = niche,
                currentStep = 2,
                ideasJson = JsonMapper.ideasToJson(ideas)
            )
            val id = projectDao.insertProject(entity)
            entity.copy(id = id)
        }
    }

    suspend fun clearActiveProjectScriptAndScenes(project: ContentProjectEntity): ContentProjectEntity {
        val cleared = project.copy(
            scriptJson = null,
            scenesJson = "[]",
            voiceOverText = "",
            srtContent = "",
            isScriptApproved = false,
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(cleared)
        return cleared
    }

    suspend fun selectIdeaAndDraftScript(
        project: ContentProjectEntity,
        idea: VideoIdea,
        trendingTopics: List<TrendingTopic> = emptyList(),
        revisionNote: String? = null,
        previousScriptSummary: String = "",
        isFreshRevision: Boolean = false,
        requestId: String = UUID.randomUUID().toString(),
        timestamp: Long = System.currentTimeMillis(),
        temperature: Double = 1.25
    ): Result<ContentProjectEntity> {
        val hasModel = !preferencesStore.modelPhotoUri.isNullOrBlank()
        val productCount = preferencesStore.productPhotoUris.size
        val goal = preferencesStore.contentGoal
        val effectiveSceneCount = if (goal == ContentGoal.DRAMA_SERIES) 6 else preferencesStore.selectedSceneCount

        if (isFreshRevision && goal == ContentGoal.DRAMA_SERIES) {
            val currentEp = preferencesStore.dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
            val currentExtras = preferencesStore.dramaSeriesProfile.includeBackgroundExtras
            preferencesStore.clearActiveEpisodeScriptCache()
            val dramaRes = geminiService.generateDramaScript(
                niche = project.niche,
                audienceTarget = preferencesStore.audienceTarget,
                idea = idea,
                revisionNote = revisionNote,
                trendingTopics = trendingTopics,
                recentIdeaHistory = preferencesStore.recentIdeaHistory,
                useDemoMode = preferencesStore.isDemoMode,
                hasModelPhoto = hasModel,
                aspectRatio = AspectRatioOption.fromCode(preferencesStore.selectedAspectRatio),
                storyGenre = preferencesStore.selectedGenre,
                dramaSeriesProfile = DramaSeriesProfile(
                    episodeNumber = currentEp,
                    includeBackgroundExtras = currentExtras
                ),
                previousScriptSummary = previousScriptSummary,
                requestId = requestId,
                timestamp = timestamp,
                temperature = temperature
            )
            return dramaRes.map { (freshProfile, script) ->
                val cliff = script.cliffhangerSummary.ifBlank {
                    script.scenes.lastOrNull()?.let {
                        it.dialogAktor.ifBlank { it.narasiVo.ifBlank { it.voiceOverLine } }
                    }.orEmpty()
                }
                val finalizedProfile = freshProfile.copy(lastCliffhangerSummary = cliff)
                preferencesStore.dramaSeriesProfile = finalizedProfile
                val refreshedIdea = idea.copy(
                    title = "${finalizedProfile.seriesTitle} — Episode ${finalizedProfile.episodeNumber}",
                    hookAngle = finalizedProfile.synopsis
                )
                preferencesStore.recordRecentIdeas(listOf(refreshedIdea))
                val updatedIdeas = JsonMapper.jsonToIdeas(project.ideasJson)
                    .map { if (it.id == idea.id) refreshedIdea else it }
                    .ifEmpty { listOf(refreshedIdea) }
                val updated = project.copy(
                    ideasJson = JsonMapper.ideasToJson(updatedIdeas),
                    selectedIdeaId = refreshedIdea.id,
                    scriptJson = JsonMapper.scriptToJson(script),
                    scenesJson = "[]",
                    currentStep = 4,
                    isScriptApproved = false,
                    updatedAt = System.currentTimeMillis()
                )
                projectDao.updateProject(updated)
                updated
            }
        }

        val scriptResult = geminiService.generateAndPolishScript(
            niche = project.niche,
            contentGoal = goal,
            salesBrief = preferencesStore.getSalesBrief(),
            audienceTarget = preferencesStore.audienceTarget,
            sceneCount = effectiveSceneCount,
            idea = idea,
            revisionNote = revisionNote,
            trendingTopics = trendingTopics,
            recentIdeaHistory = preferencesStore.recentIdeaHistory,
            useDemoMode = preferencesStore.isDemoMode,
            hasModelPhoto = hasModel,
            productPhotoCount = productCount,
            aspectRatio = AspectRatioOption.fromCode(preferencesStore.selectedAspectRatio),
            storyGenre = preferencesStore.selectedGenre,
            dramaSeriesProfile = preferencesStore.dramaSeriesProfile,
            previousScriptSummary = previousScriptSummary,
            requestId = requestId,
            timestamp = timestamp,
            temperature = temperature
        )
        return scriptResult.map { script ->
            if (goal == ContentGoal.DRAMA_SERIES) {
                val cliff = script.cliffhangerSummary.ifBlank {
                    script.scenes.lastOrNull()?.let {
                        it.dialogAktor.ifBlank { it.narasiVo.ifBlank { it.voiceOverLine } }
                    }.orEmpty()
                }
                if (cliff.isNotBlank()) {
                    preferencesStore.dramaSeriesProfile = preferencesStore.dramaSeriesProfile.copy(
                        lastCliffhangerSummary = cliff
                    )
                }
            }
            val updated = project.copy(
                selectedIdeaId = idea.id,
                scriptJson = JsonMapper.scriptToJson(script),
                scenesJson = "[]",
                currentStep = 4,
                isScriptApproved = false,
                updatedAt = System.currentTimeMillis()
            )
            projectDao.updateProject(updated)
            updated
        }
    }

    suspend fun updateScriptInProject(
        project: ContentProjectEntity,
        updatedScript: VideoScript
    ): ContentProjectEntity {
        val updated = project.copy(
            scriptJson = JsonMapper.scriptToJson(updatedScript),
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
        return updated
    }

    suspend fun getOrCreateActiveProject(): ContentProjectEntity {
        val existing = projectDao.getLatestProjectOnce()
        if (existing != null) return existing
        val dateLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val entity = ContentProjectEntity(
            cycleDateLabel = dateLabel,
            niche = preferencesStore.getEffectiveNiche(),
            currentStep = 3,
            ideasJson = "[]"
        )
        val id = projectDao.insertProject(entity)
        return entity.copy(id = id)
    }

    suspend fun importScenesAndScript(
        project: ContentProjectEntity,
        scenes: List<ScenePrompt>,
        script: VideoScript,
        dramaProfile: DramaSeriesProfile? = null
    ): ContentProjectEntity {
        if (dramaProfile != null && dramaProfile.seriesTitle.isNotBlank()) {
            preferencesStore.dramaSeriesProfile = dramaProfile
        }
        val fullVo = scenes.joinToString("\n\n") { it.dialogAktor.ifBlank { it.voiceOverLine } }
        val srt = TxtScriptParser.buildSrtFromScenes(scenes)
        val updated = project.copy(
            scriptJson = JsonMapper.scriptToJson(script),
            scenesJson = JsonMapper.scenesToJson(scenes),
            isScriptApproved = true,
            currentStep = 5,
            voiceOverText = fullVo,
            srtContent = srt,
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
        return updated
    }

    suspend fun approveScriptAndGenerateProduction(
        project: ContentProjectEntity,
        idea: VideoIdea,
        script: VideoScript
    ): Result<ContentProjectEntity> {
        val goal = preferencesStore.contentGoal
        val effectiveSceneCount = if (goal == ContentGoal.DRAMA_SERIES) 6 else preferencesStore.selectedSceneCount
        val prodResult = geminiService.generateProductionPack(
            niche = project.niche,
            contentGoal = goal,
            salesBrief = preferencesStore.getSalesBrief(),
            audienceTarget = preferencesStore.audienceTarget,
            sceneCount = effectiveSceneCount,
            idea = idea,
            script = script,
            useDemoMode = preferencesStore.isDemoMode,
            hasModelPhoto = !preferencesStore.modelPhotoUri.isNullOrBlank(),
            productPhotoCount = preferencesStore.productPhotoUris.size,
            aspectRatio = AspectRatioOption.fromCode(preferencesStore.selectedAspectRatio),
            storyGenre = preferencesStore.selectedGenre,
            dramaSeriesProfile = preferencesStore.dramaSeriesProfile
        )
        return prodResult.map { (scenes, srt) ->
            if (goal == ContentGoal.DRAMA_SERIES) {
                val cliff = script.cliffhangerSummary.ifBlank {
                    scenes.lastOrNull()?.let {
                        it.dialogAktor.ifBlank { it.narasiVo.ifBlank { it.voiceOverLine } }
                    }.orEmpty()
                }
                if (cliff.isNotBlank()) {
                    preferencesStore.dramaSeriesProfile = preferencesStore.dramaSeriesProfile.copy(
                        lastCliffhangerSummary = cliff
                    )
                }
            }
            val fullVo = if (goal == ContentGoal.DRAMA_SERIES) {
                scenes
                    .filter { it.voEnabled && it.narasiVo.isNotBlank() }
                    .joinToString("\n\n") { it.narasiVo.trim() }
            } else if (scenes.isNotEmpty()) {
                scenes.joinToString("\n\n") { it.voiceOverLine }
            } else {
                "${script.hook}\n\n${script.body}\n\n${script.cta}"
            }
            val updated = project.copy(
                isScriptApproved = true,
                currentStep = 5,
                scenesJson = JsonMapper.scenesToJson(scenes),
                voiceOverText = fullVo,
                srtContent = srt,
                updatedAt = System.currentTimeMillis()
            )
            projectDao.updateProject(updated)
            updated
        }
    }

    suspend fun addDownloadedClip(
        projectId: Long,
        clip: DownloadedClip
    ): ContentProjectEntity? {
        val project = projectDao.getProjectById(projectId) ?: return null
        val existing = JsonMapper.jsonToClips(project.downloadedClipsJson).toMutableList()
        existing.removeAll { it.sceneIndex == clip.sceneIndex && it.fileName == clip.fileName }
        existing.add(clip)
        val sorted = existing.sortedBy { it.sceneIndex }
        val updated = project.copy(
            downloadedClipsJson = JsonMapper.clipsToJson(sorted),
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
        return updated
    }

    suspend fun resetProjectClips(projectId: Long): ContentProjectEntity? {
        val project = projectDao.getProjectById(projectId) ?: return null
        val updated = project.copy(
            downloadedClipsJson = "[]",
            finalVideoUri = null,
            finalVideoFileName = null,
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
        return updated
    }

    suspend fun deleteAllActiveProjects() {
        projectDao.deleteAllProjects()
    }

    suspend fun saveFinalMergedVideo(
        projectId: Long,
        finalClip: DownloadedClip
    ): ContentProjectEntity? {
        val project = projectDao.getProjectById(projectId) ?: return null
        val updated = project.copy(
            finalVideoUri = finalClip.localUri,
            finalVideoFileName = finalClip.fileName,
            currentStep = 6,
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
        return updated
    }

    suspend fun goToStep(project: ContentProjectEntity, step: Int) {
        val updated = project.copy(
            currentStep = step.coerceIn(1, 8),
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
    }

    suspend fun approveVideoAndGenerateCaptions(
        project: ContentProjectEntity,
        idea: VideoIdea,
        script: VideoScript
    ): Result<ContentProjectEntity> {
        val captionsResult = geminiService.generateCaptions(
            niche = project.niche,
            contentGoal = preferencesStore.contentGoal,
            salesBrief = preferencesStore.getSalesBrief(),
            audienceTarget = preferencesStore.audienceTarget,
            idea = idea,
            script = script,
            useDemoMode = preferencesStore.isDemoMode,
            storyGenre = preferencesStore.selectedGenre,
            dramaSeriesProfile = preferencesStore.dramaSeriesProfile
        )
        return captionsResult.map { captions ->
            val updated = project.copy(
                isVideoApproved = true,
                currentStep = 7,
                captionsJson = JsonMapper.captionsToJson(captions),
                updatedAt = System.currentTimeMillis()
            )
            projectDao.updateProject(updated)
            updated
        }
    }

    suspend fun markPublishedAndAdvanceToAnalytics(project: ContentProjectEntity) {
        val updated = project.copy(
            isPublished = true,
            currentStep = 8,
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
    }

    suspend fun saveAnalyticsInsight(
        project: ContentProjectEntity,
        ideaTitle: String,
        views: Long,
        likes: Long,
        notes: String
    ) {
        analyticsDao.insertInsight(
            AnalyticsInsightEntity(
                projectId = project.id,
                niche = project.niche,
                ideaTitle = ideaTitle,
                views = views,
                likes = likes,
                notes = notes
            )
        )
    }
}
