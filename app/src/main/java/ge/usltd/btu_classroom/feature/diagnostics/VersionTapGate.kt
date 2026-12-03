package ge.usltd.btu_classroom.feature.diagnostics

internal class VersionTapGate {
  private var taps = 0

  fun tap(): Boolean {
    if (++taps < 7) return false
    reset()
    return true
  }

  fun reset() {
    taps = 0
  }
}
