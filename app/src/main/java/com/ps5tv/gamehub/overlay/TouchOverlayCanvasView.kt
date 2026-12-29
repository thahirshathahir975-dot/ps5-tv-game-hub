package com.ps5tv.gamehub.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.ps5tv.gamehub.data.model.ControlKind
import com.ps5tv.gamehub.data.model.ControlMappingNode
import com.ps5tv.gamehub.data.model.ControllerControl
import kotlin.math.hypot

/**
 * Hardware-accelerated canvas rendering draggable PlayStation-styled virtual touch targets
 * inside the SYSTEM_ALERT_WINDOW Overlay Editor. Supports both pointer dragging and
 * selected-node highlighting for Android TV D-pad/gamepad editing.
 */
class TouchOverlayCanvasView(
    context: Context,
    private val onNodeSelected: (ControllerControl) -> Unit,
    private val onNodeMoved: (ControllerControl, Float, Float) -> Unit
) : View(context) {

    var nodes: List<ControlMappingNode> = emptyList()
        set(value) {
            field = value
            invalidate()
        }

    var selectedControl: ControllerControl? = null
        set(value) {
            field = value
            invalidate()
        }

    private var draggingControl: ControllerControl? = null
    private var dragOffsetX = 0f
    private var dragOffsetY = 0f

    private val density = resources.displayMetrics.density

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(38, 120, 180, 255)
        strokeWidth = 1f * density
        pathEffect = DashPathEffect(floatArrayOf(6f * density, 6f * density), 0f)
    }

    private val centerCrossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(80, 59, 163, 255)
        strokeWidth = 1.5f * density
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 7f * density
        color = Color.argb(120, 59, 163, 255)
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private val coordBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(215, 9, 16, 30)
        style = Paint.Style.FILL
    }

    private val coordTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(185, 224, 255)
        textSize = 11f * density
        textAlign = Paint.Align.CENTER
    }

    private val stickKnobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(165, 245, 247, 250)
        style = Paint.Style.FILL
    }

    private val dpadArmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(150, 245, 247, 250)
        style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Rule-of-thirds alignment grid + screen center crosshair
        canvas.drawLine(w / 3f, 0f, w / 3f, h, gridPaint)
        canvas.drawLine(w * 2f / 3f, 0f, w * 2f / 3f, h, gridPaint)
        canvas.drawLine(0f, h / 3f, w, h / 3f, gridPaint)
        canvas.drawLine(0f, h * 2f / 3f, w, h * 2f / 3f, gridPaint)
        canvas.drawLine(w / 2f, 0f, w / 2f, h, centerCrossPaint)
        canvas.drawLine(0f, h / 2f, w, h / 2f, centerCrossPaint)

        for (node in nodes) {
            if (!node.enabled) continue
            val cx = node.xPercent * w
            val cy = node.yPercent * h
            val radius = node.radiusDp * density
            val isSelected = node.control == selectedControl

            if (isSelected) {
                canvas.drawCircle(cx, cy, radius + 5f * density, glowPaint)
            }

            fillPaint.color = accentFillFor(node.control, isSelected)
            ringPaint.color = if (isSelected) {
                Color.WHITE
            } else {
                accentStrokeFor(node.control)
            }

            canvas.drawCircle(cx, cy, radius, fillPaint)
            canvas.drawCircle(cx, cy, radius, ringPaint)

            when (node.control.kind) {
                ControlKind.JOYSTICK -> {
                    canvas.drawCircle(cx, cy, radius * 0.62f, ringPaint.apply { alpha = 100 })
                    ringPaint.alpha = 255
                    canvas.drawCircle(cx, cy, radius * 0.34f, stickKnobPaint)
                    labelPaint.textSize = (12f * density).coerceAtMost(radius * 0.48f)
                    canvas.drawText(
                        node.control.shortLabel,
                        cx,
                        cy + radius * 0.78f,
                        labelPaint
                    )
                }

                ControlKind.DPAD_CLUSTER -> {
                    val arm = radius * 0.65f
                    val thick = radius * 0.24f
                    val hRect = RectF(cx - arm, cy - thick, cx + arm, cy + thick)
                    val vRect = RectF(cx - thick, cy - arm, cx + thick, cy + arm)
                    canvas.drawRoundRect(hRect, 4f * density, 4f * density, dpadArmPaint)
                    canvas.drawRoundRect(vRect, 4f * density, 4f * density, dpadArmPaint)
                }

                ControlKind.BUTTON -> {
                    labelPaint.textSize = (15f * density).coerceAtMost(radius * 0.68f)
                    val baseline = cy - (labelPaint.descent() + labelPaint.ascent()) / 2f
                    canvas.drawText(node.control.shortLabel, cx, baseline, labelPaint)
                }
            }

            if (isSelected) {
                val badge = "${node.control.displayName}  (${(node.xPercent * 100).toInt()}%, ${(node.yPercent * 100).toInt()}%)"
                val textWidth = coordTextPaint.measureText(badge)
                val padX = 10f * density
                val badgeH = 22f * density
                val badgeY = if (cy - radius - badgeH - 12f * density > 70f * density) {
                    cy - radius - badgeH - 10f * density
                } else {
                    cy + radius + 10f * density
                }
                val badgeLeft = (cx - textWidth / 2f - padX).coerceIn(8f * density, w - textWidth - padX * 2f - 8f * density)
                val badgeRect = RectF(badgeLeft, badgeY, badgeLeft + textWidth + padX * 2f, badgeY + badgeH)
                canvas.drawRoundRect(badgeRect, 11f * density, 11f * density, coordBgPaint)
                canvas.drawText(badge, badgeRect.centerX(), badgeRect.centerY() + 4f * density, coordTextPaint)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width.toFloat().coerceAtLeast(1f)
        val h = height.toFloat().coerceAtLeast(1f)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = findNodeAt(event.x, event.y, w, h) ?: return false
                draggingControl = hit.control
                selectedControl = hit.control
                dragOffsetX = hit.xPercent * w - event.x
                dragOffsetY = hit.yPercent * h - event.y
                onNodeSelected(hit.control)
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val ctrl = draggingControl ?: return false
                val newX = ((event.x + dragOffsetX) / w).coerceIn(0.03f, 0.97f)
                val newY = ((event.y + dragOffsetY) / h).coerceIn(0.05f, 0.95f)
                onNodeMoved(ctrl, newX, newY)
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val hadDrag = draggingControl != null
                draggingControl = null
                return hadDrag
            }
        }
        return false
    }

    private fun findNodeAt(x: Float, y: Float, w: Float, h: Float): ControlMappingNode? {
        return nodes.asReversed().firstOrNull { node ->
            if (!node.enabled) return@firstOrNull false
            val cx = node.xPercent * w
            val cy = node.yPercent * h
            val hitRadius = (node.radiusDp + 10f) * density
            hypot((x - cx).toDouble(), (y - cy).toDouble()) <= hitRadius
        }
    }

    private fun accentFillFor(control: ControllerControl, selected: Boolean): Int {
        val alpha = if (selected) 215 else 150
        return when (control) {
            ControllerControl.BUTTON_A -> Color.argb(alpha, 0, 112, 209)
            ControllerControl.BUTTON_B -> Color.argb(alpha, 214, 65, 97)
            ControllerControl.BUTTON_X -> Color.argb(alpha, 169, 98, 224)
            ControllerControl.BUTTON_Y -> Color.argb(alpha, 34, 178, 134)
            ControllerControl.LEFT_STICK, ControllerControl.RIGHT_STICK -> Color.argb(if (selected) 130 else 88, 10, 22, 48)
            else -> Color.argb(alpha, 26, 42, 74)
        }
    }

    private fun accentStrokeFor(control: ControllerControl): Int {
        return when (control) {
            ControllerControl.BUTTON_A -> Color.rgb(100, 190, 255)
            ControllerControl.BUTTON_B -> Color.rgb(255, 130, 155)
            ControllerControl.BUTTON_X -> Color.rgb(214, 164, 255)
            ControllerControl.BUTTON_Y -> Color.rgb(110, 232, 190)
            else -> Color.rgb(148, 196, 255)
        }
    }
}
