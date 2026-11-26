package com.example.manajerku

import com.example.manajerku.utils.CurrencyFormatter
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyAndDateFormatterTest {

    @Test
    fun currencyFormatter_formatsRupiahCorrectly() {
        val result = CurrencyFormatter.formatRupiah(1000000.0)
        // Check for Rp prefix and formatted amount
        assertTrue(result.startsWith("Rp"))
        assertTrue(result.contains("1.000.000") || result.contains("1,000,000"))
    }

    @Test
    fun currencyFormatter_zeroAmount_formatsCorrectly() {
        val result = CurrencyFormatter.formatRupiah(0.0)
        assertTrue(result.startsWith("Rp0") || result.startsWith("Rp 0"))
    }
}
