package com.irlab.simulator

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.irlab.simulator.data.Peak
import kotlin.math.*

class SpectrumView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    var spec: FloatArray? = null            // absorbance, 4000 down to 400, step 2
    var compare: FloatArray? = null
    var peaks: List<Peak> = emptyList()
    var selected: Peak? = null
    var wmax = 4000
    var wmin = 400
    var transmittance = true
    var showPeaks = true
    var progress = 1f
    var interferogram = -1f                 // 0..1 while animating, -1 = hidden
    var onPeak: (Peak?) -> Unit = {}

    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val padL = 44 * d
    private val padR = 10 * d
    private val padT = 24 * d
    private val padB = 40 * d

    private fun color(id: Int) = ContextCompat.getColor(context, id)
    private fun x(w: Float) = padL + (wmax - w) / (wmax - wmin) * (width - padL - padR)
    private fun value(a: Float) = if (transmittance) 100f * 10f.pow(-a) else a
    private fun y(v: Float): Float {
        val mx = if (transmittance) 105f else max(1.2f, 1.1f * (spec?.maxOrNull() ?: 0f))
        return padT + (1 - v / mx) * (height - padT - padB)
    }

    private fun text(c: Canvas, s: String, px: Float, py: Float) {
        paint.style = Paint.Style.FILL
        paint.color = color(R.color.ink)
        paint.textSize = 10 * d
        paint.textAlign = Paint.Align.CENTER
        c.drawText(s, px, py, paint)
    }

    private fun stroke(col: Int, w: Float, dashed: Boolean = false) {
        paint.style = Paint.Style.STROKE
        paint.color = col
        paint.strokeWidth = w * d
        paint.pathEffect = if (dashed) DashPathEffect(floatArrayOf(6 * d, 4 * d), 0f) else null
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(color(R.color.bg))
        if (interferogram >= 0) drawInterferogram(c) else drawSpectrum(c)
    }

    private fun drawInterferogram(c: Canvas) {
        val path = Path()
        val n = (interferogram * 760).toInt()
        for (i in 0..n) {
            val t = (i - 380) / 380.0
            var v = exp(-t * t * 60) * cos(t * 190)
            peaks.forEach { v += .3 * cos(t * it.wavenumber / 18) * exp(-t * t * 8) }
            val px = i / 760f * width
            val py = height / 2f - (v * .5).toFloat() * height * .35f
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        stroke(color(R.color.compare), 1.5f)
        c.drawPath(path, paint)
        paint.pathEffect = null
        text(c, "Interferogram: Intensity vs Mirror Position", width / 2f, 16 * d)
    }

    private fun drawSpectrum(c: Canvas) {
        val step = if (wmax - wmin > 2000) 500 else 200
        for (w in (wmin + step - 1) / step * step..wmax step step) {
            val px = x(w.toFloat())
            stroke(color(R.color.line), 1f)
            c.drawLine(px, padT, px, height - padB, paint)
            text(c, w.toString(), px, height - padB + 14 * d)
        }
        for (k in 0..4) {
            val v = (if (transmittance) 100f else max(1f, spec?.maxOrNull() ?: 1f)) * k / 4
            text(c, if (transmittance) v.toInt().toString() else "%.2f".format(v), padL / 2, y(v))
        }
        text(c, "Wavenumber (cm⁻¹)", width / 2f, height - 6 * d)
        text(c, if (transmittance) "Transmittance %" else "Absorbance", width / 2f, 12 * d)
        val data = spec ?: return text(c, "لا يوجد طيف بعد — نفّذ الخطوات", width / 2f, height / 2f)

        c.save()
        c.clipRect(padL, padT, width - padR, height - padB)
        fun line(a: FloatArray, col: Int, dashed: Boolean) {
            val path = Path()
            val count = (a.size * progress).toInt().coerceIn(1, a.size)
            for (i in 0 until count) {
                val px = x(4000f - 2 * i)
                val py = y(value(a[i]))
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            stroke(col, 1.8f, dashed)
            c.drawPath(path, paint)
            paint.pathEffect = null
        }
        compare?.let { line(it, color(R.color.compare), true) }
        line(data, color(R.color.primary), false)
        c.restore()

        if (!showPeaks || progress < 1f) return
        peaks.filter { it.wavenumber in wmin..wmax }.forEachIndexed { i, p ->
            val a = data[((4000 - p.wavenumber) / 2).coerceIn(0, data.lastIndex)]
            val offset = (if (i % 2 == 0) -4 else 12) * d
            val py = if (transmittance) y(value(a)) + abs(offset) else y(a) - abs(offset)
            text(c, p.wavenumber.toString(), x(p.wavenumber.toFloat()), py.coerceIn(padT, height - padB - 2 * d))
        }
        selected?.takeIf { it.wavenumber in wmin..wmax }?.let {
            val px = x(it.wavenumber.toFloat())
            stroke(color(R.color.compare), 1.5f, true)
            c.drawLine(px, padT, px, height - padB, paint)
            paint.pathEffect = null
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (spec == null || progress < 1f) return false
        if (e.action == MotionEvent.ACTION_UP) {
            val best = peaks.filter { it.wavenumber in wmin..wmax }.minByOrNull { abs(x(it.wavenumber.toFloat()) - e.x) }
            onPeak(best?.takeIf { abs(x(it.wavenumber.toFloat()) - e.x) < 24 * d })
            performClick()
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
