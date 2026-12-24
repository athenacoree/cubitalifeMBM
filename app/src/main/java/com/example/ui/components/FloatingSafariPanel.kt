package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BarDockMode
import com.example.model.BrowserUiState
import com.example.model.GameRoute
import com.example.model.GlassOpacityLevel
import com.example.model.LiquidAccentPreset
import com.example.model.RouteCategory
import com.example.ui.theme.CaribbeanAqua
import com.example.ui.theme.HavanaGold
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.SeaEmerald
import com.example.ui.theme.SunsetCoral

private val LiquidLabelShadow = Shadow(
  color = Color.Black.copy(alpha = 0.88f),
  offset = Offset(0f, 1.5f),
  blurRadius = 5f,
)

/**
 * 3-Dots Priority Menu: loose, independent crystal-transparent floating oval bubbles
 * with NO enclosing box or border (and NO YouTube — YouTube lives only in the status pill).
 * Order: #1 Notification -> #2 Pinned Favorites -> #3 Recent Visits -> #4 Live Game Routes.
 */
@Composable
fun FloatingMenuPanel(
  uiState: BrowserUiState,
  onDismiss: () -> Unit,
  onNavigateRoute: (GameRoute) -> Unit,
  onTogglePinRoute: (GameRoute) -> Unit,
  onMovePinnedFavorite: (key: String, delta: Int) -> Unit,
  onDismissNotification: () -> Unit,
  onRefreshMenu: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val glass = LocalGlassTokens.current
  var searchQuery by remember { mutableStateOf("") }

  LaunchedEffect(uiState.isMenuPanelOpen) {
    if (!uiState.isMenuPanelOpen) searchQuery = ""
  }

  val pinnedKeys = uiState.pinnedFavoriteKeys
  val pinnedKeySet = remember(pinnedKeys) { pinnedKeys.toSet() }
  val normalizedQuery = searchQuery.trim().lowercase()

  val pinnedRoutes = remember(uiState.discoveredRoutes, uiState.recentRoutes, pinnedKeys, normalizedQuery) {
    val all = (uiState.discoveredRoutes + uiState.recentRoutes).associateBy { it.favoriteKey() }
    pinnedKeys.mapNotNull { all[it] }
      .filter { normalizedQuery.isBlank() || it.label.lowercase().contains(normalizedQuery) }
  }

  val recentUnpinned = remember(uiState.recentRoutes, pinnedKeySet, normalizedQuery) {
    uiState.recentRoutes
      .filterNot { it.favoriteKey() in pinnedKeySet }
      .filter { normalizedQuery.isBlank() || it.label.lowercase().contains(normalizedQuery) }
      .take(3)
  }

  val remainingLive = remember(uiState.discoveredRoutes, pinnedKeySet, recentUnpinned, normalizedQuery) {
    val recentKeys = recentUnpinned.map { it.favoriteKey() }.toSet()
    uiState.discoveredRoutes
      .filterNot { it.favoriteKey() in pinnedKeySet || it.favoriteKey() in recentKeys }
      .filter { normalizedQuery.isBlank() || it.label.lowercase().contains(normalizedQuery) }
      .sortedWith(
        compareByDescending<GameRoute> { it.isLiveScene }
          .thenBy { categoryPriority(it.category) }
          .thenBy { it.label.lowercase() },
      )
  }

  val showSearchPill = uiState.discoveredRoutes.size >= 2 || searchQuery.isNotBlank()

  FloatingBubblesOverlay(
    visible = uiState.isMenuPanelOpen,
    dockMode = uiState.layout.dockMode,
    onDismiss = onDismiss,
    panelTag = "floating_menu_panel",
    modifier = modifier,
  ) {
    if (showSearchPill) {
      MenuSearchOvalPill(
        query = searchQuery,
        onQueryChange = { searchQuery = it },
        onClear = { searchQuery = "" },
      )
      Spacer(modifier = Modifier.height(6.dp))
    }

    LazyColumn(
      verticalArrangement = Arrangement.spacedBy(2.dp),
      contentPadding = PaddingValues(vertical = 2.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Priority #1: Live incoming notification
      val liveNotif = uiState.liveNotification?.takeIf { it.isNotBlank() && normalizedQuery.isBlank() }
      if (liveNotif != null) {
        item(key = "priority_notification") {
          OvalWaterBubble(
            label = liveNotif,
            icon = Icons.Rounded.NotificationsActive,
            accent = SunsetCoral,
            onClick = {
              onDismissNotification()
              onDismiss()
            },
            testTag = "menu_priority_notification",
          )
        }
      }

      // Priority #2: Ordered pinned favorite shortcuts (long-press any bubble to pin/unpin, arrows reorder)
      items(pinnedRoutes.size, key = { idx -> "pin_${pinnedRoutes[idx].favoriteKey()}" }) { idx ->
        val route = pinnedRoutes[idx]
        val favKey = route.favoriteKey()
        val canReorder = normalizedQuery.isBlank() && pinnedKeys.size > 1
        PinnedReorderBubble(
          route = route,
          canMoveUp = canReorder && pinnedKeys.indexOf(favKey) > 0,
          canMoveDown = canReorder && pinnedKeys.indexOf(favKey) in 0 until pinnedKeys.lastIndex,
          onClick = { onNavigateRoute(route) },
          onLongClick = { onTogglePinRoute(route) },
          onMoveUp = { onMovePinnedFavorite(favKey, -1) },
          onMoveDown = { onMovePinnedFavorite(favKey, 1) },
        )
      }

      // Priority #3: Recent visited sections
      items(recentUnpinned, key = { "rec_${it.favoriteKey()}" }) { route ->
        OvalWaterBubble(
          label = route.label,
          icon = Icons.Rounded.History,
          accent = glass.accentBright,
          onClick = { onNavigateRoute(route) },
          onLongClick = { onTogglePinRoute(route) },
          testTag = "menu_recent_${route.category.name.lowercase()}",
        )
      }

      // Priority #4: Remaining live in-game routes & scene actions
      if (remainingLive.isEmpty() && pinnedRoutes.isEmpty() && recentUnpinned.isEmpty()) {
        item(key = "menu_refresh") {
          OvalWaterBubble(
            label = stringResource(R.string.menu_refresh_game_items),
            icon = Icons.Rounded.Refresh,
            accent = glass.accentBright,
            onClick = {
              searchQuery = ""
              onRefreshMenu()
            },
            testTag = "panel_refresh_items_bubble",
          )
        }
      } else {
        items(remainingLive, key = { "live_${it.url}" }) { route ->
          val (icon, tint) = categoryVisual(route.category)
          OvalWaterBubble(
            label = route.label,
            icon = icon,
            accent = tint,
            onClick = { onNavigateRoute(route) },
            onLongClick = { onTogglePinRoute(route) },
            testTag = "menu_bubble_${route.category.name.lowercase()}",
          )
        }
      }
    }
  }
}

@Composable
private fun MenuSearchOvalPill(
  query: String,
  onQueryChange: (String) -> Unit,
  onClear: () -> Unit,
) {
  val glass = LocalGlassTokens.current
  val oval = RoundedCornerShape(50)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(44.dp)
      .clip(oval)
      .background(Brush.verticalGradient(listOf(glass.barFill, glass.panelCard)))
      .border(1.1.dp, liquidGlassBorderBrush(glass.accentBright, emphasis = query.isNotBlank()), oval)
      .padding(start = 14.dp, end = if (query.isNotBlank()) 0.dp else 14.dp)
      .testTag("menu_search_pill"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = Icons.Rounded.Search,
      contentDescription = null,
      tint = glass.accentBright,
      modifier = Modifier.size(16.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
      if (query.isEmpty()) {
        Text(
          text = stringResource(R.string.menu_search_hint),
          style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.sp,
            shadow = LiquidLabelShadow,
          ),
          color = Color.White.copy(alpha = 0.72f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.labelLarge.copy(
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color.White,
          shadow = LiquidLabelShadow,
        ),
        cursorBrush = SolidColor(glass.accentBright),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("menu_search_input"),
      )
    }
    if (query.isNotBlank()) {
      IconButton(onClick = onClear, modifier = Modifier.testTag("menu_search_clear")) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = stringResource(R.string.cd_clear_search),
          tint = Color.White,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun PinnedReorderBubble(
  route: GameRoute,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    OvalWaterBubble(
      label = route.label,
      icon = Icons.Rounded.Star,
      accent = HavanaGold,
      onClick = onClick,
      onLongClick = onLongClick,
      testTag = "menu_pinned_${route.category.name.lowercase()}",
      modifier = Modifier.weight(1f),
    )
    if (canMoveUp || canMoveDown) {
      IconButton(
        onClick = onMoveUp,
        enabled = canMoveUp,
        modifier = Modifier.testTag("fav_move_up_${route.category.name.lowercase()}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.KeyboardArrowUp,
          contentDescription = stringResource(R.string.cd_move_up),
          tint = if (canMoveUp) Color.White else Color.White.copy(alpha = 0.25f),
          modifier = Modifier.size(18.dp),
        )
      }
      IconButton(
        onClick = onMoveDown,
        enabled = canMoveDown,
        modifier = Modifier.testTag("fav_move_down_${route.category.name.lowercase()}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.KeyboardArrowDown,
          contentDescription = stringResource(R.string.cd_move_down),
          tint = if (canMoveDown) Color.White else Color.White.copy(alpha = 0.25f),
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

/**
 * Independent Status Pill Menu: loose, independent crystal-transparent floating oval bubbles
 * with NO enclosing box/border. Contains Status, YouTube, Libros, Calculadora, plus loose
 * floating color droplets and an independent opacity glass pill.
 */
@Composable
fun StatusExtrasPanel(
  uiState: BrowserUiState,
  onDismiss: () -> Unit,
  onOpenYouTube: () -> Unit,
  onOpenBooks: () -> Unit,
  onOpenCalculator: () -> Unit,
  onToggleGlassHud: () -> Unit,
  onToggleAutoDim: () -> Unit,
  onSelectAccent: (LiquidAccentPreset) -> Unit,
  onCycleOpacity: () -> Unit,
  onDismissNotification: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val glass = LocalGlassTokens.current
  val opacityLabel = stringResource(
    when (uiState.layout.glassOpacity) {
      GlassOpacityLevel.SUBTLE -> R.string.opacity_subtle
      GlassOpacityLevel.MEDIUM -> R.string.opacity_medium
      GlassOpacityLevel.STRONG -> R.string.opacity_strong
    },
  )

  FloatingBubblesOverlay(
    visible = uiState.isStatusPanelOpen,
    dockMode = uiState.layout.dockMode,
    onDismiss = onDismiss,
    panelTag = "floating_status_extras_panel",
    modifier = modifier,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(2.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      OvalWaterBubble(
        label = uiState.liveNotification?.takeIf { it.isNotBlank() } ?: uiState.liveStatus,
        icon = Icons.Rounded.NotificationsActive,
        accent = if (!uiState.liveNotification.isNullOrBlank()) SunsetCoral else SeaEmerald,
        onClick = {
          onDismissNotification()
          onDismiss()
        },
        testTag = "status_current_bubble",
      )

      OvalWaterBubble(
        label = stringResource(R.string.menu_youtube),
        icon = Icons.Rounded.PlayCircle,
        accent = SunsetCoral,
        onClick = onOpenYouTube,
        testTag = "status_youtube_bubble",
      )

      OvalWaterBubble(
        label = stringResource(R.string.menu_books),
        icon = Icons.Rounded.MenuBook,
        accent = HavanaGold,
        onClick = onOpenBooks,
        testTag = "status_books_bubble",
      )

      OvalWaterBubble(
        label = stringResource(R.string.menu_calculator),
        icon = Icons.Rounded.Calculate,
        accent = SeaEmerald,
        onClick = onOpenCalculator,
        testTag = "status_calculator_bubble",
      )

      OvalWaterBubble(
        label = stringResource(
          if (uiState.layout.glassHudMode) R.string.hud_mode_glass else R.string.hud_mode_original,
        ),
        icon = Icons.Rounded.AutoAwesome,
        accent = if (uiState.layout.glassHudMode) glass.accentBright else Color.White,
        onClick = {
          onToggleGlassHud()
          onDismiss()
        },
        testTag = "status_glass_hud_toggle",
      )

      OvalWaterBubble(
        label = stringResource(
          if (uiState.layout.autoDimEnabled) R.string.auto_dim_on else R.string.auto_dim_off,
        ),
        icon = Icons.Rounded.Brightness4,
        accent = if (uiState.layout.autoDimEnabled) HavanaGold else Color.White,
        onClick = {
          onToggleAutoDim()
          onDismiss()
        },
        testTag = "status_auto_dim_toggle",
      )

      // Loose independent floating color droplets + loose opacity glass bubble (no outer box!)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
          AccentDropletDot(
            color = CaribbeanAqua,
            contentDescription = stringResource(R.string.accent_aqua_desc),
            selected = uiState.layout.accentPreset == LiquidAccentPreset.AQUA,
            onClick = { onSelectAccent(LiquidAccentPreset.AQUA) },
            testTag = "accent_aqua",
          )
          AccentDropletDot(
            color = SunsetCoral,
            contentDescription = stringResource(R.string.accent_coral_desc),
            selected = uiState.layout.accentPreset == LiquidAccentPreset.CORAL,
            onClick = { onSelectAccent(LiquidAccentPreset.CORAL) },
            testTag = "accent_coral",
          )
          AccentDropletDot(
            color = HavanaGold,
            contentDescription = stringResource(R.string.accent_gold_desc),
            selected = uiState.layout.accentPreset == LiquidAccentPreset.GOLD,
            onClick = { onSelectAccent(LiquidAccentPreset.GOLD) },
            testTag = "accent_gold",
          )
        }

        Box(
          modifier = Modifier
            .height(48.dp)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = onCycleOpacity,
            )
            .testTag("cycle_opacity_touch_target"),
          contentAlignment = Alignment.Center,
        ) {
          WaterDropSurface(
            onClick = onCycleOpacity,
            shape = RoundedCornerShape(50),
            fillBrush = Brush.verticalGradient(listOf(glass.barFill, glass.panelCard)),
            borderColor = glass.panelBorder,
            borderBrush = liquidGlassBorderBrush(accentTint = glass.accentBright, emphasis = false),
            borderWidthDp = 1.05f,
            modifier = Modifier
              .height(34.dp)
              .testTag("cycle_opacity_button"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Opacity,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = opacityLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Bold,
                  shadow = LiquidLabelShadow,
                ),
                color = Color.White,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AccentDropletDot(
  color: Color,
  contentDescription: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Box(
    modifier = Modifier
      .size(48.dp)
      .clip(CircleShape)
      .semantics { this.contentDescription = contentDescription }
      .clickable(onClick = onClick)
      .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .size(28.dp)
        .clip(CircleShape)
        .background(color.copy(alpha = if (selected) 0.72f else 0.36f))
        .border(
          width = if (selected) 1.6.dp else 1.0.dp,
          brush = liquidGlassBorderBrush(accentTint = color, emphasis = selected),
          shape = CircleShape,
        ),
    )
  }
}

/**
 * Container with NO background box, NO border, and NO shadow around the menu items.
 * Bubbles float directly over the live game like loose drops of liquid glass.
 */
@Composable
private fun FloatingBubblesOverlay(
  visible: Boolean,
  dockMode: BarDockMode,
  onDismiss: () -> Unit,
  panelTag: String,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val glass = LocalGlassTokens.current
  val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()

  val panelAlignment = when (dockMode) {
    BarDockMode.TOP -> Alignment.TopCenter
    BarDockMode.BOTTOM -> Alignment.BottomCenter
    BarDockMode.LEFT -> Alignment.CenterStart
    BarDockMode.RIGHT -> Alignment.CenterEnd
    BarDockMode.FREE -> Alignment.Center
  }

  val topPad = if (dockMode == BarDockMode.TOP) 60.dp else 14.dp
  val bottomPad = if (dockMode == BarDockMode.BOTTOM) 60.dp else 14.dp
  val startPad = if (dockMode == BarDockMode.LEFT) 64.dp else 14.dp
  val endPad = if (dockMode == BarDockMode.RIGHT) 64.dp else 14.dp

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
    modifier = modifier.fillMaxSize(),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(glass.scrim)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss,
        )
        .padding(cutoutPadding)
        .padding(top = topPad, bottom = bottomPad, start = startPad, end = endPad),
    ) {
      AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
          initialScale = 0.88f,
          animationSpec = spring(dampingRatio = 0.64f, stiffness = 480f),
        ) + fadeIn(),
        exit = scaleOut(targetScale = 0.90f) + fadeOut(),
        modifier = Modifier.align(panelAlignment),
      ) {
        Column(
          modifier = Modifier
            .widthIn(min = 248.dp, max = 286.dp)
            .heightIn(max = 370.dp)
            .testTag(panelTag),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          content()
        }
      }
    }
  }
}

@Composable
fun OvalWaterBubble(
  label: String,
  icon: ImageVector,
  accent: Color,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
  trailingIcon: ImageVector? = null,
  borderOverride: Color? = null,
  onLongClick: (() -> Unit)? = null,
) {
  val glass = LocalGlassTokens.current
  val ovalShape = RoundedCornerShape(50)

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(48.dp),
    contentAlignment = Alignment.Center,
  ) {
    WaterDropSurface(
      onClick = onClick,
      onLongClick = onLongClick,
      shape = ovalShape,
      fillBrush = Brush.verticalGradient(
        listOf(glass.barFill, glass.panelCard),
      ),
      borderColor = borderOverride ?: glass.panelBorder,
      borderBrush = liquidGlassBorderBrush(
        accentTint = borderOverride ?: accent,
        emphasis = false,
      ),
      rippleColor = accent,
      borderWidthDp = 1.15f,
      modifier = Modifier
        .fillMaxWidth()
        .height(40.dp)
        .testTag(testTag),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.22f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp),
          )
        }
        Spacer(modifier = Modifier.width(9.dp))
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge.copy(
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            shadow = LiquidLabelShadow,
          ),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (trailingIcon != null) {
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}

private fun categoryPriority(category: RouteCategory): Int = when (category) {
  RouteCategory.CHAT_INPUT -> 0
  RouteCategory.STORE -> 1
  RouteCategory.ANNOUNCEMENT -> 2
  RouteCategory.CURRENCY -> 3
  RouteCategory.CUSTOMIZE -> 4
  RouteCategory.HOME -> 5
  RouteCategory.WORK -> 6
  RouteCategory.PEOPLE -> 7
  RouteCategory.SOCIAL -> 8
  RouteCategory.MAP -> 9
  RouteCategory.SETTINGS -> 10
  RouteCategory.OTHER -> 11
}

private fun categoryVisual(category: RouteCategory): Pair<ImageVector, Color> = when (category) {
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
