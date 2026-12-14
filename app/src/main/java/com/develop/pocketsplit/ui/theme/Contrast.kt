package com.develop.pocketsplit.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

private fun channel(value: Float): Double =
    if (value <= 0.03928f) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)

/** Luminancia relativa según WCAG 2.x. */
fun Color.relativeLuminance(): Double =
    0.2126 * channel(red) + 0.7152 * channel(green) + 0.0722 * channel(blue)

/** Relación de contraste WCAG entre dos colores opacos (de 1:1 a 21:1). */
fun contrastRatio(first: Color, second: Color): Double {
    val a = first.relativeLuminance()
    val b = second.relativeLuminance()
    return (max(a, b) + 0.05) / (min(a, b) + 0.05)
}

/**
 * Devuelve este color si es legible sobre [background]; si no, [fallback].
 * Con colores dinámicos (fondo de pantalla del usuario) no se puede garantizar el contraste
 * de antemano, así que se comprueba en ejecución.
 */
fun Color.ensureContrastOn(
    background: Color,
    fallback: Color,
    minRatio: Double = 4.5
): Color = if (contrastRatio(this, background) >= minRatio) this else fallback