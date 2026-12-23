package com.check.coupon.ui.common

import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals

class DistanceFormatterTest {

    @Test
    fun `short distances are in metres rounded to 10`() {
        assertEquals("850 m", formatDistance(0.8512, Locale.US))
        assertEquals("0 m", formatDistance(0.0, Locale.US))
        assertEquals("990 m", formatDistance(0.9899, Locale.US))
    }

    @Test
    fun `longer distances are in kilometres with one decimal`() {
        assertEquals("1.0 km", formatDistance(1.0, Locale.US))
        assertEquals("1.6 km", formatDistance(1.55, Locale.US))
        assertEquals("24.9 km", formatDistance(24.94, Locale.US))
    }

    @Test
    fun `kilometres use the locale's decimal separator`() {
        assertEquals("1,6 km", formatDistance(1.55, Locale.FRANCE))
    }
}
