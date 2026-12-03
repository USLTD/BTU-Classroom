package ge.usltd.btu_classroom.feature.diagnostics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ge.usltd.btu_classroom.BuildConfig
import ge.usltd.btu_classroom.R
import ge.usltd.btu_classroom.core.network.VerificationStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReleaseDiagnosticsScreen(
  verification: VerificationStatus,
  lastHttpStatusCode: Int?,
  onNavigateBack: () -> Unit,
) {
  val verificationLabel = when (verification) {
    VerificationStatus.IDLE -> R.string.diagnostics_cookie_unverified
    VerificationStatus.VERIFYING -> R.string.auth_verifying_session
    VerificationStatus.AUTHENTICATED -> R.string.release_diagnostics_verified
    VerificationStatus.UNAUTHENTICATED -> R.string.release_diagnostics_sign_in_required
    VerificationStatus.NETWORK_ERROR -> R.string.release_diagnostics_network_error
    VerificationStatus.CLOUDFLARE_BLOCKED,
    VerificationStatus.UNEXPECTED_RESPONSE -> R.string.release_diagnostics_portal_unavailable
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.release_diagnostics_title)) },
        navigationIcon = {
          IconButton(onClick = onNavigateBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
          }
        },
      )
    },
  ) { padding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      ListItem(headlineContent = { Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME)) })
      ListItem(
        headlineContent = { Text(stringResource(R.string.release_diagnostics_session)) },
        supportingContent = { Text(stringResource(verificationLabel)) },
      )
      if (lastHttpStatusCode != null) {
        ListItem(
          headlineContent = { Text(stringResource(R.string.release_diagnostics_http_status)) },
          supportingContent = { Text(lastHttpStatusCode.toString()) },
        )
      }
    }
  }
}
