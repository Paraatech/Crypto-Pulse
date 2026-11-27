package com.parastech.cryptopricetracker

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import java.text.NumberFormat
import java.util.Locale

class PriceChartView(context: Context) : View(context) {

    private var prices: List<Double> = emptyList()
    private var ohlc: List<Double>? = null
    var lineColor: Int = 0xFF43D6A0.toInt()

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x334A5674
        strokeWidth = dp(1f)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8995B2.toInt()
        textSize = dp(10f)
    }

    fun setPrices(values: List<Double>) {
        prices = values
        ohlc = null
        invalidate()
    }

    fun setOhlc(open: Double, high: Double, low: Double, close: Double) {
        prices = emptyList()
        ohlc = listOf(open, high, low, close)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val left = dp(54f)
        val right = width - dp(5f)
        val top = dp(12f)
        val bottom = height - dp(20f)
        if (right <= left || bottom <= top) return

        repeat(4) { index ->
            val y = top + (bottom - top) * index / 3f
            canvas.drawLine(left, y, right, y, gridPaint)
        }
        val candle = ohlc
        if (candle != null) {
            drawCandle(canvas, candle, left, right, top, bottom)
            return
        }
        if (prices.size < 2) {
            labelPaint.textSize = dp(12f)
            canvas.drawText(
                if (prices.isEmpty()) "Chart data unavailable" else "Not enough data",
                left,
                (top + bottom) / 2f,
                labelPaint
            )
            labelPaint.textSize = dp(10f)
            return
        }

        val minValue = prices.minOrNull() ?: return
        val maxValue = prices.maxOrNull() ?: return
        val range = (maxValue - minValue).takeIf { it > 0.0 } ?: (maxValue * 0.01).coerceAtLeast(0.00000001)
        val points = prices.mapIndexed { index, value ->
            val x = left + (right - left) * index / (prices.lastIndex).toFloat()
            val y = bottom - ((value - minValue) / range * (bottom - top)).toFloat()
            x to y
        }
        val linePath = Path().apply {
            moveTo(points.first().first, points.first().second)
            points.drop(1).forEach { lineTo(it.first, it.second) }
        }
        val fillPath = Path(linePath).apply {
            lineTo(points.last().first, bottom)
            lineTo(points.first().first, bottom)
            close()
        }

        fillPaint.shader = android.graphics.LinearGradient(
            0f, top, 0f, bottom,
            lineColor and 0x00FFFFFF or 0x55000000,
            lineColor and 0x00FFFFFF,
            android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawPath(fillPath, fillPaint)
        fillPaint.shader = null
        linePaint.color = lineColor
        canvas.drawPath(linePath, linePaint)

        labelPaint.textSize = dp(10f)
        val format = NumberFormat.getCurrencyInstance(Locale.US).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = 0
        }
        val labels = listOf(maxValue, (maxValue + minValue) / 2.0, minValue)
        labels.forEachIndexed { index, value ->
            val y = top + (bottom - top) * index / 2f
            canvas.drawText(format.format(value), dp(2f), y + dp(3f), labelPaint)
        }
        canvas.drawCircle(points.last().first, points.last().second, dp(3f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
        })
    }

    private fun drawCandle(
        canvas: Canvas,
        values: List<Double>,
        left: Float,
        right: Float,
        top: Float,
        bottom: Float
    ) {
        val open = values[0]
        val high = values[1]
        val low = values[2]
        val close = values[3]
        val range = (high - low).takeIf { it > 0.0 } ?: (high * 0.01).coerceAtLeast(0.00000001)
        val y = { value: Double ->
            bottom - ((value - low) / range * (bottom - top)).toFloat()
        }
        val centerX = (left + right) / 2f
        val candleColor = if (close >= open) 0xFF43D6A0.toInt() else 0xFFFF7889.toInt()
        linePaint.color = candleColor
        linePaint.strokeWidth = dp(2f)
        canvas.drawLine(centerX, y(high), centerX, y(low), linePaint)

        val bodyTop = minOf(y(open), y(close))
        val bodyBottom = maxOf(y(open), y(close)).coerceAtLeast(bodyTop + dp(4f))
        fillPaint.color = candleColor
        canvas.drawRoundRect(
            RectF(centerX - dp(12f), bodyTop, centerX + dp(12f), bodyBottom),
            dp(3f),
            dp(3f),
            fillPaint
        )

        labelPaint.textSize = dp(10f)
        val format = NumberFormat.getCurrencyInstance(Locale.US).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = 0
        }
        listOf(high, (high + low) / 2.0, low).forEachIndexed { index, value ->
            val labelY = top + (bottom - top) * index / 2f
            canvas.drawText(format.format(value), dp(2f), labelY + dp(3f), labelPaint)
        }
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
