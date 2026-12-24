package com.example.data

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

object NetworkImageCache {
  private val memoryCache = LruCache<String, ImageBitmap>(40)

  fun get(url: String): ImageBitmap? = memoryCache.get(url)

  fun put(url: String, bitmap: ImageBitmap) {
    memoryCache.put(url, bitmap)
  }
}

@Composable
fun rememberCachedImageBitmap(
  url: String,
  client: OkHttpClient,
): ImageBitmap? {
  var bitmap by remember(url) { mutableStateOf(NetworkImageCache.get(url)) }

  LaunchedEffect(url) {
    if (bitmap != null) return@LaunchedEffect
    val loaded = withContext(Dispatchers.IO) {
      runCatching {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
          if (!response.isSuccessful) return@use null
          val bytes = response.body?.bytes() ?: return@use null
          BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
      }.getOrNull()
    }
    if (loaded != null) {
      NetworkImageCache.put(url, loaded)
      bitmap = loaded
    }
  }

  return bitmap
}
