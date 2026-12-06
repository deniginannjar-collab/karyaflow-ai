package com.karyaflow.ai.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    private val onVideoReadyCallback: (Int, String) -> Unit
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
    modelPhotoUri: String? = null,
    productPhotoUris: List<String> = emptyList(),
    onToggleFullScreen: (Boolean) -> Unit,
    onToggleAutoPrompt: (Boolean) -> Unit,
    onVideoReady: (Int, String) -> Unit,
    onOpenManualFilePicker: (ValueCallback<Array<Uri>>) -> Unit
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentAutomationStatus by remember { mutableStateOf("Siap dijalankan di Meta AI") }

    val hasModel = !modelPhotoUri.isNullOrBlank()
    val productCount = if (contentGoal == ContentGoal.SALES_AFFILIATE) productPhotoUris.size else 0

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
                    text = " Mode Layar Penuh (Login Meta AI)",
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }

        Button(
            onClick = {
                val nextRunning = !isAutoPromptRunning
                onToggleAutoPrompt(nextRunning)
                val targetWebView = webViewRef
                if (nextRunning && targetWebView != null && scenes.isNotEmpty()) {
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
                } else {
                    currentAutomationStatus = "Auto-prompt dihentikan."
                    targetWebView?.evaluateJavascript("window.__karyaflowStop = true;", null)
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
                    .background(Color(0xFF111827))
            ) {
                MetaAiAutoWebView(
                    contentGoal = contentGoal,
                    isAutoPromptRunning = isAutoPromptRunning,
                    modelPhotoUri = modelPhotoUri,
                    productPhotoUris = productPhotoUris,
                    onWebViewReady = { webViewRef = it },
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
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = PureWhite
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NavyPrimary)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Meta AI Studio (Sesi Login Persisten)",
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Login sekali, cookie tersimpan otomatis.",
                                color = Color(0xFFD1D5DB),
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = { onToggleFullScreen(false) }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Layar Penuh",
                                tint = PureWhite
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onToggleAutoPrompt(true)
                                webViewRef?.evaluateJavascript(
                                    buildAutoPromptAndObserverJs(
                                        scenes = scenes,
                                        contentGoal = contentGoal,
                                        hasModelPhoto = hasModel,
                                        productPhotoCount = productCount
                                    ),
                                    null
                                )
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                        ) {
                            Text("Jalankan Auto-Prompt (${scenes.size} Scene)", fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        MetaAiAutoWebView(
                            contentGoal = contentGoal,
                            isAutoPromptRunning = isAutoPromptRunning,
                            modelPhotoUri = modelPhotoUri,
                            productPhotoUris = productPhotoUris,
                            onWebViewReady = { webViewRef = it },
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
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MetaAiAutoWebView(
    contentGoal: ContentGoal,
    isAutoPromptRunning: Boolean,
    modelPhotoUri: String?,
    productPhotoUris: List<String>,
    onWebViewReady: (WebView) -> Unit,
    onReferenceInjected: (Int, Int) -> Unit,
    onOpenManualFilePicker: (ValueCallback<Array<Uri>>) -> Unit,
    onVideoReady: (Int, String) -> Unit
) {
    val latestContentGoal by rememberUpdatedState(contentGoal)
    val latestAutoPromptRunning by rememberUpdatedState(isAutoPromptRunning)
    val latestModelPhotoUri by rememberUpdatedState(modelPhotoUri)
    val latestProductPhotoUris by rememberUpdatedState(productPhotoUris)
    val latestOnReferenceInjected by rememberUpdatedState(onReferenceInjected)
    val latestOnOpenManualFilePicker by rememberUpdatedState(onOpenManualFilePicker)
    val latestOnVideoReady by rememberUpdatedState(onVideoReady)

    val activeSceneRef = remember { java.util.concurrent.atomic.AtomicInteger(1) }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                cookieManager.setAcceptThirdPartyCookies(this, true)

                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.allowFileAccess = true
                settings.allowContentAccess = true

                addJavascriptInterface(
                    AndroidVideoBridge(
                        onPrepareSceneUploadCallback = { sceneIdx ->
                            activeSceneRef.set(sceneIdx.coerceIn(1, 6))
                        },
                        onVideoReadyCallback = { idx, url ->
                            latestOnVideoReady(idx, url)
                        }
                    ),
                    "AndroidVideoBridge"
                )

                webChromeClient = object : WebChromeClient() {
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

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        cookieManager.flush()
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

            function findPromptInput() {
                return document.querySelector('textarea') ||
                    document.querySelector('[contenteditable="true"][role="textbox"]') ||
                    document.querySelector('input[type="text"]');
            }

            function setNativeValue(el, value) {
                if (el.tagName === 'TEXTAREA' || el.tagName === 'INPUT') {
                    const proto = el.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                    const setter = Object.getOwnPropertyDescriptor(proto, 'value').set;
                    setter.call(el, value);
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                } else {
                    el.focus();
                    el.textContent = value;
                    el.dispatchEvent(new InputEvent('input', { bubbles: true, data: value }));
                }
            }

            function submitPrompt(el) {
                const sendBtn = document.querySelector('button[aria-label*="Send" i], button[aria-label*="Submit" i], button[type="submit"]');
                if (sendBtn && !sendBtn.disabled) {
                    sendBtn.click();
                } else {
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
