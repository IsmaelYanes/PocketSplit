package com.develop.pocketsplit.util

object EuroAmountParser {
    private val amountPattern = Regex("([0-9]+)(?:[,.]([0-9]{1,2}))?")

    fun parseToCents(input: String): Long? {
        val value = input.trim()
        if (value.isEmpty()) return 0L

        val match = amountPattern.matchEntire(value) ?: return null
        val euros = match.groupValues[1].toLongOrNull() ?: return null
        val fractionText = match.groupValues[2].padEnd(2, '0')
        val cents = fractionText.toLongOrNull() ?: return null

        if (euros > Long.MAX_VALUE / 100) return null
        val wholeCents = euros * 100
        if (cents > Long.MAX_VALUE - wholeCents) return null

        return wholeCents + cents
    }
}
