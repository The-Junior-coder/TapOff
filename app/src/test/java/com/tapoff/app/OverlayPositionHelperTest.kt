package com.tapoff.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayPositionHelperTest {

    @Test
    fun defaultTopRightPosition_placesButtonNearTopRight() {
        val pos = OverlayPositionHelper.defaultTopRightPosition(
            screenWidth = 1080,
            screenHeight = 2400,
            buttonSize = 156,
            margin = 48,
            topInset = 72
        )

        assertEquals(1080 - 156 - 48, pos.x)
        assertEquals(72 + 48, pos.y)
    }

    @Test
    fun clamp_keepsButtonWithinScreenBounds() {
        val negative = OverlayPositionHelper.clamp(-50, -20, 1080, 2400, 150)
        assertEquals(0, negative.x)
        assertEquals(0, negative.y)

        val overflow = OverlayPositionHelper.clamp(2000, 3000, 1080, 2400, 150)
        assertEquals(1080 - 150, overflow.x)
        assertEquals(2400 - 150, overflow.y)
    }

    @Test
    fun fractionConversion_preservesRelativePositionOnRotation() {
        val buttonSize = 150
        val portraitPos = OverlayPositionHelper.Point(x = 930, y = 450)
        val fraction = OverlayPositionHelper.toFraction(
            x = portraitPos.x,
            y = portraitPos.y,
            screenWidth = 1080,
            screenHeight = 2400,
            buttonSize = buttonSize
        )

        val landscapePos = OverlayPositionHelper.fromFraction(
            xFraction = fraction.xFraction,
            yFraction = fraction.yFraction,
            screenWidth = 2400,
            screenHeight = 1080,
            buttonSize = buttonSize
        )

        assertEquals(2400 - buttonSize, landscapePos.x)
        assertTrue(landscapePos.y in 0..(1080 - buttonSize))
    }

    @Test
    fun dragTouchDetector_smallMovementCountsAsTap() {
        val detector = DragTouchDetector(touchSlop = 24f)
        detector.onDown(rawX = 500f, rawY = 500f, paramX = 400, paramY = 400)

        assertNull(detector.onMove(rawX = 505f, rawY = 506f))
        assertFalse(detector.isDragging)
        assertTrue(detector.onUp())
    }

    @Test
    fun dragTouchDetector_largeMovementPreventsAccidentalTap() {
        val detector = DragTouchDetector(touchSlop = 24f)
        detector.onDown(rawX = 500f, rawY = 500f, paramX = 400, paramY = 400)

        val moved = detector.onMove(rawX = 560f, rawY = 540f)
        assertNotNull(moved)
        assertEquals(460, moved!!.x)
        assertEquals(440, moved.y)
        assertTrue(detector.isDragging)
        assertFalse(detector.onUp())
    }

    @Test
    fun dragTouchDetector_cancelResetsDragState() {
        val detector = DragTouchDetector(touchSlop = 10f)
        detector.onDown(rawX = 100f, rawY = 100f, paramX = 50, paramY = 50)
        detector.onMove(rawX = 200f, rawY = 200f)
        assertTrue(detector.isDragging)

        detector.onCancel()
        assertFalse(detector.isDragging)
    }
}
