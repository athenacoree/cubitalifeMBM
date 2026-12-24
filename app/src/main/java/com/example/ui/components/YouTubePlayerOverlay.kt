package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Outline
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.ArtistPlaylist
import com.example.data.MediaCatalog
import com.example.data.YouTubeTrack
import com.example.data.rememberCachedImageBitmap
import com.example.model.CUSTOM_PLAYLIST_ID
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.SeaEmerald
import com.example.ui.theme.SunsetCoral
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import kotlin.math.abs
import kotlin.math.roundToInt

private const val YT_MOBILE_UA =
  "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/132.0.0.0 Mobile Safari/537.36"

private val YtTextShadow = Shadow(
  color = Color.Black.copy(alpha = 0.85f),
  offset = Offset(0f, 1.5f),
  blurRadius = 5f,
)

/**
 * Official YouTube Floating Player Overlay:
 * - Loads the official YouTube embed URL DIRECTLY as top-level document with a real HTTPS
 *   Referer header (eliminates nested iframe blank frames and Error 153).
 * - Uses native Android ViewOutlineProvider rounding (clipToOutline = true) and layout offset
 *   instead of Compose .clip()/graphicsLayer over AndroidView so video frames never render black.
 * - Uses YouTube's official `&playlist=` parameter for real continuous playback of the playlist.
 * - When a video is selected, the picker hides completely so ONLY the oval official YouTube video
 *   floats alone in the air (draggable by its edge); tapping the floating bar reopens the list.
 */
@Composable
fun YouTubePlayerOverlay(
  isOpen: Boolean,
  isPickerOpen: Boolean,
  activePlaylistId: String,
  activeVideo: YouTubeTrack?,
  customTracks: List<YouTubeTrack>,
  autoPlayNext: Boolean,
  isAddingLink: Boolean,
  linkError: String?,
  okHttpClient: OkHttpClient,
  onSelectPlaylist: (String) -> Unit,
  onSelectVideo: (YouTubeTrack) -> Unit,
  onNextTrack: () -> Unit,
  onPrevTrack: () -> Unit,
  onVideoEnded: () -> Unit,
  onToggleAutoPlay: () -> Unit,
  onAddCustomLink: (String) -> Unit,
  onRemoveCustomTrack: (String) -> Unit,
  onHidePicker: () -> Unit,
  onOpenExternal: (Uri) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!isOpen) return

  val glass = LocalGlassTokens.current
  val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  val customPlaylist = remember(customTracks) {
    ArtistPlaylist(
      id = CUSTOM_PLAYLIST_ID,
      name = "Mis videos",
      subtitle = "${customTracks.size} guardados",
      coverVideoId = customTracks.firstOrNull()?.id.orEmpty(),
      tracks = customTracks,
    )
  }

  val allPlaylists = remember(customPlaylist) {
    MediaCatalog.playlists + customPlaylist
  }

  val playlist = remember(activePlaylistId, allPlaylists) {
    allPlaylists.firstOrNull { it.id == activePlaylistId } ?: MediaCatalog.omarCourtzPlaylist
  }

  val fallbackTrack = MediaCatalog.omarCourtzPlaylist.tracks.first()
  val currentTrack = activeVideo ?: playlist.tracks.firstOrNull() ?: fallbackTrack
  var linkInput by remember { mutableStateOf("") }
  var loadProgress by remember(currentTrack.id) { mutableIntStateOf(0) }
  var loadError by remember(currentTrack.id) { mutableStateOf<String?>(null) }

  // Build ordered upcoming IDs for official YouTube continuous playlist playback
  val upcomingPlaylistParam = remember(currentTrack.id, playlist.tracks, autoPlayNext) {
    if (!autoPlayNext) {
      ""
    } else {
      val idx = playlist.tracks.indexOfFirst { it.id == currentTrack.id }
      val ordered = if (idx >= 0) {
        playlist.tracks.drop(idx + 1) + playlist.tracks.take(idx)
      } else {
        playlist.tracks.filterNot { it.id == currentTrack.id }
      }
      ordered
        .map { sanitizeVideoId(it.id) }
        .filter { it.isNotBlank() }
        .take(20)
        .joinToString(",")
    }
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .padding(cutoutPadding),
  ) {
    val containerW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
    val containerH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

    val minSoloW = 172.dp
    val maxSoloW = (maxWidth - 28.dp).coerceAtLeast(220.dp)
    var soloWidthDp by remember { mutableStateOf(270.dp) }
    val videoWidthDp = if (isPickerOpen) {
      (maxWidth - 36.dp).coerceIn(220.dp, 390.dp)
    } else {
      soloWidthDp.coerceIn(minSoloW, maxSoloW)
    }
    val videoWidthPx = with(density) { videoWidthDp.toPx() }
    val videoHeightPx = videoWidthPx * (9f / 16f)
    val padPx = with(density) { 10.dp.toPx() }
    val outerW = videoWidthPx + padPx * 2f
    val outerH = videoHeightPx + padPx * 2f
    val cornerRadiusPx = with(density) { 28.dp.toPx() }

    val edgeMarginPx = with(density) { 8.dp.toPx() }
    val topSafeY = with(density) { 54.dp.toPx() }
    val bottomSafeY = (containerH - outerH - with(density) { 22.dp.toPx() }).coerceAtLeast(topSafeY)
    val rightSafeX = (containerW - outerW - edgeMarginPx).coerceAtLeast(edgeMarginPx)

    val pickerTargetX = ((containerW - outerW) / 2f).coerceAtLeast(0f)
    val pickerTargetY = topSafeY

    var soloCornerX by remember { mutableStateOf(1f) } // 0f = left, 1f = right
    var soloCornerY by remember { mutableStateOf(1f) } // 0f = top, 1f = bottom
    var isDraggingVideo by remember { mutableStateOf(false) }

    val animX = remember { Animatable(pickerTargetX) }
    val animY = remember { Animatable(pickerTargetY) }

    val currentContainerW by rememberUpdatedState(containerW)
    val currentContainerH by rememberUpdatedState(containerH)
    val currentOuterW by rememberUpdatedState(outerW)
    val currentOuterH by rememberUpdatedState(outerH)
    val currentMinSoloW by rememberUpdatedState(minSoloW)
    val currentMaxSoloW by rememberUpdatedState(maxSoloW)
    val currentEdgeMarginPx by rememberUpdatedState(edgeMarginPx)
    val currentTopSafeY by rememberUpdatedState(topSafeY)
    val currentRightSafeX by rememberUpdatedState(rightSafeX)
    val currentBottomSafeY by rememberUpdatedState(bottomSafeY)

    LaunchedEffect(
      isPickerOpen,
      isDraggingVideo,
      pickerTargetX,
      pickerTargetY,
      soloCornerX,
      soloCornerY,
      rightSafeX,
      bottomSafeY,
    ) {
      if (!isDraggingVideo) {
        val tx = if (isPickerOpen) {
          pickerTargetX
        } else {
          if (soloCornerX < 0.5f) edgeMarginPx else rightSafeX
        }
        val ty = if (isPickerOpen) {
          pickerTargetY
        } else {
          if (soloCornerY < 0.5f) topSafeY else bottomSafeY
        }
        launch { animX.animateTo(tx, spring(dampingRatio = 0.72f, stiffness = 420f)) }
        launch { animY.animateTo(ty, spring(dampingRatio = 0.72f, stiffness = 420f)) }
      }
    }

    // Subtle tap-outside scrim ONLY when the playlist picker is open
    if (isPickerOpen) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(glass.scrim)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onHidePicker,
          ),
      )
    }

    // Playlist picker floating loose below the video (hides completely when a video is chosen!)
    AnimatedVisibility(
      visible = isPickerOpen,
      enter = fadeIn(spring(stiffness = 460f)) + scaleIn(initialScale = 0.94f),
      exit = fadeOut(spring(stiffness = 500f)) + scaleOut(targetScale = 0.94f),
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          top = 64.dp + (videoWidthDp * (9f / 16f)) + 16.dp,
          start = 14.dp,
          end = 14.dp,
          bottom = 16.dp,
        )
        .align(Alignment.TopCenter),
    ) {
      Column(
        modifier = Modifier
          .widthIn(max = 420.dp)
          .fillMaxWidth()
          .heightIn(max = 440.dp)
          .testTag("youtube_picker_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(glass.panelCard)
            .border(1.dp, liquidGlassBorderBrush(glass.accentBright), RoundedCornerShape(50))
            .padding(horizontal = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          IconButton(onClick = onPrevTrack, modifier = Modifier.testTag("youtube_prev_button")) {
            Icon(
              imageVector = Icons.Rounded.SkipPrevious,
              contentDescription = stringResource(R.string.cd_prev_track),
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
          IconButton(onClick = onToggleAutoPlay, modifier = Modifier.testTag("youtube_autoplay_toggle")) {
            Icon(
              imageVector = Icons.Rounded.Repeat,
              contentDescription = stringResource(R.string.cd_autoplay_toggle),
              tint = if (autoPlayNext) SeaEmerald else Color.White.copy(alpha = 0.45f),
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(onClick = onNextTrack, modifier = Modifier.testTag("youtube_next_button")) {
            Icon(
              imageVector = Icons.Rounded.SkipNext,
              contentDescription = stringResource(R.string.cd_next_track),
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
          IconButton(
            onClick = { onOpenExternal(Uri.parse(currentTrack.watchUrl)) },
            modifier = Modifier.testTag("youtube_open_external"),
          ) {
            Icon(
              imageVector = Icons.Rounded.OpenInNew,
              contentDescription = stringResource(R.string.cd_open_youtube),
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
          IconButton(
            onClick = onClose,
            modifier = Modifier.testTag("youtube_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_close_youtube),
              tint = SunsetCoral,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          allPlaylists.forEach { item ->
            ArtistCard(
              playlist = item,
              selected = item.id == playlist.id,
              okHttpClient = okHttpClient,
              onClick = { onSelectPlaylist(item.id) },
              modifier = Modifier
                .weight(1f)
                .testTag("playlist_${item.id}"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedTextField(
            value = linkInput,
            onValueChange = { linkInput = it },
            placeholder = {
              Text(
                text = stringResource(R.string.yt_add_link_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
              )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Uri,
              imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
              onDone = {
                if (linkInput.isNotBlank() && !isAddingLink) {
                  onAddCustomLink(linkInput)
                  linkInput = ""
                }
              },
            ),
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = glass.accentBright,
              unfocusedBorderColor = Color.White.copy(alpha = 0.55f),
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
              focusedContainerColor = glass.panelCard,
              unfocusedContainerColor = glass.panelCard,
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("yt_custom_link_input"),
          )

          Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
          ) {
            WaterDropSurface(
              onClick = {
                if (linkInput.isNotBlank() && !isAddingLink) {
                  onAddCustomLink(linkInput)
                  linkInput = ""
                }
              },
              shape = CircleShape,
              fillBrush = Brush.verticalGradient(listOf(glass.barFill, glass.panelCard)),
              borderColor = glass.panelBorder,
              borderBrush = liquidGlassBorderBrush(glass.accentBright, emphasis = true),
              modifier = Modifier
                .size(42.dp)
                .testTag("yt_add_link_button"),
            ) {
              if (isAddingLink) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = Color.White,
                  modifier = Modifier.size(18.dp),
                )
              } else {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = stringResource(R.string.cd_add_yt_link),
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }

        val errMsg = linkError ?: loadError
        if (!errMsg.isNullOrBlank()) {
          Text(
            text = errMsg,
            style = MaterialTheme.typography.labelSmall.copy(shadow = YtTextShadow),
            color = SunsetCoral,
            modifier = Modifier.padding(horizontal = 8.dp),
          )
        }

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false),
          verticalArrangement = Arrangement.spacedBy(2.dp),
          contentPadding = PaddingValues(bottom = 6.dp),
        ) {
          if (playlist.tracks.isEmpty()) {
            item(key = "empty_custom") {
              Text(
                text = stringResource(R.string.yt_empty_custom),
                style = MaterialTheme.typography.bodySmall.copy(shadow = YtTextShadow),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
              )
            }
          } else {
            itemsIndexed(playlist.tracks, key = { _, t -> "${playlist.id}_${t.id}" }) { index, track ->
              TrackOvalRow(
                index = index + 1,
                track = track,
                isPlaying = track.id == currentTrack.id,
                canDelete = playlist.id == CUSTOM_PLAYLIST_ID,
                okHttpClient = okHttpClient,
                onClick = { onSelectVideo(track) },
                onDelete = { onRemoveCustomTrack(track.id) },
              )
            }
          }
        }
      }
    }

    // SINGLE persistent official YouTube video floating alone in the air!
    // Uses layout offset + native ViewOutlineProvider rounding (NO Compose .clip/graphicsLayer over WebView!).
    val ovalVideoShape = RoundedCornerShape(28.dp)
    val thumbPreview = rememberCachedImageBitmap(url = currentTrack.thumbnailUrl, client = okHttpClient)

    Box(
      modifier = Modifier
        .offset { IntOffset(animX.value.roundToInt(), animY.value.roundToInt()) }
        .pointerInput(isPickerOpen) {
          if (!isPickerOpen) {
            detectTapGestures(
              onDoubleTap = { onNextTrack() },
            )
          }
        }
        .pointerInput(isPickerOpen) {
          if (!isPickerOpen) {
            awaitEachGesture {
              awaitFirstDown(requireUnconsumed = false)
              var moved = false
              do {
                val event = awaitPointerEvent()
                val zoom = event.calculateZoom()
                val pan = event.calculatePan()
                val hasZoom = abs(zoom - 1f) > 0.01f
                val hasPan = pan.getDistanceSquared() > 1f
                if (hasZoom || hasPan) {
                  moved = true
                  isDraggingVideo = true
                  if (hasZoom) {
                    soloWidthDp = (soloWidthDp * zoom).coerceIn(currentMinSoloW, currentMaxSoloW)
                  }
                  val nextX = (animX.value + pan.x).coerceIn(currentEdgeMarginPx, currentRightSafeX)
                  val nextY = (animY.value + pan.y).coerceIn(currentTopSafeY, currentBottomSafeY)
                  scope.launch {
                    animX.snapTo(nextX)
                    animY.snapTo(nextY)
                  }
                  event.changes.forEach { it.consume() }
                }
              } while (event.changes.any { it.pressed })

              if (moved) {
                val centerX = animX.value + currentOuterW / 2f
                val centerY = animY.value + currentOuterH / 2f
                soloCornerX = if (centerX < currentContainerW / 2f) 0f else 1f
                soloCornerY = if (centerY < currentContainerH / 2f) 0f else 1f
                isDraggingVideo = false
              }
            }
          }
        }
        .padding(10.dp)
        .width(videoWidthDp)
        .aspectRatio(16f / 9f)
        .testTag("youtube_floating_player"),
    ) {
      // Real thumbnail underneath only while WebView is still loading
      if (thumbPreview != null && loadProgress < 90) {
        Image(
          bitmap = thumbPreview,
          contentDescription = currentTrack.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .clip(ovalVideoShape),
        )
      }

      DirectYouTubeEmbedWebView(
        trackId = currentTrack.id,
        upcomingPlaylistParam = upcomingPlaylistParam,
        cornerRadiusPx = cornerRadiusPx,
        onProgressChanged = { loadProgress = it },
        onLoadError = { loadError = it },
        onOpenExternal = onOpenExternal,
        modifier = Modifier.fillMaxSize(),
      )

      // Subtle loading spinner only while buffering initial page
      if (loadProgress in 0..85 && loadError == null) {
        CircularProgressIndicator(
          color = Color.White.copy(alpha = 0.85f),
          strokeWidth = 2.dp,
          modifier = Modifier
            .size(26.dp)
            .align(Alignment.Center),
        )
      }

      // Crisp crystal specular rim drawn as sibling overlay ON TOP (never clips the WebView surface!)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .border(
            width = 1.25.dp,
            brush = liquidGlassBorderBrush(
              accentTint = if (isDraggingVideo) glass.accentBright else Color.White,
              emphasis = isDraggingVideo,
            ),
            shape = ovalVideoShape,
          ),
      )
    }
  }
}

@Composable
private fun ArtistCard(
  playlist: ArtistPlaylist,
  selected: Boolean,
  okHttpClient: OkHttpClient,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val glass = LocalGlassTokens.current
  val cover = if (playlist.coverVideoId.isNotBlank()) {
    rememberCachedImageBitmap(url = playlist.coverUrl, client = okHttpClient)
  } else {
    null
  }
  val shape = RoundedCornerShape(18.dp)

  WaterDropSurface(
    onClick = onClick,
    shape = shape,
    fillBrush = Brush.verticalGradient(
      if (selected) {
        listOf(glass.accent.copy(alpha = 0.34f), glass.panelCard)
      } else {
        listOf(glass.barFill, glass.panelCard)
      },
    ),
    borderColor = glass.panelBorder,
    borderBrush = liquidGlassBorderBrush(
      accentTint = if (selected) glass.accentBright else Color.White,
      emphasis = selected,
    ),
    rippleColor = glass.accentBright,
    borderWidthDp = if (selected) 1.3f else 1.0f,
    modifier = modifier.height(64.dp),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 4.dp),
    ) {
      Box(
        modifier = Modifier
          .size(30.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.35f))
          .border(1.dp, if (selected) glass.accentBright else Color.White.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        if (cover != null) {
          Image(
            bitmap = cover,
            contentDescription = playlist.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = if (playlist.id == CUSTOM_PLAYLIST_ID) Icons.Rounded.LibraryMusic else Icons.Rounded.MusicNote,
            contentDescription = playlist.name,
            tint = Color.White,
            modifier = Modifier.size(16.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = playlist.name,
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 10.5.sp,
          fontWeight = FontWeight.Bold,
          shadow = YtTextShadow,
        ),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun TrackOvalRow(
  index: Int,
  track: YouTubeTrack,
  isPlaying: Boolean,
  canDelete: Boolean,
  okHttpClient: OkHttpClient,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val glass = LocalGlassTokens.current
  val thumb = rememberCachedImageBitmap(url = track.thumbnailUrl, client = okHttpClient)
  val oval = RoundedCornerShape(50)

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(50.dp),
    contentAlignment = Alignment.Center,
  ) {
    WaterDropSurface(
      onClick = onClick,
      shape = oval,
      fillBrush = Brush.verticalGradient(
        if (isPlaying) {
          listOf(glass.accent.copy(alpha = 0.34f), glass.panelCard)
        } else {
          listOf(glass.barFill, glass.panelCard)
        },
      ),
      borderColor = glass.panelBorder,
      borderBrush = liquidGlassBorderBrush(
        accentTint = if (isPlaying) glass.accentBright else Color.White,
        emphasis = isPlaying,
      ),
      rippleColor = glass.accentBright,
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp),
    ) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(start = 8.dp, end = if (canDelete) 2.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.35f)),
          contentAlignment = Alignment.Center,
        ) {
          if (thumb != null) {
            Image(
              bitmap = thumb,
              contentDescription = track.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Text(
              text = index.toString(),
              style = MaterialTheme.typography.labelSmall.copy(shadow = YtTextShadow),
              color = Color.White,
            )
          }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = track.title,
          style = MaterialTheme.typography.labelLarge.copy(
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            shadow = YtTextShadow,
          ),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (isPlaying) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = glass.accentBright,
            modifier = Modifier.size(18.dp),
          )
        }
        if (canDelete) {
          IconButton(onClick = onDelete, modifier = Modifier.testTag("yt_delete_custom_track")) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = stringResource(R.string.cd_delete_track),
              tint = SunsetCoral,
              modifier = Modifier.size(17.dp),
            )
          }
        }
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun DirectYouTubeEmbedWebView(
  trackId: String,
  upcomingPlaylistParam: String,
  cornerRadiusPx: Float,
  onProgressChanged: (Int) -> Unit,
  onLoadError: (String?) -> Unit,
  onOpenExternal: (Uri) -> Unit,
  modifier: Modifier = Modifier,
) {
  val webViewHolder = remember { arrayOfNulls<WebView>(1) }

  DisposableEffect(Unit) {
    onDispose {
      webViewHolder[0]?.apply {
        stopLoading()
        onPause()
        loadUrl("about:blank")
        destroy()
      }
      webViewHolder[0] = null
    }
  }

  AndroidView(
    factory = { ctx ->
      val appOrigin = "https://${ctx.packageName}"
      val headers = mapOf("Referer" to appOrigin)

      WebView(ctx).apply {
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
        // Native RenderNode rounding (avoids Compose .clip()/LAYER_TYPE_HARDWARE black video frames!)
        setLayerType(View.LAYER_TYPE_NONE, null)
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        isHorizontalScrollBarEnabled = false
        isVerticalScrollBarEnabled = false
        outlineProvider = object : ViewOutlineProvider() {
          override fun getOutline(view: View, outline: Outline) {
            if (view.width > 0 && view.height > 0) {
              outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
            }
          }
        }
        clipToOutline = true

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(this, true)

        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = true
          databaseEnabled = true
          loadsImagesAutomatically = true
          mediaPlaybackRequiresUserGesture = false
          loadWithOverviewMode = true
          useWideViewPort = true
          userAgentString = YT_MOBILE_UA
          mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
          allowFileAccess = false
          allowContentAccess = true
          javaScriptCanOpenWindowsAutomatically = false
        }

        webViewClient = object : WebViewClient() {
          override fun shouldOverrideUrlLoading(
            view: WebView,
            request: WebResourceRequest,
          ): Boolean {
            val uri = request.url ?: return false
            val host = uri.host?.lowercase().orEmpty()
            val stay = host.contains("youtube.com") ||
              host.contains("youtube-nocookie.com") ||
              host.contains("youtu.be") ||
              host.contains("googlevideo.com") ||
              host.contains("ytimg.com") ||
              host.contains("googleapis.com") ||
              host.contains("gstatic.com") ||
              host.contains("google.com")
            return if (stay) {
              false
            } else {
              onOpenExternal(uri)
              true
            }
          }

          override fun onPageFinished(view: WebView, url: String?) {
            super.onPageFinished(view, url)
            onProgressChanged(100)
          }

          override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError,
          ) {
            super.onReceivedError(view, request, error)
            if (request.isForMainFrame) {
              onLoadError("No se pudo cargar el video (${error.description}).")
            }
          }
        }

        webChromeClient = object : WebChromeClient() {
          override fun onProgressChanged(view: WebView?, newProgress: Int) {
            super.onProgressChanged(view, newProgress)
            onProgressChanged(newProgress)
          }
        }

        onResume()
        val initialUrl = buildEmbedUrl(trackId, upcomingPlaylistParam)
        tag = initialUrl
        onProgressChanged(10)
        onLoadError(null)
        loadUrl(initialUrl, headers)
        webViewHolder[0] = this
      }
    },
    update = { wv ->
      wv.invalidateOutline()
      val targetUrl = buildEmbedUrl(trackId, upcomingPlaylistParam)
      if (wv.tag != targetUrl) {
        val headers = mapOf("Referer" to "https://${wv.context.packageName}")
        wv.tag = targetUrl
        onProgressChanged(10)
        onLoadError(null)
        wv.loadUrl(targetUrl, headers)
      }
    },
    modifier = modifier,
  )
}

private fun sanitizeVideoId(raw: String): String =
  raw.filter { it.isLetterOrDigit() || it == '_' || it == '-' }

private fun buildEmbedUrl(videoId: String, upcomingPlaylistParam: String): String {
  val safeId = sanitizeVideoId(videoId)
  val base = "https://www.youtube.com/embed/$safeId?autoplay=1&playsinline=1&rel=0&modestbranding=1&controls=1&fs=1"
  return if (upcomingPlaylistParam.isNotBlank()) {
    "$base&playlist=$upcomingPlaylistParam"
  } else {
    base
  }
}
