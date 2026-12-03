package ge.usltd.btu_classroom

import ge.usltd.btu_classroom.feature.diagnostics.VersionTapGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTapGateTest {
  @Test fun opensOnTheSeventhTapAndStartsOver() {
    val gate = VersionTapGate()
    repeat(2) {
      repeat(6) { assertFalse(gate.tap()) }
      assertTrue(gate.tap())
    }
  }

  @Test fun resetDiscardsEarlierTaps() {
    val gate = VersionTapGate()
    repeat(6) { assertFalse(gate.tap()) }
    gate.reset()
    repeat(6) { assertFalse(gate.tap()) }
    assertTrue(gate.tap())
  }
}
