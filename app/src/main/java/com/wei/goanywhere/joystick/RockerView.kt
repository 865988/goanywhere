package com.wei.goanywhere.joystick

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.VectorDrawable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import com.wei.goanywhere.R
import kotlin.math.atan2
import kotlin.math.hypot

class RockerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    fun interface Listener {
        fun onDirectionChanged(auto: Boolean, angleDegrees: Double, radiusRatio: Double)
    }

    private val outerCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.grey)
        alpha = 180
    }
    private val innerCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.lightgrey)
        alpha = 180
    }
    private val innerIconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        alpha = 200
    }

    private var innerCenterX = 0f
    private var innerCenterY = 0f
    private var viewCenterX = 0f
    private var viewCenterY = 0f
    private var outerCircleRadius = 0
    private var innerCircleRadius = 0

    private var rockerBitmap: Bitmap = loadScaledBitmap(R.drawable.ic_lock_close)
    private var srcRect = Rect(0, 0, rockerBitmap.width, rockerBitmap.height)
    private var dstRect: Rect? = null

    private var isAuto = true
    private var isClick = false
    private var listener: Listener? = null

    fun setListener(listener: Listener?) {
        this.listener = listener
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        if (dstRect == null) {
            val size = measuredWidth
            setMeasuredDimension(size, size)
            val center = size / 2f
            innerCenterX = center
            innerCenterY = center
            viewCenterX = center
            viewCenterY = center
            outerCircleRadius = size / 2
            innerCircleRadius = size / 5
            updateDstRect()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawCircle(viewCenterX, viewCenterY, outerCircleRadius.toFloat(), outerCirclePaint)
        canvas.drawCircle(innerCenterX, innerCenterY, innerCircleRadius.toFloat(), innerCirclePaint)
        dstRect?.let { canvas.drawBitmap(rockerBitmap, srcRect, it, innerIconPaint) }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                val dx = event.x - innerCenterX
                val dy = event.y - innerCenterY
                if (hypot(dx.toDouble(), dy.toDouble()) > innerCircleRadius) {
                    return true
                }
                isClick = true
            }
            MotionEvent.ACTION_MOVE -> {
                moveToPosition(event.x, event.y)
                isClick = false
            }
            MotionEvent.ACTION_UP -> {
                if (isClick) {
                    isClick = false
                    toggleLock()
                    invalidate()
                }
                if (!isAuto) {
                    moveToPosition(viewCenterX, viewCenterY)
                }
                performClick()
            }
        }
        return true
    }

    private fun moveToPosition(x: Float, y: Float) {
        val maxDistance = (outerCircleRadius - innerCircleRadius).coerceAtLeast(1)
        val distance = hypot((x - viewCenterX).toDouble(), (y - viewCenterY).toDouble()).toFloat()

        if (distance < maxDistance) {
            innerCenterX = x
            innerCenterY = y
        } else {
            innerCenterX = (x - viewCenterX) * maxDistance / distance + viewCenterX
            innerCenterY = (y - viewCenterY) * maxDistance / distance + viewCenterY
        }

        updateDstRect()
        invalidate()

        val angle = Math.toDegrees(
            atan2((innerCenterX - viewCenterX).toDouble(), (innerCenterY - viewCenterY).toDouble())
        ) - 90.0
        val ratio = hypot(
            (innerCenterX - viewCenterX).toDouble(),
            (innerCenterY - viewCenterY).toDouble()
        ) / maxDistance
        listener?.onDirectionChanged(true, angle, ratio)
    }

    private fun toggleLock() {
        isAuto = !isAuto
        val resId = if (isAuto) R.drawable.ic_lock_close else R.drawable.ic_lock_open
        rockerBitmap.recycle()
        rockerBitmap = loadScaledBitmap(resId)
        srcRect = Rect(0, 0, rockerBitmap.width, rockerBitmap.height)
        updateDstRect()
    }

    private fun updateDstRect() {
        dstRect = Rect(
            (innerCenterX - rockerBitmap.width).toInt(),
            (innerCenterY - rockerBitmap.height).toInt(),
            (innerCenterX + rockerBitmap.width).toInt(),
            (innerCenterY + rockerBitmap.height).toInt()
        )
    }

    private fun loadScaledBitmap(drawableId: Int): Bitmap {
        val drawable = ContextCompat.getDrawable(context, drawableId)
            ?: return createBitmap(1, 1)
        val raw = when (drawable) {
            is BitmapDrawable -> drawable.bitmap
            is VectorDrawable -> {
                val bmp = createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bmp
            }
            else -> createBitmap(1, 1)
        }
        val matrix = Matrix().apply { postScale(0.45f, 0.45f) }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    }
}
