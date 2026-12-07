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
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaScannerConnection
import android.net.Uri
import java.io.FileOutputStream
import java.nio.ByteBuffer
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.karyaflow.ai.data.remote.GeminiService
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.DownloadedClip
import com.karyaflow.ai.domain.model.GeminiVoiceOption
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
        val onComplete: (DownloadedClip) -> Unit
    )

    private var receiverRegistered = false

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            val pending = pendingDownloads.remove(id) ?: return
            val fileUri = downloadManager.getUriForDownloadedFile(id) ?: return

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
        onComplete: (DownloadedClip) -> Unit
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
            .setDescription("Mengunduh klip asli $sceneDurationSec detik ($aspectRatioCode) dari Meta AI")
            .setMimeType("video/mp4")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(
                Environment.DIRECTORY_MOVIES,
                "KARYAFLOW_AI/$fileName"
            )

        val downloadId = downloadManager.enqueue(request)
        pendingDownloads[downloadId] = PendingDownload(
            projectId = projectId,
            sceneIndex = safeIndex,
            fileName = fileName,
            driveTreeUri = driveTreeUri,
            onComplete = onComplete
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

    fun resetProductionFiles(): Int {
        var deletedCount = 0
        runCatching {
            val publicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val folder = File(publicDir, "KARYAFLOW_AI")
            if (folder.exists() && folder.isDirectory) {
                folder.listFiles()?.forEach { file ->
                    val name = file.name
                    val isSceneClip = name.startsWith("karyaflow_scene_") && name.endsWith(".mp4")
                    val isLastFrame = name == "last_frame.jpg"
                    if (isSceneClip || isLastFrame) {
                        if (file.delete()) {
                            deletedCount++
                        }
                    }
                }
            }

            val scenePattern = "karyaflow_scene_%"
            val selection = "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            context.contentResolver.delete(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                selection,
                arrayOf(scenePattern)
            )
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

        val targetLocale = if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) {
            Locale.US
        } else {
            Locale("id", "ID")
        }

        val success = withTimeoutOrNull(25_000L) {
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

                        val langResult = engine.setLanguage(targetLocale)
                        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                            langResult == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            engine.language = Locale.getDefault()
                        }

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
                            voiceOverText,
                            Bundle(),
                            outFile,
                            utteranceId
                        )
                        if (synthStatus != TextToSpeech.SUCCESS) {
                            runCatching { engine.shutdown() }
                            if (cont.isActive) cont.resume(false)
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

        return if (success && outFile.exists() && outFile.length() > 0L) outFile else null
    }

    @OptIn(UnstableApi::class)
    suspend fun mergeClipsWithVoiceOver(
        sceneClips: List<DownloadedClip>,
        expectedSceneCount: Int = 6,
        expectedSceneDurationSec: Int = 5,
        aspectRatioCode: String = "9:16",
        voiceOverText: String,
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

        val voWavFile = synthesizeVoiceOverWav(
            voiceOverText = voiceOverText,
            audienceTarget = audienceTarget,
            voiceOption = voiceOption,
            storyGenre = storyGenre,
            geminiService = geminiService,
            useDemoMode = useDemoMode
        )

        @OptIn(UnstableApi::class)
        suspend fun runTransformerExport(preserveMetaAudioAt20Percent: Boolean): Result<File> {
            if (tempOutFile.exists()) tempOutFile.delete()
            return withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val targetPresentation = Presentation.createForAspectRatio(
                        targetAspectRatioFloat,
                        Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                    )

                    val videoItems = orderedClips.map { clip ->
                        val builder = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(clip.localUri)))
                        if (preserveMetaAudioAt20Percent) {
                            val clipEffects = Effects(
                                listOf(VolumeScalingAudioProcessor(0.20f)),
                                listOf(targetPresentation)
                            )
                            builder.setEffects(clipEffects)
                        } else {
                            val clipEffects = Effects(emptyList(), listOf(targetPresentation))
                            builder.setRemoveAudio(true).setEffects(clipEffects)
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
            var exportResult = runTransformerExport(preserveMetaAudioAt20Percent = true)
            if (exportResult.isFailure) {
                exportResult = runTransformerExport(preserveMetaAudioAt20Percent = false)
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
            runCatching { if (tempOutFile.exists()) tempOutFile.delete() }
            runCatching { if (voWavFile?.exists() == true) voWavFile.delete() }
        }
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

    fun scanMoviesFolderClips(): List<DownloadedClip> {
        val results = mutableListOf<DownloadedClip>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATA
        )
        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
        } else {
            "${MediaStore.Video.Media.DATA} LIKE ?"
        }
        val selectionArgs = arrayOf("%KARYAFLOW_AI%")

        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "karyaflow_clip.mp4"
                    val path = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val sceneMatch = if (name.startsWith("FINAL_", ignoreCase = true)) {
                        0
                    } else {
                        Regex("scene_(\\d+)").find(name)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
                    }
                    results.add(
                        DownloadedClip(
                            sceneIndex = sceneMatch,
                            fileName = name,
                            localUri = contentUri.toString(),
                            localPath = path
                        )
                    )
                }
            }
        }
        return results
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

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val idLocale = Locale("id", "ID")
                val result = tts?.setLanguage(idLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.getDefault()
                }
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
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
            speakWithAndroidTts(text, audienceTarget)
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
                speakWithAndroidTts(text, audienceTarget)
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

    private fun speakWithAndroidTts(text: String, audienceTarget: AudienceTarget) {
        if (!isReady || text.isBlank()) {
            _isSpeaking.value = false
            return
        }
        val locale = if (audienceTarget == AudienceTarget.GLOBAL_ENGLISH) {
            Locale.US
        } else {
            Locale("id", "ID")
        }
        val res = tts?.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.language = Locale.getDefault()
        }
        _isSpeaking.value = true
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "karyaflow_vo_${System.currentTimeMillis()}")
    }

    fun stop() {
        playbackJob?.cancel()
        playbackJob = null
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

