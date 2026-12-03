package ge.usltd.btu_classroom.feature.diagnostics

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.os.PersistableBundle
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ge.usltd.btu_classroom.BuildConfig
import ge.usltd.btu_classroom.R
import ge.usltd.btu_classroom.core.auth.AuthTelemetryState
import ge.usltd.btu_classroom.core.network.BtuRoutes
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Only reads the in-memory cookie on a deliberate reveal or copy in a debug build. */
@Composable
internal fun SessionCookieDebugRow(telemetry: AuthTelemetryState, onReadCookie: () -> String?) {
  if (!BuildConfig.DEBUG) return
  val context = LocalContext.current
  val ready = telemetry.sessionCaptured && !telemetry.isBusy
  var revealedValue by remember(telemetry.cookieRevision, ready) { mutableStateOf<String?>(null) }
  val isRevealed = revealedValue != null
  LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { revealedValue = null }
  DisposableEffect(context, isRevealed) {
    val flag = WindowManager.LayoutParams.FLAG_SECURE
    val window = context.activityForDiagnostics()?.window
    val added = isRevealed && window != null && window.attributes.flags and flag == 0
    if (added) window?.addFlags(flag)
    onDispose { if (added) window?.clearFlags(flag) }
  }
  val locale = LocalConfiguration.current.locales[0]
  val verifiedAt = telemetry.lastVerifiedAt?.let {
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
      .withLocale(locale)
      .withZone(ZoneId.systemDefault())
      .format(it)
  } ?: stringResource(R.string.diagnostics_cookie_unverified)

  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(BtuRoutes.SESSION_COOKIE_NAME, style = MaterialTheme.typography.labelMedium)
        Text(
          text = revealedValue ?: if (telemetry.sessionCaptured) "••••••••"
            else stringResource(R.string.diagnostics_cookie_absent),
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.testTag("diagnostics_cookie_value"),
        )
      }
      IconButton(
        onClick = { revealedValue = if (isRevealed) null else onReadCookie() },
        enabled = ready,
        modifier = Modifier.testTag("diagnostics_cookie_toggle"),
      ) {
        Icon(
          imageVector = if (isRevealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
          contentDescription = stringResource(if (isRevealed) R.string.diagnostics_cookie_hide
            else R.string.diagnostics_cookie_reveal),
        )
      }
      IconButton(
        onClick = {
          onReadCookie()?.let { value ->
            val clip = ClipData.newPlainText(BtuRoutes.SESSION_COOKIE_NAME, value)
            clip.description.extras = PersistableBundle().apply {
              putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
          }
        },
        enabled = ready,
        modifier = Modifier.testTag("diagnostics_cookie_copy"),
      ) {
        Icon(
          imageVector = Icons.Filled.ContentCopy,
          contentDescription = stringResource(R.string.diagnostics_cookie_copy),
        )
      }
    }
    Text(
      text = stringResource(R.string.diagnostics_cookie_last_verified, verifiedAt),
      style = MaterialTheme.typography.bodySmall,
    )
    Text(
      text = stringResource(R.string.diagnostics_cookie_warning),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

private tailrec fun Context.activityForDiagnostics(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.activityForDiagnostics()
  else -> null
}
