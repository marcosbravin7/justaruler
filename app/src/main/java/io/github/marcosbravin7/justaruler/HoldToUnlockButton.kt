package io.github.marcosbravin7.justaruler

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Translucent OLED pill button that locks touches with a single tap
 * and requires a continuous hold (~1.2 seconds) to unlock.
 */
class HoldToUnlockButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var isLocked: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                cancelHold(resetProgress = true)
                updateContentDescription()
                invalidate()
            }
        }

    var onLockStateChanged: ((Boolean) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private var unlockProgress = 0f
    private var holdAnimator: ValueAnimator? = null
    private var isHolding = false
    private val debounce = LockDebounceController(
        cooldownMs = RELOCK_COOLDOWN_MS,
        clockMs = SystemClock::elapsedRealtime
    )
    private val cooldownRefreshRunnable = Runnable { invalidate() }

    private val pillRect = RectF()
    private val pillPath = Path()
    private val progressPath = Path()
    private val pathMeasure = PathMeasure()
    private val lockBodyRect = RectF()
    private val shackleRect = RectF()

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCCFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = dp(2.5f)
        strokeCap = Paint.Cap.ROUND
    }

    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.6f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sp(13f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    init {
        isClickable = true
        isFocusable = true
        updateContentDescription()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = dp(152f).toInt()
        val desiredHeight = dp(52f).toInt()
        setMeasuredDimension(
            resolveSize(desiredWidth, widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec)
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val inset = dp(2f)
        pillRect.set(inset, inset, w - inset, h - inset)
        val radius = (h - inset * 2f) / 2f
        pillPath.reset()
        pillPath.addRoundRect(pillRect, radius, radius, Path.Direction.CW)
        pathMeasure.setPath(pillPath, false)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (isLocked) {
                    startHold()
                } else {
                    debounce.onUnlockedPressDown()
                    scheduleCooldownRefresh()
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isLocked && isHolding) {
                    val slop = dp(16f)
                    val outside = event.x < -slop || event.y < -slop ||
                        event.x > width + slop || event.y > height + slop
                    if (outside) {
                        cancelHold(resetProgress = true)
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (isLocked) {
                    cancelHold(resetProgress = true)
                } else {
                    val inside = event.x >= 0f && event.x <= width &&
                        event.y >= 0f && event.y <= height
                    if (debounce.onUnlockedRelease(inside)) {
                        performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        isLocked = true
                        onLockStateChanged?.invoke(true)
                    } else {
                        scheduleCooldownRefresh()
                    }
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (isLocked) {
                    cancelHold(resetProgress = true)
                } else {
                    debounce.onUnlockedCancel()
                    scheduleCooldownRefresh()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = pillRect.height() / 2f

        val isDisarmed = !isLocked && !debounce.isReadyToLock()
        bgPaint.color = when {
            isLocked -> 0x14FFFFFF
            isDisarmed -> 0x0DFFFFFF
            else -> 0x1AFFFFFF
        }
        borderPaint.color = when {
            isLocked -> 0x4DFFFFFF
            isDisarmed -> 0x26FFFFFF
            else -> 0x40FFFFFF
        }

        canvas.drawRoundRect(pillRect, radius, radius, bgPaint)
        canvas.drawRoundRect(pillRect, radius, radius, borderPaint)

        if (isLocked && unlockProgress > 0f) {
            progressPath.reset()
            val length = pathMeasure.length
            pathMeasure.getSegment(0f, length * unlockProgress, progressPath, true)
            canvas.drawPath(progressPath, progressPaint)
        }

        val label = if (isLocked) {
            context.getString(R.string.hold_to_unlock)
        } else {
            context.getString(R.string.lock)
        }
        val fgColor = when {
            isLocked -> 0xB3FFFFFF.toInt()
            isDisarmed -> 0x66FFFFFF
            else -> 0xCCFFFFFF.toInt()
        }
        iconPaint.color = fgColor
        textPaint.color = fgColor

        val iconSize = dp(14f)
        val gap = dp(8f)
        val textWidth = textPaint.measureText(label)
        val totalContentWidth = iconSize + gap + textWidth
        val startX = (width - totalContentWidth) / 2f
        val centerY = height / 2f

        drawPadlockIcon(canvas, startX, centerY, iconSize, locked = isLocked)

        val metrics = textPaint.fontMetrics
        val baselineY = centerY - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(label, startX + iconSize + gap, baselineY, textPaint)
    }

    private fun drawPadlockIcon(
        canvas: Canvas,
        left: Float,
        centerY: Float,
        size: Float,
        locked: Boolean
    ) {
        val bodyWidth = size * 0.86f
        val bodyHeight = size * 0.56f
        val bodyLeft = left + (size - bodyWidth) / 2f
        val bodyTop = centerY - size * 0.04f

        lockBodyRect.set(bodyLeft, bodyTop, bodyLeft + bodyWidth, bodyTop + bodyHeight)
        val corner = dp(2f)
        canvas.drawRoundRect(lockBodyRect, corner, corner, iconPaint)

        val shackleWidth = bodyWidth * 0.62f
        val shackleLeft = bodyLeft + (bodyWidth - shackleWidth) / 2f
        val shackleTop = bodyTop - size * 0.42f
        val shackleBottom = bodyTop + size * 0.25f

        shackleRect.set(shackleLeft, shackleTop, shackleLeft + shackleWidth, shackleBottom)
        if (locked) {
            canvas.drawArc(shackleRect, 180f, 180f, false, iconPaint)
            canvas.drawLine(shackleLeft, shackleTop + shackleRect.height() / 2f, shackleLeft, bodyTop, iconPaint)
            canvas.drawLine(
                shackleLeft + shackleWidth,
                shackleTop + shackleRect.height() / 2f,
                shackleLeft + shackleWidth,
                bodyTop,
                iconPaint
            )
        } else {
            // Open shackle shifted slightly up/left
            shackleRect.offset(-dp(1f), -dp(1.5f))
            canvas.drawArc(shackleRect, 195f, 165f, false, iconPaint)
            canvas.drawLine(
                shackleRect.right,
                shackleRect.top + shackleRect.height() / 2f,
                shackleRect.right,
                bodyTop,
                iconPaint
            )
        }
    }

    private fun startHold() {
        cancelHold(resetProgress = true)
        isHolding = true

        holdAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = HOLD_DURATION_MS
            interpolator = LinearInterpolator()
            addUpdateListener { animator ->
                unlockProgress = animator.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled && isHolding) {
                        isHolding = false
                        unlockProgress = 0f
                        debounce.onUnlockCompletedWhilePressed()
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        isLocked = false
                        onLockStateChanged?.invoke(false)
                        invalidate()
                    }
                }
            })
            start()
        }
    }

    private fun cancelHold(resetProgress: Boolean) {
        isHolding = false
        holdAnimator?.cancel()
        holdAnimator = null
        if (resetProgress && unlockProgress != 0f) {
            unlockProgress = 0f
            invalidate()
        }
    }

    private fun updateContentDescription() {
        contentDescription = if (isLocked) {
            context.getString(R.string.cd_unlock_button)
        } else {
            context.getString(R.string.cd_lock_button)
        }
    }

    private fun scheduleCooldownRefresh() {
        removeCallbacks(cooldownRefreshRunnable)
        if (!isLocked && !debounce.awaitingFingerRelease) {
            val remaining = debounce.remainingCooldownMs()
            if (remaining > 0L) {
                postDelayed(cooldownRefreshRunnable, remaining + 16L)
            }
        }
        invalidate()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(cooldownRefreshRunnable)
        cancelHold(resetProgress = true)
        super.onDetachedFromWindow()
    }

    private fun dp(value: Float): Float = value * density

    private fun sp(value: Float): Float = value * scaledDensity

    companion object {
        private const val HOLD_DURATION_MS = 1200L
        private const val RELOCK_COOLDOWN_MS = 1000L
    }
}
