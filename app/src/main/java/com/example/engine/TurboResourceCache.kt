package com.example.engine

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Silent always-on OkHttp HTTP/2 static asset disk cache (60 MB) with aggressive
 * stale-while-revalidate caching and safe third-party tracker blocking.
 *
 * Strictly caches safe static GET assets only.
 * Never caches HTML documents, POST/PUT/DELETE requests, API endpoints, auth, or websockets,
 * so live game state and notifications from Cubita Life are always real and fresh.
 */
class TurboResourceCache(context: Context) {
  private val cacheDir = File(context.applicationContext.cacheDir, "cubita_fast_http_cache")
  private val httpCache = Cache(cacheDir, MAX_CACHE_BYTES)

  val client: OkHttpClient = OkHttpClient.Builder()
    .cache(httpCache)
    .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
    .connectTimeout(8, TimeUnit.SECONDS)
    .readTimeout(14, TimeUnit.SECONDS)
    .retryOnConnectionFailure(true)
    .followRedirects(true)
    .build()

  fun intercept(request: WebResourceRequest, isOnline: Boolean): WebResourceResponse? {
    val uri = request.url ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "https") return null
    if (!request.method.equals("GET", ignoreCase = true)) return null

    // Always block unnecessary third-party trackers & analytics silently
    if (TrackerBlocker.shouldBlock(uri)) {
      return emptyResponse()
    }

    val pathLower = uri.encodedPath?.lowercase().orEmpty()

    // Never intercept main-frame HTML or dynamic game/API/auth/payment traffic
    if (request.isForMainFrame || isDynamicEndpoint(pathLower)) {
      return null
    }

    val extension = extractExtension(pathLower) ?: return null
    val isImage = extension in IMAGE_EXTENSIONS
    val isStatic = extension in IMMUTABLE_EXTENSIONS || isImage
    if (!isStatic) return null

    val cacheControl = when {
      !isOnline -> CacheControl.FORCE_CACHE
      extension in IMMUTABLE_EXTENSIONS ->
        CacheControl.Builder().maxStale(14, TimeUnit.DAYS).build()
      else ->
        CacheControl.Builder().maxStale(7, TimeUnit.DAYS).build()
    }

    return executeCached(uri, request, cacheControl)
  }

  private fun executeCached(
    uri: Uri,
    webRequest: WebResourceRequest,
    cacheControl: CacheControl,
  ): WebResourceResponse? {
    return runCatching {
      val builder = Request.Builder()
        .url(uri.toString())
        .cacheControl(cacheControl)

      webRequest.requestHeaders?.forEach { (key, value) ->
        if (!key.equals("Accept-Encoding", ignoreCase = true) &&
          !key.equals("Host", ignoreCase = true)
        ) {
          builder.header(key, value)
        }
      }

      val response = client.newCall(builder.build()).execute()
      if (!response.isSuccessful) {
        response.close()
        return null
      }

      val body = response.body
      if (body == null) {
        response.close()
        return null
      }

      val rawContentType = body.contentType()
      val mimeType = rawContentType?.let { "${it.type}/${it.subtype}" }
        ?: guessMimeType(uri.encodedPath.orEmpty())
      val charset = rawContentType?.charset()?.name() ?: "UTF-8"
      val bytes = body.bytes()
      response.close()

      WebResourceResponse(
        mimeType,
        charset,
        200,
        "OK",
        mapOf("Access-Control-Allow-Origin" to "*"),
        ByteArrayInputStream(bytes),
      )
    }.getOrNull()
  }

  suspend fun warmupHost(url: String) = withContext(Dispatchers.IO) {
    runCatching {
      val request = Request.Builder()
        .url(url)
        .head()
        .header("User-Agent", "CubitaGo/2.0")
        .build()
      client.newCall(request).execute().close()
    }
  }

  private fun isDynamicEndpoint(pathLower: String): Boolean {
    return pathLower.contains("/api/") ||
      pathLower.contains("/auth") ||
      pathLower.contains("/login") ||
      pathLower.contains("/logout") ||
      pathLower.contains("/socket") ||
      pathLower.contains("/ws") ||
      pathLower.contains("/checkout") ||
      pathLower.contains("/stripe") ||
      pathLower.contains("/webhook")
  }

  private fun extractExtension(pathLower: String): String? {
    val clean = pathLower.substringAfterLast('/')
    if (!clean.contains('.')) return null
    return clean.substringAfterLast('.')
  }

  private fun guessMimeType(path: String): String {
    return when (extractExtension(path.lowercase())) {
      "js", "mjs" -> "application/javascript"
      "css" -> "text/css"
      "woff2" -> "font/woff2"
      "woff" -> "font/woff"
      "ttf" -> "font/ttf"
      "svg" -> "image/svg+xml"
      "png" -> "image/png"
      "jpg", "jpeg" -> "image/jpeg"
      "webp" -> "image/webp"
      "gif" -> "image/gif"
      "ico" -> "image/x-icon"
      "avif" -> "image/avif"
      else -> "application/octet-stream"
    }
  }

  private fun emptyResponse(): WebResourceResponse {
    return WebResourceResponse(
      "text/plain",
      "UTF-8",
      204,
      "No Content",
      emptyMap(),
      ByteArrayInputStream(ByteArray(0)),
    )
  }

  companion object {
    private const val MAX_CACHE_BYTES = 60L * 1024L * 1024L // 60 MB silent fast disk cache
    private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "avif", "bmp")
    private val IMMUTABLE_EXTENSIONS = setOf("woff2", "woff", "ttf", "otf", "js", "mjs", "css", "svg", "ico")
  }
}
