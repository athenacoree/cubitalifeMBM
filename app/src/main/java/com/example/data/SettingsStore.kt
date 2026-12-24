package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.BarDockMode
import com.example.model.BarLayoutSettings
import com.example.model.CurrencyPairRate
import com.example.model.DEFAULT_CUBITA_URL
import com.example.model.GameRoute
import com.example.model.GlassOpacityLevel
import com.example.model.LiquidAccentPreset
import com.example.model.RouteCategory
import org.json.JSONArray
import org.json.JSONObject

class SettingsStore(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun loadLayout(): BarLayoutSettings {
    val dockName = prefs.getString(KEY_DOCK_MODE, BarDockMode.TOP.name)
    val accentName = prefs.getString(KEY_ACCENT_PRESET, LiquidAccentPreset.AQUA.name)
    val opacityName = prefs.getString(KEY_GLASS_OPACITY, GlassOpacityLevel.SUBTLE.name)
    return BarLayoutSettings(
      dockMode = BarDockMode.entries.firstOrNull { it.name == dockName } ?: BarDockMode.TOP,
      freeXFraction = prefs.getFloat(KEY_FREE_X, 0.5f).coerceIn(0.1f, 0.9f),
      freeYFraction = prefs.getFloat(KEY_FREE_Y, 0.04f).coerceIn(0.02f, 0.94f),
      activeMirrorUrl = prefs.getString(KEY_MIRROR_URL, DEFAULT_CUBITA_URL) ?: DEFAULT_CUBITA_URL,
      accentPreset = LiquidAccentPreset.entries.firstOrNull { it.name == accentName } ?: LiquidAccentPreset.AQUA,
      glassOpacity = GlassOpacityLevel.entries.firstOrNull { it.name == opacityName } ?: GlassOpacityLevel.SUBTLE,
      autoPlayNext = prefs.getBoolean(KEY_AUTOPLAY_NEXT, true),
      glassHudMode = prefs.getBoolean(KEY_GLASS_HUD_MODE_V2, false),
      autoDimEnabled = prefs.getBoolean(KEY_AUTO_DIM_IDLE, false),
    )
  }

  fun saveLayout(layout: BarLayoutSettings) {
    prefs.edit()
      .putString(KEY_DOCK_MODE, layout.dockMode.name)
      .putFloat(KEY_FREE_X, layout.freeXFraction)
      .putFloat(KEY_FREE_Y, layout.freeYFraction)
      .putString(KEY_MIRROR_URL, layout.activeMirrorUrl)
      .putString(KEY_ACCENT_PRESET, layout.accentPreset.name)
      .putString(KEY_GLASS_OPACITY, layout.glassOpacity.name)
      .putBoolean(KEY_AUTOPLAY_NEXT, layout.autoPlayNext)
      .putBoolean(KEY_GLASS_HUD_MODE_V2, layout.glassHudMode)
      .putBoolean(KEY_AUTO_DIM_IDLE, layout.autoDimEnabled)
      .apply()
  }

  fun loadCachedRoutes(): List<GameRoute> = decodeRoutes(prefs.getString(KEY_DISCOVERED_ROUTES, null))

  fun saveCachedRoutes(routes: List<GameRoute>) {
    prefs.edit().putString(KEY_DISCOVERED_ROUTES, encodeRoutes(routes.take(60))).apply()
  }

  fun loadPinnedFavoriteKeys(): List<String> {
    val raw = prefs.getString(KEY_PINNED_ORDER, null)
    if (!raw.isNullOrBlank()) {
      val parsed = runCatching {
        val arr = JSONArray(raw)
        buildList {
          for (i in 0 until arr.length()) {
            val k = arr.optString(i).trim()
            if (k.isNotBlank() && !contains(k)) add(k)
          }
        }
      }.getOrDefault(emptyList())
      if (parsed.isNotEmpty()) return parsed
    }
    // Migrate legacy unordered URL set seamlessly if present
    return prefs.getStringSet(KEY_PINNED_URLS, emptySet())?.toList().orEmpty()
  }

  fun savePinnedFavoriteKeys(keys: List<String>) {
    val arr = JSONArray()
    keys.distinct().take(30).forEach { arr.put(it) }
    prefs.edit().putString(KEY_PINNED_ORDER, arr.toString()).apply()
  }

  fun loadRecentRoutes(): List<GameRoute> = decodeRoutes(prefs.getString(KEY_RECENT_ROUTES, null)).take(5)

  fun saveRecentRoutes(routes: List<GameRoute>) {
    prefs.edit().putString(KEY_RECENT_ROUTES, encodeRoutes(routes.take(5))).apply()
  }

  fun loadCustomTracks(): List<YouTubeTrack> {
    val raw = prefs.getString(KEY_CUSTOM_TRACKS, null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val id = obj.optString("id")
          val title = obj.optString("title")
          if (id.isBlank() || title.isBlank()) continue
          add(
            YouTubeTrack(
              id = id,
              title = title,
              artist = obj.optString("artist", "Mis videos"),
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun saveCustomTracks(tracks: List<YouTubeTrack>) {
    val array = JSONArray()
    tracks.take(50).forEach { track ->
      array.put(
        JSONObject()
          .put("id", track.id)
          .put("title", track.title)
          .put("artist", track.artist),
      )
    }
    prefs.edit().putString(KEY_CUSTOM_TRACKS, array.toString()).apply()
  }

  fun loadCurrencyRates(): List<CurrencyPairRate> {
    val raw = prefs.getString(KEY_CURRENCY_RATES, null) ?: return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val id = obj.optString("id")
          val from = obj.optString("from")
          val to = obj.optString("to")
          val factor = obj.optDouble("factor", 0.0)
          if (id.isBlank() || from.isBlank() || to.isBlank() || factor <= 0.0) continue
          add(CurrencyPairRate(id = id, fromLabel = from, toLabel = to, factor = factor))
        }
      }
    }.getOrDefault(emptyList())
  }

  fun saveCurrencyRates(rates: List<CurrencyPairRate>) {
    val array = JSONArray()
    rates.take(20).forEach { rate ->
      array.put(
        JSONObject()
          .put("id", rate.id)
          .put("from", rate.fromLabel)
          .put("to", rate.toLabel)
          .put("factor", rate.factor),
      )
    }
    prefs.edit().putString(KEY_CURRENCY_RATES, array.toString()).apply()
  }

  private fun encodeRoutes(routes: List<GameRoute>): String {
    val array = JSONArray()
    routes.forEach { route ->
      array.put(
        JSONObject()
          .put("label", route.label)
          .put("url", route.url)
          .put("path", route.path)
          .put("category", route.category.name)
          .put("source", route.source),
      )
    }
    return array.toString()
  }

  private fun decodeRoutes(raw: String?): List<GameRoute> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val url = obj.optString("url")
          val label = obj.optString("label")
          if (url.isBlank() || label.isBlank()) continue
          val categoryName = obj.optString("category")
          val category = RouteCategory.entries.firstOrNull { it.name == categoryName } ?: RouteCategory.OTHER
          add(
            GameRoute(
              label = label,
              url = url,
              path = obj.optString("path", "/"),
              category = category,
              source = obj.optString("source", "cache"),
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  private companion object {
    const val PREFS_NAME = "cubita_go_prefs"
    const val KEY_DOCK_MODE = "dock_mode"
    const val KEY_FREE_X = "free_x_fraction"
    const val KEY_FREE_Y = "free_y_fraction"
    const val KEY_MIRROR_URL = "active_mirror_url"
    const val KEY_ACCENT_PRESET = "accent_preset"
    const val KEY_GLASS_OPACITY = "glass_opacity"
    const val KEY_AUTOPLAY_NEXT = "autoplay_next"
    const val KEY_GLASS_HUD_MODE_V2 = "glass_hud_mode_v2"
    const val KEY_AUTO_DIM_IDLE = "auto_dim_idle_20s"
    const val KEY_DISCOVERED_ROUTES = "discovered_routes_json"
    const val KEY_PINNED_URLS = "pinned_route_urls"
    const val KEY_PINNED_ORDER = "pinned_favorites_order_json"
    const val KEY_RECENT_ROUTES = "recent_routes_json"
    const val KEY_CUSTOM_TRACKS = "custom_youtube_tracks_json"
    const val KEY_CURRENCY_RATES = "calculator_currency_rates_json"
  }
}
