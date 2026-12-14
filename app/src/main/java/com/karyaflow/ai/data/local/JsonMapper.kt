package com.karyaflow.ai.data.local

import com.karyaflow.ai.domain.model.CaptionOption
import com.karyaflow.ai.domain.model.DownloadedClip
import com.karyaflow.ai.domain.model.DramaEpisodeOutline
import com.karyaflow.ai.domain.model.EpisodeProductionStatus
import com.karyaflow.ai.domain.model.DramaCameraShot
import com.karyaflow.ai.domain.model.MasterStoryBlueprint
import com.karyaflow.ai.domain.model.MasterVisualAsset
import com.karyaflow.ai.domain.model.MasterVisualAssetType
import com.karyaflow.ai.domain.model.SavedDramaProjectSummary
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.StoryGenre
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.VideoScript
import com.karyaflow.ai.domain.model.resolveDramaActLabel
import org.json.JSONArray
import org.json.JSONObject

object JsonMapper {

    fun ideasToJson(ideas: List<VideoIdea>): String {
        val arr = JSONArray()
        ideas.forEach { idea ->
            arr.put(
                JSONObject().apply {
                    put("id", idea.id)
                    put("title", idea.title)
                    put("hookAngle", idea.hookAngle)
                    put("angleTag", idea.angleTag)
                    put("trendSource", idea.trendSource)
                }
            )
        }
        return arr.toString()
    }

    fun jsonToIdeas(json: String): List<VideoIdea> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        VideoIdea(
                            id = obj.optString("id", "idea_${i + 1}"),
                            title = obj.optString("title", ""),
                            hookAngle = obj.optString("hookAngle", ""),
                            angleTag = obj.optString("angleTag", "Viral"),
                            trendSource = obj.optString("trendSource", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun scriptToJson(script: VideoScript?): String? {
        if (script == null) return null
        return JSONObject().apply {
            put("hook", script.hook)
            put("body", script.body)
            put("cta", script.cta)
            put("selfCritiqueNote", script.selfCritiqueNote)
            put("estimatedSeconds", script.estimatedSeconds)
            put("masterVisualAnchor", script.masterVisualAnchor)
            put("cliffhangerSummary", script.cliffhangerSummary)
            put("seriesTitle", script.seriesTitle)
            put("episodeTitle", script.episodeTitle)
            put("scenes", JSONArray(scenesToJson(script.scenes)))
        }.toString()
    }

    fun jsonToScript(json: String?): VideoScript? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(json)
            val scenesArr = obj.optJSONArray("scenes")
            val parsedScenes = if (scenesArr != null) jsonToScenes(scenesArr.toString()) else emptyList()
            val fallbackSeconds = if (parsedScenes.isNotEmpty()) {
                parsedScenes.sumOf { it.durationSec.coerceAtLeast(5) }
            } else {
                30
            }
            VideoScript(
                hook = obj.optString("hook", ""),
                body = obj.optString("body", ""),
                cta = obj.optString("cta", ""),
                selfCritiqueNote = obj.optString("selfCritiqueNote", ""),
                estimatedSeconds = obj.optInt("estimatedSeconds", fallbackSeconds),
                scenes = parsedScenes,
                masterVisualAnchor = obj.optString("masterVisualAnchor", ""),
                cliffhangerSummary = obj.optString("cliffhangerSummary", ""),
                seriesTitle = obj.optString("seriesTitle", ""),
                episodeTitle = obj.optString("episodeTitle", "")
            )
        }.getOrNull()
    }

    fun scenesToJson(scenes: List<ScenePrompt>): String {
        val arr = JSONArray()
        scenes.forEach { scene ->
            val castArr = JSONArray().apply {
                scene.castInScene.filter { it.isNotBlank() }.forEach { put(it) }
            }
            arr.put(
                JSONObject().apply {
                    put("sceneIndex", scene.sceneIndex)
                    put("visualPrompt", scene.visualPrompt)
                    put("voiceOverLine", scene.voiceOverLine)
                    put("durationSec", scene.durationSec)
                    put("roleLabel", scene.roleLabel)
                    put("referenceType", scene.referenceType)
                    put("timeWindow", scene.timeWindow)
                    put("dialogAktor", scene.dialogAktor)
                    put("narasiVo", scene.narasiVo)
                    put("voEnabled", scene.voEnabled)
                    put("castInScene", castArr)
                    put("backgroundExtras", scene.backgroundExtras)
                    put("cameraShotLabel", scene.cameraShotLabel)
                }
            )
        }
        return arr.toString()
    }

    fun jsonToScenes(json: String): List<ScenePrompt> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val sceneNum = obj.optInt("sceneIndex", i + 1)
                    val dur = obj.optInt("durationSec", 5).coerceAtLeast(5)
                    val defaultWindow = defaultTimeWindow(sceneNum, dur)
                    val castArr = obj.optJSONArray("castInScene")
                    val castList = if (castArr != null) {
                        buildList {
                            for (c in 0 until castArr.length()) {
                                val name = castArr.optString(c).trim()
                                if (name.isNotBlank()) add(name)
                            }
                        }
                    } else {
                        emptyList()
                    }
                    val narasi = obj.optString("narasiVo", "")
                    val hasVoFlag = if (obj.has("voEnabled")) {
                        obj.optBoolean("voEnabled", false)
                    } else {
                        narasi.isNotBlank()
                    }
                    val rawCameraShot = obj.optString("cameraShotLabel", "").trim()
                    val resolvedCameraShot = if (rawCameraShot.isNotBlank()) {
                        rawCameraShot
                    } else if (dur >= 10) {
                        DramaCameraShot.resolveForScene(sceneNum).badgeLabel
                    } else {
                        ""
                    }
                    add(
                        ScenePrompt(
                            sceneIndex = sceneNum,
                            visualPrompt = obj.optString("visualPrompt", ""),
                            voiceOverLine = obj.optString("voiceOverLine", ""),
                            durationSec = dur,
                            roleLabel = obj.optString("roleLabel", ""),
                            referenceType = obj.optString("referenceType", ""),
                            timeWindow = obj.optString("timeWindow", "").ifBlank { defaultWindow },
                            dialogAktor = obj.optString("dialogAktor", ""),
                            narasiVo = narasi,
                            voEnabled = hasVoFlag,
                            castInScene = castList,
                            backgroundExtras = obj.optString("backgroundExtras", ""),
                            cameraShotLabel = resolvedCameraShot
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun defaultTimeWindow(sceneIndex: Int, durationSec: Int = 5): String {
        val dur = durationSec.coerceAtLeast(5)
        val start = ((sceneIndex - 1).coerceAtLeast(0)) * dur
        val end = start + dur
        return "${formatTime(start)} - ${formatTime(end)}"
    }

    private fun formatTime(totalSeconds: Int): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return String.format("%02d:%02d", mins, secs)
    }

    fun clipsToJson(clips: List<DownloadedClip>): String {
        val arr = JSONArray()
        clips.forEach { clip ->
            arr.put(
                JSONObject().apply {
                    put("sceneIndex", clip.sceneIndex)
                    put("fileName", clip.fileName)
                    put("localUri", clip.localUri)
                    put("localPath", clip.localPath)
                    put("driveBackedUp", clip.driveBackedUp)
                }
            )
        }
        return arr.toString()
    }

    fun jsonToClips(json: String): List<DownloadedClip> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        DownloadedClip(
                            sceneIndex = obj.optInt("sceneIndex", i + 1),
                            fileName = obj.optString("fileName", ""),
                            localUri = obj.optString("localUri", ""),
                            localPath = obj.optString("localPath", ""),
                            driveBackedUp = obj.optBoolean("driveBackedUp", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun captionsToJson(captions: List<CaptionOption>): String {
        val arr = JSONArray()
        captions.forEach { cap ->
            arr.put(
                JSONObject().apply {
                    put("label", cap.label)
                    put("caption", cap.caption)
                    put("hashtags", cap.hashtags)
                }
            )
        }
        return arr.toString()
    }

    fun jsonToCaptions(json: String): List<CaptionOption> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CaptionOption(
                            label = obj.optString("label", "Opsi ${i + 1}"),
                            caption = obj.optString("caption", ""),
                            hashtags = obj.optString("hashtags", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun masterBlueprintToJson(blueprint: MasterStoryBlueprint?): String {
        if (blueprint == null) return ""
        val castArr = JSONArray().apply {
            blueprint.castMembers.filter { it.isNotBlank() }.forEach { put(it.trim()) }
        }
        val locationsArr = JSONArray().apply {
            blueprint.locations.filter { it.isNotBlank() }.forEach { put(it.trim()) }
        }
        val assetsArr = JSONArray()
        blueprint.masterVisualAssets.forEach { asset ->
            val kwArr = JSONArray().apply {
                asset.keywords.filter { it.isNotBlank() }.forEach { put(it.trim()) }
            }
            assetsArr.put(
                JSONObject().apply {
                    put("id", asset.id)
                    put("assetType", asset.assetType.name)
                    put("title", asset.title)
                    put("subtitle", asset.subtitle)
                    put("storyboardPrompt", asset.storyboardPrompt)
                    put("localImagePath", asset.localImagePath)
                    put("keywords", kwArr)
                }
            )
        }
        val episodesArr = JSONArray()
        blueprint.episodes.forEach { ep ->
            episodesArr.put(
                JSONObject().apply {
                    put("episodeNumber", ep.episodeNumber)
                    put("episodeTitle", ep.episodeTitle)
                    put("actLabel", ep.actLabel.ifBlank { resolveDramaActLabel(ep.episodeNumber) })
                    put("coreSummary", ep.coreSummary)
                    put("cliffhanger", ep.cliffhanger)
                    put("status", ep.status.name)
                    val scriptStr = scriptToJson(ep.generatedScript)
                    if (!scriptStr.isNullOrBlank()) {
                        put("generatedScript", JSONObject(scriptStr))
                    }
                }
            )
        }
        return JSONObject().apply {
            put("seriesTitle", blueprint.seriesTitle)
            put("mainPremise", blueprint.mainPremise)
            put("characterBible", blueprint.characterBible)
            put("mainLocation", blueprint.mainLocation)
            put("locations", locationsArr)
            put("castMembers", castArr)
            put("masterVisualAssets", assetsArr)
            put("genreName", blueprint.genreName)
            put("totalEpisodes", blueprint.totalEpisodes)
            put("createdAtMillis", blueprint.createdAtMillis)
            put("episodes", episodesArr)
        }.toString()
    }

    fun jsonToMasterBlueprint(json: String?): MasterStoryBlueprint? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(json)
            val castArr = obj.optJSONArray("castMembers")
            val castList = if (castArr != null) {
                buildList {
                    for (i in 0 until castArr.length()) {
                        val c = castArr.optString(i).trim()
                        if (c.isNotBlank()) add(c)
                    }
                }
            } else {
                emptyList()
            }
            val locArr = obj.optJSONArray("locations")
            val locationsList = if (locArr != null) {
                buildList {
                    for (i in 0 until locArr.length()) {
                        val l = locArr.optString(i).trim()
                        if (l.isNotBlank()) add(l)
                    }
                }
            } else {
                emptyList()
            }
            val assetsArr = obj.optJSONArray("masterVisualAssets")
            val assetsList = if (assetsArr != null) {
                buildList {
                    for (i in 0 until assetsArr.length()) {
                        val aObj = assetsArr.optJSONObject(i) ?: continue
                        val kwArr = aObj.optJSONArray("keywords")
                        val kwList = if (kwArr != null) {
                            buildList {
                                for (k in 0 until kwArr.length()) {
                                    val kw = kwArr.optString(k).trim()
                                    if (kw.isNotBlank()) add(kw)
                                }
                            }
                        } else {
                            emptyList()
                        }
                        add(
                            MasterVisualAsset(
                                id = aObj.optString("id", "asset_${i + 1}"),
                                assetType = MasterVisualAssetType.fromName(aObj.optString("assetType")),
                                title = aObj.optString("title", "Aset Visual ${i + 1}"),
                                subtitle = aObj.optString("subtitle", ""),
                                storyboardPrompt = aObj.optString("storyboardPrompt", ""),
                                localImagePath = aObj.optString("localImagePath", ""),
                                keywords = kwList
                            )
                        )
                    }
                }
            } else {
                emptyList()
            }
            val episodesArr = obj.optJSONArray("episodes")
            val parsedEpisodes = if (episodesArr != null) {
                buildList {
                    for (i in 0 until episodesArr.length()) {
                        val epObj = episodesArr.getJSONObject(i)
                        val epNum = epObj.optInt("episodeNumber", i + 1).coerceAtLeast(1)
                        val scriptObj = epObj.optJSONObject("generatedScript")
                        val parsedScript = scriptObj?.let { jsonToScript(it.toString()) }
                        val rawStatus = epObj.optString("status", EpisodeProductionStatus.BELUM_DIBUAT.name)
                        val resolvedStatus = EpisodeProductionStatus.fromName(rawStatus)
                        add(
                            DramaEpisodeOutline(
                                episodeNumber = epNum,
                                episodeTitle = epObj.optString("episodeTitle", epObj.optString("title", "")).trim(),
                                actLabel = epObj.optString("actLabel", "").ifBlank { resolveDramaActLabel(epNum) },
                                coreSummary = epObj.optString("coreSummary", ""),
                                cliffhanger = epObj.optString("cliffhanger", ""),
                                status = if (parsedScript != null && resolvedStatus == EpisodeProductionStatus.BELUM_DIBUAT) {
                                    EpisodeProductionStatus.NASKAH_SIAP
                                } else {
                                    resolvedStatus
                                },
                                generatedScript = parsedScript
                            )
                        )
                    }
                }.sortedBy { it.episodeNumber }
            } else {
                emptyList()
            }
            MasterStoryBlueprint(
                seriesTitle = obj.optString("seriesTitle", ""),
                mainPremise = obj.optString("mainPremise", ""),
                characterBible = obj.optString("characterBible", ""),
                mainLocation = obj.optString("mainLocation", ""),
                locations = locationsList,
                castMembers = castList,
                masterVisualAssets = assetsList,
                genreName = obj.optString("genreName", StoryGenre.DRAMA_ID.name),
                totalEpisodes = obj.optInt("totalEpisodes", 90).coerceAtLeast(1),
                episodes = parsedEpisodes,
                createdAtMillis = obj.optLong("createdAtMillis", 0L)
            )
        }.getOrNull()
    }

    fun projectMetaToJson(meta: SavedDramaProjectSummary): String {
        val castArr = JSONArray().apply {
            meta.castMembers.filter { it.isNotBlank() }.forEach { put(it.trim()) }
        }
        return JSONObject().apply {
            put("projectId", meta.projectId)
            put("seriesTitle", meta.seriesTitle)
            put("genreName", meta.genreName)
            put("activeEpisodeNumber", meta.activeEpisodeNumber)
            put("mainPremise", meta.mainPremise)
            put("mainLocation", meta.mainLocation)
            put("castMembers", castArr)
            put("savedAssetCount", meta.savedAssetCount)
            put("totalAssetCount", meta.totalAssetCount)
            put("createdAtMillis", meta.createdAtMillis)
            put("updatedAtMillis", meta.updatedAtMillis)
        }.toString()
    }

    fun jsonToProjectMeta(json: String?): SavedDramaProjectSummary? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(json)
            val id = obj.optString("projectId", "").trim()
            if (id.isBlank()) return@runCatching null
            val castArr = obj.optJSONArray("castMembers")
            val castList = if (castArr != null) {
                buildList {
                    for (i in 0 until castArr.length()) {
                        val c = castArr.optString(i).trim()
                        if (c.isNotBlank()) add(c)
                    }
                }
            } else {
                emptyList()
            }
            SavedDramaProjectSummary(
                projectId = id,
                seriesTitle = obj.optString("seriesTitle", ""),
                genreName = obj.optString("genreName", StoryGenre.DRAMA_ID.name),
                activeEpisodeNumber = obj.optInt("activeEpisodeNumber", 1).coerceAtLeast(1),
                mainPremise = obj.optString("mainPremise", ""),
                mainLocation = obj.optString("mainLocation", ""),
                castMembers = castList,
                savedAssetCount = obj.optInt("savedAssetCount", 0),
                totalAssetCount = obj.optInt("totalAssetCount", 0),
                createdAtMillis = obj.optLong("createdAtMillis", 0L),
                updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
            )
        }.getOrNull()
    }
}
