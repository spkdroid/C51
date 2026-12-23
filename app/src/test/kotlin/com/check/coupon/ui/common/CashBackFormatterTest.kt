package com.check.coupon.ui.common

import org.junit.Test
import kotlin.test.assertEquals

class CashBackFormatterTest {

    @Test
    fun `formats amounts as dollars with two decimals`() {
        assertEquals("$1.00", formatCashBack(1.0))
        assertEquals("$0.50", formatCashBack(0.5))
        assertEquals("$2.75", formatCashBack(2.75))
    }
}
