package io.github.marcosbravin7.justaruler

import org.junit.Assert.assertEquals
import org.junit.Test

class RulerScaleTest {

    @Test
    fun `computes accurate metric and imperial pixels per unit for realistic DPI`() {
        val scale = RulerScale.fromDisplayMetrics(
            rawXdpi = 420f,
            rawYdpi = 420f,
            densityDpi = 420,
            widthPx = 1080,
            heightPx = 2400
        )

        assertEquals(420f, scale.pxPerInchY, 0.001f)
        assertEquals(420f / 2.54f, scale.pxPerCmY, 0.001f)
        assertEquals(420f / 25.4f, scale.pxPerMmY, 0.001f)
        assertEquals(420f / 16f, scale.pxPerSixteenthInchY, 0.001f)

        val highDpiScale = RulerScale.fromDisplayMetrics(
            rawXdpi = 515.5f,
            rawYdpi = 515.5f,
            densityDpi = 480,
            widthPx = 1440,
            heightPx = 3120
        )

        assertEquals(515.5f, highDpiScale.pxPerInchY, 0.001f)
        assertEquals(515.5f / 25.4f, highDpiScale.pxPerMmY, 0.001f)
        assertEquals(515.5f / 16f, highDpiScale.pxPerSixteenthInchY, 0.001f)
    }

    @Test
    fun `scales total usable length automatically across screen sizes`() {
        val compactPhone = RulerScale.fromDisplayMetrics(
            rawXdpi = 400f,
            rawYdpi = 400f,
            densityDpi = 420,
            widthPx = 1080,
            heightPx = 1920
        )
        val tallPhone = RulerScale.fromDisplayMetrics(
            rawXdpi = 400f,
            rawYdpi = 400f,
            densityDpi = 420,
            widthPx = 1080,
            heightPx = 2800
        )

        assertEquals(1920f / 400f, compactPhone.totalLengthInches(1920f), 0.001f)
        assertEquals((1920f / 400f) * 2.54f, compactPhone.totalLengthCm(1920f), 0.001f)

        assertEquals(2800f / 400f, tallPhone.totalLengthInches(2800f), 0.001f)
        assertEquals((2800f / 400f) * 2.54f, tallPhone.totalLengthCm(2800f), 0.001f)

        // Negative distance clamps safely to 0
        assertEquals(0f, compactPhone.pxToMm(-25f), 0.0001f)
        assertEquals(0f, compactPhone.pxToInches(-10f), 0.0001f)
    }

    @Test
    fun `falls back to densityDpi when raw DPI is invalid or out of range`() {
        val invalidValues = listOf(0f, -100f, Float.NaN, Float.POSITIVE_INFINITY, 20f, 3500f)
        for (bad in invalidValues) {
            val scale = RulerScale.fromDisplayMetrics(
                rawXdpi = bad,
                rawYdpi = bad,
                densityDpi = 440,
                widthPx = 1080,
                heightPx = 2400
            )
            assertEquals("Failed fallback for raw DPI $bad", 440f, scale.xdpi, 0.001f)
            assertEquals("Failed fallback for raw DPI $bad", 440f, scale.ydpi, 0.001f)
        }
    }

    @Test
    fun `formats centimeter primary and millimeter secondary labels`() {
        val scale = RulerScale.fromDisplayMetrics(
            rawXdpi = 254f,
            rawYdpi = 254f,
            densityDpi = 240,
            widthPx = 1080,
            heightPx = 2400
        )
        // At 254 dpi, 10 px = 1 mm, 100 px = 1 cm
        assertEquals("0.0 cm", RulerUnit.CM.formatPrimary(0f, scale))
        assertEquals("0 mm", RulerUnit.CM.formatSecondary(0f, scale))

        assertEquals("4.3 cm", RulerUnit.CM.formatPrimary(430f, scale))
        assertEquals("43 mm", RulerUnit.CM.formatSecondary(430f, scale))
    }

    @Test
    fun `formats inch decimal primary and reduced sixteenth fraction secondary labels`() {
        val scale = RulerScale.fromDisplayMetrics(
            rawXdpi = 320f,
            rawYdpi = 320f,
            densityDpi = 320,
            widthPx = 1080,
            heightPx = 2400
        )

        assertEquals("0.00 in", RulerUnit.INCH.formatPrimary(0f, scale))
        assertEquals("0 in", RulerUnit.INCH.formatSecondary(0f, scale))

        assertEquals("0.25 in", RulerUnit.INCH.formatPrimary(80f, scale))
        assertEquals("1/4 in", RulerUnit.INCH.formatSecondary(80f, scale))

        assertEquals("1.50 in", RulerUnit.INCH.formatPrimary(480f, scale))
        assertEquals("1 1/2 in", RulerUnit.INCH.formatSecondary(480f, scale))

        val pxFor1And11Sixteenths = 320f * (1f + 11f / 16f) // 1.6875 in -> 1.69 in
        assertEquals("1.69 in", RulerUnit.INCH.formatPrimary(pxFor1And11Sixteenths, scale))
        assertEquals("1 11/16 in", RulerUnit.INCH.formatSecondary(pxFor1And11Sixteenths, scale))

        assertEquals("2.00 in", RulerUnit.INCH.formatPrimary(640f, scale))
        assertEquals("2 in", RulerUnit.INCH.formatSecondary(640f, scale))
    }
}
