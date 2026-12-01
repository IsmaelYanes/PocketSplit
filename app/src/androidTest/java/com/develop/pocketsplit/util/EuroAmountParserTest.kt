package com.develop.pocketsplit.util

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EuroAmountParserTest {

    @Test
    fun emptyOptionalAmountIsZero() {
        assertEquals(0L, EuroAmountParser.parseToCents(""))
        assertEquals(0L, EuroAmountParser.parseToCents("   "))
    }

    @Test
    fun decimalCommaAndPointAreConvertedToCents() {
        assertEquals(1234L, EuroAmountParser.parseToCents("12,34"))
        assertEquals(1234L, EuroAmountParser.parseToCents("12.34"))
        assertEquals(1200L, EuroAmountParser.parseToCents("12"))
        assertEquals(120L, EuroAmountParser.parseToCents("1,2"))
        assertEquals(1200L, EuroAmountParser.parseToCents(" 12,00 "))
    }

    @Test
    fun rejectsNegativeMalformedAndExcessPrecision() {
        assertNull(EuroAmountParser.parseToCents("-1,00"))
        assertNull(EuroAmountParser.parseToCents("abc"))
        assertNull(EuroAmountParser.parseToCents("1.234"))
        assertNull(EuroAmountParser.parseToCents("1,2.3"))
    }

    @Test
    fun rejectsValuesThatOverflowLongCents() {
        assertEquals(Long.MAX_VALUE, EuroAmountParser.parseToCents("92233720368547758,07"))
        assertNull(EuroAmountParser.parseToCents("92233720368547758,08"))
    }

    @Test
    fun formatsEurosWithSpanishSeparatorsAndTwoDecimals() {
        fun normalized(cents: Long) = EuroCurrencyFormatter.formatCents(cents)
            .replace('\u00a0', ' ')
            .replace('\u202f', ' ')

        assertEquals("0,00 €", normalized(0L))
        assertEquals("1.234,56 €", normalized(123456L))
        assertEquals("-1,23 €", normalized(-123L))
    }
}
