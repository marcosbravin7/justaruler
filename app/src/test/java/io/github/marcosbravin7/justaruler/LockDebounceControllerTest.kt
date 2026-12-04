package io.github.marcosbravin7.justaruler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockDebounceControllerTest {

    @Test
    fun `remains disarmed until finger lifts even after long hold`() {
        var now = 1000L
        val controller = LockDebounceController(cooldownMs = 1000L, clockMs = { now })

        controller.onUnlockCompletedWhilePressed()
        assertTrue(controller.awaitingFingerRelease)
        assertFalse(controller.isReadyToLock())

        // Even 10 seconds later with finger still held down, must stay disarmed
        now += 10_000L
        assertTrue(controller.awaitingFingerRelease)
        assertFalse(controller.isReadyToLock())

        // Releasing that unlock hold must NOT lock
        assertFalse(controller.onUnlockedRelease(insideBounds = true))
        assertFalse(controller.awaitingFingerRelease)
    }

    @Test
    fun `cooldown timer starts only when finger is lifted`() {
        var now = 1000L
        val controller = LockDebounceController(cooldownMs = 1000L, clockMs = { now })

        controller.onUnlockCompletedWhilePressed()
        now += 5000L
        assertFalse(controller.onUnlockedRelease(insideBounds = true))

        // Cooldown started at now=6000, so disarmed for next 999ms
        assertFalse(controller.isReadyToLock())
        assertEquals(1000L, controller.remainingCooldownMs())

        now += 999L
        assertFalse(controller.isReadyToLock())
        assertEquals(1L, controller.remainingCooldownMs())

        now += 1L
        assertTrue(controller.isReadyToLock())
        assertEquals(0L, controller.remainingCooldownMs())
    }

    @Test
    fun `bounce during cooldown re-latches release and restarts quiet window`() {
        var now = 0L
        val controller = LockDebounceController(cooldownMs = 1000L, clockMs = { now })

        controller.onUnlockCompletedWhilePressed()
        assertFalse(controller.onUnlockedRelease(insideBounds = true))

        // Bounce arrives 300ms into cooldown -> rejected and re-latched
        now = 300L
        controller.onUnlockedPressDown()
        assertTrue(controller.awaitingFingerRelease)
        assertFalse(controller.isReadyToLock())

        // Bounce lifts at 400ms -> fresh 1000ms quiet window starts from 400ms (until 1400ms)
        now = 400L
        assertFalse(controller.onUnlockedRelease(insideBounds = true))
        assertFalse(controller.awaitingFingerRelease)

        now = 1399L
        assertFalse(controller.isReadyToLock())

        now = 1400L
        assertTrue(controller.isReadyToLock())
    }

    @Test
    fun `press held across cooldown boundary does not lock on release`() {
        var now = 0L
        val controller = LockDebounceController(cooldownMs = 1000L, clockMs = { now })

        controller.onUnlockCompletedWhilePressed()
        assertFalse(controller.onUnlockedRelease(insideBounds = true))

        // Finger presses down during cooldown at 500ms and holds past 1000ms until 2000ms
        now = 500L
        controller.onUnlockedPressDown()
        now = 2000L
        assertFalse(controller.onUnlockedRelease(insideBounds = true))

        // Fresh cooldown starts at 2000ms (ready at 3000ms)
        now = 2999L
        assertFalse(controller.isReadyToLock())
        now = 3000L
        assertTrue(controller.isReadyToLock())
    }

    @Test
    fun `clean tap after finger lift and quiet cooldown locks when released inside bounds`() {
        var now = 0L
        val controller = LockDebounceController(cooldownMs = 1000L, clockMs = { now })

        controller.onUnlockCompletedWhilePressed()
        assertFalse(controller.onUnlockedRelease(insideBounds = true))

        now = 1000L
        assertTrue(controller.isReadyToLock())

        // Releasing outside bounds does not lock
        controller.onUnlockedPressDown()
        assertFalse(controller.onUnlockedRelease(insideBounds = false))

        // Releasing inside bounds locks
        controller.onUnlockedPressDown()
        assertTrue(controller.onUnlockedRelease(insideBounds = true))
    }
}
