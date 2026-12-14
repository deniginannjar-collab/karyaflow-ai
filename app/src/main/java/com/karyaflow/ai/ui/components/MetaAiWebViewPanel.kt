package com.karyaflow.ai.ui.components

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.karyaflow.ai.data.local.ProjectStoragePaths
import com.karyaflow.ai.data.remote.GeminiService
import com.karyaflow.ai.domain.model.AspectRatioOption
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.DramaCameraShot
import com.karyaflow.ai.domain.model.MasterVisualAsset
import com.karyaflow.ai.domain.model.MasterVisualAssetType
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.StoryGenre
import com.karyaflow.ai.domain.model.VideoRenderEngine
import com.karyaflow.ai.domain.model.buildEpisodeSceneClipFileName
import com.karyaflow.ai.domain.model.formatGlobalSceneNumber2
import com.karyaflow.ai.domain.model.resolveGlobalSceneNumber
import com.karyaflow.ai.domain.model.resolveRenderEngineForScene
import com.karyaflow.ai.ui.theme.CardBorder
import com.karyaflow.ai.ui.theme.CoolGray
import com.karyaflow.ai.ui.theme.CrispWhite
import com.karyaflow.ai.ui.theme.CyanGlow
import com.karyaflow.ai.ui.theme.ElectricIndigo
import com.karyaflow.ai.ui.theme.ElevatedIndigo
import com.karyaflow.ai.ui.theme.ObsidianBg
import com.karyaflow.ai.ui.theme.PureWhite
import com.karyaflow.ai.ui.theme.SlateNavy
import com.karyaflow.ai.ui.theme.StudioAmber
import com.karyaflow.ai.ui.theme.StudioInputBg
import com.karyaflow.ai.ui.theme.StudioRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

private const val DEFAULT_FLOW_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private const val MIN_VALID_FLOW_VIDEO_BYTES = 10_000L

private val flowFileWriteLock = Any()

private val flowVideoOkHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
}

private fun resolveFlowCookieHeader(videoUrl: String): String {
    val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return ""
    val direct = runCatching { cm.getCookie(videoUrl) }.getOrNull().orEmpty().trim()
    if (direct.isNotBlank()) return direct
    return runCatching { cm.getCookie("https://labs.google") }.getOrNull().orEmpty().trim()
}

private fun downloadFlowVideoToFile(
    videoUrl: String,
    userAgent: String,
    outFile: File
): Boolean {
    val effectiveUa = userAgent.ifBlank { DEFAULT_FLOW_CHROME_UA }
    val tempFile = File(outFile.parentFile, "${outFile.name}.${System.currentTimeMillis()}.tmp")

    fun commitTempFile(): Boolean {
        if (!tempFile.exists() || tempFile.length() <= MIN_VALID_FLOW_VIDEO_BYTES) {
            return false
        }
        synchronized(flowFileWriteLock) {
            outFile.parentFile?.mkdirs()
            if (outFile.exists()) outFile.delete()
            val moved = tempFile.renameTo(outFile)
            if (!moved) {
                tempFile.inputStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                }
                tempFile.delete()
            }
            return outFile.exists() && outFile.length() > MIN_VALID_FLOW_VIDEO_BYTES
        }
    }

    try {
        val okHttpSuccess = runCatching {
            val cookie = resolveFlowCookieHeader(videoUrl)
            val reqBuilder = Request.Builder()
                .url(videoUrl)
                .header("User-Agent", effectiveUa)
                .header("Referer", "https://labs.google/")
                .header("Origin", "https://labs.google")
                .header("Accept", "*/*")
            if (cookie.isNotBlank()) {
                reqBuilder.header("Cookie", cookie)
            }
            flowVideoOkHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching false
                val body = resp.body ?: return@runCatching false
                FileOutputStream(tempFile).use { out ->
                    body.byteStream().use { input ->
                        input.copyTo(out)
                    }
                }
                commitTempFile()
            }
        }.getOrDefault(false)

        if (okHttpSuccess) return true
        if (tempFile.exists()) tempFile.delete()

        val urlConnSuccess = runCatching {
            var currentUrl = videoUrl
            var redirects = 0
            while (redirects < 5) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 30_000
                    readTimeout = 120_000
                    setRequestProperty("User-Agent", effectiveUa)
                    setRequestProperty("Referer", "https://labs.google/")
                    setRequestProperty("Accept", "*/*")
                    val cookie = resolveFlowCookieHeader(currentUrl)
                    if (cookie.isNotBlank()) {
                        setRequestProperty("Cookie", cookie)
                    }
                }
                try {
                    val code = conn.responseCode
                    if (code in 300..399) {
                        val nextLoc = conn.getHeaderField("Location").orEmpty()
                        if (nextLoc.isBlank()) return@runCatching false
                        currentUrl = URL(URL(currentUrl), nextLoc).toString()
                        redirects++
                        continue
                    }
                    if (code !in 200..299) return@runCatching false
                    FileOutputStream(tempFile).use { out ->
                        conn.inputStream.use { input ->
                            input.copyTo(out)
                        }
                    }
                    return@runCatching commitTempFile()
                } finally {
                    conn.disconnect()
                }
            }
            false
        }.getOrDefault(false)

        return urlConnSuccess
    } finally {
        runCatching { if (tempFile.exists()) tempFile.delete() }
    }
}

private fun copyPromptToSystemClipboard(context: Context, label: String, promptText: String) {
    if (promptText.isBlank()) return
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, promptText))
    }
}

private data class PendingDmDownload(
    val sceneSlot: Int,
    val url: String,
    val userAgent: String,
    val episodeNumber: Int = 1,
    val isDramaSeries: Boolean = true
)

private data class DetectedDownloadMp4(
    val key: String,
    val outFile: File,
    val displayName: String
)

private val embeddedFlowSlotRegex = Regex("^karyaflow_flow_scene_(\\d+)_", RegexOption.IGNORE_CASE)

private fun parseEmbeddedFlowSlotFromFilename(fileName: String): Int? {
    val match = embeddedFlowSlotRegex.find(fileName.trim()) ?: return null
    return match.groupValues.getOrNull(1)?.toIntOrNull()
}

private fun copyUriToInternalSceneFile(
    context: Context,
    sourceUri: Uri,
    slotOneBased: Int,
    episodeNumber: Int = ProjectStoragePaths.getActiveEpisodeNumber(context),
    isDramaSeries: Boolean = ProjectStoragePaths.isDramaSeriesActive(context)
): File? {
    val outFile = ProjectStoragePaths.getSceneClipFile(
        context = context,
        slotOneBased = slotOneBased,
        episodeNumber = episodeNumber,
        isDramaSeries = isDramaSeries
    )
    val tempFile = File(outFile.parentFile ?: context.filesDir, "scene_${slotOneBased}.${System.currentTimeMillis()}.dm.tmp")
    return try {
        val input = context.contentResolver.openInputStream(sourceUri) ?: return null
        input.use { stream ->
            FileOutputStream(tempFile).use { output ->
                stream.copyTo(output)
            }
        }
        if (!tempFile.exists() || tempFile.length() <= MIN_VALID_FLOW_VIDEO_BYTES) {
            return null
        }
        synchronized(flowFileWriteLock) {
            outFile.parentFile?.mkdirs()
            if (outFile.exists()) outFile.delete()
            val moved = tempFile.renameTo(outFile)
            if (!moved) {
                tempFile.inputStream().use { src ->
                    FileOutputStream(outFile).use { dst ->
                        src.copyTo(dst)
                    }
                }
                tempFile.delete()
            }
            outFile.takeIf { it.exists() && it.length() > MIN_VALID_FLOW_VIDEO_BYTES }
        }
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { if (tempFile.exists()) tempFile.delete() }
    }
}

@Suppress("DEPRECATION")
private fun snapshotDownloadFolderKeys(
    context: Context,
    cutoffMs: Long,
    targetKeys: MutableSet<String>
) {
    runCatching {
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (downloadDir != null && downloadDir.exists() && downloadDir.isDirectory) {
            downloadDir.listFiles()?.forEach { file ->
                if (!file.isDirectory &&
                    file.name.endsWith(".mp4", ignoreCase = true) &&
                    file.lastModified() < cutoffMs
                ) {
                    targetKeys.add("file:${file.absolutePath}")
                    targetKeys.add("name:${file.name.lowercase()}")
                }
            }
        }
    }

    val collections = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
        }
        add(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
    }
    collections.forEach { uri ->
        runCatching {
            val projection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATE_MODIFIED
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val modIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val modMs = if (modIdx >= 0) cursor.getLong(modIdx) * 1000L else 0L
                    if (name.endsWith(".mp4", ignoreCase = true) && modMs > 0L && modMs < cutoffMs) {
                        targetKeys.add("ms:$id")
                        targetKeys.add("name:${name.lowercase()}")
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
private suspend fun scanAndStageNewestDownloadMp4(
    context: Context,
    queueStartMs: Long,
    activeSlot: Int,
    knownKeys: Set<String>,
    processedKeys: Set<String>,
    episodeNumber: Int = ProjectStoragePaths.getActiveEpisodeNumber(context),
    isDramaSeries: Boolean = ProjectStoragePaths.isDramaSeriesActive(context)
): DetectedDownloadMp4? {
    val fileCandidates = runCatching {
        val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (downloadDir == null || !downloadDir.exists() || !downloadDir.isDirectory) {
            emptyList()
        } else {
            downloadDir.listFiles()
                ?.filter { file ->
                    val lower = file.name.lowercase()
                    !file.isDirectory &&
                        lower.endsWith(".mp4") &&
                        !lower.endsWith(".tmp") &&
                        !lower.endsWith(".crdownload") &&
                        !lower.endsWith(".part") &&
                        file.length() > MIN_VALID_FLOW_VIDEO_BYTES &&
                        file.lastModified() >= queueStartMs - 1_500L
                }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
        }
    }.getOrDefault(emptyList())

    for (file in fileCandidates) {
        val key = "file:${file.absolutePath}"
        val nameKey = "name:${file.name.lowercase()}"
        if (key in knownKeys || key in processedKeys || nameKey in knownKeys || nameKey in processedKeys) {
            continue
        }
        val embeddedSlot = parseEmbeddedFlowSlotFromFilename(file.name)
        if (embeddedSlot != null && embeddedSlot != activeSlot) {
            continue
        }
        val sizeBefore = file.length()
        delay(450L)
        if (!file.exists() || file.length() != sizeBefore || sizeBefore <= MIN_VALID_FLOW_VIDEO_BYTES) {
            continue
        }
        val copied = copyUriToInternalSceneFile(
            context = context,
            sourceUri = Uri.fromFile(file),
            slotOneBased = activeSlot,
            episodeNumber = episodeNumber,
            isDramaSeries = isDramaSeries
        )
        if (copied != null) {
            return DetectedDownloadMp4(
                key = key,
                outFile = copied,
                displayName = file.name
            )
        }
    }

    suspend fun scanMediaStore(collectionUri: Uri, requireDownloadPath: Boolean): DetectedDownloadMp4? {
        data class Candidate(val id: Long, val name: String, val uri: Uri)
        val candidates = runCatching {
            val projection = buildList {
                add(MediaStore.MediaColumns._ID)
                add(MediaStore.MediaColumns.DISPLAY_NAME)
                add(MediaStore.MediaColumns.SIZE)
                add(MediaStore.MediaColumns.DATE_MODIFIED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.MediaColumns.IS_PENDING)
                    if (requireDownloadPath) {
                        add(MediaStore.MediaColumns.RELATIVE_PATH)
                    }
                }
            }.toTypedArray()
            val list = mutableListOf<Candidate>()
            context.contentResolver.query(
                collectionUri,
                projection,
                null,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val pendingIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.IS_PENDING)
                } else {
                    -1
                }
                val relPathIdx = if (requireDownloadPath && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else {
                    -1
                }
                var scanned = 0
                while (cursor.moveToNext() && scanned < 25) {
                    scanned++
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val modMs = if (modIdx >= 0) cursor.getLong(modIdx) * 1000L else 0L
                    val isPending = if (pendingIdx >= 0) cursor.getInt(pendingIdx) else 0
                    val relPath = if (relPathIdx >= 0) cursor.getString(relPathIdx).orEmpty() else ""
                    if (isPending != 0) continue
                    if (requireDownloadPath && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        !relPath.contains("Download", ignoreCase = true)
                    ) {
                        continue
                    }
                    val lower = name.lowercase()
                    if (!lower.endsWith(".mp4") || lower.endsWith(".tmp.mp4")) continue
                    if (size <= MIN_VALID_FLOW_VIDEO_BYTES) continue
                    if (modMs < queueStartMs - 2_000L) continue
                    val contentUri = ContentUris.withAppendedId(collectionUri, id)
                    list.add(Candidate(id = id, name = name, uri = contentUri))
                }
            }
            list
        }.getOrDefault(emptyList())

        for (item in candidates) {
            val key = "ms:${item.id}"
            val nameKey = "name:${item.name.lowercase()}"
            if (key in knownKeys || key in processedKeys || nameKey in knownKeys || nameKey in processedKeys) {
                continue
            }
            val embeddedSlot = parseEmbeddedFlowSlotFromFilename(item.name)
            if (embeddedSlot != null && embeddedSlot != activeSlot) {
                continue
            }
            delay(350L)
            val copied = copyUriToInternalSceneFile(
                context = context,
                sourceUri = item.uri,
                slotOneBased = activeSlot,
                episodeNumber = episodeNumber,
                isDramaSeries = isDramaSeries
            )
            if (copied != null) {
                return DetectedDownloadMp4(
                    key = key,
                    outFile = copied,
                    displayName = item.name
                )
            }
        }
        return null
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        scanMediaStore(MediaStore.Downloads.EXTERNAL_CONTENT_URI, requireDownloadPath = false)?.let {
            return it
        }
    }
    return scanMediaStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, requireDownloadPath = true)
}

class AndroidVideoBridge(
    private val onPrepareSceneUploadCallback: (Int) -> Unit,
    private val onVideoReadyCallback: (Int, String, String) -> Unit,
    private val onSaveFlowVideoFromBase64Callback: (Int, String) -> Unit = { _, _ -> },
    private val onFlowVideoUrlDetectedCallback: (Int, String) -> Unit = { _, _ -> },
    private val onScenePromptErrorCallback: (Int, String, String) -> Unit = { _, _, _ -> },
    private val onLoginAutoFilledCallback: () -> Unit = {},
    private val onMetaAiReadyForAutoStartCallback: () -> Unit = {},
    private val onMetaAiLoginRequiredCallback: () -> Unit = {},
    private val onFlowQuotaExhaustedCallback: () -> Unit = {}
) {
    @JavascriptInterface
    fun onPrepareSceneUpload(sceneIndex: Int) {
        onPrepareSceneUploadCallback(sceneIndex)
    }

    @JavascriptInterface
    fun onVideoReady(sceneIndex: Int, token: String, videoUrl: String) {
        if (videoUrl.startsWith("https://") || videoUrl.startsWith("http://") || videoUrl.startsWith("data:")) {
            onVideoReadyCallback(sceneIndex, token, videoUrl)
        }
    }

    @JavascriptInterface
    fun onVideoGenerated(sceneIndex: Int, videoUrl: String) {
        if (videoUrl.startsWith("https://") || videoUrl.startsWith("http://") || videoUrl.startsWith("data:")) {
            onVideoReadyCallback(sceneIndex, "", videoUrl)
        }
    }

    @JavascriptInterface
    fun onVideoBlobGenerated(sceneIndex: Int, base64Data: String) {
        val trimmed = base64Data.trim()
        if (trimmed.isBlank()) return
        val normalized = if (trimmed.startsWith("data:", ignoreCase = true)) {
            trimmed
        } else {
            "data:video/mp4;base64,$trimmed"
        }
        onVideoReadyCallback(sceneIndex, "", normalized)
    }

    @JavascriptInterface
    fun saveFlowVideoFromBase64(sceneIndex: Int, base64DataUrl: String) {
        if (base64DataUrl.isBlank()) return
        onSaveFlowVideoFromBase64Callback(sceneIndex, base64DataUrl)
    }

    @JavascriptInterface
    fun onFlowVideoUrlDetected(sceneIndex: Int, videoUrl: String) {
        val trimmed = videoUrl.trim()
        if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("data:", ignoreCase = true)
        ) {
            onFlowVideoUrlDetectedCallback(sceneIndex, trimmed)
        }
    }

    @JavascriptInterface
    fun onScenePromptError(sceneIndex: Int, token: String, reason: String) {
        onScenePromptErrorCallback(sceneIndex, token, reason)
    }

    @JavascriptInterface
    fun onLoginAutoFilled() {
        onLoginAutoFilledCallback()
    }

    @JavascriptInterface
    fun onMetaAiReadyForAutoStart() {
        onMetaAiReadyForAutoStartCallback()
    }

    @JavascriptInterface
    fun onMetaAiLoginRequired() {
        onMetaAiLoginRequiredCallback()
    }

    @JavascriptInterface
    fun onFlowQuotaExhausted() {
        onFlowQuotaExhaustedCallback()
    }
}

internal fun isTrustedMetaAuthHost(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    if (!parsed.scheme.equals("https", ignoreCase = true)) return false
    val host = parsed.host?.lowercase() ?: return false
    val allowedDomains = listOf("meta.ai", "meta.com", "facebook.com", "instagram.com", "threads.net")
    return allowedDomains.any { domain -> host == domain || host.endsWith(".$domain") }
}

internal fun isMetaChatHost(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    if (!parsed.scheme.equals("https", ignoreCase = true)) return false
    val host = parsed.host?.lowercase() ?: return false
    return host == "meta.ai" || host.endsWith(".meta.ai")
}

internal fun isGoogleFlowHost(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    if (!parsed.scheme.equals("https", ignoreCase = true)) return false
    val host = parsed.host?.lowercase() ?: return false
    return host == "labs.google" || host.endsWith(".labs.google")
}

internal fun isGoogleAuthHost(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    if (!parsed.scheme.equals("https", ignoreCase = true)) return false
    val host = parsed.host?.lowercase() ?: return false
    return host == "accounts.google.com" || host.endsWith(".accounts.google.com")
}

internal fun isHostMatchingEngine(url: String?, engine: VideoRenderEngine): Boolean =
    when (engine) {
        VideoRenderEngine.GOOGLE_FLOW -> isGoogleFlowHost(url)
        VideoRenderEngine.META_AI -> isMetaChatHost(url)
    }

internal fun isSupportedEngineReadyHost(url: String?): Boolean =
    isTrustedMetaAuthHost(url) || isGoogleFlowHost(url) || isGoogleAuthHost(url)

internal fun isLoginOrCaptchaUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.lowercase()
    return listOf(
        "login",
        "auth",
        "signin",
        "accounts",
        "checkpoint",
        "captcha",
        "challenge",
        "two_factor",
        "2fa",
        "facebook.com",
        "instagram.com"
    ).any { lower.contains(it) }
}

private fun openEngineInChrome(context: Context, targetUrl: String = "https://www.meta.ai") {
    val safeUri = Uri.parse(targetUrl.ifBlank { "https://www.meta.ai" })
    runCatching {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, safeUri)
    }.onFailure {
        runCatching {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, safeUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallbackIntent)
        }
    }
}

internal fun resolveReferenceUrisForScene(
    sceneIndex: Int,
    contentGoal: ContentGoal,
    modelPhotoUri: String?,
    productPhotoUris: List<String>,
    lastFrameUri: String? = null
): List<Uri> {
    val parsedModel = modelPhotoUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
    val parsedProducts = if (contentGoal == ContentGoal.SALES_AFFILIATE) {
        productPhotoUris.take(3).mapNotNull { uriStr ->
            uriStr.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        }
    } else {
        emptyList()
    }
    val parsedLastFrame = lastFrameUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }

    if (contentGoal == ContentGoal.SALES_AFFILIATE) {
        return buildList {
            if (parsedModel != null) add(parsedModel)
            addAll(parsedProducts)
        }
    }

    return if (sceneIndex <= 1) {
        listOfNotNull(parsedModel)
    } else {
        listOfNotNull(parsedLastFrame ?: parsedModel)
    }
}

internal fun resolveMasterReferenceFilesForScene(
    scene: ScenePrompt?,
    masterAssets: List<MasterVisualAsset>
): List<File> {
    if (masterAssets.isEmpty()) return emptyList()
    val savedAssets = masterAssets.filter { asset ->
        asset.localImagePath.isNotBlank() &&
            File(asset.localImagePath).let { it.exists() && it.length() > 1_024L }
    }
    if (savedAssets.isEmpty()) return emptyList()

    val sceneText = buildString {
        if (scene != null) {
            append(scene.roleLabel).append(' ')
            append(scene.visualPrompt).append(' ')
            append(scene.castInScene.joinToString(" "))
        }
    }.lowercase()

    val savedChars = savedAssets.filter { it.assetType == MasterVisualAssetType.CHARACTER }
    val matchedChars = savedChars.filter { charAsset ->
        val rawTitle = charAsset.title.trim().lowercase()
        val keywords = (listOf(rawTitle) + charAsset.keywords.map { it.lowercase() })
            .filter { it.length >= 3 }
        keywords.any { sceneText.contains(it) }
    }.ifEmpty { savedChars.take(2) }

    val savedLocs = savedAssets.filter { it.assetType == MasterVisualAssetType.LOCATION }
    val matchedLocs = savedLocs.filter { locAsset ->
        val cleanTitle = locAsset.title
            .replace(Regex("^Set(?:\\s+Utama|\\s+#\\d+):\\s*", RegexOption.IGNORE_CASE), "")
            .trim()
            .lowercase()
        val keywords = (listOf(cleanTitle) + locAsset.keywords.map { it.lowercase() })
            .filter { it.length >= 4 }
        keywords.any { sceneText.contains(it) }
    }.ifEmpty { savedLocs.take(1) }

    return (matchedChars.take(2) + matchedLocs.take(1))
        .map { File(it.localImagePath) }
        .distinctBy { it.absolutePath }
}

internal fun resolveCombinedReferenceUrisForScene(
    sceneIndex: Int,
    scene: ScenePrompt?,
    masterAssets: List<MasterVisualAsset>,
    contentGoal: ContentGoal,
    modelPhotoUri: String?,
    productPhotoUris: List<String>,
    lastFrameUri: String?,
    scene1RefFile: File?,
    targetEngine: VideoRenderEngine
): List<Uri> {
    val masterUris = resolveMasterReferenceFilesForScene(scene, masterAssets).map { Uri.fromFile(it) }
    val continuityUris = if (sceneIndex in 2..4 && targetEngine == VideoRenderEngine.META_AI && scene1RefFile != null && scene1RefFile.exists() && scene1RefFile.length() > 0L) {
        listOf(Uri.fromFile(scene1RefFile))
    } else {
        resolveReferenceUrisForScene(
            sceneIndex = sceneIndex,
            contentGoal = contentGoal,
            modelPhotoUri = modelPhotoUri,
            productPhotoUris = productPhotoUris,
            lastFrameUri = lastFrameUri
        )
    }
    return (masterUris + continuityUris)
        .distinctBy { it.toString() }
        .take(4)
}

internal fun isSceneSameLocationAsScene1(
    scene1: ScenePrompt?,
    targetScene: ScenePrompt?
): Boolean {
    if (scene1 == null || targetScene == null) return true
    val targetText = "${targetScene.roleLabel} ${targetScene.visualPrompt}".lowercase()
    val scene1Text = "${scene1.roleLabel} ${scene1.visualPrompt}".lowercase()

    val sameRoomHints = listOf(
        "same room", "exact same room", "same location", "exact same setting",
        "ruangan yang sama", "lokasi yang sama", "tempat yang sama", "continuing directly from previous scene"
    )
    if (sameRoomHints.any { targetText.contains(it) }) return true

    val newLocationHints = listOf(
        "new location", "different location", "different room", "lokasi baru",
        "pindah lokasi", "pindah ke ", "berpindah ke ", "cut to outside", "exterior shot"
    )
    if (newLocationHints.any { targetText.contains(it) }) return false

    val locationKeywords = listOf(
        "living room", "ruang tamu", "bedroom", "kamar tidur", "kitchen", "dapur",
        "office", "kantor", "hospital", "rumah sakit", "clinic", "klinik",
        "cafe", "kafe", "restaurant", "restoran", "street", "jalan raya",
        "park", "taman", "garden", "halaman", "car interior", "dalam mobil",
        "hallway", "lorong", "balcony", "balkon", "courtroom", "pengadilan",
        "warehouse", "gudang", "school", "sekolah", "rooftop"
    )
    val scene1Locs = locationKeywords.filter { scene1Text.contains(it) }.toSet()
    val targetLocs = locationKeywords.filter { targetText.contains(it) }.toSet()
    if (targetLocs.isNotEmpty() && scene1Locs.isNotEmpty() && targetLocs.none { it in scene1Locs }) {
        return false
    }
    return true
}

@Composable
fun MetaAiWebViewPanel(
    scenes: List<ScenePrompt>,
    contentGoal: ContentGoal,
    audienceTarget: AudienceTarget = AudienceTarget.INDONESIA,
    selectedAspectRatio: String = AspectRatioOption.VERTICAL_9_16.code,
    selectedGenre: StoryGenre = StoryGenre.DRAMA_ID,
    episodeNumber: Int = 1,
    autoHybridMode: Boolean = true,
    onToggleAutoHybridMode: (Boolean) -> Unit = {},
    isFullScreen: Boolean,
    isAutoPromptRunning: Boolean,
    autoStartProduction: Boolean = false,
    modelPhotoUri: String? = null,
    productPhotoUris: List<String> = emptyList(),
    lastFrameUri: String? = null,
    referenceFrameFile: File? = null,
    masterVisualAssets: List<MasterVisualAsset> = emptyList(),
    pendingFlowSheetPrompt: String? = null,
    pendingFlowSheetTitle: String? = null,
    onConsumePendingFlowSheetPrompt: () -> Unit = {},
    metaAiLoginEmail: String = "",
    metaAiLoginPassword: String = "",
    onToggleFullScreen: (Boolean) -> Unit,
    onConsumeAutoStartProduction: () -> Unit = {},
    onToggleAutoPrompt: (Boolean) -> Unit,
    onResetProduction: () -> Unit = {},
    onVideoReady: (Int, String, ((Boolean, String?) -> Unit)?) -> Unit,
    onOpenManualFilePicker: (ValueCallback<Array<Uri>>) -> Unit,
    onCopyPromptText: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isDrama = contentGoal == ContentGoal.DRAMA_SERIES
    val safeEpisodeNumber = episodeNumber.coerceAtLeast(1)

    fun slotGlobalNum(slot: Int): Int = resolveGlobalSceneNumber(slot, safeEpisodeNumber, isDrama)
    fun slotDisplayName(slot: Int, pad2: Boolean = true): String {
        val g = slotGlobalNum(slot)
        return if (isDrama) {
            "Adegan ${if (pad2) formatGlobalSceneNumber2(g) else g.toString()}"
        } else {
            "Scene $slot"
        }
    }
    val flowHybridDisplayList = listOf(1, 5, 6).joinToString(", ") { slotGlobalNum(it).toString() }
    val metaHybridDisplayList = listOf(2, 3, 4).joinToString(", ") { slotGlobalNum(it).toString() }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentAutomationStatus by remember {
        mutableStateOf(
            if (autoHybridMode) {
                if (isDrama) {
                    "Auto Hybrid Siap (Ep $safeEpisodeNumber): Adegan $flowHybridDisplayList → Google Flow · Adegan $metaHybridDisplayList → Meta AI"
                } else {
                    "Auto Hybrid Siap: Adegan 1, 5, 6 → Google Flow · Adegan 2, 3, 4 → Meta AI"
                }
            } else {
                "Siap dijalankan berurutan di Meta AI (1 ${if (isDrama) "Adegan" else "Scene"} per antrean)"
            }
        )
    }
    var pageProgress by remember { mutableIntStateOf(0) }
    var activeSceneNumber by remember { mutableIntStateOf(1) }
    var currentQueueIndex by remember { mutableIntStateOf(1) }
    var isWaitingForVideo by remember { mutableStateOf(false) }
    var queueGenerationId by remember { mutableIntStateOf(0) }
    val initialEngineUrl = remember(autoHybridMode) {
        resolveRenderEngineForScene(1, autoHybridMode).targetUrl
    }
    var currentWebUrl by remember { mutableStateOf(initialEngineUrl) }
    var isControlsExpanded by remember { mutableStateOf(true) }
    var userToggledControls by remember { mutableStateOf(false) }
    var isZoomed70 by remember { mutableStateOf(false) }
    var hasShownLoginToastForCycle by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    val queueGenAtomic = remember { AtomicInteger(0) }
    val lockedSlotAtomic = remember { AtomicInteger(0) }
    val pendingDispatchSceneRef = remember { AtomicInteger(0) }
    val pendingDispatchGenRef = remember { AtomicInteger(0) }
    val isSceneBusyAtomic = remember { AtomicBoolean(false) }
    val isDownloadClaimedAtomic = remember { AtomicBoolean(false) }
    val activeDispatchTokenRef = remember { AtomicReference("") }
    val queueStartedAtMsRef = remember { AtomicLong(0L) }
    val knownDownloadKeys = remember { Collections.synchronizedSet(mutableSetOf<String>()) }
    val processedDownloadKeys = remember { Collections.synchronizedSet(mutableSetOf<String>()) }

    var queuedFlowSheetPrompt by remember { mutableStateOf<String?>(null) }
    var queuedFlowSheetTitle by remember { mutableStateOf<String?>(null) }
    var isMasterSheetSessionActive by remember { mutableStateOf(false) }

    val latestAutoPromptRunning by rememberUpdatedState(isAutoPromptRunning)
    val latestAutoHybridMode by rememberUpdatedState(autoHybridMode)
    val latestCurrentWebUrl by rememberUpdatedState(currentWebUrl)
    val latestLastFrameUri by rememberUpdatedState(lastFrameUri)
    val latestReferenceFrameFile by rememberUpdatedState(referenceFrameFile)
    val latestMasterVisualAssets by rememberUpdatedState(masterVisualAssets)
    val latestScenes by rememberUpdatedState(scenes)

    fun resolveEffectiveScene1RefFile(): File? {
        return latestReferenceFrameFile?.takeIf { it.exists() && it.length() > 0L }
            ?: ProjectStoragePaths.getScene1RefFrameFile(context).takeIf { it.exists() && it.length() > 0L }
    }

    val handleFlowQuotaExhausted: () -> Unit = {
        val currentUrl = webViewRef?.url ?: latestCurrentWebUrl
        if (latestAutoHybridMode || isGoogleFlowHost(currentUrl)) {
            if (latestAutoHybridMode) {
                onToggleAutoHybridMode(false)
            }
            currentAutomationStatus = "Kredit Google Flow habis — mengalihkan sisa adegan ke Meta AI atau ganti akun."
            Toast.makeText(
                context,
                "Kredit Google Flow habis! Mengalihkan sisa adegan ke Meta AI.",
                Toast.LENGTH_LONG
            ).show()
            if (latestAutoPromptRunning && isGoogleFlowHost(currentUrl)) {
                val stuckSlot = lockedSlotAtomic.get().takeIf { it > 0 }
                    ?: pendingDispatchSceneRef.get().takeIf { it > 0 }
                    ?: currentQueueIndex.coerceIn(1, latestScenes.size.coerceAtLeast(1))
                val nextGen = queueGenAtomic.incrementAndGet()
                queueGenerationId = nextGen
                isSceneBusyAtomic.set(false)
                isDownloadClaimedAtomic.set(false)
                activeDispatchTokenRef.set("")
                pendingDispatchSceneRef.set(stuckSlot)
                pendingDispatchGenRef.set(nextGen)
                lockedSlotAtomic.set(stuckSlot)
                activeSceneNumber = stuckSlot
                currentQueueIndex = stuckSlot
                isWaitingForVideo = true
                webViewRef?.let { wv ->
                    wv.evaluateJavascript(
                        "window.__karyaflowStop = true; window.__karyaflowAutoCheckPending = false; if (window.__karyaflowPrepareTimer) { clearInterval(window.__karyaflowPrepareTimer); window.__karyaflowPrepareTimer = null; } if (window.__karyaflowFlowPrepTimer) { clearInterval(window.__karyaflowFlowPrepTimer); window.__karyaflowFlowPrepTimer = null; } if (window.__karyaflowPollTimer) { clearInterval(window.__karyaflowPollTimer); window.__karyaflowPollTimer = null; } if (window.__karyaflowFlowVideoInterceptorTimer) { clearInterval(window.__karyaflowFlowVideoInterceptorTimer); window.__karyaflowFlowVideoInterceptorTimer = null; } if (window.__karyaflowFlowObserver) { try { window.__karyaflowFlowObserver.disconnect(); } catch (e) {} window.__karyaflowFlowObserver = null; }",
                        null
                    )
                    wv.loadUrl(VideoRenderEngine.META_AI.targetUrl)
                }
            }
        }
    }

    val aspectOption = AspectRatioOption.fromCode(selectedAspectRatio)
    val hasModel = !modelPhotoUri.isNullOrBlank()
    val productCount = if (contentGoal == ContentGoal.SALES_AFFILIATE) productPhotoUris.size else 0
    val activeScene = scenes.firstOrNull { it.sceneIndex == activeSceneNumber } ?: scenes.firstOrNull()
    val activeSceneEngine = resolveRenderEngineForScene(activeSceneNumber, autoHybridMode)

    fun resolvePrefixAndUploadForScene(sceneIndex: Int): Pair<Boolean, String> {
        val targetEngine = resolveRenderEngineForScene(sceneIndex, latestAutoHybridMode)
        val scene1RefFile = resolveEffectiveScene1RefFile()
        val currentScene = latestScenes.firstOrNull { it.sceneIndex == sceneIndex }
        val masterFiles = resolveMasterReferenceFilesForScene(currentScene, latestMasterVisualAssets)
        val combinedUris = resolveCombinedReferenceUrisForScene(
            sceneIndex = sceneIndex,
            scene = currentScene,
            masterAssets = latestMasterVisualAssets,
            contentGoal = contentGoal,
            modelPhotoUri = modelPhotoUri,
            productPhotoUris = productPhotoUris,
            lastFrameUri = latestLastFrameUri,
            scene1RefFile = scene1RefFile,
            targetEngine = targetEngine
        )

        val masterLockPrefix = if (masterFiles.isNotEmpty()) {
            "[Use attached Master Character & Master Location Reference Sheet image(s) — strictly keep 100% identical character face, hairstyle, outfit colors, and architectural room interior/lighting across every angle] "
        } else {
            ""
        }

        if (sceneIndex in 2..4 && targetEngine == VideoRenderEngine.META_AI && scene1RefFile != null) {
            val scene1 = latestScenes.firstOrNull { it.sceneIndex == 1 }
            val sameLocation = isSceneSameLocationAsScene1(scene1, currentScene)
            val lockPrefix = if (sameLocation) {
                "${masterLockPrefix}Using the exact same character face, hairstyle, outfit, and room interior from the attached reference image(s), animate a continuous next shot: "
            } else {
                "${masterLockPrefix}Using the exact same character face, hairstyle, and outfit from the attached reference image(s) in a new location (keep the main character's face, hairstyle, and outfit 100% identical), animate a continuous next shot: "
            }
            return combinedUris.isNotEmpty() to lockPrefix
        }

        val hasProduct = contentGoal == ContentGoal.SALES_AFFILIATE && productPhotoUris.isNotEmpty()
        val hasLastFrame = !latestLastFrameUri.isNullOrBlank()

        val refPrefix = if (contentGoal == ContentGoal.SALES_AFFILIATE) {
            when {
                hasModel && hasProduct ->
                    "${masterLockPrefix}[Use attached Model & real Product reference photos — maintain exact same character face/outfit and 100% original product shape/color/packaging without distortion] "
                hasModel ->
                    "${masterLockPrefix}[Use attached Model reference photo — maintain exact same face, hairstyle, outfit, and character identity] "
                hasProduct ->
                    "${masterLockPrefix}[Use attached real Product reference photo(s) — preserve 100% original shape, color, texture, and packaging without distortion] "
                else -> masterLockPrefix
            }
        } else {
            when {
                masterFiles.isNotEmpty() && sceneIndex > 1 && hasLastFrame ->
                    "${masterLockPrefix}Continue smoothly from the companion frame without changing character appearance, outfit, or room layout: "
                masterFiles.isNotEmpty() ->
                    masterLockPrefix
                sceneIndex == 1 && hasModel ->
                    "[Use attached Model photo as exact face, hair, and character identity reference] "
                sceneIndex > 1 && hasLastFrame ->
                    "Continue smoothly from this exact frame without changing character appearance, outfit, or background: "
                sceneIndex > 1 && hasModel ->
                    "[Use attached Model photo as exact face, hair, and character identity reference] "
                else -> ""
            }
        }
        return combinedUris.isNotEmpty() to refPrefix
    }

    fun sendSceneAt(sceneIdx: Int, generationId: Int) {
        isMasterSheetSessionActive = false
        if (generationId != queueGenAtomic.get()) return
        val sceneList = latestScenes
        val targetWebView = webViewRef
        val targetScene = sceneList.firstOrNull { it.sceneIndex == sceneIdx }
        if (targetWebView == null || targetScene == null || sceneIdx > sceneList.size) {
            pendingDispatchSceneRef.set(0)
            pendingDispatchGenRef.set(0)
            isSceneBusyAtomic.set(false)
            isDownloadClaimedAtomic.set(false)
            lockedSlotAtomic.set(0)
            activeDispatchTokenRef.set("")
            isWaitingForVideo = false
            onToggleAutoPrompt(false)
            currentAutomationStatus = "Selesai! Semua ${sceneList.size} ${if (isDrama) "Adegan" else "Scene"} diproduksi & diunduh berurutan."
            return
        }

        val targetEngine = resolveRenderEngineForScene(sceneIdx, latestAutoHybridMode)
        val activeUrl = targetWebView.url ?: latestCurrentWebUrl
        if (!isHostMatchingEngine(activeUrl, targetEngine)) {
            isSceneBusyAtomic.set(false)
            isDownloadClaimedAtomic.set(false)
            pendingDispatchSceneRef.set(sceneIdx)
            pendingDispatchGenRef.set(generationId)
            lockedSlotAtomic.set(sceneIdx)
            activeDispatchTokenRef.set("")
            activeSceneNumber = sceneIdx
            currentQueueIndex = sceneIdx
            isWaitingForVideo = true
            currentAutomationStatus = "Mengalihkan WebView ke ${targetEngine.badgeLabel} untuk ${slotDisplayName(sceneIdx, pad2 = false)} ($sceneIdx/${sceneList.size})..."
            targetWebView.evaluateJavascript(
                "window.__karyaflowStop = true; window.__karyaflowAutoCheckPending = false; if (window.__karyaflowPrepareTimer) { clearInterval(window.__karyaflowPrepareTimer); window.__karyaflowPrepareTimer = null; } if (window.__karyaflowFlowPrepTimer) { clearInterval(window.__karyaflowFlowPrepTimer); window.__karyaflowFlowPrepTimer = null; } if (window.__karyaflowPollTimer) { clearInterval(window.__karyaflowPollTimer); window.__karyaflowPollTimer = null; } if (window.__karyaflowFlowObserver) { try { window.__karyaflowFlowObserver.disconnect(); } catch (e) {} window.__karyaflowFlowObserver = null; }",
                null
            )
            targetWebView.loadUrl(targetEngine.targetUrl)
            return
        }

        if (!isSceneBusyAtomic.compareAndSet(false, true)) {
            return
        }

        pendingDispatchSceneRef.set(0)
        pendingDispatchGenRef.set(0)
        val dispatchToken = "${generationId}_${sceneIdx}_${System.currentTimeMillis()}"
        lockedSlotAtomic.set(sceneIdx)
        isDownloadClaimedAtomic.set(false)
        activeDispatchTokenRef.set(dispatchToken)

        activeSceneNumber = sceneIdx
        currentQueueIndex = sceneIdx
        isWaitingForVideo = true

        val (needsUpload, refPrefix) = resolvePrefixAndUploadForScene(sceneIdx)
        val composedPrompt = buildFinalMetaAiPrompt(
            scene = targetScene,
            refPrefix = refPrefix,
            aspectRatio = aspectOption,
            storyGenre = selectedGenre,
            contentGoal = contentGoal,
            audienceTarget = audienceTarget,
            episodeNumber = safeEpisodeNumber,
            engine = targetEngine
        )
        val slotLabel = slotDisplayName(sceneIdx)
        val expectedFileLabel = buildEpisodeSceneClipFileName(safeEpisodeNumber, sceneIdx, isDrama)
        copyPromptToSystemClipboard(
            context = context,
            label = "Prompt $slotLabel ${targetEngine.badgeLabel}",
            promptText = composedPrompt
        )

        currentAutomationStatus = buildString {
            append("${targetEngine.badgeLabel} $slotLabel ($sceneIdx/${sceneList.size}): menyalin & mengirim prompt")
            if (contentGoal != ContentGoal.SALES_AFFILIATE && sceneIdx > 1 && !latestLastFrameUri.isNullOrBlank()) {
                append(" + Frame Akhir ${slotDisplayName(sceneIdx - 1)}")
            } else if (needsUpload) {
                append(" + Foto Referensi")
            }
            append(" • Menunggu video selesai ke $expectedFileLabel...")
        }

        targetWebView.evaluateJavascript(
            buildSequentialSceneAndPollJs(
                scene = targetScene,
                needsUpload = needsUpload,
                refPrefix = refPrefix,
                aspectRatio = aspectOption,
                storyGenre = selectedGenre,
                contentGoal = contentGoal,
                audienceTarget = audienceTarget,
                episodeNumber = safeEpisodeNumber,
                dispatchToken = dispatchToken,
                engine = targetEngine,
                precomposedPrompt = composedPrompt
            ),
            null
        )
    }

    val startAutoPromptSequence: () -> Unit = {
        isMasterSheetSessionActive = false
        val targetWebView = webViewRef
        if (targetWebView != null && latestScenes.isNotEmpty()) {
            if (!latestAutoPromptRunning && !isSceneBusyAtomic.get()) {
                val gen = queueGenAtomic.incrementAndGet()
                queueGenerationId = gen
                queueStartedAtMsRef.set(System.currentTimeMillis())
                knownDownloadKeys.clear()
                processedDownloadKeys.clear()
                pendingDispatchSceneRef.set(0)
                pendingDispatchGenRef.set(0)
                isSceneBusyAtomic.set(false)
                isDownloadClaimedAtomic.set(false)
                lockedSlotAtomic.set(1)
                activeDispatchTokenRef.set("")
                onToggleAutoPrompt(true)
                sendSceneAt(1, gen)
            }
        }
    }

    val stopAutoPromptSequence: () -> Unit = {
        queueGenerationId = queueGenAtomic.incrementAndGet()
        pendingDispatchSceneRef.set(0)
        pendingDispatchGenRef.set(0)
        isSceneBusyAtomic.set(false)
        isDownloadClaimedAtomic.set(false)
        lockedSlotAtomic.set(0)
        activeDispatchTokenRef.set("")
        isWaitingForVideo = false
        onToggleAutoPrompt(false)
        currentAutomationStatus = "Antrean produksi dihentikan (${slotDisplayName(currentQueueIndex)})."
        webViewRef?.evaluateJavascript(
            "window.__karyaflowStop = true; window.__karyaflowActiveSlot = 0; window.__karyaflowToken = ''; if (window.__karyaflowPrepareTimer) { clearInterval(window.__karyaflowPrepareTimer); window.__karyaflowPrepareTimer = null; } if (window.__karyaflowFlowPrepTimer) { clearInterval(window.__karyaflowFlowPrepTimer); window.__karyaflowFlowPrepTimer = null; } if (window.__karyaflowPollTimer) { clearInterval(window.__karyaflowPollTimer); window.__karyaflowPollTimer = null; } if (window.__karyaflowFlowObserver) { try { window.__karyaflowFlowObserver.disconnect(); } catch (e) {} window.__karyaflowFlowObserver = null; }",
            null
        )
        Unit
    }

    val resetAndReloadMetaAi: () -> Unit = {
        queueGenerationId = queueGenAtomic.incrementAndGet()
        queueStartedAtMsRef.set(0L)
        knownDownloadKeys.clear()
        processedDownloadKeys.clear()
        pendingDispatchSceneRef.set(0)
        pendingDispatchGenRef.set(0)
        isSceneBusyAtomic.set(false)
        isDownloadClaimedAtomic.set(false)
        lockedSlotAtomic.set(0)
        activeDispatchTokenRef.set("")
        isWaitingForVideo = false
        currentQueueIndex = 1
        activeSceneNumber = 1
        onToggleAutoPrompt(false)
        webViewRef?.stopLoading()
        webViewRef?.evaluateJavascript(
            "window.__karyaflowStop = true; window.__karyaflowActiveSlot = 0; window.__karyaflowToken = ''; window.__karyaflowAutoCheckPending = false; if (window.__karyaflowPrepareTimer) { clearInterval(window.__karyaflowPrepareTimer); window.__karyaflowPrepareTimer = null; } if (window.__karyaflowFlowPrepTimer) { clearInterval(window.__karyaflowFlowPrepTimer); window.__karyaflowFlowPrepTimer = null; } if (window.__karyaflowPollTimer) { clearInterval(window.__karyaflowPollTimer); window.__karyaflowPollTimer = null; } if (window.__karyaflowFlowVideoInterceptorTimer) { clearInterval(window.__karyaflowFlowVideoInterceptorTimer); window.__karyaflowFlowVideoInterceptorTimer = null; } if (window.__karyaflowFlowObserver) { try { window.__karyaflowFlowObserver.disconnect(); } catch (e) {} window.__karyaflowFlowObserver = null; } window.__karyaflowReportedUrls = new Set(); window.__karyaflowSubmittedTokens = new Set(); window.__karyaflowKnownVideoSrcs = new Set();",
            null
        )
        val reloadEngine = resolveRenderEngineForScene(1, latestAutoHybridMode)
        webViewRef?.loadUrl(reloadEngine.targetUrl)
        onResetProduction()
        val totalScenes = latestScenes.size.coerceAtLeast(1)
        currentAutomationStatus = "Produksi direset dari nol (0/$totalScenes ${if (isDrama) "Adegan" else "Scene"}) & proyek dihapus bersih."
        Toast.makeText(
            context,
            "Proyek berhasil dihapus & studio direset.",
            Toast.LENGTH_SHORT
        ).show()
        Unit
    }

    val handleWebViewVideoDetected: (Int, String, String) -> Unit = { detectedIdx, detectedToken, videoUrl ->
        val sceneList = latestScenes
        val totalScenes = sceneList.size.coerceAtLeast(1)

        if (latestAutoPromptRunning) {
            val expectedSlot = lockedSlotAtomic.get()
            val expectedToken = activeDispatchTokenRef.get()
            val genAtTrigger = queueGenAtomic.get()
            val tokenMatches = detectedToken.isBlank() || expectedToken.isBlank() || detectedToken == expectedToken
            if (expectedSlot > 0 && detectedIdx == expectedSlot && tokenMatches && isDownloadClaimedAtomic.compareAndSet(false, true)) {
                val targetFileLabel = buildEpisodeSceneClipFileName(safeEpisodeNumber, expectedSlot, isDrama)
                val slotLabel = slotDisplayName(expectedSlot)
                currentAutomationStatus = "Video $slotLabel selesai! Menyimpan ke $targetFileLabel..."

                onVideoReady(expectedSlot, videoUrl) { success, errMsg ->
                    isSceneBusyAtomic.set(false)
                    if (!success) {
                        isDownloadClaimedAtomic.set(false)
                        lockedSlotAtomic.set(0)
                        activeDispatchTokenRef.set("")
                        isWaitingForVideo = false
                        onToggleAutoPrompt(false)
                        currentAutomationStatus = "Antrean berhenti di $slotLabel: ${errMsg ?: "gagal mengunduh atau menyimpan video."}"
                        return@onVideoReady
                    }

                    if (genAtTrigger == queueGenAtomic.get() && latestAutoPromptRunning) {
                        isWaitingForVideo = false
                        if (expectedSlot < sceneList.size) {
                            val nextSlot = expectedSlot + 1
                            currentAutomationStatus = "$slotLabel tersimpan ($targetFileLabel)! Lanjut ${slotDisplayName(nextSlot)} ($nextSlot/${sceneList.size})..."
                            coroutineScope.launch {
                                delay(1_500L)
                                if (genAtTrigger == queueGenAtomic.get() && latestAutoPromptRunning) {
                                    sendSceneAt(nextSlot, genAtTrigger)
                                }
                            }
                        } else {
                            lockedSlotAtomic.set(0)
                            activeDispatchTokenRef.set("")
                            onToggleAutoPrompt(false)
                            currentAutomationStatus = "Selesai! Semua ${sceneList.size} ${if (isDrama) "Adegan" else "Scene"} diproduksi, diunduh & disimpan berurutan."
                        }
                    } else {
                        currentAutomationStatus = "$slotLabel tersimpan ($targetFileLabel)"
                    }
                }
            }
        } else {
            val effectiveIdx = detectedIdx.coerceIn(1, totalScenes)
            val targetFileLabel = buildEpisodeSceneClipFileName(safeEpisodeNumber, effectiveIdx, isDrama)
            val slotLabel = slotDisplayName(effectiveIdx)
            currentAutomationStatus = "Video $slotLabel ditemukan! Menyimpan $targetFileLabel..."
            onVideoReady(effectiveIdx, videoUrl) { success, errMsg ->
                currentAutomationStatus = if (success) {
                    "$slotLabel tersimpan ($targetFileLabel)"
                } else {
                    errMsg ?: "Gagal menyimpan video $slotLabel."
                }
            }
        }
    }

    val handleScenePromptError: (Int, String, String) -> Unit = { errIdx, errToken, reason ->
        if (latestAutoPromptRunning) {
            val expectedSlot = lockedSlotAtomic.get()
            val expectedToken = activeDispatchTokenRef.get()
            val tokenMatches = errToken.isBlank() || expectedToken.isBlank() || errToken == expectedToken
            if (errIdx == expectedSlot && tokenMatches) {
                queueGenerationId = queueGenAtomic.incrementAndGet()
                pendingDispatchSceneRef.set(0)
                pendingDispatchGenRef.set(0)
                isSceneBusyAtomic.set(false)
                isDownloadClaimedAtomic.set(false)
                lockedSlotAtomic.set(0)
                activeDispatchTokenRef.set("")
                isWaitingForVideo = false
                onToggleAutoPrompt(false)
                currentAutomationStatus = "Antrean berhenti di ${slotDisplayName(errIdx)}: $reason"
            }
        }
    }

    LaunchedEffect(autoHybridMode, safeEpisodeNumber, contentGoal) {
        if (!latestAutoPromptRunning && !isSceneBusyAtomic.get() && !isLoginOrCaptchaUrl(latestCurrentWebUrl)) {
            val expectedEngine = resolveRenderEngineForScene(activeSceneNumber, autoHybridMode)
            currentAutomationStatus = if (autoHybridMode) {
                if (isDrama) {
                    "Auto Hybrid Aktif (Ep $safeEpisodeNumber): Adegan $flowHybridDisplayList → Google Flow · Adegan $metaHybridDisplayList → Meta AI"
                } else {
                    "Auto Hybrid Aktif: Adegan 1, 5, 6 → Google Flow · Adegan 2, 3, 4 → Meta AI"
                }
            } else {
                "Auto Hybrid Nonaktif: seluruh ${if (isDrama) "adegan" else "scene"} diarahkan ke Meta AI"
            }
            webViewRef?.let { wv ->
                val curUrl = wv.url ?: latestCurrentWebUrl
                if (!isHostMatchingEngine(curUrl, expectedEngine)) {
                    wv.loadUrl(expectedEngine.targetUrl)
                }
            }
        }
    }

    LaunchedEffect(autoStartProduction) {
        if (autoStartProduction) {
            hasShownLoginToastForCycle = false
            queueGenerationId = queueGenAtomic.incrementAndGet()
            queueStartedAtMsRef.set(System.currentTimeMillis())
            knownDownloadKeys.clear()
            processedDownloadKeys.clear()
            pendingDispatchSceneRef.set(0)
            pendingDispatchGenRef.set(0)
            isSceneBusyAtomic.set(false)
            isDownloadClaimedAtomic.set(false)
            lockedSlotAtomic.set(0)
            activeDispatchTokenRef.set("")
            currentQueueIndex = 1
            activeSceneNumber = 1
            isWaitingForVideo = false
            val firstEngine = resolveRenderEngineForScene(1, latestAutoHybridMode)
            webViewRef?.let { wv ->
                wv.evaluateJavascript("window.__karyaflowAutoCheckPending = false;", null)
                wv.loadUrl(firstEngine.targetUrl)
            }
        }
    }

    LaunchedEffect(pendingFlowSheetPrompt, webViewRef) {
        val sheetPrompt = pendingFlowSheetPrompt?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val sheetTitle = pendingFlowSheetTitle?.takeIf { it.isNotBlank() } ?: "Master Visual Sheet"
        isMasterSheetSessionActive = true
        copyPromptToSystemClipboard(
            context = context,
            label = "Master Sheet: $sheetTitle",
            promptText = sheetPrompt
        )
        val wv = webViewRef ?: return@LaunchedEffect
        val curUrl = wv.url ?: latestCurrentWebUrl
        if (isGoogleFlowHost(curUrl)) {
            queuedFlowSheetPrompt = null
            queuedFlowSheetTitle = null
            wv.evaluateJavascript(
                "window.__karyaflowStop = true; if (window.__karyaflowFlowPrepTimer) { clearInterval(window.__karyaflowFlowPrepTimer); window.__karyaflowFlowPrepTimer = null; }",
                null
            )
            wv.evaluateJavascript(buildPasteFlowImageSheetJs(sheetPrompt), null)
            currentAutomationStatus = "Master Sheet \"$sheetTitle\" ditempel ke Google Flow (Mode Gambar). Klik Generate, unduh hasilnya, lalu klik 'Simpan / Impor Gambar'."
            onConsumePendingFlowSheetPrompt()
        } else {
            queuedFlowSheetPrompt = sheetPrompt
            queuedFlowSheetTitle = sheetTitle
            currentAutomationStatus = "Membuka Google Flow (Mode Gambar) untuk Master Sheet \"$sheetTitle\"..."
            wv.loadUrl(VideoRenderEngine.GOOGLE_FLOW.targetUrl)
            onConsumePendingFlowSheetPrompt()
        }
    }

    LaunchedEffect(isAutoPromptRunning, queueGenerationId) {
        if (!isAutoPromptRunning) return@LaunchedEffect
        val genSnapshot = queueGenAtomic.get()
        val effectiveStartMs = queueStartedAtMsRef.get().takeIf { it > 0L }
            ?: System.currentTimeMillis().also { queueStartedAtMsRef.set(it) }
        withContext(Dispatchers.IO) {
            snapshotDownloadFolderKeys(context, effectiveStartMs - 1_500L, knownDownloadKeys)
        }
        while (latestAutoPromptRunning && queueGenAtomic.get() == genSnapshot) {
            delay(1_500L)
            if (!latestAutoPromptRunning || queueGenAtomic.get() != genSnapshot) break
            if (isDownloadClaimedAtomic.get()) continue
            val currentSlot = lockedSlotAtomic.get()
            val maxSlot = latestScenes.size.coerceAtLeast(1)
            if (currentSlot !in 1..maxSlot) continue
            val dispatchToken = activeDispatchTokenRef.get()
            if (dispatchToken.isBlank()) continue

            val captured = withContext(Dispatchers.IO) {
                scanAndStageNewestDownloadMp4(
                    context = context,
                    queueStartMs = effectiveStartMs,
                    activeSlot = currentSlot,
                    knownKeys = knownDownloadKeys.toSet(),
                    processedKeys = processedDownloadKeys.toSet(),
                    episodeNumber = safeEpisodeNumber,
                    isDramaSeries = isDrama
                )
            }
            if (captured != null &&
                latestAutoPromptRunning &&
                queueGenAtomic.get() == genSnapshot &&
                lockedSlotAtomic.get() == currentSlot &&
                !isDownloadClaimedAtomic.get()
            ) {
                processedDownloadKeys.add(captured.key)
                processedDownloadKeys.add("name:${captured.displayName.lowercase()}")
                handleWebViewVideoDetected(
                    currentSlot,
                    dispatchToken,
                    Uri.fromFile(captured.outFile).toString()
                )
            }
        }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            containerColor = SlateNavy,
            titleContentColor = CrispWhite,
            textContentColor = CoolGray,
            title = {
                Text(
                    text = "Reset & Hapus Proyek",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = CrispWhite
                )
            },
            text = {
                Text(
                    text = "Reset & Hapus Proyek Aktif? Semua klip video dan naskah pada proyek ini akan dihapus.",
                    fontSize = 13.sp,
                    color = CoolGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        resetAndReloadMetaAi()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricIndigo,
                        contentColor = CrispWhite
                    )
                ) {
                    Text("Ya, Hapus Proyek", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Batal", color = CoolGray, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onToggleFullScreen(true) },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Icon(Icons.Rounded.Fullscreen, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Layar Penuh",
                    fontSize = 12.sp,
                    color = CrispWhite,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = { openEngineInChrome(context, activeSceneEngine.targetUrl) },
                modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = CoolGray, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Browser (${activeSceneEngine.shortName})",
                    fontSize = 12.sp,
                    color = CrispWhite,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (isAutoPromptRunning) {
                        stopAutoPromptSequence()
                    } else {
                        onConsumeAutoStartProduction()
                        startAutoPromptSequence()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isAutoPromptRunning) StudioAmber else ElectricIndigo,
                    contentColor = if (isAutoPromptRunning) ObsidianBg else CrispWhite
                )
            ) {
                Icon(
                    imageVector = if (isAutoPromptRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isAutoPromptRunning) {
                        "Hentikan (${slotDisplayName(currentQueueIndex)} · $currentQueueIndex/${scenes.size})"
                    } else if (isDrama && scenes.isNotEmpty()) {
                        "Jalankan Antrean (Adegan ${slotGlobalNum(1)}–${slotGlobalNum(scenes.size)})"
                    } else {
                        "Jalankan Antrean (${scenes.size} Scene)"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = { showResetConfirmDialog = true },
                modifier = Modifier.defaultMinSize(minHeight = 46.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = CoolGray,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Reset",
                    fontSize = 12.sp,
                    color = CrispWhite,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val targetSlot = (if (isAutoPromptRunning && currentQueueIndex > 0) currentQueueIndex else activeSceneNumber)
                        .coerceIn(1, scenes.size.coerceAtLeast(1))
                    currentAutomationStatus = "Menangkap video Google Flow untuk ${slotDisplayName(targetSlot)}..."
                    webViewRef?.evaluateJavascript(buildManualCaptureFlowVideoJs(targetSlot - 1)) { rawResult ->
                        if (rawResult?.contains("NO_VIDEO") == true) {
                            currentAutomationStatus = "Belum ada video Google Flow yang siap ditangkap di layar (${slotDisplayName(targetSlot)})."
                            Toast.makeText(
                                context,
                                "Belum ada video Google Flow yang siap ditangkap di layar.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CyanGlow)
            ) {
                Text(
                    text = "Tangkap Video Flow Sekarang",
                    fontSize = 11.sp,
                    color = CyanGlow,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        Text(
            text = currentAutomationStatus,
            fontSize = 12.sp,
            color = if (isWaitingForVideo) CyanGlow else CoolGray,
            fontWeight = if (isWaitingForVideo) FontWeight.SemiBold else FontWeight.Normal
        )

        if (!isFullScreen) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PureWhite)
            ) {
                MetaAiAutoWebView(
                    modifier = Modifier.fillMaxSize(),
                    initialUrl = initialEngineUrl,
                    contentGoal = contentGoal,
                    aspectRatioCode = aspectOption.code,
                    episodeNumber = safeEpisodeNumber,
                    maxSceneCount = scenes.size.coerceAtLeast(1),
                    lockedSceneSlot = currentQueueIndex,
                    isAutoPromptRunning = isAutoPromptRunning,
                    autoStartProduction = autoStartProduction,
                    isZoomed70 = isZoomed70,
                    modelPhotoUri = modelPhotoUri,
                    productPhotoUris = productPhotoUris,
                    lastFrameUri = lastFrameUri,
                    referenceFrameFile = resolveEffectiveScene1RefFile(),
                    masterVisualAssets = masterVisualAssets,
                    scenes = scenes,
                    isSheetImageMode = !queuedFlowSheetPrompt.isNullOrBlank(),
                    isMasterSheetSessionActive = isMasterSheetSessionActive,
                    onFlowPageReadyForSheet = {
                        val pendingPrompt = queuedFlowSheetPrompt
                        val pendingTitle = queuedFlowSheetTitle ?: "Master Visual Sheet"
                        if (!pendingPrompt.isNullOrBlank()) {
                            queuedFlowSheetPrompt = null
                            queuedFlowSheetTitle = null
                            webViewRef?.evaluateJavascript(buildPasteFlowImageSheetJs(pendingPrompt), null)
                            currentAutomationStatus = "Master Sheet \"$pendingTitle\" siap di Google Flow (Mode Gambar). Klik Generate, unduh hasilnya, lalu simpan via 'Simpan / Impor Gambar'."
                        }
                    },
                    autoHybridMode = autoHybridMode,
                    metaAiLoginEmail = metaAiLoginEmail,
                    metaAiLoginPassword = metaAiLoginPassword,
                    onWebViewReady = { webViewRef = it },
                    onLoadingProgress = { pageProgress = it },
                    onUrlChanged = { newUrl ->
                        currentWebUrl = newUrl
                        if (!userToggledControls) {
                            isControlsExpanded = !isLoginOrCaptchaUrl(newUrl)
                        }
                    },
                    onLoginAutoFilled = {
                        currentAutomationStatus = "Halaman login terdeteksi: Email & Password otomatis terisi. Ketuk tombol Log In (atau selesaikan 2FA)."
                    },
                    onMetaAiReadyForAutoStart = {
                        val pendingScene = pendingDispatchSceneRef.get()
                        val pendingGen = pendingDispatchGenRef.get()
                        if (pendingScene > 0 &&
                            latestAutoPromptRunning &&
                            pendingGen == queueGenAtomic.get() &&
                            !isSceneBusyAtomic.get()
                        ) {
                            val expectedEngine = resolveRenderEngineForScene(pendingScene, latestAutoHybridMode)
                            val loadedUrl = webViewRef?.url ?: latestCurrentWebUrl
                            if (isHostMatchingEngine(loadedUrl, expectedEngine)) {
                                pendingDispatchSceneRef.set(0)
                                pendingDispatchGenRef.set(0)
                                sendSceneAt(pendingScene, pendingGen)
                            }
                        } else if (autoStartProduction && !latestAutoPromptRunning && !isSceneBusyAtomic.get()) {
                            onConsumeAutoStartProduction()
                            startAutoPromptSequence()
                        }
                    },
                    onMetaAiLoginRequired = {
                        val queueEngine = resolveRenderEngineForScene(currentQueueIndex, latestAutoHybridMode)
                        val engineName = if (isGoogleAuthHost(latestCurrentWebUrl) || isGoogleFlowHost(latestCurrentWebUrl)) {
                            VideoRenderEngine.GOOGLE_FLOW.shortName
                        } else {
                            queueEngine.shortName
                        }
                        if ((autoStartProduction || latestAutoPromptRunning) && !hasShownLoginToastForCycle) {
                            hasShownLoginToastForCycle = true
                            Toast.makeText(
                                context,
                                "Silakan selesaikan login $engineName sekali saja, setelah itu auto-prompt berjalan otomatis.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        currentAutomationStatus = "Menunggu login $engineName selesai — antrean lanjut otomatis setelah masuk editor."
                    },
                    onReferenceInjected = { sceneIdx, fileCount ->
                        val eng = resolveRenderEngineForScene(sceneIdx, latestAutoHybridMode)
                        val targetScene = latestScenes.firstOrNull { it.sceneIndex == sceneIdx }
                        val hasMasterRefs = resolveMasterReferenceFilesForScene(targetScene, latestMasterVisualAssets).isNotEmpty()
                        val slotLabel = slotDisplayName(sceneIdx)
                        currentAutomationStatus = if (hasMasterRefs) {
                            "${eng.badgeLabel} $slotLabel: otomatis melampirkan $fileCount gambar referensi (Master Character/Location Sheet + kontinuitas)..."
                        } else if (sceneIdx in 2..4 && eng == VideoRenderEngine.META_AI && resolveEffectiveScene1RefFile() != null) {
                            "Meta AI $slotLabel: otomatis mengunggah scene1_ref_frame.jpg (referensi visual ${slotDisplayName(1)})..."
                        } else if (contentGoal != ContentGoal.SALES_AFFILIATE && sceneIdx > 1 && !latestLastFrameUri.isNullOrBlank()) {
                            "${eng.badgeLabel} $slotLabel: melampirkan last_frame.jpg (sambung frame akhir ${slotDisplayName(sceneIdx - 1)})..."
                        } else {
                            "${eng.badgeLabel} $slotLabel: otomatis menyuntikkan $fileCount foto referensi..."
                        }
                    },
                    onOpenManualFilePicker = onOpenManualFilePicker,
                    onVideoReady = handleWebViewVideoDetected,
                    onScenePromptError = handleScenePromptError,
                    onFlowQuotaExhausted = handleFlowQuotaExhausted,
                    processedDownloadKeys = processedDownloadKeys
                )
            }
        }
    }

    if (isFullScreen) {
        Dialog(
            onDismissRequest = { onToggleFullScreen(false) },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = ObsidianBg
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SlateNavy)
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (autoHybridMode) "GOOGLE FLOW + META AI STUDIO" else "META AI STUDIO",
                                    color = CrispWhite,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (pageProgress in 1..99) {
                                        "${activeSceneEngine.badgeLabel} Memuat ${currentWebUrl.take(32)} ($pageProgress%)..."
                                    } else {
                                        "${activeSceneEngine.badgeLabel} Sesi cookie persisten aktif"
                                    },
                                    color = CoolGray,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                            Surface(
                                modifier = Modifier.clickable {
                                    val nextZoom = !isZoomed70
                                    isZoomed70 = nextZoom
                                    webViewRef?.let { wv ->
                                        if (nextZoom) {
                                            wv.setInitialScale(70)
                                            repeat(3) { wv.zoomOut() }
                                            wv.evaluateJavascript("document.body.style.zoom='0.7';", null)
                                        } else {
                                            wv.setInitialScale(0)
                                            repeat(3) { wv.zoomIn() }
                                            wv.evaluateJavascript("document.body.style.zoom='1.0';", null)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isZoomed70) StudioAmber else ElevatedIndigo,
                                border = BorderStroke(1.dp, if (isZoomed70) StudioAmber else CardBorder)
                            ) {
                                Text(
                                    text = if (isZoomed70) "Normal 100%" else "Zoom 70%",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    color = if (isZoomed70) ObsidianBg else CrispWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            IconButton(
                                onClick = { webViewRef?.reload() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Muat Ulang",
                                    tint = CrispWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onToggleFullScreen(false) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Tutup Layar Penuh",
                                    tint = CrispWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.clickable {
                                    webViewRef?.let { wv ->
                                        wv.pageDown(true)
                                        wv.evaluateJavascript(
                                            "(function(){ window.scrollBy(0, 300); document.querySelectorAll('div, iframe').forEach(function(el){ el.scrollTop += 300; }); })();",
                                            null
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = StudioAmber
                            ) {
                                Text(
                                    text = "▼ Gulir Bawah",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    color = ObsidianBg,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            Surface(
                                modifier = Modifier.clickable { openEngineInChrome(context, activeSceneEngine.targetUrl) },
                                shape = RoundedCornerShape(8.dp),
                                color = ElevatedIndigo,
                                border = BorderStroke(1.dp, CardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInBrowser,
                                        contentDescription = null,
                                        tint = CyanGlow,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Buka di Chrome",
                                        color = CrispWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.clickable {
                                    runCatching {
                                        android.webkit.CookieManager.getInstance().removeAllCookies(null)
                                        android.webkit.CookieManager.getInstance().flush()
                                    }
                                    webViewRef?.loadUrl("https://accounts.google.com/AccountChooser?continue=https://labs.google/fx/tools/flow")
                                    currentAutomationStatus = "Sesi Google Flow dibersihkan — silakan pilih akun Gmail cadangan."
                                    Toast.makeText(context, "Sesi Google Flow dibersihkan. Pilih akun Gmail cadangan.", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = StudioAmber,
                                border = BorderStroke(1.dp, StudioAmber)
                            ) {
                                Text(
                                    text = "Ganti Akun Flow",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    color = ObsidianBg,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            Surface(
                                modifier = Modifier.clickable {
                                    val targetSlot = (if (isAutoPromptRunning && currentQueueIndex > 0) currentQueueIndex else activeSceneNumber)
                                        .coerceIn(1, scenes.size.coerceAtLeast(1))
                                    currentAutomationStatus = "Menangkap video Google Flow untuk ${slotDisplayName(targetSlot)}..."
                                    webViewRef?.evaluateJavascript(buildManualCaptureFlowVideoJs(targetSlot - 1)) { rawResult ->
                                        if (rawResult?.contains("NO_VIDEO") == true) {
                                            currentAutomationStatus = "Belum ada video Google Flow yang siap ditangkap di layar (${slotDisplayName(targetSlot)})."
                                            Toast.makeText(
                                                context,
                                                "Belum ada video Google Flow yang siap ditangkap di layar.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = ElevatedIndigo,
                                border = BorderStroke(1.dp, CyanGlow)
                            ) {
                                Text(
                                    text = "Tangkap Video Flow Sekarang",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    color = CyanGlow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            Surface(
                                modifier = Modifier.clickable {
                                    userToggledControls = true
                                    isControlsExpanded = !isControlsExpanded
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = ElevatedIndigo,
                                border = BorderStroke(1.dp, CardBorder)
                            ) {
                                Text(
                                    text = if (isControlsExpanded) {
                                        "Sembunyikan Kontrol ▲"
                                    } else {
                                        "Tampilkan Kontrol ▼"
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    color = CrispWhite,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (pageProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { pageProgress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = CyanGlow,
                            trackColor = CardBorder
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(visible = isControlsExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioInputBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (scenes.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    scenes.forEach { scene ->
                                        val selected = activeScene?.sceneIndex == scene.sceneIndex
                                        val chipEngine = resolveRenderEngineForScene(scene.sceneIndex, autoHybridMode)
                                        val engineShort = if (chipEngine == VideoRenderEngine.GOOGLE_FLOW) "Flow" else "Meta"
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                activeSceneNumber = scene.sceneIndex
                                                if (!isAutoPromptRunning && !isSceneBusyAtomic.get()) {
                                                    val curUrl = webViewRef?.url ?: currentWebUrl
                                                    if (!isHostMatchingEngine(curUrl, chipEngine)) {
                                                        webViewRef?.loadUrl(chipEngine.targetUrl)
                                                    }
                                                }
                                            },
                                            label = { Text("${slotDisplayName(scene.sceneIndex)} · $engineShort", fontSize = 11.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ElevatedIndigo,
                                                selectedLabelColor = CrispWhite,
                                                containerColor = SlateNavy,
                                                labelColor = CoolGray
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = CardBorder,
                                                selectedBorderColor = if (chipEngine == VideoRenderEngine.GOOGLE_FLOW) CyanGlow else ElectricIndigo
                                            )
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showResetConfirmDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CardBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = CoolGray,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reset", fontSize = 11.sp, color = CrispWhite, maxLines = 1)
                                }

                                Button(
                                    onClick = {
                                        val target = activeScene
                                        if (target != null) {
                                            val targetEngine = resolveRenderEngineForScene(target.sceneIndex, autoHybridMode)
                                            val (_, manualPrefix) = resolvePrefixAndUploadForScene(target.sceneIndex)
                                            val composed = buildFinalMetaAiPrompt(
                                                scene = target,
                                                refPrefix = manualPrefix,
                                                aspectRatio = aspectOption,
                                                storyGenre = selectedGenre,
                                                contentGoal = contentGoal,
                                                audienceTarget = audienceTarget,
                                                episodeNumber = safeEpisodeNumber,
                                                engine = targetEngine
                                            )
                                            val targetSlotLabel = slotDisplayName(target.sceneIndex)
                                            copyPromptToSystemClipboard(
                                                context = context,
                                                label = "Prompt $targetSlotLabel ${targetEngine.badgeLabel}",
                                                promptText = composed
                                            )
                                            onCopyPromptText("Prompt $targetSlotLabel ${targetEngine.badgeLabel}", composed)
                                            webViewRef?.evaluateJavascript(
                                                buildPasteSingleSceneJs(
                                                    scene = target,
                                                    refPrefix = manualPrefix,
                                                    aspectRatio = aspectOption,
                                                    storyGenre = selectedGenre,
                                                    contentGoal = contentGoal,
                                                    audienceTarget = audienceTarget,
                                                    episodeNumber = safeEpisodeNumber,
                                                    engine = targetEngine
                                                ),
                                                null
                                            )
                                            currentAutomationStatus = "Prompt $targetSlotLabel ${targetEngine.badgeLabel} ditempel & disalin ke Clipboard."
                                        }
                                    },
                                    enabled = activeScene != null,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPaste,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Tempel ${slotDisplayName(activeScene?.sceneIndex ?: 1)} (${activeSceneEngine.shortName})",
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (isAutoPromptRunning) {
                                        stopAutoPromptSequence()
                                    } else {
                                        onConsumeAutoStartProduction()
                                        startAutoPromptSequence()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isAutoPromptRunning) StudioRed else StudioAmber,
                                    contentColor = if (isAutoPromptRunning) CrispWhite else ObsidianBg
                                )
                            ) {
                                Text(
                                    text = if (isAutoPromptRunning) {
                                        "Hentikan Antrean (${slotDisplayName(currentQueueIndex)} · $currentQueueIndex/${scenes.size})"
                                    } else if (isDrama && scenes.isNotEmpty()) {
                                        "Jalankan Antrean (Adegan ${slotGlobalNum(1)}–${slotGlobalNum(scenes.size)})"
                                    } else {
                                        "Jalankan Antrean (${scenes.size} Scene)"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val targetSlot = (if (isAutoPromptRunning && currentQueueIndex > 0) currentQueueIndex else activeSceneNumber)
                                        .coerceIn(1, scenes.size.coerceAtLeast(1))
                                    currentAutomationStatus = "Menangkap video Google Flow untuk ${slotDisplayName(targetSlot)}..."
                                    webViewRef?.evaluateJavascript(buildManualCaptureFlowVideoJs(targetSlot - 1)) { rawResult ->
                                        if (rawResult?.contains("NO_VIDEO") == true) {
                                            currentAutomationStatus = "Belum ada video Google Flow yang siap ditangkap di layar (${slotDisplayName(targetSlot)})."
                                            Toast.makeText(
                                                context,
                                                "Belum ada video Google Flow yang siap ditangkap di layar.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CyanGlow),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Tangkap Video Flow Sekarang",
                                    fontSize = 11.sp,
                                    color = CyanGlow,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    MetaAiAutoWebView(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                            .imePadding()
                            .navigationBarsPadding()
                            .background(Color.White),
                        initialUrl = initialEngineUrl,
                        contentGoal = contentGoal,
                        aspectRatioCode = aspectOption.code,
                        episodeNumber = safeEpisodeNumber,
                        maxSceneCount = scenes.size.coerceAtLeast(1),
                        lockedSceneSlot = currentQueueIndex,
                        isAutoPromptRunning = isAutoPromptRunning,
                        autoStartProduction = autoStartProduction,
                        isZoomed70 = isZoomed70,
                        modelPhotoUri = modelPhotoUri,
                        productPhotoUris = productPhotoUris,
                        lastFrameUri = lastFrameUri,
                        referenceFrameFile = resolveEffectiveScene1RefFile(),
                        masterVisualAssets = masterVisualAssets,
                        scenes = scenes,
                        isSheetImageMode = !queuedFlowSheetPrompt.isNullOrBlank(),
                        isMasterSheetSessionActive = isMasterSheetSessionActive,
                        onFlowPageReadyForSheet = {
                            val pendingPrompt = queuedFlowSheetPrompt
                            val pendingTitle = queuedFlowSheetTitle ?: "Master Visual Sheet"
                            if (!pendingPrompt.isNullOrBlank()) {
                                queuedFlowSheetPrompt = null
                                queuedFlowSheetTitle = null
                                webViewRef?.evaluateJavascript(buildPasteFlowImageSheetJs(pendingPrompt), null)
                                currentAutomationStatus = "Master Sheet \"$pendingTitle\" siap di Google Flow (Mode Gambar). Klik Generate, unduh hasilnya, lalu simpan via 'Simpan / Impor Gambar'."
                            }
                        },
                        autoHybridMode = autoHybridMode,
                        metaAiLoginEmail = metaAiLoginEmail,
                        metaAiLoginPassword = metaAiLoginPassword,
                        onWebViewReady = { webViewRef = it },
                        onLoadingProgress = { pageProgress = it },
                        onUrlChanged = { newUrl ->
                            currentWebUrl = newUrl
                            if (!userToggledControls) {
                                isControlsExpanded = !isLoginOrCaptchaUrl(newUrl)
                            }
                        },
                        onLoginAutoFilled = {
                            currentAutomationStatus = "Halaman login terdeteksi: Email & Password otomatis terisi. Ketuk tombol Log In (atau selesaikan 2FA)."
                        },
                        onMetaAiReadyForAutoStart = {
                            val pendingScene = pendingDispatchSceneRef.get()
                            val pendingGen = pendingDispatchGenRef.get()
                            if (pendingScene > 0 &&
                                latestAutoPromptRunning &&
                                pendingGen == queueGenAtomic.get() &&
                                !isSceneBusyAtomic.get()
                            ) {
                                val expectedEngine = resolveRenderEngineForScene(pendingScene, latestAutoHybridMode)
                                val loadedUrl = webViewRef?.url ?: latestCurrentWebUrl
                                if (isHostMatchingEngine(loadedUrl, expectedEngine)) {
                                    pendingDispatchSceneRef.set(0)
                                    pendingDispatchGenRef.set(0)
                                    sendSceneAt(pendingScene, pendingGen)
                                }
                            } else if (autoStartProduction && !latestAutoPromptRunning && !isSceneBusyAtomic.get()) {
                                onConsumeAutoStartProduction()
                                startAutoPromptSequence()
                            }
                        },
                        onMetaAiLoginRequired = {
                            val queueEngine = resolveRenderEngineForScene(currentQueueIndex, latestAutoHybridMode)
                            val engineName = if (isGoogleAuthHost(latestCurrentWebUrl) || isGoogleFlowHost(latestCurrentWebUrl)) {
                                VideoRenderEngine.GOOGLE_FLOW.shortName
                            } else {
                                queueEngine.shortName
                            }
                            if ((autoStartProduction || latestAutoPromptRunning) && !hasShownLoginToastForCycle) {
                                hasShownLoginToastForCycle = true
                                Toast.makeText(
                                    context,
                                    "Silakan selesaikan login $engineName sekali saja, setelah itu auto-prompt berjalan otomatis.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            currentAutomationStatus = "Menunggu login $engineName selesai — antrean lanjut otomatis setelah masuk editor."
                        },
                        onReferenceInjected = { sceneIdx, fileCount ->
                            val eng = resolveRenderEngineForScene(sceneIdx, latestAutoHybridMode)
                            val targetScene = latestScenes.firstOrNull { it.sceneIndex == sceneIdx }
                            val hasMasterRefs = resolveMasterReferenceFilesForScene(targetScene, latestMasterVisualAssets).isNotEmpty()
                            val slotLabel = slotDisplayName(sceneIdx)
                            currentAutomationStatus = if (hasMasterRefs) {
                                "${eng.badgeLabel} $slotLabel: otomatis melampirkan $fileCount gambar referensi (Master Character/Location Sheet + kontinuitas)..."
                            } else if (sceneIdx in 2..4 && eng == VideoRenderEngine.META_AI && resolveEffectiveScene1RefFile() != null) {
                                "Meta AI $slotLabel: otomatis mengunggah scene1_ref_frame.jpg (referensi visual ${slotDisplayName(1)})..."
                            } else if (contentGoal != ContentGoal.SALES_AFFILIATE && sceneIdx > 1 && !latestLastFrameUri.isNullOrBlank()) {
                                "${eng.badgeLabel} $slotLabel: melampirkan last_frame.jpg (sambung frame akhir ${slotDisplayName(sceneIdx - 1)})..."
                            } else {
                                "${eng.badgeLabel} $slotLabel: otomatis menyuntikkan $fileCount foto referensi..."
                            }
                        },
                        onOpenManualFilePicker = onOpenManualFilePicker,
                        onVideoReady = handleWebViewVideoDetected,
                        onScenePromptError = handleScenePromptError,
                        onFlowQuotaExhausted = handleFlowQuotaExhausted,
                        processedDownloadKeys = processedDownloadKeys
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun MetaAiAutoWebView(
    modifier: Modifier = Modifier,
    initialUrl: String = "https://www.meta.ai",
    contentGoal: ContentGoal,
    aspectRatioCode: String = AspectRatioOption.VERTICAL_9_16.code,
    episodeNumber: Int = 1,
    maxSceneCount: Int = 6,
    lockedSceneSlot: Int = 1,
    isAutoPromptRunning: Boolean,
    autoStartProduction: Boolean = false,
    isZoomed70: Boolean = false,
    modelPhotoUri: String?,
    productPhotoUris: List<String>,
    lastFrameUri: String? = null,
    referenceFrameFile: File? = null,
    masterVisualAssets: List<MasterVisualAsset> = emptyList(),
    scenes: List<ScenePrompt> = emptyList(),
    isSheetImageMode: Boolean = false,
    isMasterSheetSessionActive: Boolean = false,
    onFlowPageReadyForSheet: () -> Unit = {},
    autoHybridMode: Boolean = true,
    metaAiLoginEmail: String,
    metaAiLoginPassword: String,
    onWebViewReady: (WebView) -> Unit,
    onLoadingProgress: (Int) -> Unit,
    onUrlChanged: (String) -> Unit,
    onLoginAutoFilled: () -> Unit,
    onMetaAiReadyForAutoStart: () -> Unit = {},
    onMetaAiLoginRequired: () -> Unit = {},
    onReferenceInjected: (Int, Int) -> Unit,
    onOpenManualFilePicker: (ValueCallback<Array<Uri>>) -> Unit,
    onVideoReady: (Int, String, String) -> Unit,
    onScenePromptError: (Int, String, String) -> Unit = { _, _, _ -> },
    onFlowQuotaExhausted: () -> Unit = {},
    processedDownloadKeys: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
) {
    val composableContext = LocalContext.current
    val latestContentGoal by rememberUpdatedState(contentGoal)
    val latestAspectRatioCode by rememberUpdatedState(aspectRatioCode)
    val latestEpisodeNumber by rememberUpdatedState(episodeNumber.coerceAtLeast(1))
    val latestMaxSceneCount by rememberUpdatedState(maxSceneCount.coerceIn(1, 12))
    val latestLockedSceneSlot by rememberUpdatedState(lockedSceneSlot.coerceIn(1, 12))
    val latestAutoPromptRunning by rememberUpdatedState(isAutoPromptRunning)
    val latestAutoStartProduction by rememberUpdatedState(autoStartProduction)
    val latestIsZoomed70 by rememberUpdatedState(isZoomed70)
    val latestModelPhotoUri by rememberUpdatedState(modelPhotoUri)
    val latestProductPhotoUris by rememberUpdatedState(productPhotoUris)
    val latestLastFrameUri by rememberUpdatedState(lastFrameUri)
    val latestReferenceFrameFile by rememberUpdatedState(referenceFrameFile)
    val latestMasterVisualAssets by rememberUpdatedState(masterVisualAssets)
    val latestScenes by rememberUpdatedState(scenes)
    val latestIsSheetImageMode by rememberUpdatedState(isSheetImageMode)
    val latestIsMasterSheetSessionActive by rememberUpdatedState(isMasterSheetSessionActive)
    val latestOnFlowPageReadyForSheet by rememberUpdatedState(onFlowPageReadyForSheet)
    val latestAutoHybridMode by rememberUpdatedState(autoHybridMode)
    val latestMetaLoginEmail by rememberUpdatedState(metaAiLoginEmail)
    val latestMetaLoginPassword by rememberUpdatedState(metaAiLoginPassword)
    val latestOnLoadingProgress by rememberUpdatedState(onLoadingProgress)
    val latestOnUrlChanged by rememberUpdatedState(onUrlChanged)
    val latestOnLoginAutoFilled by rememberUpdatedState(onLoginAutoFilled)
    val latestOnMetaAiReadyForAutoStart by rememberUpdatedState(onMetaAiReadyForAutoStart)
    val latestOnMetaAiLoginRequired by rememberUpdatedState(onMetaAiLoginRequired)
    val latestOnReferenceInjected by rememberUpdatedState(onReferenceInjected)
    val latestOnOpenManualFilePicker by rememberUpdatedState(onOpenManualFilePicker)
    val latestOnVideoReady by rememberUpdatedState(onVideoReady)
    val latestOnScenePromptError by rememberUpdatedState(onScenePromptError)
    val latestOnFlowQuotaExhausted by rememberUpdatedState(onFlowQuotaExhausted)
    val latestProcessedDownloadKeys by rememberUpdatedState(processedDownloadKeys)

    val activeSceneRef = remember { AtomicInteger(1) }
    val pendingReferenceUploadFileRef = remember { AtomicReference<File?>(null) }
    val bridgeScope = rememberCoroutineScope()
    var createdWebView by remember { mutableStateOf<WebView?>(null) }
    val inFlightFlowSceneSlots = remember { Collections.synchronizedSet(mutableSetOf<Int>()) }
    val pendingDownloadManagerMap = remember { ConcurrentHashMap<Long, PendingDmDownload>() }

    LaunchedEffect(lockedSceneSlot, isAutoPromptRunning, referenceFrameFile, autoHybridMode) {
        val currentSlot = if (isAutoPromptRunning) lockedSceneSlot.coerceIn(1, maxSceneCount.coerceIn(1, 12)) else activeSceneRef.get()
        val refCandidate = referenceFrameFile?.takeIf { it.exists() && it.length() > 0L }
        val targetEngine = resolveRenderEngineForScene(currentSlot, autoHybridMode)
        pendingReferenceUploadFileRef.set(
            if (currentSlot in 2..4 && targetEngine == VideoRenderEngine.META_AI) refCandidate else null
        )
    }

    DisposableEffect(composableContext) {
        val appContext = composableContext.applicationContext
        val downloadCompleteReceiver = object : BroadcastReceiver() {
            override fun onReceive(recvContext: Context?, intent: Intent?) {
                if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (completedId <= 0L) return
                val pending = pendingDownloadManagerMap.remove(completedId) ?: return
                val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return

                bridgeScope.launch(Dispatchers.IO) {
                    var copiedFile: File? = null
                    runCatching {
                        val query = DownloadManager.Query().setFilterById(completedId)
                        dm.query(query)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                                val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else -1
                                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                                    val localUriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
                                    val localUriStr = if (localUriIdx >= 0) cursor.getString(localUriIdx) else null
                                    localUriStr?.let { raw ->
                                        runCatching { Uri.parse(raw).path }.getOrNull()?.let { path ->
                                            val f = File(path)
                                            latestProcessedDownloadKeys.add("file:${f.absolutePath}")
                                            latestProcessedDownloadKeys.add("name:${f.name.lowercase()}")
                                        }
                                    }
                                    val fileUri = runCatching { dm.getUriForDownloadedFile(completedId) }.getOrNull()
                                        ?: localUriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
                                    if (fileUri != null) {
                                        copiedFile = copyUriToInternalSceneFile(
                                            context = appContext,
                                            sourceUri = fileUri,
                                            slotOneBased = pending.sceneSlot,
                                            episodeNumber = pending.episodeNumber,
                                            isDramaSeries = pending.isDramaSeries
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val readyFile = copiedFile
                    if (readyFile != null && readyFile.exists() && readyFile.length() > MIN_VALID_FLOW_VIDEO_BYTES) {
                        val internalUri = Uri.fromFile(readyFile).toString()
                        withContext(Dispatchers.Main) {
                            latestOnVideoReady(pending.sceneSlot, "", internalUri)
                        }
                        return@launch
                    }

                    if (!inFlightFlowSceneSlots.add(pending.sceneSlot)) return@launch
                    try {
                        val fallbackOut = ProjectStoragePaths.getSceneClipFile(
                            context = appContext,
                            slotOneBased = pending.sceneSlot,
                            episodeNumber = pending.episodeNumber,
                            isDramaSeries = pending.isDramaSeries
                        )
                        val fallbackSaved = downloadFlowVideoToFile(
                            videoUrl = pending.url,
                            userAgent = pending.userAgent.ifBlank { DEFAULT_FLOW_CHROME_UA },
                            outFile = fallbackOut
                        )
                        if (fallbackSaved && fallbackOut.exists() && fallbackOut.length() > MIN_VALID_FLOW_VIDEO_BYTES) {
                            val uriStr = Uri.fromFile(fallbackOut).toString()
                            withContext(Dispatchers.Main) {
                                latestOnVideoReady(pending.sceneSlot, "", uriStr)
                            }
                        } else {
                            withContext(Dispatchers.Main) {
                                latestOnScenePromptError(
                                    pending.sceneSlot,
                                    "",
                                    "Gagal mengunduh video ke ${fallbackOut.name}."
                                )
                            }
                        }
                    } finally {
                        inFlightFlowSceneSlots.remove(pending.sceneSlot)
                    }
                }
            }
        }

        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                downloadCompleteReceiver,
                IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                ContextCompat.RECEIVER_EXPORTED
            )
        }

        onDispose {
            runCatching { appContext.unregisterReceiver(downloadCompleteReceiver) }
            runCatching {
                createdWebView?.evaluateJavascript(
                    "window.__karyaflowStop = true; if (window.__karyaflowPrepareTimer) { clearInterval(window.__karyaflowPrepareTimer); window.__karyaflowPrepareTimer = null; } if (window.__karyaflowFlowPrepTimer) { clearInterval(window.__karyaflowFlowPrepTimer); window.__karyaflowFlowPrepTimer = null; } if (window.__karyaflowPollTimer) { clearInterval(window.__karyaflowPollTimer); window.__karyaflowPollTimer = null; } if (window.__karyaflowFlowVideoInterceptorTimer) { clearInterval(window.__karyaflowFlowVideoInterceptorTimer); window.__karyaflowFlowVideoInterceptorTimer = null; } if (window.__karyaflowFlowObserver) { try { window.__karyaflowFlowObserver.disconnect(); } catch (e) {} window.__karyaflowFlowObserver = null; }",
                    null
                )
                createdWebView?.stopLoading()
                CookieManager.getInstance().flush()
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                createdWebView = this
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.WHITE)

                isNestedScrollingEnabled = true
                isVerticalScrollBarEnabled = true
                overScrollMode = View.OVER_SCROLL_ALWAYS
                isFocusable = true
                isFocusableInTouchMode = true

                setOnTouchListener { view, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                            view.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            view.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    false
                }

                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)

                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.loadsImagesAutomatically = true
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.setSupportMultipleWindows(false)
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.setSupportZoom(true)
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.allowFileAccess = true
                settings.allowContentAccess = true

                val defaultUa = settings.userAgentString.orEmpty()
                val chromeUa = defaultUa
                    .replace("; wv)", ")")
                    .replace("; wv", "")
                    .ifBlank { DEFAULT_FLOW_CHROME_UA }
                settings.userAgentString = chromeUa

                fun resolveFlowSlotOneBased(zeroBasedSceneIdx: Int): Int {
                    return if (latestAutoPromptRunning && latestLockedSceneSlot > 0) {
                        latestLockedSceneSlot.coerceIn(1, latestMaxSceneCount)
                    } else {
                        (zeroBasedSceneIdx.coerceAtLeast(0) + 1).coerceIn(1, latestMaxSceneCount)
                    }
                }

                fun saveFlowBase64BytesToSlot(slotOneBased: Int, base64DataUrl: String) {
                    if (!inFlightFlowSceneSlots.add(slotOneBased)) return
                    val activeEp = latestEpisodeNumber
                    val isDramaMode = latestContentGoal == ContentGoal.DRAMA_SERIES
                    bridgeScope.launch(Dispatchers.IO) {
                        try {
                            val rawBase64 = base64DataUrl.substringAfter("base64,", base64DataUrl).trim()
                            require(rawBase64.isNotBlank()) { "Data Base64 video Google Flow kosong." }
                            val decodedBytes = Base64.decode(rawBase64, Base64.DEFAULT)
                            require(decodedBytes.size > MIN_VALID_FLOW_VIDEO_BYTES.toInt()) {
                                "Ukuran data video Google Flow terlalu kecil (${decodedBytes.size} byte)."
                            }
                            val outFile = ProjectStoragePaths.getSceneClipFile(
                                context = context,
                                slotOneBased = slotOneBased,
                                episodeNumber = activeEp,
                                isDramaSeries = isDramaMode
                            )
                            synchronized(flowFileWriteLock) {
                                FileOutputStream(outFile).use { it.write(decodedBytes) }
                            }
                            require(outFile.exists() && outFile.length() > MIN_VALID_FLOW_VIDEO_BYTES) {
                                "File ${outFile.name} tidak valid setelah disimpan."
                            }
                            val fileUri = Uri.fromFile(outFile).toString()
                            post {
                                latestOnVideoReady(slotOneBased, "", fileUri)
                            }
                        } catch (err: Throwable) {
                            post {
                                latestOnScenePromptError(
                                    slotOneBased,
                                    "",
                                    err.message ?: "Gagal menyimpan video Base64 Google Flow."
                                )
                            }
                        } finally {
                            inFlightFlowSceneSlots.remove(slotOneBased)
                        }
                    }
                }

                fun downloadFlowUrlToSlot(slotOneBased: Int, videoUrl: String, requestUserAgent: String) {
                    if (!inFlightFlowSceneSlots.add(slotOneBased)) return
                    val activeEp = latestEpisodeNumber
                    val isDramaMode = latestContentGoal == ContentGoal.DRAMA_SERIES
                    bridgeScope.launch(Dispatchers.IO) {
                        try {
                            val outFile = ProjectStoragePaths.getSceneClipFile(
                                context = context,
                                slotOneBased = slotOneBased,
                                episodeNumber = activeEp,
                                isDramaSeries = isDramaMode
                            )
                            val saved = downloadFlowVideoToFile(
                                videoUrl = videoUrl,
                                userAgent = requestUserAgent.ifBlank { chromeUa },
                                outFile = outFile
                            )
                            if (saved && outFile.exists() && outFile.length() > MIN_VALID_FLOW_VIDEO_BYTES) {
                                val fileUri = Uri.fromFile(outFile).toString()
                                post {
                                    latestOnVideoReady(slotOneBased, "", fileUri)
                                }
                            } else {
                                post {
                                    latestOnScenePromptError(
                                        slotOneBased,
                                        "",
                                        "Gagal mengunduh video Google Flow ke ${outFile.name}."
                                    )
                                }
                            }
                        } finally {
                            inFlightFlowSceneSlots.remove(slotOneBased)
                        }
                    }
                }

                setDownloadListener { url, userAgent, _, mimeType, _ ->
                    if (url.isNullOrBlank()) return@setDownloadListener
                    val slotOneBased = if (latestAutoPromptRunning && latestLockedSceneSlot > 0) {
                        latestLockedSceneSlot.coerceIn(1, latestMaxSceneCount)
                    } else {
                        activeSceneRef.get().coerceIn(1, latestMaxSceneCount)
                    }
                    val activeEp = latestEpisodeNumber
                    val isDramaMode = latestContentGoal == ContentGoal.DRAMA_SERIES
                    val globalSceneNum = resolveGlobalSceneNumber(slotOneBased, activeEp, isDramaMode)
                    val displaySceneLabel = if (isDramaMode) {
                        "Adegan ${formatGlobalSceneNumber2(globalSceneNum)}"
                    } else {
                        "Adegan $slotOneBased"
                    }
                    when {
                        url.startsWith("https://", ignoreCase = true) ||
                            url.startsWith("http://", ignoreCase = true) -> {
                            val effectiveUa = userAgent.orEmpty().ifBlank { chromeUa }
                            val enqueuedId = runCatching {
                                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                                if (dm != null) {
                                    val dmFileName = "karyaflow_flow_scene_${slotOneBased}_${System.currentTimeMillis()}.mp4"
                                    val refererUrl = if (isGoogleFlowHost(this@apply.url)) {
                                        "https://labs.google/"
                                    } else {
                                        this@apply.url ?: "https://www.meta.ai/"
                                    }
                                    val request = DownloadManager.Request(Uri.parse(url)).apply {
                                        setTitle("KaryaFlow $displaySceneLabel")
                                        setDescription("Mengunduh klip $displaySceneLabel ke Download")
                                        setMimeType(
                                            mimeType?.takeIf { it.startsWith("video/", ignoreCase = true) }
                                                ?: "video/mp4"
                                        )
                                        setNotificationVisibility(
                                            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                                        )
                                        setDestinationInExternalPublicDir(
                                            Environment.DIRECTORY_DOWNLOADS,
                                            dmFileName
                                        )
                                        addRequestHeader("User-Agent", effectiveUa)
                                        addRequestHeader("Referer", refererUrl)
                                        val cookie = resolveFlowCookieHeader(url)
                                        if (cookie.isNotBlank()) {
                                            addRequestHeader("Cookie", cookie)
                                        }
                                    }
                                    dm.enqueue(request)
                                } else {
                                    -1L
                                }
                            }.getOrDefault(-1L)

                            if (enqueuedId > 0L) {
                                pendingDownloadManagerMap[enqueuedId] = PendingDmDownload(
                                    sceneSlot = slotOneBased,
                                    url = url,
                                    userAgent = effectiveUa,
                                    episodeNumber = activeEp,
                                    isDramaSeries = isDramaMode
                                )
                            } else {
                                downloadFlowUrlToSlot(slotOneBased, url, effectiveUa)
                            }
                        }
                        url.startsWith("data:", ignoreCase = true) -> {
                            saveFlowBase64BytesToSlot(slotOneBased, url)
                        }
                        url.startsWith("blob:", ignoreCase = true) -> {
                            val zeroIdx = (slotOneBased - 1).coerceAtLeast(0)
                            val blobUrlJson = JSONObject.quote(url)
                            evaluateJavascript(
                                """
                                (function() {
                                    fetch($blobUrlJson)
                                        .then(function(r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.blob(); })
                                        .then(function(b) {
                                            if (!b || b.size <= 10000) return;
                                            var reader = new FileReader();
                                            reader.onloadend = function() {
                                                if (typeof reader.result === 'string' && window.AndroidBridge && window.AndroidBridge.saveFlowVideoFromBase64) {
                                                    window.AndroidBridge.saveFlowVideoFromBase64($zeroIdx, reader.result);
                                                }
                                            };
                                            reader.readAsDataURL(b);
                                        })
                                        .catch(function() {});
                                })();
                                """.trimIndent(),
                                null
                            )
                        }
                    }
                }

                val videoBridge = AndroidVideoBridge(
                    onPrepareSceneUploadCallback = { sceneIdx ->
                        activeSceneRef.set(sceneIdx.coerceIn(1, latestMaxSceneCount))
                    },
                    onVideoReadyCallback = { idx, token, url ->
                        post { latestOnVideoReady(idx, token, url) }
                    },
                    onSaveFlowVideoFromBase64Callback = { zeroBasedSceneIdx, base64DataUrl ->
                        val slotOneBased = resolveFlowSlotOneBased(zeroBasedSceneIdx)
                        saveFlowBase64BytesToSlot(slotOneBased, base64DataUrl)
                    },
                    onFlowVideoUrlDetectedCallback = { zeroBasedSceneIdx, videoUrl ->
                        val slotOneBased = resolveFlowSlotOneBased(zeroBasedSceneIdx)
                        if (videoUrl.startsWith("data:", ignoreCase = true)) {
                            saveFlowBase64BytesToSlot(slotOneBased, videoUrl)
                        } else {
                            downloadFlowUrlToSlot(slotOneBased, videoUrl, chromeUa)
                        }
                    },
                    onScenePromptErrorCallback = { idx, token, reason ->
                        post { latestOnScenePromptError(idx, token, reason) }
                    },
                    onLoginAutoFilledCallback = {
                        post { latestOnLoginAutoFilled() }
                    },
                    onMetaAiReadyForAutoStartCallback = {
                        post { latestOnMetaAiReadyForAutoStart() }
                    },
                    onMetaAiLoginRequiredCallback = {
                        post { latestOnMetaAiLoginRequired() }
                    },
                    onFlowQuotaExhaustedCallback = {
                        post { latestOnFlowQuotaExhausted() }
                    }
                )
                addJavascriptInterface(videoBridge, "AndroidVideoBridge")
                addJavascriptInterface(videoBridge, "AndroidBridge")

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        super.onProgressChanged(view, newProgress)
                        latestOnLoadingProgress(newProgress)
                    }

                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?
                    ): Boolean {
                        if (filePathCallback == null) return false

                        val sceneIndex = if (latestAutoPromptRunning) {
                            latestLockedSceneSlot.coerceIn(1, latestMaxSceneCount)
                        } else {
                            activeSceneRef.get().coerceIn(1, latestMaxSceneCount)
                        }
                        val targetScene = latestScenes.firstOrNull { it.sceneIndex == sceneIndex }
                        val targetEngine = resolveRenderEngineForScene(sceneIndex, latestAutoHybridMode)
                        val scene1RefFile = latestReferenceFrameFile?.takeIf { it.exists() && it.length() > 0L }
                            ?: ProjectStoragePaths.getScene1RefFrameFile(context).takeIf { it.exists() && it.length() > 0L }
                        val pendingRefFile = pendingReferenceUploadFileRef.get()
                            ?.takeIf { it.exists() && it.length() > 0L }
                            ?: scene1RefFile

                        val combinedUris = resolveCombinedReferenceUrisForScene(
                            sceneIndex = sceneIndex,
                            scene = targetScene,
                            masterAssets = latestMasterVisualAssets,
                            contentGoal = latestContentGoal,
                            modelPhotoUri = latestModelPhotoUri,
                            productPhotoUris = latestProductPhotoUris,
                            lastFrameUri = latestLastFrameUri,
                            scene1RefFile = pendingRefFile,
                            targetEngine = targetEngine
                        )

                        val hasMasterRefs = resolveMasterReferenceFilesForScene(targetScene, latestMasterVisualAssets).isNotEmpty()
                        val shouldAutoInject = combinedUris.isNotEmpty() && (
                            latestAutoPromptRunning ||
                                (!latestIsSheetImageMode && !latestIsMasterSheetSessionActive && latestScenes.isNotEmpty() && hasMasterRefs) ||
                                (sceneIndex in 2..4 && targetEngine == VideoRenderEngine.META_AI && pendingRefFile != null)
                            )

                        if (shouldAutoInject) {
                            val allowMultiple =
                                fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                            val urisToSend = if (allowMultiple) {
                                combinedUris.toTypedArray()
                            } else {
                                arrayOf(combinedUris.first())
                            }
                            filePathCallback.onReceiveValue(urisToSend)
                            latestOnReferenceInjected(sceneIndex, urisToSend.size)
                            return true
                        }

                        latestOnOpenManualFilePicker(filePathCallback)
                        return true
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean = false

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        latestOnLoadingProgress(15)
                        if (!url.isNullOrBlank()) {
                            latestOnUrlChanged(url)
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        latestOnLoadingProgress(100)
                        cookieManager.flush()
                        if (!url.isNullOrBlank()) {
                            latestOnUrlChanged(url)
                        }

                        if (view != null && latestIsZoomed70) {
                            view.evaluateJavascript("document.body.style.zoom='0.7';", null)
                        }

                        if (view != null &&
                            latestMetaLoginEmail.isNotBlank() &&
                            latestMetaLoginPassword.isNotBlank() &&
                            isTrustedMetaAuthHost(url)
                        ) {
                            view.evaluateJavascript(
                                buildMetaLoginAutoFillJs(
                                    email = latestMetaLoginEmail,
                                    password = latestMetaLoginPassword
                                ),
                                null
                            )
                        }

                        if (view != null && isGoogleFlowHost(url)) {
                            view.evaluateJavascript(
                                buildGoogleFlowVideoInterceptorJs(
                                    defaultZeroBasedSceneIndex = (latestLockedSceneSlot - 1).coerceAtLeast(0),
                                    aspectCode = latestAspectRatioCode
                                ),
                                null
                            )
                        }

                        if (view != null && isGoogleFlowHost(url) && latestIsSheetImageMode) {
                            postDelayed({ latestOnFlowPageReadyForSheet() }, 1_100L)
                        } else if (view != null &&
                            (latestAutoStartProduction || latestAutoPromptRunning) &&
                            isSupportedEngineReadyHost(url)
                        ) {
                            view.evaluateJavascript(
                                buildCheckMetaAiReadyOrLoginJs(latestAspectRatioCode),
                                null
                            )
                        } else if (view != null && isGoogleFlowHost(url)) {
                            view.evaluateJavascript(
                                buildGoogleFlowAutoPrepareJs(latestAspectRatioCode),
                                null
                            )
                        }
                    }
                }

                loadUrl(initialUrl.ifBlank { "https://www.meta.ai" })
                onWebViewReady(this)
            }
        }
    )
}

internal fun buildFinalMetaAiPrompt(
    scene: ScenePrompt,
    refPrefix: String,
    aspectRatio: AspectRatioOption,
    storyGenre: StoryGenre,
    contentGoal: ContentGoal,
    audienceTarget: AudienceTarget = AudienceTarget.INDONESIA,
    episodeNumber: Int = 1,
    engine: VideoRenderEngine = VideoRenderEngine.META_AI
): String {
    val isDrama = contentGoal == ContentGoal.DRAMA_SERIES
    val durSec = if (isDrama) 10 else scene.durationSec.coerceAtLeast(5)
    val safeEpisode = episodeNumber.coerceAtLeast(1)
    val isEp2PlusScene1 = isDrama && scene.sceneIndex == 1 && safeEpisode >= 2
    val hasNarratorContent = (isDrama && !isEp2PlusScene1 && ((scene.sceneIndex == 1 && safeEpisode == 1) || (scene.voEnabled && scene.narasiVo.isNotBlank()) || scene.narasiVo.isNotBlank())) ||
        (!isDrama && scene.voiceOverLine.isNotBlank())
    val needsFlowNarratorVoice = engine == VideoRenderEngine.GOOGLE_FLOW && hasNarratorContent

    if (isDrama) {
        val rawVp = scene.visualPrompt.trim()
        val isMasterDramaBoxPrompt = rawVp.contains("vertical cinematic drama", ignoreCase = true) ||
            rawVp.contains("says in Indonesian:", ignoreCase = true) ||
            rawVp.contains("Seconds 0-5", ignoreCase = true) ||
            rawVp.contains("Exactly 3 people in the room", ignoreCase = true)

        if (isMasterDramaBoxPrompt) {
            val prefix = if (refPrefix.isNotBlank()) refPrefix else ""
            val continuationHeader = if (isEp2PlusScene1 &&
                !rawVp.contains("THIS IS EPISODE", ignoreCase = true)
            ) {
                GeminiService.buildEpisodeContinuationDirective(safeEpisode) + " "
            } else {
                ""
            }
            var withRef = if (prefix.isNotBlank() && !rawVp.startsWith(prefix)) {
                "$prefix$continuationHeader$rawVp"
            } else {
                "$continuationHeader$rawVp"
            }
            if (isEp2PlusScene1) {
                withRef = withRef
                    .replace(Regex(",?\\s*expressive human Indonesian drama narrator voice-over[^.\\n]*", RegexOption.IGNORE_CASE), "")
                    .trim()
            } else if (needsFlowNarratorVoice) {
                withRef = withRef
                    .replace(Regex(",?\\s*no background voice,\\s*no narrator", RegexOption.IGNORE_CASE), "")
                    .trim()
                if (!withRef.contains("expressive human Indonesian drama narrator voice-over", ignoreCase = true)) {
                    withRef = "$withRef. ${GeminiService.GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE}"
                }
            }
            return GeminiService.appendDramaConsistencyLock(withRef)
        }
    }

    var body = GeminiService.stripTrailingDialogDirectives(scene.visualPrompt)
    body = body.replace(Regex("^Vertical 9:16( portrait)? aspect ratio[^,]*,\\s*", RegexOption.IGNORE_CASE), "")
    body = body.replace(Regex("^Horizontal 16:9( widescreen cinema)? aspect ratio[^,]*,\\s*", RegexOption.IGNORE_CASE), "")
    body = body.replace(Regex("^10-second continuous cinematic video,\\s*slow realistic pacing,?\\s*", RegexOption.IGNORE_CASE), "")
    body = body.replace(Regex("^Animate\\s+(?:9:16|16:9)\\s+(?:drama cinema clip|video)\\s*\\([^)]*\\):\\s*", RegexOption.IGNORE_CASE), "")
    if (isDrama) {
        body = body.replace(Regex("\\b5\\s*(?:-|\\s)?seconds?\\b", RegexOption.IGNORE_CASE), "10-second")
        body = body.replace(Regex(",?\\s*10-second continuous video,[^:]*:\\s*", RegexOption.IGNORE_CASE), " ")
    }
    body = body.replace(Regex(",?\\s*characters acting and speaking naturally[^\\n]*$", RegexOption.IGNORE_CASE), "")
    body = body.replace(Regex(",?\\s*cinematic silent acting,.*$", RegexOption.IGNORE_CASE), "")
    body = body.replace(Regex(",?\\s*(clean cinematic frame|strictly no on-screen text|with soft ambient instrumental|realistic ambient room audio|natural lip sync).*$", RegexOption.IGNORE_CASE), "")
        .trim()
        .trimEnd(',', '.')
    if (body.isBlank()) {
        body = "Clean cinematic ${aspectRatio.code} motion shot"
    }

    val dialogDirectiveBlock = GeminiService.formatExplicitSpeakerDialogLines(
        dialogAktor = scene.dialogAktor,
        castInScene = scene.castInScene,
        audienceTarget = audienceTarget,
        fallbackVisualPrompt = scene.visualPrompt
    )
    val usesSeparateGeminiVo = !isDrama || scene.voEnabled || dialogDirectiveBlock.isBlank()

    if (isDrama) {
        val continuityDirective = when (scene.sceneIndex) {
            1 -> if (safeEpisode >= 2) {
                "10-second continuous video, ${GeminiService.buildEpisodeContinuationDirective(safeEpisode)}, establishing exact outfit colors, sleeve cuts, positions, and room lighting"
            } else {
                "10-second continuous video, strictly NO angry shouting or raw conflict at second 0: seconds 0-5 establishing intro with clear Indonesian Narrator Hook introducing both characters, their friendship/business relationship, and what triggered tonight; seconds 5-10 smooth visual action opening and revealing the evidence, establishing exact outfit colors, sleeve cuts, positions, and room lighting"
            }
            6 -> "10-second continuous video, continuing directly from previous scene in the exact same room with every character from previous scene still present and visibly reacting, wearing exact same outfit colors, showing physical retrieval action first before holding any evidence prop (such as ultrasound photo, will, or ring) matching climax dialogue"
            else -> "10-second continuous video, continuing directly from previous scene in the exact same room with every character from previous scene still present and visibly reacting, wearing exact same outfit colors, showing physical retrieval action first before holding any new prop"
        }
        val lockedThreePeople = if (body.contains("Exactly 3 people in the room", ignoreCase = true)) {
            body
        } else {
            "Exactly 3 people in the room, no background extras, no duplicate reflections: $body"
        }
        val cameraShot = DramaCameraShot.resolveForScene(scene.sceneIndex)
        val shotHeader = if (body.contains("[CAMERA SHOT:", ignoreCase = true)) {
            ""
        } else {
            "[CAMERA SHOT: ${cameraShot.badgeLabel}] ${cameraShot.directorDirectiveEn}. "
        }
        val dramaVisualBase = "${refPrefix}${aspectRatio.promptPrefix}10-second continuous cinematic video, slow realistic pacing. $shotHeader$lockedThreePeople, $continuityDirective"
        val assembled = when {
            needsFlowNarratorVoice && dialogDirectiveBlock.isNotBlank() ->
                "$dramaVisualBase, ${GeminiService.GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE}, ${GeminiService.CLEAN_FRAME_NEGATIVE_REGULAR}\n$dialogDirectiveBlock"
            needsFlowNarratorVoice ->
                "$dramaVisualBase, ${GeminiService.GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE}, ${GeminiService.CLEAN_FRAME_NEGATIVE_REGULAR}"
            usesSeparateGeminiVo ->
                "$dramaVisualBase, ${GeminiService.SILENT_VO_ACTING_INSTRUCTION}, ${GeminiService.CLEAN_FRAME_NEGATIVE_REGULAR}"
            else ->
                "$dramaVisualBase, ${GeminiService.CLEAN_FRAME_NEGATIVE_REGULAR}\n$dialogDirectiveBlock"
        }
        return GeminiService.appendDramaConsistencyLock(assembled)
    }

    if (needsFlowNarratorVoice) {
        return "${refPrefix}${aspectRatio.promptPrefix}Animate ${aspectRatio.code} video ($durSec seconds real-time clip, no slow motion): $body, ${GeminiService.GOOGLE_FLOW_NARRATOR_VOCAL_DIRECTIVE}, ${GeminiService.CLEAN_FRAME_NEGATIVE_REGULAR}"
    }
    return "${refPrefix}${aspectRatio.promptPrefix}Animate ${aspectRatio.code} video ($durSec seconds real-time clip, no slow motion): $body, ${GeminiService.SILENT_VO_ACTING_INSTRUCTION}, ${GeminiService.CLEAN_FRAME_NEGATIVE_REGULAR}"
}

private fun buildSequentialSceneAndPollJs(
    scene: ScenePrompt,
    needsUpload: Boolean,
    refPrefix: String,
    aspectRatio: AspectRatioOption,
    storyGenre: StoryGenre,
    contentGoal: ContentGoal,
    audienceTarget: AudienceTarget = AudienceTarget.INDONESIA,
    episodeNumber: Int = 1,
    dispatchToken: String = "",
    engine: VideoRenderEngine = VideoRenderEngine.META_AI,
    precomposedPrompt: String? = null
): String {
    val fullPrompt = precomposedPrompt ?: buildFinalMetaAiPrompt(
        scene = scene,
        refPrefix = refPrefix,
        aspectRatio = aspectRatio,
        storyGenre = storyGenre,
        contentGoal = contentGoal,
        audienceTarget = audienceTarget,
        episodeNumber = episodeNumber,
        engine = engine
    )
    val payload = JSONObject().apply {
        put("sceneIndex", scene.sceneIndex)
        put("token", dispatchToken)
        put("engineName", engine.shortName)
        put("aspectCode", aspectRatio.code)
        put("needsUpload", needsUpload)
        put("promptBody", fullPrompt)
    }.toString()
        .replace("\u2028", "\\u2028")
        .replace("\u2029", "\\u2029")
    val flowHelpersJs = buildFlowDomHelpersJs(aspectRatio.code)

    return """
        (function() {
            const cfg = $payload;
            window.__karyaflowStop = false;
            window.__karyaflowSceneIdx = cfg.sceneIndex;
            window.__karyaflowActiveSlot = cfg.sceneIndex;
            window.__karyaflowToken = cfg.token;
            window.__karyaflowFlowVideoModeClicked = false;
            window.__karyaflowFlowAspectSet = false;
            window.__karyaflowFlowAspectMenuOpened = false;
            if (window.__karyaflowPrepareTimer) {
                clearInterval(window.__karyaflowPrepareTimer);
                window.__karyaflowPrepareTimer = null;
            }
            if (window.__karyaflowPollTimer) {
                clearInterval(window.__karyaflowPollTimer);
                window.__karyaflowPollTimer = null;
            }
            if (window.__karyaflowFlowObserver) {
                try { window.__karyaflowFlowObserver.disconnect(); } catch (e) {}
                window.__karyaflowFlowObserver = null;
            }
            const reportedUrls = window.__karyaflowReportedUrls || new Set();
            window.__karyaflowReportedUrls = reportedUrls;
            const knownVideoSrcs = window.__karyaflowKnownVideoSrcs || new Set();
            window.__karyaflowKnownVideoSrcs = knownVideoSrcs;
            const submittedTokens = window.__karyaflowSubmittedTokens || new Set();
            window.__karyaflowSubmittedTokens = submittedTokens;

            $flowHelpersJs

            function isTokenStillActive() {
                return !window.__karyaflowStop &&
                    window.__karyaflowActiveSlot === cfg.sceneIndex &&
                    window.__karyaflowToken === cfg.token;
            }

            function extractVideoSrc(v) {
                if (!v) return '';
                let src = v.currentSrc || v.src || '';
                if (!src) {
                    const sourceEl = v.querySelector('source');
                    if (sourceEl) src = sourceEl.src || '';
                }
                return (src || '').trim();
            }

            function extractDownloadHref(a) {
                if (!a) return '';
                return (a.href || a.getAttribute('href') || '').trim();
            }

            let initialVideoCount = 0;
            const initialVideoSrcs = new Set();
            const initialDownloadSrcs = new Set();
            function snapshotExistingVideos() {
                const existing = querySelectorAllDeep('video');
                initialVideoCount = existing.length;
                existing.forEach(function(v) {
                    const s = extractVideoSrc(v);
                    if (s) {
                        initialVideoSrcs.add(s);
                        knownVideoSrcs.add(s);
                    }
                });
                const dlLinks = querySelectorAllDeep('a[download], a[href*="storage.googleapis.com"], a[href*="googleusercontent.com"]');
                dlLinks.forEach(function(a) {
                    const h = extractDownloadHref(a);
                    if (h) initialDownloadSrcs.add(h);
                });
            }
            snapshotExistingVideos();

            function triggerNativeFileChooserForScene(sceneIndex) {
                if (window.AndroidVideoBridge && window.AndroidVideoBridge.onPrepareSceneUpload) {
                    window.AndroidVideoBridge.onPrepareSceneUpload(sceneIndex);
                }
                const directInput = querySelectorAllDeep('input[type="file"]')[0];
                if (directInput) {
                    directInput.click();
                    return true;
                }
                const composer = findComposerElement();
                const promptBox = composer ? findPromptContainer(composer) : document;
                const uploadSelectors = [
                    'button[aria-label*="image" i]',
                    'button[aria-label*="photo" i]',
                    'button[aria-label*="media" i]',
                    'button[aria-label*="attach" i]',
                    'button[aria-label*="upload" i]',
                    'button[aria-label*="add" i]',
                    'button[aria-label*="tambah" i]',
                    'button[aria-label*="gambar" i]',
                    '[role="button"][aria-label*="image" i]',
                    '[role="button"][aria-label*="photo" i]',
                    '[role="button"][aria-label*="media" i]',
                    '[role="button"][aria-label*="attach" i]',
                    '[role="button"][aria-label*="upload" i]',
                    '[role="button"][aria-label*="add" i]'
                ];
                let attachBtn = null;
                for (let s = 0; s < uploadSelectors.length; s++) {
                    const scoped = promptBox ? querySelectorAllDeep(uploadSelectors[s], promptBox) : [];
                    for (let i = 0; i < scoped.length; i++) {
                        if (isEnabledControl(scoped[i])) {
                            attachBtn = scoped[i];
                            break;
                        }
                    }
                    if (attachBtn) break;
                    const globalFound = querySelectorAllDeep(uploadSelectors[s]);
                    for (let j = 0; j < globalFound.length; j++) {
                        if (isEnabledControl(globalFound[j])) {
                            attachBtn = globalFound[j];
                            break;
                        }
                    }
                    if (attachBtn) break;
                }
                if (!attachBtn && promptBox) {
                    const boxBtns = querySelectorAllDeep('button, [role="button"]', promptBox);
                    for (let b = 0; b < boxBtns.length; b++) {
                        const txt = (boxBtns[b].innerText || boxBtns[b].textContent || '').trim();
                        if (isEnabledControl(boxBtns[b]) && (txt === '+' || txt === '＋')) {
                            attachBtn = boxBtns[b];
                            break;
                        }
                    }
                }
                if (attachBtn) {
                    attachBtn.click();
                    setTimeout(function() {
                        const delayedInput = querySelectorAllDeep('input[type="file"]')[0];
                        if (delayedInput) {
                            delayedInput.click();
                            return;
                        }
                        const menuItems = querySelectorAllDeep('[role="menuitem"], [role="option"], button, [role="button"]');
                        for (let m = 0; m < menuItems.length; m++) {
                            const mi = menuItems[m];
                            if (!isEnabledControl(mi)) continue;
                            const label = ((mi.innerText || mi.textContent || '') + ' ' + (mi.getAttribute('aria-label') || '')).toLowerCase();
                            if (label.indexOf('upload') !== -1 || label.indexOf('unggah') !== -1 || label.indexOf('image') !== -1 || label.indexOf('photo') !== -1 || label.indexOf('gambar') !== -1) {
                                mi.click();
                                setTimeout(function() {
                                    const menuInput = querySelectorAllDeep('input[type="file"]')[0];
                                    if (menuInput) menuInput.click();
                                }, 250);
                                break;
                            }
                        }
                    }, 350);
                    return true;
                }
                return false;
            }

            function findPromptInput() {
                return findComposerElement();
            }

            function setNativeValue(el, value) {
                return injectGoogleFlowPrompt(value, el);
            }

            function findPromptContainer(el) {
                let node = el ? el.parentElement : null;
                let fallback = el ? el.parentElement : document;
                const vh = window.innerHeight || 800;
                for (let depth = 0; depth < 8 && node && node !== document.body; depth++) {
                    const r = node.getBoundingClientRect();
                    const btns = querySelectorAllDeep('button, [role="button"]', node);
                    if (btns.length > 0 && r.height > 0 && r.height < vh * 0.65) {
                        fallback = node;
                        if (btns.length >= 2) {
                            return node;
                        }
                    }
                    node = node.parentElement;
                }
                return fallback || document;
            }

            function isUtilityControlButton(b) {
                const aria = ((b.getAttribute('aria-label') || '') + ' ' + (b.getAttribute('title') || '') + ' ' + (b.innerText || '')).toLowerCase();
                return aria.indexOf('image') !== -1 ||
                    aria.indexOf('photo') !== -1 ||
                    aria.indexOf('attach') !== -1 ||
                    aria.indexOf('upload') !== -1 ||
                    aria.indexOf('mic') !== -1 ||
                    aria.indexOf('voice') !== -1 ||
                    aria.indexOf('setting') !== -1 ||
                    aria.indexOf('aspect') !== -1 ||
                    aria.indexOf('ratio') !== -1 ||
                    aria.indexOf('close') !== -1 ||
                    aria.indexOf('dismiss') !== -1 ||
                    aria.indexOf('download') !== -1 ||
                    aria.indexOf('9:16') !== -1 ||
                    aria.indexOf('16:9') !== -1 ||
                    aria.indexOf('1:1') !== -1 ||
                    aria.indexOf('video') !== -1 ||
                    aria.indexOf('frame') !== -1 ||
                    aria.indexOf('ingredient') !== -1 ||
                    aria.indexOf('expand') !== -1 ||
                    aria.indexOf('menu') !== -1 ||
                    aria.indexOf('help') !== -1 ||
                    aria.indexOf('add') !== -1 ||
                    aria.indexOf('mode') !== -1 ||
                    aria.indexOf('model') !== -1 ||
                    /\b[1-4]x\b/.test(aria);
            }

            function isEnabledControl(b) {
                return b && isVisibleFlowEl(b) && !b.disabled && b.getAttribute('aria-disabled') !== 'true';
            }

            function activateSubmitButton(btn) {
                if (!btn) return;
                try { btn.focus(); } catch (e) {}
                try { btn.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true })); } catch (e) {}
                try { btn.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true })); } catch (e) {}
                try { btn.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, cancelable: true, pointerId: 1, pointerType: 'touch' })); } catch (e) {}
                try { btn.dispatchEvent(new PointerEvent('pointerup', { bubbles: true, cancelable: true, pointerId: 1, pointerType: 'touch' })); } catch (e) {}
                btn.click();
            }

            function submitPrompt(el) {
                const container = findPromptContainer(el);
                const elRect = el ? el.getBoundingClientRect() : { left: 0, right: window.innerWidth, top: 0, bottom: window.innerHeight };
                const sendSelectors = [
                    'button[aria-label*="Generate" i]',
                    'button[aria-label*="Create" i]',
                    'button[aria-label*="Buat" i]',
                    'button[aria-label*="Send" i]',
                    'button[aria-label*="Submit" i]',
                    'button[aria-label*="Kirim" i]',
                    'button[aria-label*="Run" i]',
                    'button[aria-label*="Arrow" i]',
                    '[role="button"][aria-label*="Generate" i]',
                    '[role="button"][aria-label*="Create" i]',
                    '[role="button"][aria-label*="Send" i]',
                    'button[type="submit"]'
                ];
                let sendBtn = null;
                for (let i = 0; i < sendSelectors.length; i++) {
                    const scopedCandidates = container ? querySelectorAllDeep(sendSelectors[i], container) : [];
                    for (let s = scopedCandidates.length - 1; s >= 0; s--) {
                        if (isEnabledControl(scopedCandidates[s])) {
                            sendBtn = scopedCandidates[s];
                            break;
                        }
                    }
                    if (sendBtn) break;
                    const globalCandidates = querySelectorAllDeep(sendSelectors[i]);
                    for (let g = globalCandidates.length - 1; g >= 0; g--) {
                        if (isEnabledControl(globalCandidates[g])) {
                            sendBtn = globalCandidates[g];
                            break;
                        }
                    }
                    if (sendBtn) break;
                }
                if (!sendBtn && container) {
                    const localBtns = querySelectorAllDeep('button, [role="button"]', container);
                    const enabledNonUtility = [];
                    const enabledButtons = [];
                    let bestScore = -1;
                    for (let j = 0; j < localBtns.length; j++) {
                        const b = localBtns[j];
                        if (!isEnabledControl(b)) continue;
                        enabledButtons.push(b);
                        if (isUtilityControlButton(b)) continue;
                        enabledNonUtility.push(b);
                        const txt = (b.innerText || b.textContent || '').trim().toLowerCase();
                        const hasSvg = b.querySelector('svg') !== null;
                        const br = b.getBoundingClientRect();
                        let score = 0;
                        if (txt === 'generate' || txt === 'create' || txt === 'send' || txt === 'kirim' || txt === 'arrow_forward' || txt === 'arrow_upward') {
                            score += 100;
                        }
                        if (hasSvg) score += 30;
                        if (br.left >= elRect.left + elRect.width * 0.45) score += 25;
                        if (br.bottom >= elRect.bottom - 20) score += 20;
                        if (br.width <= 72 && br.height <= 72) score += 10;
                        if (score >= bestScore) {
                            bestScore = score;
                            sendBtn = b;
                        }
                    }
                    if (!sendBtn && enabledNonUtility.length > 0) {
                        sendBtn = enabledNonUtility[enabledNonUtility.length - 1];
                    } else if (!sendBtn && enabledButtons.length > 0) {
                        sendBtn = enabledButtons[enabledButtons.length - 1];
                    }
                }
                if (!sendBtn) {
                    const allButtons = querySelectorAllDeep('button, [role="button"]');
                    for (let i = allButtons.length - 1; i >= 0; i--) {
                        const b = allButtons[i];
                        const txt = (b.innerText || b.textContent || '').trim().toLowerCase();
                        const isFlowAction = txt === 'generate' || txt === 'create' || txt === 'send' || txt === 'kirim' || txt === 'arrow_forward' || txt === 'arrow_upward';
                        if (isFlowAction && isEnabledControl(b)) {
                            sendBtn = b;
                            break;
                        }
                    }
                }
                if (sendBtn) {
                    activateSubmitButton(sendBtn);
                } else if (el) {
                    el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
                }
            }

            function isRenderIndicatorActive() {
                const spinners = querySelectorAllDeep('[role="progressbar"], [aria-busy="true"], [aria-label*="Generating" i], [aria-label*="Creating" i], [aria-label*="Loading" i], svg[class*="animate-spin" i]');
                for (let i = 0; i < spinners.length; i++) {
                    if (isVisibleFlowEl(spinners[i])) return true;
                }
                return false;
            }

            function stopVideoMonitors() {
                if (window.__karyaflowPollTimer) {
                    clearInterval(window.__karyaflowPollTimer);
                    window.__karyaflowPollTimer = null;
                }
                if (window.__karyaflowFlowObserver) {
                    try { window.__karyaflowFlowObserver.disconnect(); } catch (e) {}
                    window.__karyaflowFlowObserver = null;
                }
            }

            function sendHttpsVideoToAndroid(videoUrl) {
                if (window.AndroidBridge && window.AndroidBridge.onVideoGenerated) {
                    window.AndroidBridge.onVideoGenerated(cfg.sceneIndex, videoUrl);
                } else if (window.AndroidVideoBridge && window.AndroidVideoBridge.onVideoReady) {
                    window.AndroidVideoBridge.onVideoReady(cfg.sceneIndex, cfg.token, videoUrl);
                }
            }

            function sendFlowBase64ToAndroid(base64DataUrl) {
                const zeroIdx = Math.max(0, (cfg.sceneIndex || 1) - 1);
                if (window.AndroidBridge && window.AndroidBridge.saveFlowVideoFromBase64) {
                    window.AndroidBridge.saveFlowVideoFromBase64(zeroIdx, base64DataUrl);
                } else if (window.AndroidBridge && window.AndroidBridge.onVideoBlobGenerated) {
                    window.AndroidBridge.onVideoBlobGenerated(cfg.sceneIndex, base64DataUrl);
                } else if (window.AndroidVideoBridge && window.AndroidVideoBridge.onVideoReady) {
                    window.AndroidVideoBridge.onVideoReady(cfg.sceneIndex, cfg.token, base64DataUrl);
                }
            }

            function sendBlobDataToAndroid(base64DataUrl) {
                if (isFlowPage()) {
                    sendFlowBase64ToAndroid(base64DataUrl);
                    return;
                }
                if (window.AndroidBridge && window.AndroidBridge.onVideoBlobGenerated) {
                    window.AndroidBridge.onVideoBlobGenerated(cfg.sceneIndex, base64DataUrl);
                } else if (window.AndroidVideoBridge && window.AndroidVideoBridge.onVideoReady) {
                    window.AndroidVideoBridge.onVideoReady(cfg.sceneIndex, cfg.token, base64DataUrl);
                }
            }

            function notifyVideoCompleted(src, videoEl) {
                if (!src || reportedUrls.has(src) || !isTokenStillActive()) return;
                reportedUrls.add(src);
                knownVideoSrcs.add(src);
                stopVideoMonitors();
                const zeroIdx = Math.max(0, (cfg.sceneIndex || 1) - 1);
                if (isFlowPage() && (src.startsWith('https://') || src.startsWith('http://'))) {
                    if (window.AndroidBridge && window.AndroidBridge.onFlowVideoUrlDetected) {
                        window.AndroidBridge.onFlowVideoUrlDetected(zeroIdx, src);
                    } else {
                        sendHttpsVideoToAndroid(src);
                    }
                    return;
                }
                if (src.startsWith('blob:')) {
                    fetch(src)
                        .then(function(resp) {
                            if (!resp.ok) throw new Error('HTTP ' + resp.status);
                            return resp.blob();
                        })
                        .then(function(blob) {
                            if (!isTokenStillActive()) return;
                            if (!blob || blob.size <= 10000) {
                                throw new Error('Blob video terlalu kecil');
                            }
                            const reader = new FileReader();
                            reader.onloadend = function() {
                                if (isTokenStillActive() && typeof reader.result === 'string') {
                                    sendBlobDataToAndroid(reader.result);
                                }
                            };
                            reader.readAsDataURL(blob);
                        })
                        .catch(function() {
                            if (!isTokenStillActive()) return;
                            if (isFlowPage() && tryClickFlowDownloadButton(videoEl)) {
                                return;
                            }
                            if (src.startsWith('http')) {
                                sendHttpsVideoToAndroid(src);
                            } else if (window.AndroidVideoBridge && window.AndroidVideoBridge.onScenePromptError) {
                                window.AndroidVideoBridge.onScenePromptError(cfg.sceneIndex, cfg.token, 'Gagal membaca blob video hasil render.');
                            }
                        });
                } else {
                    sendHttpsVideoToAndroid(src);
                }
            }

            function isSupportedVideoMediaUrl(src) {
                if (!src) return false;
                if (src.startsWith('blob:')) return true;
                if (!src.startsWith('https://') && !src.startsWith('http://')) return false;
                const lower = src.toLowerCase();
                if (/\.(png|jpg|jpeg|webp|gif|svg)(\?|$)/.test(lower)) return false;
                if (isFlowPage()) return true;
                return lower.indexOf('.mp4') !== -1 ||
                    lower.indexOf('video') !== -1 ||
                    lower.indexOf('media') !== -1 ||
                    lower.indexOf('storage.googleapis.com') !== -1 ||
                    lower.indexOf('googleusercontent.com') !== -1;
            }

            function startPollingForSceneVideo(submittedAt) {
                let delivered = false;
                let sawRendering = false;

                function checkForCompletedVideo() {
                    if (!isTokenStillActive() || delivered) {
                        stopVideoMonitors();
                        return;
                    }
                    if (checkFlowQuotaExhaustion()) {
                        stopVideoMonitors();
                        return;
                    }
                    const elapsed = Date.now() - submittedAt;
                    const renderingNow = isRenderIndicatorActive();
                    if (renderingNow) {
                        sawRendering = true;
                    }
                    if (elapsed < 3500) {
                        return;
                    }
                    const videos = querySelectorAllDeep('video');
                    const hasNewCount = videos.length > initialVideoCount;
                    for (let i = videos.length - 1; i >= 0; i--) {
                        const v = videos[i];
                        const src = extractVideoSrc(v);
                        const isNewSrc = src && !initialVideoSrcs.has(src) && !reportedUrls.has(src);
                        const isValidUrl = isSupportedVideoMediaUrl(src);
                        const isReadyMedia = isFlowPage()
                            ? (v.readyState >= 2 || (typeof v.duration === 'number' && !isNaN(v.duration) && v.duration > 1))
                            : (v.readyState >= 1 || v.videoWidth > 0);
                        const renderSettled = !renderingNow || (v.readyState >= 2 && (v.videoWidth > 0 || (typeof v.duration === 'number' && v.duration > 1)) && elapsed >= 8000);
                        if ((hasNewCount || isNewSrc) && isValidUrl && isNewSrc && isReadyMedia && (renderSettled || (sawRendering && !renderingNow))) {
                            delivered = true;
                            notifyVideoCompleted(src, v);
                            return;
                        }
                    }

                    if (isFlowPage()) {
                        const dlLinks = querySelectorAllDeep('a[download], a[href*="storage.googleapis.com"], a[href*="googleusercontent.com"]');
                        for (let d = dlLinks.length - 1; d >= 0; d--) {
                            const href = extractDownloadHref(dlLinks[d]);
                            if (href && !initialDownloadSrcs.has(href) && !reportedUrls.has(href) && isSupportedVideoMediaUrl(href) && !renderingNow) {
                                delivered = true;
                                notifyVideoCompleted(href, null);
                                return;
                            }
                        }
                    }
                }

                if (isFlowPage() && typeof MutationObserver !== 'undefined' && document.body) {
                    try {
                        window.__karyaflowFlowObserver = new MutationObserver(function() {
                            checkForCompletedVideo();
                        });
                        window.__karyaflowFlowObserver.observe(document.body, {
                            childList: true,
                            subtree: true,
                            attributes: true,
                            attributeFilter: ['src', 'href']
                        });
                    } catch (e) {}
                }

                window.__karyaflowPollTimer = setInterval(checkForCompletedVideo, 2500);
            }

            let uploadTriggered = false;
            let uploadReady = !cfg.needsUpload;
            let inputAttempts = 0;
            let promptFillInFlight = false;
            let flowModeDelayTicks = 0;

            function stopPrepareTimer() {
                if (window.__karyaflowPrepareTimer) {
                    clearInterval(window.__karyaflowPrepareTimer);
                    window.__karyaflowPrepareTimer = null;
                }
            }

            function runPrepareAndSubmitTick() {
                if (!isTokenStillActive() || submittedTokens.has(cfg.token)) {
                    stopPrepareTimer();
                    return;
                }

                if (checkFlowQuotaExhaustion() || dismissFlowPopups()) {
                    return;
                }

                const input = findPromptInput();
                if (!input) {
                    if (isFlowPage()) {
                        clickFlowNewProjectIfNeeded();
                    }
                    inputAttempts += 1;
                    if (inputAttempts >= 18) {
                        stopPrepareTimer();
                        if (window.AndroidVideoBridge && window.AndroidVideoBridge.onScenePromptError) {
                            window.AndroidVideoBridge.onScenePromptError(cfg.sceneIndex, cfg.token, 'Kolom prompt ' + (cfg.engineName || 'AI') + ' tidak ditemukan.');
                        }
                    }
                    return;
                }

                if (isFlowPage() && flowModeDelayTicks < 2) {
                    const changedMode = ensureFlowVideoModeAndAspectRatio(!!cfg.needsUpload);
                    flowModeDelayTicks += 1;
                    if (changedMode) {
                        return;
                    }
                }

                if (cfg.needsUpload && !uploadTriggered) {
                    uploadTriggered = true;
                    const didTrigger = triggerNativeFileChooserForScene(cfg.sceneIndex);
                    setTimeout(function() {
                        if (!isTokenStillActive()) return;
                        uploadReady = true;
                        runPrepareAndSubmitTick();
                    }, didTrigger ? 2000 : 800);
                    return;
                }

                if (!uploadReady) {
                    return;
                }

                if (promptFillInFlight || submittedTokens.has(cfg.token) || !isComposerEmpty(input)) {
                    return;
                }

                promptFillInFlight = true;
                setNativeValue(input, cfg.promptBody);
                setTimeout(function() {
                    if (!isTokenStillActive() || submittedTokens.has(cfg.token)) {
                        promptFillInFlight = false;
                        return;
                    }
                    const activeAfterFill = getDeepActiveElement();
                    const verifiedLen = Math.max(
                        readComposerCleanText(input).length,
                        readComposerCleanText(activeAfterFill).length
                    );
                    if (verifiedLen <= 5) {
                        setNativeValue(input, cfg.promptBody);
                        setTimeout(function() {
                            if (!isTokenStillActive() || submittedTokens.has(cfg.token)) {
                                promptFillInFlight = false;
                                return;
                            }
                            const retryLen = Math.max(
                                readComposerCleanText(input).length,
                                readComposerCleanText(getDeepActiveElement()).length
                            );
                            if (retryLen <= 5) {
                                promptFillInFlight = false;
                                return;
                            }
                            submittedTokens.add(cfg.token);
                            stopPrepareTimer();
                            snapshotExistingVideos();
                            const submittedAt = Date.now();
                            submitPrompt(input);
                            startPollingForSceneVideo(submittedAt);
                        }, 1000);
                        return;
                    }
                    submittedTokens.add(cfg.token);
                    stopPrepareTimer();
                    snapshotExistingVideos();
                    const submittedAt = Date.now();
                    submitPrompt(input);
                    startPollingForSceneVideo(submittedAt);
                }, 1000);
            }

            runPrepareAndSubmitTick();
            window.__karyaflowPrepareTimer = setInterval(runPrepareAndSubmitTick, 2000);
        })();
    """.trimIndent()
}

private fun buildPasteSingleSceneJs(
    scene: ScenePrompt,
    refPrefix: String,
    aspectRatio: AspectRatioOption,
    storyGenre: StoryGenre,
    contentGoal: ContentGoal,
    audienceTarget: AudienceTarget = AudienceTarget.INDONESIA,
    episodeNumber: Int = 1,
    engine: VideoRenderEngine = VideoRenderEngine.META_AI
): String {
    val fullPrompt = buildFinalMetaAiPrompt(
        scene = scene,
        refPrefix = refPrefix,
        aspectRatio = aspectRatio,
        storyGenre = storyGenre,
        contentGoal = contentGoal,
        audienceTarget = audienceTarget,
        episodeNumber = episodeNumber,
        engine = engine
    )
    val payload = JSONObject().apply {
        put("sceneIndex", scene.sceneIndex)
        put("prompt", fullPrompt)
    }.toString()
        .replace("\u2028", "\\u2028")
        .replace("\u2029", "\\u2029")
    val flowHelpersJs = buildFlowDomHelpersJs(aspectRatio.code)

    return """
        (function() {
            const data = $payload;
            window.__karyaflowSceneIdx = data.sceneIndex;
            if (window.AndroidVideoBridge && window.AndroidVideoBridge.onPrepareSceneUpload) {
                window.AndroidVideoBridge.onPrepareSceneUpload(data.sceneIndex);
            }
            $flowHelpersJs
            const input = findComposerElement();
            if (!input) return false;
            injectGoogleFlowPrompt(data.prompt, input);
            input.focus();
            return true;
        })();
    """.trimIndent()
}

private fun buildPasteFlowImageSheetJs(promptText: String): String {
    val payload = JSONObject().apply {
        put("prompt", promptText)
    }.toString()
        .replace("\u2028", "\\u2028")
        .replace("\u2029", "\\u2029")
    val flowHelpersJs = buildFlowDomHelpersJs("16:9")

    return """
        (function() {
            const cfg = $payload;
            $flowHelpersJs
            if (window.__karyaflowFlowPrepTimer) {
                clearInterval(window.__karyaflowFlowPrepTimer);
                window.__karyaflowFlowPrepTimer = null;
            }
            if (window.__karyaflowSheetPrepTimer) {
                clearInterval(window.__karyaflowSheetPrepTimer);
                window.__karyaflowSheetPrepTimer = null;
            }

            function selectImageModeIfVisible() {
                const controls = querySelectorAllDeep('button, [role="tab"], [role="button"], [role="menuitem"], [role="option"]');
                let imageBtn = null;
                for (let i = 0; i < controls.length; i++) {
                    const c = controls[i];
                    if (!isVisibleFlowEl(c) || c.disabled) continue;
                    const txt = (c.innerText || c.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    const aria = (c.getAttribute('aria-label') || '').toLowerCase();
                    if (txt.indexOf('generate') !== -1 || txt.indexOf('download') !== -1 || txt.indexOf('upload') !== -1) continue;
                    if (txt === 'image' || txt === 'images' || txt === 'gambar' || txt === 'text to image' || txt === 'create image' || aria === 'image' || aria === 'images' || aria === 'image mode') {
                        imageBtn = c;
                        break;
                    }
                }
                if (imageBtn && !isElSelected(imageBtn)) {
                    imageBtn.click();
                    return true;
                }
                return false;
            }

            let attempts = 0;
            function step() {
                attempts += 1;
                if (!isFlowPage() || attempts > 16) {
                    if (window.__karyaflowSheetPrepTimer) {
                        clearInterval(window.__karyaflowSheetPrepTimer);
                        window.__karyaflowSheetPrepTimer = null;
                    }
                    return;
                }
                if (dismissFlowPopups()) return;
                const input = findComposerElement();
                if (!input) {
                    clickFlowNewProjectIfNeeded();
                    return;
                }
                if (selectImageModeIfVisible()) {
                    return;
                }
                injectGoogleFlowPrompt(cfg.prompt, input);
                input.focus();
                if (window.__karyaflowSheetPrepTimer) {
                    clearInterval(window.__karyaflowSheetPrepTimer);
                    window.__karyaflowSheetPrepTimer = null;
                }
            }

            step();
            if (isFlowPage()) {
                window.__karyaflowSheetPrepTimer = setInterval(step, 900);
            }
        })();
    """.trimIndent()
}

private fun buildGoogleFlowVideoInterceptorJs(
    defaultZeroBasedSceneIndex: Int = 0,
    aspectCode: String = "9:16"
): String {
    val safeZeroIdx = defaultZeroBasedSceneIndex.coerceAtLeast(0)
    val flowHelpersJs = buildFlowDomHelpersJs(aspectCode)
    return """
        (function() {
            $flowHelpersJs
            if (!isFlowPage()) return;

            const knownVideoSrcs = window.__karyaflowKnownVideoSrcs || new Set();
            window.__karyaflowKnownVideoSrcs = knownVideoSrcs;

            function readVideoSrc(v) {
                if (!v) return '';
                let src = v.currentSrc || v.src || '';
                if (!src) {
                    const sourceEl = v.querySelector('source');
                    if (sourceEl) src = sourceEl.src || '';
                }
                return (src || '').trim();
            }

            window.__karyaflowSnapshotFlowVideos = function() {
                const vids = querySelectorAllDeep('video');
                for (let i = 0; i < vids.length; i++) {
                    const s = readVideoSrc(vids[i]);
                    if (s) knownVideoSrcs.add(s);
                }
            };
            window.__karyaflowSnapshotFlowVideos();

            if (window.__karyaflowFlowVideoInterceptorTimer) {
                clearInterval(window.__karyaflowFlowVideoInterceptorTimer);
                window.__karyaflowFlowVideoInterceptorTimer = null;
            }

            window.__karyaflowFlowVideoInterceptorTimer = setInterval(function() {
                if (!isFlowPage()) {
                    clearInterval(window.__karyaflowFlowVideoInterceptorTimer);
                    window.__karyaflowFlowVideoInterceptorTimer = null;
                    return;
                }
                if (window.__karyaflowActiveSlot && window.__karyaflowPollTimer) {
                    return;
                }
                const videos = querySelectorAllDeep('video');
                for (let i = videos.length - 1; i >= 0; i--) {
                    const v = videos[i];
                    const src = readVideoSrc(v);
                    if (!src || knownVideoSrcs.has(src)) continue;
                    const isMediaUrl = src.startsWith('https://') || src.startsWith('http://') || src.startsWith('blob:');
                    const isReady = v.readyState >= 2 || (typeof v.duration === 'number' && !isNaN(v.duration) && v.duration > 1);
                    if (!isMediaUrl || !isReady) continue;

                    knownVideoSrcs.add(src);
                    const currentSceneIndex = Math.max(0, (window.__karyaflowActiveSlot || window.__karyaflowSceneIdx || ($safeZeroIdx + 1)) - 1);
                    if (src.startsWith('https://') || src.startsWith('http://')) {
                        if (window.AndroidBridge && window.AndroidBridge.onFlowVideoUrlDetected) {
                            window.AndroidBridge.onFlowVideoUrlDetected(currentSceneIndex, src);
                        } else if (window.AndroidBridge && window.AndroidBridge.onVideoGenerated) {
                            window.AndroidBridge.onVideoGenerated(currentSceneIndex + 1, src);
                        }
                        break;
                    }
                    fetch(src)
                        .then(function(res) {
                            if (!res.ok) throw new Error('HTTP ' + res.status);
                            return res.blob();
                        })
                        .then(function(blob) {
                            if (!blob || blob.size <= 10000) {
                                throw new Error('Blob terlalu kecil');
                            }
                            const reader = new FileReader();
                            reader.onloadend = function() {
                                if (typeof reader.result === 'string' && window.AndroidBridge && window.AndroidBridge.saveFlowVideoFromBase64) {
                                    window.AndroidBridge.saveFlowVideoFromBase64(currentSceneIndex, reader.result);
                                }
                            };
                            reader.readAsDataURL(blob);
                        })
                        .catch(function() {
                            tryClickFlowDownloadButton(v);
                        });
                    break;
                }
            }, 2500);
        })();
    """.trimIndent()
}

private fun buildManualCaptureFlowVideoJs(zeroBasedSceneIndex: Int): String {
    val safeZeroIdx = zeroBasedSceneIndex.coerceAtLeast(0)
    val flowHelpersJs = buildFlowDomHelpersJs("9:16")
    return """
        (function() {
            $flowHelpersJs
            function readVideoSrc(v) {
                if (!v) return '';
                let src = v.currentSrc || v.src || '';
                if (!src) {
                    const sourceEl = v.querySelector('source');
                    if (sourceEl) src = sourceEl.src || '';
                }
                return (src || '').trim();
            }
            const videos = querySelectorAllDeep('video');
            let targetSrc = '';
            let targetVideoEl = null;
            for (let i = videos.length - 1; i >= 0; i--) {
                const v = videos[i];
                const src = readVideoSrc(v);
                if (!src) continue;
                const isMediaUrl = src.startsWith('https://') || src.startsWith('http://') || src.startsWith('blob:');
                if (!isMediaUrl) continue;
                if (v.readyState >= 2 || (typeof v.duration === 'number' && !isNaN(v.duration) && v.duration > 1)) {
                    targetSrc = src;
                    targetVideoEl = v;
                    break;
                }
                if (!targetSrc) {
                    targetSrc = src;
                    targetVideoEl = v;
                }
            }
            if (!targetSrc) return 'NO_VIDEO';
            window.__karyaflowKnownVideoSrcs = window.__karyaflowKnownVideoSrcs || new Set();
            window.__karyaflowKnownVideoSrcs.add(targetSrc);
            if (targetSrc.startsWith('https://') || targetSrc.startsWith('http://')) {
                if (window.AndroidBridge && window.AndroidBridge.onFlowVideoUrlDetected) {
                    window.AndroidBridge.onFlowVideoUrlDetected($safeZeroIdx, targetSrc);
                } else if (window.AndroidBridge && window.AndroidBridge.onVideoGenerated) {
                    window.AndroidBridge.onVideoGenerated($safeZeroIdx + 1, targetSrc);
                }
                return 'CAPTURING';
            }
            fetch(targetSrc)
                .then(function(res) {
                    if (!res.ok) throw new Error('HTTP ' + res.status);
                    return res.blob();
                })
                .then(function(blob) {
                    if (!blob || blob.size <= 10000) {
                        throw new Error('Blob terlalu kecil');
                    }
                    const reader = new FileReader();
                    reader.onloadend = function() {
                        if (typeof reader.result === 'string' && window.AndroidBridge && window.AndroidBridge.saveFlowVideoFromBase64) {
                            window.AndroidBridge.saveFlowVideoFromBase64($safeZeroIdx, reader.result);
                        }
                    };
                    reader.readAsDataURL(blob);
                })
                .catch(function() {
                    tryClickFlowDownloadButton(targetVideoEl);
                });
            return 'CAPTURING';
        })();
    """.trimIndent()
}

private fun buildFlowDomHelpersJs(aspectCode: String = "9:16"): String {
    val safeAspect = aspectCode.ifBlank { "9:16" }
    return """
        const __targetAspect = '$safeAspect'.toLowerCase();

        function isFlowPage() {
            const href = (window.location.href || '').toLowerCase();
            return href.indexOf('labs.google') !== -1;
        }

        function tryClickFlowDownloadButton(videoEl) {
            const now = Date.now();
            if (window.__karyaflowLastDlClickAt && (now - window.__karyaflowLastDlClickAt) < 2500) {
                return false;
            }
            function isDownloadCandidate(el) {
                if (!el) return false;
                if (el.disabled || (el.getAttribute && el.getAttribute('aria-disabled') === 'true')) return false;
                const style = window.getComputedStyle(el);
                if (!style || style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') return false;
                const r = el.getBoundingClientRect();
                if (r.width <= 0 || r.height <= 0) return false;
                const aria = ((el.getAttribute && (el.getAttribute('aria-label') || '')) + ' ' +
                    (el.getAttribute && (el.getAttribute('title') || '')) + ' ' +
                    (el.innerText || el.textContent || '')).replace(/\s+/g, ' ').trim().toLowerCase();
                if (aria.indexOf('download app') !== -1 || aria.indexOf('unduh aplikasi') !== -1) return false;
                if (el.tagName === 'A' && el.hasAttribute('download')) return true;
                return aria.indexOf('download') !== -1 ||
                    aria.indexOf('unduh') !== -1 ||
                    aria.indexOf('file_download') !== -1 ||
                    aria.indexOf('arrow_downward') !== -1 ||
                    aria.indexOf('save video') !== -1 ||
                    aria.indexOf('simpan video') !== -1;
            }
            if (videoEl) {
                let container = videoEl.parentElement;
                for (let depth = 0; depth < 6 && container && container !== document.body; depth++) {
                    const localBtns = querySelectorAllDeep('button, a, [role="button"]', container);
                    for (let i = localBtns.length - 1; i >= 0; i--) {
                        if (isDownloadCandidate(localBtns[i])) {
                            window.__karyaflowLastDlClickAt = now;
                            localBtns[i].click();
                            return true;
                        }
                    }
                    container = container.parentElement;
                }
            }
            const globalBtns = querySelectorAllDeep('a[download], button, [role="button"], a');
            for (let g = globalBtns.length - 1; g >= 0; g--) {
                if (isDownloadCandidate(globalBtns[g])) {
                    window.__karyaflowLastDlClickAt = now;
                    globalBtns[g].click();
                    return true;
                }
            }
            return false;
        }

        function querySelectorAllDeep(selector, root) {
            const results = [];
            const seen = new Set();
            function scan(scope) {
                if (!scope || !scope.querySelectorAll) return;
                try {
                    const matched = scope.querySelectorAll(selector);
                    for (let i = 0; i < matched.length; i++) {
                        if (!seen.has(matched[i])) {
                            seen.add(matched[i]);
                            results.push(matched[i]);
                        }
                    }
                } catch (e) {}
                const all = scope.querySelectorAll('*');
                for (let j = 0; j < all.length; j++) {
                    if (all[j].shadowRoot) {
                        scan(all[j].shadowRoot);
                    }
                }
            }
            scan(root || document);
            return results;
        }

        function getDeepActiveElement() {
            let active = document.activeElement;
            while (active && active.shadowRoot && active.shadowRoot.activeElement) {
                active = active.shadowRoot.activeElement;
            }
            return active;
        }

        function isVisibleFlowEl(el) {
            if (!el) return false;
            const style = window.getComputedStyle(el);
            if (!style || style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') {
                return false;
            }
            const rect = el.getBoundingClientRect();
            if (rect.width <= 0 || rect.height <= 0) return false;
            if (el.offsetParent === null && style.position !== 'fixed' && style.position !== 'sticky') {
                let parent = el.parentElement;
                let hasPinnedParent = false;
                while (parent && parent !== document.body) {
                    const ps = window.getComputedStyle(parent);
                    if (ps && (ps.position === 'fixed' || ps.position === 'sticky')) {
                        hasPinnedParent = true;
                        break;
                    }
                    parent = parent.parentElement;
                }
                if (!hasPinnedParent) return false;
            }
            return true;
        }

        function isUsableComposer(el) {
            if (!el) return false;
            if (el.id && el.id.toLowerCase().indexOf('recaptcha') !== -1) return false;
            if (el.name === 'g-recaptcha-response') return false;
            if (el.disabled || el.readOnly) return false;
            if (el.getAttribute && el.getAttribute('contenteditable') === 'false') return false;
            return isVisibleFlowEl(el);
        }

        function findComposerElement() {
            const selectors = isFlowPage() ? [
                '[placeholder*="Apa yang ingin" i]',
                '[aria-label*="Apa yang ingin" i]',
                '[data-placeholder*="Apa yang ingin" i]',
                '[placeholder*="Describe" i]',
                '[aria-label*="Describe" i]',
                '[data-placeholder*="Describe" i]',
                '[contenteditable="true"][role="textbox"]',
                '[role="textbox"][contenteditable="true"]',
                'div[contenteditable="true"]',
                '[contenteditable="true"]',
                '[role="textbox"]',
                'textarea:not([id*="recaptcha" i]):not([name="g-recaptcha-response"])'
            ] : [
                'textarea:not([id*="recaptcha" i]):not([name="g-recaptcha-response"])',
                '[contenteditable="true"][role="textbox"]',
                '[contenteditable="true"]',
                '[role="textbox"]',
                '[placeholder*="Apa yang ingin" i]',
                '[placeholder*="Describe" i]',
                '[placeholder*="Type" i]',
                '[placeholder*="prompt" i]',
                '[aria-label*="prompt" i]',
                '[aria-label*="Describe" i]',
                '[aria-label*="Type" i]',
                '[aria-label*="Meta AI" i]',
                'input[type="text"]'
            ];
            const candidates = [];
            for (let i = 0; i < selectors.length; i++) {
                const list = querySelectorAllDeep(selectors[i]);
                for (let j = 0; j < list.length; j++) {
                    const el = list[j];
                    if (isUsableComposer(el) && candidates.indexOf(el) === -1) {
                        candidates.push(el);
                    }
                }
            }
            if (!candidates.length && isFlowPage()) {
                const allNodes = querySelectorAllDeep('*');
                for (let n = 0; n < allNodes.length; n++) {
                    const node = allNodes[n];
                    if (!isVisibleFlowEl(node)) continue;
                    const txt = ((node.innerText || node.textContent || '') + ' ' +
                        (node.getAttribute ? (node.getAttribute('placeholder') || '') + ' ' + (node.getAttribute('aria-label') || '') : '')).toLowerCase();
                    if (txt.indexOf('apa yang ingin anda buat') !== -1 || txt.indexOf('describe what you want') !== -1) {
                        const nearby = querySelectorAllDeep('[contenteditable="true"], [role="textbox"], textarea', node.parentElement || node);
                        for (let m = 0; m < nearby.length; m++) {
                            if (isUsableComposer(nearby[m]) && candidates.indexOf(nearby[m]) === -1) {
                                candidates.push(nearby[m]);
                            }
                        }
                    }
                }
            }
            if (!candidates.length) return null;
            const vh = window.innerHeight || 800;
            let best = candidates[0];
            for (let k = 0; k < candidates.length; k++) {
                const cand = candidates[k];
                const r = cand.getBoundingClientRect();
                const hintText = ((cand.innerText || cand.textContent || '') + ' ' +
                    (cand.getAttribute('placeholder') || '') + ' ' +
                    (cand.getAttribute('aria-label') || '') + ' ' +
                    (cand.getAttribute('data-placeholder') || '') + ' ' +
                    (cand.parentElement ? (cand.parentElement.innerText || '') : '')).toLowerCase();
                if (hintText.indexOf('apa yang ingin') !== -1 || hintText.indexOf('describe') !== -1) {
                    return cand;
                }
                if (r.top >= vh * 0.25) {
                    best = cand;
                }
            }
            return best;
        }

        function readComposerCleanText(el) {
            if (!el) return '';
            if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') {
                return (el.value || '').trim();
            }
            const txt = (el.innerText || el.textContent || '').replace(/[\u200B\uFEFF]/g, '').trim();
            const lower = txt.toLowerCase();
            if (!txt || lower === 'apa yang ingin anda buat?' || lower === 'describe your video...' || lower === 'describe what you want to create') {
                return '';
            }
            return txt;
        }

        function injectGoogleFlowPrompt(promptText, targetEl) {
            const el = targetEl || findComposerElement();
            if (!el) return false;

            try { el.scrollIntoView({ behavior: 'instant', block: 'center' }); } catch (e) { try { el.scrollIntoView(); } catch (e2) {} }
            try { el.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, cancelable: true, pointerId: 1, pointerType: 'touch' })); } catch (e) {}
            try { el.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true })); } catch (e) {}
            try { el.click(); } catch (e) {}
            try { el.focus(); } catch (e) {}

            let activeTarget = getDeepActiveElement();
            if (!activeTarget || activeTarget === document.body || activeTarget === document.documentElement) {
                activeTarget = el;
            }
            if (activeTarget !== el && !el.contains(activeTarget) && !(el.shadowRoot && el.shadowRoot.contains(activeTarget))) {
                activeTarget = el;
                try { activeTarget.focus(); } catch (e) {}
            }

            if (activeTarget.tagName === 'TEXTAREA' || activeTarget.tagName === 'INPUT') {
                const proto = activeTarget.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                const setter = Object.getOwnPropertyDescriptor(proto, 'value').set;
                activeTarget.focus();
                setter.call(activeTarget, promptText);
                try {
                    activeTarget.dispatchEvent(new InputEvent('beforeinput', { inputType: 'insertText', data: promptText, bubbles: true, cancelable: true }));
                } catch (e) {}
                activeTarget.dispatchEvent(new InputEvent('input', { inputType: 'insertText', data: promptText, bubbles: true }));
                activeTarget.dispatchEvent(new Event('change', { bubbles: true }));
                return true;
            }

            try {
                const selection = window.getSelection();
                const range = document.createRange();
                range.selectNodeContents(activeTarget);
                selection.removeAllRanges();
                selection.addRange(range);
            } catch (e) {}

            try { document.execCommand('selectAll', false, null); } catch (e) {}
            try {
                if (!isComposerEmpty(activeTarget)) {
                    document.execCommand('delete', false, null);
                }
            } catch (e) {}
            try { document.execCommand('insertText', false, promptText); } catch (e) {}

            try {
                activeTarget.dispatchEvent(new InputEvent('beforeinput', {
                    inputType: 'insertText',
                    data: promptText,
                    bubbles: true,
                    cancelable: true
                }));
            } catch (e) {}
            try {
                activeTarget.dispatchEvent(new InputEvent('input', {
                    inputType: 'insertText',
                    data: promptText,
                    bubbles: true
                }));
            } catch (e) {
                activeTarget.dispatchEvent(new Event('input', { bubbles: true }));
            }

            if (readComposerCleanText(activeTarget).length === 0 && readComposerCleanText(el).length === 0) {
                try { document.execCommand('paste'); } catch (e) {}
            }

            if (readComposerCleanText(activeTarget).length === 0 && readComposerCleanText(el).length === 0) {
                try {
                    if (typeof DataTransfer !== 'undefined' && typeof ClipboardEvent !== 'undefined') {
                        const dt = new DataTransfer();
                        dt.setData('text/plain', promptText);
                        const pasteEvent = new ClipboardEvent('paste', {
                            clipboardData: dt,
                            bubbles: true,
                            cancelable: true
                        });
                        activeTarget.dispatchEvent(pasteEvent);
                    }
                } catch (e) {}
            }

            if (readComposerCleanText(activeTarget).length === 0 && readComposerCleanText(el).length === 0) {
                try {
                    activeTarget.textContent = promptText;
                    activeTarget.dispatchEvent(new InputEvent('input', {
                        inputType: 'insertText',
                        data: promptText,
                        bubbles: true
                    }));
                } catch (e) {
                    activeTarget.dispatchEvent(new Event('input', { bubbles: true }));
                }
            }

            activeTarget.dispatchEvent(new Event('change', { bubbles: true }));
            try { activeTarget.dispatchEvent(new KeyboardEvent('keyup', { key: ' ', bubbles: true })); } catch (e) {}
            return true;
        }

        function fillRichComposerText(el, value) {
            return injectGoogleFlowPrompt(value, el);
        }

        function checkFlowQuotaExhaustion() {
            if (!isFlowPage() || window.__karyaflowQuotaNotified) return false;
            const bodyText = (document.body && document.body.innerText ? document.body.innerText : '').toLowerCase();
            const quotaPhrases = ['out of credits', 'daily limit', 'quota exceeded', 'insufficient credits', 'kredit habis', 'limit harian', 'credits exhausted'];
            for (let i = 0; i < quotaPhrases.length; i++) {
                if (bodyText.indexOf(quotaPhrases[i]) !== -1) {
                    window.__karyaflowQuotaNotified = true;
                    if (window.AndroidVideoBridge && window.AndroidVideoBridge.onFlowQuotaExhausted) {
                        window.AndroidVideoBridge.onFlowQuotaExhausted();
                    }
                    return true;
                }
            }
            return false;
        }

        function isComposerEmpty(el) {
            if (!el) return true;
            return readComposerCleanText(el).length === 0;
        }

        function normalizeLabel(el) {
            if (!el) return '';
            const raw = (el.innerText || el.textContent || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' + (el.getAttribute('title') || '');
            return raw.replace(/\s+/g, ' ').trim().toLowerCase();
        }

        function isProtectedButton(txt) {
            return txt.indexOf('new project') !== -1 ||
                txt.indexOf('project baru') !== -1 ||
                txt.indexOf('generate') !== -1 ||
                txt.indexOf('create') !== -1 ||
                txt.indexOf('9:16') !== -1 ||
                txt.indexOf('16:9') !== -1;
        }

        function dismissFlowPopups() {
            const now = Date.now();
            if (window.__karyaflowLastPopupDismissAt && (now - window.__karyaflowLastPopupDismissAt) < 700) {
                return false;
            }
            const dialogSelectors = [
                '[role="dialog"]',
                '[aria-modal="true"]',
                '[class*="modal" i]',
                '[class*="dialog" i]',
                '[class*="popup" i]',
                '[class*="banner" i]',
                '[class*="announcement" i]'
            ];
            const containers = [];
            for (let i = 0; i < dialogSelectors.length; i++) {
                const found = querySelectorAllDeep(dialogSelectors[i]);
                for (let j = 0; j < found.length; j++) {
                    if (isVisibleFlowEl(found[j])) containers.push(found[j]);
                }
            }

            const closeExact = ['x', '×', '✕', 'close', 'got it', 'dismiss', 'tutup', 'mengerti', 'skip', 'no thanks', 'maybe later', 'ok'];
            for (let c = 0; c < containers.length; c++) {
                const box = containers[c];
                const boxRect = box.getBoundingClientRect();
                if (boxRect.width < 120 || boxRect.height < 60) continue;
                const btns = querySelectorAllDeep('button, [role="button"], a', box);
                for (let b = 0; b < btns.length; b++) {
                    const btn = btns[b];
                    if (!isVisibleFlowEl(btn) || btn.disabled) continue;
                    const rawText = (btn.innerText || btn.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    const aria = ((btn.getAttribute('aria-label') || '') + ' ' + (btn.getAttribute('title') || '')).toLowerCase();
                    const full = (rawText + ' ' + aria).trim();
                    if (isProtectedButton(full)) continue;

                    const isTextMatch = closeExact.indexOf(rawText) !== -1 ||
                        aria.indexOf('close') !== -1 ||
                        aria.indexOf('dismiss') !== -1 ||
                        aria.indexOf('tutup') !== -1;

                    const r = btn.getBoundingClientRect();
                    const isTopRightCloseIcon = r.width <= 56 &&
                        r.height <= 56 &&
                        r.right >= (boxRect.right - boxRect.width * 0.28) &&
                        r.top <= (boxRect.top + boxRect.height * 0.32) &&
                        (btn.querySelector('svg') !== null || rawText === '' || rawText === 'close');

                    if (isTextMatch || isTopRightCloseIcon) {
                        window.__karyaflowLastPopupDismissAt = now;
                        btn.click();
                        return true;
                    }
                }
            }

            const globalButtons = querySelectorAllDeep('button, [role="button"]');
            for (let k = 0; k < globalButtons.length; k++) {
                const gb = globalButtons[k];
                if (!isVisibleFlowEl(gb) || gb.disabled) continue;
                const rawText = (gb.innerText || gb.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                const aria = (gb.getAttribute('aria-label') || '').toLowerCase();
                if (rawText === 'got it' || rawText === 'dismiss' || aria === 'close' || aria === 'close dialog' || aria === 'dismiss') {
                    window.__karyaflowLastPopupDismissAt = now;
                    gb.click();
                    return true;
                }
            }
            return false;
        }

        function clickFlowNewProjectIfNeeded() {
            if (!isFlowPage() || findComposerElement()) return false;
            const now = Date.now();
            if (window.__karyaflowLastNewProjectClickAt && (now - window.__karyaflowLastNewProjectClickAt) < 2500) {
                return false;
            }
            const candidates = querySelectorAllDeep('button, a, [role="button"]');
            for (let i = 0; i < candidates.length; i++) {
                const el = candidates[i];
                if (!isVisibleFlowEl(el) || el.disabled) continue;
                const txt = normalizeLabel(el);
                if (!txt) continue;
                if (txt.indexOf('project baru') !== -1 ||
                    txt.indexOf('new project') !== -1 ||
                    txt.indexOf('buat project') !== -1 ||
                    txt.indexOf('create project') !== -1) {
                    window.__karyaflowLastNewProjectClickAt = now;
                    el.click();
                    return true;
                }
            }
            return false;
        }

        function isElSelected(el) {
            if (!el) return false;
            return el.getAttribute('aria-selected') === 'true' ||
                el.getAttribute('aria-pressed') === 'true' ||
                el.getAttribute('data-state') === 'active' ||
                el.getAttribute('data-selected') === 'true';
        }

        function ensureFlowVideoModeAndAspectRatio(preferImageRefMode) {
            if (!isFlowPage() || !findComposerElement()) return false;
            let didAction = false;
            const controls = querySelectorAllDeep('button, [role="tab"], [role="button"], [role="menuitem"], [role="option"]');

            if (!window.__karyaflowFlowVideoModeClicked) {
                let refVideoBtn = null;
                let textToVideoBtn = null;
                let exactVideoBtn = null;
                for (let i = 0; i < controls.length; i++) {
                    const c = controls[i];
                    if (!isVisibleFlowEl(c) || c.disabled) continue;
                    const txt = (c.innerText || c.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    const aria = (c.getAttribute('aria-label') || '').toLowerCase();
                    if (txt.indexOf('generate') !== -1 || txt.indexOf('download') !== -1) continue;
                    if (txt.indexOf('frames to video') !== -1 || txt.indexOf('ingredients to video') !== -1 || txt.indexOf('image to video') !== -1 || aria.indexOf('frames to video') !== -1 || aria.indexOf('ingredients to video') !== -1) {
                        refVideoBtn = c;
                    }
                    if (txt === 'text to video' || txt === 'text-to-video' || aria.indexOf('text to video') !== -1) {
                        textToVideoBtn = c;
                    }
                    if (txt === 'video' || aria === 'video' || aria === 'video mode') {
                        exactVideoBtn = c;
                    }
                }
                const targetModeBtn = preferImageRefMode
                    ? (refVideoBtn || exactVideoBtn || textToVideoBtn)
                    : (textToVideoBtn || exactVideoBtn);
                if (targetModeBtn && !isElSelected(targetModeBtn)) {
                    targetModeBtn.click();
                    window.__karyaflowFlowVideoModeClicked = true;
                    didAction = true;
                } else if (targetModeBtn) {
                    window.__karyaflowFlowVideoModeClicked = true;
                }
            }

            if (!window.__karyaflowFlowAspectSet) {
                let ratioOption = null;
                let ratioTrigger = null;
                for (let i = 0; i < controls.length; i++) {
                    const c = controls[i];
                    if (!isVisibleFlowEl(c) || c.disabled) continue;
                    const txt = (c.innerText || c.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    const aria = (c.getAttribute('aria-label') || '').toLowerCase();
                    const combined = txt + ' ' + aria;
                    if (combined.indexOf(__targetAspect) !== -1 || (__targetAspect === '9:16' && combined.indexOf('portrait') !== -1)) {
                        ratioOption = c;
                        break;
                    }
                    if (!ratioTrigger && (aria.indexOf('aspect') !== -1 || aria.indexOf('ratio') !== -1 || txt === '16:9' || txt === '1:1' || aria.indexOf('format') !== -1)) {
                        ratioTrigger = c;
                    }
                }
                if (ratioOption) {
                    if (!isElSelected(ratioOption)) {
                        ratioOption.click();
                        didAction = true;
                    }
                    window.__karyaflowFlowAspectSet = true;
                } else if (ratioTrigger && !window.__karyaflowFlowAspectMenuOpened) {
                    window.__karyaflowFlowAspectMenuOpened = true;
                    ratioTrigger.click();
                    didAction = true;
                }
            }

            return didAction;
        }
    """.trimIndent()
}

private fun buildGoogleFlowAutoPrepareJs(aspectCode: String = "9:16"): String {
    val flowHelpersJs = buildFlowDomHelpersJs(aspectCode)
    return """
        (function() {
            if (window.__karyaflowFlowPrepTimer) {
                clearInterval(window.__karyaflowFlowPrepTimer);
                window.__karyaflowFlowPrepTimer = null;
            }
            $flowHelpersJs
            let attempts = 0;
            function step() {
                attempts += 1;
                if (!isFlowPage() || attempts > 14) {
                    clearInterval(window.__karyaflowFlowPrepTimer);
                    window.__karyaflowFlowPrepTimer = null;
                    return;
                }
                if (document.querySelector('input[type="password"]')) {
                    clearInterval(window.__karyaflowFlowPrepTimer);
                    window.__karyaflowFlowPrepTimer = null;
                    return;
                }
                if (dismissFlowPopups()) return;
                const composer = findComposerElement();
                if (!composer) {
                    clickFlowNewProjectIfNeeded();
                    return;
                }
                ensureFlowVideoModeAndAspectRatio();
                if (window.__karyaflowFlowAspectSet || attempts >= 10) {
                    clearInterval(window.__karyaflowFlowPrepTimer);
                    window.__karyaflowFlowPrepTimer = null;
                }
            }
            step();
            window.__karyaflowFlowPrepTimer = setInterval(step, 1000);
        })();
    """.trimIndent()
}

private fun buildCheckMetaAiReadyOrLoginJs(aspectCode: String = "9:16"): String {
    val flowHelpersJs = buildFlowDomHelpersJs(aspectCode)
    return """
        (function() {
            if (window.__karyaflowAutoCheckPending) return;
            window.__karyaflowAutoCheckPending = true;

            $flowHelpersJs

            function isLoginOrCaptcha() {
                const href = (window.location.href || '').toLowerCase();
                const keywords = ['login', 'auth', 'signin', 'accounts', 'checkpoint', 'captcha', 'challenge', 'two_factor', '2fa', 'facebook.com', 'instagram.com'];
                for (let i = 0; i < keywords.length; i++) {
                    if (href.indexOf(keywords[i]) !== -1) return true;
                }
                if (document.querySelector('input[type="password"]')) return true;
                if (document.querySelector('iframe[src*="recaptcha" i], iframe[src*="captcha" i]')) return true;
                return false;
            }

            let checkAttempts = 0;
            function evaluateState() {
                if (isLoginOrCaptcha()) {
                    window.__karyaflowAutoCheckPending = false;
                    if (window.AndroidVideoBridge && window.AndroidVideoBridge.onMetaAiLoginRequired) {
                        window.AndroidVideoBridge.onMetaAiLoginRequired();
                    }
                    return;
                }

                if (isFlowPage()) {
                    if (checkFlowQuotaExhaustion()) {
                        window.__karyaflowAutoCheckPending = false;
                        return;
                    }
                    if (dismissFlowPopups()) {
                        checkAttempts += 1;
                        setTimeout(evaluateState, 1000);
                        return;
                    }
                    if (!findComposerElement()) {
                        const clickedProject = clickFlowNewProjectIfNeeded();
                        if (checkAttempts < 18) {
                            checkAttempts += 1;
                            setTimeout(evaluateState, clickedProject ? 2500 : 1200);
                            return;
                        }
                    }
                }

                if (findComposerElement()) {
                    if (isFlowPage()) {
                        ensureFlowVideoModeAndAspectRatio();
                    }
                    setTimeout(function() {
                        window.__karyaflowAutoCheckPending = false;
                        if (!isLoginOrCaptcha() && findComposerElement()) {
                            if (isFlowPage()) {
                                ensureFlowVideoModeAndAspectRatio();
                            }
                            if (window.AndroidVideoBridge && window.AndroidVideoBridge.onMetaAiReadyForAutoStart) {
                                window.AndroidVideoBridge.onMetaAiReadyForAutoStart();
                            }
                        } else if (window.AndroidVideoBridge && window.AndroidVideoBridge.onMetaAiLoginRequired) {
                            window.AndroidVideoBridge.onMetaAiLoginRequired();
                        }
                    }, 1200);
                } else if (checkAttempts < 18) {
                    checkAttempts += 1;
                    setTimeout(evaluateState, 1000);
                } else {
                    window.__karyaflowAutoCheckPending = false;
                    if (window.AndroidVideoBridge && window.AndroidVideoBridge.onMetaAiLoginRequired) {
                        window.AndroidVideoBridge.onMetaAiLoginRequired();
                    }
                }
            }

            if (isLoginOrCaptcha() || findComposerElement()) {
                evaluateState();
            } else {
                setTimeout(evaluateState, 700);
            }
        })();
    """.trimIndent()
}

private fun buildMetaLoginAutoFillJs(email: String, password: String): String {
    val payload = JSONObject().apply {
        put("email", email)
        put("password", password)
    }.toString()
        .replace("\u2028", "\\u2028")
        .replace("\u2029", "\\u2029")

    return """
        (function() {
            const creds = $payload;
            if (!creds.email || !creds.password) return false;

            function isVisible(el) {
                if (!el || el.disabled || el.readOnly) return false;
                const style = window.getComputedStyle(el);
                return style && style.display !== 'none' && style.visibility !== 'hidden';
            }

            function findFirstVisible(selectors) {
                for (let i = 0; i < selectors.length; i++) {
                    const nodes = document.querySelectorAll(selectors[i]);
                    for (let j = 0; j < nodes.length; j++) {
                        if (isVisible(nodes[j])) return nodes[j];
                    }
                }
                return null;
            }

            function fillInput(el, value) {
                if (!el) return false;
                if (el.value === value) return true;
                const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
                el.focus();
                setter.call(el, value);
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                return true;
            }

            let notified = false;
            function tryAutoFill() {
                const emailInput = findFirstVisible([
                    'input[name="email"]',
                    'input[name="username"]',
                    'input[id="email"]',
                    'input[id="m_login_email"]',
                    'input[autocomplete="username"]',
                    'input[autocomplete="email"]',
                    'input[type="email"]',
                    'input[aria-label*="email" i]',
                    'input[aria-label*="username" i]',
                    'input[aria-label*="nomor" i]',
                    'input[aria-label*="phone" i]'
                ]);
                const passInput = findFirstVisible([
                    'input[name="pass"]',
                    'input[name="password"]',
                    'input[id="pass"]',
                    'input[id="m_login_password"]',
                    'input[autocomplete="current-password"]',
                    'input[type="password"]'
                ]);

                let didFill = false;
                if (emailInput) {
                    didFill = fillInput(emailInput, creds.email) || didFill;
                }
                if (passInput) {
                    didFill = fillInput(passInput, creds.password) || didFill;
                }

                if (didFill && !notified) {
                    notified = true;
                    if (window.AndroidVideoBridge && window.AndroidVideoBridge.onLoginAutoFilled) {
                        window.AndroidVideoBridge.onLoginAutoFilled();
                    }
                }
                return didFill;
            }

            tryAutoFill();
            [500, 1400, 2800].forEach(function(delayMs) {
                setTimeout(tryAutoFill, delayMs);
            });
            return true;
        })();
    """.trimIndent()
}


