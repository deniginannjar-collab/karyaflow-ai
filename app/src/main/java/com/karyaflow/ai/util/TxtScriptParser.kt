package com.karyaflow.ai.util

import com.karyaflow.ai.domain.model.DramaCameraShot
import com.karyaflow.ai.domain.model.DramaSeriesProfile
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.VideoScript
import com.karyaflow.ai.domain.model.resolveGlobalSceneNumber
import java.util.Locale

data class ParsedTxtResult(
    val script: VideoScript,
    val scenes: List<ScenePrompt>,
    val dramaProfile: DramaSeriesProfile? = null
)

object TxtScriptParser {

    fun parseTxtToScenes(rawText: String): ParsedTxtResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Isi file .txt kosong.")
        }

        // 1. Extract Drama Series Title / Profile metadata if present
        val titleMatch = Regex("""(?im)^===+\s*([^\n\r=]+?)(?:\s*\((?:EPISODE|EP)?\s*(\d+)[^)\n\r]*\))?\s*===+""").find(trimmed)
            ?: Regex("""(?im)^(?:Judul Serial|Judul Drama|Series Title|Judul|Title)\s*[:=]\s*([^\n\r]+)""").find(trimmed)
        val extractedTitle = titleMatch?.groupValues?.get(1)?.trim().orEmpty()
        val extractedEpNum = titleMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 1

        val locMatch = Regex("""(?im)^(?:Lokasi(?: Utama| Tetap)?|Main Location|Location)\s*[:=]\s*([^\n\r]+)""").find(trimmed)
        val extractedLocation = locMatch?.groupValues?.get(1)?.trim().orEmpty()

        val castMatch = Regex("""(?im)^(?:Karakter|Cast(?: Members)?)\s*[:=]\s*([^\n\r]+)""").find(trimmed)
        val extractedCast = castMatch?.groupValues?.get(1)?.split(",", ";")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()

        val bibleStartIdx = trimmed.indexOf("[CHARACTER BIBLE]", ignoreCase = true)
        val extractedBible = if (bibleStartIdx >= 0) {
            val afterBible = trimmed.substring(bibleStartIdx + "[CHARACTER BIBLE]".length)
            val nextSection = listOfNotNull(
                afterBible.indexOf("[RINGKASAN ALUR", ignoreCase = true).takeIf { it >= 0 },
                afterBible.indexOf("[MASTER STORY BLUEPRINT", ignoreCase = true).takeIf { it >= 0 },
                afterBible.indexOf("[ADEGAN", ignoreCase = true).takeIf { it >= 0 },
                afterBible.indexOf("[SCENE", ignoreCase = true).takeIf { it >= 0 },
                Regex("""(?im)(?:ADEGAN|SCENE)\s*\d+\b""").find(afterBible)?.range?.first,
                afterBible.indexOf("----").takeIf { it >= 0 }
            ).minOrNull() ?: afterBible.length
            afterBible.substring(0, nextSection).trim()
        } else {
            ""
        }

        // 2. Identify Scene Blocks with flexible regex
        // Matches: [ADEGAN 1], [SCENE 1], ADEGAN 1:, Scene 1 -, ### Scene 1, or starting line with "1. "
        val sceneHeaderRegex = Regex(
            """(?im)(?:^|\n)\s*(?:[-=]{3,}\s*)?(?:\[\s*(?:ADEGAN|SCENE)\s*(\d+)\s*\]|(?:ADEGAN|SCENE)\s*(\d+)(?:\s*[:.\-–]|$)|\b(?:Adegan|Scene)\s*(\d+)\b[:\s\-–]|(?<=\n)\s*(\d+)\.\s+)"""
        )

        val matches = sceneHeaderRegex.findAll(trimmed).toList()
        val rawSceneBlocks = mutableListOf<Pair<Int, String>>()

        if (matches.isNotEmpty()) {
            for (i in matches.indices) {
                val match = matches[i]
                val sceneNum = match.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.toIntOrNull() ?: (i + 1)
                val startIndex = match.range.last + 1
                val endIndex = if (i + 1 < matches.size) matches[i + 1].range.first else trimmed.length
                val blockContent = trimmed.substring(startIndex, endIndex).trim()
                if (blockContent.isNotBlank()) {
                    rawSceneBlocks.add(sceneNum to blockContent)
                }
            }
        } else {
            // Fallback: split by double newlines (\n\s*\n+)
            val paragraphs = trimmed.split(Regex("""\n\s*\n+"""))
                .map { it.trim() }
                .filter { it.isNotBlank() }

            var sceneIdx = 1
            for (para in paragraphs) {
                if (para.startsWith("===") ||
                    para.startsWith("[CHARACTER BIBLE]", ignoreCase = true) ||
                    para.startsWith("[MASTER STORY BLUEPRINT", ignoreCase = true) ||
                    para.startsWith("[RINGKASAN ALUR", ignoreCase = true)
                ) {
                    continue
                }
                rawSceneBlocks.add(sceneIdx to para)
                sceneIdx++
            }
        }

        if (rawSceneBlocks.isEmpty()) {
            throw IllegalArgumentException("Tidak dapat menemukan adegan di dalam file .txt.")
        }

        // 3. Parse each Scene Block
        val parsedScenes = mutableListOf<ScenePrompt>()
        val isDramaText = trimmed.contains("drama", ignoreCase = true) ||
            trimmed.contains("9:16", ignoreCase = true) ||
            trimmed.contains("10s", ignoreCase = true) ||
            trimmed.contains("10-second", ignoreCase = true) ||
            trimmed.contains("adegan", ignoreCase = true) ||
            rawSceneBlocks.size == 6

        val firstRawSceneNum = rawSceneBlocks.firstOrNull()?.first ?: 1
        val resolvedEpNum = if (extractedEpNum > 1) {
            extractedEpNum
        } else if (isDramaText && firstRawSceneNum >= 7) {
            ((firstRawSceneNum - 1) / 6) + 1
        } else {
            1
        }

        val defaultSec = if (isDramaText) 10 else 5

        for ((_, block) in rawSceneBlocks) {
            val sceneNumber = parsedScenes.size + 1
            val globalSceneNum = resolveGlobalSceneNumber(sceneNumber, resolvedEpNum, isDramaText)

            // Duration: check if block states "10s", "10 detik", "5s"
            val durMatch = Regex("""(?i)\b(\d+)\s*(?:s|sec|detik)\b""").find(block)
            val sceneSec = durMatch?.groupValues?.get(1)?.toIntOrNull() ?: defaultSec

            // Cast in scene
            val sceneCastMatch = Regex("""(?im)^(?:Karakter|Cast)\s*[:=]\s*([^\n\r]+)""").find(block)
            val sceneCast = sceneCastMatch?.groupValues?.get(1)?.split(",", ";")?.map { it.trim() }?.filter { it.isNotBlank() }
                ?: extractedCast

            // Dialogue / VO line
            val dialogMatch = Regex("""(?im)^(?:Dialog(?: Aktor)?|Voice-?Over|VO|Teks Voice-Over|Spoken Line)\s*[:=]\s*([^\n\r]+)""").find(block)
            val explicitDialog = dialogMatch?.groupValues?.get(1)?.trim()

            // Visual Prompt
            val vpMatch = Regex("""(?im)^(?:Prompt Visual(?: Meta AI)?|Visual Prompt|Prompt Visual|Visual)\s*[:=]\s*([\s\S]+)$""").find(block)
            var extractedVp = vpMatch?.groupValues?.get(1)?.trim()

            // If no explicit Visual Prompt tag
            if (extractedVp.isNullOrBlank()) {
                extractedVp = if (explicitDialog != null && dialogMatch != null) {
                    val withoutDialog = block.removeRange(dialogMatch.range).trim()
                    if (sceneCastMatch != null) {
                        withoutDialog.removeRange(sceneCastMatch.range).trim()
                    } else {
                        withoutDialog
                    }
                } else {
                    block
                }
            }

            // Remove trailing divider lines like "----"
            extractedVp = extractedVp.replace(Regex("""(?m)^[-=]{3,}\s*$"""), "").trim()

            // Dialogue fallback: extract quote inside text
            val finalDialog = explicitDialog ?: run {
                val quoteMatch = Regex("""(?i)(?:says in Indonesian|berkata|bilang|mengatakan|says|dialog)\s*[:=]?\s*["“]([^"”]+)["”]""").find(block)
                    ?: Regex("""["“]([^"”]{4,200})["”]""").find(block)
                quoteMatch?.groupValues?.get(1)?.trim().orEmpty()
            }

            val finalVp = extractedVp.ifBlank {
                "Scene $sceneNumber cinematic motion shot"
            }

            val startSec = (sceneNumber - 1) * sceneSec
            val endSec = sceneNumber * sceneSec
            val timeWindow = String.format(Locale.US, "%02d:%02d - %02d:%02d", startSec / 60, startSec % 60, endSec / 60, endSec % 60)

            parsedScenes.add(
                ScenePrompt(
                    sceneIndex = sceneNumber,
                    visualPrompt = finalVp,
                    voiceOverLine = finalDialog.ifBlank { "Scene $sceneNumber visual action" },
                    durationSec = sceneSec,
                    roleLabel = "Adegan $globalSceneNum",
                    referenceType = if (sceneNumber <= 1) "model" else "last_frame",
                    timeWindow = timeWindow,
                    dialogAktor = finalDialog,
                    narasiVo = "",
                    voEnabled = false,
                    castInScene = sceneCast,
                    backgroundExtras = "",
                    cameraShotLabel = if (isDramaText) DramaCameraShot.resolveForScene(sceneNumber).badgeLabel else ""
                )
            )
        }

        val hookText = parsedScenes.firstOrNull()?.dialogAktor.orEmpty().ifBlank { parsedScenes.firstOrNull()?.voiceOverLine.orEmpty() }
        val bodyText = parsedScenes.drop(1).dropLast(1).joinToString(" ") { it.dialogAktor.ifBlank { it.voiceOverLine } }
        val ctaText = parsedScenes.lastOrNull()?.dialogAktor.orEmpty().ifBlank { parsedScenes.lastOrNull()?.voiceOverLine.orEmpty() }
        val totalSec = parsedScenes.sumOf { it.durationSec }

        val script = VideoScript(
            hook = hookText,
            body = bodyText,
            cta = ctaText,
            selfCritiqueNote = "Naskah berhasil diimpor dari file .txt (${parsedScenes.size} adegan, ${totalSec}s).",
            estimatedSeconds = totalSec,
            scenes = parsedScenes,
            masterVisualAnchor = extractedBible.ifBlank {
                if (extractedTitle.isNotBlank()) "Title: $extractedTitle. Cast: ${extractedCast.joinToString(", ")}" else ""
            },
            cliffhangerSummary = ctaText
        )

        val dramaProfile = if (isDramaText || extractedTitle.isNotBlank() || extractedBible.isNotBlank()) {
            DramaSeriesProfile(
                seriesTitle = extractedTitle.ifBlank { "Drama Series" },
                episodeNumber = resolvedEpNum,
                synopsis = hookText,
                characterBible = extractedBible,
                lastCliffhangerSummary = ctaText,
                mainLocation = extractedLocation,
                castMembers = extractedCast,
                includeBackgroundExtras = false
            )
        } else {
            null
        }

        return ParsedTxtResult(
            script = script,
            scenes = parsedScenes,
            dramaProfile = dramaProfile
        )
    }

    fun buildSrtFromScenes(scenes: List<ScenePrompt>): String {
        var currentSec = 0
        val sb = StringBuilder()
        scenes.forEachIndexed { idx, scene ->
            val startStr = formatSrtTime(currentSec)
            currentSec += scene.durationSec.coerceAtLeast(5)
            val endStr = formatSrtTime(currentSec)
            val line = when {
                scene.voEnabled && scene.narasiVo.isNotBlank() -> scene.narasiVo
                scene.dialogAktor.isNotBlank() -> scene.dialogAktor
                else -> scene.voiceOverLine
            }
            sb.appendLine("${idx + 1}")
            sb.appendLine("$startStr --> $endStr")
            sb.appendLine(line)
            sb.appendLine()
        }
        return sb.toString().trim()
    }

    private fun formatSrtTime(totalSeconds: Int): String {
        val hrs = totalSeconds / 3600
        val mins = (totalSeconds % 3600) / 60
        val secs = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d:%02d,000", hrs, mins, secs)
    }
}
