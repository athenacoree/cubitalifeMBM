package com.example.ui.components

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CalculatorMode
import com.example.model.CalculatorState
import com.example.model.CurrencyPairRate
import com.example.ui.theme.HavanaGold
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.SeaEmerald
import com.example.ui.theme.SunsetCoral
import java.util.Locale

@Composable
fun CalculatorOverlay(
  isOpen: Boolean,
  state: CalculatorState,
  onSelectMode: (CalculatorMode) -> Unit,
  onKeyPress: (String) -> Unit,
  onConvertInputChange: (String) -> Unit,
  onSelectRate: (String) -> Unit,
  onSwapDirection: () -> Unit,
  onAddRate: (from: String, to: String, factor: Double) -> Unit,
  onDeleteRate: (String) -> Unit,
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
      .padding(horizontal = 16.dp, vertical = 56.dp),
    contentAlignment = Alignment.Center,
  ) {
    val cardShape = RoundedCornerShape(28.dp)
    Column(
      modifier = Modifier
        .widthIn(max = 350.dp)
        .fillMaxWidth()
        .heightIn(max = 560.dp)
        .shadow(18.dp, cardShape)
        .clip(cardShape)
        .background(Brush.verticalGradient(listOf(Color(0xE00A2434), Color(0xD4061A26))))
        .border(1.dp, glass.panelBorder, cardShape)
        .clickable { /* consume inside */ }
        .padding(14.dp)
        .testTag("calculator_floating_overlay"),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.Calculate,
          contentDescription = null,
          tint = SeaEmerald,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.menu_calculator),
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onClose, modifier = Modifier.testTag("calculator_close_button")) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cd_close_calculator),
            tint = Color.White,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      // Mode selector pills: Básico | Monedas
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ModePill(
          label = stringResource(R.string.calc_mode_basic),
          selected = state.mode == CalculatorMode.BASIC,
          onClick = { onSelectMode(CalculatorMode.BASIC) },
          modifier = Modifier.weight(1f).testTag("calc_mode_basic"),
        )
        ModePill(
          label = stringResource(R.string.calc_mode_currency),
          selected = state.mode == CalculatorMode.CURRENCY,
          onClick = { onSelectMode(CalculatorMode.CURRENCY) },
          modifier = Modifier.weight(1f).testTag("calc_mode_currency"),
        )
      }

      if (state.mode == CalculatorMode.BASIC) {
        BasicCalculatorBody(state = state, onKeyPress = onKeyPress)
      } else {
        CurrencyConverterBody(
          state = state,
          onConvertInputChange = onConvertInputChange,
          onSelectRate = onSelectRate,
          onSwapDirection = onSwapDirection,
          onAddRate = onAddRate,
          onDeleteRate = onDeleteRate,
        )
      }
    }
  }
}

@Composable
private fun ModePill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val glass = LocalGlassTokens.current
  WaterDropSurface(
    onClick = onClick,
    shape = RoundedCornerShape(50),
    fillBrush = Brush.horizontalGradient(
      if (selected) listOf(glass.accent.copy(alpha = 0.72f), SeaEmerald.copy(alpha = 0.48f))
      else listOf(Color(0x4512384F), Color(0x300E2A3B)),
    ),
    borderColor = if (selected) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.2f),
    modifier = modifier.height(44.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = Color.White,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
    )
  }
}

@Composable
private fun BasicCalculatorBody(
  state: CalculatorState,
  onKeyPress: (String) -> Unit,
) {
  val glass = LocalGlassTokens.current

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // Display bubble
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(Color(0x440D3248))
        .border(0.85.dp, glass.panelBorder, RoundedCornerShape(20.dp))
        .padding(horizontal = 14.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.End,
    ) {
      Text(
        text = state.expression.ifBlank { " " },
        fontFamily = JetBrainsMono,
        fontSize = 13.sp,
        color = Color.White.copy(alpha = 0.68f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = state.resultText,
        fontFamily = JetBrainsMono,
        fontSize = 28.sp,
        fontWeight = FontWeight.Medium,
        color = glass.accentBright,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.End,
      )
    }

    val rows = listOf(
      listOf("C", "%", "⌫", "÷"),
      listOf("7", "8", "9", "×"),
      listOf("4", "5", "6", "-"),
      listOf("1", "2", "3", "+"),
      listOf("0", ".", "="),
    )

    rows.forEach { row ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        row.forEach { key ->
          val weight = if (key == "0") 2f else 1f
          val accent = when (key) {
            "=" -> SeaEmerald
            "C", "⌫" -> SunsetCoral
            "÷", "×", "-", "+", "%" -> HavanaGold
            else -> glass.accentBright
          }
          WaterDropSurface(
            onClick = { onKeyPress(key) },
            shape = RoundedCornerShape(50),
            fillBrush = Brush.verticalGradient(
              if (key == "=") listOf(SeaEmerald.copy(alpha = 0.72f), SeaEmerald.copy(alpha = 0.48f))
              else listOf(Color(0x4C154059), Color(0x360E2A3B)),
            ),
            borderColor = accent.copy(alpha = 0.42f),
            rippleColor = accent,
            modifier = Modifier
              .weight(weight)
              .height(48.dp)
              .testTag("calc_key_$key"),
          ) {
            if (key == "⌫") {
              Icon(
                imageVector = Icons.Rounded.Backspace,
                contentDescription = stringResource(R.string.cd_backspace),
                tint = SunsetCoral,
                modifier = Modifier.size(19.dp),
              )
            } else {
              Text(
                text = key,
                fontFamily = JetBrainsMono,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (key == "=") Color.White else accent,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CurrencyConverterBody(
  state: CalculatorState,
  onConvertInputChange: (String) -> Unit,
  onSelectRate: (String) -> Unit,
  onSwapDirection: () -> Unit,
  onAddRate: (from: String, to: String, factor: Double) -> Unit,
  onDeleteRate: (String) -> Unit,
) {
  val glass = LocalGlassTokens.current
  val selectedRate = state.rates.firstOrNull { it.id == state.selectedRateId } ?: state.rates.firstOrNull()

  var fromInput by remember { mutableStateOf("") }
  var toInput by remember { mutableStateOf("") }
  var factorInput by remember { mutableStateOf("") }
  var rateError by remember { mutableStateOf<String?>(null) }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (selectedRate != null) {
      val fromLabel = if (state.isSwapped) selectedRate.toLabel else selectedRate.fromLabel
      val toLabel = if (state.isSwapped) selectedRate.fromLabel else selectedRate.toLabel
      val amount = state.convertInput.replace(',', '.').toDoubleOrNull() ?: 0.0
      val converted = if (state.isSwapped) {
        if (selectedRate.factor > 0.0) amount / selectedRate.factor else 0.0
      } else {
        amount * selectedRate.factor
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(20.dp))
          .background(Color(0x440D3248))
          .border(0.85.dp, glass.panelBorder, RoundedCornerShape(20.dp))
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = state.convertInput,
            onValueChange = onConvertInputChange,
            label = { Text(fromLabel, color = glass.accentBright) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = glass.accentBright,
              unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
              focusedTextColor = Color.White,
              unfocusedTextColor = Color.White,
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("calc_convert_input"),
          )
          IconButton(onClick = onSwapDirection, modifier = Modifier.testTag("calc_swap_direction")) {
            Icon(
              imageVector = Icons.Rounded.SwapHoriz,
              contentDescription = stringResource(R.string.cd_swap_currency),
              tint = HavanaGold,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Text(
          text = "${formatCleanNumber(converted)} $toLabel",
          fontFamily = JetBrainsMono,
          fontSize = 20.sp,
          fontWeight = FontWeight.SemiBold,
          color = SeaEmerald,
          modifier = Modifier.align(Alignment.End),
        )
      }
    }

    // Add custom rate form (user sets real rates from their game)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedTextField(
        value = fromInput,
        onValueChange = { fromInput = it.take(8) },
        placeholder = { Text("De", fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = compactFieldColors(),
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = toInput,
        onValueChange = { toInput = it.take(8) },
        placeholder = { Text("A", fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = compactFieldColors(),
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = factorInput,
        onValueChange = { factorInput = it.take(10) },
        placeholder = { Text("×", fontSize = 11.sp, color = Color.White.copy(alpha = 0.55f)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        colors = compactFieldColors(),
        modifier = Modifier.weight(1f),
      )
      IconButton(
        onClick = {
          val f = factorInput.replace(',', '.').toDoubleOrNull()
          if (fromInput.isNotBlank() && toInput.isNotBlank() && f != null && f > 0.0) {
            onAddRate(fromInput.trim().uppercase(Locale.ROOT), toInput.trim().uppercase(Locale.ROOT), f)
            fromInput = ""
            toInput = ""
            factorInput = ""
            rateError = null
          } else {
            rateError = "Completa De, A y tasa mayor a 0"
          }
        },
        modifier = Modifier.testTag("calc_add_rate_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = stringResource(R.string.cd_add_rate),
          tint = SeaEmerald,
          modifier = Modifier.size(22.dp),
        )
      }
    }

    if (rateError != null) {
      Text(
        text = rateError.orEmpty(),
        style = MaterialTheme.typography.labelSmall,
        color = SunsetCoral,
      )
    }

    LazyColumn(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(max = 180.dp),
      verticalArrangement = Arrangement.spacedBy(5.dp),
      contentPadding = PaddingValues(vertical = 2.dp),
    ) {
      if (state.rates.isEmpty()) {
        item(key = "empty_rates") {
          Text(
            text = stringResource(R.string.calc_empty_rates),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.72f),
            modifier = Modifier.padding(6.dp),
          )
        }
      } else {
        items(state.rates, key = { it.id }) { rate ->
          RateRowBubble(
            rate = rate,
            selected = rate.id == selectedRate?.id,
            onClick = { onSelectRate(rate.id) },
            onDelete = { onDeleteRate(rate.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun RateRowBubble(
  rate: CurrencyPairRate,
  selected: Boolean,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val glass = LocalGlassTokens.current
  WaterDropSurface(
    onClick = onClick,
    shape = RoundedCornerShape(50),
    fillBrush = Brush.horizontalGradient(
      if (selected) listOf(glass.accent.copy(alpha = 0.36f), SeaEmerald.copy(alpha = 0.25f))
      else listOf(Color(0x4212384F), Color(0x300C2636)),
    ),
    borderColor = if (selected) SeaEmerald else Color.White.copy(alpha = 0.16f),
    modifier = Modifier
      .fillMaxWidth()
      .height(44.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(start = 12.dp, end = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.CurrencyExchange,
        contentDescription = null,
        tint = HavanaGold,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "1 ${rate.fromLabel} = ${formatCleanNumber(rate.factor)} ${rate.toLabel}",
        fontFamily = JetBrainsMono,
        fontSize = 11.5.sp,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      IconButton(onClick = onDelete) {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = stringResource(R.string.cd_delete_rate),
          tint = SunsetCoral.copy(alpha = 0.85f),
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun compactFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedBorderColor = LocalGlassTokens.current.accentBright,
  unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
  focusedTextColor = Color.White,
  unfocusedTextColor = Color.White,
)

private fun formatCleanNumber(value: Double): String {
  if (!value.isFinite()) return "0"
  return if (value % 1.0 == 0.0) {
    String.format(Locale.US, "%.0f", value)
  } else {
    String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
  }
}
