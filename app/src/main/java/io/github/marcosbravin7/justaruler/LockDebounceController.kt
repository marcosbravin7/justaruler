package io.github.marcosbravin7.justaruler

/**
 * Switch anti-debounce state machine for the lock/unlock button.
 *
 * After an unlock completes while the finger is still pressed, the button
 * stays disarmed until the finger fully lifts AND remains released for
 * [cooldownMs] without any bounce presses. Any press during the quiet
 * window re-latches [awaitingFingerRelease] so a fresh quiet window starts
 * only after that contact releases.
 */
class LockDebounceController(
    private val cooldownMs: Long = 1000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    var awaitingFingerRelease: Boolean = false
        private set

    private var quietUntilMs: Long = 0L
    private var activeUnlockedTap: Boolean = false

    fun onUnlockCompletedWhilePressed() {
        awaitingFingerRelease = true
        activeUnlockedTap = false
    }

    fun isReadyToLock(): Boolean {
        return !awaitingFingerRelease && clockMs() >= quietUntilMs
    }

    fun remainingCooldownMs(): Long {
        if (awaitingFingerRelease) return cooldownMs
        return (quietUntilMs - clockMs()).coerceAtLeast(0L)
    }

    fun onUnlockedPressDown() {
        if (isReadyToLock()) {
            activeUnlockedTap = true
        } else {
            // Either finger never lifted after unlock or a bounce occurred during cooldown:
            // re-latch so the cooldown only begins once contact is fully released.
            activeUnlockedTap = false
            awaitingFingerRelease = true
        }
    }

    /**
     * Returns true if and only if the button should transition to locked.
     */
    fun onUnlockedRelease(insideBounds: Boolean): Boolean {
        if (awaitingFingerRelease) {
            awaitingFingerRelease = false
            activeUnlockedTap = false
            quietUntilMs = clockMs() + cooldownMs
            return false
        }
        val shouldLock = activeUnlockedTap && insideBounds && clockMs() >= quietUntilMs
        activeUnlockedTap = false
        return shouldLock
    }

    fun onUnlockedCancel() {
        if (awaitingFingerRelease) {
            awaitingFingerRelease = false
            quietUntilMs = clockMs() + cooldownMs
        }
        activeUnlockedTap = false
    }

    fun reset() {
        awaitingFingerRelease = false
        activeUnlockedTap = false
        quietUntilMs = 0L
    }
}
