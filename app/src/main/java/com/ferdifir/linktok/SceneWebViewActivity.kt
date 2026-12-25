package com.ferdifir.linktok

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.ValueCallback
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.google.android.material.button.MaterialButton
import java.util.ArrayDeque
import java.util.Locale

/**
 * Viewer scene di dalam aplikasi (WebView) — satu-satunya cara membuka
 * halaman `/scene/` maupun halaman tes dari LinkTok. Tujuannya menjalankan
 * halaman tetap di dalam proses LinkTok yang sedang tampil di layar, sehingga:
 *
 * - WebSocket ke server lokal tetap hidup tanpa bergantung pada Chrome,
 * - halaman tampil full-bleed (immersive, portrait) dan ikut ter-capture
 *   screen share TikTok,
 * - `speechSynthesis` yang tidak ada di Android WebView dijembatani ke
 *   `TextToSpeech` native lewat shim document-start + JS bridge.
 *
 * Hanya URL loopback (`127.0.0.1`/`localhost`) pada port server LinkTok yang
 * boleh dimuat; navigasi ke host lain diblokir.
 */
class SceneWebViewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_URL = "scene_url"
        private const val TAG = "SceneWebView"
        private const val MAX_TTS_CHARS = 4000
        private const val MAX_PENDING_SPEECH = 8
        private const val BRIDGE_NAME = "LinkTokTts"
        private const val REQUEST_WEB_CAPTURE_PERMISSIONS = 4101

        /** URL halaman scene untuk port server yang sedang aktif. */
        fun sceneUrl(port: String): String = "http://127.0.0.1:$port/scene/"

        fun intentFor(context: android.content.Context, url: String): Intent =
            Intent(context, SceneWebViewActivity::class.java).putExtra(EXTRA_URL, url)
    }

    private lateinit var root: FrameLayout
    private lateinit var webView: WebView
    private lateinit var errorView: View
    private lateinit var errorText: TextView
    private lateinit var retryButton: MaterialButton

    private val handler = Handler(Looper.getMainLooper())
    private var allowedPort = -1
    private var shimFallback = false
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var pendingPermissionRequest: PermissionRequest? = null
    private var pendingFileChooserCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            deliverFileChooserResult(result)
        }

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsFailed = false
    private val pendingSpeech = ArrayDeque<TtsRequest>()

    private data class TtsRequest(
        val id: String,
        val text: String,
        val lang: String,
        val rate: Float,
        val pitch: Float,
    )

    private val backCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            when {
                customView != null -> hideCustomView()
                ::webView.isInitialized && webView.canGoBack() -> webView.goBack()
                else -> finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, backCallback)

        val rawUrl = intent.getStringExtra(EXTRA_URL).orEmpty()
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull()
        val host = uri?.host?.lowercase()
        if (uri == null || uri.scheme != "http" || (host != "127.0.0.1" && host != "localhost") ||
            uri.port <= 0
        ) {
            Log.w(TAG, "URL scene tidak valid: $rawUrl")
            finish()
            return
        }
        allowedPort = uri.port

        // Full-bleed: gambar sampai ke balik status bar / navigation bar dan
        // area cutout, lalu sembunyikan system bar dalam mode immersive.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attrs = window.attributes
            attrs.layoutInDisplayCutoutMode =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            window.attributes = attrs
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        setContentView(R.layout.activity_scene_webview)
        root = findViewById(R.id.webview_root)
        webView = findViewById(R.id.scene_webview)
        errorView = findViewById(R.id.webview_error)
        errorText = findViewById(R.id.webview_error_text)
        retryButton = findViewById(R.id.webview_retry)

        retryButton.setOnClickListener {
            errorView.visibility = View.GONE
            webView.loadUrl(uri.toString())
        }

        setupTts()
        configureWebView()
        installTtsShim()
        webView.loadUrl(uri.toString())
        window.decorView.post { applyImmersive() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    override fun onDestroy() {
        runCatching { pendingPermissionRequest?.deny() }
        pendingPermissionRequest = null
        pendingFileChooserCallback?.onReceiveValue(null)
        pendingFileChooserCallback = null
        handler.removeCallbacksAndMessages(null)
        pendingSpeech.clear()
        ttsReady = false
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        if (::webView.isInitialized) {
            webView.stopLoading()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
        super.onDestroy()
    }

    // -- WebView ------------------------------------------------------------

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        val debugBuild = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        // CDP untuk verifikasi debug build saja; build rilis tidak membuka
        // socket webview_devtools_remote.
        WebView.setWebContentsDebuggingEnabled(debugBuild)

        webView.setBackgroundColor(Color.BLACK)
        val s = webView.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.javaScriptCanOpenWindowsAutomatically = false
        s.setSupportMultipleWindows(false)
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.setSupportZoom(false)
        s.builtInZoomControls = false
        s.displayZoomControls = false
        s.useWideViewPort = true
        s.loadWithOverviewMode = false
        s.cacheMode = WebSettings.LOAD_DEFAULT
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.safeBrowsingEnabled = true

        webView.addJavascriptInterface(TtsBridge(), BRIDGE_NAME)

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val target = request.url ?: return true
                return !isAllowedUrl(target)
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                errorView.visibility = View.GONE
                if (shimFallback) view.evaluateJavascript(TTS_SHIM, null)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (!request.isForMainFrame) return
                showError(error.description?.toString().orEmpty().ifBlank { "Gagal memuat halaman" })
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse,
            ) {
                if (!request.isForMainFrame) return
                showError("Server scene membalas HTTP ${errorResponse.statusCode}")
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) {
                    callback?.onCustomViewHidden()
                    return
                }
                showCustomView(view, callback)
            }

            override fun onHideCustomView() {
                hideCustomView()
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request ?: return
                handleWebPermissionRequest(request)
            }

            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams,
            ): Boolean {
                pendingFileChooserCallback?.onReceiveValue(null)
                pendingFileChooserCallback = filePathCallback
                return try {
                    fileChooserLauncher.launch(fileChooserParams.createIntent())
                    true
                } catch (e: ActivityNotFoundException) {
                    pendingFileChooserCallback = null
                    filePathCallback.onReceiveValue(null)
                    Log.w(TAG, "Tidak ada aplikasi pemilih file", e)
                    false
                }
            }
        }
    }

    private fun deliverFileChooserResult(result: ActivityResult) {
        val callback = pendingFileChooserCallback ?: return
        pendingFileChooserCallback = null
        val data = result.data
        if (result.resultCode != Activity.RESULT_OK || data == null) {
            callback.onReceiveValue(null)
            return
        }
        val uris = mutableListOf<Uri>()
        val clip = data.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
        } else {
            data.data?.let { uris.add(it) }
        }
        callback.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
    }

    /**
     * Halaman scene boleh meminta kamera/mikrofon (getUserMedia) setelah izin
     * runtime Android diberikan. Permintaan hanya dilayani dari origin
     * loopback server LinkTok dan resource yang didukung.
     */
    private fun handleWebPermissionRequest(request: PermissionRequest) {
        val origin = request.origin
        if (origin == null || !isAllowedUrl(origin)) {
            Log.w(TAG, "Permintaan kamera/mikrofon dari origin tidak dikenal: $origin")
            request.deny()
            return
        }
        val resources = request.resources
        val missing = missingCapturePermissions(resources)
        if (missing.isEmpty()) {
            val grantable = grantableCaptureResources(resources)
            if (grantable.isEmpty()) request.deny() else request.grant(grantable)
            return
        }
        pendingPermissionRequest?.deny()
        pendingPermissionRequest = request
        ActivityCompat.requestPermissions(this, missing, REQUEST_WEB_CAPTURE_PERMISSIONS)
    }

    private fun permissionForResource(resource: String): String? = when (resource) {
        PermissionRequest.RESOURCE_VIDEO_CAPTURE -> Manifest.permission.CAMERA
        PermissionRequest.RESOURCE_AUDIO_CAPTURE -> Manifest.permission.RECORD_AUDIO
        else -> null
    }

    private fun missingCapturePermissions(resources: Array<String>): Array<String> =
        resources.mapNotNull { permissionForResource(it) }
            .distinct()
            .filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            .toTypedArray()

    private fun grantableCaptureResources(resources: Array<String>): Array<String> =
        resources.filter { resource ->
            val permission = permissionForResource(resource) ?: return@filter false
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }.toTypedArray()

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_WEB_CAPTURE_PERMISSIONS) return
        val request = pendingPermissionRequest
        pendingPermissionRequest = null
        if (request == null) return
        val grantable = grantableCaptureResources(request.resources)
        if (grantable.isEmpty()) request.deny() else request.grant(grantable)
    }

    private fun isAllowedUrl(uri: Uri): Boolean {
        if (uri.toString() == "about:blank") return true
        if (uri.scheme != "http") return false
        val host = uri.host?.lowercase() ?: return false
        if (host != "127.0.0.1" && host != "localhost") return false
        return uri.port == allowedPort
    }

    private fun showError(message: String) {
        errorText.text = message
        errorView.visibility = View.VISIBLE
    }

    // -- fullscreen & immersive ---------------------------------------------

    private fun applyImmersive() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun showCustomView(view: View, callback: WebChromeClient.CustomViewCallback?) {
        if (customView != null) {
            callback?.onCustomViewHidden()
            return
        }
        customView = view
        customViewCallback = callback
        root.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        webView.visibility = View.INVISIBLE
        applyImmersive()
    }

    private fun hideCustomView() {
        val view = customView ?: return
        (view.parent as? ViewGroup)?.removeView(view)
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        if (::webView.isInitialized) webView.visibility = View.VISIBLE
        applyImmersive()
    }

    // -- TTS native + shim speechSynthesis ----------------------------------

    private fun setupTts() {
        tts = TextToSpeech(applicationContext) { status ->
            handler.post { onTtsInit(status) }
        }
    }

    private fun onTtsInit(status: Int) {
        if (isFinishing || isDestroyed) return
        if (status != TextToSpeech.SUCCESS) {
            ttsFailed = true
            failPendingSpeech()
            return
        }
        val engine = tts ?: run {
            ttsFailed = true
            failPendingSpeech()
            return
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.setSpeechRate(1f)
        engine.setPitch(1f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                notifyTts(utteranceId, "start")
            }

            override fun onDone(utteranceId: String?) {
                notifyTts(utteranceId, "end")
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                notifyTts(utteranceId, "cancel")
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                notifyTts(utteranceId, "error")
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                notifyTts(utteranceId, "error")
            }
        })
        ttsReady = true
        flushPendingSpeech()
    }

    private fun notifyTts(id: String?, kind: String) {
        if (id.isNullOrEmpty()) return
        handler.post {
            if (isFinishing || isDestroyed || !::webView.isInitialized) return@post
            val script = "window.__linktokTtsEvent && window.__linktokTtsEvent(" +
                jsQuote(id) + "," + jsQuote(kind) + ")"
            webView.evaluateJavascript(script, null)
        }
    }

    private fun jsQuote(value: String): String = "'" +
        value.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ") + "'"

    private fun enqueueSpeech(req: TtsRequest) {
        if (ttsFailed) {
            notifyTts(req.id, "error")
            return
        }
        if (!ttsReady) {
            if (pendingSpeech.size >= MAX_PENDING_SPEECH) {
                notifyTts(req.id, "error")
                return
            }
            pendingSpeech.addLast(req)
            return
        }
        speakNow(req)
    }

    private fun flushPendingSpeech() {
        while (pendingSpeech.isNotEmpty()) {
            speakNow(pendingSpeech.removeFirst())
        }
    }

    private fun failPendingSpeech() {
        while (pendingSpeech.isNotEmpty()) {
            notifyTts(pendingSpeech.removeFirst().id, "error")
        }
    }

    private fun speakNow(req: TtsRequest) {
        val engine = tts
        if (engine == null) {
            notifyTts(req.id, "error")
            return
        }
        val requested = Locale.forLanguageTag(req.lang.ifBlank { "id-ID" })
        var langResult = runCatching { engine.setLanguage(requested) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            val fallback = Locale.forLanguageTag("id-ID")
            if (fallback != requested) {
                langResult = runCatching { engine.setLanguage(fallback) }
                    .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            }
            if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                langResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                runCatching { engine.setLanguage(Locale.getDefault()) }
            }
        }
        engine.setSpeechRate(req.rate)
        engine.setPitch(req.pitch)
        val result = engine.speak(req.text, TextToSpeech.QUEUE_ADD, null, req.id)
        if (result != TextToSpeech.SUCCESS) notifyTts(req.id, "error")
    }

    private inner class TtsBridge {
        @JavascriptInterface
        fun speak(id: String?, text: String?, lang: String?, rate: Float, pitch: Float) {
            val safeId = id?.take(64)?.takeIf { it.isNotEmpty() } ?: return
            val safeText = text?.trim()?.take(MAX_TTS_CHARS).orEmpty()
            if (safeText.isEmpty()) {
                handler.post { notifyTts(safeId, "end") }
                return
            }
            val req = TtsRequest(
                id = safeId,
                text = safeText,
                lang = lang?.take(16)?.ifBlank { "id-ID" } ?: "id-ID",
                rate = sanitize(rate, 0.5f, 2f),
                pitch = sanitize(pitch, 0.5f, 2f),
            )
            handler.post { enqueueSpeech(req) }
        }

        @JavascriptInterface
        fun cancel() {
            handler.post {
                pendingSpeech.clear()
                runCatching { tts?.stop() }
            }
        }

        private fun sanitize(value: Float, min: Float, max: Float): Float =
            if (value.isFinite()) value.coerceIn(min, max) else 1f
    }

    private fun installTtsShim() {
        val origins = setOf("http://127.0.0.1:$allowedPort", "http://localhost:$allowedPort")
        val installed = runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(webView, TTS_SHIM, origins)
                true
            } else {
                false
            }
        }.getOrElse {
            Log.w(TAG, "Document-start script tidak tersedia", it)
            false
        }
        shimFallback = !installed
        if (shimFallback) webView.evaluateJavascript(TTS_SHIM, null)
    }
}

/**
 * Shim `speechSynthesis`/`SpeechSynthesisUtterance` minimal di atas bridge
 * `LinkTokTts`. Dijalankan sebelum skrip halaman (document-start) supaya
 * `SpeechService` scene melihat API yang tersedia dan benar-benar bersuara.
 * Semua karakter `$` dihindari karena string Kotlin mentah.
 */
private const val TTS_SHIM = """
(function () {
  if (window.__linktokTtsShim) return;
  window.__linktokTtsShim = true;
  var bridge = window.LinkTokTts;
  if (!bridge) return;
  var seq = 0;
  var pending = {};
  var speakingId = null;
  var listeners = {};
  var voices = [{
    name: 'Android Text-to-Speech',
    lang: 'id-ID',
    voiceURI: 'android-tts-id-ID',
    localService: true,
    'default': true
  }];
  function Utterance(text) {
    this.text = text == null ? '' : String(text);
    this.lang = 'id-ID';
    this.rate = 1;
    this.pitch = 1;
    this.volume = 1;
    this.voice = null;
    this.onstart = null;
    this.onend = null;
    this.onerror = null;
    this.onpause = null;
    this.onresume = null;
    this.onboundary = null;
    this._listeners = {};
  }
  Utterance.prototype.addEventListener = function (type, fn) {
    if (typeof fn !== 'function') return;
    var list = this._listeners[type] || (this._listeners[type] = []);
    if (list.indexOf(fn) < 0) list.push(fn);
  };
  Utterance.prototype.removeEventListener = function (type, fn) {
    var list = this._listeners[type];
    if (!list) return;
    var i = list.indexOf(fn);
    if (i >= 0) list.splice(i, 1);
  };
  Utterance.prototype.dispatchEvent = function (event) {
    if (event && event.type) fire(this, event.type, event);
    return true;
  };
  function fire(u, type, event) {
    var ev = event || { type: type, utterance: u, charIndex: 0, charLength: 0, elapsedTime: 0, name: '' };
    var handler = u['on' + type];
    if (typeof handler === 'function') {
      try { handler.call(u, ev); } catch (e) {}
    }
    var list = u._listeners && u._listeners[type];
    if (list) {
      for (var i = 0; i < list.length; i++) {
        try { list[i].call(u, ev); } catch (e2) {}
      }
    }
  }
  function firstPendingId() {
    var keys = Object.keys(pending);
    return keys.length ? keys[0] : null;
  }
  function emit(type) {
    var list = listeners[type];
    var ev = { type: type };
    if (list) {
      for (var i = 0; i < list.length; i++) {
        try { list[i].call(synth, ev); } catch (e) {}
      }
    }
    if (type === 'voiceschanged' && typeof synth.onvoiceschanged === 'function') {
      try { synth.onvoiceschanged.call(synth, ev); } catch (e2) {}
    }
  }
  window.__linktokTtsEvent = function (id, kind) {
    var u = pending[id];
    if (!u) return;
    if (kind === 'start') {
      fire(u, 'start');
      return;
    }
    delete pending[id];
    if (speakingId === id) {
      speakingId = firstPendingId();
      if (speakingId) fire(pending[speakingId], 'start');
    }
    if (kind === 'end') {
      fire(u, 'end');
    } else {
      fire(u, 'error', {
        type: 'error',
        utterance: u,
        error: kind === 'cancel' ? 'interrupted' : 'synthesis-failed'
      });
    }
  };
  var synth = {
    get speaking() { return speakingId !== null; },
    get pending() { return Object.keys(pending).length > 0; },
    get paused() { return false; },
    getVoices: function () { return voices.slice(); },
    speak: function (u) {
      if (!(u instanceof Utterance)) u = new Utterance(u);
      var id = 'u' + (++seq);
      pending[id] = u;
      if (speakingId === null) speakingId = id;
      try {
        bridge.speak(id, u.text, u.lang || 'id-ID', Number(u.rate) || 1, Number(u.pitch) || 1);
      } catch (e) {
        window.setTimeout(function () { window.__linktokTtsEvent(id, 'error'); }, 0);
      }
    },
    cancel: function () {
      var ids = Object.keys(pending);
      var canceled = [];
      for (var i = 0; i < ids.length; i++) canceled.push(pending[ids[i]]);
      pending = {};
      speakingId = null;
      try { bridge.cancel(); } catch (e) {}
      for (var j = 0; j < canceled.length; j++) {
        fire(canceled[j], 'error', {
          type: 'error',
          utterance: canceled[j],
          error: 'interrupted'
        });
      }
    },
    pause: function () {},
    resume: function () {},
    addEventListener: function (type, fn) {
      if (typeof fn !== 'function') return;
      var list = listeners[type] || (listeners[type] = []);
      if (list.indexOf(fn) < 0) list.push(fn);
    },
    removeEventListener: function (type, fn) {
      var list = listeners[type];
      if (!list) return;
      var i = list.indexOf(fn);
      if (i >= 0) list.splice(i, 1);
    },
    onvoiceschanged: null
  };
  try {
    Object.defineProperty(window, 'speechSynthesis', {
      value: synth,
      configurable: true,
      enumerable: true
    });
  } catch (e) {
    try { window.speechSynthesis = synth; } catch (e2) {}
  }
  try {
    Object.defineProperty(window, 'SpeechSynthesisUtterance', {
      value: Utterance,
      configurable: true,
      enumerable: true,
      writable: true
    });
  } catch (e3) {
    window.SpeechSynthesisUtterance = Utterance;
  }
  window.setTimeout(function () { emit('voiceschanged'); }, 0);
})();
"""
