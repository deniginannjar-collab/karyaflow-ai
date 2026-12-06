package com.karyaflow.ai.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.ui.theme.AmberGold
import com.karyaflow.ai.ui.theme.DarkText
import com.karyaflow.ai.ui.theme.NavyPrimary
import com.karyaflow.ai.ui.theme.PureWhite
import org.json.JSONArray
import org.json.JSONObject

class AndroidVideoBridge(
    private val onPrepareSceneUploadCallback: (Int) -> Unit,
    private val onVideoReadyCallback: (Int, String) -> Unit,
    private val onLoginAutoFilledCallback: () -> Unit = {},
    private val onMetaAiReadyForAutoStartCallback: () -> Unit = {},
    private val onMetaAiLoginRequiredCallback: () -> Unit = {}
) {
    @JavascriptInterface
    fun onPrepareSceneUpload(sceneIndex: Int) {
        onPrepareSceneUploadCallback(sceneIndex)
    }

    @JavascriptInterface
    fun onVideoReady(sceneIndex: Int, videoUrl: String) {
        if (videoUrl.startsWith("https://") || videoUrl.startsWith("http://")) {
            onVideoReadyCallback(sceneIndex, videoUrl)
        }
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
}

internal fun isTrustedMetaAuthHost(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    if (!parsed.scheme.equals("https", ignoreCase = true)) return false
    val host = parsed.host?.lowercase() ?: return false
    val allowedDomains = listOf("meta.ai", "meta.com", "facebook.com", "instagram.com", "threads.net")
    return allowedDomains.any { domain -> host == domain || host.endsWith(".$domain") }
}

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

private fun openMetaAiInChrome(context: Context) {
    val metaUri = Uri.parse("https://www.meta.ai")
    runCatching {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, metaUri)
    }.onFailure {
        runCatching {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, metaUri).apply {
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
    productPhotoUris: List<String>
): List<Uri> {
    val parsedModel = modelPhotoUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
    val parsedProducts = if (contentGoal == ContentGoal.SALES_AFFILIATE) {
        productPhotoUris.take(3).mapNotNull { uriStr ->
            uriStr.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        }
    } else {
        emptyList()
    }

    return when (sceneIndex) {
        1, 2 -> listOfNotNull(parsedModel)
        3, 4, 5 -> parsedProducts
        6 -> buildList {
            if (parsedModel != null) add(parsedModel)
            addAll(parsedProducts)
        }
        else -> emptyList()
    }
}

@Composable
fun MetaAiWebViewPanel(
    scenes: List<ScenePrompt>,
    contentGoal: ContentGoal,
    isFullScreen: Boolean,
    isAutoPromptRunning: Boolean,
    autoStartProduction: Boolean = false,
    modelPhotoUri: String? = null,
    productPhotoUris: List<String> = emptyList(),
    metaAiLoginEmail: String = "",
    metaAiLoginPassword: String = "",
    onToggleFullScreen: (Boolean) -> Unit,
    onConsumeAutoStartProduction: () -> Unit = {},
    onToggleAutoPrompt: (Boolean) -> Unit,
    onVideoReady: (Int, String) -> Unit,
    onOpenManualFilePicker: (ValueCallback<Array<Uri>>) -> Unit,
    onCopyPromptText: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentAutomationStatus by remember { mutableStateOf("Siap dijalankan di Meta AI") }
    var pageProgress by remember { mutableIntStateOf(0) }
    var activeSceneNumber by remember { mutableIntStateOf(1) }
    var currentWebUrl by remember { mutableStateOf("https://www.meta.ai") }
    var isControlsExpanded by remember { mutableStateOf(true) }
    var userToggledControls by remember { mutableStateOf(false) }
    var isZoomed70 by remember { mutableStateOf(false) }
    var hasShownLoginToastForCycle by remember { mutableStateOf(false) }

    LaunchedEffect(autoStartProduction) {
        if (autoStartProduction) {
            hasShownLoginToastForCycle = false
        }
    }

    val hasModel = !modelPhotoUri.isNullOrBlank()
    val productCount = if (contentGoal == ContentGoal.SALES_AFFILIATE) productPhotoUris.size else 0
    val activeScene = scenes.firstOrNull { it.sceneIndex == activeSceneNumber } ?: scenes.firstOrNull()

    val startAutoPromptSequence = {
        val targetWebView = webViewRef
        if (targetWebView != null && scenes.isNotEmpty()) {
            onToggleAutoPrompt(true)
            currentAutomationStatus = buildString {
                append("Mengirim ${scenes.size} prompt (5 detik/scene)")
                if (hasModel) append(" • Model (Scene 1,2,6)")
                if (productCount > 0) append(" • $productCount Foto Produk (Scene 3–6)")
                append("...")
            }
            targetWebView.evaluateJavascript(
                buildAutoPromptAndObserverJs(
                    scenes = scenes,
                    contentGoal = contentGoal,
                    hasModelPhoto = hasModel,
                    productPhotoCount = productCount
                ),
                null
            )
        }
    }

    val stopAutoPromptSequence = {
        onToggleAutoPrompt(false)
        currentAutomationStatus = "Auto-prompt dihentikan."
        webViewRef?.evaluateJavascript("window.__karyaflowStop = true;", null)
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
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Fullscreen, contentDescription = null)
                Text(
                    text = " Layar Penuh",
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
            OutlinedButton(
                onClick = { openMetaAiInChrome(context) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(
                    text = " Login via Chrome",
                    fontSize = 12.sp,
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
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isAutoPromptRunning) AmberGold else NavyPrimary,
                contentColor = if (isAutoPromptRunning) DarkText else PureWhite
            )
        ) {
            Icon(
                imageVector = if (isAutoPromptRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                contentDescription = null
            )
            Text(
                text = if (isAutoPromptRunning) {
                    " Hentikan Auto-Prompt"
                } else {
                    " Jalankan Auto-Prompt & Auto-Download"
                },
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }

        Text(
            text = currentAutomationStatus,
            fontSize = 12.sp,
            color = Color(0xFF4B5563)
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
                    contentGoal = contentGoal,
                    isAutoPromptRunning = isAutoPromptRunning,
                    autoStartProduction = autoStartProduction,
                    isZoomed70 = isZoomed70,
                    modelPhotoUri = modelPhotoUri,
                    productPhotoUris = productPhotoUris,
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
                        if (autoStartProduction) {
                            onConsumeAutoStartProduction()
                            startAutoPromptSequence()
                        }
                    },
                    onMetaAiLoginRequired = {
                        if (autoStartProduction && !hasShownLoginToastForCycle) {
                            hasShownLoginToastForCycle = true
                            Toast.makeText(
                                context,
                                "Silakan selesaikan login Meta AI sekali saja, setelah itu auto-prompt akan berjalan otomatis.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        currentAutomationStatus = "Menunggu login Meta AI selesai — auto-prompt berjalan otomatis begitu masuk beranda Meta AI."
                    },
                    onReferenceInjected = { sceneIdx, fileCount ->
                        currentAutomationStatus = "Scene $sceneIdx: otomatis menyuntikkan $fileCount foto referensi..."
                    },
                    onOpenManualFilePicker = onOpenManualFilePicker,
                    onVideoReady = { idx, url ->
                        currentAutomationStatus = "Video Scene $idx ditemukan — mengunduh MP4..."
                        onVideoReady(idx, url)
                    }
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
                color = PureWhite
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NavyPrimary)
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Meta AI Studio (Layar Penuh)",
                                    color = PureWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (pageProgress in 1..99) {
                                        "Memuat ${currentWebUrl.take(36)} ($pageProgress%)..."
                                    } else {
                                        "Login sekali, cookie tersimpan otomatis."
                                    },
                                    color = Color(0xFFD1D5DB),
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
                                color = if (isZoomed70) AmberGold else Color(0x33FFFFFF),
                                border = BorderStroke(1.dp, if (isZoomed70) AmberGold else Color(0x55FFFFFF))
                            ) {
                                Text(
                                    text = if (isZoomed70) "Normal 100%" else "Zoom 70%",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    color = if (isZoomed70) DarkText else PureWhite,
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
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Muat Ulang",
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { onToggleFullScreen(false) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Tutup Layar Penuh",
                                    tint = PureWhite,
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
                                color = AmberGold
                            ) {
                                Text(
                                    text = "▼ Gulir Bawah",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    color = DarkText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }

                            Surface(
                                modifier = Modifier.clickable { openMetaAiInChrome(context) },
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0x33FFFFFF),
                                border = BorderStroke(1.dp, Color(0x55FFFFFF))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.OpenInBrowser,
                                        contentDescription = null,
                                        tint = PureWhite,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Buka di Chrome",
                                        color = PureWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.clickable {
                                    userToggledControls = true
                                    isControlsExpanded = !isControlsExpanded
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0x33FFFFFF),
                                border = BorderStroke(1.dp, Color(0x55FFFFFF))
                            ) {
                                Text(
                                    text = if (isControlsExpanded) {
                                        "Sembunyikan Kontrol ▲"
                                    } else {
                                        "Tampilkan Kontrol ▼"
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    color = PureWhite,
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
                            color = AmberGold
                        )
                    }

                    AnimatedVisibility(visible = isControlsExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF9FAFB))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (scenes.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    scenes.forEach { scene ->
                                        FilterChip(
                                            selected = activeScene?.sceneIndex == scene.sceneIndex,
                                            onClick = { activeSceneNumber = scene.sceneIndex },
                                            label = { Text("Scene ${scene.sceneIndex}", fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { webViewRef?.reload() },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Muat Ulang", fontSize = 11.sp, maxLines = 1)
                                }

                                Button(
                                    onClick = {
                                        val target = activeScene
                                        if (target != null) {
                                            onCopyPromptText("Prompt Scene ${target.sceneIndex}", target.visualPrompt)
                                            webViewRef?.evaluateJavascript(
                                                buildPasteSingleSceneJs(
                                                    scene = target,
                                                    contentGoal = contentGoal,
                                                    hasModelPhoto = hasModel,
                                                    productPhotoCount = productCount
                                                ),
                                                null
                                            )
                                            currentAutomationStatus = "Prompt Scene ${target.sceneIndex} ditempel ke Meta AI & disalin ke Clipboard."
                                        }
                                    },
                                    enabled = activeScene != null,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentPaste,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Tempel Prompt Scene ${activeScene?.sceneIndex ?: 1}",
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
                                    containerColor = if (isAutoPromptRunning) Color(0xFFDC2626) else AmberGold,
                                    contentColor = if (isAutoPromptRunning) PureWhite else DarkText
                                )
                            ) {
                                Text(
                                    text = if (isAutoPromptRunning) {
                                        "Hentikan Auto-Prompt"
                                    } else {
                                        "Jalankan Auto-Prompt (${scenes.size} Scene)"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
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
                            .background(PureWhite),
                        contentGoal = contentGoal,
                        isAutoPromptRunning = isAutoPromptRunning,
                        autoStartProduction = autoStartProduction,
                        isZoomed70 = isZoomed70,
                        modelPhotoUri = modelPhotoUri,
                        productPhotoUris = productPhotoUris,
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
                            if (autoStartProduction) {
                                onConsumeAutoStartProduction()
                                startAutoPromptSequence()
                            }
                        },
                        onMetaAiLoginRequired = {
                            if (autoStartProduction && !hasShownLoginToastForCycle) {
                                hasShownLoginToastForCycle = true
                                Toast.makeText(
                                    context,
                                    "Silakan selesaikan login Meta AI sekali saja, setelah itu auto-prompt akan berjalan otomatis.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            currentAutomationStatus = "Menunggu login Meta AI selesai — auto-prompt berjalan otomatis begitu masuk beranda Meta AI."
                        },
                        onReferenceInjected = { sceneIdx, fileCount ->
                            currentAutomationStatus = "Scene $sceneIdx: otomatis menyuntikkan $fileCount foto referensi..."
                        },
                        onOpenManualFilePicker = onOpenManualFilePicker,
                        onVideoReady = { idx, url ->
                            currentAutomationStatus = "Scene $idx siap diunduh!"
                            onVideoReady(idx, url)
                        }
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun MetaAiAutoWebView(
    modifier: Modifier = Modifier.fillMaxSize(),
    contentGoal: ContentGoal,
    isAutoPromptRunning: Boolean,
    autoStartProduction: Boolean = false,
    isZoomed70: Boolean = false,
    modelPhotoUri: String?,
    productPhotoUris: List<String>,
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
    onVideoReady: (Int, String) -> Unit
) {
    val latestContentGoal by rememberUpdatedState(contentGoal)
    val latestAutoPromptRunning by rememberUpdatedState(isAutoPromptRunning)
    val latestAutoStartProduction by rememberUpdatedState(autoStartProduction)
    val latestIsZoomed70 by rememberUpdatedState(isZoomed70)
    val latestModelPhotoUri by rememberUpdatedState(modelPhotoUri)
    val latestProductPhotoUris by rememberUpdatedState(productPhotoUris)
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

    val activeSceneRef = remember { java.util.concurrent.atomic.AtomicInteger(1) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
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
                    .ifBlank {
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    }
                settings.userAgentString = chromeUa

                addJavascriptInterface(
                    AndroidVideoBridge(
                        onPrepareSceneUploadCallback = { sceneIdx ->
                            activeSceneRef.set(sceneIdx.coerceIn(1, 6))
                        },
                        onVideoReadyCallback = { idx, url ->
                            latestOnVideoReady(idx, url)
                        },
                        onLoginAutoFilledCallback = {
                            post { latestOnLoginAutoFilled() }
                        },
                        onMetaAiReadyForAutoStartCallback = {
                            post { latestOnMetaAiReadyForAutoStart() }
                        },
                        onMetaAiLoginRequiredCallback = {
                            post { latestOnMetaAiLoginRequired() }
                        }
                    ),
                    "AndroidVideoBridge"
                )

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

                        val sceneIndex = activeSceneRef.get()
                        val sceneUris = resolveReferenceUrisForScene(
                            sceneIndex = sceneIndex,
                            contentGoal = latestContentGoal,
                            modelPhotoUri = latestModelPhotoUri,
                            productPhotoUris = latestProductPhotoUris
                        )

                        if (latestAutoPromptRunning && sceneUris.isNotEmpty()) {
                            val allowMultiple =
                                fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                            val urisToSend = if (allowMultiple) {
                                sceneUris.toTypedArray()
                            } else {
                                arrayOf(sceneUris.first())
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

                        if (view != null &&
                            latestAutoStartProduction &&
                            !latestAutoPromptRunning &&
                            isTrustedMetaAuthHost(url)
                        ) {
                            view.evaluateJavascript(
                                buildCheckMetaAiReadyOrLoginJs(),
                                null
                            )
                        }
                    }
                }

                loadUrl("https://www.meta.ai")
                onWebViewReady(this)
            }
        }
    )
}

private fun buildAutoPromptAndObserverJs(
    scenes: List<ScenePrompt>,
    contentGoal: ContentGoal,
    hasModelPhoto: Boolean,
    productPhotoCount: Int
): String {
    val hasProduct = contentGoal == ContentGoal.SALES_AFFILIATE && productPhotoCount > 0
    val jsonArray = JSONArray()
    scenes.forEach { scene ->
        val urisNeeded = resolveReferenceUrisForScene(
            sceneIndex = scene.sceneIndex,
            contentGoal = contentGoal,
            modelPhotoUri = if (hasModelPhoto) "model://ref" else null,
            productPhotoUris = if (hasProduct) List(productPhotoCount) { "product://ref_$it" } else emptyList()
        )
        val refPrefix = when (scene.sceneIndex) {
            1, 2 -> if (hasModelPhoto) {
                "[Use attached Model photo as exact face, hair, and character identity reference] "
            } else ""
            3, 4, 5 -> if (hasProduct) {
                "[Use attached real Product photo(s) as exact 100% shape, color, and packaging reference without distortion] "
            } else ""
            6 -> when {
                hasModelPhoto && hasProduct ->
                    "[Use attached Model & real Product reference photos — keep exact same character smiling warmly while holding/using exact product] "
                hasModelPhoto ->
                    "[Use attached Model photo — keep exact same character smiling warmly and convincingly] "
                hasProduct ->
                    "[Use attached real Product photo(s) — keep 100% exact product design while customer smiles in satisfaction] "
                else -> ""
            }
            else -> ""
        }
        jsonArray.put(
            JSONObject().apply {
                put("sceneIndex", scene.sceneIndex)
                put("prompt", scene.visualPrompt)
                put("needsUpload", urisNeeded.isNotEmpty())
                put("refPrefix", refPrefix)
            }
        )
    }
    val escapedScenes = jsonArray.toString()

    return """
        (function() {
            window.__karyaflowStop = false;
            window.__karyaflowSceneIdx = 1;
            const scenes = $escapedScenes;
            const seenVideos = window.__karyaflowSeenVideos || new Set();
            window.__karyaflowSeenVideos = seenVideos;

            function inspectVideoNode(node) {
                if (!node) return;
                const videos = node.tagName === 'VIDEO' ? [node] : (node.querySelectorAll ? node.querySelectorAll('video') : []);
                videos.forEach(function(v) {
                    let src = v.currentSrc || v.src || '';
                    if (!src) {
                        const sourceEl = v.querySelector('source');
                        if (sourceEl) src = sourceEl.src || '';
                    }
                    if (src && src.startsWith('http') && (src.includes('.mp4') || src.includes('video')) && !seenVideos.has(src)) {
                        seenVideos.add(src);
                        if (window.AndroidVideoBridge && window.AndroidVideoBridge.onVideoReady) {
                            window.AndroidVideoBridge.onVideoReady(window.__karyaflowSceneIdx || 1, src);
                        }
                    }
                });
            }

            if (!window.__karyaflowObserverInstalled) {
                window.__karyaflowObserverInstalled = true;
                const observer = new MutationObserver(function(mutations) {
                    mutations.forEach(function(m) {
                        if (m.type === 'attributes' && m.target && m.target.tagName === 'VIDEO') {
                            inspectVideoNode(m.target);
                        }
                        if (m.addedNodes) {
                            m.addedNodes.forEach(function(n) { inspectVideoNode(n); });
                        }
                    });
                });
                observer.observe(document.body, { childList: true, subtree: true, attributes: true, attributeFilter: ['src'] });
            }

            function triggerNativeFileChooserForScene(sceneIndex) {
                if (window.AndroidVideoBridge && window.AndroidVideoBridge.onPrepareSceneUpload) {
                    window.AndroidVideoBridge.onPrepareSceneUpload(sceneIndex);
                }
                const directInput = document.querySelector('input[type="file"]');
                if (directInput) {
                    directInput.click();
                    return true;
                }
                const attachBtn = document.querySelector(
                    'button[aria-label*="image" i], button[aria-label*="photo" i], button[aria-label*="attach" i], button[aria-label*="upload" i]'
                );
                if (attachBtn) {
                    attachBtn.click();
                    setTimeout(function() {
                        const delayedInput = document.querySelector('input[type="file"]');
                        if (delayedInput) delayedInput.click();
                    }, 300);
                    return true;
                }
                return false;
            }

            function isUsableComposer(el) {
                if (!el) return false;
                if (el.id && el.id.toLowerCase().indexOf('recaptcha') !== -1) return false;
                if (el.name === 'g-recaptcha-response') return false;
                return el.offsetParent !== null;
            }

            function findPromptInput() {
                const selectors = [
                    '[contenteditable="true"][role="textbox"]',
                    '[contenteditable="true"]',
                    'textarea',
                    '[aria-label*="Meta AI" i]',
                    'input[type="text"]'
                ];
                for (let i = 0; i < selectors.length; i++) {
                    const list = document.querySelectorAll(selectors[i]);
                    for (let j = 0; j < list.length; j++) {
                        if (isUsableComposer(list[j])) return list[j];
                    }
                }
                return null;
            }

            function setNativeValue(el, value) {
                if (!el) return;
                if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') {
                    const proto = el.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                    const setter = Object.getOwnPropertyDescriptor(proto, 'value').set;
                    el.focus();
                    setter.call(el, value);
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                } else {
                    el.focus();
                    try {
                        const selection = window.getSelection();
                        const range = document.createRange();
                        range.selectNodeContents(el);
                        selection.removeAllRanges();
                        selection.addRange(range);
                        document.execCommand('delete', false, null);
                    } catch (e) {}
                    let inserted = false;
                    try {
                        inserted = document.execCommand('insertText', false, value);
                    } catch (e) {}
                    if (!inserted || !(el.textContent || '').trim()) {
                        el.textContent = value;
                    }
                    el.dispatchEvent(new InputEvent('input', {
                        bubbles: true,
                        cancelable: true,
                        data: value,
                        inputType: 'insertText'
                    }));
                }
            }

            function submitPrompt(el) {
                const sendSelectors = [
                    'button[aria-label*="Send" i]',
                    'button[aria-label*="Submit" i]',
                    'button[aria-label*="Kirim" i]',
                    'button[aria-label*="Arrow" i]',
                    '[role="button"][aria-label*="Send" i]',
                    'button[type="submit"]'
                ];
                let sendBtn = null;
                for (let i = 0; i < sendSelectors.length; i++) {
                    const candidate = document.querySelector(sendSelectors[i]);
                    if (candidate && candidate.offsetParent !== null && !candidate.disabled && candidate.getAttribute('aria-disabled') !== 'true') {
                        sendBtn = candidate;
                        break;
                    }
                }
                if (!sendBtn && el) {
                    const scope = el.closest('form') || el.parentElement?.parentElement || document;
                    const btns = scope.querySelectorAll('button, [role="button"]');
                    for (let j = btns.length - 1; j >= 0; j--) {
                        const b = btns[j];
                        const aria = (b.getAttribute('aria-label') || '').toLowerCase();
                        const isAttach = aria.indexOf('image') !== -1 || aria.indexOf('photo') !== -1 || aria.indexOf('attach') !== -1 || aria.indexOf('upload') !== -1 || aria.indexOf('mic') !== -1 || aria.indexOf('voice') !== -1;
                        if (!isAttach && b.offsetParent !== null && !b.disabled && b.getAttribute('aria-disabled') !== 'true') {
                            sendBtn = b;
                            break;
                        }
                    }
                }
                if (sendBtn) {
                    sendBtn.click();
                } else if (el) {
                    el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
                }
            }

            let step = 0;
            function runNextScene() {
                if (window.__karyaflowStop || step >= scenes.length) return;
                const item = scenes[step];
                window.__karyaflowSceneIdx = item.sceneIndex;

                let uploadTriggered = false;
                if (item.needsUpload) {
                    uploadTriggered = triggerNativeFileChooserForScene(item.sceneIndex);
                }

                const input = findPromptInput();
                if (input) {
                    const promptBody = (item.refPrefix || '') +
                        'Animate 9:16 vertical video (5 seconds real-time candid clip, no slow motion): ' +
                        item.prompt;
                    setNativeValue(input, promptBody);
                    setTimeout(function() {
                        submitPrompt(input);
                    }, uploadTriggered ? 1200 : 400);
                }
                step += 1;
                if (step < scenes.length) {
                    setTimeout(runNextScene, 18000);
                }
            }

            runNextScene();
        })();
    """.trimIndent()
}

private fun buildPasteSingleSceneJs(
    scene: ScenePrompt,
    contentGoal: ContentGoal,
    hasModelPhoto: Boolean,
    productPhotoCount: Int
): String {
    val hasProduct = contentGoal == ContentGoal.SALES_AFFILIATE && productPhotoCount > 0
    val refPrefix = when (scene.sceneIndex) {
        1, 2 -> if (hasModelPhoto) "[Use attached Model photo as exact face, hair, and character identity reference] " else ""
        3, 4, 5 -> if (hasProduct) "[Use attached real Product photo(s) as exact 100% shape, color, and packaging reference without distortion] " else ""
        6 -> when {
            hasModelPhoto && hasProduct -> "[Use attached Model & real Product reference photos — keep exact same character smiling warmly while holding/using exact product] "
            hasModelPhoto -> "[Use attached Model photo — keep exact same character smiling warmly and convincingly] "
            hasProduct -> "[Use attached real Product photo(s) — keep 100% exact product design while customer smiles in satisfaction] "
            else -> ""
        }
        else -> ""
    }
    val payload = JSONObject().apply {
        put("sceneIndex", scene.sceneIndex)
        put("prompt", "${refPrefix}Animate 9:16 vertical video (5 seconds real-time candid clip, no slow motion): ${scene.visualPrompt}")
    }.toString()

    return """
        (function() {
            const data = $payload;
            window.__karyaflowSceneIdx = data.sceneIndex;
            if (window.AndroidVideoBridge && window.AndroidVideoBridge.onPrepareSceneUpload) {
                window.AndroidVideoBridge.onPrepareSceneUpload(data.sceneIndex);
            }
            const selectors = [
                '[contenteditable="true"][role="textbox"]',
                '[contenteditable="true"]',
                'textarea',
                '[aria-label*="Meta AI" i]',
                'input[type="text"]'
            ];
            let input = null;
            for (let i = 0; i < selectors.length && !input; i++) {
                const list = document.querySelectorAll(selectors[i]);
                for (let j = 0; j < list.length; j++) {
                    const cand = list[j];
                    if (cand && cand.offsetParent !== null && cand.name !== 'g-recaptcha-response' && !(cand.id && cand.id.toLowerCase().indexOf('recaptcha') !== -1)) {
                        input = cand;
                        break;
                    }
                }
            }
            if (!input) return false;
            if (input.tagName === 'TEXTAREA' || input.tagName === 'INPUT') {
                const proto = input.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                const setter = Object.getOwnPropertyDescriptor(proto, 'value').set;
                input.focus();
                setter.call(input, data.prompt);
                input.dispatchEvent(new Event('input', { bubbles: true }));
                input.dispatchEvent(new Event('change', { bubbles: true }));
            } else {
                input.focus();
                try {
                    const selection = window.getSelection();
                    const range = document.createRange();
                    range.selectNodeContents(input);
                    selection.removeAllRanges();
                    selection.addRange(range);
                    document.execCommand('delete', false, null);
                } catch (e) {}
                let inserted = false;
                try {
                    inserted = document.execCommand('insertText', false, data.prompt);
                } catch (e) {}
                if (!inserted || !(input.textContent || '').trim()) {
                    input.textContent = data.prompt;
                }
                input.dispatchEvent(new InputEvent('input', {
                    bubbles: true,
                    cancelable: true,
                    data: data.prompt,
                    inputType: 'insertText'
                }));
            }
            input.focus();
            return true;
        })();
    """.trimIndent()
}

private fun buildCheckMetaAiReadyOrLoginJs(): String {
    return """
        (function() {
            if (window.__karyaflowAutoCheckPending) return;
            window.__karyaflowAutoCheckPending = true;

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

            function findMetaAiComposer() {
                const selectors = [
                    '[contenteditable="true"]',
                    '[aria-label*="Meta AI" i]',
                    'textarea:not([id*="recaptcha" i]):not([name="g-recaptcha-response"])'
                ];
                for (let i = 0; i < selectors.length; i++) {
                    const list = document.querySelectorAll(selectors[i]);
                    for (let j = 0; j < list.length; j++) {
                        const el = list[j];
                        if (el && el.offsetParent !== null) return el;
                    }
                }
                return null;
            }

            function evaluateState() {
                if (isLoginOrCaptcha()) {
                    window.__karyaflowAutoCheckPending = false;
                    if (window.AndroidVideoBridge && window.AndroidVideoBridge.onMetaAiLoginRequired) {
                        window.AndroidVideoBridge.onMetaAiLoginRequired();
                    }
                    return;
                }
                if (findMetaAiComposer()) {
                    setTimeout(function() {
                        window.__karyaflowAutoCheckPending = false;
                        if (!isLoginOrCaptcha() && findMetaAiComposer()) {
                            if (window.AndroidVideoBridge && window.AndroidVideoBridge.onMetaAiReadyForAutoStart) {
                                window.AndroidVideoBridge.onMetaAiReadyForAutoStart();
                            }
                        } else if (window.AndroidVideoBridge && window.AndroidVideoBridge.onMetaAiLoginRequired) {
                            window.AndroidVideoBridge.onMetaAiLoginRequired();
                        }
                    }, 1500);
                } else {
                    window.__karyaflowAutoCheckPending = false;
                    if (window.AndroidVideoBridge && window.AndroidVideoBridge.onMetaAiLoginRequired) {
                        window.AndroidVideoBridge.onMetaAiLoginRequired();
                    }
                }
            }

            if (isLoginOrCaptcha() || findMetaAiComposer()) {
                evaluateState();
            } else {
                setTimeout(evaluateState, 900);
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


