package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.core.configureAppCheck
import com.example.data.ai.KyushuAiService
import com.example.data.ai.RecognizeHints
import com.example.ui.theme.KyushuRailTheme
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)
        setContent {
            KyushuRailTheme {
                KyushuPureWebContainer()
            }
        }
    }
}

private class KyushuHostAiBridge(
    private val webView: WebView,
    private val scope: CoroutineScope,
    private val aiService: KyushuAiService = KyushuAiService()
) {
    @JavascriptInterface
    fun askText(reqId: String, systemPrompt: String, userPrompt: String) {
        scope.launch(Dispatchers.IO) {
            try {
                val model = Firebase.ai.generativeModel(
                    modelName = "gemini-3.8-flash",
                    systemInstruction = content { text(systemPrompt) }
                )
                val response = withTimeout(45_000L) {
                    model.generateContent(userPrompt)
                }
                val text = response.text?.trim().orEmpty()
                if (text.isBlank()) {
                    dispatchResult(reqId, false, "AI 未回傳任何文字內容。")
                } else {
                    dispatchResult(reqId, true, text)
                }
            } catch (e: Exception) {
                dispatchResult(reqId, false, e.message ?: "AI 服務異常")
            }
        }
    }

    @JavascriptInterface
    fun recognizeTrain(reqId: String, base64Jpeg: String, hintsJson: String) {
        scope.launch(Dispatchers.IO) {
            try {
                val bytes = Base64.decode(base64Jpeg, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalArgumentException("影像解碼失敗")
                val hintObj = try {
                    JSONObject(hintsJson)
                } catch (_: Exception) {
                    JSONObject()
                }
                val hints = RecognizeHints(
                    region = "日本九州",
                    suspectedLine = hintObj.optString("suspectedLine", ""),
                    excludedModels = hintObj.optString("excludedModels", ""),
                    extraNotes = hintObj.optString("extraNotes", "")
                )
                val result = aiService.recognizeTrain(bitmap, hints).getOrThrow()
                val out = JSONObject().apply {
                    put("trainKey", result.trainKey)
                    put("trainModel", result.trainModel)
                    put("series", result.series)
                    put("operatorName", result.operatorName)
                    put("confidence", result.confidence)
                    put("kyushuRelevant", result.kyushuRelevant)
                    put("summary", result.summary)
                    put("routeProbabilities", JSONArray().apply {
                        result.routeProbabilities.forEach { rp ->
                            put(JSONObject().apply {
                                put("routeName", rp.routeName)
                                put("probability", rp.probability)
                            })
                        }
                    })
                    put("highlights", JSONArray().apply {
                        result.highlights.forEach { put(it) }
                    })
                }
                dispatchResult(reqId, true, out.toString())
            } catch (e: Exception) {
                dispatchResult(reqId, false, e.message ?: "列車影像辨識失敗")
            }
        }
    }

    private fun dispatchResult(reqId: String, ok: Boolean, payload: String) {
        val safeReq = JSONObject.quote(reqId)
        val safePayload = JSONObject.quote(payload)
        webView.post {
            webView.evaluateJavascript(
                "window.__onHostAiResult && window.__onHostAiResult($safeReq, $ok, $safePayload);",
                null
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun KyushuPureWebContainer() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingAcceptTypes by remember { mutableStateOf(arrayOf("image/*", "video/*")) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback
        filePathCallback = null
        if (callback == null) return@rememberLauncherForActivityResult

        val uris = mutableListOf<Uri>()
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            if (data?.clipData != null) {
                for (i in 0 until data.clipData!!.itemCount) {
                    uris.add(data.clipData!!.getItemAt(i).uri)
                }
            } else if (data?.data != null) {
                uris.add(data.data!!)
            } else if (pendingCameraUri != null) {
                uris.add(pendingCameraUri!!)
            }
        }
        pendingCameraUri = null
        callback.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
    }

    fun launchChooserIntent(includeCamera: Boolean) {
        val contentIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                if (pendingAcceptTypes.any { it.contains("video") }) {
                    arrayOf("image/*", "video/*")
                } else {
                    arrayOf("image/*")
                }
            )
        }
        val extraIntents = mutableListOf<Intent>()
        if (includeCamera && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            try {
                val photoFile = File.createTempFile("kyushu_train_", ".jpg", context.cacheDir)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    photoFile
                )
                pendingCameraUri = uri
                extraIntents.add(
                    Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                        putExtra(MediaStore.EXTRA_OUTPUT, uri)
                        addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    }
                )
            } catch (_: Exception) {
                pendingCameraUri = null
            }
        } else {
            pendingCameraUri = null
        }

        val chooser = Intent(Intent.ACTION_CHOOSER).apply {
            putExtra(Intent.EXTRA_INTENT, contentIntent)
            putExtra(Intent.EXTRA_TITLE, "選擇列車照片 / 影片或啟用相機")
            if (extraIntents.isNotEmpty()) {
                putExtra(Intent.EXTRA_INITIAL_INTENTS, extraIntents.toTypedArray())
            }
        }
        fileChooserLauncher.launch(chooser)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        launchChooserIntent(includeCamera = granted)
    }

    BackHandler(enabled = webViewRef?.canGoBack() == true) {
        webViewRef?.goBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            filePathCallback?.onReceiveValue(null)
            filePathCallback = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        allowFileAccess = true
                        allowFileAccessFromFileURLs = true
                        allowUniversalAccessFromFileURLs = false
                        cacheMode = WebSettings.LOAD_DEFAULT
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        setSupportZoom(false)
                    }
                    addJavascriptInterface(KyushuHostAiBridge(this, scope), "KyushuHostAi")
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val url = request?.url?.toString().orEmpty()
                            return if (url.startsWith("file:///android_asset/")) {
                                false
                            } else if (url.startsWith("http://") || url.startsWith("https://")) {
                                try {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                } catch (_: Exception) {
                                }
                                true
                            } else {
                                true
                            }
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowFileChooser(
                            webView: WebView?,
                            callback: ValueCallback<Array<Uri>>?,
                            params: FileChooserParams?
                        ): Boolean {
                            filePathCallback?.onReceiveValue(null)
                            filePathCallback = callback
                            pendingAcceptTypes = params?.acceptTypes ?: arrayOf("image/*", "video/*")
                            val wantsCamera = params?.isCaptureEnabled == true ||
                                pendingAcceptTypes.any { it.contains("image") }
                            if (wantsCamera && ContextCompat.checkSelfPermission(
                                    ctx,
                                    Manifest.permission.CAMERA
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            } else {
                                launchChooserIntent(includeCamera = wantsCamera)
                            }
                            return true
                        }
                    }
                    loadUrl("file:///android_asset/web/index.html")
                    webViewRef = this
                }
            }
        )
    }
}
