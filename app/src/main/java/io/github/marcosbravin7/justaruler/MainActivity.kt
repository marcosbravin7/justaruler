package io.github.marcosbravin7.justaruler

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.RoundedCorner
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Single-screen OLED ruler activity with automatic physical DPI/size detection,
 * cm/in unit switching, and touch-lock mode.
 */
class MainActivity : Activity() {

    private lateinit var rootContainer: View
    private lateinit var rulerView: RulerView
    private lateinit var controlsContainer: LinearLayout
    private lateinit var screenInfoText: TextView
    private lateinit var btnUnitCm: TextView
    private lateinit var btnUnitIn: TextView
    private lateinit var btnClearLine: TextView
    private lateinit var touchLockShield: View
    private lateinit var lockButton: HoldToUnlockButton

    private var currentUnit: RulerUnit = RulerUnit.CM
    private var currentScale: RulerScale? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rootContainer = findViewById(R.id.rootContainer)
        rulerView = findViewById(R.id.rulerView)
        controlsContainer = findViewById(R.id.controlsContainer)
        screenInfoText = findViewById(R.id.screenInfoText)
        btnUnitCm = findViewById(R.id.btnUnitCm)
        btnUnitIn = findViewById(R.id.btnUnitIn)
        btnClearLine = findViewById(R.id.btnClearLine)
        touchLockShield = findViewById(R.id.touchLockShield)
        lockButton = findViewById(R.id.lockButton)

        setupImmersiveOledWindow()
        setupSafeInsets()
        setupControls()
        refreshScale()
    }

    override fun onResume() {
        super.onResume()
        refreshScale()
        setupImmersiveOledWindow()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshScale()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            setupImmersiveOledWindow()
        }
    }

    private fun setupControls() {
        applyUnitSelection(RulerUnit.CM)

        btnUnitCm.setOnClickListener {
            applyUnitSelection(RulerUnit.CM)
        }

        btnUnitIn.setOnClickListener {
            applyUnitSelection(RulerUnit.INCH)
        }

        btnClearLine.setOnClickListener {
            rulerView.clearGuide()
        }

        rulerView.onGuideVisibilityChanged = { visible ->
            btnClearLine.visibility = if (visible) View.VISIBLE else View.GONE
        }

        touchLockShield.setOnTouchListener { _, _ -> true }

        lockButton.onLockStateChanged = { locked ->
            applyLockState(locked)
        }
    }

    private fun applyUnitSelection(unit: RulerUnit) {
        currentUnit = unit
        rulerView.unit = unit

        val isCm = unit == RulerUnit.CM
        btnUnitCm.setBackgroundResource(if (isCm) R.drawable.unit_segment_active_bg else 0)
        btnUnitCm.setTextColor(if (isCm) 0xE6FFFFFF.toInt() else 0x73FFFFFF)

        btnUnitIn.setBackgroundResource(if (!isCm) R.drawable.unit_segment_active_bg else 0)
        btnUnitIn.setTextColor(if (!isCm) 0xE6FFFFFF.toInt() else 0x73FFFFFF)

        updateScreenInfoLabel()
    }

    private fun applyLockState(locked: Boolean) {
        rulerView.isLocked = locked
        touchLockShield.visibility = if (locked) View.VISIBLE else View.GONE

        if (locked) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        controlsContainer.alpha = if (locked) 0.25f else 1.0f
        btnUnitCm.isEnabled = !locked
        btnUnitIn.isEnabled = !locked
        btnClearLine.isEnabled = !locked
    }

    private fun refreshScale() {
        val detected = RulerScale.detect(this)
        currentScale = detected
        rulerView.scale = detected
        updateScreenInfoLabel()
    }

    private fun updateScreenInfoLabel() {
        val scale = currentScale ?: return
        val dpiRounded = scale.ydpi.roundToInt()
        val lengthText = when (currentUnit) {
            RulerUnit.CM -> String.format(Locale.US, "%.1f cm", scale.screenHeightCm())
            RulerUnit.INCH -> String.format(Locale.US, "%.2f in", scale.screenHeightInches())
        }
        screenInfoText.text = "$lengthText · $dpiRounded dpi"
    }

    private fun setupSafeInsets() {
        val baseMargin = dp(20f).toInt()
        val baseTopMargin = dp(24f).toInt()
        val baseBottomMargin = dp(28f).toInt()

        rootContainer.setOnApplyWindowInsetsListener { _, insets ->
            var topSafe = 0
            var bottomSafe = 0
            var rightSafe = 0

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val cutout = insets.displayCutout
                if (cutout != null) {
                    topSafe = max(topSafe, cutout.safeInsetTop)
                    bottomSafe = max(bottomSafe, cutout.safeInsetBottom)
                    rightSafe = max(rightSafe, cutout.safeInsetRight)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val topLeftRadius = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
                val topRightRadius = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
                val bottomLeftRadius = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0
                val bottomRightRadius = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0

                topSafe = max(topSafe, max(topLeftRadius, topRightRadius))
                bottomSafe = max(bottomSafe, max(bottomLeftRadius, bottomRightRadius))
            }

            rulerView.topSafeInsetPx = topSafe
            rulerView.bottomSafeInsetPx = bottomSafe

            (controlsContainer.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.topMargin = max(baseTopMargin, topSafe + dp(12f).toInt())
                lp.marginEnd = baseMargin + rightSafe
                controlsContainer.layoutParams = lp
            }

            (lockButton.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.bottomMargin = max(baseBottomMargin, bottomSafe + dp(16f).toInt())
                lp.marginEnd = baseMargin + rightSafe
                lockButton.layoutParams = lp
            }

            insets
        }
    }

    private fun setupImmersiveOledWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { controller ->
                controller.hide(
                    WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars()
                )
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                )
        }
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
