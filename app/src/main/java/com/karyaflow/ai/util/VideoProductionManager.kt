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
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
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
import androidx.media3.effect.MatrixTransformation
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
import com.karyaflow.ai.data.local.ProjectStoragePaths
import com.karyaflow.ai.data.remote.GeminiService
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.DownloadedClip
import com.karyaflow.ai.domain.model.DramaBgmMood
import com.karyaflow.ai.domain.model.GeminiVoiceOption
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.SocialPlatform
import com.karyaflow.ai.domain.model.StoryGenre
import com.karyaflow.ai.domain.model.buildEpisodeSceneClipFileName
import com.karyaflow.ai.domain.model.formatGlobalSceneNumber2
import com.karyaflow.ai.domain.model.resolveEpisodeGlobalSceneRange
import com.karyaflow.ai.domain.model.resolveEpisodeSlotIndex
import com.karyaflow.ai.domain.model.resolveGlobalSceneNumber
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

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
                pending.onFailure?.invoke("Gagal mengunduh klip ${pending.fileName} dari Meta AI (kode $reason).")
                return
            }

            val fileUri = downloadManager.getUriForDownloadedFile(id)
            if (fileUri == null) {
                pending.onFailure?.invoke("File video ${pending.fileName} tidak ditemukan setelah unduhan.")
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
        episodeNumber: Int = ProjectStoragePaths.getActiveEpisodeNumber(context),
        isDramaSeries: Boolean = ProjectStoragePaths.isDramaSeriesActive(context),
        onComplete: (DownloadedClip) -> Unit,
        onFailure: ((String) -> Unit)? = null
    ): Result<String> {
        val parsed = runCatching { Uri.parse(videoUrl) }.getOrNull()
        val scheme = parsed?.scheme?.lowercase(Locale.ROOT)
        if (parsed == null || (scheme != "https" && scheme != "http")) {
            return Result.failure(IllegalArgumentException("URL video tidak valid: $videoUrl"))
        }

        val safeEp = episodeNumber.coerceAtLeast(1)
        val safeSlot = resolveEpisodeSlotIndex(sceneIndex, isDramaSeries)
        val globalNum = resolveGlobalSceneNumber(safeSlot, safeEp, isDramaSeries)
        val fileName = buildEpisodeSceneClipFileName(safeEp, safeSlot, isDramaSeries)
        val titleLabel = if (isDramaSeries) {
            "Adegan ${formatGlobalSceneNumber2(globalNum)}"
        } else {
            "Scene $safeSlot"
        }
        deleteExistingSceneClip(fileName)

        val request = DownloadManager.Request(parsed)
            .setTitle("KARYAFLOW AI • $titleLabel (${sceneDurationSec}s)")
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
            sceneIndex = safeSlot,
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
        episodeNumber: Int = ProjectStoragePaths.getActiveEpisodeNumber(context),
        isDramaSeries: Boolean = ProjectStoragePaths.isDramaSeriesActive(context),
        onComplete: (DownloadedClip) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base64Part = dataUrl.substringAfter("base64,", "")
            require(base64Part.isNotBlank()) { "Data video blob kosong." }
            val bytes = android.util.Base64.decode(base64Part, android.util.Base64.DEFAULT)
            val safeEp = episodeNumber.coerceAtLeast(1)
            val safeSlot = resolveEpisodeSlotIndex(sceneIndex, isDramaSeries)
            val fileName = buildEpisodeSceneClipFileName(safeEp, safeSlot, isDramaSeries)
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
                        sceneIndex = safeSlot,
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

        val activeEp = ProjectStoragePaths.getActiveEpisodeNumber(context)
        val epSceneRegex = Regex("^ep(\\d+)_scene_\\d+.*\\.mp4$")

        fun shouldDeleteMediaFile(fileName: String, allowFinalAndAllTemp: Boolean): Boolean {
            val lower = fileName.lowercase(Locale.US)
            val epMatch = epSceneRegex.find(lower)
            val isSceneClip = when {
                epMatch != null -> {
                    val fileEp = epMatch.groupValues.getOrNull(1)?.toIntOrNull()
                    allowFinalAndAllTemp || fileEp == activeEp
                }
                else -> (lower.startsWith("karyaflow_scene_") || lower.startsWith("scene_")) &&
                    lower.endsWith(".mp4")
            }
            val isLastFrame = lower == "last_frame.jpg" || lower == "scene1_ref_frame.jpg"
            val isFinalOutput = allowFinalAndAllTemp &&
                lower.startsWith("final_") &&
                lower.endsWith(".mp4")
            val isMasterSheet = allowFinalAndAllTemp &&
                (lower.startsWith("master_char_") || lower.startsWith("master_loc_")) &&
                (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".webp"))
            val isTempAudio = allowFinalAndAllTemp &&
                (lower.endsWith(".wav") || lower.endsWith(".m4a"))
            val isAppTempMedia = allowFinalAndAllTemp &&
                (lower.startsWith("karyaflow_") || lower.startsWith("tts_")) &&
                (lower.endsWith(".mp4") || lower.endsWith(".wav") || lower.endsWith(".m4a"))
            return isSceneClip || isLastFrame || isFinalOutput || isMasterSheet || isTempAudio || isAppTempMedia
        }

        fun deleteMatchingMediaRecursive(
            dir: File,
            allowFinalAndAllTemp: Boolean,
            isAppPrivateDir: Boolean,
            skipProjectsRoot: Boolean = true
        ): Int {
            if (!dir.exists() || !dir.isDirectory) return 0
            var removed = 0
            val skippedPrivateSubdirs = buildSet {
                add("databases")
                add("shared_prefs")
                add("no_backup")
                add("code_cache")
                add("app_webview")
                add("webview")
                if (skipProjectsRoot) add("projects")
            }
            dir.listFiles()?.forEach { child ->
                if (child.isDirectory) {
                    val dirLower = child.name.lowercase(Locale.US)
                    if (!isAppPrivateDir || !skippedPrivateSubdirs.any { dirLower == it || dirLower.contains(it) }) {
                        removed += deleteMatchingMediaRecursive(child, allowFinalAndAllTemp, isAppPrivateDir, skipProjectsRoot)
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
                deletedCount += deleteMatchingMediaRecursive(folder, includeFinalOutputs, isAppPrivateDir = false, skipProjectsRoot = false)
            }

            val epPattern = if (includeFinalOutputs) "ep%_scene_%" else "ep${activeEp}_scene_%"
            val sceneSelection = "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ? OR ${MediaStore.Video.Media.DISPLAY_NAME} LIKE ? OR ${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            deletedCount += context.contentResolver.delete(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                sceneSelection,
                arrayOf("karyaflow_scene_%", "scene_%", epPattern)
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
            deletedCount += deleteMatchingMediaRecursive(context.cacheDir, includeFinalOutputs, isAppPrivateDir = true, skipProjectsRoot = true)
            deletedCount += deleteMatchingMediaRecursive(context.filesDir, includeFinalOutputs, isAppPrivateDir = true, skipProjectsRoot = true)
            val activeTargetDir = if (includeFinalOutputs) {
                ProjectStoragePaths.getProjectDir(context)
            } else {
                ProjectStoragePaths.getEpisodeDir(context)
            }
            deletedCount += deleteMatchingMediaRecursive(activeTargetDir, includeFinalOutputs, isAppPrivateDir = true, skipProjectsRoot = false)
        }
        return deletedCount
    }

    fun extractLastFrame(
        sceneIndex: Int,
        fallbackUri: Uri? = null,
        episodeNumber: Int = ProjectStoragePaths.getActiveEpisodeNumber(context),
        isDramaSeries: Boolean = ProjectStoragePaths.isDramaSeriesActive(context)
    ): File? {
        return runCatching {
            val safeEp = episodeNumber.coerceAtLeast(1)
            val safeSlot = resolveEpisodeSlotIndex(sceneIndex, isDramaSeries)
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val folder = File(publicDir, "KARYAFLOW_AI")
            val episodeInternalFile = ProjectStoragePaths.getSceneClipFile(
                context = context,
                slotOneBased = safeSlot,
                episodeNumber = safeEp,
                isDramaSeries = isDramaSeries
            )
            val publicEpisodeFile = File(folder, buildEpisodeSceneClipFileName(safeEp, safeSlot, isDramaSeries))
            val legacyPublicFile = File(folder, "karyaflow_scene_$safeSlot.mp4")

            val retriever = MediaMetadataRetriever()
            try {
                when {
                    episodeInternalFile.exists() && episodeInternalFile.length() > 0L -> {
                        retriever.setDataSource(episodeInternalFile.absolutePath)
                    }
                    publicEpisodeFile.exists() && publicEpisodeFile.length() > 0L -> {
                        retriever.setDataSource(publicEpisodeFile.absolutePath)
                    }
                    legacyPublicFile.exists() && legacyPublicFile.length() > 0L -> {
                        retriever.setDataSource(legacyPublicFile.absolutePath)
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
        val file = ProjectStoragePaths.getScene1RefFrameFile(context)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun deleteMasterVisualAssetFiles(): Int {
        var deleted = 0
        runCatching {
            ProjectStoragePaths.getProjectDir(context).listFiles()?.forEach { file ->
                val lower = file.name.lowercase(Locale.US)
                if (file.isFile &&
                    (lower.startsWith("master_char_") || lower.startsWith("master_loc_")) &&
                    (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".webp"))
                ) {
                    if (file.delete()) deleted++
                }
            }
        }
        return deleted
    }

    fun saveMasterVisualAssetImage(
        assetId: String,
        sourceUri: Uri
    ): File? {
        val destFile = ProjectStoragePaths.getMasterAssetFile(context, assetId)
        val tempFile = File(destFile.parentFile ?: context.filesDir, "${destFile.nameWithoutExtension}.${System.currentTimeMillis()}.tmp")

        return runCatching {
            val decodedBitmap = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
            if (decodedBitmap != null) {
                try {
                    FileOutputStream(tempFile).use { fos ->
                        decodedBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                    }
                } finally {
                    runCatching { decodedBitmap.recycle() }
                }
            } else {
                val input = context.contentResolver.openInputStream(sourceUri) ?: return@runCatching null
                input.use { src ->
                    FileOutputStream(tempFile).use { dst ->
                        src.copyTo(dst)
                    }
                }
            }

            if (!tempFile.exists() || tempFile.length() <= 1_024L) {
                tempFile.delete()
                return@runCatching null
            }
            destFile.parentFile?.mkdirs()
            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.inputStream().use { src ->
                    FileOutputStream(destFile).use { dst ->
                        src.copyTo(dst)
                    }
                }
                tempFile.delete()
            }
            destFile.takeIf { it.exists() && it.length() > 1_024L }
        }.onFailure {
            runCatching { tempFile.delete() }
        }.getOrNull()
    }

    fun extractScene1ReferenceFrame(
        clipUri: Uri? = null,
        localPath: String? = null
    ): File? {
        return runCatching {
            val primaryFlowFile = ProjectStoragePaths.getSceneClipFile(context, 1)
            val pathFile = localPath?.takeIf { it.isNotBlank() }?.let { File(it) }

            val retriever = MediaMetadataRetriever()
            try {
                when {
                    primaryFlowFile.exists() && primaryFlowFile.length() > 10_000L -> {
                        retriever.setDataSource(primaryFlowFile.absolutePath)
                    }
                    pathFile != null && pathFile.exists() && pathFile.length() > 10_000L -> {
                        retriever.setDataSource(pathFile.absolutePath)
                    }
                    clipUri != null -> {
                        retriever.setDataSource(context, clipUri)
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
                    val outJpg = ProjectStoragePaths.getScene1RefFrameFile(context)
                    outJpg.parentFile?.mkdirs()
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
        val cleanedVoText = cleanNarrationForTts(voiceOverText)
        if (cleanedVoText.isBlank()) return null
        val outFile = File(context.cacheDir, "karyaflow_vo_${System.currentTimeMillis()}.wav")
        if (outFile.exists()) outFile.delete()

        if (!useDemoMode && geminiService != null && geminiService.hasApiKey) {
            val geminiRes = withTimeoutOrNull(45_000L) {
                geminiService.synthesizeGeminiTtsWav(
                    voiceOverText = cleanedVoText,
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
        driveTreeUri: String? = null,
        seriesTitle: String = "",
        episodeNumber: Int = 1,
        episodeTitle: String = "",
        bgmMood: DramaBgmMood = DramaBgmMood.NONE,
        customBgmUri: String? = null
    ): Result<DownloadedClip> {
        val safeTargetCount = expectedSceneCount.coerceIn(3, 12)
        val safeDurationPerScene = expectedSceneDurationSec.coerceIn(5, 10)
        val orderedClips = sceneClips
            .filter { it.sceneIndex in 1..safeTargetCount && it.localUri.isNotBlank() }
            .sortedBy { it.sceneIndex }
            .distinctBy { it.sceneIndex }

        val safeEpisodeNum = episodeNumber.coerceAtLeast(1)
        if (orderedClips.size < safeTargetCount) {
            val firstClipName = buildEpisodeSceneClipFileName(safeEpisodeNum, 1, isDramaSeries)
            val lastClipName = buildEpisodeSceneClipFileName(safeEpisodeNum, safeTargetCount, isDramaSeries)
            return Result.failure(
                IllegalStateException(
                    "Butuh tepat $safeTargetCount klip ($firstClipName s.d. $lastClipName) sebelum digabungkan. Baru tersedia ${orderedClips.size}/$safeTargetCount klip."
                )
            )
        }

        val totalDurationSec = safeTargetCount * safeDurationPerScene
        val targetAspectRatioFloat = if (aspectRatioCode == "16:9") 16f / 9f else 9f / 16f
        val timestamp = System.currentTimeMillis()
        val finalFileName = if (isDramaSeries) {
            "FINAL_EP${safeEpisodeNum}_${totalDurationSec}s_$timestamp.mp4"
        } else {
            "FINAL_${totalDurationSec}s_$timestamp.mp4"
        }
        val tempOutFile = File(context.cacheDir, finalFileName)
        if (tempOutFile.exists()) tempOutFile.delete()

        val clipDurationsMs = withContext(Dispatchers.IO) {
            orderedClips.map { clip ->
                measureClipDurationMs(clip, safeDurationPerScene * 1000L)
            }
        }
        val totalMeasuredDurationMs = clipDurationsMs.sum().coerceAtLeast(safeTargetCount * 1000L)

        val activeVoSceneSet: Set<Int> = if (isDramaSeries) {
            scenes
                .filter { scene ->
                    val allowSceneVo = !(safeEpisodeNum >= 2 && scene.sceneIndex == 1)
                    val clipForScene = orderedClips.find { it.sceneIndex == scene.sceneIndex }
                    val hasExistingAudio = clipForScene != null && clipHasAudioTrack(clipForScene)
                    allowSceneVo && scene.voEnabled && scene.narasiVo.isNotBlank() && !hasExistingAudio
                }
                .map { it.sceneIndex }
                .toSet()
        } else {
            emptyList()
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

        val shouldBuildUnifiedDramaAudioMix = (isDramaSeries || bgmMood != DramaBgmMood.NONE)
        val masterMixWavFile: File? = if (shouldBuildUnifiedDramaAudioMix) {
            withContext(Dispatchers.IO) {
                buildUnifiedDramaMixWav(
                    orderedClips = orderedClips,
                    clipDurationsMs = clipDurationsMs,
                    voWavFile = voWavFile,
                    activeVoSceneSet = activeVoSceneSet,
                    isDramaSeries = isDramaSeries,
                    bgmMood = bgmMood,
                    customBgmUri = customBgmUri,
                    totalDurationMs = totalMeasuredDurationMs
                )
            }
        } else {
            null
        }

        val effectiveAudioTrackFile = masterMixWavFile ?: voWavFile
        val usesPreMixedMasterAudio = (masterMixWavFile != null)
        val overlayBitmaps = mutableListOf<Bitmap>()

        @OptIn(UnstableApi::class)
        suspend fun runTransformerExport(
            preserveMetaAudio: Boolean,
            allowSubtitleOverlay: Boolean,
            allowDramaTitleAndCliffhanger: Boolean,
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

                    val sharedTransparentBitmap = if ((allowSubtitleOverlay || (isDramaSeries && allowDramaTitleAndCliffhanger)) && useExactResolution) {
                        Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888).apply {
                            eraseColor(android.graphics.Color.TRANSPARENT)
                        }.also { overlayBitmaps.add(it) }
                    } else null

                    val videoItems = orderedClips.mapIndexed { clipIdx, clip ->
                        val clipDurMs = clipDurationsMs.getOrElse(clipIdx) { safeDurationPerScene * 1000L }
                        val isFirstClip = clipIdx == 0
                        val isLastClip = clipIdx == orderedClips.lastIndex
                        val cliffStartUs = ((clipDurMs - 2_500L).coerceAtLeast(clipDurMs / 2L)) * 1000L
                        val sceneMeta = scenes.firstOrNull { it.sceneIndex == clip.sceneIndex }
                        val clipHasVo = if (isDramaSeries) {
                            clip.sceneIndex in activeVoSceneSet && effectiveAudioTrackFile != null
                        } else {
                            effectiveAudioTrackFile != null
                        }

                        val videoEffectsList = buildList<Effect> {
                            add(targetPresentation)

                            // Pillar 3 Layer 3a: Cliffhanger zoom punch-in on final 3 seconds
                            if (isDramaSeries && allowDramaTitleAndCliffhanger && useExactResolution && isLastClip) {
                                val cliffDurUs = ((clipDurMs * 1000L) - cliffStartUs).coerceAtLeast(1_500_000L).toFloat()
                                add(object : MatrixTransformation {
                                    override fun getMatrix(presentationTimeUs: Long): Matrix {
                                        val matrix = Matrix()
                                        if (presentationTimeUs > cliffStartUs) {
                                            val progress = ((presentationTimeUs - cliffStartUs).toFloat() / cliffDurUs).coerceIn(0f, 1f)
                                            val zoom = 1.0f + (0.14f * progress)
                                            matrix.setScale(zoom, zoom)
                                        }
                                        return matrix
                                    }
                                })
                            }

                            if (useExactResolution) {
                                val activeOverlays = mutableListOf<TextureOverlay>()

                                // Pillar 3 Layer 1: Opening Series & Episode Title Card (00:00 - 00:03) on Clip 1 of ALL episodes
                                if (isDramaSeries && allowDramaTitleAndCliffhanger && isFirstClip && sharedTransparentBitmap != null) {
                                    val titleOverlay = createOpeningEpisodeTitleOverlay(
                                        episodeNumber = safeEpisodeNum,
                                        seriesTitle = seriesTitle,
                                        episodeTitle = episodeTitle,
                                        isLandscape = isLandscape,
                                        transparentBitmap = sharedTransparentBitmap,
                                        overlayBitmaps = overlayBitmaps
                                    )
                                    if (titleOverlay != null) activeOverlays.add(titleOverlay)
                                }

                                // Pillar 3 Layer 2: Auto-Subtitle DramaBox (hidden on final 3s Cliffhanger End-Card)
                                if (allowSubtitleOverlay) {
                                    val hideAfterUs = if (isDramaSeries && allowDramaTitleAndCliffhanger && isLastClip) {
                                        cliffStartUs
                                    } else {
                                        null
                                    }
                                    val sceneOverlay = createSceneSubtitleOverlay(
                                        clip = clip,
                                        sceneMeta = sceneMeta,
                                        isDramaSeries = isDramaSeries,
                                        episodeNumber = safeEpisodeNum,
                                        isLandscape = isLandscape,
                                        overlayBitmaps = overlayBitmaps,
                                        hideAfterUs = hideAfterUs,
                                        transparentBitmap = sharedTransparentBitmap
                                    )
                                    if (sceneOverlay != null) activeOverlays.add(sceneOverlay)
                                }

                                // Pillar 3 Layer 3b: Cliffhanger End-Card ("BERSAMBUNG KE EPISODE ...")
                                if (isDramaSeries && allowDramaTitleAndCliffhanger && isLastClip && sharedTransparentBitmap != null) {
                                    val endCardOverlay = createCliffhangerEndCardOverlay(
                                        nextEpisodeNumber = safeEpisodeNum + 1,
                                        cliffStartUs = cliffStartUs,
                                        isLandscape = isLandscape,
                                        transparentBitmap = sharedTransparentBitmap,
                                        overlayBitmaps = overlayBitmaps
                                    )
                                    if (endCardOverlay != null) activeOverlays.add(endCardOverlay)
                                }

                                if (activeOverlays.isNotEmpty()) {
                                    add(OverlayEffect(ImmutableList.copyOf(activeOverlays)))
                                }
                            }
                        }

                        val audioProcessorsList: List<AudioProcessor> = if (!preserveMetaAudio || usesPreMixedMasterAudio) {
                            emptyList()
                        } else if (isDramaSeries) {
                            if (clipHasVo) {
                                listOf(VolumeScalingAudioProcessor(0.25f))
                            } else {
                                emptyList()
                            }
                        } else if (effectiveAudioTrackFile != null) {
                            listOf(VolumeScalingAudioProcessor(0.20f))
                        } else {
                            emptyList()
                        }

                        val builder = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(clip.localUri)))
                            .setEffects(Effects(audioProcessorsList, videoEffectsList))
                        if (!preserveMetaAudio || usesPreMixedMasterAudio) {
                            builder.setRemoveAudio(true)
                        }
                        builder.build()
                    }
                    val videoSequence = EditedMediaItemSequence(videoItems)

                    val composition = if (effectiveAudioTrackFile != null) {
                        val audioItem = EditedMediaItem.Builder(
                            MediaItem.fromUri(Uri.fromFile(effectiveAudioTrackFile))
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
                allowDramaTitleAndCliffhanger = isDramaSeries,
                useExactResolution = true
            )
            if (exportResult.isFailure && (burnSubtitleOverlay || isDramaSeries)) {
                exportResult = runTransformerExport(
                    preserveMetaAudio = true,
                    allowSubtitleOverlay = burnSubtitleOverlay,
                    allowDramaTitleAndCliffhanger = false,
                    useExactResolution = true
                )
            }
            if (exportResult.isFailure && burnSubtitleOverlay) {
                exportResult = runTransformerExport(
                    preserveMetaAudio = true,
                    allowSubtitleOverlay = false,
                    allowDramaTitleAndCliffhanger = false,
                    useExactResolution = true
                )
            }
            if (exportResult.isFailure) {
                exportResult = runTransformerExport(
                    preserveMetaAudio = true,
                    allowSubtitleOverlay = false,
                    allowDramaTitleAndCliffhanger = false,
                    useExactResolution = false
                )
            }
            if (exportResult.isFailure) {
                exportResult = runTransformerExport(
                    preserveMetaAudio = false,
                    allowSubtitleOverlay = false,
                    allowDramaTitleAndCliffhanger = false,
                    useExactResolution = false
                )
            }

            if (exportResult.isFailure) {
                return Result.failure(exportResult.exceptionOrNull() ?: IllegalStateException("Gagal merender video final."))
            }

            withContext(Dispatchers.IO) {
                runCatching {
                    val episodeDir = ProjectStoragePaths.getEpisodeDir(
                        context = context,
                        episodeNumber = safeEpisodeNum
                    )
                    val privateFinal = File(episodeDir, finalFileName)
                    tempOutFile.copyTo(privateFinal, overwrite = true)
                }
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
            runCatching { if (masterMixWavFile?.exists() == true) masterMixWavFile.delete() }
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

    private fun buildUnifiedDramaMixWav(
        orderedClips: List<DownloadedClip>,
        clipDurationsMs: List<Long>,
        voWavFile: File?,
        activeVoSceneSet: Set<Int>,
        isDramaSeries: Boolean,
        bgmMood: DramaBgmMood,
        customBgmUri: String?,
        totalDurationMs: Long
    ): File? {
        val sampleRate = 24000
        val outMixFile = File(context.cacheDir, "karyaflow_master_mix_${System.currentTimeMillis()}.wav")
        if (outMixFile.exists()) outMixFile.delete()

        return try {
            val totalSamples = (((totalDurationMs * sampleRate) / 1000L).toInt()).coerceAtLeast(sampleRate)
            val clipTrack = FloatArray(totalSamples)
            val speechMaskTrack = FloatArray(totalSamples)

            var cursorSample = 0
            orderedClips.forEachIndexed { idx, clip ->
                val durMs = clipDurationsMs.getOrElse(idx) { 10_000L }
                val segSamples = (((durMs * sampleRate) / 1000L).toInt()).coerceAtLeast(1)
                val endSample = (cursorSample + segSamples).coerceAtMost(totalSamples)
                val actualSegSamples = (endSample - cursorSample).coerceAtLeast(0)
                if (actualSegSamples > 0) {
                    val clipPcm = extractMediaAudioSamples24k(
                        clip = clip,
                        targetSamples = actualSegSamples
                    )
                    val hasVoInClip = if (isDramaSeries) {
                        clip.sceneIndex in activeVoSceneSet && voWavFile != null
                    } else {
                        voWavFile != null
                    }
                    val clipGain = if (hasVoInClip) 0.25f else 1.0f
                    val copyLen = minOf(clipPcm.size, actualSegSamples)
                    for (i in 0 until copyLen) {
                        val s = clipPcm[i].toFloat()
                        clipTrack[cursorSample + i] = s * clipGain
                        speechMaskTrack[cursorSample + i] = speechMaskTrack[cursorSample + i] + (s * clipGain)
                    }
                }
                cursorSample = endSample
            }

            if (voWavFile != null && voWavFile.exists() && voWavFile.length() > 44L) {
                val voBytes = extractPcm16Mono24k(voWavFile)
                val voShorts = bytesToShortsLe(voBytes)
                val copyLen = minOf(voShorts.size, totalSamples)
                for (i in 0 until copyLen) {
                    val v = voShorts[i].toFloat()
                    clipTrack[i] = clipTrack[i] + v
                    speechMaskTrack[i] = speechMaskTrack[i] + (v * 1.25f)
                }
            }

            val bgmTrack: ShortArray? = when (bgmMood) {
                DramaBgmMood.NONE -> null
                DramaBgmMood.CUSTOM_MP3 -> {
                    val customDecoded = customBgmUri?.takeIf { it.isNotBlank() }?.let { uriStr ->
                        decodeAudioUriToSamples24k(Uri.parse(uriStr), totalSamples, loopToTarget = true)
                    }
                    customDecoded ?: generateDramaticBgmPcm24k(DramaBgmMood.TEGANG_MISTERI, totalSamples)
                }
                else -> generateDramaticBgmPcm24k(bgmMood, totalSamples)
            }

            if (bgmTrack != null) {
                val windowSize = (sampleRate / 20).coerceAtLeast(1) // 50ms RMS window
                var currentDuckGain = 0.45f
                val attackCoeff = 0.22f
                val releaseCoeff = 0.05f
                var windowIdx = 0
                while (windowIdx < totalSamples) {
                    val winEnd = (windowIdx + windowSize).coerceAtMost(totalSamples)
                    var sumSq = 0.0
                    for (i in windowIdx until winEnd) {
                        val v = speechMaskTrack[i].toDouble()
                        sumSq += v * v
                    }
                    val rms = sqrt(sumSq / (winEnd - windowIdx).coerceAtLeast(1))
                    val targetGain = if (rms > 420.0) 0.20f else 0.45f
                    val coeff = if (targetGain < currentDuckGain) attackCoeff else releaseCoeff
                    currentDuckGain += (targetGain - currentDuckGain) * coeff
                    for (i in windowIdx until winEnd) {
                        clipTrack[i] = clipTrack[i] + (bgmTrack[i].toFloat() * currentDuckGain)
                    }
                    windowIdx = winEnd
                }
            }

            if (isDramaSeries || bgmMood != DramaBgmMood.NONE) {
                addClimaxSfxToFloatMix(clipTrack, sampleRate, totalDurationMs)
            }

            val outBytes = ByteArray(totalSamples * 2)
            val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until totalSamples) {
                val norm = clipTrack[i] / 32767.0f
                val limited = if (kotlin.math.abs(norm) > 0.85f) {
                    (tanh((norm * 0.92).toDouble()).toFloat()) * 32767.0f
                } else {
                    clipTrack[i]
                }
                val clamped = limited.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                outBuf.putShort(clamped)
            }

            FileOutputStream(outMixFile).use { fos ->
                fos.write(buildWavHeader(totalDataSize = outBytes.size, sampleRate = sampleRate, channels = 1, bitsPerSample = 16))
                fos.write(outBytes)
            }
            outMixFile.takeIf { it.exists() && it.length() > 44L }
        } catch (_: Throwable) {
            runCatching { if (outMixFile.exists()) outMixFile.delete() }
            null
        }
    }

    private fun bytesToShortsLe(bytes: ByteArray): ShortArray {
        val count = bytes.size / 2
        if (count <= 0) return ShortArray(0)
        val out = ShortArray(count)
        val buf = ByteBuffer.wrap(bytes, 0, count * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            out[i] = buf.getShort()
        }
        return out
    }

    private fun extractMediaAudioSamples24k(
        clip: DownloadedClip,
        targetSamples: Int
    ): ShortArray {
        val localFile = clip.localPath.takeIf { it.isNotBlank() }?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
        val uri = if (localFile != null) Uri.fromFile(localFile) else Uri.parse(clip.localUri)
        return decodeAudioUriToSamples24k(uri, targetSamples, loopToTarget = false)
            ?: ShortArray(targetSamples)
    }

    private fun decodeAudioUriToSamples24k(
        uri: Uri,
        targetSamples: Int,
        loopToTarget: Boolean
    ): ShortArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                extractor.setDataSource(uri.path!!)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            var audioTrack = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrack < 0 || trackFormat == null) return null
            val mime = trackFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            extractor.selectTrack(audioTrack)

            var srcSampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            } else 44100
            var srcChannels = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else 2

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            val decodedMonoFloats = ArrayList<Short>(targetSamples)
            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            val maxSourceResampledLimit = if (loopToTarget) targetSamples else targetSamples

            var stepCounter = 0
            while (!sawOutputEos && stepCounter < 20_000) {
                stepCounter++
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val leBuf = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN)
                            val frameCount = bufferInfo.size / (2 * srcChannels)
                            if (frameCount > 0) {
                                val monoChunk = ShortArray(frameCount)
                                for (f in 0 until frameCount) {
                                    var sum = 0
                                    for (c in 0 until srcChannels) {
                                        if (leBuf.remaining() >= 2) {
                                            sum += leBuf.short.toInt()
                                        }
                                    }
                                    monoChunk[f] = (sum / srcChannels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                                }
                                if (srcSampleRate == 24000) {
                                    for (s in monoChunk) {
                                        if (decodedMonoFloats.size >= maxSourceResampledLimit) break
                                        decodedMonoFloats.add(s)
                                    }
                                } else {
                                    val dstCount = ((frameCount.toLong() * 24000L) / srcSampleRate.toLong()).toInt().coerceAtLeast(1)
                                    for (d in 0 until dstCount) {
                                        if (decodedMonoFloats.size >= maxSourceResampledLimit) break
                                        val srcPos = (d.toDouble() * frameCount.toDouble()) / dstCount.toDouble()
                                        val i0 = srcPos.toInt().coerceIn(0, frameCount - 1)
                                        val i1 = (i0 + 1).coerceIn(0, frameCount - 1)
                                        val frac = srcPos - i0
                                        val interp = (monoChunk[i0] * (1.0 - frac) + monoChunk[i1] * frac).toInt()
                                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                                        decodedMonoFloats.add(interp)
                                    }
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0 ||
                            decodedMonoFloats.size >= maxSourceResampledLimit
                        ) {
                            sawOutputEos = true
                        }
                    }
                }
            }

            if (decodedMonoFloats.isEmpty()) return null
            val out = ShortArray(targetSamples)
            val srcSize = decodedMonoFloats.size
            if (loopToTarget) {
                for (i in 0 until targetSamples) {
                    out[i] = decodedMonoFloats[i % srcSize]
                }
            } else {
                val copyCount = minOf(srcSize, targetSamples)
                for (i in 0 until copyCount) {
                    out[i] = decodedMonoFloats[i]
                }
            }
            out
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun generateDramaticBgmPcm24k(
        mood: DramaBgmMood,
        totalSamples: Int
    ): ShortArray {
        val sampleRate = 24000
        val out = ShortArray(totalSamples)
        if (totalSamples <= 0) return out

        // Mood-specific harmonic progressions (Hz): dark/suspense, heartbreak minor, warm romantic, corporate tension
        val chords: List<DoubleArray> = when (mood) {
            DramaBgmMood.TEGANG_MISTERI -> listOf(
                doubleArrayOf(73.42, 146.83, 174.61, 220.00), // Dm
                doubleArrayOf(69.30, 138.59, 174.61, 207.65), // C#dim/F
                doubleArrayOf(65.41, 130.81, 155.56, 196.00), // Cm
                doubleArrayOf(55.00, 110.00, 138.59, 164.81)  // A7 tension
            )
            DramaBgmMood.SEDIH_PENGKHIANATAN -> listOf(
                doubleArrayOf(65.41, 130.81, 155.56, 196.00), // Cm
                doubleArrayOf(51.91, 103.83, 155.56, 196.00), // Abmaj7
                doubleArrayOf(58.27, 116.54, 146.83, 174.61), // Bb
                doubleArrayOf(49.00, 98.00, 146.83, 174.61)   // Gsus4 -> G
            )
            DramaBgmMood.ROMANTIS_EMOSIONAL -> listOf(
                doubleArrayOf(87.31, 174.61, 220.00, 261.63), // Fmaj7
                doubleArrayOf(73.42, 146.83, 174.61, 220.00), // Dm7
                doubleArrayOf(58.27, 116.54, 146.83, 174.61), // Bbmaj7
                doubleArrayOf(65.41, 130.81, 164.81, 196.00)  // C
            )
            DramaBgmMood.KONFLIK_CEO -> listOf(
                doubleArrayOf(55.00, 110.00, 130.81, 164.81), // Am
                doubleArrayOf(49.00, 98.00, 123.47, 146.83),  // G/B
                doubleArrayOf(43.65, 87.31, 130.81, 164.81),  // Fmaj7
                doubleArrayOf(41.20, 82.41, 123.47, 164.81)   // E tension
            )
            DramaBgmMood.CUSTOM_MP3, DramaBgmMood.NONE -> return out
        }

        val barDurationSamples = sampleRate * 5 // 5s per chord bar
        val fadeInSamples = (sampleRate * 0.8).toInt().coerceAtLeast(1)
        val fadeOutSamples = (sampleRate * 1.5).toInt().coerceAtLeast(1)
        val pulseFreqHz = when (mood) {
            DramaBgmMood.TEGANG_MISTERI -> 1.0
            DramaBgmMood.KONFLIK_CEO -> 1.5
            DramaBgmMood.SEDIH_PENGKHIANATAN -> 0.5
            else -> 0.65
        }

        var phase0 = 0.0
        var phase1 = 0.0
        var phase2 = 0.0
        var phase3 = 0.0
        val twoPiOverSr = (2.0 * PI) / sampleRate.toDouble()

        for (i in 0 until totalSamples) {
            val chordIdx = (i / barDurationSamples) % chords.size
            val barPos = (i % barDurationSamples).toDouble() / barDurationSamples.toDouble()
            val chord = chords[chordIdx]
            phase0 += chord[0] * twoPiOverSr
            phase1 += chord[1] * twoPiOverSr
            phase2 += chord[2] * twoPiOverSr
            phase3 += chord[3] * twoPiOverSr

            val pad = (sin(phase0) * 0.40) +
                (sin(phase1) * 0.28) +
                (sin(phase2) * 0.18) +
                (sin(phase3) * 0.14)

            // Soft piano/bell emotional pluck every half bar
            val motifProgress = (barPos * 2.0) % 1.0
            val pluckEnv = exp(-motifProgress * 5.2)
            val motifTone = sin(phase3 * 2.0) * 0.22 * pluckEnv

            // Heartbeat tension pulse
            val tSec = i.toDouble() / sampleRate.toDouble()
            val pulseLfo = 0.80 + 0.20 * sin(2.0 * PI * pulseFreqHz * tSec)

            // Global smooth envelope + subtle swell in final 20%
            val fadeIn = if (i < fadeInSamples) i.toDouble() / fadeInSamples else 1.0
            val distFromEnd = totalSamples - 1 - i
            val fadeOut = if (distFromEnd < fadeOutSamples) distFromEnd.toDouble() / fadeOutSamples else 1.0
            val climaxSwell = if (i > (totalSamples * 0.78).toInt()) 1.18 else 1.0

            val sampleVal = (pad * pulseLfo + motifTone) * fadeIn * fadeOut * climaxSwell * 12500.0
            out[i] = sampleVal.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun addClimaxSfxToFloatMix(
        mix: FloatArray,
        sampleRate: Int,
        totalDurationMs: Long
    ) {
        if (mix.isEmpty() || totalDurationMs < 12_000L) return

        fun injectImpactAtMs(centerMs: Long, peakAmplitude: Float, riserMs: Long, tailMs: Long) {
            val centerSample = ((centerMs * sampleRate) / 1000L).toInt().coerceIn(0, mix.lastIndex)
            val riserSamples = ((riserMs * sampleRate) / 1000L).toInt().coerceAtLeast(1)
            val tailSamples = ((tailMs * sampleRate) / 1000L).toInt().coerceAtLeast(1)

            // Cinematic reverse whoosh-riser leading into hit
            val startRiser = (centerSample - riserSamples).coerceAtLeast(0)
            var riserPhase = 0.0
            for (idx in startRiser until centerSample) {
                val p = (idx - startRiser).toDouble() / riserSamples.toDouble()
                val freq = 80.0 + (260.0 * p * p)
                riserPhase += (2.0 * PI * freq) / sampleRate.toDouble()
                val env = ((p * p) * 0.45).toFloat()
                mix[idx] = mix[idx] + (sin(riserPhase).toFloat() * peakAmplitude * env)
            }

            // Deep sub-bass boom impact + metallic shimmer decay
            val endTail = (centerSample + tailSamples).coerceAtMost(mix.size)
            var boomPhase = 0.0
            var subPhase = 0.0
            for (idx in centerSample until endTail) {
                val tSec = (idx - centerSample).toDouble() / sampleRate.toDouble()
                val tailDurSec = tailSamples.toDouble() / sampleRate.toDouble()
                val env = exp(-tSec * (4.2 / tailDurSec.coerceAtLeast(0.5))).toFloat()
                val freq = 95.0 * exp(-tSec * 2.5) + 38.0
                boomPhase += (2.0 * PI * freq) / sampleRate.toDouble()
                subPhase += (2.0 * PI * 44.0) / sampleRate.toDouble()
                val body = (sin(boomPhase) * 0.72 + cos(subPhase) * 0.28).toFloat()
                mix[idx] = mix[idx] + (body * peakAmplitude * env)
            }
        }

        // Climax 1: Scene 6 transition (~50s on 60s video)
        val firstClimaxMs = if (totalDurationMs >= 52_000L) 50_000L else (totalDurationMs * 0.83).toLong()
        injectImpactAtMs(centerMs = firstClimaxMs, peakAmplitude = 15_500f, riserMs = 1_100L, tailMs = 1_600L)

        // Climax 2: Cliffhanger shock hit (~58s on 60s video)
        val secondClimaxMs = if (totalDurationMs >= 58_500L) 58_000L else (totalDurationMs - 2_000L).coerceAtLeast(firstClimaxMs + 2_500L)
        if (secondClimaxMs < totalDurationMs - 400L) {
            injectImpactAtMs(centerMs = secondClimaxMs, peakAmplitude = 18_000f, riserMs = 900L, tailMs = 1_800L)
        }
    }

    @OptIn(UnstableApi::class)
    private fun createOpeningEpisodeTitleOverlay(
        episodeNumber: Int,
        seriesTitle: String,
        episodeTitle: String,
        isLandscape: Boolean,
        transparentBitmap: Bitmap,
        overlayBitmaps: MutableList<Bitmap>
    ): BitmapOverlay? {
        val frameWidth = if (isLandscape) 1920 else 1080
        val frameHeight = if (isLandscape) 1080 else 1920
        val cleanSeriesTitle = seriesTitle.trim()
            .ifBlank { "SERIAL DRAMA EKSKLUSIF" }
            .uppercase(Locale("id", "ID"))
            .take(44)
        val rawEpTitle = episodeTitle.trim()
            .replace(Regex("^(?:EPISODE|EP)\\s*\\d+\\s*[:\\-–—]?\\s*", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { if (episodeNumber <= 1) "AWAL PERTEMUAN" else "KELANJUTAN KONFLIK" }
            .uppercase(Locale("id", "ID"))
            .take(44)
        val line1Text = cleanSeriesTitle
        val line2Text = "EPISODE $episodeNumber — $rawEpTitle"

        fun renderTitleBitmap(alphaFraction: Float): Bitmap {
            val bmp = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(android.graphics.Color.TRANSPARENT)
            val canvas = Canvas(bmp)
            val alphaInt = (255f * alphaFraction).toInt().coerceIn(0, 255)

            val seriesPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(alphaInt, 255, 213, 79) // #FFD54F gold
                textSize = if (isLandscape) 38f else 40f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                letterSpacing = 0.06f
                setShadowLayer(10f, 0f, 3f, android.graphics.Color.argb(alphaInt, 0, 0, 0))
            }
            val episodePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(alphaInt, 255, 255, 255)
                textSize = if (isLandscape) 25f else 27f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                letterSpacing = 0.03f
                setShadowLayer(8f, 0f, 2f, android.graphics.Color.argb(alphaInt, 0, 0, 0))
            }

            val maxBannerTextWidth = (frameWidth * 0.84f).toInt().coerceAtLeast(320)
            val line1Layout = StaticLayout.Builder.obtain(line1Text, 0, line1Text.length, seriesPaint, maxBannerTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(4f, 1.05f)
                .setMaxLines(2)
                .build()
            val line2Layout = StaticLayout.Builder.obtain(line2Text, 0, line2Text.length, episodePaint, maxBannerTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(4f, 1.05f)
                .setMaxLines(2)
                .build()

            val padX = 36f
            val padY = 20f
            val lineGap = 10f
            val boxW = minOf(frameWidth * 0.90f, maxBannerTextWidth + padX * 2f)
            val boxH = line1Layout.height + lineGap + line2Layout.height + padY * 2f
            val left = (frameWidth - boxW) / 2f
            val top = if (isLandscape) frameHeight * 0.08f else frameHeight * 0.11f
            val rect = RectF(left, top, left + boxW, top + boxH)

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb((148 * alphaFraction).toInt().coerceIn(0, 255), 11, 16, 33)
                style = Paint.Style.FILL
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb((165 * alphaFraction).toInt().coerceIn(0, 255), 255, 213, 79)
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRoundRect(rect, 20f, 20f, bgPaint)
            canvas.drawRoundRect(rect, 20f, 20f, borderPaint)

            val textLeftX = (frameWidth - maxBannerTextWidth) / 2f
            canvas.save()
            canvas.translate(textLeftX, top + padY)
            line1Layout.draw(canvas)
            canvas.restore()

            canvas.save()
            canvas.translate(textLeftX, top + padY + line1Layout.height + lineGap)
            line2Layout.draw(canvas)
            canvas.restore()

            return bmp
        }

        val bmpFull = renderTitleBitmap(1.0f).also { overlayBitmaps.add(it) }
        val bmpFade1 = renderTitleBitmap(0.72f).also { overlayBitmaps.add(it) }
        val bmpFade2 = renderTitleBitmap(0.42f).also { overlayBitmaps.add(it) }
        val bmpFade3 = renderTitleBitmap(0.16f).also { overlayBitmaps.add(it) }
        val overlaySettings = OverlaySettings.Builder().build()

        return object : BitmapOverlay() {
            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                return when {
                    presentationTimeUs < 1_850_000L -> bmpFull
                    presentationTimeUs < 2_250_000L -> bmpFade1
                    presentationTimeUs < 2_620_000L -> bmpFade2
                    presentationTimeUs < 2_980_000L -> bmpFade3
                    else -> transparentBitmap
                }
            }

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = overlaySettings
        }
    }

    @OptIn(UnstableApi::class)
    private fun createCliffhangerEndCardOverlay(
        nextEpisodeNumber: Int,
        cliffStartUs: Long,
        isLandscape: Boolean,
        transparentBitmap: Bitmap,
        overlayBitmaps: MutableList<Bitmap>
    ): BitmapOverlay? {
        val frameWidth = if (isLandscape) 1920 else 1080
        val frameHeight = if (isLandscape) 1080 else 1920
        val mainText = "BERSAMBUNG KE EPISODE $nextEpisodeNumber..."
        val subText = "Jangan lewatkan kelanjutan konfliknya!"

        fun renderEndCardBitmap(alphaFraction: Float): Bitmap {
            val bmp = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(android.graphics.Color.TRANSPARENT)
            val canvas = Canvas(bmp)

            // 35% dark cinematic scrim
            canvas.drawColor(android.graphics.Color.argb((90 * alphaFraction).toInt().coerceIn(0, 255), 0, 0, 0))

            val alphaInt = (255f * alphaFraction).toInt().coerceIn(0, 255)
            val maxTextWidth = (frameWidth * 0.84f).toInt().coerceAtLeast(320)
            val boldTypeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

            val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(alphaInt, 0, 0, 0)
                textSize = if (isLandscape) 52f else 54f
                typeface = boldTypeface
                style = Paint.Style.STROKE
                strokeWidth = 10f
                strokeJoin = Paint.Join.ROUND
                setShadowLayer(16f, 0f, 6f, android.graphics.Color.argb(alphaInt, 0, 0, 0))
            }
            val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(alphaInt, 255, 213, 79)
                textSize = if (isLandscape) 52f else 54f
                typeface = boldTypeface
                style = Paint.Style.FILL
            }
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(alphaInt, 255, 255, 255)
                textSize = if (isLandscape) 28f else 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(10f, 0f, 3f, android.graphics.Color.argb(alphaInt, 0, 0, 0))
            }

            val strokeLayout = StaticLayout.Builder.obtain(mainText, 0, mainText.length, strokePaint, maxTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(8f, 1.12f)
                .setMaxLines(3)
                .build()
            val fillLayout = StaticLayout.Builder.obtain(mainText, 0, mainText.length, fillPaint, maxTextWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(8f, 1.12f)
                .setMaxLines(3)
                .build()

            val leftX = (frameWidth - maxTextWidth) / 2f
            val topY = (frameHeight - fillLayout.height) / 2f - 20f

            canvas.save()
            canvas.translate(leftX, topY)
            strokeLayout.draw(canvas)
            fillLayout.draw(canvas)
            canvas.restore()

            val subWidth = subPaint.measureText(subText)
            canvas.drawText(subText, (frameWidth - subWidth) / 2f, topY + fillLayout.height + 52f, subPaint)
            return bmp
        }

        val bmpFadeIn = renderEndCardBitmap(0.55f).also { overlayBitmaps.add(it) }
        val bmpFull = renderEndCardBitmap(1.0f).also { overlayBitmaps.add(it) }
        val overlaySettings = OverlaySettings.Builder().build()

        return object : BitmapOverlay() {
            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                return when {
                    presentationTimeUs < cliffStartUs -> transparentBitmap
                    presentationTimeUs < cliffStartUs + 450_000L -> bmpFadeIn
                    else -> bmpFull
                }
            }

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = overlaySettings
        }
    }

    @OptIn(UnstableApi::class)
    private fun createSceneSubtitleOverlay(
        clip: DownloadedClip,
        sceneMeta: ScenePrompt?,
        isDramaSeries: Boolean,
        episodeNumber: Int,
        isLandscape: Boolean,
        overlayBitmaps: MutableList<Bitmap>,
        hideAfterUs: Long? = null,
        transparentBitmap: Bitmap? = null
    ): BitmapOverlay? {
        if (sceneMeta == null) return null

        val narasi = if (isDramaSeries && episodeNumber >= 2 && clip.sceneIndex == 1) {
            ""
        } else {
            sceneMeta.narasiVo.trim()
        }
        val dialog = sceneMeta.dialogAktor.trim().ifBlank { sceneMeta.voiceOverLine.trim() }

        fun wrapWithHideWindow(baseOverlay: BitmapOverlay): BitmapOverlay {
            if (hideAfterUs == null || transparentBitmap == null) return baseOverlay
            return object : BitmapOverlay() {
                override fun getBitmap(presentationTimeUs: Long): Bitmap {
                    return if (presentationTimeUs >= hideAfterUs) {
                        transparentBitmap
                    } else {
                        baseOverlay.getBitmap(presentationTimeUs)
                    }
                }

                override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                    return baseOverlay.getOverlaySettings(presentationTimeUs)
                }
            }
        }

        val sceneSpeakerRaw = sceneMeta.castInScene.getOrNull(((clip.sceneIndex - 1)).coerceAtLeast(0) % sceneMeta.castInScene.size)?.takeIf { it.isNotBlank() }
            ?: sceneMeta.castInScene.firstOrNull()?.takeIf { it.isNotBlank() }
        val sceneSpeaker = sceneSpeakerRaw?.replace(Regex("\\s*\\([^)]*\\)"), "")?.trim()

        if (!isDramaSeries) {
            val line = sceneMeta.voiceOverLine.trim().ifBlank { dialog.ifBlank { narasi } }
            val bmp = createDramaBoxSubtitleBitmap(
                rawText = line,
                defaultSpeaker = sceneSpeaker,
                isLandscape = isLandscape
            ) ?: return null
            overlayBitmaps.add(bmp)
            return wrapWithHideWindow(BitmapOverlay.createStaticBitmapOverlay(bmp, OverlaySettings.Builder().build()))
        }

        val fullTextForScene = if (clip.sceneIndex == 1 && narasi.isNotBlank() && dialog.isNotBlank()) {
            "$narasi $dialog"
        } else {
            dialog.ifBlank { narasi }
        }
        if (fullTextForScene.isBlank()) return null

        val speakerForScene = if (clip.sceneIndex == 1 && narasi.isNotBlank() && dialog.isBlank()) {
            "Narator"
        } else {
            sceneSpeaker
        }

        val (part1, part2) = splitDialogueIntoHalves(fullTextForScene)
        if (isDramaSeries && part2.isNotBlank()) {
            val bmpFirstHalf = createDramaBoxSubtitleBitmap(
                rawText = part1,
                defaultSpeaker = speakerForScene,
                isLandscape = isLandscape
            )
            val bmpSecondHalf = createDramaBoxSubtitleBitmap(
                rawText = part2,
                defaultSpeaker = speakerForScene,
                isLandscape = isLandscape
            )
            if (bmpFirstHalf != null && bmpSecondHalf != null) {
                overlayBitmaps.add(bmpFirstHalf)
                overlayBitmaps.add(bmpSecondHalf)
                val overlaySettings = OverlaySettings.Builder().build()
                return wrapWithHideWindow(
                    object : BitmapOverlay() {
                        override fun getBitmap(presentationTimeUs: Long): Bitmap {
                            return if (presentationTimeUs < 4_800_000L) bmpFirstHalf else bmpSecondHalf
                        }

                        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                            return overlaySettings
                        }
                    }
                )
            }
        }

        val singleBmp = createDramaBoxSubtitleBitmap(
            rawText = fullTextForScene,
            defaultSpeaker = speakerForScene,
            isLandscape = isLandscape
        ) ?: return null
        overlayBitmaps.add(singleBmp)
        return wrapWithHideWindow(BitmapOverlay.createStaticBitmapOverlay(singleBmp, OverlaySettings.Builder().build()))
    }

    private fun splitDialogueIntoHalves(fullText: String): Pair<String, String> {
        val trimmed = fullText.trim()
        if (trimmed.length <= 48) return trimmed to ""
        val mid = trimmed.length / 2
        val bestSplitIdx = listOf('.', '!', '?', ',', ';', ' ').map { punct ->
            trimmed.lastIndexOf(punct, mid + 16).takeIf { it > 10 } ?: -1
        }.maxOrNull()?.takeIf { it > 0 } ?: mid
        val first = trimmed.substring(0, bestSplitIdx).trim()
        val second = trimmed.substring(bestSplitIdx).trim().removePrefix(",").trim()
        if (second.isBlank()) {
            val words = trimmed.split(" ")
            val midWord = words.size / 2
            return words.take(midWord).joinToString(" ") to words.drop(midWord).joinToString(" ")
        }
        return first to second
    }

    private fun cleanNarrationForTts(text: String): String {
        return text
            .replace(Regex("(?i)^(?:Bacakan|Narasi|Voice Over|Tuliskan|Buatlah)[^:\\n]*[:\\-]\\s*"), "")
            .replace(Regex("(?i)\\(.*?(?:suara|narasi|instruksi|tone|emosi|bahasa).*?\\)"), "")
            .trim()
    }

    private fun clipHasAudioTrack(clip: DownloadedClip): Boolean {
        val extractor = MediaExtractor()
        return try {
            val path = clip.localPath.takeIf { it.isNotBlank() }
            if (path != null && File(path).exists()) {
                extractor.setDataSource(path)
            } else if (clip.localUri.isNotBlank()) {
                extractor.setDataSource(context, Uri.parse(clip.localUri), null)
            } else {
                return false
            }
            var hasAudio = false
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    hasAudio = true
                    break
                }
            }
            hasAudio
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { extractor.release() }
        }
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
                val rawSpeaker = match.groupValues[1].trim()
                val speaker = rawSpeaker.replace(Regex("\\s*\\([^)]*\\)"), "").trim()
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
        val rawFallback = defaultSpeaker?.trim()?.takeIf { it.isNotBlank() }
        val fallbackSpeaker = rawFallback?.replace(Regex("\\s*\\([^)]*\\)"), "")?.trim()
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

    private fun parseClipSceneSlot(
        fileName: String,
        activeEpisodeNumber: Int,
        isDramaSeries: Boolean,
        allowLegacyScenePrefix: Boolean
    ): Int? {
        if (!fileName.endsWith(".mp4", ignoreCase = true)) return null
        val trimmedName = fileName.trim()
        if (trimmedName.startsWith("FINAL_", ignoreCase = true)) {
            val epFinalMatch = Regex("""^FINAL_EP(\d+)_""", RegexOption.IGNORE_CASE).find(trimmedName)
            if (epFinalMatch != null && isDramaSeries) {
                val finalEp = epFinalMatch.groupValues.getOrNull(1)?.toIntOrNull()
                if (finalEp != null && finalEp != activeEpisodeNumber) return null
            }
            return 0
        }
        val epSceneMatch = Regex("""^ep(\d+)_scene_(\d+)(?:-\d+|_flow)?\.mp4$""", RegexOption.IGNORE_CASE)
            .find(trimmedName)
        if (epSceneMatch != null) {
            val epNum = epSceneMatch.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
            val sceneNum = epSceneMatch.groupValues.getOrNull(2)?.toIntOrNull() ?: return null
            if (epNum != activeEpisodeNumber) return null
            val validRange = resolveEpisodeGlobalSceneRange(epNum, 6)
            return when {
                sceneNum in validRange -> resolveEpisodeSlotIndex(sceneNum, true)
                sceneNum in 1..12 -> resolveEpisodeSlotIndex(sceneNum, isDramaSeries)
                else -> null
            }
        }
        if (isDramaSeries && activeEpisodeNumber >= 2 && !allowLegacyScenePrefix) {
            return null
        }
        val sceneMatch = Regex("""^(?:karyaflow_)?scene_(\d+)(?:-\d+|_flow)?\.mp4$""", RegexOption.IGNORE_CASE)
            .find(trimmedName)
        return sceneMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 }
    }

    fun scanMoviesFolderClips(
        activeEpisodeNumber: Int = ProjectStoragePaths.getActiveEpisodeNumber(context),
        isDramaSeries: Boolean = ProjectStoragePaths.isDramaSeriesActive(context)
    ): List<DownloadedClip> {
        val safeEp = activeEpisodeNumber.coerceAtLeast(1)
        val candidates = mutableListOf<ScannedClipCandidate>()

        fun scanDirectory(
            dir: File,
            isAppPrivateDir: Boolean,
            skipProjectsRoot: Boolean = true,
            allowLegacyScenePrefix: Boolean = false
        ) {
            if (!dir.exists() || !dir.isDirectory) return
            val skippedPrivateSubdirs = buildSet {
                add("databases")
                add("shared_prefs")
                add("no_backup")
                add("code_cache")
                add("app_webview")
                add("webview")
                if (skipProjectsRoot) add("projects")
            }
            dir.listFiles()?.forEach { file ->
                if (file.isDirectory) {
                    val lower = file.name.lowercase(Locale.US)
                    if (!isAppPrivateDir || !skippedPrivateSubdirs.any { lower == it || lower.contains(it) }) {
                        scanDirectory(file, isAppPrivateDir, skipProjectsRoot, allowLegacyScenePrefix)
                    }
                } else if (file.isFile && file.exists() && file.length() > 0L) {
                    val sceneIndex = parseClipSceneSlot(
                        fileName = file.name,
                        activeEpisodeNumber = safeEp,
                        isDramaSeries = isDramaSeries,
                        allowLegacyScenePrefix = allowLegacyScenePrefix
                    ) ?: return@forEach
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
            scanDirectory(
                ProjectStoragePaths.getEpisodeDir(context, episodeNumber = safeEp),
                isAppPrivateDir = true,
                skipProjectsRoot = false,
                allowLegacyScenePrefix = true
            )
            scanDirectory(context.filesDir, isAppPrivateDir = true, skipProjectsRoot = true, allowLegacyScenePrefix = !isDramaSeries || safeEp == 1)
            scanDirectory(context.cacheDir, isAppPrivateDir = true, skipProjectsRoot = true, allowLegacyScenePrefix = !isDramaSeries || safeEp == 1)
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            scanDirectory(File(publicDir, "KARYAFLOW_AI"), isAppPrivateDir = false, skipProjectsRoot = false, allowLegacyScenePrefix = !isDramaSeries || safeEp == 1)
            scanDirectory(File(publicDir, "KaryaFlow"), isAppPrivateDir = false, skipProjectsRoot = false, allowLegacyScenePrefix = !isDramaSeries || safeEp == 1)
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
                    val sceneIndex = parseClipSceneSlot(
                        fileName = name,
                        activeEpisodeNumber = safeEp,
                        isDramaSeries = isDramaSeries,
                        allowLegacyScenePrefix = !isDramaSeries || safeEp == 1
                    ) ?: continue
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

