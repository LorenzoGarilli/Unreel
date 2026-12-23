package app.unreel.ui

import app.unreel.data.Mode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrictionTest {
    @Test
    fun relaxingABlockLoosens() {
        assertTrue(loosens(Mode.BLOCKED, Mode.NO_REELS))
        assertTrue(loosens(Mode.BLOCKED, Mode.FREE))
        assertTrue(loosens(Mode.NO_REELS, Mode.FREE))
    }

    @Test
    fun tighteningOrKeepingDoesNot() {
        assertFalse(loosens(Mode.FREE, Mode.NO_REELS))
        assertFalse(loosens(Mode.NO_REELS, Mode.BLOCKED))
        assertFalse(loosens(Mode.FREE, Mode.BLOCKED))
        assertFalse(loosens(Mode.NO_REELS, Mode.NO_REELS))
    }
}
