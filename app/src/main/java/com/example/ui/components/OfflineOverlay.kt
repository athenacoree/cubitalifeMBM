package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DEFAULT_CUBITA_URL
import com.example.model.MIRROR_CUBITA_URL
import com.example.ui.theme.HavanaDeepNavy
import com.example.ui.theme.HavanaOcean
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.SunsetCoral

@Composable
fun OfflineOverlay(
  currentUrl: String,
  errorDetail: String,
  onRetry: () -> Unit,
  onSwitchMirror: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val glass = LocalGlassTokens.current
  val currentHost = runCatching { Uri.parse(currentUrl).host }.getOrNull() ?: "cubitalife.com"
  val alternateMirror = if (currentUrl.contains("cubitalife.net", ignoreCase = true)) {
    DEFAULT_CUBITA_URL
  } else {
    MIRROR_CUBITA_URL
  }
  val alternateHost = runCatching { Uri.parse(alternateMirror).host }.getOrNull() ?: "cubitalife.net"

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(HavanaOcean, HavanaDeepNavy),
        ),
      )
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 420.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(28.dp))
        .background(glass.panelFill)
        .border(1.dp, glass.panelBorder, RoundedCornerShape(28.dp))
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(64.dp)
          .clip(CircleShape)
          .background(SunsetCoral.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.CloudOff,
          contentDescription = null,
          tint = SunsetCoral,
          modifier = Modifier.size(30.dp),
        )
      }

      Text(
        text = stringResource(R.string.offline_title),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )

      Text(
        text = stringResource(R.string.offline_body, currentHost),
        style = MaterialTheme.typography.bodyMedium,
        color = glass.mutedText,
        textAlign = TextAlign.Center,
      )

      Text(
        text = errorDetail,
        style = MaterialTheme.typography.labelMedium,
        color = SunsetCoral.copy(alpha = 0.9f),
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(4.dp))

      Button(
        onClick = onRetry,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("offline_retry_button"),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      ) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(text = stringResource(R.string.offline_retry))
      }

      OutlinedButton(
        onClick = { onSwitchMirror(alternateMirror) },
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("offline_switch_mirror_button"),
        shape = RoundedCornerShape(18.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.SwapHoriz,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(text = stringResource(R.string.offline_switch_mirror, alternateHost))
      }
    }
  }
}
