package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.RouteScannerScript
import com.example.engine.WebViewCallbacks
import com.example.engine.WebViewFactory
import com.example.ui.MainBrowserViewModel
import com.example.ui.components.BooksOverlay
import com.example.ui.components.CalculatorOverlay
import com.example.ui.components.FloatingMenuPanel
import com.example.ui.components.FloatingSafariBarOverlay
import com.example.ui.components.OfflineOverlay
import com.example.ui.components.StatusExtrasPanel
import com.example.ui.components.YouTubePlayerOverlay
import com.example.ui.theme.CubitaGoTheme
import com.example.ui.theme.HavanaDeepNavy

class MainActivity : ComponentActivity() {
  private val viewModel: MainBrowserViewModel by viewModels()
  private var activeWebView: WebView? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    enterImmersiveFullscreen()

    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      CubitaGoTheme(
        accentPreset = uiState.layout.accentPreset,
        glassOpacity = uiState.layout.glassOpacity,
      ) {
        CubitaGoApp(
          viewModel = viewModel,
          onWebViewCreated = { activeWebView = it },
          onOpenExternal = { uri ->
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
          },
        )
      }
    }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) enterImmersiveFullscreen()
  }

  private fun enterImmersiveFullscreen() {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }

  override fun onPause() {
    activeWebView?.evaluateJavascript("if(window.__cubitaSetPaused) window.__cubitaSetPaused(true);", null)
    activeWebView?.onPause()
    CookieManager.getInstance().flush()
    super.onPause()
  }

  override fun onResume() {
    super.onResume()
    activeWebView?.onResume()
    activeWebView?.evaluateJavascript("if(window.__cubitaSetPaused) window.__cubitaSetPaused(false);", null)
    enterImmersiveFullscreen()
  }

  override fun onDestroy() {
    activeWebView?.destroy()
    activeWebView = null
    super.onDestroy()
  }
}

@Composable
private fun CubitaGoApp(
  viewModel: MainBrowserViewModel,
  onWebViewCreated: (WebView) -> Unit,
  onOpenExternal: (Uri) -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  var webViewRef by remember { mutableStateOf<WebView?>(null) }

  var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
  val filePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetMultipleContents(),
  ) { uris ->
    fileUploadCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
    fileUploadCallback = null
  }

  var customVideoView by remember { mutableStateOf<View?>(null) }
  var customVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

  // Silent battery saver: pause game DOM observer whenever full overlays cover the screen
  val isOverlayCovering = uiState.isYouTubePickerOpen ||
    uiState.isBooksOpen || uiState.isCalculatorOpen
  LaunchedEffect(isOverlayCovering, webViewRef) {
    webViewRef?.evaluateJavascript(
      "if(window.__cubitaSetPaused) window.__cubitaSetPaused($isOverlayCovering);",
      null,
    )
  }

  BackHandler(
    enabled = uiState.isCalculatorOpen ||
      uiState.isBooksOpen ||
      uiState.isYouTubePickerOpen ||
      uiState.isMenuPanelOpen ||
      uiState.isStatusPanelOpen ||
      customVideoView != null ||
      uiState.canGoBack,
  ) {
    when {
      uiState.isCalculatorOpen -> viewModel.closeCalculator()
      uiState.isBooksOpen && uiState.activeBookUrl != null -> viewModel.backToBooksCatalog()
      uiState.isBooksOpen -> viewModel.closeBooks()
      uiState.isYouTubePickerOpen -> viewModel.hideYouTubePicker()
      uiState.isMenuPanelOpen -> viewModel.closeMenuPanel()
      uiState.isStatusPanelOpen -> viewModel.closeStatusPanel()
      customVideoView != null -> {
        customVideoCallback?.onCustomViewHidden()
        customVideoView = null
        customVideoCallback = null
      }
      webViewRef?.canGoBack() == true -> webViewRef?.goBack()
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(HavanaDeepNavy),
  ) {
    AndroidView(
      factory = { ctx ->
        WebViewFactory.createFastWebView(
          context = ctx,
          cache = viewModel.resourceCache,
          callbacks = WebViewCallbacks(
            onPageStarted = { url -> viewModel.onPageStarted(url) },
            onPageFinished = { url, title -> viewModel.onPageFinished(url, title) },
            onProgressChanged = { p -> viewModel.onProgressChanged(p) },
            onNavigationStateChanged = { url, title, canBack ->
              viewModel.onNavigationStateChanged(url, title, canBack)
            },
            onRoutesDiscovered = { json -> viewModel.onRoutesDiscovered(json) },
            onLiveStatusUpdated = { status, notif, unread ->
              viewModel.onLiveStatusUpdated(status, notif, unread)
            },
            onError = { desc -> viewModel.onError(desc) },
            onExternalUrl = onOpenExternal,
            onShowFileChooser = { callback, params ->
              fileUploadCallback?.onReceiveValue(null)
              fileUploadCallback = callback
              val accept = params?.acceptTypes?.firstOrNull { it.isNotBlank() } ?: "*/*"
              runCatching { filePickerLauncher.launch(accept) }
                .onFailure {
                  fileUploadCallback?.onReceiveValue(null)
                  fileUploadCallback = null
                }.isSuccess
            },
            onEnterFullscreen = { view, cb ->
              customVideoView = view
              customVideoCallback = cb
            },
            onExitFullscreen = {
              customVideoView = null
              customVideoCallback = null
            },
            isOnline = { viewModel.isOnline() },
          ),
        ).also { created ->
          created.loadUrl(uiState.layout.activeMirrorUrl)
          webViewRef = created
          onWebViewCreated(created)
        }
      },
      modifier = Modifier.fillMaxSize(),
    )

    DisposableEffect(Unit) {
      onDispose {
        fileUploadCallback?.onReceiveValue(null)
        fileUploadCallback = null
      }
    }

    if (uiState.errorDescription != null) {
      OfflineOverlay(
        currentUrl = uiState.currentUrl,
        errorDetail = uiState.errorDescription.orEmpty(),
        onRetry = {
          viewModel.clearError()
          webViewRef?.reload()
        },
        onSwitchMirror = { mirrorUrl ->
          viewModel.clearError()
          viewModel.setActiveMirror(mirrorUrl)
          webViewRef?.loadUrl(mirrorUrl)
        },
      )
    }

    FloatingSafariBarOverlay(
      uiState = uiState,
      onStatusPillTap = { viewModel.toggleStatusPanel() },
      onMenuTap = {
        if (!uiState.isMenuPanelOpen) {
          webViewRef?.evaluateJavascript(RouteScannerScript.SCAN_JS, null)
        }
        viewModel.toggleMenuPanel()
      },
      onPositionChanged = { dock, fx, fy -> viewModel.updateBarPosition(dock, fx, fy) },
    )

    FloatingMenuPanel(
      uiState = uiState,
      onDismiss = { viewModel.closeMenuPanel() },
      onNavigateRoute = { route ->
        viewModel.clearError()
        viewModel.closeMenuPanel()
        val wv = webViewRef ?: return@FloatingMenuPanel
        when (route.actionType) {
          "click", "focus" -> {
            val js = RouteScannerScript.buildTriggerActionJs(route.actionId)
            if (js.isNotBlank()) {
              wv.evaluateJavascript(js, null)
            }
            if (route.actionType == "focus") {
              wv.requestFocus()
              wv.postDelayed({
                val imm = wv.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(wv, InputMethodManager.SHOW_IMPLICIT)
              }, 160L)
            } else {
              wv.postDelayed({
                wv.evaluateJavascript(RouteScannerScript.SCAN_JS, null)
              }, 650L)
            }
          }
          else -> {
            viewModel.recordVisitedRoute(route)
            wv.loadUrl(route.url)
          }
        }
      },
      onTogglePinRoute = { viewModel.togglePinRoute(it) },
      onDismissNotification = { viewModel.dismissNotificationBanner() },
      onRefreshMenu = {
        webViewRef?.evaluateJavascript(RouteScannerScript.SCAN_JS, null)
      },
    )

    StatusExtrasPanel(
      uiState = uiState,
      onDismiss = { viewModel.closeStatusPanel() },
      onOpenYouTube = { viewModel.openYouTube() },
      onOpenBooks = { viewModel.openBooks() },
      onOpenCalculator = { viewModel.openCalculator() },
      onSelectAccent = { viewModel.selectAccentPreset(it) },
      onCycleOpacity = { viewModel.cycleGlassOpacity() },
      onDismissNotification = { viewModel.dismissNotificationBanner() },
    )

    YouTubePlayerOverlay(
      isOpen = uiState.isYouTubeOpen,
      isPickerOpen = uiState.isYouTubePickerOpen,
      activePlaylistId = uiState.activePlaylistId,
      activeVideo = uiState.activeVideo,
      customTracks = uiState.customTracks,
      autoPlayNext = uiState.layout.autoPlayNext,
      isAddingLink = uiState.isAddingYouTubeLink,
      linkError = uiState.youtubeLinkError,
      okHttpClient = viewModel.resourceCache.client,
      onSelectPlaylist = { viewModel.selectPlaylist(it) },
      onSelectVideo = { viewModel.selectVideo(it) },
      onNextTrack = { viewModel.skipTrack(1) },
      onPrevTrack = { viewModel.skipTrack(-1) },
      onVideoEnded = { viewModel.onVideoEnded() },
      onToggleAutoPlay = { viewModel.toggleAutoPlayNext() },
      onAddCustomLink = { viewModel.addCustomYouTubeLink(it) },
      onRemoveCustomTrack = { viewModel.removeCustomTrack(it) },
      onHidePicker = { viewModel.hideYouTubePicker() },
      onOpenExternal = onOpenExternal,
      onClose = { viewModel.closeYouTube() },
    )

    BooksOverlay(
      isOpen = uiState.isBooksOpen,
      activeBookUrl = uiState.activeBookUrl,
      onSelectBook = { viewModel.selectBook(it) },
      onBackToCatalog = { viewModel.backToBooksCatalog() },
      onClose = { viewModel.closeBooks() },
    )

    CalculatorOverlay(
      isOpen = uiState.isCalculatorOpen,
      state = uiState.calculator,
      onSelectMode = { viewModel.selectCalculatorMode(it) },
      onKeyPress = { viewModel.onCalculatorKeyPress(it) },
      onConvertInputChange = { viewModel.onConvertInputChange(it) },
      onSelectRate = { viewModel.selectCurrencyRate(it) },
      onSwapDirection = { viewModel.swapCurrencyDirection() },
      onAddRate = { from, to, factor -> viewModel.addCurrencyRate(from, to, factor) },
      onDeleteRate = { viewModel.deleteCurrencyRate(it) },
      onClose = { viewModel.closeCalculator() },
    )

    if (customVideoView != null) {
      AndroidView(
        factory = { ctx ->
          FrameLayout(ctx).apply { setBackgroundColor(android.graphics.Color.BLACK) }
        },
        update = { container ->
          container.removeAllViews()
          val v = customVideoView ?: return@AndroidView
          (v.parent as? ViewGroup)?.removeView(v)
          container.addView(
            v,
            FrameLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.MATCH_PARENT,
            ),
          )
        },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}
