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
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
      'table {',
      '  display: block !important;',
      '  width: 100% !important;',
      '  max-width: 100% !important;',
      '  overflow-x: auto !important;',
      '  -webkit-overflow-scrolling: touch !important;',
      '  table-layout: auto !important;',
      '  border-collapse: collapse !important;',
      '  font-size: 14px !important;',
      '}',
      'table th, table td {',
      '  min-width: 120px !important;',
      '  max-width: 280px !important;',
      '  white-space: normal !important;',
      '  word-break: break-word !important;',
      '  overflow-wrap: break-word !important;',
      '  vertical-align: top !important;',
      '  padding: 10px 12px !important;',
      '  line-height: 1.65 !important;',
      '}',
      'table th:first-child, table td:first-child {',
      '  min-width: 88px !important;',
      '}',
      'table th {',
      '  white-space: nowrap !important;',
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
  patchIframes();
  if (!window.__logameeAndroidObserver && document.body) {
    window.__logameeAndroidObserver = new MutationObserver(function() {
      patchIframes();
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
    authAlreadySynced: Boolean = false,
    onAuthSynced: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var loadProgress by remember { mutableIntStateOf(0) }
    var pageTitle by remember(title) { mutableStateOf(title) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    var fullscreenContainer by remember { mutableStateOf<FrameLayout?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    fun exitFullscreen() {
        val decor = activity?.window?.decorView as? ViewGroup
        fullscreenContainer?.let { container ->
            decor?.removeView(container)
        }
        fullscreenContainer = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        activity?.let { act ->
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.getInsetsController(act.window, act.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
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

        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler(enabled = fullscreenContainer != null || webViewRef?.canGoBack() == true) {
        when {
            fullscreenContainer != null -> exitFullscreen()
            webViewRef?.canGoBack() == true -> webViewRef?.goBack()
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
            window.location.replace($targetJson);
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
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

                            webChromeClient = object : WebChromeClient() {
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
                                    return !url.startsWith("http://") && !url.startsWith("https://")
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    loadProgress = 10
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (url != null && url.startsWith(NetworkModule.WEB_BASE_URL)) {
                                        view?.evaluateJavascript(MOBILE_ENHANCE_JS, null)
                                    }
                                }
                            }

                            webViewRef = this
                            if (!accessToken.isNullOrBlank() && !authAlreadySynced) {
                                onAuthSynced()
                                loadDataWithBaseURL(
                                    NetworkModule.WEB_BASE_URL,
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
    }
}
