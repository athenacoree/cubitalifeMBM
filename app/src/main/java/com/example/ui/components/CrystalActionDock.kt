package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BarDockMode
import com.example.model.GameRoute
import com.example.model.RouteCategory
import com.example.ui.theme.CaribbeanAqua
import com.example.ui.theme.HavanaGold
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.SeaEmerald
import com.example.ui.theme.SunsetCoral

private val DockTextShadow = Shadow(
  color = Color.Black.copy(alpha = 0.88f),
  offset = Offset(0f, 1.5f),
  blurRadius = 4f,
)

private val DockPrimaryCategories = setOf(
  RouteCategory.STORE,
  RouteCategory.ANNOUNCEMENT,
  RouteCategory.CURRENCY,
  RouteCategory.CUSTOMIZE,
  RouteCategory.HOME,
  RouteCategory.WORK,
  RouteCategory.PEOPLE,
  RouteCategory.SOCIAL,
  RouteCategory.MAP,
)

/**
 * Crystal-clear loose floating replacement dock for the real primary buttons currently visible
 * inside Cubita Life (Tienda, Chat, Casa, Trabajo, Anuncios, Personas, etc.).
 * Shown ONLY when glassHudMode is ON and real in-scene controls are detected — zero fake buttons!
 */
@Composable
fun CrystalActionDock(
  visible: Boolean,
  routes: List<GameRoute>,
  pinnedFavoriteKeys: List<String>,
  barDockMode: BarDockMode,
  onTriggerRoute: (GameRoute) -> Unit,
  modifier: Modifier = Modifier,
) {
  val glass = LocalGlassTokens.current
  val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()

  val dockActions = remember(routes, pinnedFavoriteKeys) {
    val liveClickables = routes
      .filter { it.isLiveScene && it.actionType == "click" && it.category in DockPrimaryCategories }
      .distinctBy { it.label.lowercase() }

    val pinnedIndexMap = pinnedFavoriteKeys.withIndex().associate { (idx, key) -> key to idx }
    liveClickables
      .sortedWith(
        compareBy<GameRoute> { pinnedIndexMap[it.favoriteKey()] ?: Int.MAX_VALUE }
          .thenBy { dockOrder(it.category) },
      )
      .take(6)
  }

  val showDock = visible && dockActions.isNotEmpty()
  val bottomOffset = if (barDockMode == BarDockMode.BOTTOM) 66.dp else 14.dp

  Box(
    modifier = modifier
      .fillMaxSize()
      .padding(cutoutPadding)
      .padding(bottom = bottomOffset, start = 10.dp, end = 10.dp),
    contentAlignment = Alignment.BottomCenter,
  ) {
    AnimatedVisibility(
      visible = showDock,
      enter = fadeIn() + slideInVertically { it / 2 },
      exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 460.dp)
          .testTag("crystal_action_dock"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        dockActions.forEach { route ->
          val (icon, tint) = dockVisual(route.category)
          CrystalDockButton(
            label = route.label,
            icon = icon,
            accent = tint,
            barFill = glass.barFill,
            panelCard = glass.panelCard,
            onClick = { onTriggerRoute(route) },
          )
        }
      }
    }
  }
}

@Composable
private fun CrystalDockButton(
  label: String,
  icon: ImageVector,
  accent: Color,
  barFill: Color,
  panelCard: Color,
  onClick: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .widthIn(min = 48.dp, max = 64.dp)
      .semantics { contentDescription = label },
  ) {
    Box(
      modifier = Modifier.size(48.dp),
      contentAlignment = Alignment.Center,
    ) {
      WaterDropSurface(
        onClick = onClick,
        shape = CircleShape,
        fillBrush = Brush.verticalGradient(listOf(barFill, panelCard)),
        borderColor = accent,
        borderBrush = liquidGlassBorderBrush(accentTint = accent, emphasis = false),
        rippleColor = accent,
        borderWidthDp = 1.15f,
        modifier = Modifier
          .size(42.dp)
          .testTag("dock_btn_${label.lowercase().take(12)}"),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(20.dp),
        )
      }
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        shadow = DockTextShadow,
      ),
      color = Color.White,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

private fun dockOrder(category: RouteCategory): Int = when (category) {
  RouteCategory.HOME -> 0
  RouteCategory.STORE -> 1
  RouteCategory.SOCIAL -> 2
  RouteCategory.WORK -> 3
  RouteCategory.ANNOUNCEMENT -> 4
  RouteCategory.CURRENCY -> 5
  RouteCategory.CUSTOMIZE -> 6
  RouteCategory.PEOPLE -> 7
  RouteCategory.MAP -> 8
  else -> 9
}

private fun dockVisual(category: RouteCategory): Pair<ImageVector, Color> = when (category) {
  RouteCategory.STORE -> Icons.Rounded.Storefront to SunsetCoral
  RouteCategory.ANNOUNCEMENT -> Icons.Rounded.Campaign to HavanaGold
  RouteCategory.CURRENCY -> Icons.Rounded.MonetizationOn to HavanaGold
  RouteCategory.CUSTOMIZE -> Icons.Rounded.Checkroom to CaribbeanAqua
  RouteCategory.WORK -> Icons.Rounded.Work to HavanaGold
  RouteCategory.HOME -> Icons.Rounded.Home to SeaEmerald
  RouteCategory.PEOPLE -> Icons.Rounded.Groups to Color(0xFF9EC0FF)
  RouteCategory.CHAT_INPUT -> Icons.Rounded.Keyboard to CaribbeanAqua
  RouteCategory.SOCIAL -> Icons.Rounded.Forum to Color(0xFF9EC0FF)
  RouteCategory.MAP -> Icons.Rounded.Map to SeaEmerald
  RouteCategory.SETTINGS -> Icons.Rounded.Settings to CaribbeanAqua
  RouteCategory.OTHER -> Icons.Rounded.AutoAwesome to CaribbeanAqua
}
