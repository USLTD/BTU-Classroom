package ge.usltd.btu_classroom.feature.diagnostics

import androidx.compose.foundation.clickable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ge.usltd.btu_classroom.BuildConfig

@Composable
internal fun Modifier.diagnosticsVersionGesture(openDiagnostics: (() -> Unit)?): Modifier {
  if (BuildConfig.DEBUG || openDiagnostics == null) return this
  val gate = remember { VersionTapGate() }
  LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { gate.reset() }
  return minimumInteractiveComponentSize()
    .clickable { if (gate.tap()) openDiagnostics() }
    .testTag("diagnostics_version_label")
}
