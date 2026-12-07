package com.karyaflow.ai.data.local

import com.karyaflow.ai.domain.model.CaptionOption
import com.karyaflow.ai.domain.model.DownloadedClip
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.VideoScript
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
                            angleTag = obj.optString("angleTag", "Viral")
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
            put("scenes", JSONArray(scenesToJson(script.scenes)))
        }.toString()
    }

    fun jsonToScript(json: String?): VideoScript? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(json)
            val scenesArr = obj.optJSONArray("scenes")
            val parsedScenes = if (scenesArr != null) jsonToScenes(scenesArr.toString()) else emptyList()
            VideoScript(
                hook = obj.optString("hook", ""),
                body = obj.optString("body", ""),
                cta = obj.optString("cta", ""),
                selfCritiqueNote = obj.optString("selfCritiqueNote", ""),
                estimatedSeconds = obj.optInt("estimatedSeconds", 30),
                scenes = parsedScenes,
                masterVisualAnchor = obj.optString("masterVisualAnchor", "")
            )
        }.getOrNull()
    }

    fun scenesToJson(scenes: List<ScenePrompt>): String {
        val arr = JSONArray()
        scenes.forEach { scene ->
            arr.put(
                JSONObject().apply {
                    put("sceneIndex", scene.sceneIndex)
                    put("visualPrompt", scene.visualPrompt)
                    put("voiceOverLine", scene.voiceOverLine)
                    put("durationSec", scene.durationSec)
                    put("roleLabel", scene.roleLabel)
                    put("referenceType", scene.referenceType)
                    put("timeWindow", scene.timeWindow)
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
                    val defaultWindow = defaultTimeWindow(sceneNum)
                    add(
                        ScenePrompt(
                            sceneIndex = sceneNum,
                            visualPrompt = obj.optString("visualPrompt", ""),
                            voiceOverLine = obj.optString("voiceOverLine", ""),
                            durationSec = obj.optInt("durationSec", 5),
                            roleLabel = obj.optString("roleLabel", ""),
                            referenceType = obj.optString("referenceType", ""),
                            timeWindow = obj.optString("timeWindow", "").ifBlank { defaultWindow }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun defaultTimeWindow(sceneIndex: Int): String {
        val start = ((sceneIndex - 1).coerceAtLeast(0)) * 5
        val end = start + 5
        return String.format("00:%02d - 00:%02d", start, end)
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
}
