package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MediaCatalog
import com.example.data.NetworkMonitor
import com.example.data.SettingsStore
import com.example.data.YouTubeLinkHelper
import com.example.data.YouTubeTrack
import com.example.engine.RouteScannerScript
import com.example.engine.TurboResourceCache
import com.example.model.BarDockMode
import com.example.model.BrowserUiState
import com.example.model.CUSTOM_PLAYLIST_ID
import com.example.model.CalculatorMode
import com.example.model.CalculatorState
import com.example.model.CurrencyPairRate
import com.example.model.DEFAULT_CUBITA_URL
import com.example.model.GameRoute
import com.example.model.GameSceneKind
import com.example.model.GlassOpacityLevel
import com.example.model.LiquidAccentPreset
import com.example.model.MIRROR_CUBITA_URL
import com.example.model.NetworkKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

class MainBrowserViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val settingsStore = SettingsStore(appContext)
  private val networkMonitor = NetworkMonitor(appContext)

  val resourceCache: TurboResourceCache = TurboResourceCache(appContext)

  private val initialLayout = settingsStore.loadLayout()
  private val initialRates = settingsStore.loadCurrencyRates()

  private val _uiState = MutableStateFlow(
    BrowserUiState(
      currentUrl = initialLayout.activeMirrorUrl,
      layout = initialLayout,
      discoveredRoutes = settingsStore.loadCachedRoutes(),
      pinnedFavoriteKeys = settingsStore.loadPinnedFavoriteKeys(),
      recentRoutes = settingsStore.loadRecentRoutes(),
      customTracks = settingsStore.loadCustomTracks(),
      calculator = CalculatorState(
        rates = initialRates,
        selectedRateId = initialRates.firstOrNull()?.id,
      ),
      liveStatus = "Conectando…",
    ),
  )
  val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

  private var notifClearJob: Job? = null

  init {
    observeNetwork()
    viewModelScope.launch {
      launch { resourceCache.warmupHost(DEFAULT_CUBITA_URL) }
      launch { resourceCache.warmupHost(MIRROR_CUBITA_URL) }
    }
  }

  private fun observeNetwork() {
    viewModelScope.launch {
      networkMonitor.observeNetwork().collect { kind ->
        _uiState.update { state ->
          val fallbackStatus = when {
            kind == NetworkKind.OFFLINE -> "Sin conexión"
            state.isLoading -> "Cargando…"
            state.liveStatus == "Sin conexión" || state.liveStatus == "Conectando…" -> "En línea"
            else -> state.liveStatus
          }
          state.copy(networkKind = kind, liveStatus = fallbackStatus)
        }
      }
    }
  }

  fun isOnline(): Boolean = _uiState.value.networkKind != NetworkKind.OFFLINE

  fun onPageStarted(url: String) {
    _uiState.update {
      it.copy(
        currentUrl = url,
        isLoading = true,
        progress = 12,
        errorDescription = null,
        liveStatus = if (it.liveStatus == "Conectando…" || it.liveStatus == "En línea") "Cargando…" else it.liveStatus,
      )
    }
  }

  fun onPageFinished(url: String, title: String) {
    _uiState.update { state ->
      val nextStatus = when {
        state.networkKind == NetworkKind.OFFLINE -> "Sin conexión"
        state.liveStatus == "Cargando…" || state.liveStatus == "Conectando…" -> "En línea"
        else -> state.liveStatus
      }
      state.copy(
        currentUrl = url,
        pageTitle = title,
        isLoading = false,
        progress = 100,
        liveStatus = nextStatus,
      )
    }
  }

  fun onProgressChanged(progress: Int) {
    _uiState.update { it.copy(progress = progress, isLoading = progress in 1..99) }
  }

  fun onNavigationStateChanged(url: String, title: String, canGoBack: Boolean) {
    _uiState.update {
      it.copy(
        currentUrl = url.ifBlank { it.currentUrl },
        pageTitle = title.ifBlank { it.pageTitle },
        canGoBack = canGoBack,
      )
    }
  }

  fun onError(description: String) {
    _uiState.update {
      it.copy(
        isLoading = false,
        progress = 0,
        errorDescription = description,
        liveStatus = "Sin conexión",
      )
    }
  }

  fun clearError() {
    _uiState.update { it.copy(errorDescription = null) }
  }

  fun onRoutesDiscovered(jsonPayload: String) {
    val parsed = RouteScannerScript.parseRoutes(jsonPayload)
    if (parsed.isEmpty()) return
    _uiState.update { state ->
      val liveScene = parsed.filter { it.isLiveScene }
      val urlRoutes = parsed.filterNot { it.isLiveScene }

      val mergedUrls = linkedMapOf<String, GameRoute>()
      urlRoutes.forEach { mergedUrls[it.url] = it }
      state.discoveredRoutes.filterNot { it.isLiveScene }.forEach { existing ->
        if (!mergedUrls.containsKey(existing.url)) mergedUrls[existing.url] = existing
      }
      val persistedUrls = mergedUrls.values.take(40)
      settingsStore.saveCachedRoutes(persistedUrls)

      state.copy(discoveredRoutes = (liveScene.take(30) + persistedUrls).take(65))
    }
  }

  fun togglePinRoute(route: GameRoute) {
    val key = route.favoriteKey()
    _uiState.update { state ->
      val updated = state.pinnedFavoriteKeys.toMutableList()
      if (!updated.remove(key)) {
        updated.add(key)
      }
      settingsStore.savePinnedFavoriteKeys(updated)
      state.copy(pinnedFavoriteKeys = updated)
    }
  }

  fun movePinnedFavorite(key: String, delta: Int) {
    _uiState.update { state ->
      val list = state.pinnedFavoriteKeys.toMutableList()
      val idx = list.indexOf(key)
      if (idx < 0) return@update state
      val target = (idx + delta).coerceIn(0, list.lastIndex)
      if (target == idx) return@update state
      val moved = list.removeAt(idx)
      list.add(target, moved)
      settingsStore.savePinnedFavoriteKeys(list)
      state.copy(pinnedFavoriteKeys = list)
    }
  }

  fun recordVisitedRoute(route: GameRoute) {
    if (route.isLiveScene) return
    _uiState.update { state ->
      val updated = (listOf(route) + state.recentRoutes.filterNot { it.url == route.url }).take(5)
      settingsStore.saveRecentRoutes(updated)
      state.copy(recentRoutes = updated)
    }
  }

  fun onLiveStatusUpdated(status: String, notification: String, hasUnread: Boolean) {
    val cleanStatus = status.trim()
    val cleanNotif = notification.trim()
    _uiState.update { state ->
      val updatedStatus = when {
        state.networkKind == NetworkKind.OFFLINE -> "Sin conexión"
        cleanStatus.isNotBlank() -> cleanStatus
        state.liveStatus == "Cargando…" || state.liveStatus == "Conectando…" -> "En línea"
        else -> state.liveStatus
      }
      val isNewNotif = cleanNotif.isNotBlank() && cleanNotif != state.liveNotification
      if (isNewNotif) scheduleNotificationAutoFade()
      state.copy(
        liveStatus = updatedStatus,
        liveNotification = cleanNotif.ifBlank { state.liveNotification },
        hasUnreadNotification = hasUnread || isNewNotif,
      )
    }
  }

  fun onSceneChanged(rawScene: String) {
    val nextScene = when (rawScene.lowercase().trim()) {
      "auth" -> GameSceneKind.AUTH
      "creator" -> GameSceneKind.CREATOR
      else -> GameSceneKind.GAME
    }
    _uiState.update { state ->
      val nextStatus = when {
        state.networkKind == NetworkKind.OFFLINE -> "Sin conexión"
        nextScene == GameSceneKind.AUTH -> "Creando cuenta"
        nextScene == GameSceneKind.CREATOR -> "Creando personaje"
        state.liveStatus == "Creando cuenta" || state.liveStatus == "Creando personaje" -> "En línea"
        else -> state.liveStatus
      }
      state.copy(sceneKind = nextScene, liveStatus = nextStatus)
    }
  }

  private fun scheduleNotificationAutoFade() {
    notifClearJob?.cancel()
    notifClearJob = viewModelScope.launch {
      delay(9000L)
      _uiState.update { it.copy(liveNotification = null) }
    }
  }

  fun dismissNotificationBanner() {
    notifClearJob?.cancel()
    _uiState.update { it.copy(liveNotification = null, hasUnreadNotification = false) }
  }

  fun toggleMenuPanel() {
    _uiState.update {
      it.copy(isMenuPanelOpen = !it.isMenuPanelOpen, isStatusPanelOpen = false)
    }
  }

  fun closeMenuPanel() {
    _uiState.update { it.copy(isMenuPanelOpen = false) }
  }

  fun toggleStatusPanel() {
    _uiState.update { state ->
      if (state.isYouTubeOpen && !state.isYouTubePickerOpen) {
        // Reopen the video picker directly when tapping the bar while a solo video floats
        state.copy(
          isYouTubePickerOpen = true,
          isStatusPanelOpen = false,
          isMenuPanelOpen = false,
        )
      } else {
        state.copy(
          isStatusPanelOpen = !state.isStatusPanelOpen,
          isMenuPanelOpen = false,
        )
      }
    }
  }

  fun closeStatusPanel() {
    _uiState.update { it.copy(isStatusPanelOpen = false) }
  }

  // Liquid Theme & Glass Opacity
  fun selectAccentPreset(preset: LiquidAccentPreset) {
    val updated = _uiState.value.layout.copy(accentPreset = preset)
    settingsStore.saveLayout(updated)
    _uiState.update { it.copy(layout = updated) }
  }

  fun cycleGlassOpacity() {
    val next = when (_uiState.value.layout.glassOpacity) {
      GlassOpacityLevel.SUBTLE -> GlassOpacityLevel.MEDIUM
      GlassOpacityLevel.MEDIUM -> GlassOpacityLevel.STRONG
      GlassOpacityLevel.STRONG -> GlassOpacityLevel.SUBTLE
    }
    val updated = _uiState.value.layout.copy(glassOpacity = next)
    settingsStore.saveLayout(updated)
    _uiState.update { it.copy(layout = updated) }
  }

  fun toggleGlassHudMode() {
    val updated = _uiState.value.layout.copy(glassHudMode = !_uiState.value.layout.glassHudMode)
    settingsStore.saveLayout(updated)
    _uiState.update { it.copy(layout = updated) }
  }

  fun toggleAutoDimMode() {
    val updated = _uiState.value.layout.copy(autoDimEnabled = !_uiState.value.layout.autoDimEnabled)
    settingsStore.saveLayout(updated)
    _uiState.update { it.copy(layout = updated) }
  }

  // YouTube Player
  fun openYouTube() {
    _uiState.update { state ->
      val defaultTrack = state.activeVideo ?: MediaCatalog.omarCourtzPlaylist.tracks.first()
      state.copy(
        isMenuPanelOpen = false,
        isStatusPanelOpen = false,
        isBooksOpen = false,
        isCalculatorOpen = false,
        isYouTubeOpen = true,
        isYouTubePickerOpen = true,
        activeVideo = defaultTrack,
      )
    }
  }

  fun closeYouTube() {
    _uiState.update { it.copy(isYouTubeOpen = false, isYouTubePickerOpen = false) }
  }

  fun hideYouTubePicker() {
    _uiState.update { it.copy(isYouTubePickerOpen = false) }
  }

  fun toggleAutoPlayNext() {
    val updated = _uiState.value.layout.copy(autoPlayNext = !_uiState.value.layout.autoPlayNext)
    settingsStore.saveLayout(updated)
    _uiState.update { it.copy(layout = updated) }
  }

  fun selectPlaylist(playlistId: String) {
    _uiState.update {
      it.copy(
        activePlaylistId = playlistId,
        youtubeLinkError = null,
      )
    }
  }

  fun selectVideo(track: YouTubeTrack) {
    // Selecting a video hides the picker so ONLY the official YouTube video floats over the game
    _uiState.update {
      it.copy(
        activeVideo = track,
        isYouTubeOpen = true,
        isYouTubePickerOpen = false,
        youtubeLinkError = null,
      )
    }
  }

  fun onVideoEnded() {
    if (_uiState.value.layout.autoPlayNext) {
      skipTrack(1)
    }
  }

  fun skipTrack(delta: Int) {
    _uiState.update { state ->
      val tracks = tracksForPlaylist(state.activePlaylistId, state.customTracks)
      if (tracks.isEmpty()) return@update state
      val idx = tracks.indexOfFirst { it.id == state.activeVideo?.id }.coerceAtLeast(0)
      val nextIdx = (idx + delta + tracks.size) % tracks.size
      state.copy(activeVideo = tracks[nextIdx])
    }
  }

  fun addCustomYouTubeLink(rawInput: String) {
    val videoId = YouTubeLinkHelper.extractVideoId(rawInput)
    if (videoId == null) {
      _uiState.update { it.copy(youtubeLinkError = "Link de YouTube no válido") }
      return
    }
    if (_uiState.value.customTracks.any { it.id == videoId }) {
      val existing = _uiState.value.customTracks.first { it.id == videoId }
      _uiState.update {
        it.copy(
          activePlaylistId = CUSTOM_PLAYLIST_ID,
          activeVideo = existing,
          youtubeLinkError = null,
        )
      }
      return
    }

    _uiState.update { it.copy(isAddingYouTubeLink = true, youtubeLinkError = null) }
    viewModelScope.launch {
      val metadata = YouTubeLinkHelper.fetchTrackMetadata(videoId, resourceCache.client)
      _uiState.update { state ->
        val updated = listOf(metadata) + state.customTracks
        settingsStore.saveCustomTracks(updated)
        state.copy(
          customTracks = updated,
          activePlaylistId = CUSTOM_PLAYLIST_ID,
          activeVideo = metadata,
          isYouTubeOpen = true,
          isYouTubePickerOpen = false,
          isAddingYouTubeLink = false,
          youtubeLinkError = null,
        )
      }
    }
  }

  fun removeCustomTrack(videoId: String) {
    _uiState.update { state ->
      val updated = state.customTracks.filterNot { it.id == videoId }
      settingsStore.saveCustomTracks(updated)
      val nextActive = if (state.activeVideo?.id == videoId) {
        updated.firstOrNull() ?: MediaCatalog.omarCourtzPlaylist.tracks.first()
      } else {
        state.activeVideo
      }
      state.copy(customTracks = updated, activeVideo = nextActive)
    }
  }

  private fun tracksForPlaylist(playlistId: String, custom: List<YouTubeTrack>): List<YouTubeTrack> {
    return when (playlistId) {
      CUSTOM_PLAYLIST_ID -> custom
      else -> MediaCatalog.playlists.firstOrNull { it.id == playlistId }?.tracks
        ?: MediaCatalog.omarCourtzPlaylist.tracks
    }
  }

  // Books
  fun openBooks() {
    _uiState.update {
      it.copy(
        isMenuPanelOpen = false,
        isStatusPanelOpen = false,
        isCalculatorOpen = false,
        isYouTubePickerOpen = false,
        isBooksOpen = true,
        activeBookUrl = null,
      )
    }
  }

  fun selectBook(url: String) {
    _uiState.update { it.copy(activeBookUrl = url) }
  }

  fun backToBooksCatalog() {
    _uiState.update { it.copy(activeBookUrl = null) }
  }

  fun closeBooks() {
    _uiState.update { it.copy(isBooksOpen = false, activeBookUrl = null) }
  }

  // Quick Currency & Price Calculator
  fun openCalculator() {
    _uiState.update {
      it.copy(
        isMenuPanelOpen = false,
        isStatusPanelOpen = false,
        isBooksOpen = false,
        isYouTubePickerOpen = false,
        isCalculatorOpen = true,
      )
    }
  }

  fun closeCalculator() {
    _uiState.update { it.copy(isCalculatorOpen = false) }
  }

  fun selectCalculatorMode(mode: CalculatorMode) {
    _uiState.update { it.copy(calculator = it.calculator.copy(mode = mode)) }
  }

  fun onCalculatorKeyPress(key: String) {
    _uiState.update { state ->
      val calc = state.calculator
      when (key) {
        "C" -> state.copy(calculator = calc.copy(expression = "", resultText = "0"))
        "⌫" -> {
          val trimmed = calc.expression.dropLast(1)
          state.copy(
            calculator = calc.copy(
              expression = trimmed,
              resultText = evaluateSafeExpression(trimmed) ?: if (trimmed.isBlank()) "0" else calc.resultText,
            ),
          )
        }
        "=" -> {
          val eval = evaluateSafeExpression(calc.expression) ?: calc.resultText
          state.copy(calculator = calc.copy(expression = eval, resultText = eval))
        }
        "%" -> {
          val eval = evaluateSafeExpression(calc.expression)?.toDoubleOrNull()
          if (eval != null) {
            val pct = formatCalcNumber(eval / 100.0)
            state.copy(calculator = calc.copy(expression = pct, resultText = pct))
          } else {
            state
          }
        }
        else -> {
          val ops = setOf("+", "-", "×", "÷")
          val nextExpr = if (key in ops && calc.expression.isNotEmpty() && calc.expression.last().toString() in ops) {
            calc.expression.dropLast(1) + key
          } else if (key in ops && calc.expression.isEmpty()) {
            ""
          } else {
            (calc.expression + key).take(24)
          }
          val liveResult = evaluateSafeExpression(nextExpr) ?: calc.resultText
          state.copy(calculator = calc.copy(expression = nextExpr, resultText = liveResult))
        }
      }
    }
  }

  fun onConvertInputChange(input: String) {
    val sanitized = input.filter { it.isDigit() || it == '.' || it == ',' }.take(14)
    _uiState.update { it.copy(calculator = it.calculator.copy(convertInput = sanitized)) }
  }

  fun selectCurrencyRate(rateId: String) {
    _uiState.update { it.copy(calculator = it.calculator.copy(selectedRateId = rateId)) }
  }

  fun swapCurrencyDirection() {
    _uiState.update { it.copy(calculator = it.calculator.copy(isSwapped = !it.calculator.isSwapped)) }
  }

  fun addCurrencyRate(fromLabel: String, toLabel: String, factor: Double) {
    val rate = CurrencyPairRate(
      id = UUID.randomUUID().toString(),
      fromLabel = fromLabel,
      toLabel = toLabel,
      factor = factor,
    )
    _uiState.update { state ->
      val updated = listOf(rate) + state.calculator.rates
      settingsStore.saveCurrencyRates(updated)
      state.copy(calculator = state.calculator.copy(rates = updated, selectedRateId = rate.id))
    }
  }

  fun deleteCurrencyRate(rateId: String) {
    _uiState.update { state ->
      val updated = state.calculator.rates.filterNot { it.id == rateId }
      settingsStore.saveCurrencyRates(updated)
      val nextId = if (state.calculator.selectedRateId == rateId) updated.firstOrNull()?.id else state.calculator.selectedRateId
      state.copy(calculator = state.calculator.copy(rates = updated, selectedRateId = nextId))
    }
  }

  fun updateBarPosition(dockMode: BarDockMode, freeXFraction: Float, freeYFraction: Float) {
    val updated = _uiState.value.layout.copy(
      dockMode = dockMode,
      freeXFraction = freeXFraction,
      freeYFraction = freeYFraction,
    )
    settingsStore.saveLayout(updated)
    _uiState.update { it.copy(layout = updated) }
  }

  fun setActiveMirror(mirrorUrl: String) {
    val updated = _uiState.value.layout.copy(activeMirrorUrl = mirrorUrl)
    settingsStore.saveLayout(updated)
    _uiState.update { it.copy(layout = updated) }
  }

  // Safe left-to-right precedence arithmetic parser (+, -, ×, ÷) without eval
  private fun evaluateSafeExpression(raw: String): String? {
    val expr = raw.replace('×', '*').replace('÷', '/').replace(',', '.').trim()
      .trimEnd('+', '-', '*', '/', '.')
    if (expr.isBlank()) return "0"
    return runCatching {
      val tokens = mutableListOf<String>()
      val num = StringBuilder()
      for (ch in expr) {
        if (ch.isDigit() || ch == '.') {
          num.append(ch)
        } else if (ch in listOf('+', '-', '*', '/')) {
          if (num.isNotEmpty()) {
            tokens.add(num.toString())
            num.clear()
          }
          tokens.add(ch.toString())
        }
      }
      if (num.isNotEmpty()) tokens.add(num.toString())
      if (tokens.isEmpty()) return "0"

      val values = mutableListOf<Double>()
      val ops = mutableListOf<String>()
      var i = 0
      while (i < tokens.size) {
        val tok = tokens[i]
        if (tok in listOf("+", "-", "*", "/")) {
          ops.add(tok)
        } else {
          values.add(tok.toDouble())
        }
        i++
      }
      if (values.isEmpty()) return "0"

      // Pass 1: * and /
      var opIdx = 0
      while (opIdx < ops.size && opIdx + 1 < values.size) {
        when (ops[opIdx]) {
          "*" -> {
            values[opIdx] = values[opIdx] * values[opIdx + 1]
            values.removeAt(opIdx + 1)
            ops.removeAt(opIdx)
          }
          "/" -> {
            if (values[opIdx + 1] == 0.0) return "Error"
            values[opIdx] = values[opIdx] / values[opIdx + 1]
            values.removeAt(opIdx + 1)
            ops.removeAt(opIdx)
          }
          else -> opIdx++
        }
      }

      // Pass 2: + and -
      var acc = values[0]
      for (j in ops.indices) {
        if (j + 1 >= values.size) break
        acc = if (ops[j] == "+") acc + values[j + 1] else acc - values[j + 1]
      }
      formatCalcNumber(acc)
    }.getOrNull()
  }

  private fun formatCalcNumber(value: Double): String {
    if (!value.isFinite()) return "Error"
    return if (value % 1.0 == 0.0) {
      String.format(Locale.US, "%.0f", value)
    } else {
      String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
    }
  }
}
