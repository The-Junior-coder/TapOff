package com.tapoff.app

import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Pure coordinate and drag-threshold helpers for the floating power button.
 * Kept free of Android framework dependencies so it can be unit-tested directly.
 */
object OverlayPositionHelper {

    data class Point(val x: Int, val y: Int)

    data class Fraction(val xFraction: Float, val yFraction: Float)

    fun defaultTopRightPosition(
        screenWidth: Int,
        screenHeight: Int,
        buttonSize: Int,
        margin: Int,
        topInset: Int = 0
    ): Point {
        val rawX = screenWidth - buttonSize - margin
        val rawY = topInset + margin
        return clamp(rawX, rawY, screenWidth, screenHeight, buttonSize)
    }

    fun clamp(
        x: Int,
        y: Int,
        screenWidth: Int,
        screenHeight: Int,
        buttonSize: Int
    ): Point {
        val maxX = (screenWidth - buttonSize).coerceAtLeast(0)
        val maxY = (screenHeight - buttonSize).coerceAtLeast(0)
        return Point(
            x = x.coerceIn(0, maxX),
            y = y.coerceIn(0, maxY)
        )
    }

    fun toFraction(
        x: Int,
        y: Int,
        screenWidth: Int,
        screenHeight: Int,
        buttonSize: Int
    ): Fraction {
        val maxX = (screenWidth - buttonSize).coerceAtLeast(1)
        val maxY = (screenHeight - buttonSize).coerceAtLeast(1)
        return Fraction(
            xFraction = (x.toFloat() / maxX).coerceIn(0f, 1f),
            yFraction = (y.toFloat() / maxY).coerceIn(0f, 1f)
        )
    }

    fun fromFraction(
        xFraction: Float,
        yFraction: Float,
        screenWidth: Int,
        screenHeight: Int,
        buttonSize: Int
    ): Point {
        val maxX = (screenWidth - buttonSize).coerceAtLeast(0)
        val maxY = (screenHeight - buttonSize).coerceAtLeast(0)
        val x = (xFraction.coerceIn(0f, 1f) * maxX).roundToInt()
        val y = (yFraction.coerceIn(0f, 1f) * maxY).roundToInt()
        return clamp(x, y, screenWidth, screenHeight, buttonSize)
    }
}

/**
 * Tracks touch-down, move, and up events to distinguish intentional drags from taps.
 */
class DragTouchDetector(private val touchSlop: Float) {
    private var startRawX = 0f
    private var startRawY = 0f
    private var startParamX = 0
    private var startParamY = 0
    var isDragging: Boolean = false
        private set

    fun onDown(rawX: Float, rawY: Float, paramX: Int, paramY: Int) {
        startRawX = rawX
        startRawY = rawY
        startParamX = paramX
        startParamY = paramY
        isDragging = false
    }

    /**
     * Updates drag state and returns the new unclamped (x, y) position if dragging,
     * or null if movement is still within [touchSlop].
     */
    fun onMove(rawX: Float, rawY: Float): OverlayPositionHelper.Point? {
        val dx = rawX - startRawX
        val dy = rawY - startRawY
        if (!isDragging && hypot(dx.toDouble(), dy.toDouble()) > touchSlop) {
            isDragging = true
        }
        return if (isDragging) {
            OverlayPositionHelper.Point(
                x = (startParamX + dx).roundToInt(),
                y = (startParamY + dy).roundToInt()
            )
        } else {
            null
        }
    }

    /**
     * Returns true if the gesture should be treated as a tap (not a drag).
     */
    fun onUp(): Boolean {
        val wasTap = !isDragging
        isDragging = false
        return wasTap
    }

    fun onCancel() {
        isDragging = false
    }
}
