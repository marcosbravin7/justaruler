package io.github.marcosbravin7.justaruler

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Full-screen true-black OLED canvas drawing a physically scaled,
 * semi-transparent vertical ruler along the left edge and an interactive
 * measurement guide line when unlocked.
 */
class RulerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var scale: RulerScale = RulerScale.fromDisplayMetrics(
        rawXdpi = resources.displayMetrics.xdpi,
        rawYdpi = resources.displayMetrics.ydpi,
        densityDpi = resources.displayMetrics.densityDpi,
        widthPx = resources.displayMetrics.widthPixels,
        heightPx = resources.displayMetrics.heightPixels
    )
        set(value) {
            field = value
            invalidate()
        }

    var unit: RulerUnit = RulerUnit.CM
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var isLocked: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var topSafeInsetPx: Int = 0
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var bottomSafeInsetPx: Int = 0
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var onGuideVisibilityChanged: ((Boolean) -> Unit)? = null

    private var guideYOffsetPx: Float? = null

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private val stripFillPaint = Paint().apply {
        color = 0x1AFFFFFF
        style = Paint.Style.FILL
    }

    private val stripBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x2EFFFFFF
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }

    private val zeroLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x4DFFFFFF
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCCFFFFFF.toInt()
        textSize = sp(13f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private val unitHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x80FFFFFF.toInt()
        textSize = sp(11f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private val zoneFillPaint = Paint().apply {
        color = 0x0DFFFFFF
        style = Paint.Style.FILL
    }

    private val guideLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xB3FFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = dp(1.25f)
    }

    private val readoutPrimaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xE6FFFFFF.toInt()
        textSize = sp(20f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
    }

    private val readoutSecondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x8CFFFFFF.toInt()
        textSize = sp(13f)
        typeface = Typeface.MONOSPACE
    }

    private val readoutChipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x26FFFFFF
        style = Paint.Style.FILL
    }

    private val readoutChipBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x40FFFFFF
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }

    fun clearGuide() {
        if (guideYOffsetPx != null) {
            guideYOffsetPx = null
            onGuideVisibilityChanged?.invoke(false)
            invalidate()
        }
    }

    fun getUsableHeightPx(): Float {
        val origin = computeOriginY()
        val bottomMargin = max(bottomSafeInsetPx.toFloat(), dp(16f))
        return max(0f, height.toFloat() - origin - bottomMargin)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isLocked) {
            return false
        }
        val originY = computeOriginY()
        val usable = getUsableHeightPx()
        if (usable <= 0f) {
            return false
        }

        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val hadGuide = guideYOffsetPx != null
                guideYOffsetPx = (event.y - originY).coerceIn(0f, usable)
                if (!hadGuide) {
                    onGuideVisibilityChanged?.invoke(true)
                }
                invalidate()
                true
            }
            else -> super.onTouchEvent(event)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // True black OLED background
        canvas.drawColor(0xFF000000.toInt())

        if (width <= 0 || height <= 0) {
            return
        }

        val originY = computeOriginY()
        val usableHeight = getUsableHeightPx()
        if (usableHeight <= 0f) {
            return
        }

        val stripWidth = (width * 0.28f).coerceIn(dp(96f), dp(140f))

        // Semi-transparent vertical ruler strip
        canvas.drawRect(0f, 0f, stripWidth, height.toFloat(), stripFillPaint)
        canvas.drawLine(stripWidth, 0f, stripWidth, height.toFloat(), stripBorderPaint)

        // Zero baseline across the strip
        canvas.drawLine(0f, originY, stripWidth, originY, zeroLinePaint)

        // Draw dynamically scaled ticks and numbers
        when (unit) {
            RulerUnit.CM -> drawMetricTicks(canvas, originY, usableHeight, stripWidth)
            RulerUnit.INCH -> drawImperialTicks(canvas, originY, usableHeight, stripWidth)
        }

        // Draw interactive measurement guide line & readout if active
        val offset = guideYOffsetPx?.coerceIn(0f, usableHeight)
        if (offset != null) {
            drawMeasurementGuide(canvas, originY, offset, stripWidth)
        }
    }

    private fun drawMetricTicks(
        canvas: Canvas,
        originY: Float,
        usableHeight: Float,
        stripWidth: Float
    ) {
        val stepPx = scale.pxPerMmY
        if (stepPx <= 0.5f) return

        val maxTicks = floor((usableHeight / stepPx).toDouble()).toInt()
        val labelOffsetX = stripWidth * 0.54f
        val textMetrics = labelPaint.fontMetrics
        val textCenterOffset = -(textMetrics.ascent + textMetrics.descent) / 2f

        for (mm in 0..maxTicks) {
            val y = originY + mm * stepPx
            val tickLength: Float
            when {
                mm % 10 == 0 -> {
                    tickLength = stripWidth * 0.46f
                    tickPaint.strokeWidth = dp(1.5f)
                    tickPaint.color = 0xCCFFFFFF.toInt()
                }
                mm % 5 == 0 -> {
                    tickLength = stripWidth * 0.32f
                    tickPaint.strokeWidth = dp(1.1f)
                    tickPaint.color = 0x8CFFFFFF.toInt()
                }
                else -> {
                    tickLength = stripWidth * 0.20f
                    tickPaint.strokeWidth = dp(0.85f)
                    tickPaint.color = 0x59FFFFFF
                }
            }

            canvas.drawLine(0f, y, tickLength, y, tickPaint)

            if (mm % 10 == 0) {
                val cm = mm / 10
                val label = cm.toString()
                canvas.drawText(label, labelOffsetX, y + textCenterOffset, labelPaint)
                if (cm == 0) {
                    val numberWidth = labelPaint.measureText(label)
                    canvas.drawText("cm", labelOffsetX + numberWidth + dp(5f), y + textCenterOffset, unitHeaderPaint)
                }
            }
        }
    }

    private fun drawImperialTicks(
        canvas: Canvas,
        originY: Float,
        usableHeight: Float,
        stripWidth: Float
    ) {
        val stepPx = scale.pxPerSixteenthInchY
        if (stepPx <= 0.5f) return

        val showSixteenths = stepPx >= 3.5f
        val maxTicks = floor((usableHeight / stepPx).toDouble()).toInt()
        val labelOffsetX = stripWidth * 0.56f
        val textMetrics = labelPaint.fontMetrics
        val textCenterOffset = -(textMetrics.ascent + textMetrics.descent) / 2f

        for (sixteenth in 0..maxTicks) {
            val y = originY + sixteenth * stepPx
            val tickLength: Float
            when {
                sixteenth % 16 == 0 -> {
                    tickLength = stripWidth * 0.48f
                    tickPaint.strokeWidth = dp(1.5f)
                    tickPaint.color = 0xCCFFFFFF.toInt()
                }
                sixteenth % 8 == 0 -> {
                    tickLength = stripWidth * 0.36f
                    tickPaint.strokeWidth = dp(1.2f)
                    tickPaint.color = 0x99FFFFFF.toInt()
                }
                sixteenth % 4 == 0 -> {
                    tickLength = stripWidth * 0.28f
                    tickPaint.strokeWidth = dp(1.0f)
                    tickPaint.color = 0x73FFFFFF
                }
                sixteenth % 2 == 0 -> {
                    tickLength = stripWidth * 0.21f
                    tickPaint.strokeWidth = dp(0.9f)
                    tickPaint.color = 0x59FFFFFF
                }
                else -> {
                    if (!showSixteenths) continue
                    tickLength = stripWidth * 0.14f
                    tickPaint.strokeWidth = dp(0.75f)
                    tickPaint.color = 0x40FFFFFF
                }
            }

            canvas.drawLine(0f, y, tickLength, y, tickPaint)

            if (sixteenth % 16 == 0) {
                val inch = sixteenth / 16
                val label = inch.toString()
                canvas.drawText(label, labelOffsetX, y + textCenterOffset, labelPaint)
                if (inch == 0) {
                    val numberWidth = labelPaint.measureText(label)
                    canvas.drawText("in", labelOffsetX + numberWidth + dp(5f), y + textCenterOffset, unitHeaderPaint)
                }
            }
        }
    }

    private fun drawMeasurementGuide(
        canvas: Canvas,
        originY: Float,
        offsetPx: Float,
        stripWidth: Float
    ) {
        val guideY = originY + offsetPx

        // Subtle measurement zone tint between 0 and guideY
        canvas.drawRect(stripWidth, originY, width.toFloat(), guideY, zoneFillPaint)

        // Full-width horizontal hairline
        canvas.drawLine(0f, guideY, width.toFloat(), guideY, guideLinePaint)

        val primaryText = unit.formatPrimary(offsetPx, scale)
        val secondaryText = unit.formatSecondary(offsetPx, scale)

        val primaryWidth = readoutPrimaryPaint.measureText(primaryText)
        val secondaryWidth = readoutSecondaryPaint.measureText(secondaryText)
        val contentWidth = max(primaryWidth, secondaryWidth)

        val chipPadX = dp(12f)
        val chipPadY = dp(8f)
        val lineGap = dp(3f)

        val primaryHeight = readoutPrimaryPaint.fontMetrics.let { it.descent - it.ascent }
        val secondaryHeight = readoutSecondaryPaint.fontMetrics.let { it.descent - it.ascent }
        val chipWidth = contentWidth + chipPadX * 2f
        val chipHeight = primaryHeight + secondaryHeight + lineGap + chipPadY * 2f

        val chipLeft = (stripWidth + dp(16f)).coerceAtMost(width - chipWidth - dp(16f))
        val preferredTop = guideY - chipHeight - dp(10f)
        val minTop = originY + dp(4f)
        val maxTop = height.toFloat() - max(bottomSafeInsetPx.toFloat(), dp(16f)) - chipHeight - dp(4f)
        val chipTop = if (preferredTop >= minTop) {
            preferredTop.coerceAtMost(max(minTop, maxTop))
        } else {
            (guideY + dp(10f)).coerceIn(minTop, max(minTop, maxTop))
        }

        val radius = dp(12f)
        canvas.drawRoundRect(
            chipLeft,
            chipTop,
            chipLeft + chipWidth,
            chipTop + chipHeight,
            radius,
            radius,
            readoutChipPaint
        )
        canvas.drawRoundRect(
            chipLeft,
            chipTop,
            chipLeft + chipWidth,
            chipTop + chipHeight,
            radius,
            radius,
            readoutChipBorderPaint
        )

        val primaryBaseline = chipTop + chipPadY - readoutPrimaryPaint.fontMetrics.ascent
        val secondaryBaseline = primaryBaseline + readoutPrimaryPaint.fontMetrics.descent +
            lineGap - readoutSecondaryPaint.fontMetrics.ascent

        canvas.drawText(primaryText, chipLeft + chipPadX, primaryBaseline, readoutPrimaryPaint)
        canvas.drawText(secondaryText, chipLeft + chipPadX, secondaryBaseline, readoutSecondaryPaint)
    }

    private fun computeOriginY(): Float {
        return max(topSafeInsetPx.toFloat() + dp(12f), dp(32f))
    }

    private fun dp(value: Float): Float = value * density

    private fun sp(value: Float): Float = value * scaledDensity
}
