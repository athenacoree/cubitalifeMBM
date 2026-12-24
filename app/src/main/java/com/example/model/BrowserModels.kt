package com.example.model

import androidx.compose.runtime.Immutable
import com.example.data.MediaCatalog
import com.example.data.YouTubeTrack

enum class BarDockMode(val label: String) {
  TOP("TOP"),
  BOTTOM("BOTTOM"),
  LEFT("LEFT"),
  RIGHT("RIGHT"),
  FREE("FREE"),
}

enum class LiquidAccentPreset {
  AQUA,
  CORAL,
  GOLD,
}

enum class GlassOpacityLevel {
  SUBTLE,
  MEDIUM,
  STRONG,
}

enum class CalculatorMode {
  BASIC,
  CURRENCY,
}

enum class RouteCategory {
  STORE,
  ANNOUNCEMENT,
  CURRENCY,
  CUSTOMIZE,
  WORK,
  HOME,
  PEOPLE,
  CHAT_INPUT,
  SOCIAL,
  MAP,
  SETTINGS,
  OTHER,
}

enum class NetworkKind {
  WIFI,
  CELLULAR,
  OTHER,
  OFFLINE,
}

enum class GameSceneKind {
  GAME,
  AUTH,
  CREATOR,
}

@Immutable
data class GameRoute(
  val label: String,
  val url: String,
  val path: String,
  val category: RouteCategory,
  val source: String = "dom",
  val actionType: String = "url", // "url", "click", or "focus"
  val actionId: String = "",
  val isLiveScene: Boolean = false,
) {
  fun favoriteKey(): String =
    if (isLiveScene) "scene:${label.lowercase().trim()}" else url
}

@Immutable
data class CurrencyPairRate(
  val id: String,
  val fromLabel: String,
  val toLabel: String,
  val factor: Double,
)

@Immutable
data class CalculatorState(
  val mode: CalculatorMode = CalculatorMode.BASIC,
  val expression: String = "",
  val resultText: String = "0",
  val rates: List<CurrencyPairRate> = emptyList(),
  val selectedRateId: String? = null,
  val convertInput: String = "",
  val isSwapped: Boolean = false,
)

@Immutable
data class BarLayoutSettings(
  val dockMode: BarDockMode = BarDockMode.TOP,
  val freeXFraction: Float = 0.5f,
  val freeYFraction: Float = 0.04f,
  val activeMirrorUrl: String = DEFAULT_CUBITA_URL,
  val accentPreset: LiquidAccentPreset = LiquidAccentPreset.AQUA,
  val glassOpacity: GlassOpacityLevel = GlassOpacityLevel.SUBTLE,
  val autoPlayNext: Boolean = true,
  val glassHudMode: Boolean = false,
  val autoDimEnabled: Boolean = false,
)

@Immutable
data class BrowserUiState(
  val currentUrl: String = DEFAULT_CUBITA_URL,
  val pageTitle: String = "Cubita Life",
  val progress: Int = 0,
  val isLoading: Boolean = true,
  val canGoBack: Boolean = false,
  val isMenuPanelOpen: Boolean = false,
  val isStatusPanelOpen: Boolean = false,
  val isYouTubeOpen: Boolean = false,
  val isYouTubePickerOpen: Boolean = false,
  val activePlaylistId: String = MediaCatalog.omarCourtzPlaylist.id,
  val activeVideo: YouTubeTrack? = null,
  val customTracks: List<YouTubeTrack> = emptyList(),
  val isAddingYouTubeLink: Boolean = false,
  val youtubeLinkError: String? = null,
  val isBooksOpen: Boolean = false,
  val activeBookUrl: String? = null,
  val isCalculatorOpen: Boolean = false,
  val calculator: CalculatorState = CalculatorState(),
  val liveStatus: String = "Conectando…",
  val liveNotification: String? = null,
  val hasUnreadNotification: Boolean = false,
  val discoveredRoutes: List<GameRoute> = emptyList(),
  val pinnedFavoriteKeys: List<String> = emptyList(),
  val recentRoutes: List<GameRoute> = emptyList(),
  val layout: BarLayoutSettings = BarLayoutSettings(),
  val networkKind: NetworkKind = NetworkKind.WIFI,
  val sceneKind: GameSceneKind = GameSceneKind.GAME,
  val errorDescription: String? = null,
)

const val DEFAULT_CUBITA_URL = "https://cubitalife.com/"
const val MIRROR_CUBITA_URL = "https://cubitalife.net/"
const val CUSTOM_PLAYLIST_ID = "custom_links"

fun isOfficialCubitaHost(host: String?): Boolean {
  if (host.isNullOrBlank()) return false
  val lower = host.lowercase()
  return lower == "cubitalife.com" ||
    lower.endsWith(".cubitalife.com") ||
    lower == "cubitalife.net" ||
    lower.endsWith(".cubitalife.net")
}
