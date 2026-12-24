package com.example.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

object YouTubeLinkHelper {
  private val ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

  fun extractVideoId(rawInput: String): String? {
    val trimmed = rawInput.trim()
    if (trimmed.isBlank()) return null

    // Direct 11-char ID
    if (ID_REGEX.matches(trimmed)) return trimmed

    val normalized = if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
      "https://$trimmed"
    } else {
      trimmed
    }

    val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return null
    val host = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return null

    val candidate = when {
      host == "youtu.be" -> uri.pathSegments.firstOrNull()
      host == "youtube.com" || host == "youtube-nocookie.com" -> {
        val segs = uri.pathSegments
        when {
          uri.getQueryParameter("v") != null -> uri.getQueryParameter("v")
          segs.size >= 2 && segs[0] in setOf("shorts", "embed", "live", "v") -> segs[1]
          else -> null
        }
      }
      else -> null
    } ?: return null

    val clean = candidate.take(11)
    return if (ID_REGEX.matches(clean)) clean else null
  }

  suspend fun fetchTrackMetadata(
    videoId: String,
    client: OkHttpClient,
  ): YouTubeTrack = withContext(Dispatchers.IO) {
    val oembedUrl = "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$videoId&format=json"
    runCatching {
      val request = Request.Builder().url(oembedUrl).build()
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return@use null
        val body = response.body?.string() ?: return@use null
        val json = JSONObject(body)
        val title = json.optString("title").trim().take(60)
        val author = json.optString("author_name").trim().take(36)
        if (title.isBlank()) return@use null
        YouTubeTrack(
          id = videoId,
          title = title,
          artist = author.ifBlank { "YouTube" },
        )
      }
    }.getOrNull() ?: YouTubeTrack(
      id = videoId,
      title = "Video $videoId",
      artist = "Mis videos",
    )
  }
}
