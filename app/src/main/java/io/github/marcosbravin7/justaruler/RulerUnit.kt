package io.github.marcosbravin7.justaruler

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Measurement unit displayed by the ruler.
 */
enum class RulerUnit {
    CM,
    INCH;

    fun formatPrimary(distancePx: Float, scale: RulerScale): String {
        return when (this) {
            CM -> String.format(Locale.US, "%.1f cm", scale.pxToCm(distancePx))
            INCH -> String.format(Locale.US, "%.2f in", scale.pxToInches(distancePx))
        }
    }

    fun formatSecondary(distancePx: Float, scale: RulerScale): String {
        return when (this) {
            CM -> "${scale.pxToMm(distancePx).roundToInt()} mm"
            INCH -> formatSixteenths(scale.pxToInches(distancePx))
        }
    }

    companion object {
        /**
         * Formats an inch value as the nearest reduced 1/16th inch fraction.
         */
        fun formatSixteenths(inches: Float): String {
            val totalSixteenths = (inches.coerceAtLeast(0f) * 16f).roundToInt()
            val whole = totalSixteenths / 16
            val rem = totalSixteenths % 16
            if (rem == 0) {
                return "$whole in"
            }
            val divisor = gcd(rem, 16)
            val num = rem / divisor
            val den = 16 / divisor
            return if (whole == 0) {
                "$num/$den in"
            } else {
                "$whole $num/$den in"
            }
        }

        private fun gcd(a: Int, b: Int): Int {
            var x = a
            var y = b
            while (y != 0) {
                val t = x % y
                x = y
                y = t
            }
            return x
        }
    }
}
