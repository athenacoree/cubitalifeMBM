package com.example.ui.components

import android.annotation.SuppressLint
import android.view.View
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.MediaCatalog
import com.example.ui.theme.HavanaGold
import com.example.ui.theme.LocalGlassTokens

@Composable
fun BooksOverlay(
  isOpen: Boolean,
  activeBookUrl: String?,
  onSelectBook: (String) -> Unit,
  onBackToCatalog: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!isOpen) return

  val glass = LocalGlassTokens.current
  val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(glass.scrim)
      .clickable(onClick = onClose)
      .padding(cutoutPadding)
      .padding(horizontal = 12.dp, vertical = 56.dp),
    contentAlignment = Alignment.Center,
  ) {
    val cardShape = RoundedCornerShape(26.dp)
    Column(
      modifier = Modifier
        .widthIn(max = 420.dp)
        .fillMaxWidth()
        .heightIn(min = 240.dp, max = 560.dp)
        .shadow(18.dp, cardShape)
        .clip(cardShape)
        .background(Brush.verticalGradient(listOf(Color(0xE00A2434), Color(0xD4061A26))))
        .border(1.dp, glass.panelBorder, cardShape)
        .clickable { /* consume inside */ }
        .padding(12.dp)
        .testTag("books_floating_overlay"),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (activeBookUrl != null) {
          IconButton(onClick = onBackToCatalog) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.cd_books_back),
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        } else {
          Icon(
            imageVector = Icons.Rounded.MenuBook,
            contentDescription = null,
            tint = HavanaGold,
            modifier = Modifier.padding(start = 6.dp).size(20.dp),
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.menu_books),
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onClose, modifier = Modifier.testTag("books_close_button")) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cd_close_books),
            tint = Color.White,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      if (activeBookUrl == null) {
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(6.dp),
          contentPadding = PaddingValues(vertical = 2.dp),
        ) {
          items(MediaCatalog.freeBooks, key = { it.url }) { book ->
            OvalWaterBubble(
              label = "${book.title} · ${book.author}",
              icon = Icons.Rounded.MenuBook,
              accent = HavanaGold,
              onClick = { onSelectBook(book.url) },
              testTag = "book_item_bubble",
            )
          }
        }
      } else {
        BookReaderWebView(
          url = activeBookUrl,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(18.dp)),
        )
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BookReaderWebView(
  url: String,
  modifier: Modifier = Modifier,
) {
  val webViewHolder = remember { arrayOfNulls<WebView>(1) }

  DisposableEffect(Unit) {
    onDispose {
      webViewHolder[0]?.apply {
        stopLoading()
        destroy()
      }
      webViewHolder[0] = null
    }
  }

  AndroidView(
    factory = { ctx ->
      WebView(ctx).apply {
        setLayerType(View.LAYER_TYPE_HARDWARE, null)
        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = true
          cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
          mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
          allowFileAccess = false
        }
        webViewClient = WebViewClient()
        webViewHolder[0] = this
        loadUrl(url)
      }
    },
    update = { wv ->
      if (wv.url != url) wv.loadUrl(url)
    },
    modifier = modifier,
  )
}
