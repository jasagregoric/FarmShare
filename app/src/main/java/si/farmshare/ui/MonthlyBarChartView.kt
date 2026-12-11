package si.farmshare.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import si.farmshare.R
import si.farmshare.util.Format
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * A small stacked bar chart: one bar per month, the bottom segment is the value of
 * picked-up orders and the top segment the value of still open orders.
 * Tapping a bar shows its values in a tooltip (the latest month is selected at first).
 * Drawn on a Canvas so the app doesn't need a chart library.
 */
class MonthlyBarChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    data class Month(val label: String, val pickedUp: Double, val open: Double) {
        val total: Double get() = pickedUp + open
    }

    var months: List<Month> = emptyList()
        set(value) {
            field = value
            selected = value.indexOfLast { it.total > 0 }.takeIf { it >= 0 } ?: value.lastIndex
            contentDescription = value.joinToString("; ") {
                context.getString(R.string.chart_month_desc, it.label, Format.price(it.pickedUp), Format.price(it.open))
            }
            invalidate()
        }

    private var selected = -1

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)
    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)
    private fun color(id: Int) = ContextCompat.getColor(context, id)

    private val donePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = color(R.color.chart_done) }
    private val openPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = color(R.color.chart_open) }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = color(R.color.outline); strokeWidth = dp(1f)
    }
    private val axisText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = color(R.color.text_secondary); textSize = sp(11f)
    }
    private val monthText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = color(R.color.text_secondary); textSize = sp(12f); textAlign = Paint.Align.CENTER
    }
    private val tipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = color(R.color.text_primary) }
    private val tipText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = color(R.color.white); textSize = sp(12f)
    }
    private val tipTitle = Paint(tipText).apply { isFakeBoldText = true }

    private val barRects = mutableListOf<RectF>()
    private val path = Path()
    private val rect = RectF()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = resolveSize(dp(230f).toInt(), heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        barRects.clear()
        if (months.isEmpty()) return

        val maxValue = niceMax(months.maxOf { it.total })
        val left = axisText.measureText(Format.priceWhole(maxValue)) + dp(10f)
        val top = dp(64f)                 // room for the tooltip
        val bottom = height - dp(26f)     // room for the month labels
        val chartH = bottom - top
        val slot = (width - left) / months.size
        val barW = min(dp(32f), slot * 0.5f)

        // Recessive grid: baseline + 2 lines, labelled on the left.
        for (i in 0..2) {
            val v = maxValue * i / 2
            val y = bottom - chartH * (v / maxValue).toFloat()
            canvas.drawLine(left, y, width.toFloat(), y, gridPaint)
            canvas.drawText(Format.priceWhole(v), 0f, y + axisText.textSize / 3, axisText)
        }

        val gap = dp(2f)     // surface gap between the stacked segments
        val radius = dp(4f)  // rounded data end; the baseline end stays square
        months.forEachIndexed { i, m ->
            val cx = left + slot * i + slot / 2
            val x0 = cx - barW / 2
            val x1 = cx + barW / 2
            val doneH = (chartH * (m.pickedUp / maxValue)).toFloat()
            val openH = (chartH * (m.open / maxValue)).toFloat()
            val doneTop = bottom - doneH
            if (m.pickedUp > 0) {
                drawBar(canvas, x0, doneTop, x1, bottom, if (m.open > 0) 0f else radius, donePaint)
            }
            if (m.open > 0) {
                val openBottom = if (m.pickedUp > 0) doneTop - gap else bottom
                drawBar(canvas, x0, openBottom - openH, x1, openBottom, radius, openPaint)
            }
            monthText.isFakeBoldText = i == selected
            monthText.color = color(if (i == selected) R.color.text_primary else R.color.text_secondary)
            canvas.drawText(m.label, cx, height - dp(8f), monthText)
            // Touch target: the whole column, much bigger than the bar.
            barRects += RectF(left + slot * i, 0f, left + slot * (i + 1), height.toFloat())
        }

        months.getOrNull(selected)?.let { drawTooltip(canvas, it, left + slot * selected + slot / 2, left) }
    }

    /** Bar with rounded top corners only (anchored to the baseline). */
    private fun drawBar(canvas: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, r: Float, paint: Paint) {
        val rr = min(r, (y1 - y0) / 2)
        path.reset()
        path.addRoundRect(x0, y0, x1, y1, floatArrayOf(rr, rr, rr, rr, 0f, 0f, 0f, 0f), Path.Direction.CW)
        canvas.drawPath(path, paint)
    }

    private fun drawTooltip(canvas: Canvas, m: Month, cx: Float, minX: Float) {
        val lines = listOf(
            "● " + context.getString(R.string.legend_picked_up) + "  " + Format.price(m.pickedUp),
            "● " + context.getString(R.string.legend_open) + "  " + Format.price(m.open)
        )
        val title = m.label + " · " + Format.price(m.total)
        val pad = dp(8f)
        val lineH = tipText.textSize * 1.35f
        val w = max(tipTitle.measureText(title), lines.maxOf { tipText.measureText(it) }) + pad * 2
        val h = lineH * 3 + pad * 1.2f
        val x = (cx - w / 2).coerceIn(minX, width - w)
        rect.set(x, 0f, x + w, h)
        canvas.drawRoundRect(rect, dp(8f), dp(8f), tipBg)
        var y = pad + tipText.textSize
        canvas.drawText(title, x + pad, y, tipTitle)
        lines.forEachIndexed { i, line ->
            y += lineH
            // The colored dot identifies the series; the text itself stays in the tooltip's text color.
            val dot = "● "
            val dotPaint = Paint(tipText).apply { color = (if (i == 0) donePaint else openPaint).color }
            canvas.drawText(dot, x + pad, y, dotPaint)
            canvas.drawText(line.removePrefix(dot), x + pad + tipText.measureText(dot), y, tipText)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
            val index = barRects.indexOfFirst { it.contains(event.x, event.y) }
            if (index >= 0 && index != selected) {
                selected = index
                invalidate()
            }
            parent?.requestDisallowInterceptTouchEvent(event.action == MotionEvent.ACTION_MOVE)
            return true
        }
        return super.onTouchEvent(event)
    }

    /**
     * Rounds the axis maximum up to 2, 4, 6, 8 or 10 × 10^n (at least 10), so both the
     * maximum and the half-way grid line are whole euros.
     */
    private fun niceMax(value: Double): Double {
        if (value <= 10) return 10.0
        val magnitude = 10.0.pow(floor(log10(value)))
        return listOf(2.0, 4.0, 6.0, 8.0, 10.0).map { it * magnitude }.first { it >= value }
    }
}
