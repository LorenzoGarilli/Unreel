package app.unreel.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeCreditTest {
    @Test fun firstBlockGetsFullEstimateAndQuickRetriesOnlyElapsedTime() {
        var now = 0L
        val c = TimeCredit { now }
        assertEquals(180, c.credit("reel:youtube", 180))
        now += 20_000          // reopened Shorts 20 s later
        assertEquals(20, c.credit("reel:youtube", 180))
        now += 2_000           // and again 2 s later
        assertEquals(2, c.credit("reel:youtube", 180))
        now += 600_000         // 10 minutes later: full estimate again
        assertEquals(180, c.credit("reel:youtube", 180))
    }

    @Test fun appsAreIndependent() {
        var now = 0L
        val c = TimeCredit { now }
        c.credit("reel:youtube", 180)
        now += 5_000
        assertEquals(180, c.credit("reel:instagram", 180))
    }
}
