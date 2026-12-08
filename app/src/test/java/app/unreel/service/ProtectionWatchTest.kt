package app.unreel.service

import app.unreel.service.ProtectionWatch.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

class ProtectionWatchTest {
    private fun j(expected: Boolean, enabled: Boolean, running: Boolean, suspect: Boolean) =
        ProtectionWatch.judge(expected, enabled, running, suspect)

    @Test fun neverEnabledMeansNoAlert() = assertEquals(Verdict.NOT_EXPECTED, j(false, false, false, false))
    @Test fun turnedOffInSettingsIsOff() = assertEquals(Verdict.OFF, j(true, false, false, false))
    @Test fun runningIsOk() = assertEquals(Verdict.OK, j(true, true, true, true))
    @Test fun enabledButNotRunningIsFirstOnlySuspect() = assertEquals(Verdict.SUSPECT, j(true, true, false, false))
    @Test fun stillNotRunningAtNextCheckIsDead() = assertEquals(Verdict.DEAD, j(true, true, false, true))
}
