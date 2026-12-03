package ge.usltd.btu_classroom

import android.app.Application
import android.content.ClipboardManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import ge.usltd.btu_classroom.core.auth.AuthTelemetryState
import ge.usltd.btu_classroom.feature.diagnostics.SessionCookieDebugRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionCookieDebugRowTest {
  @get:Rule val compose = createComposeRule()

  @Test fun copyKeepsTheCookieMaskedAndReplacementClearsReveal() {
    val syntheticCookie = "synthetic_test_value"
    val telemetry = mutableStateOf(AuthTelemetryState(sessionCaptured = true, cookieRevision = 1))
    var reads = 0
    lateinit var clipboard: ClipboardManager
    compose.setContent {
      MaterialTheme {
        clipboard = requireNotNull(LocalContext.current.getSystemService(ClipboardManager::class.java))
        SessionCookieDebugRow(telemetry.value) {
          reads++
          syntheticCookie
        }
      }
    }
    compose.onNodeWithText(syntheticCookie).assertDoesNotExist()
    compose.runOnIdle { assertEquals(0, reads) }

    compose.onNodeWithTag("diagnostics_cookie_copy").performClick()
    compose.onNodeWithText(syntheticCookie).assertDoesNotExist()
    compose.runOnIdle {
      assertEquals(1, reads)
      val clip = requireNotNull(clipboard.primaryClip)
      assertEquals(syntheticCookie, clip.getItemAt(0).text.toString())
      assertTrue(clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true)
      clipboard.clearPrimaryClip()
    }

    compose.onNodeWithTag("diagnostics_cookie_toggle").performClick()
    compose.onNodeWithText(syntheticCookie).assertExists()
    compose.onNodeWithTag("diagnostics_cookie_toggle").performClick()
    compose.onNodeWithText(syntheticCookie).assertDoesNotExist()
    compose.onNodeWithTag("diagnostics_cookie_toggle").performClick()
    compose.onNodeWithText(syntheticCookie).assertExists()
    compose.runOnIdle { telemetry.value = telemetry.value.copy(cookieRevision = 2) }
    compose.onNodeWithText(syntheticCookie).assertDoesNotExist()
  }
}
