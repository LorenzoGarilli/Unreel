package app.unreel.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OemTest {
    @Test fun makersAndSubBrandsAreRecognized() {
        assertEquals(Oem.XIAOMI, Oem.of("Xiaomi", "Redmi"))  // the test phone: Build.MANUFACTURER "Xiaomi"
        assertEquals(Oem.XIAOMI, Oem.of("", "POCO"))
        assertEquals(Oem.SAMSUNG, Oem.of("samsung", "samsung"))
        assertEquals(Oem.HUAWEI, Oem.of("HONOR", "HONOR"))
        assertEquals(Oem.OPPO, Oem.of("OnePlus", "OnePlus"))
        assertEquals(Oem.OPPO, Oem.of("realme", "realme"))
        assertEquals(Oem.VIVO, Oem.of("vivo", "iQOO"))
        assertEquals(Oem.OTHER, Oem.of("Google", "google"))
    }

    @Test fun stepsMatchWhatEachMakerNeeds() {
        assertEquals(
            listOf(ReliabilityStep.BATTERY, ReliabilityStep.AUTOSTART, ReliabilityStep.LOCK_RECENTS),
            Oem.XIAOMI.steps,
        )
        // Samsung has no autostart manager; stock Android only needs the battery exemption.
        assertFalse(ReliabilityStep.AUTOSTART in Oem.SAMSUNG.steps)
        assertEquals(listOf(ReliabilityStep.BATTERY), Oem.OTHER.steps)
        assertTrue(Oem.XIAOMI.aggressive)
        assertFalse(Oem.OTHER.aggressive)
    }
}
