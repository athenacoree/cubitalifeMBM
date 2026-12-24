package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BarDockMode
import com.example.model.BrowserUiState
import com.example.model.NetworkKind
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.SeaEmerald
import com.example.ui.theme.SunsetCoral
import kotlinx.coroutines.launch

/**
 * Ultra-compact two-piece floating Liquid Glass navigation bar:
 * 1) Slim elongated pill showing ONLY live game status / incoming notifications.
 * 2) Separate circular bubble (...) that morphs into a heartbeat-pulsing bell on new notifications.
 *
 * Includes trailing water-droplet wake when dragged and battery-smart animation pausing.
 */
@Composable
fun FloatingSafariBarOverlay(
  uiState: BrowserUiState,
  onStatusPillTap: () -> Unit,
  onMenuTap: () -> Unit,
  onPositionChanged: (dockMode: BarDockMode, freeXFraction: Float, freeYFraction: Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val glass = LocalGlassTokens.current
  val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val overlayCovering = uiState.isYouTubePickerOpen ||
    uiState.isBooksOpen || uiState.isCalculatorOpen

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .padding(cutoutPadding),
  ) {
    val containerW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
    val containerH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
    val maxBarWidthDp = (maxWidth * 0.59f).coerceAtLeast(184.dp)
    val edgeMarginPx = with(density) { 8.dp.toPx() }
    val snapThresholdPx = with(density) { 42.dp.toPx() }

    val isVertical = uiState.layout.dockMode == BarDockMode.LEFT ||
      uiState.layout.dockMode == BarDockMode.RIGHT

    var isDragging by remember { mutableStateOf(false) }
    var barSize by remember { mutableStateOf(IntSize.Zero) }
    val wakePoints = remember { mutableStateListOf<Offset>() }

    val estW = if (barSize.width > 0) {
      barSize.width.toFloat()
    } else {
      with(density) { (if (isVertical) 52.dp else maxBarWidthDp).toPx() }
    }
    val estH = if (barSize.height > 0) {
      barSize.height.toFloat()
    } else {
      with(density) { (if (isVertical) 104.dp else 48.dp).toPx() }
    }

    val maxX = (containerW - estW - edgeMarginPx).coerceAtLeast(edgeMarginPx)
    val maxY = (containerH - estH - edgeMarginPx).coerceAtLeast(edgeMarginPx)

    val targetX = when (uiState.layout.dockMode) {
      BarDockMode.TOP, BarDockMode.BOTTOM -> ((containerW - estW) / 2f).coerceIn(edgeMarginPx, maxX)
      BarDockMode.LEFT -> edgeMarginPx
      BarDockMode.RIGHT -> maxX
      BarDockMode.FREE -> (uiState.layout.freeXFraction * containerW - estW / 2f).coerceIn(edgeMarginPx, maxX)
    }
    val targetY = when (uiState.layout.dockMode) {
      BarDockMode.TOP -> edgeMarginPx
      BarDockMode.BOTTOM -> maxY
      BarDockMode.LEFT, BarDockMode.RIGHT -> ((containerH - estH) / 2f).coerceIn(edgeMarginPx, maxY)
      BarDockMode.FREE -> (uiState.layout.freeYFraction * containerH - estH / 2f).coerceIn(edgeMarginPx, maxY)
    }

    val posX = remember { Animatable(targetX) }
    val posY = remember { Animatable(targetY) }

    LaunchedEffect(targetX, targetY, isDragging) {
      if (!isDragging) {
        wakePoints.clear()
        launch {
          posX.animateTo(
            targetValue = targetX,
            animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
          )
        }
        launch {
          posY.animateTo(
            targetValue = targetY,
            animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
          )
        }
      }
    }

    // Subtle liquid water-drop wake trail rendered only while actively dragging
    if (isDragging && wakePoints.isNotEmpty()) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val count = wakePoints.size
        wakePoints.forEachIndexed { i, point ->
          val ratio = (i + 1).toFloat() / count.toFloat()
          drawCircle(
            color = glass.accentBright.copy(alpha = 0.28f * ratio),
            radius = (8f + 16f * ratio).dp.toPx(),
            center = point,
          )
        }
      }
    }

    val dragModifier = Modifier
      .graphicsLayer {
        translationX = posX.value
        translationY = posY.value
        if (isDragging) {
          scaleX = 1.035f
          scaleY = 1.035f
        }
      }
      .onSizeChanged { barSize = it }
      .pointerInput(containerW, containerH, estW, estH) {
        detectDragGestures(
          onDragStart = {
            isDragging = true
            wakePoints.clear()
          },
          onDragCancel = {
            isDragging = false
            wakePoints.clear()
          },
          onDragEnd = {
            isDragging = false
            wakePoints.clear()
            val curX = posX.value
            val curY = posY.value
            val curMaxX = (containerW - estW - edgeMarginPx).coerceAtLeast(edgeMarginPx)
            val curMaxY = (containerH - estH - edgeMarginPx).coerceAtLeast(edgeMarginPx)
            val centerX = (curX + estW / 2f) / containerW
            val centerY = (curY + estH / 2f) / containerH

            val newDock = when {
              curY <= edgeMarginPx + snapThresholdPx -> BarDockMode.TOP
              curY >= curMaxY - snapThresholdPx -> BarDockMode.BOTTOM
              curX <= edgeMarginPx + snapThresholdPx -> BarDockMode.LEFT
              curX >= curMaxX - snapThresholdPx -> BarDockMode.RIGHT
              else -> BarDockMode.FREE
            }
            onPositionChanged(
              newDock,
              centerX.coerceIn(0.1f, 0.9f),
              centerY.coerceIn(0.03f, 0.96f),
            )
          },
          onDrag = { change, dragAmount ->
            change.consume()
            val curMaxX = (containerW - estW - edgeMarginPx).coerceAtLeast(edgeMarginPx)
            val curMaxY = (containerH - estH - edgeMarginPx).coerceAtLeast(edgeMarginPx)
            val nextX = (posX.value + dragAmount.x).coerceIn(edgeMarginPx, curMaxX)
            val nextY = (posY.value + dragAmount.y).coerceIn(edgeMarginPx, curMaxY)
            wakePoints.add(Offset(nextX + estW / 2f, nextY + estH / 2f))
            if (wakePoints.size > 7) wakePoints.removeAt(0)
            scope.launch {
              posX.snapTo(nextX)
              posY.snapTo(nextY)
            }
          },
        )
      }

    if (isVertical) {
      Column(
        modifier = dragModifier.testTag("floating_two_piece_bar"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        StatusDropletVertical(
          uiState = uiState,
          isDragging = isDragging,
          pauseAnimations = overlayCovering,
          onClick = onStatusPillTap,
        )
        MenuDotsCircle(
          isOpen = uiState.isMenuPanelOpen,
          hasUnread = uiState.hasUnreadNotification,
          isDragging = isDragging,
          pauseAnimations = overlayCovering,
          onClick = onMenuTap,
        )
      }
    } else {
      Row(
        modifier = dragModifier
          .widthIn(max = maxBarWidthDp)
          .testTag("floating_two_piece_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        StatusElongatedPill(
          uiState = uiState,
          isDragging = isDragging,
          pauseAnimations = overlayCovering,
          onClick = onStatusPillTap,
          modifier = Modifier.weight(1f),
        )
        MenuDotsCircle(
          isOpen = uiState.isMenuPanelOpen,
          hasUnread = uiState.hasUnreadNotification,
          isDragging = isDragging,
          pauseAnimations = overlayCovering,
          onClick = onMenuTap,
        )
      }
    }
  }
}

@Composable
private fun StatusElongatedPill(
  uiState: BrowserUiState,
  isDragging: Boolean,
  pauseAnimations: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val glass = LocalGlassTokens.current
  val displayText = uiState.liveNotification?.takeIf { it.isNotBlank() } ?: uiState.liveStatus
  val isNotif = !uiState.liveNotification.isNullOrBlank()
  val isActive = uiState.isStatusPanelOpen
  val borderBrush = liquidGlassBorderBrush(
    accentTint = if (isDragging || isActive || isNotif) glass.accentBright else Color.White,
    emphasis = isDragging || isActive || isNotif,
  )
  val cd = stringResource(R.string.cd_status_pill, displayText)

  Box(
    modifier = modifier
      .height(48.dp)
      .semantics { contentDescription = cd },
    contentAlignment = Alignment.Center,
  ) {
    WaterDropSurface(
      onClick = onClick,
      shape = RoundedCornerShape(50),
      fillBrush = if (isActive) {
        Brush.verticalGradient(
          listOf(glass.accent.copy(alpha = 0.28f), glass.barFillSecondary),
        )
      } else {
        Brush.verticalGradient(listOf(glass.barFill, glass.barFillSecondary))
      },
      borderColor = glass.barBorder,
      borderBrush = borderBrush,
      borderWidthDp = if (isDragging || isNotif || isActive) 1.35f else 1.05f,
      modifier = Modifier
        .fillMaxWidth()
        .height(36.dp)
        .testTag("bar_status_pill"),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        if (isNotif) {
          Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(13.dp),
          )
        } else {
          StatusPulseDot(
            networkKind = uiState.networkKind,
            isLoading = uiState.isLoading,
            animatePulse = uiState.isLoading && !pauseAnimations,
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        AnimatedContent(
          targetState = displayText,
          transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
          label = "live_status_text",
          modifier = Modifier.weight(1f, fill = false),
        ) { text ->
          Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = (-0.1).sp,
              shadow = Shadow(
                color = Color.Black.copy(alpha = 0.85f),
                offset = Offset(0f, 1.5f),
                blurRadius = 5f,
              ),
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (uiState.isLoading && uiState.progress in 1..99) {
        val fraction by animateFloatAsState(
          targetValue = (uiState.progress / 100f).coerceIn(0.08f, 1f),
          label = "pill_load_line",
        )
        Box(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth(fraction)
            .height(2.dp)
            .background(Brush.horizontalGradient(listOf(glass.accent, SeaEmerald))),
        )
      }
    }
  }
}

@Composable
private fun StatusDropletVertical(
  uiState: BrowserUiState,
  isDragging: Boolean,
  pauseAnimations: Boolean,
  onClick: () -> Unit,
) {
  val glass = LocalGlassTokens.current
  val displayText = uiState.liveNotification?.takeIf { it.isNotBlank() } ?: uiState.liveStatus
  val cd = stringResource(R.string.cd_status_pill, displayText)

  Box(
    modifier = Modifier
      .size(48.dp)
      .semantics { contentDescription = cd },
    contentAlignment = Alignment.Center,
  ) {
    WaterDropSurface(
      onClick = onClick,
      shape = CircleShape,
      fillBrush = Brush.verticalGradient(listOf(glass.barFill, glass.barFillSecondary)),
      borderColor = glass.barBorder,
      borderBrush = liquidGlassBorderBrush(
        accentTint = if (isDragging || uiState.isStatusPanelOpen) glass.accentBright else Color.White,
        emphasis = isDragging || uiState.isStatusPanelOpen,
      ),
      borderWidthDp = if (isDragging || uiState.isStatusPanelOpen) 1.35f else 1.05f,
      modifier = Modifier
        .size(38.dp)
        .testTag("bar_status_pill_vertical"),
    ) {
      StatusPulseDot(
        networkKind = uiState.networkKind,
        isLoading = uiState.isLoading,
        animatePulse = uiState.isLoading && !pauseAnimations,
        sizeDp = 10f,
      )
    }
  }
}

@Composable
private fun MenuDotsCircle(
  isOpen: Boolean,
  hasUnread: Boolean,
  isDragging: Boolean,
  pauseAnimations: Boolean,
  onClick: () -> Unit,
) {
  val glass = LocalGlassTokens.current
  val cd = stringResource(if (hasUnread) R.string.cd_menu_notification else R.string.cd_menu)
  val pulsing = hasUnread && !isOpen && !pauseAnimations

  Box(
    modifier = Modifier
      .size(48.dp)
      .semantics { contentDescription = cd },
    contentAlignment = Alignment.Center,
  ) {
    var heartbeatScale = 1f
    if (pulsing) {
      val infiniteTransition = rememberInfiniteTransition(label = "bell_heartbeat")
      val animScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
          animation = keyframes {
            durationMillis = 1200
            1.0f at 0
            1.16f at 140
            0.98f at 280
            1.10f at 420
            1.0f at 600
            1.0f at 1200
          },
          repeatMode = RepeatMode.Restart,
        ),
        label = "heartbeat_scale",
      )
      heartbeatScale = animScale

      val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.48f,
        animationSpec = infiniteRepeatable(
          animation = tween(durationMillis = 1200),
          repeatMode = RepeatMode.Restart,
        ),
        label = "halo_scale",
      )
      val haloAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
          animation = tween(durationMillis = 1200),
          repeatMode = RepeatMode.Restart,
        ),
        label = "halo_alpha",
      )
      Box(
        modifier = Modifier
          .size(38.dp)
          .graphicsLayer {
            scaleX = haloScale
            scaleY = haloScale
            alpha = haloAlpha
          }
          .clip(CircleShape)
          .background(SunsetCoral.copy(alpha = 0.45f)),
      )
    }

    val showBell = hasUnread && !isOpen
    WaterDropSurface(
      onClick = onClick,
      shape = CircleShape,
      fillBrush = when {
        isOpen -> Brush.verticalGradient(
          listOf(glass.accent.copy(alpha = 0.30f), glass.barFillSecondary),
        )
        showBell -> Brush.verticalGradient(
          listOf(SunsetCoral.copy(alpha = 0.42f), SunsetCoral.copy(alpha = 0.18f)),
        )
        else -> Brush.verticalGradient(listOf(glass.barFill, glass.barFillSecondary))
      },
      borderColor = glass.barBorder,
      borderBrush = liquidGlassBorderBrush(
        accentTint = when {
          showBell -> SunsetCoral
          isDragging || isOpen -> glass.accentBright
          else -> Color.White
        },
        emphasis = isDragging || isOpen || showBell,
      ),
      borderWidthDp = if (isDragging || isOpen || showBell) 1.35f else 1.05f,
      rippleColor = if (showBell) SunsetCoral else glass.accentBright,
      modifier = Modifier
        .size(38.dp)
        .graphicsLayer {
          scaleX = heartbeatScale
          scaleY = heartbeatScale
        }
        .testTag("bar_menu_button"),
    ) {
      AnimatedContent(
        targetState = showBell,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
        label = "dots_to_bell",
      ) { bell ->
        Icon(
          imageVector = if (bell) Icons.Rounded.NotificationsActive else Icons.Rounded.MoreHoriz,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(19.dp),
        )
      }
    }
  }
}

@Composable
private fun StatusPulseDot(
  networkKind: NetworkKind,
  isLoading: Boolean,
  animatePulse: Boolean,
  sizeDp: Float = 7f,
) {
  val glass = LocalGlassTokens.current
  val baseColor = when {
    networkKind == NetworkKind.OFFLINE -> SunsetCoral
    isLoading -> glass.accentBright
    else -> SeaEmerald
  }

  val alpha = if (animatePulse) {
    val transition = rememberInfiniteTransition(label = "status_pulse")
    val animAlpha by transition.animateFloat(
      initialValue = 0.4f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 560),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "status_dot_alpha",
    )
    animAlpha
  } else {
    1f
  }

  Box(
    modifier = Modifier
      .size(sizeDp.dp)
      .clip(CircleShape)
      .background(baseColor.copy(alpha = alpha)),
  )
}
