package com.develop.pocketsplit.util

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

object EuroCurrencyFormatter {
    fun formatCents(amountCents: Long): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-ES"))
        formatter.currency = Currency.getInstance("EUR")
        formatter.minimumFractionDigits = 2
        formatter.maximumFractionDigits = 2
        return formatter.format(BigDecimal.valueOf(amountCents, 2))
    }
}
