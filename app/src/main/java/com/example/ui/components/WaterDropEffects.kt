package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * Interactive crystal-clear Liquid Glass surface that reacts to taps like touching water:
 * - Crisp iPhone-style specular rim border + delicate top sheen highlight
 * - Soft elastic squish & bounce scale pulse
 * - Concentric expanding translucent water rings originating from exact tap point
 * - Optional long-press callback with haptic feedback (e.g., pin/unpin favorite routes)
 */
@Composable
fun WaterDropSurface(
  onClick: () -> Unit,
  shape: Shape,
  fillBrush: Brush,
  borderColor: Color,
  modifier: Modifier = Modifier,
  borderBrush: Brush? = null,
  showGlassHighlight: Boolean = true,
  onLongClick: (() -> Unit)? = null,
  contentAlignment: Alignment = Alignment.Center,
  rippleColor: Color = LocalGlassTokens.current.accentBright,
  borderWidthDp: Float = 1.05f,
  content: @Composable BoxScope.() -> Unit,
) {
  val scope = rememberCoroutineScope()
  val haptics = LocalHapticFeedback.current
  val viewConfig = LocalViewConfiguration.current
  val scale = remember { Animatable(1f) }
  val rippleProgress = remember { Animatable(0f) }
  val rippleAlpha = remember { Animatable(0f) }
  var tapOrigin by remember { mutableStateOf(Offset.Unspecified) }

  val resolvedBorderModifier = if (borderBrush != null) {
    Modifier.border(width = borderWidthDp.dp, brush = borderBrush, shape = shape)
  } else {
    Modifier.border(width = borderWidthDp.dp, color = borderColor, shape = shape)
  }

  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
      }
      .clip(shape)
      .background(fillBrush)
      .then(resolvedBorderModifier)
      .semantics { role = Role.Button }
      .pointerInput(onLongClick != null) {
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          tapOrigin = down.position
          var longPressFired = false

          scope.launch {
            scale.animateTo(
              targetValue = 0.92f,
              animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
            )
          }
          scope.launch {
            rippleProgress.snapTo(0f)
            rippleAlpha.snapTo(0.88f)
            launch {
              rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
              )
            }
            launch {
              rippleAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
              )
            }
          }

          val longPressJob = if (onLongClick != null) {
            scope.launch {
              delay(viewConfig.longPressTimeoutMillis)
              longPressFired = true
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onLongClick()
            }
          } else {
            null
          }

          val up = waitForUpOrCancellation()
          longPressJob?.cancel()

          scope.launch {
            scale.animateTo(
              targetValue = 1.05f,
              animationSpec = spring(dampingRatio = 0.42f, stiffness = 560f),
            )
            scale.animateTo(
              targetValue = 1f,
              animationSpec = spring(dampingRatio = 0.58f, stiffness = 360f),
            )
          }
          if (up != null && !up.isConsumed && !longPressFired) {
            up.consume()
            onClick()
          }
        }
      },
    contentAlignment = contentAlignment,
  ) {
    if (showGlassHighlight) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val w = size.width
        val h = size.height
        val inset = w * 0.14f
        drawLine(
          brush = Brush.horizontalGradient(
            colors = listOf(
              Color.Transparent,
              Color.White.copy(alpha = 0.55f),
              Color.Transparent,
            ),
            startX = inset,
            endX = w - inset,
          ),
          start = Offset(inset, 1.3.dp.toPx()),
          end = Offset(w - inset, 1.3.dp.toPx()),
          strokeWidth = 0.9.dp.toPx(),
        )
        drawLine(
          brush = Brush.horizontalGradient(
            colors = listOf(
              Color.Transparent,
              Color.White.copy(alpha = 0.24f),
              Color.Transparent,
            ),
            startX = w * 0.22f,
            endX = w * 0.78f,
          ),
          start = Offset(w * 0.22f, h - 1.3.dp.toPx()),
          end = Offset(w * 0.78f, h - 1.3.dp.toPx()),
          strokeWidth = 0.75.dp.toPx(),
        )
      }
    }

    content()

    if (rippleAlpha.value > 0.01f) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val center = if (tapOrigin != Offset.Unspecified) {
          tapOrigin
        } else {
          Offset(size.width / 2f, size.height / 2f)
        }
        val maxRadius = hypot(size.width, size.height) * 0.88f
        val p = rippleProgress.value
        val a = rippleAlpha.value

        val outerR = (maxRadius * p).coerceAtLeast(1f)
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              Color.Transparent,
              rippleColor.copy(alpha = a * 0.24f),
              Color.White.copy(alpha = a * 0.52f),
              Color.Transparent,
            ),
            center = center,
            radius = outerR,
          ),
          radius = outerR,
          center = center,
        )
        drawCircle(
          color = Color.White.copy(alpha = a * 0.58f),
          radius = outerR,
          center = center,
          style = Stroke(width = (2.5f * (1f - p * 0.65f)).dp.toPx()),
        )

        if (p > 0.14f) {
          val innerP = ((p - 0.14f) / 0.86f).coerceIn(0f, 1f)
          val innerR = (maxRadius * innerP * 0.72f).coerceAtLeast(1f)
          drawCircle(
            color = rippleColor.copy(alpha = a * 0.45f),
            radius = innerR,
            center = center,
            style = Stroke(width = (1.6f * (1f - innerP * 0.5f)).dp.toPx()),
          )
        }
      }
    }
  }
}

/**
 * Reusable crisp iPhone Liquid Glass specular rim brush.
 */
fun liquidGlassBorderBrush(accentTint: Color, emphasis: Boolean = false): Brush {
  val brightAlpha = if (emphasis) 0.96f else 0.82f
  val midAlpha = if (emphasis) 0.65f else 0.34f
  val bottomAlpha = if (emphasis) 0.82f else 0.58f
  return Brush.linearGradient(
    colors = listOf(
      Color.White.copy(alpha = brightAlpha),
      accentTint.copy(alpha = midAlpha),
      Color.White.copy(alpha = bottomAlpha),
    ),
  )
}
