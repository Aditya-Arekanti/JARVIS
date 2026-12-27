package dev.jarvis.screencast

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class JarvisCoreView(context: Context) : View(context) {
    private val cyan = Color.rgb(73, 231, 255)
    private val blue = Color.rgb(45, 124, 255)
    private val amber = Color.rgb(255, 174, 86)
    private val white = Color.rgb(218, 248, 255)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = 0f
    private var state = "IDLE"
    private var statusText = "AWAITING COMMAND"
    private val density = resources.displayMetrics.density
    private val ticker = object : Runnable {
        override fun run() {
            phase = (phase + 1.1f) % 360f
            invalidate()
            postDelayed(this, 40L)
        }
    }

    fun setState(value: String) {
        if (state != value) { state = value; invalidate() }
    }

    fun setStatusText(value: String) {
        val safe = value.replace('\n', ' ').take(56)
        if (safe.isNotBlank() && statusText != safe) { statusText = safe.uppercase(); invalidate() }
    }

    private fun dp(value: Float) = value * density
    private fun alpha(color: Int, amount: Int) =
        Color.argb(amount, Color.red(color), Color.green(color), Color.blue(color))

    override fun onAttachedToWindow() { super.onAttachedToWindow(); removeCallbacks(ticker); post(ticker) }
    override fun onDetachedFromWindow() { removeCallbacks(ticker); super.onDetachedFromWindow() }

    private fun text(canvas: Canvas, value: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.LEFT) {
        paint.style = Paint.Style.FILL
        paint.shader = null
        paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        paint.textSize = dp(size)
        paint.textAlign = align
        paint.color = color
        canvas.drawText(value, x, y, paint)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return
        val cx = width / 2f
        val cy = height * 0.405f
        val radius = minOf(width * 0.255f, height * 0.285f).coerceAtLeast(dp(54f))
        val active = state == "LISTENING" || state == "THINKING" || state == "ACTIVE"
        val alert = state == "ALERT"
        val primary = if (alert) amber else cyan
        val pulse = 1f + (if (active) 0.035f else 0.012f) * sin(phase * PI / 45.0).toFloat()

        // Atmospheric radial glow behind the hologram.
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(cx, cy, radius * 2.0f,
            intArrayOf(alpha(primary, 70), Color.argb(25, 0, 90, 150), Color.TRANSPARENT),
            floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius * 2f, paint)
        paint.shader = null

        // HUD frame corners and fine grid.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1f)
        paint.color = Color.argb(42, 76, 188, 224)
        for (i in -2..2) {
            val y = cy + dp(i * 27f)
            canvas.drawLine(dp(12f), y, width - dp(12f), y, paint)
        }
        val frame = dp(13f)
        val corner = dp(18f)
        paint.color = Color.argb(150, 37, 130, 169)
        paint.strokeWidth = dp(1.4f)
        val left = frame; val right = width - frame; val top = dp(9f); val bottom = height - dp(7f)
        canvas.drawLine(left, top, left + corner, top, paint)
        canvas.drawLine(left, top, left, top + corner, paint)
        canvas.drawLine(right, top, right - corner, top, paint)
        canvas.drawLine(right, top, right, top + corner, paint)
        canvas.drawLine(left, bottom, left + corner, bottom, paint)
        canvas.drawLine(left, bottom, left, bottom - corner, paint)
        canvas.drawLine(right, bottom, right - corner, bottom, paint)
        canvas.drawLine(right, bottom, right, bottom - corner, paint)

        // Concentric radar rings.
        paint.color = Color.argb(80, 60, 176, 218)
        paint.strokeWidth = dp(0.8f)
        canvas.drawCircle(cx, cy, radius * 1.48f, paint)
        canvas.drawCircle(cx, cy, radius * 1.27f, paint)
        canvas.drawCircle(cx, cy, radius * 1.06f, paint)
        canvas.drawCircle(cx, cy, radius * 0.90f, paint)

        // Rotating radar sweep.
        paint.style = Paint.Style.FILL
        paint.shader = android.graphics.SweepGradient(cx, cy,
            intArrayOf(Color.TRANSPARENT, alpha(primary, 8), alpha(primary, 55), Color.TRANSPARENT),
            floatArrayOf(0f, 0.70f, 0.94f, 1f))
        canvas.save()
        canvas.rotate(phase * 1.5f, cx, cy)
        canvas.drawCircle(cx, cy, radius * 1.47f, paint)
        canvas.restore()
        paint.shader = null

        // Split orbital arcs.
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = dp(2.2f)
        paint.color = alpha(primary, 215)
        val outer = RectF(cx - radius * 1.28f, cy - radius * 1.28f, cx + radius * 1.28f, cy + radius * 1.28f)
        canvas.drawArc(outer, phase, 74f, false, paint)
        canvas.drawArc(outer, phase + 142f, 30f, false, paint)
        canvas.drawArc(outer, phase + 255f, 48f, false, paint)
        paint.strokeWidth = dp(1.3f)
        paint.color = alpha(blue, 180)
        val inner = RectF(cx - radius * 1.08f, cy - radius * 1.08f, cx + radius * 1.08f, cy + radius * 1.08f)
        canvas.drawArc(inner, -phase * 0.8f, 104f, false, paint)
        canvas.drawArc(inner, 175f - phase * 0.8f, 60f, false, paint)

        // Instrument ticks and orbit nodes.
        for (i in 0 until 72) {
            val angle = (i * 5.0 + phase * 0.10) * PI / 180.0
            val major = i % 6 == 0
            val r1 = radius * 1.34f
            val r2 = radius * (if (major) 1.47f else 1.39f)
            paint.strokeWidth = dp(if (major) 1.6f else 0.7f)
            paint.color = if (major) Color.argb(190, 105, 225, 250) else Color.argb(70, 65, 160, 204)
            canvas.drawLine(cx + cos(angle).toFloat() * r1, cy + sin(angle).toFloat() * r1,
                cx + cos(angle).toFloat() * r2, cy + sin(angle).toFloat() * r2, paint)
        }
        for (i in 0 until 6) {
            val a = (phase * (if (i % 2 == 0) 0.8 else -0.55) + i * 60.0) * PI / 180.0
            val r = radius * (if (i % 2 == 0) 1.25f else 1.08f)
            val x = cx + cos(a).toFloat() * r
            val y = cy + sin(a).toFloat() * r
            paint.style = Paint.Style.FILL
            paint.color = alpha(primary, 45)
            canvas.drawCircle(x, y, dp(5f), paint)
            paint.color = primary
            canvas.drawCircle(x, y, dp(1.8f), paint)
            paint.style = Paint.Style.STROKE
        }

        // Intelligence core with layered glass-like glow.
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(cx, cy, radius * 0.92f,
            intArrayOf(Color.rgb(21, 91, 125), Color.rgb(7, 34, 57), Color.rgb(2, 12, 25)),
            floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius * 0.84f * pulse, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.8f)
        paint.color = alpha(primary, 220)
        canvas.drawCircle(cx, cy, radius * 0.84f * pulse, paint)
        paint.strokeWidth = dp(1f)
        paint.color = Color.argb(90, 114, 220, 246)
        canvas.drawCircle(cx, cy, radius * 0.70f, paint)

        // Inner energy halo.
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(cx, cy, radius * 0.48f,
            intArrayOf(alpha(primary, if (active) 70 else 38), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius * 0.48f, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.2f)
        paint.color = alpha(primary, 160)
        canvas.drawCircle(cx, cy, radius * 0.48f, paint)

        // Core glyph and live state.
        text(canvas, "J", cx, cy + dp(11f), 31f, white, Paint.Align.CENTER)
        text(canvas, "J.A.R.V.I.S.", cx, cy + radius * 1.67f, 10f, primary, Paint.Align.CENTER)
        text(canvas, state.replace('_', ' '), cx, cy + radius * 1.88f, 9f, Color.rgb(177, 218, 234), Paint.Align.CENTER)

        // Small telemetry labels around the core.
        text(canvas, "CORE", dp(21f), cy - radius * 0.88f, 8f, Color.rgb(105, 192, 220))
        text(canvas, "LIVE", width - dp(21f), cy - radius * 0.88f, 8f, primary, Paint.Align.RIGHT)
        text(canvas, "NEURAL LINK", dp(21f), cy + radius * 1.08f, 7f, Color.rgb(94, 160, 190))
        text(canvas, "SECURE CHANNEL", width - dp(21f), cy + radius * 1.08f, 7f, Color.rgb(94, 160, 190), Paint.Align.RIGHT)

        // Animated signal spectrum along the lower edge.
        val bars = 42
        val barWidth = dp(2.2f)
        val gap = dp(2.5f)
        val total = bars * (barWidth + gap)
        val start = cx - total / 2f
        for (i in 0 until bars) {
            val wave = (sin((i * 0.53f + phase * 0.07f).toDouble()).toFloat() + 1f) / 2f
            val h = dp(2f) + dp(if (active) 13f else 4f) * wave
            paint.style = Paint.Style.FILL
            paint.color = alpha(if (i % 7 == 0) blue else primary, if (active) 210 else 105)
            canvas.drawRoundRect(start + i * (barWidth + gap), height - dp(17f) - h,
                start + i * (barWidth + gap) + barWidth, height - dp(17f), dp(2f), dp(2f), paint)
        }
        text(canvas, statusText, cx, height - dp(2f), 7f, Color.rgb(117, 174, 196), Paint.Align.CENTER)
    }
}
