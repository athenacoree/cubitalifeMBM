package com.example.engine

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Silent always-on OkHttp HTTP/2 client & 60 MB disk cache for host warmup and thumbnails,
 * plus safe third-party tracker blocking for WebView.
 *
 * Game HTML, CSS, JS, fonts, and images are loaded natively by Chromium WebView so cookies,
 * Cloudflare tokens, and freshly deployed bundles are never stale or mismatched.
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

  fun intercept(request: WebResourceRequest, @Suppress("UNUSED_PARAMETER") isOnline: Boolean): WebResourceResponse? {
    val uri = request.url ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "https") return null
    if (!request.method.equals("GET", ignoreCase = true)) return null

    if (TrackerBlocker.shouldBlock(uri)) {
      return emptyResponse()
    }

    return null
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
    private const val MAX_CACHE_BYTES = 60L * 1024L * 1024L
  }
}
