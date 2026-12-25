package com.tubeatmos.eq

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/**
 * Custom Canvas view that renders a smooth Spotify-style 10-band EQ curve
 * with a green-to-cyan gradient stroke, translucent fill, and glowing control points.
 */
class EqCurveView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var bands: FloatArray = FloatArray(10) { 0f }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2E374B")
        strokeWidth = 2f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val dotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val dotStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00A8FF")
        strokeWidth = 3.5f
        style = Paint.Style.STROKE
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = 24f
    }

    fun setBands(newBands: FloatArray) {
        bands = newBands.copyOf(10)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val padX = 24f
        val padY = 20f
        val usableW = w - padX * 2f
        val usableH = h - padY * 2f

        // Zero dB dashed reference line
        val midY = padY + usableH / 2f
        canvas.drawLine(padX, midY, w - padX, midY, gridPaint)

        canvas.drawText("+12", w - 58f, padY + 8f, labelPaint)
        canvas.drawText("0", w - 42f, midY + 8f, labelPaint)
        canvas.drawText("-12", w - 58f, h - 8f, labelPaint)

        val xs = FloatArray(bands.size)
        val ys = FloatArray(bands.size)
        for (i in bands.indices) {
            xs[i] = padX + (i / 9f) * usableW
            val clamped = bands[i].coerceIn(-12f, 12f)
            ys[i] = padY + ((12f - clamped) / 24f) * usableH
        }

        // Smooth cubic Bezier spline
        val linePath = Path()
        linePath.moveTo(xs[0], ys[0])
        for (i in 0 until bands.size - 1) {
            val x0 = xs[maxOf(0, i - 1)]
            val y0 = ys[maxOf(0, i - 1)]
            val x1 = xs[i]
            val y1 = ys[i]
            val x2 = xs[i + 1]
            val y2 = ys[i + 1]
            val x3 = xs[minOf(bands.size - 1, i + 2)]
            val y3 = ys[minOf(bands.size - 1, i + 2)]

            val cp1x = x1 + (x2 - x0) / 6f
            val cp1y = y1 + (y2 - y0) / 6f
            val cp2x = x2 - (x3 - x1) / 6f
            val cp2y = y2 - (y3 - y1) / 6f
            linePath.cubicTo(cp1x, cp1y, cp2x, cp2y, x2, y2)
        }

        val fillPath = Path(linePath).apply {
            lineTo(xs.last(), h)
            lineTo(xs.first(), h)
            close()
        }

        linePaint.shader = LinearGradient(
            0f, 0f, w, 0f,
            intArrayOf(
                Color.parseColor("#1DB954"),
                Color.parseColor("#00D2B8"),
                Color.parseColor("#00A8FF")
            ),
            null,
            Shader.TileMode.CLAMP
        )

        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            Color.parseColor("#4D00A8FF"),
            Color.parseColor("#051DB954"),
            Shader.TileMode.CLAMP
        )

        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)

        for (i in bands.indices) {
            canvas.drawCircle(xs[i], ys[i], 7f, dotFillPaint)
            canvas.drawCircle(xs[i], ys[i], 7f, dotStrokePaint)
        }
    }
}
