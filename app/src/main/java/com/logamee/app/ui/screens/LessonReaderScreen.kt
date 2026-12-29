package com.logamee.app.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.logamee.app.data.remote.NetworkModule
import org.json.JSONObject

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private const val MOBILE_ENHANCE_JS = """
(function() {
  var STYLE_ID = 'logamee-android-mobile-fix';
  if (!document.getElementById(STYLE_ID)) {
    var style = document.createElement('style');
    style.id = STYLE_ID;
    style.textContent = [
      /* 1. Narrow side margins for wider mobile reading area without constraining layout containers */
      '@media (max-width: 900px) {',
      '  .typora-content, .markdown-body, .jinxiu-markdown {',
      '    padding-left: 12px !important;',
      '    padding-right: 12px !important;',
      '  }',
      '}',
      /* 2. Compact, crisp horizontally scrollable tables */
      'table {',
      '  display: block !important;',
      '  width: 100% !important;',
      '  max-width: 100% !important;',
      '  overflow-x: auto !important;',
      '  -webkit-overflow-scrolling: touch !important;',
      '  table-layout: auto !important;',
      '  border-collapse: collapse !important;',
      '  font-size: 12.5px !important;',
      '  margin: 10px 0 !important;',
      '}',
      'table th, table td {',
      '  min-width: 76px !important;',
      '  max-width: 210px !important;',
      '  white-space: normal !important;',
      '  word-break: break-word !important;',
      '  overflow-wrap: break-word !important;',
      '  vertical-align: top !important;',
      '  padding: 6px 8px !important;',
      '  line-height: 1.48 !important;',
      '}',
      'table th:first-child, table td:first-child {',
      '  min-width: 62px !important;',
      '}',
      'table th {',
      '  white-space: nowrap !important;',
      '  font-size: 12.5px !important;',
      '}',
      'table code {',
      '  font-size: 11.5px !important;',
      '  padding: 1px 4px !important;',
      '}',
      /* 3. Clean code blocks with horizontal scroll instead of broken ASCII wrapping */
      'pre {',
      '  overflow-x: auto !important;',
      '  -webkit-overflow-scrolling: touch !important;',
      '  padding: 10px 12px !important;',
      '  font-size: 12.5px !important;',
      '  line-height: 1.55 !important;',
      '  border-radius: 10px !important;',
      '}',
      'pre code {',
      '  white-space: pre !important;',
      '  font-size: 12.5px !important;',
      '}',
      /* 4. Cleaner video player box */
      'video {',
      '  width: 100% !important;',
      '  max-width: 100% !important;',
      '  border-radius: 10px !important;',
      '  background: #0f172a !important;',
      '}'
    ].join('\n');
    (document.head || document.documentElement).appendChild(style);
  }
  function patchIframes() {
    var iframes = document.querySelectorAll('iframe');
    for (var i = 0; i < iframes.length; i++) {
      var f = iframes[i];
      if (!f.hasAttribute('allowfullscreen')) {
        f.setAttribute('allowfullscreen', 'true');
        f.setAttribute('webkitallowfullscreen', 'true');
      }
      var allow = f.getAttribute('allow') || '';
      if (allow.indexOf('fullscreen') === -1) {
        f.setAttribute('allow', (allow ? allow + '; ' : '') + 'fullscreen; autoplay; encrypted-media');
      }
    }
  }
  function patchReadingPill() {
    if (window.innerWidth > 768) return;
    var els = document.querySelectorAll('div, span, button');
    for (var i = 0; i < els.length; i++) {
      var el = els[i];
      if (!el || el.dataset.lfPillHidden || el.children.length > 3) continue;
      var txt = (el.textContent || '').replace(/\s+/g, '');
      if (txt === '阅读中' || txt === 'Reading' || txt === '阅读计时中') {
        var rect = el.getBoundingClientRect();
        if (rect.top >= 0 && rect.top < 110 && rect.height > 12 && rect.height < 64 && rect.width > 20 && rect.width < 170) {
          el.dataset.lfPillHidden = '1';
          el.style.setProperty('display', 'none', 'important');
        }
      }
    }
  }
  patchIframes();
  patchReadingPill();
  if (!window.__logameeAndroidObserver && document.body) {
    window.__logameeAndroidObserver = new MutationObserver(function() {
      patchIframes();
      patchReadingPill();
    });
    window.__logameeAndroidObserver.observe(document.body, { childList: true, subtree: true });
  }
})();
"""

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LessonReaderScreen(
    title: String,
    targetUrl: String,
    accessToken: String?,
    refreshToken: String?,
    currentUserJson: String?,
    showTopBar: Boolean = true,
    authAlreadySynced: Boolean = false,
    onAuthSynced: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val isLearningPage = remember(targetUrl) { targetUrl.contains("/course-learning/") }
    val transparentPoster = remember { Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888) }

    var loadProgress by remember { mutableIntStateOf(0) }
    var pageTitle by remember(title) { mutableStateOf(title) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    var fullscreenContainer by remember { mutableStateOf<FrameLayout?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val isInPipMode by com.logamee.app.ui.PipVideoController.isInPipMode.collectAsState()
    var pipOverlayButton by remember { mutableStateOf<View?>(null) }

    androidx.compose.runtime.LaunchedEffect(isInPipMode, pipOverlayButton) {
        pipOverlayButton?.visibility = if (isInPipMode) View.GONE else View.VISIBLE
        if (!isInPipMode && fullscreenContainer != null) {
            activity?.let { act ->
                WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    fun exitFullscreen() {
        val decor = activity?.window?.decorView as? ViewGroup
        fullscreenContainer?.let { container ->
            decor?.removeView(container)
        }
        fullscreenContainer = null
        pipOverlayButton = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        com.logamee.app.ui.PipVideoController.setFullscreenVideoActive(activity, false)
        activity?.let { act ->
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.getInsetsController(act.window, act.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.logamee.app.ui.PipVideoController.pipDismissedFlow.collect {
            if (fullscreenContainer != null) {
                exitFullscreen()
            }
        }
    }

    fun enterFullscreen(view: View, callback: WebChromeClient.CustomViewCallback?) {
        if (fullscreenContainer != null) {
            callback?.onCustomViewHidden()
            return
        }
        val act = activity ?: return
        val decor = act.window.decorView as? ViewGroup ?: return
        (view.parent as? ViewGroup)?.removeView(view)

        val container = FrameLayout(act).apply {
            setBackgroundColor(AndroidColor.BLACK)
            addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            if (com.logamee.app.ui.PipVideoController.isPipSupported(act)) {
                val density = act.resources.displayMetrics.density
                val pipBtn = android.widget.TextView(act).apply {
                    text = "画中画"
                    setTextColor(AndroidColor.WHITE)
                    textSize = 12f
                    val padH = (12 * density).toInt()
                    val padV = (6 * density).toInt()
                    setPadding(padH, padV, padH, padV)
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(AndroidColor.argb(150, 15, 23, 42))
                        cornerRadius = 18 * density
                        setStroke((1 * density).toInt(), AndroidColor.argb(90, 255, 255, 255))
                    }
                    setOnClickListener {
                        com.logamee.app.ui.PipVideoController.enterPip(act)
                    }
                }
                val btnParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.TOP or android.view.Gravity.END
                ).apply {
                    topMargin = (20 * density).toInt()
                    marginEnd = (20 * density).toInt()
                }
                addView(pipBtn, btnParams)
                pipOverlayButton = pipBtn
            }
        }
        decor.addView(
            container,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        fullscreenContainer = container
        customViewCallback = callback
        com.logamee.app.ui.PipVideoController.setFullscreenVideoActive(act, true)

        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler(enabled = fullscreenContainer != null || webViewRef?.canGoBack() == true) {
        when {
            fullscreenContainer != null -> exitFullscreen()
            webViewRef?.canGoBack() == true -> {
                val curUrl = webViewRef?.url.orEmpty()
                if (isLearningPage && curUrl.contains("/course-learning/")) {
                    onBack()
                } else {
                    webViewRef?.goBack()
                }
            }
            else -> onBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exitFullscreen()
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
        }
    }

    val bootstrapHtml = remember(targetUrl, accessToken, refreshToken, currentUserJson) {
        val tokensObj = JSONObject().apply {
            put("access_token", accessToken.orEmpty())
            put("refresh_token", refreshToken.orEmpty())
            put("token_type", "bearer")
        }.toString()
        val tokensJsonQuoted = JSONObject.quote(tokensObj)
        val rawTokenQuoted = JSONObject.quote(accessToken.orEmpty())
        val userJsonQuoted = JSONObject.quote(currentUserJson.orEmpty())
        val targetJson = JSONObject.quote(targetUrl)
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width,initial-scale=1">
        </head>
        <body style="margin:0;background:#F5F7FB;font-family:-apple-system,sans-serif;display:flex;align-items:center;justify-content:center;height:100vh;color:#64748B;">
          <div>正在同步登录状态并加载内容…</div>
          <script>
            try {
              var rawTok = $rawTokenQuoted;
              if (rawTok) {
                localStorage.setItem('auth_tokens', $tokensJsonQuoted);
                localStorage.setItem('token', rawTok);
              }
              var userStr = $userJsonQuoted;
              if (userStr) {
                localStorage.setItem('current_user', userStr);
              }
            } catch (e) {}
            try {
              window.location.replace($targetJson);
            } catch (e) {
              window.location.href = $targetJson;
            }
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    var webErrorMessage by remember(targetUrl) { mutableStateOf<String?>(null) }
    var webReloadKey by remember(targetUrl) { mutableIntStateOf(0) }
    var viewerImageUrl by remember { mutableStateOf<String?>(null) }

    val webContent: @Composable (Modifier) -> Unit = { contentModifier ->
        Box(modifier = contentModifier) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (loadProgress in 1..99 && webErrorMessage == null) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier.fillMaxWidth().padding(0.dp)
                    )
                }

                androidx.compose.runtime.key(webReloadKey) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        onRelease = { wv ->
                            if (webViewRef === wv) {
                                webViewRef = null
                            }
                            runCatching {
                                wv.stopLoading()
                                (wv.parent as? ViewGroup)?.removeView(wv)
                                wv.destroy()
                            }
                        },
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setBackgroundColor(AndroidColor.parseColor("#F5F7FB"))
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    mediaPlaybackRequiresUserGesture = false
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                    builtInZoomControls = false
                                    displayZoomControls = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                }

                                addJavascriptInterface(
                                    object {
                                        @android.webkit.JavascriptInterface
                                        fun openImage(url: String?) {
                                            if (url.isNullOrBlank()) return
                                            val trimmed = url.trim()
                                            if (!trimmed.startsWith("https://")) return
                                            post {
                                                val pageUrl = this@apply.url.orEmpty()
                                                if (pageUrl.startsWith(NetworkModule.WEB_BASE_URL)) {
                                                    viewerImageUrl = trimmed
                                                }
                                            }
                                        }
                                    },
                                    "AndroidImageBridge"
                                )

                                webChromeClient = object : WebChromeClient() {
                                    override fun getDefaultVideoPoster(): Bitmap = transparentPoster

                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                    }

                                    override fun onReceivedTitle(view: WebView?, newTitle: String?) {
                                        if (!newTitle.isNullOrBlank() &&
                                            !newTitle.startsWith("http") &&
                                            !newTitle.contains("logamee.com")
                                        ) {
                                            pageTitle = newTitle
                                        }
                                    }

                                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                        if (view != null) {
                                            enterFullscreen(view, callback)
                                        }
                                    }

                                    override fun onHideCustomView() {
                                        exitFullscreen()
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val url = request?.url?.toString() ?: return false
                                        if (isLearningPage && (url.contains("/course-intermediate/") || url.endsWith("/courses"))) {
                                            onBack()
                                            return true
                                        }
                                        if (!url.startsWith("http://") && !url.startsWith("https://")) {
                                            return true
                                        }
                                        val host = request.url?.host.orEmpty().lowercase()
                                        val isInternal = host == "www.logamee.com" ||
                                            host == "logamee.com" ||
                                            host.endsWith(".logamee.com")
                                        if (!isInternal && request.isForMainFrame) {
                                            runCatching {
                                                val intent = android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    request.url
                                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                ctx.startActivity(intent)
                                            }
                                            return true
                                        }
                                        return false
                                    }

                                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                        super.doUpdateVisitedHistory(view, url, isReload)
                                        if (isLearningPage && url != null &&
                                            (url.contains("/course-intermediate/") || url.endsWith("/courses"))
                                        ) {
                                            onBack()
                                        } else if (url != null && url.startsWith(NetworkModule.WEB_BASE_URL)) {
                                            view?.evaluateJavascript(MOBILE_ENHANCE_JS, null)
                                        }
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        super.onPageStarted(view, url, favicon)
                                        webErrorMessage = null
                                        loadProgress = 10
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        if (url != null && url.startsWith(NetworkModule.WEB_BASE_URL)) {
                                            view?.evaluateJavascript(MOBILE_ENHANCE_JS, null)
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: android.webkit.WebResourceError?
                                    ) {
                                        super.onReceivedError(view, request, error)
                                        if (request?.isForMainFrame == true) {
                                            val code = error?.errorCode ?: -1
                                            val desc = error?.description?.toString().orEmpty()
                                            webErrorMessage = "页面加载失败（$desc / $code）"
                                            com.logamee.app.telemetry.BuglyReporter.reportNonFatal(
                                                "WebViewError",
                                                "url=${request.url} code=$code desc=$desc"
                                            )
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: android.webkit.WebResourceResponse?
                                    ) {
                                        super.onReceivedHttpError(view, request, errorResponse)
                                        val status = errorResponse?.statusCode ?: 0
                                        if (request?.isForMainFrame == true && status >= 500) {
                                            webErrorMessage = "服务器响应异常（HTTP $status）"
                                            com.logamee.app.telemetry.BuglyReporter.reportNonFatal(
                                                "WebViewHttpError",
                                                "url=${request.url} status=$status"
                                            )
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: android.webkit.RenderProcessGoneDetail?
                                    ): Boolean {
                                        val crashed = detail?.didCrash() == true
                                        com.logamee.app.telemetry.BuglyReporter.reportNonFatal(
                                            "WebViewRenderGone",
                                            "didCrash=$crashed url=$targetUrl"
                                        )
                                        if (webViewRef === view) {
                                            webViewRef = null
                                        }
                                        runCatching {
                                            (view?.parent as? ViewGroup)?.removeView(view)
                                            view?.destroy()
                                        }
                                        webErrorMessage = "网页渲染进程意外中断，请点击重新加载"
                                        return true
                                    }
                                }

                                webViewRef = this
                                if (!accessToken.isNullOrBlank() && !authAlreadySynced) {
                                    onAuthSynced()
                                    loadDataWithBaseURL(
                                        "${NetworkModule.WEB_BASE_URL}/",
                                        bootstrapHtml,
                                        "text/html",
                                        "utf-8",
                                        null
                                    )
                                } else {
                                    loadUrl(targetUrl)
                                }
                            }
                        }
                    )
                }
            }

            webErrorMessage?.let { errMsg ->
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                    ) {
                        Text(
                            text = "页面未能正常打开",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 8.dp))
                        Text(
                            text = errMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 18.dp))
                        androidx.compose.foundation.layout.Row(
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                        ) {
                            androidx.compose.material3.OutlinedButton(onClick = onBack) {
                                Text("返回")
                            }
                            androidx.compose.material3.Button(
                                onClick = {
                                    webErrorMessage = null
                                    loadProgress = 10
                                    webReloadKey++
                                }
                            ) {
                                Text("重新加载")
                            }
                        }
                    }
                }
            }
        }
    }

    val audiobookState by com.logamee.app.audio.AudiobookController.state.collectAsState()

    viewerImageUrl?.let { imgUrl ->
        com.logamee.app.ui.components.ImageViewerDialog(
            imageUrl = imgUrl,
            onDismiss = { viewerImageUrl = null }
        )
    }

    androidx.compose.runtime.LaunchedEffect(loadProgress) {
        if (loadProgress >= 85) {
            val hookImgJs = """
                (function() {
                  if (window.__lfImgHooked) return;
                  window.__lfImgHooked = true;
                  document.addEventListener('click', function(e) {
                    var t = e.target;
                    if (!t || t.tagName !== 'IMG') return;
                    if (!t.closest('.typora-content, .markdown-body, .jinxiu-markdown, article, main')) return;
                    var src = t.currentSrc || t.src;
                    if (!src || src.indexOf('data:') === 0) return;
                    if (window.AndroidImageBridge && window.AndroidImageBridge.openImage) {
                      e.preventDefault();
                      e.stopPropagation();
                      window.AndroidImageBridge.openImage(src);
                    }
                  }, true);
                })();
            """.trimIndent()
            webViewRef?.evaluateJavascript(hookImgJs, null)
        }
    }

    androidx.compose.runtime.LaunchedEffect(
        audiobookState.currentDomIndex,
        audiobookState.autoScroll,
        audiobookState.isPlaying,
        audiobookState.sourceUrl
    ) {
        val domIdx = audiobookState.currentDomIndex
        if (domIdx != null &&
            audiobookState.autoScroll &&
            audiobookState.isPlaying &&
            audiobookState.sourceUrl == targetUrl
        ) {
            val scrollJs = """
                (function() {
                  var prev = document.querySelectorAll('.lf-tts-active');
                  for (var i = 0; i < prev.length; i++) {
                    prev[i].classList.remove('lf-tts-active');
                    prev[i].style.backgroundColor = '';
                    prev[i].style.borderRadius = '';
                  }
                  var el = document.querySelector('[data-lf-tts-idx="$domIdx"]');
                  if (el) {
                    el.classList.add('lf-tts-active');
                    el.style.backgroundColor = 'rgba(38, 71, 131, 0.10)';
                    el.style.borderRadius = '6px';
                    el.scrollIntoView({ behavior: 'smooth', block: 'center' });
                  }
                })();
            """.trimIndent()
            webViewRef?.evaluateJavascript(scrollJs, null)
        }
    }

    fun startWebViewAudiobook() {
        if (loadProgress < 100) {
            android.widget.Toast.makeText(context, "页面加载中，请稍后再试", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val wv = webViewRef ?: return
        val js = """
            (function() {
              var root = document.querySelector('.typora-content, .markdown-body, .jinxiu-markdown, article, main');
              if (!root) return JSON.stringify([]);
              var nodes = root.querySelectorAll('h1, h2, h3, h4, p, li, blockquote');
              var out = [];
              var idx = 0;
              var loadingRe = /^(加载中|正在加载|请稍候|验证中|登录中|loading|阅读中)[\.\s…]*$/i;
              for (var i = 0; i < nodes.length; i++) {
                var el = nodes[i];
                if (el.closest('pre, code, table, nav, button, header, footer, aside')) continue;
                var txt = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
                if (txt.length >= 2 && !loadingRe.test(txt)) {
                  el.setAttribute('data-lf-tts-idx', String(idx));
                  out.push(txt);
                  idx++;
                }
              }
              return JSON.stringify(out);
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { rawJson ->
            val parsed = runCatching {
                val unquoted = org.json.JSONTokener(rawJson).nextValue()?.toString().orEmpty()
                val arr = org.json.JSONArray(unquoted)
                List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
            }.getOrDefault(emptyList())
            if (parsed.isEmpty()) {
                android.widget.Toast.makeText(context, "正文仍在加载中，请稍后再试", android.widget.Toast.LENGTH_SHORT).show()
                return@evaluateJavascript
            }
            val lessonMatch = Regex("/course-learning/(\\d+)/(\\d+)").find(targetUrl)
            val realRoute = if (lessonMatch != null) {
                "lesson/${lessonMatch.groupValues[1]}/${lessonMatch.groupValues[2]}"
            } else {
                null
            }
            com.logamee.app.audio.AudiobookController.start(
                context = context,
                title = pageTitle,
                rawParagraphs = parsed,
                sourceRoute = realRoute,
                sourceUrl = targetUrl
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (showTopBar) {
            Scaffold(
                topBar = {
                    Column {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                                }
                            },
                            title = {
                                Text(
                                    text = pageTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            },
                            actions = {
                                IconButton(onClick = { webViewRef?.reload() }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "刷新")
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            ) { innerPadding ->
                webContent(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        } else {
            // Single clean header: let the learning page's own bar sit directly below the status bar
            webContent(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            )
        }

        if (isLearningPage && loadProgress >= 100 && !audiobookState.isVisible) {
            androidx.compose.material3.SmallFloatingActionButton(
                onClick = { startWebViewAudiobook() },
                containerColor = com.logamee.app.ui.theme.LogicBlue,
                contentColor = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 22.dp)
            ) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Default.Headphones,
                    contentDescription = "听书朗读"
                )
            }
        }
    }
}
