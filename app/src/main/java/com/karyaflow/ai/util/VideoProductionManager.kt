package com.karyaflow.ai.util

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaScannerConnection
import android.net.Uri
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.google.common.collect.ImmutableList
import com.karyaflow.ai.data.remote.GeminiService
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.DownloadedClip
import com.karyaflow.ai.domain.model.GeminiVoiceOption
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.SocialPlatform
import com.karyaflow.ai.domain.model.StoryGenre
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class VideoProductionManager(private val context: Context) {

    private val downloadManager =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private val pendingDownloads = ConcurrentHashMap<Long, PendingDownload>()

    data class PendingDownload(
        val projectId: Long,
        val sceneIndex: Int,
        val fileName: String,
        val driveTreeUri: String?,
        val onComplete: (DownloadedClip) -> Unit,
        val onFailure: ((String) -> Unit)? = null
    )

    private var receiverRegistered = false

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            val pending = pendingDownloads.remove(id) ?: return

            var status = -1
            var reason = -1
            runCatching {
                val query = DownloadManager.Query().setFilterById(id)
                downloadManager.query(query)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        if (statusIdx >= 0) status = cursor.getInt(statusIdx)
                        val reasonIdx = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                        if (reasonIdx >= 0) reason = cursor.getInt(reasonIdx)
                    }
                }
            }

            if (status != DownloadManager.STATUS_SUCCESSFUL) {
                pending.onFailure?.invoke("Gagal mengunduh klip Scene ${pending.sceneIndex} dari Meta AI (kode $reason).")
                return
            }

            val fileUri = downloadManager.getUriForDownloadedFile(id)
            if (fileUri == null) {
                pending.onFailure?.invoke("File video Scene ${pending.sceneIndex} tidak ditemukan setelah unduhan.")
                return
            }

            var backedUp = false
            if (!pending.driveTreeUri.isNullOrBlank()) {
                backedUp = copyUriToDocumentTree(
                    sourceUri = fileUri,
                    treeUriString = pending.driveTreeUri,
                    fileName = pending.fileName
                )
            }

            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val folder = File(publicDir, "KARYAFLOW_AI")
            val localFile = File(folder, pending.fileName)

            if (!localFile.exists() && folder.exists()) {
                val base = pending.fileName.removeSuffix(".mp4")
                val dupFile = folder.listFiles()?.firstOrNull { it.name.startsWith("$base-") && it.name.endsWith(".mp4") }
                if (dupFile != null) {
                    dupFile.renameTo(localFile)
                }
            }

            pending.onComplete(
                DownloadedClip(
                    sceneIndex = pending.sceneIndex,
                    fileName = pending.fileName,
                    localUri = fileUri.toString(),
                    localPath = localFile.absolutePath,
                    driveBackedUp = backedUp
                )
            )
        }
    }

    fun registerReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        ContextCompat.registerReceiver(
            context,
            downloadReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        receiverRegistered = true
    }

    fun unregisterReceiver() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(downloadReceiver) }
        receiverRegistered = false
    }

    fun enqueueMetaAiDownload(
        projectId: Long,
        sceneIndex: Int,
        videoUrl: String,
        driveTreeUri: String?,
        aspectRatioCode: String = "9:16",
        sceneDurationSec: Int = 5,
        onComplete: (DownloadedClip) -> Unit,
        onFailure: ((String) -> Unit)? = null
    ): Result<String> {
        val parsed = runCatching { Uri.parse(videoUrl) }.getOrNull()
        val scheme = parsed?.scheme?.lowercase(Locale.ROOT)
        if (parsed == null || (scheme != "https" && scheme != "http")) {
            return Result.failure(IllegalArgumentException("URL video tidak valid: $videoUrl"))
        }

        val safeIndex = sceneIndex.coerceIn(1, 12)
        val fileName = "karyaflow_scene_$safeIndex.mp4"
        deleteExistingSceneClip(fileName)

        val request = DownloadManager.Request(parsed)
            .setTitle("KARYAFLOW AI • Scene $safeIndex (${sceneDurationSec}s)")
            .setDescription("Mengunduh klip asli $sceneDurationSec detik ($aspectRatioCode)")
            .setMimeType("video/mp4")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(
                Environment.DIRECTORY_MOVIES,
                "KARYAFLOW_AI/$fileName"
            )
        runCatching {
            android.webkit.CookieManager.getInstance().getCookie(videoUrl)
                ?.takeIf { it.isNotBlank() }
                ?.let { request.addRequestHeader("Cookie", it) }
        }

        val downloadId = downloadManager.enqueue(request)
        pendingDownloads[downloadId] = PendingDownload(
            projectId = projectId,
            sceneIndex = safeIndex,
            fileName = fileName,
            driveTreeUri = driveTreeUri,
            onComplete = onComplete,
            onFailure = onFailure
        )
        return Result.success(fileName)
    }

    suspend fun saveBase64SceneClip(
        sceneIndex: Int,
        dataUrl: String,
        driveTreeUri: String?,
        onComplete: (DownloadedClip) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base64Part = dataUrl.substringAfter("base64,", "")
            require(base64Part.isNotBlank()) { "Data video blob kosong." }
            val bytes = android.util.Base64.decode(base64Part, android.util.Base64.DEFAULT)
            val safeIndex = sceneIndex.coerceIn(1, 12)
            val fileName = "karyaflow_scene_$safeIndex.mp4"
            deleteExistingSceneClip(fileName)

            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val folder = File(publicDir, "KARYAFLOW_AI")
            if (!folder.exists()) folder.mkdirs()
            val outFile = File(folder, fileName)
            FileOutputStream(outFile).use { it.write(bytes) }

            val fileUri = Uri.fromFile(outFile)
            var backedUp = false
            if (!driveTreeUri.isNullOrBlank()) {
                backedUp = copyUriToDocumentTree(
                    sourceUri = fileUri,
                    treeUriString = driveTreeUri,
                    fileName = fileName
                )
            }

            withContext(Dispatchers.Main) {
                onComplete(
                    DownloadedClip(
                        sceneIndex = safeIndex,
                        fileName = fileName,
                        localUri = fileUri.toString(),
                        localPath = outFile.absolutePath,
                        driveBackedUp = backedUp
                    )
                )
            }
            fileName
        }
    }

    private fun deleteExistingSceneClip(fileName: String) {
        runCatching {
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val folder = File(publicDir, "KARYAFLOW_AI")
            val baseName = fileName.removeSuffix(".mp4")
            if (folder.exists() && folder.isDirectory) {
                folder.listFiles()?.forEach { file ->
                    if (file.name == fileName || (file.name.startsWith("$baseName-") && file.name.endsWith(".mp4"))) {
                        file.delete()
                    }
                }
            }
            val selection = "${MediaStore.Video.Media.DISPLAY_NAME} = ? OR ${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            context.contentResolver.delete(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                selection,
                arrayOf(fileName, "$baseName-%")
            )
        }
    }

    fun resetProductionFiles(includeFinalOutputs: Boolean = false): Int {
        val pendingIds = pendingDownloads.keys.toList()
        pendingDownloads.clear()
        pendingIds.forEach { dlId ->
            runCatching { downloadManager.remove(dlId) }
        }
        var deletedCount = 0

        fun shouldDeleteMediaFile(fileName: String, allowFinalAndAllTemp: Boolean): Boolean {
            val lower = fileName.lowercase(Locale.US)
            val isSceneClip = (lower.startsWith("karyaflow_scene_") || lower.startsWith("scene_")) &&
                lower.endsWith(".mp4")
            val isLastFrame = lower == "last_frame.jpg" || lower == "scene1_ref_frame.jpg"
            val isFinalOutput = allowFinalAndAllTemp &&
                lower.startsWith("final_") &&
                lower.endsWith(".mp4")
            val isTempAudio = allowFinalAndAllTemp &&
                (lower.endsWith(".wav") || lower.endsWith(".m4a"))
            val isAppTempMedia = allowFinalAndAllTemp &&
                (lower.startsWith("karyaflow_") || lower.startsWith("tts_")) &&
                (lower.endsWith(".mp4") || lower.endsWith(".wav") || lower.endsWith(".m4a"))
            return isSceneClip || isLastFrame || isFinalOutput || isTempAudio || isAppTempMedia
        }

        fun deleteMatchingMediaRecursive(dir: File, allowFinalAndAllTemp: Boolean, isAppPrivateDir: Boolean): Int {
            if (!dir.exists() || !dir.isDirectory) return 0
            var removed = 0
            val skippedPrivateSubdirs = setOf("databases", "shared_prefs", "no_backup", "code_cache", "app_webview", "webview")
            dir.listFiles()?.forEach { child ->
                if (child.isDirectory) {
                    val dirLower = child.name.lowercase(Locale.US)
                    if (!isAppPrivateDir || !skippedPrivateSubdirs.any { dirLower.contains(it) }) {
                        removed += deleteMatchingMediaRecursive(child, allowFinalAndAllTemp, isAppPrivateDir)
                    }
                } else if (child.isFile) {
                    val name = child.name
                    val matchesPrivateMp4 = isAppPrivateDir && allowFinalAndAllTemp && name.endsWith(".mp4", ignoreCase = true)
                    if ((matchesPrivateMp4 || shouldDeleteMediaFile(name, allowFinalAndAllTemp)) && child.delete()) {
                        removed++
                    }
                }
            }
            return removed
        }

        runCatching {
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            listOf(
                File(publicDir, "KARYAFLOW_AI"),
                File(publicDir, "KaryaFlow")
            ).forEach { folder ->
                deletedCount += deleteMatchingMediaRecursive(folder, includeFinalOutputs, isAppPrivateDir = false)
            }

            val sceneSelection = "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ? OR ${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            deletedCount += context.contentResolver.delete(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                sceneSelection,
                arrayOf("karyaflow_scene_%", "scene_%")
            )
            if (includeFinalOutputs) {
                val finalSelection = "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ? OR ${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
                deletedCount += context.contentResolver.delete(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    finalSelection,
                    arrayOf("FINAL_%", "final_%")
                )
            }
        }

        runCatching {
            deletedCount += deleteMatchingMediaRecursive(context.cacheDir, includeFinalOutputs, isAppPrivateDir = true)
            deletedCount += deleteMatchingMediaRecursive(context.filesDir, includeFinalOutputs, isAppPrivateDir = true)
        }
        return deletedCount
    }

    fun extractLastFrame(sceneIndex: Int, fallbackUri: Uri? = null): File? {
        return runCatching {
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val folder = File(publicDir, "KARYAFLOW_AI")
            val videoFile = File(folder, "karyaflow_scene_$sceneIndex.mp4")

            val retriever = MediaMetadataRetriever()
            try {
                when {
                    videoFile.exists() && videoFile.length() > 0L -> {
                        retriever.setDataSource(videoFile.absolutePath)
                    }
                    fallbackUri != null -> {
                        retriever.setDataSource(context, fallbackUri)
                    }
                    else -> return null
                }

                val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                val durationMs = durationStr?.toLongOrNull() ?: 5000L
                val targetTimeUs = ((durationMs * 1000L) - 100_000L).coerceAtLeast(0L)
                val bitmap = retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(targetTimeUs)

                if (bitmap != null) {
                    if (!folder.exists()) folder.mkdirs()
                    val outJpg = File(folder, "last_frame.jpg")
                    if (outJpg.exists()) outJpg.delete()
                    FileOutputStream(outJpg).use { fos ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                    }
                    outJpg
                } else {
                    null
                }
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    }

    fun getLastFrameFile(): File? {
        val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val file = File(File(publicDir, "KARYAFLOW_AI"), "last_frame.jpg")
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun getLastFrameUri(): Uri? {
        val file = getLastFrameFile() ?: return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrElse {
            Uri.fromFile(file)
        }
    }

    fun getScene1ReferenceFrameFile(): File? {
        val file = File(context.filesDir, "scene1_ref_frame.jpg")
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun extractScene1ReferenceFrame(
        clipUri: Uri? = null,
        localPath: String? = null
    ): File? {
        return runCatching {
            val primaryFlowFile = File(context.filesDir, "scene_1.mp4")
            val legacyFlowFile = File(context.filesDir, "scene_1_flow.mp4")
            val pathFile = localPath?.takeIf { it.isNotBlank() }?.let { File(it) }
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val moviesScene1 = File(File(publicDir, "KARYAFLOW_AI"), "karyaflow_scene_1.mp4")

            val retriever = MediaMetadataRetriever()
            try {
                when {
                    primaryFlowFile.exists() && primaryFlowFile.length() > 10_000L -> {
                        retriever.setDataSource(primaryFlowFile.absolutePath)
                    }
                    legacyFlowFile.exists() && legacyFlowFile.length() > 10_000L -> {
                        retriever.setDataSource(legacyFlowFile.absolutePath)
                    }
                    pathFile != null && pathFile.exists() && pathFile.length() > 10_000L -> {
                        retriever.setDataSource(pathFile.absolutePath)
                    }
                    clipUri != null -> {
                        retriever.setDataSource(context, clipUri)
                    }
                    moviesScene1.exists() && moviesScene1.length() > 10_000L -> {
                        retriever.setDataSource(moviesScene1.absolutePath)
                    }
                    else -> return null
                }

                val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                val durationMs = durationStr?.toLongOrNull() ?: 6000L
                val targetMs = when {
                    durationMs >= 7500L -> (durationMs - 1500L).coerceAtMost(6000L.coerceAtLeast(durationMs - 1500L))
                    durationMs > 2000L -> (durationMs - 1500L).coerceAtLeast(durationMs / 2L)
                    else -> (durationMs / 2L).coerceAtLeast(0L)
                }
                val targetTimeUs = targetMs * 1000L
                val bitmap = retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(targetTimeUs)

                if (bitmap != null) {
                    val outJpg = File(context.filesDir, "scene1_ref_frame.jpg")
                    if (outJpg.exists()) outJpg.delete()
                    FileOutputStream(outJpg).use { fos ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos)
                    }
                    runCatching { bitmap.recycle() }
                    outJpg
                } else {
                    null
                }
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    }

    suspend fun synthesizeVoiceOverWav(
        voiceOverText: String,
        audienceTarget: AudienceTarget = AudienceTarget.INDONESIA,
        voiceOption: GeminiVoiceOption = GeminiVoiceOption.AOEDE,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        geminiService: GeminiService? = null,
        useDemoMode: Boolean = false
    ): File? {
        if (voiceOverText.isBlank()) return null
        val outFile = File(context.cacheDir, "karyaflow_vo_${System.currentTimeMillis()}.wav")
        if (outFile.exists()) outFile.delete()

        if (!useDemoMode && geminiService != null && geminiService.hasApiKey) {
            val geminiRes = withTimeoutOrNull(45_000L) {
                geminiService.synthesizeGeminiTtsWav(
                    voiceOverText = voiceOverText,
                    audienceTarget = audienceTarget,
                    voiceOption = voiceOption,
                    outFile = outFile,
                    storyGenre = storyGenre
                )
            }
            if (geminiRes?.isSuccess == true && outFile.exists() && outFile.length() > 44L) {
                return outFile
            }
            runCatching { if (outFile.exists()) outFile.delete() }
        }

        val clauses = splitNarrationClausesWithPauses(voiceOverText)
        if (clauses.isEmpty()) return null

        val segPrefix = "karyaflow_tts_seg_${System.currentTimeMillis()}"
        val tempClauseFiles = if (clauses.size > 1) {
            clauses.indices.map { idx -> File(context.cacheDir, "${segPrefix}_$idx.wav") }
        } else {
            emptyList()
        }

        val success = withTimeoutOrNull(35_000L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    var ttsInstance: TextToSpeech? = null
                    ttsInstance = TextToSpeech(context.applicationContext) { status ->
                        val engine = ttsInstance
                        if (status != TextToSpeech.SUCCESS || engine == null) {
                            runCatching { engine?.shutdown() }
                            if (cont.isActive) cont.resume(false)
                            return@TextToSpeech
                        }

                        configureNaturalTtsEngine(engine, audienceTarget, voiceOption)

                        if (clauses.size <= 1) {
                            val utteranceId = "karyaflow_tts_export_${System.currentTimeMillis()}"
                            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(id: String?) = Unit

                                override fun onDone(id: String?) {
                                    if (id == utteranceId) {
                                        runCatching { engine.shutdown() }
                                        if (cont.isActive) {
                                            cont.resume(outFile.exists() && outFile.length() > 0L)
                                        }
                                    }
                                }

                                @Deprecated("Deprecated in Java")
                                override fun onError(id: String?) {
                                    if (id == utteranceId) {
                                        runCatching { engine.shutdown() }
                                        if (cont.isActive) cont.resume(false)
                                    }
                                }
                            })

                            val synthStatus = engine.synthesizeToFile(
                                clauses.first().first,
                                Bundle(),
                                outFile,
                                utteranceId
                            )
                            if (synthStatus != TextToSpeech.SUCCESS) {
                                runCatching { engine.shutdown() }
                                if (cont.isActive) cont.resume(false)
                            }
                        } else {
                            fun synthClauseAt(idx: Int) {
                                val targetFile = tempClauseFiles[idx]
                                if (targetFile.exists()) targetFile.delete()
                                val uId = "${segPrefix}_$idx"
                                val synthStatus = engine.synthesizeToFile(
                                    clauses[idx].first,
                                    Bundle(),
                                    targetFile,
                                    uId
                                )
                                if (synthStatus != TextToSpeech.SUCCESS) {
                                    runCatching { engine.shutdown() }
                                    if (cont.isActive) cont.resume(false)
                                }
                            }

                            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(id: String?) = Unit

                                override fun onDone(id: String?) {
                                    val idx = id?.removePrefix("${segPrefix}_")?.toIntOrNull() ?: return
                                    if (idx + 1 < clauses.size) {
                                        synthClauseAt(idx + 1)
                                    } else {
                                        runCatching { engine.shutdown() }
                                        if (cont.isActive) {
                                            cont.resume(tempClauseFiles.all { it.exists() && it.length() > 44L })
                                        }
                                    }
                                }

                                @Deprecated("Deprecated in Java")
                                override fun onError(id: String?) {
                                    runCatching { engine.shutdown() }
                                    if (cont.isActive) cont.resume(false)
                                }
                            })

                            synthClauseAt(0)
                        }
                    }

                    cont.invokeOnCancellation {
                        runCatching {
                            ttsInstance?.stop()
                            ttsInstance?.shutdown()
                        }
                    }
                }
            }
        } ?: false

        if (clauses.size > 1) {
            return try {
                if (!success) {
                    null
                } else {
                    withContext(Dispatchers.IO) {
                        val pcmChunks = mutableListOf<ByteArray>()
                        clauses.forEachIndexed { idx, (_, pauseMs) ->
                            val pcm = extractPcm16Mono24k(tempClauseFiles[idx])
                            if (pcm.isNotEmpty()) {
                                pcmChunks.add(pcm)
                                if (pauseMs > 0L && idx < clauses.lastIndex) {
                                    val silenceBytes = (((pauseMs * 24000L) / 1000L) * 2L).toInt().coerceAtLeast(2)
                                    pcmChunks.add(ByteArray(silenceBytes))
                                }
                            }
                        }
                        val totalDataSize = pcmChunks.sumOf { it.size }
                        if (totalDataSize <= 0) return@withContext null
                        FileOutputStream(outFile).use { fos ->
                            fos.write(buildWavHeader(totalDataSize = totalDataSize, sampleRate = 24000, channels = 1, bitsPerSample = 16))
                            pcmChunks.forEach { chunk -> fos.write(chunk) }
                        }
                        if (outFile.exists() && outFile.length() > 44L) outFile else null
                    }
                }
            } finally {
                tempClauseFiles.forEach { f -> runCatching { if (f.exists()) f.delete() } }
            }
        }

        return if (success && outFile.exists() && outFile.length() > 0L) outFile else null
    }

    @OptIn(UnstableApi::class)
    suspend fun mergeClipsWithVoiceOver(
        sceneClips: List<DownloadedClip>,
        expectedSceneCount: Int = 6,
        expectedSceneDurationSec: Int = 5,
        aspectRatioCode: String = "9:16",
        voiceOverText: String,
        scenes: List<ScenePrompt> = emptyList(),
        isDramaSeries: Boolean = false,
        burnSubtitleOverlay: Boolean = false,
        audienceTarget: AudienceTarget = AudienceTarget.INDONESIA,
        voiceOption: GeminiVoiceOption = GeminiVoiceOption.AOEDE,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        geminiService: GeminiService? = null,
        useDemoMode: Boolean = false,
        driveTreeUri: String? = null
    ): Result<DownloadedClip> {
        val safeTargetCount = expectedSceneCount.coerceIn(3, 12)
        val safeDurationPerScene = expectedSceneDurationSec.coerceIn(5, 10)
        val orderedClips = sceneClips
            .filter { it.sceneIndex in 1..safeTargetCount && it.localUri.isNotBlank() }
            .sortedBy { it.sceneIndex }
            .distinctBy { it.sceneIndex }

        if (orderedClips.size < safeTargetCount) {
            return Result.failure(
                IllegalStateException(
                    "Butuh tepat $safeTargetCount klip (karyaflow_scene_1.mp4 s.d. karyaflow_scene_$safeTargetCount.mp4) sebelum digabungkan. Baru tersedia ${orderedClips.size}/$safeTargetCount klip."
                )
            )
        }

        val totalDurationSec = safeTargetCount * safeDurationPerScene
        val targetAspectRatioFloat = if (aspectRatioCode == "16:9") 16f / 9f else 9f / 16f
        val timestamp = System.currentTimeMillis()
        val finalFileName = "FINAL_${totalDurationSec}s_$timestamp.mp4"
        val tempOutFile = File(context.cacheDir, finalFileName)
        if (tempOutFile.exists()) tempOutFile.delete()

        val activeVoSceneSet: Set<Int> = if (isDramaSeries) {
            scenes
                .filter { it.voEnabled && it.narasiVo.isNotBlank() }
                .map { it.sceneIndex }
                .toSet()
        } else {
            emptySet()
        }

        val voWavFile: File? = if (isDramaSeries) {
            if (activeVoSceneSet.isEmpty()) {
                null
            } else {
                buildConditionalDramaVoWav(
                    orderedClips = orderedClips,
                    scenes = scenes,
                    defaultDurationMs = safeDurationPerScene * 1000L,
                    audienceTarget = audienceTarget,
                    voiceOption = voiceOption,
                    storyGenre = storyGenre,
                    geminiService = geminiService,
                    useDemoMode = useDemoMode
                )
            }
        } else {
            synthesizeVoiceOverWav(
                voiceOverText = voiceOverText,
                audienceTarget = audienceTarget,
                voiceOption = voiceOption,
                storyGenre = storyGenre,
                geminiService = geminiService,
                useDemoMode = useDemoMode
            )
        }

        val overlayBitmaps = mutableListOf<Bitmap>()

        @OptIn(UnstableApi::class)
        suspend fun runTransformerExport(
            preserveMetaAudio: Boolean,
            allowSubtitleOverlay: Boolean,
            useExactResolution: Boolean = true
        ): Result<File> {
            if (tempOutFile.exists()) tempOutFile.delete()
            return withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val isLandscape = (aspectRatioCode == "16:9")
                    val frameWidth = if (isLandscape) 1920 else 1080
                    val frameHeight = if (isLandscape) 1080 else 1920
                    val targetPresentation = if (useExactResolution) {
                        Presentation.createForWidthAndHeight(
                            frameWidth,
                            frameHeight,
                            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                        )
                    } else {
                        Presentation.createForAspectRatio(
                            targetAspectRatioFloat,
                            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                        )
                    }

                    val videoItems = orderedClips.map { clip ->
                        val sceneMeta = scenes.firstOrNull { it.sceneIndex == clip.sceneIndex }
                        val clipHasVo = if (isDramaSeries) {
                            clip.sceneIndex in activeVoSceneSet && voWavFile != null
                        } else {
                            voWavFile != null
                        }

                        val videoEffectsList = buildList<Effect> {
                            add(targetPresentation)
                            if (allowSubtitleOverlay && useExactResolution) {
                                val sceneOverlay = createSceneSubtitleOverlay(
                                    clip = clip,
                                    sceneMeta = sceneMeta,
                                    isDramaSeries = isDramaSeries,
                                    isLandscape = isLandscape,
                                    overlayBitmaps = overlayBitmaps
                                )
                                if (sceneOverlay != null) {
                                    add(OverlayEffect(ImmutableList.of<TextureOverlay>(sceneOverlay)))
                                }
                            }
                        }

                        val audioProcessorsList: List<AudioProcessor> = if (!preserveMetaAudio) {
                            emptyList()
                        } else if (isDramaSeries) {
                            if (clipHasVo) {
                                listOf(VolumeScalingAudioProcessor(0.25f))
                            } else {
                                emptyList()
                            }
                        } else if (voWavFile != null) {
                            listOf(VolumeScalingAudioProcessor(0.20f))
                        } else {
                            emptyList()
                        }

                        val builder = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(clip.localUri)))
                            .setEffects(Effects(audioProcessorsList, videoEffectsList))
                        if (!preserveMetaAudio) {
                            builder.setRemoveAudio(true)
                        }
                        builder.build()
                    }
                    val videoSequence = EditedMediaItemSequence(videoItems)

                    val composition = if (voWavFile != null) {
                        val audioItem = EditedMediaItem.Builder(
                            MediaItem.fromUri(Uri.fromFile(voWavFile))
                        ).build()
                        val audioSequence = EditedMediaItemSequence(listOf(audioItem))
                        Composition.Builder(videoSequence, audioSequence).build()
                    } else {
                        Composition.Builder(videoSequence).build()
                    }

                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(
                                composition: Composition,
                                exportResult: ExportResult
                            ) {
                                if (cont.isActive) cont.resume(Result.success(tempOutFile))
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                if (cont.isActive) {
                                    cont.resume(
                                        Result.failure(
                                            IllegalStateException(
                                                "Media3 Transformer gagal menggabungkan video: ${exportException.message}"
                                            )
                                        )
                                    )
                                }
                            }
                        })
                        .build()

                    transformer.start(composition, tempOutFile.absolutePath)

                    cont.invokeOnCancellation {
                        runCatching { transformer.cancel() }
                    }
                }
            }
        }

        return try {
            var exportResult = runTransformerExport(
                preserveMetaAudio = true,
                allowSubtitleOverlay = burnSubtitleOverlay,
                useExactResolution = true
            )
            if (exportResult.isFailure && burnSubtitleOverlay) {
                exportResult = runTransformerExport(
                    preserveMetaAudio = true,
                    allowSubtitleOverlay = false,
                    useExactResolution = true
                )
            }
            if (exportResult.isFailure) {
                exportResult = runTransformerExport(
                    preserveMetaAudio = true,
                    allowSubtitleOverlay = false,
                    useExactResolution = false
                )
            }
            if (exportResult.isFailure) {
                exportResult = runTransformerExport(
                    preserveMetaAudio = false,
                    allowSubtitleOverlay = false,
                    useExactResolution = false
                )
            }

            if (exportResult.isFailure) {
                return Result.failure(exportResult.exceptionOrNull() ?: IllegalStateException("Gagal merender video final."))
            }

            withContext(Dispatchers.IO) {
                val savedClip = saveFinalVideoToMovies(
                    sourceFile = tempOutFile,
                    fileName = finalFileName,
                    driveTreeUri = driveTreeUri
                )
                Result.success(savedClip)
            }
        } finally {
            overlayBitmaps.forEach { bmp -> runCatching { if (!bmp.isRecycled) bmp.recycle() } }
            runCatching { if (tempOutFile.exists()) tempOutFile.delete() }
            runCatching { if (voWavFile?.exists() == true) voWavFile.delete() }
        }
    }

    private suspend fun buildConditionalDramaVoWav(
        orderedClips: List<DownloadedClip>,
        scenes: List<ScenePrompt>,
        defaultDurationMs: Long,
        audienceTarget: AudienceTarget,
        voiceOption: GeminiVoiceOption,
        storyGenre: StoryGenre,
        geminiService: GeminiService?,
        useDemoMode: Boolean
    ): File? = withContext(Dispatchers.IO) {
        val sampleRate = 24000
        val outWav = File(context.cacheDir, "karyaflow_drama_vo_${System.currentTimeMillis()}.wav")
        if (outWav.exists()) outWav.delete()

        val tempTtsFiles = mutableListOf<File>()
        try {
            val segments = orderedClips.map { clip ->
                val clipDurationMs = measureClipDurationMs(clip, defaultDurationMs)
                val targetBytesCount = (((clipDurationMs * sampleRate) / 1000L) * 2L).toInt().coerceAtLeast(2)
                val alignedBytes = ByteArray(targetBytesCount)
                val scene = scenes.firstOrNull { it.sceneIndex == clip.sceneIndex }
                if (scene != null && scene.voEnabled && scene.narasiVo.isNotBlank()) {
                    val ttsFile = synthesizeVoiceOverWav(
                        voiceOverText = scene.narasiVo,
                        audienceTarget = audienceTarget,
                        voiceOption = voiceOption,
                        storyGenre = storyGenre,
                        geminiService = geminiService,
                        useDemoMode = useDemoMode
                    )
                    if (ttsFile != null) {
                        tempTtsFiles.add(ttsFile)
                        val pcm = extractPcm16Mono24k(ttsFile)
                        if (pcm.isNotEmpty()) {
                            val copyLen = minOf(pcm.size, alignedBytes.size)
                            System.arraycopy(pcm, 0, alignedBytes, 0, copyLen)
                        }
                    }
                }
                alignedBytes
            }

            val totalDataSize = segments.sumOf { it.size }
            if (totalDataSize <= 0) return@withContext null

            FileOutputStream(outWav).use { fos ->
                fos.write(buildWavHeader(totalDataSize = totalDataSize, sampleRate = sampleRate, channels = 1, bitsPerSample = 16))
                segments.forEach { chunk -> fos.write(chunk) }
            }
            outWav
        } catch (_: Throwable) {
            runCatching { if (outWav.exists()) outWav.delete() }
            null
        } finally {
            tempTtsFiles.forEach { f -> runCatching { if (f.exists()) f.delete() } }
        }
    }

    private fun measureClipDurationMs(clip: DownloadedClip, fallbackMs: Long): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            val localFile = clip.localPath.takeIf { it.isNotBlank() }?.let { File(it) }
            if (localFile != null && localFile.exists() && localFile.length() > 0L) {
                retriever.setDataSource(localFile.absolutePath)
            } else {
                retriever.setDataSource(context, Uri.parse(clip.localUri))
            }
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durStr?.toLongOrNull()?.takeIf { it > 500L } ?: fallbackMs
        } catch (_: Throwable) {
            fallbackMs
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractPcm16Mono24k(wavFile: File): ByteArray {
        val raw = runCatching { wavFile.readBytes() }.getOrNull() ?: return ByteArray(0)
        if (raw.size < 44) return ByteArray(0)
        val headerBuf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        var channels = 1
        var sampleRate = 24000
        var bitsPerSample = 16
        var dataOffset = 44
        var dataSize = raw.size - 44

        var pos = 12
        while (pos + 8 <= raw.size) {
            val chunkId = String(raw, pos, 4, Charsets.US_ASCII)
            val chunkSize = headerBuf.getInt(pos + 4).coerceAtLeast(0)
            val payloadStart = pos + 8
            if (chunkId == "fmt " && payloadStart + 16 <= raw.size) {
                channels = headerBuf.getShort(payloadStart + 2).toInt().coerceAtLeast(1)
                sampleRate = headerBuf.getInt(payloadStart + 4).coerceAtLeast(8000)
                bitsPerSample = headerBuf.getShort(payloadStart + 14).toInt().coerceAtLeast(8)
            } else if (chunkId == "data") {
                dataOffset = payloadStart
                dataSize = minOf(chunkSize, raw.size - payloadStart).coerceAtLeast(0)
                break
            }
            pos = payloadStart + chunkSize + (chunkSize and 1)
        }

        if (bitsPerSample != 16 || dataSize < 2) return ByteArray(0)

        val pcmMono = if (channels == 1) {
            raw.copyOfRange(dataOffset, dataOffset + dataSize)
        } else {
            val frameCount = dataSize / (2 * channels)
            val mono = ByteArray(frameCount * 2)
            val srcBuf = ByteBuffer.wrap(raw, dataOffset, dataSize).order(ByteOrder.LITTLE_ENDIAN)
            val dstBuf = ByteBuffer.wrap(mono).order(ByteOrder.LITTLE_ENDIAN)
            for (f in 0 until frameCount) {
                var sum = 0
                for (c in 0 until channels) {
                    sum += srcBuf.getShort().toInt()
                }
                dstBuf.putShort((sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            }
            mono
        }

        if (sampleRate == 24000) return pcmMono

        val srcSamples = pcmMono.size / 2
        if (srcSamples <= 0) return ByteArray(0)
        val dstSamples = ((srcSamples.toLong() * 24000L) / sampleRate.toLong()).toInt().coerceAtLeast(1)
        val resampled = ByteArray(dstSamples * 2)
        val srcBuf = ByteBuffer.wrap(pcmMono).order(ByteOrder.LITTLE_ENDIAN)
        val dstBuf = ByteBuffer.wrap(resampled).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until dstSamples) {
            val srcIdx = ((i.toLong() * srcSamples.toLong()) / dstSamples.toLong()).toInt().coerceIn(0, srcSamples - 1)
            dstBuf.putShort(srcBuf.getShort(srcIdx * 2))
        }
        return resampled
    }

    private fun buildWavHeader(
        totalDataSize: Int,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val totalSize = totalDataSize + 36
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(totalDataSize)
        }.array()
    }

    @OptIn(UnstableApi::class)
    private fun createSceneSubtitleOverlay(
        clip: DownloadedClip,
        sceneMeta: ScenePrompt?,
        isDramaSeries: Boolean,
        isLandscape: Boolean,
        overlayBitmaps: MutableList<Bitmap>
    ): BitmapOverlay? {
        if (sceneMeta == null) return null

        val narasi = sceneMeta.narasiVo.trim()
        val dialog = sceneMeta.dialogAktor.trim().ifBlank { sceneMeta.voiceOverLine.trim() }

        if (!isDramaSeries) {
            val line = sceneMeta.voiceOverLine.trim().ifBlank { dialog.ifBlank { narasi } }
            val bmp = createDramaBoxSubtitleBitmap(
                rawText = line,
                defaultSpeaker = null,
                isLandscape = isLandscape
            ) ?: return null
            overlayBitmaps.add(bmp)
            return BitmapOverlay.createStaticBitmapOverlay(bmp, OverlaySettings.Builder().build())
        }

        if (clip.sceneIndex == 1 && narasi.isNotBlank() && dialog.isNotBlank()) {
            val bmpFirstHalf = createDramaBoxSubtitleBitmap(
                rawText = narasi,
                defaultSpeaker = "Narator",
                isLandscape = isLandscape
            )
            val bmpSecondHalf = createDramaBoxSubtitleBitmap(
                rawText = dialog,
                defaultSpeaker = sceneMeta.castInScene.firstOrNull()?.takeIf { it.isNotBlank() },
                isLandscape = isLandscape
            )
            if (bmpFirstHalf != null && bmpSecondHalf != null) {
                overlayBitmaps.add(bmpFirstHalf)
                overlayBitmaps.add(bmpSecondHalf)
                val overlaySettings = OverlaySettings.Builder().build()
                return object : BitmapOverlay() {
                    override fun getBitmap(presentationTimeUs: Long): Bitmap {
                        return if (presentationTimeUs < 5_000_000L) bmpFirstHalf else bmpSecondHalf
                    }

                    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                        return overlaySettings
                    }
                }
            }
            val singleFallback = bmpFirstHalf ?: bmpSecondHalf ?: return null
            overlayBitmaps.add(singleFallback)
            return BitmapOverlay.createStaticBitmapOverlay(singleFallback, OverlaySettings.Builder().build())
        }

        val combinedText = dialog.ifBlank { narasi }
        if (combinedText.isBlank()) return null

        val speakerFallback = if (dialog.isBlank() && narasi.isNotBlank()) {
            "Narator"
        } else {
            sceneMeta.castInScene.firstOrNull()?.takeIf { it.isNotBlank() }
        }
        val bmp = createDramaBoxSubtitleBitmap(
            rawText = combinedText,
            defaultSpeaker = speakerFallback,
            isLandscape = isLandscape
        ) ?: return null
        overlayBitmaps.add(bmp)
        return BitmapOverlay.createStaticBitmapOverlay(bmp, OverlaySettings.Builder().build())
    }

    private fun parseDramaBoxSubtitleSegments(
        rawText: String,
        defaultSpeaker: String?
    ): List<Pair<String?, String>> {
        val cleaned = rawText
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return emptyList()

        val speakerTurnRegex = Regex("""(?:^|\s)([A-Za-zÀ-ÖØ-öø-ÿ][A-Za-zÀ-ÖØ-öø-ÿ0-9_.'\s]{1,24}):\s*""")
        val matches = speakerTurnRegex.findAll(cleaned).toList()
        if (matches.isNotEmpty()) {
            val segments = mutableListOf<Pair<String?, String>>()
            matches.forEachIndexed { idx, match ->
                val speaker = match.groupValues[1].trim()
                val bodyStart = match.range.last + 1
                val bodyEnd = if (idx + 1 < matches.size) matches[idx + 1].range.first else cleaned.length
                val rawBody = cleaned.substring(bodyStart, bodyEnd)
                    .trim()
                    .removeSurrounding("\"")
                    .removeSurrounding("'")
                    .trim()
                if (speaker.isNotBlank() && rawBody.isNotBlank()) {
                    segments.add(speaker to rawBody)
                }
            }
            if (segments.isNotEmpty()) return segments
        }

        val cleanBody = cleaned
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .trim()
        if (cleanBody.isBlank()) return emptyList()
        val fallbackSpeaker = defaultSpeaker?.trim()?.takeIf { it.isNotBlank() }
        return listOf(fallbackSpeaker to cleanBody)
    }

    private fun createDramaBoxSubtitleBitmap(
        rawText: String,
        defaultSpeaker: String?,
        isLandscape: Boolean
    ): Bitmap? {
        val frameWidth = if (isLandscape) 1920 else 1080
        val frameHeight = if (isLandscape) 1080 else 1920
        val segments = parseDramaBoxSubtitleSegments(rawText, defaultSpeaker)
        if (segments.isEmpty()) return null

        val spannableText = SpannableStringBuilder()
        val goldColor = android.graphics.Color.parseColor("#FFD54F")
        segments.forEachIndexed { idx, (speaker, body) ->
            if (spannableText.length >= 190) return@forEachIndexed
            if (idx > 0) spannableText.append("\n")
            if (!speaker.isNullOrBlank()) {
                val prefix = "$speaker: "
                val start = spannableText.length
                spannableText.append(prefix)
                spannableText.setSpan(
                    ForegroundColorSpan(goldColor),
                    start,
                    spannableText.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            val remaining = (190 - spannableText.length).coerceAtLeast(0)
            if (remaining > 0 && body.isNotBlank()) {
                val bodyStart = spannableText.length
                spannableText.append(body.take(remaining))
                spannableText.setSpan(
                    ForegroundColorSpan(android.graphics.Color.WHITE),
                    bodyStart,
                    spannableText.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
        val displayPlainText = spannableText.toString()
        if (displayPlainText.isBlank()) return null

        val maxTextWidth = (frameWidth * 0.86f).toInt().coerceAtLeast(320)
        val subtitleTextSize = if (isLandscape) 46f else 48f
        val boldTypeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            textSize = subtitleTextSize
            typeface = boldTypeface
            style = Paint.Style.STROKE
            strokeWidth = if (isLandscape) 11f else 12f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            setShadowLayer(12f, 0f, 5f, android.graphics.Color.argb(235, 0, 0, 0))
        }

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = subtitleTextSize
            typeface = boldTypeface
            style = Paint.Style.FILL
        }

        val strokeLayout = StaticLayout.Builder.obtain(
            displayPlainText,
            0,
            displayPlainText.length,
            strokePaint,
            maxTextWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f, 1.08f)
            .setMaxLines(3)
            .build()

        val fillLayout = StaticLayout.Builder.obtain(
            spannableText,
            0,
            spannableText.length,
            fillPaint,
            maxTextWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f, 1.08f)
            .setMaxLines(3)
            .build()

        val bmp = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.TRANSPARENT)
        val canvas = Canvas(bmp)

        val leftX = (frameWidth - maxTextWidth) / 2f
        val centerY = frameHeight * 0.75f
        val topY = (centerY - fillLayout.height / 2f)
            .coerceIn(48f, (frameHeight - fillLayout.height - 64f).coerceAtLeast(48f))

        canvas.save()
        canvas.translate(leftX, topY)
        strokeLayout.draw(canvas)
        fillLayout.draw(canvas)
        canvas.restore()
        return bmp
    }

    @OptIn(UnstableApi::class)
    private class VolumeScalingAudioProcessor(
        private val gain: Float = 0.20f
    ) : BaseAudioProcessor() {

        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
                return AudioProcessor.AudioFormat.NOT_SET
            }
            return inputAudioFormat
        }

        override fun queueInput(inputBuffer: ByteBuffer) {
            val position = inputBuffer.position()
            val limit = inputBuffer.limit()
            val remaining = limit - position
            if (remaining <= 0) return

            val outputBuffer = replaceOutputBuffer(remaining)
            var i = position
            while (i + 1 < limit) {
                val lo = inputBuffer.get(i).toInt() and 0xFF
                val hi = inputBuffer.get(i + 1).toInt()
                val sample = ((hi shl 8) or lo).toShort()
                val scaled = (sample * gain).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outputBuffer.put((scaled and 0xFF).toByte())
                outputBuffer.put(((scaled shr 8) and 0xFF).toByte())
                i += 2
            }
            inputBuffer.position(limit)
            outputBuffer.flip()
        }
    }

    private fun saveFinalVideoToMovies(
        sourceFile: File,
        fileName: String,
        driveTreeUri: String?
    ): DownloadedClip {
        val (contentUri, absolutePath) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/KARYAFLOW_AI")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Gagal membuat entri MediaStore untuk $fileName")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            val doneValues = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            context.contentResolver.update(uri, doneValues, null, null)
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            uri to File(File(publicDir, "KARYAFLOW_AI"), fileName).absolutePath
        } else {
            val moviesDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                "KARYAFLOW_AI"
            ).apply { mkdirs() }
            val destFile = File(moviesDir, fileName)
            sourceFile.copyTo(destFile, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf("video/mp4"), null)
            Uri.fromFile(destFile) to destFile.absolutePath
        }

        val backedUp = if (!driveTreeUri.isNullOrBlank()) {
            copyUriToDocumentTree(
                sourceUri = contentUri,
                treeUriString = driveTreeUri,
                fileName = fileName
            )
        } else {
            false
        }

        return DownloadedClip(
            sceneIndex = 0,
            fileName = fileName,
            localUri = contentUri.toString(),
            localPath = absolutePath,
            driveBackedUp = backedUp
        )
    }

    fun copyUriToDocumentTree(
        sourceUri: Uri,
        treeUriString: String,
        fileName: String
    ): Boolean {
        return runCatching {
            val treeUri = Uri.parse(treeUriString)
            val pickedDir = DocumentFile.fromTreeUri(context, treeUri) ?: return false
            val targetFile = pickedDir.createFile("video/mp4", fileName) ?: return false
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                context.contentResolver.openOutputStream(targetFile.uri)?.use { output ->
                    input.copyTo(output)
                }
            }
            true
        }.getOrDefault(false)
    }

    private data class ScannedClipCandidate(
        val clip: DownloadedClip,
        val modifiedAtMs: Long
    )

    private fun parseClipSceneIndex(fileName: String): Int? {
        if (!fileName.endsWith(".mp4", ignoreCase = true)) return null
        if (fileName.startsWith("FINAL_", ignoreCase = true)) return 0
        val sceneMatch = Regex("""^(?:karyaflow_)?scene_(\d+)(?:-\d+|_flow)?\.mp4$""", RegexOption.IGNORE_CASE)
            .find(fileName.trim())
        return sceneMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 }
    }

    fun scanMoviesFolderClips(): List<DownloadedClip> {
        val candidates = mutableListOf<ScannedClipCandidate>()

        fun scanDirectory(dir: File, isAppPrivateDir: Boolean) {
            if (!dir.exists() || !dir.isDirectory) return
            val skippedPrivateSubdirs = setOf("databases", "shared_prefs", "no_backup", "code_cache", "app_webview", "webview")
            dir.listFiles()?.forEach { file ->
                if (file.isDirectory) {
                    val lower = file.name.lowercase(Locale.US)
                    if (!isAppPrivateDir || !skippedPrivateSubdirs.any { lower.contains(it) }) {
                        scanDirectory(file, isAppPrivateDir)
                    }
                } else if (file.isFile && file.exists() && file.length() > 0L) {
                    val sceneIndex = parseClipSceneIndex(file.name) ?: return@forEach
                    candidates.add(
                        ScannedClipCandidate(
                            clip = DownloadedClip(
                                sceneIndex = sceneIndex,
                                fileName = file.name,
                                localUri = Uri.fromFile(file).toString(),
                                localPath = file.absolutePath
                            ),
                            modifiedAtMs = file.lastModified()
                        )
                    )
                }
            }
        }

        runCatching {
            scanDirectory(context.filesDir, isAppPrivateDir = true)
            scanDirectory(context.cacheDir, isAppPrivateDir = true)
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            scanDirectory(File(publicDir, "KARYAFLOW_AI"), isAppPrivateDir = false)
            scanDirectory(File(publicDir, "KaryaFlow"), isAppPrivateDir = false)
        }

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.DATE_ADDED
        )
        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "(${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? OR ${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?)"
        } else {
            "(${MediaStore.Video.Media.DATA} LIKE ? OR ${MediaStore.Video.Media.DATA} LIKE ?)"
        }
        val selectionArgs = arrayOf("%KARYAFLOW_AI%", "%KaryaFlow%")

        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC, ${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val modCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val addedCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val sceneIndex = parseClipSceneIndex(name) ?: continue
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 1L
                    if (size <= 0L) continue
                    val path = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    if (path.isNotBlank()) {
                        val backing = File(path)
                        if (backing.exists() && backing.length() <= 0L) continue
                    }
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val modSec = when {
                        modCol >= 0 && cursor.getLong(modCol) > 0L -> cursor.getLong(modCol)
                        addedCol >= 0 -> cursor.getLong(addedCol)
                        else -> 0L
                    }
                    candidates.add(
                        ScannedClipCandidate(
                            clip = DownloadedClip(
                                sceneIndex = sceneIndex,
                                fileName = name,
                                localUri = contentUri.toString(),
                                localPath = path
                            ),
                            modifiedAtMs = modSec * 1000L
                        )
                    )
                }
            }
        }

        val sortedNewestFirst = candidates.sortedByDescending { it.modifiedAtMs }
        val finalClips = sortedNewestFirst
            .filter { it.clip.sceneIndex == 0 }
            .distinctBy { it.clip.fileName.lowercase(Locale.US) }
            .map { it.clip }
        val sceneClips = sortedNewestFirst
            .filter { it.clip.sceneIndex in 1..12 }
            .distinctBy { it.clip.sceneIndex }
            .sortedBy { it.clip.sceneIndex }
            .map { it.clip }

        return finalClips + sceneClips
    }

    fun shareSrtSubtitle(srtContent: String, fileName: String = "karyaflow_subtitle.srt") {
        val file = File(context.cacheDir, fileName)
        file.writeText(srtContent)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Subtitle KARYAFLOW AI (.srt)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Simpan atau Bagikan File .SRT").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun copyToClipboard(text: String): Boolean {
        if (text.isBlank()) return false
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("KARYAFLOW AI Caption", text))
            true
        }.getOrDefault(false)
    }

    fun shareVideoToPlatform(
        platform: SocialPlatform,
        clip: DownloadedClip?,
        captionWithHashtags: String
    ): Boolean {
        copyToClipboard(captionWithHashtags)

        val baseIntent = if (clip != null && clip.localUri.isNotBlank()) {
            val videoUri = resolveShareableUri(clip)
            Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, videoUri)
                putExtra(Intent.EXTRA_TEXT, captionWithHashtags)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, captionWithHashtags)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        val targetedIntent = Intent(baseIntent).apply {
            setPackage(platform.packageName)
        }

        val canLaunchDirectly = runCatching {
            context.packageManager.resolveActivity(targetedIntent, 0) != null
        }.getOrDefault(false)

        if (canLaunchDirectly) {
            try {
                context.startActivity(targetedIntent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Fallback to standard chooser below
            }
        }

        val chooser = Intent.createChooser(baseIntent, "Upload ke ${platform.displayName}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return false
    }

    fun shareVideoToSocial(clip: DownloadedClip?, captionWithHashtags: String) {
        copyToClipboard(captionWithHashtags)
        val intent = if (clip != null && clip.localUri.isNotBlank()) {
            val videoUri = resolveShareableUri(clip)
            Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, videoUri)
                putExtra(Intent.EXTRA_TEXT, captionWithHashtags)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, captionWithHashtags)
            }
        }
        val chooser = Intent.createChooser(intent, "Bagikan ke TikTok / Reels / Shorts").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun resolveShareableUri(clip: DownloadedClip): Uri {
        val parsed = Uri.parse(clip.localUri)
        return if (parsed.scheme == "file" && clip.localPath.isNotBlank()) {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                File(clip.localPath)
            )
        } else {
            parsed
        }
    }
}

private fun configureNaturalTtsEngine(
    engine: TextToSpeech,
    audienceTarget: AudienceTarget,
    voiceOption: GeminiVoiceOption = GeminiVoiceOption.AOEDE
) {
    val targetLocale = if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) {
        Locale.US
    } else {
        Locale("id", "ID")
    }
    val langResult = engine.setLanguage(targetLocale)
    if (langResult == TextToSpeech.LANG_MISSING_DATA ||
        langResult == TextToSpeech.LANG_NOT_SUPPORTED
    ) {
        engine.language = Locale.getDefault()
    }

    val bestVoice = runCatching {
        val candidates = engine.voices.orEmpty().filter { voice ->
            val vLang = voice.locale?.language.orEmpty()
            vLang.equals(targetLocale.language, ignoreCase = true)
        }
        candidates.maxByOrNull { voice ->
            var score = 0
            val vName = voice.name.orEmpty().lowercase(Locale.US)
            val vCountry = voice.locale?.country.orEmpty()
            if (targetLocale.language.equals("id", ignoreCase = true) &&
                (vCountry.equals("ID", ignoreCase = true) || vCountry.isBlank())
            ) {
                score += 40
            } else if (targetLocale.country.isNotBlank() &&
                vCountry.equals(targetLocale.country, ignoreCase = true)
            ) {
                score += 30
            }
            if (vName.contains("wavenet")) score += 120
            if (vName.contains("network")) score += 95
            if (voice.quality >= Voice.QUALITY_VERY_HIGH) {
                score += 45
            } else if (voice.quality >= Voice.QUALITY_HIGH) {
                score += 25
            }
            if (voiceOption.genderTag.equals("Pria", ignoreCase = true) && vName.contains("male") && !vName.contains("female")) {
                score += 10
            } else if (voiceOption.genderTag.equals("Wanita", ignoreCase = true) && vName.contains("female")) {
                score += 10
            }
            score
        }
    }.getOrNull()

    if (bestVoice != null) {
        runCatching { engine.voice = bestVoice }
    }
    engine.setPitch(0.93f)
    engine.setSpeechRate(0.92f)
}

private fun splitNarrationClausesWithPauses(text: String): List<Pair<String, Long>> {
    val normalized = text.trim().replace(Regex("\\s+"), " ")
    if (normalized.isBlank()) return emptyList()

    val rawParts = Regex("""[^,.;?!…]+(?:\.\.\.|…|[,.;?!]+)?""")
        .findAll(normalized)
        .map { it.value.trim() }
        .filter { part -> part.any { it.isLetterOrDigit() } }
        .toList()

    if (rawParts.isEmpty()) return listOf(normalized to 0L)

    return rawParts.mapIndexed { index, clause ->
        val pauseMs = when {
            index == rawParts.lastIndex -> 0L
            clause.endsWith("...") || clause.endsWith("…") -> 360L
            clause.endsWith(".") || clause.endsWith("!") || clause.endsWith("?") -> 250L
            clause.endsWith(",") || clause.endsWith(";") -> 170L
            else -> 140L
        }
        clause to pauseMs
    }
}

class VoiceOverPlayer(
    private val context: Context,
    private val geminiService: GeminiService? = null
) {
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var mediaPlayer: MediaPlayer? = null
    private var activeVoiceFile: File? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var playbackJob: Job? = null
    private var activeFinalUtteranceId: String? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.let { configureNaturalTtsEngine(it, AudienceTarget.INDONESIA, GeminiVoiceOption.AOEDE) }
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        if (activeFinalUtteranceId == null || utteranceId == activeFinalUtteranceId) {
                            _isSpeaking.value = false
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
                isReady = true
            }
        }
    }

    fun speak(
        text: String,
        audienceTarget: AudienceTarget = AudienceTarget.INDONESIA,
        voiceOption: GeminiVoiceOption = GeminiVoiceOption.AOEDE,
        storyGenre: StoryGenre = StoryGenre.DRAMA_ID,
        useDemoMode: Boolean = false
    ) {
        if (text.isBlank()) return
        stop()

        val canUseGeminiTts = !useDemoMode && geminiService != null && geminiService.hasApiKey
        if (!canUseGeminiTts) {
            speakWithAndroidTts(text, audienceTarget, voiceOption)
            return
        }

        _isSpeaking.value = true
        playbackJob = scope.launch {
            val outFile = File(context.cacheDir, "karyaflow_preview_vo_${System.currentTimeMillis()}.wav")
            val result = withTimeoutOrNull(30_000L) {
                geminiService?.synthesizeGeminiTtsWav(
                    voiceOverText = text,
                    audienceTarget = audienceTarget,
                    voiceOption = voiceOption,
                    outFile = outFile,
                    storyGenre = storyGenre
                )
            }
            if (result?.isSuccess == true && outFile.exists() && outFile.length() > 44L) {
                playWavFile(outFile)
            } else {
                runCatching { if (outFile.exists()) outFile.delete() }
                speakWithAndroidTts(text, audienceTarget, voiceOption)
            }
        }
    }

    private fun playWavFile(file: File) {
        runCatching {
            mediaPlayer?.release()
            activeVoiceFile?.delete()
            activeVoiceFile = file
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    _isSpeaking.value = false
                    runCatching { release() }
                    if (mediaPlayer === this) mediaPlayer = null
                    runCatching {
                        activeVoiceFile?.delete()
                        activeVoiceFile = null
                    }
                }
                setOnErrorListener { _, _, _ ->
                    _isSpeaking.value = false
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _isSpeaking.value = true
        }.onFailure {
            _isSpeaking.value = false
        }
    }

    private fun speakWithAndroidTts(
        text: String,
        audienceTarget: AudienceTarget,
        voiceOption: GeminiVoiceOption = GeminiVoiceOption.AOEDE
    ) {
        val engine = tts
        if (!isReady || engine == null || text.isBlank()) {
            _isSpeaking.value = false
            return
        }
        configureNaturalTtsEngine(engine, audienceTarget, voiceOption)
        val clauses = splitNarrationClausesWithPauses(text)
        if (clauses.isEmpty()) {
            _isSpeaking.value = false
            return
        }
        val ts = System.currentTimeMillis()
        activeFinalUtteranceId = "karyaflow_vo_${ts}_${clauses.lastIndex}"
        _isSpeaking.value = true
        clauses.forEachIndexed { index, (clause, pauseMs) ->
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(clause, mode, null, "karyaflow_vo_${ts}_$index")
            if (pauseMs > 0L && index < clauses.lastIndex) {
                engine.playSilentUtterance(pauseMs, TextToSpeech.QUEUE_ADD, "karyaflow_vo_pause_${ts}_$index")
            }
        }
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null
        activeFinalUtteranceId = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching {
            activeVoiceFile?.delete()
            activeVoiceFile = null
        }
        tts?.stop()
        _isSpeaking.value = false
    }

    fun release() {
        stop()
        scope.cancel()
        tts?.shutdown()
        tts = null
    }
}

