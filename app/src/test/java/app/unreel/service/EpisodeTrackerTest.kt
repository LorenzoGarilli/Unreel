package app.unreel.service

import app.unreel.service.EpisodeTracker.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeTrackerTest {

    @Test fun firstDetectionIsNewEpisodeWithBack() {
        val t = EpisodeTracker()
        val d = t.onMatch(1_000)
        assertEquals(Action.BACK, d.action)
        assertTrue(d.newEpisode)
        assertEquals(1, d.attempt)
    }

    /** Instagram at 17:42: closed, then reopened twice within 4 s. Each reopen counts, never Home. */
    @Test fun reopeningAfterViewerLeftIsANewEpisode() {
        val t = EpisodeTracker()
        assertTrue(t.onMatch(0).newEpisode)           // detected, BACK #1
        assertTrue(t.onNoMatch(550))                  // viewer gone
        val second = t.onMatch(1_744)                 // reopened
        assertEquals(Action.BACK, second.action)
        assertTrue(second.newEpisode)
        assertEquals(1, second.attempt)
        t.onNoMatch(2_000)
        val third = t.onMatch(3_414)                  // reopened again
        assertTrue(third.newEpisode)
        assertEquals(Action.BACK, third.action)
        t.onNoMatch(3_700)
        val fourth = t.onMatch(4_900)                 // and again: still Back, not Home
        assertEquals(Action.BACK, fourth.action)
        assertTrue(fourth.newEpisode)
    }

    /** Back that doesn't work (viewer never leaves): retry, then Home after three Backs. */
    @Test fun stuckViewerEscalatesToHome() {
        val t = EpisodeTracker()
        assertEquals(Action.BACK, t.onMatch(0).action)
        assertEquals(Action.WAIT, t.onMatch(300).action)   // transition still running
        val b2 = t.onMatch(900)
        assertEquals(Action.BACK, b2.action); assertFalse(b2.newEpisode); assertEquals(2, b2.attempt)
        assertEquals(Action.BACK, t.onMatch(1_800).action)
        val last = t.onMatch(2_700)
        assertEquals(Action.HOME, last.action)
        assertFalse(last.newEpisode)
    }

    /** A gap shorter than the reopen threshold is the closing animation, not a reopen. */
    @Test fun briefFlickerIsSameEpisode() {
        val t = EpisodeTracker()
        t.onMatch(0)
        t.onNoMatch(750)
        val d = t.onMatch(900)                         // back after 150 ms: same viewer
        assertFalse(d.newEpisode)
        assertEquals(2, d.attempt)
    }

    @Test fun goneIsReportedOnce() {
        val t = EpisodeTracker()
        assertFalse(t.onNoMatch(0))                    // nothing active yet
        t.onMatch(100)
        assertTrue(t.onNoMatch(400))
        assertFalse(t.onNoMatch(500))
    }
}
