package io.github.marcosbravin7.justaruler

import android.app.Activity
import android.os.Build
import android.util.DisplayMetrics
import kotlin.math.max

/**
 * Physical display dimensions and pixel-to-length conversion factors
 * automatically derived from the device's display metrics.
 */
data class RulerScale(
    val xdpi: Float,
    val ydpi: Float,
    val screenWidthPx: Int,
    val screenHeightPx: Int
) {
    val pxPerInchY: Float get() = ydpi
    val pxPerCmY: Float get() = ydpi / CM_PER_INCH
    val pxPerMmY: Float get() = ydpi / MM_PER_INCH
    val pxPerSixteenthInchY: Float get() = ydpi / 16f
    val pxPerCmX: Float get() = xdpi / CM_PER_INCH

    fun pxToMm(px: Float): Float = max(0f, px) / pxPerMmY

    fun pxToCm(px: Float): Float = max(0f, px) / pxPerCmY

    fun pxToInches(px: Float): Float = max(0f, px) / pxPerInchY

    fun totalLengthMm(usableHeightPx: Float): Float = pxToMm(usableHeightPx)

    fun totalLengthCm(usableHeightPx: Float): Float = pxToCm(usableHeightPx)

    fun totalLengthInches(usableHeightPx: Float): Float = pxToInches(usableHeightPx)

    fun screenHeightCm(): Float = pxToCm(screenHeightPx.toFloat())

    fun screenHeightInches(): Float = pxToInches(screenHeightPx.toFloat())

    companion object {
        const val MM_PER_INCH = 25.4f
        const val CM_PER_INCH = 2.54f
        const val MIN_VALID_DPI = 50f
        const val MAX_VALID_DPI = 2000f

        /**
         * Creates a [RulerScale] from raw display metrics, falling back to
         * [densityDpi] when hardware xdpi/ydpi values are missing or invalid.
         */
        fun fromDisplayMetrics(
            rawXdpi: Float,
            rawYdpi: Float,
            densityDpi: Int,
            widthPx: Int,
            heightPx: Int
        ): RulerScale {
            val fallbackDpi = densityDpi.toFloat().coerceIn(120f, 1000f)
            val safeXdpi = if (isValidDpi(rawXdpi)) rawXdpi else fallbackDpi
            val safeYdpi = if (isValidDpi(rawYdpi)) rawYdpi else fallbackDpi
            return RulerScale(
                xdpi = safeXdpi,
                ydpi = safeYdpi,
                screenWidthPx = max(1, widthPx),
                screenHeightPx = max(1, heightPx)
            )
        }

        /**
         * Detects physical screen size and DPI directly from the running [Activity].
         */
        fun detect(activity: Activity): RulerScale {
            val metrics = activity.resources.displayMetrics
            val widthPx: Int
            val heightPx: Int

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = activity.windowManager.currentWindowMetrics.bounds
                widthPx = bounds.width()
                heightPx = bounds.height()
            } else {
                val realMetrics = DisplayMetrics()
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay.getRealMetrics(realMetrics)
                widthPx = realMetrics.widthPixels
                heightPx = realMetrics.heightPixels
            }

            return fromDisplayMetrics(
                rawXdpi = metrics.xdpi,
                rawYdpi = metrics.ydpi,
                densityDpi = metrics.densityDpi,
                widthPx = widthPx,
                heightPx = heightPx
            )
        }

        private fun isValidDpi(dpi: Float): Boolean {
            return dpi.isFinite() && dpi >= MIN_VALID_DPI && dpi <= MAX_VALID_DPI
        }
    }
}
