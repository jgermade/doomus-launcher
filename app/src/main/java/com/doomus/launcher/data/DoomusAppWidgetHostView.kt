package com.doomus.launcher.data

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.view.MotionEvent
import android.view.ViewConfiguration
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Custom [AppWidgetHostView] that resolves touch conflicts between internal widget interactions
 * (clicks, vertical list scrolling), desktop paging, and launcher long-press drag/resize gestures.
 *
 * - Normal taps and scrolls pass untouched to the widget's child views.
 * - Holding still for [ViewConfiguration.getLongPressTimeout] claims the gesture, cancels child
 *   pressed states, blocks parent paging/scrolling via [requestDisallowInterceptTouchEvent], and
 *   forwards absolute pointer coordinates in root-window space to the Compose drag coordinator.
 */
class DoomusAppWidgetHostView(context: Context) : AppWidgetHostView(context) {

    interface GestureListener {
        fun onLongPressStart(rootX: Float, rootY: Float)
        fun onDragMoveTo(rootX: Float, rootY: Float)
        fun onDragEnd(movedBeyondSlop: Boolean)
        fun onDragCancel()
    }

    var gestureListener: GestureListener? = null
    var blockChildTouches: Boolean = false

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val longPressTimeoutMs = ViewConfiguration.getLongPressTimeout().toLong()

    private var hasPerformedLongPress = false
    private var movedBeyondSlop = false
    private var downRawX = 0f
    private var downRawY = 0f
    private val rootWindowLocation = IntArray(2)

    private var lastReportedWidthDp = -1
    private var lastReportedHeightDp = -1

    private val longPressRunnable = Runnable {
        if (!isAttachedToWindow || blockChildTouches) return@Runnable
        val listener = gestureListener ?: return@Runnable
        hasPerformedLongPress = true
        movedBeyondSlop = false
        parent?.requestDisallowInterceptTouchEvent(true)
        cancelChildTouches()
        val (rootX, rootY) = rawToRootCoords(downRawX, downRawY)
        listener.onLongPressStart(rootX, rootY)
    }

    fun updateWidgetSizeDp(widthDp: Float, heightDp: Float) {
        val w = widthDp.roundToInt().coerceAtLeast(1)
        val h = heightDp.roundToInt().coerceAtLeast(1)
        if (w == lastReportedWidthDp && h == lastReportedHeightDp) return
        lastReportedWidthDp = w
        lastReportedHeightDp = h

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            updateAppWidgetSize(Bundle(), listOf(SizeF(w.toFloat(), h.toFloat())))
        } else {
            @Suppress("DEPRECATION")
            updateAppWidgetSize(null, w, h, w, h)
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (hasPerformedLongPress) {
            handleActiveDragEvent(ev)
            return true
        }
        if (blockChildTouches) {
            cancelPendingLongPress()
            return true
        }

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                hasPerformedLongPress = false
                movedBeyondSlop = false
                downRawX = ev.rawX
                downRawY = ev.rawY
                cancelPendingLongPress()
                if (gestureListener != null) {
                    postDelayed(longPressRunnable, longPressTimeoutMs)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (hypot(ev.rawX - downRawX, ev.rawY - downRawY) > touchSlop) {
                    cancelPendingLongPress()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                cancelPendingLongPress()
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Always prioritize an active long-press drag even if parent recomposes blockChildTouches.
        if (hasPerformedLongPress) {
            handleActiveDragEvent(event)
            return true
        }
        if (blockChildTouches) {
            return false
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val handledBySuper = super.onTouchEvent(event)
                // Claim ACTION_DOWN when a gesture listener is attached so non-clickable widget
                // backgrounds still deliver ACTION_MOVE/ACTION_UP for long-press dragging.
                // HorizontalPager can still intercept horizontal swipes because we do not call
                // requestDisallowInterceptTouchEvent until long-press actually triggers.
                return handledBySuper || gestureListener != null
            }

            MotionEvent.ACTION_MOVE -> {
                if (hypot(event.rawX - downRawX, event.rawY - downRawY) > touchSlop) {
                    cancelPendingLongPress()
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> cancelPendingLongPress()
        }
        return super.onTouchEvent(event)
    }

    private fun handleActiveDragEvent(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (!movedBeyondSlop &&
                    hypot(event.rawX - downRawX, event.rawY - downRawY) > touchSlop
                ) {
                    movedBeyondSlop = true
                }
                val (rootX, rootY) = rawToRootCoords(event.rawX, event.rawY)
                gestureListener?.onDragMoveTo(rootX, rootY)
            }

            MotionEvent.ACTION_UP -> {
                val didMove = movedBeyondSlop
                resetDragState()
                gestureListener?.onDragEnd(didMove)
            }

            MotionEvent.ACTION_CANCEL -> {
                resetDragState()
                gestureListener?.onDragCancel()
            }
        }
    }

    override fun cancelLongPress() {
        super.cancelLongPress()
        cancelPendingLongPress()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelPendingLongPress()
        if (hasPerformedLongPress) {
            resetDragState()
            gestureListener?.onDragCancel()
        }
    }

    private fun cancelPendingLongPress() {
        removeCallbacks(longPressRunnable)
    }

    private fun resetDragState() {
        cancelPendingLongPress()
        hasPerformedLongPress = false
        movedBeyondSlop = false
        parent?.requestDisallowInterceptTouchEvent(false)
    }

    private fun cancelChildTouches() {
        val now = SystemClock.uptimeMillis()
        val cancelEvent = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
        try {
            for (i in 0 until childCount) {
                getChildAt(i)?.dispatchTouchEvent(cancelEvent)
            }
        } finally {
            cancelEvent.recycle()
        }
    }

    private fun rawToRootCoords(rawX: Float, rawY: Float): Pair<Float, Float> {
        rootView.getLocationOnScreen(rootWindowLocation)
        return (rawX - rootWindowLocation[0]) to (rawY - rootWindowLocation[1])
    }
}
