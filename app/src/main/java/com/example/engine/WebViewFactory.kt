package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.isOfficialCubitaHost

data class WebViewCallbacks(
  val onPageStarted: (url: String) -> Unit,
  val onPageFinished: (url: String, title: String) -> Unit,
  val onProgressChanged: (progress: Int) -> Unit,
  val onNavigationStateChanged: (url: String, title: String, canGoBack: Boolean) -> Unit,
  val onRoutesDiscovered: (jsonPayload: String) -> Unit,
  val onLiveStatusUpdated: (status: String, notification: String, hasUnread: Boolean) -> Unit,
  val onSceneChanged: (scene: String) -> Unit = {},
  val onError: (description: String) -> Unit,
  val onExternalUrl: (uri: Uri) -> Unit,
  val onShowFileChooser: (callback: ValueCallback<Array<Uri>>?, params: WebChromeClient.FileChooserParams?) -> Boolean,
  val onEnterFullscreen: (view: View, callback: WebChromeClient.CustomViewCallback) -> Unit,
  val onExitFullscreen: () -> Unit,
  val isOnline: () -> Boolean,
)

object WebViewFactory {
  @SuppressLint("SetJavaScriptEnabled")
  fun createFastWebView(
    context: Context,
    cache: TurboResourceCache,
    callbacks: WebViewCallbacks,
  ): WebView {
    val mainHandler = Handler(Looper.getMainLooper())

    return WebView(context).apply {
      layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      // Keep default layer type inside Compose AndroidView to prevent half-screen / stale frame overlap.
      setLayerType(View.LAYER_TYPE_NONE, null)
      setBackgroundColor(android.graphics.Color.parseColor("#061826"))
      isHorizontalScrollBarEnabled = false
      isVerticalScrollBarEnabled = false
      overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS

      val cookieManager = CookieManager.getInstance()
      cookieManager.setAcceptCookie(true)
      cookieManager.setAcceptThirdPartyCookies(this, true)

      settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = false
        loadsImagesAutomatically = true
        setSupportZoom(false)
        builtInZoomControls = false
        displayZoomControls = false
        textZoom = 100
        mediaPlaybackRequiresUserGesture = false
        javaScriptCanOpenWindowsAutomatically = false
        setSupportMultipleWindows(false)
        allowFileAccess = false
        allowContentAccess = true
        userAgentString = userAgentString.replace("; wv", "")
        cacheMode = WebSettings.LOAD_DEFAULT
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          safeBrowsingEnabled = true
        }
      }

      // Strictly read-only JS bridge for live official game routes, status & notifications
      addJavascriptInterface(
        object {
          @JavascriptInterface
          fun onRoutesDiscovered(jsonPayload: String) {
            mainHandler.post {
              val host = runCatching { Uri.parse(this@apply.url ?: "").host }.getOrNull()
              if (isOfficialCubitaHost(host)) {
                callbacks.onRoutesDiscovered(jsonPayload)
              }
            }
          }

          @JavascriptInterface
          fun onLiveStatus(status: String, notification: String, hasUnread: Boolean) {
            mainHandler.post {
              val host = runCatching { Uri.parse(this@apply.url ?: "").host }.getOrNull()
              if (isOfficialCubitaHost(host)) {
                callbacks.onLiveStatusUpdated(status, notification, hasUnread)
              }
            }
          }

          @JavascriptInterface
          fun onNavigationChanged(url: String, title: String) {
            mainHandler.post {
              val host = runCatching { Uri.parse(url).host }.getOrNull()
              if (isOfficialCubitaHost(host)) {
                callbacks.onNavigationStateChanged(url, title, canGoBack())
                evaluateJavascript(RouteScannerScript.SCAN_JS, null)
              }
            }
          }

          @JavascriptInterface
          fun onSceneChanged(scene: String) {
            mainHandler.post {
              val host = runCatching { Uri.parse(this@apply.url ?: "").host }.getOrNull()
              if (isOfficialCubitaHost(host)) {
                callbacks.onSceneChanged(scene)
              }
            }
          }
        },
        "CubitaBridge",
      )

      webViewClient = object : WebViewClient() {
        override fun shouldInterceptRequest(
          view: WebView,
          request: WebResourceRequest,
        ): WebResourceResponse? {
          return cache.intercept(request, callbacks.isOnline())
            ?: super.shouldInterceptRequest(view, request)
        }

        override fun shouldOverrideUrlLoading(
          view: WebView,
          request: WebResourceRequest,
        ): Boolean {
          val uri = request.url ?: return false
          val scheme = uri.scheme?.lowercase() ?: return true
          if (scheme == "https") {
            val host = uri.host?.lowercase()
            val stayInApp = isOfficialCubitaHost(host) ||
              host?.contains("stripe.com") == true ||
              host?.contains("accounts.google.com") == true ||
              host?.contains("appleid.apple.com") == true ||
              host?.contains("challenges.cloudflare.com") == true
            return if (stayInApp) {
              false
            } else {
              callbacks.onExternalUrl(uri)
              true
            }
          }
          callbacks.onExternalUrl(uri)
          return true
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
          super.onPageStarted(view, url, favicon)
          if (!url.isNullOrBlank()) {
            callbacks.onPageStarted(url)
            callbacks.onNavigationStateChanged(url, view.title.orEmpty(), view.canGoBack())
          }
        }

        override fun onPageFinished(view: WebView, url: String?) {
          super.onPageFinished(view, url)
          val resolvedUrl = url ?: return
          val title = view.title?.takeIf { it.isNotBlank() } ?: "Cubita Life"
          callbacks.onPageFinished(resolvedUrl, title)
          callbacks.onNavigationStateChanged(resolvedUrl, title, view.canGoBack())

          val host = runCatching { Uri.parse(resolvedUrl).host }.getOrNull()
          if (isOfficialCubitaHost(host)) {
            view.evaluateJavascript(RouteScannerScript.PERFORMANCE_BOOST_JS, null)
            mainHandler.postDelayed({
              view.evaluateJavascript(RouteScannerScript.SCAN_JS, null)
            }, 550L)
          }
          CookieManager.getInstance().flush()
        }

        override fun onReceivedError(
          view: WebView,
          request: WebResourceRequest,
          error: WebResourceError,
        ) {
          super.onReceivedError(view, request, error)
          if (request.isForMainFrame) {
            val desc = error.description?.toString().orEmpty().ifBlank { "Error de red" }
            callbacks.onError(desc)
          }
        }

        override fun onReceivedSslError(
          view: WebView,
          handler: SslErrorHandler,
          error: SslError,
        ) {
          handler.cancel()
          callbacks.onError("Certificado SSL no válido")
        }
      }

      webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
          super.onProgressChanged(view, newProgress)
          callbacks.onProgressChanged(newProgress)
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
          super.onReceivedTitle(view, title)
          val url = view?.url ?: return
          callbacks.onNavigationStateChanged(
            url,
            title?.takeIf { it.isNotBlank() } ?: "Cubita Life",
            view.canGoBack(),
          )
        }

        override fun onShowFileChooser(
          webView: WebView?,
          filePathCallback: ValueCallback<Array<Uri>>?,
          fileChooserParams: FileChooserParams?,
        ): Boolean = callbacks.onShowFileChooser(filePathCallback, fileChooserParams)

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
          if (view != null && callback != null) {
            callbacks.onEnterFullscreen(view, callback)
          }
        }

        override fun onHideCustomView() {
          callbacks.onExitFullscreen()
        }
      }
    }
  }
}
