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
    private val cyan = Color.rgb(70, 224, 255)
    private val blue = Color.rgb(35, 115, 255)
    private val dim = Color.rgb(22, 87, 120)
    private val white = Color.rgb(206, 244, 255)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = 0f
    private var state = "IDLE"
    private var statusText = "AWAITING COMMAND"
    private val density = resources.displayMetrics.density
    private val ticker = object : Runnable {
        override fun run() {
            phase = (phase + 1.4f) % 360f
            invalidate()
            postDelayed(this, 32L)
        }
    }

    fun setState(value: String) {
        if (state != value) {
            state = value
            invalidate()
        }
    }

    fun setStatusText(value: String) {
        val safe = value.replace('\n', ' ').take(56)
        if (safe.isNotBlank() && statusText != safe) {
            statusText = safe.uppercase()
            invalidate()
        }
    }

    private fun dp(value: Float) = value * density
    private fun alpha(color: Int, amount: Int) = Color.argb(amount, Color.red(color), Color.green(color), Color.blue(color))

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(ticker)
        post(ticker)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height * 0.46f
        val radius = minOf(width * 0.31f, height * 0.39f).coerceAtLeast(dp(58f))
        val active = state == "LISTENING" || state == "THINKING" || state == "ACTIVE"
        val alert = state == "ALERT"
        val primary = if (alert) Color.rgb(255, 166, 82) else cyan
        val glow = if (alert) Color.rgb(130, 65, 25) else Color.rgb(0, 92, 145)

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(cx, cy, radius * 1.55f,
            intArrayOf(Color.argb(105, 0, 160, 220), Color.argb(28, 0, 80, 145), Color.TRANSPARENT),
            floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius * 1.55f, paint)
        paint.shader = null

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1f)
        paint.color = Color.argb(75, 61, 160, 198)
        canvas.drawCircle(cx, cy, radius * 1.31f, paint)
        canvas.drawCircle(cx, cy, radius * 1.18f, paint)

        paint.strokeWidth = dp(2f)
        paint.color = alpha(primary, 190)
        val oval = RectF(cx - radius * 1.16f, cy - radius * 1.16f, cx + radius * 1.16f, cy + radius * 1.16f)
        canvas.drawArc(oval, phase, 76f, false, paint)
        canvas.drawArc(oval, phase + 180f, 42f, false, paint)

        paint.strokeWidth = dp(1.4f)
        paint.color = Color.argb(120, blue)
        val inner = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(inner, -phase * 0.7f, 112f, false, paint)
        canvas.drawArc(inner, 160f - phase * 0.7f, 65f, false, paint)

        for (i in 0 until 48) {
            val angle = (i * 7.5 + phase * 0.12) * PI / 180.0
            val r1 = radius * 1.22f
            val r2 = if (i % 4 == 0) radius * 1.34f else radius * 1.27f
            paint.strokeWidth = if (i % 4 == 0) dp(1.8f) else dp(0.8f)
            paint.color = if (i % 4 == 0) Color.argb(180, 85, 211, 246) else Color.argb(75, 50, 139, 190)
            canvas.drawLine(
                cx + cos(angle).toFloat() * r1, cy + sin(angle).toFloat() * r1,
                cx + cos(angle).toFloat() * r2, cy + sin(angle).toFloat() * r2, paint
            )
        }

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(cx, cy, radius * 0.86f,
            intArrayOf(Color.rgb(17, 68, 98), Color.rgb(5, 23, 42), Color.rgb(3, 12, 24)),
            null, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius * 0.82f, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.5f)
        paint.color = Color.argb(210, primary)
        canvas.drawCircle(cx, cy, radius * 0.82f, paint)

        val pulse = if (active) 1f + 0.035f * sin(phase * PI / 45.0).toFloat() else 1f
        paint.style = Paint.Style.FILL
        paint.color = alpha(primary, if (active) 48 else 24)
        canvas.drawCircle(cx, cy, radius * 0.48f * pulse, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.2f)
        paint.color = Color.argb(180, primary)
        canvas.drawCircle(cx, cy, radius * 0.48f * pulse, paint)

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        paint.textSize = dp(24f)
        paint.color = white
        canvas.drawText("J", cx, cy + dp(8f), paint)
        paint.textSize = dp(9f)
        paint.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        paint.color = primary
        canvas.drawText("JARVIS INTELLIGENCE", cx, cy + radius * 1.62f, paint)
        paint.textSize = dp(10f)
        paint.color = Color.rgb(164, 204, 221)
        canvas.drawText(state.replace('_', ' '), cx, cy + radius * 1.83f, paint)

        val bars = 34
        val barWidth = dp(2.4f)
        val gap = dp(3.2f)
        val total = bars * (barWidth + gap)
        val start = cx - total / 2f
        for (i in 0 until bars) {
            val wave = (sin((i * 0.62f + phase * 0.075f).toDouble()).toFloat() + 1f) / 2f
            val h = dp(3f) + dp(if (active) 15f else 5f) * wave
            paint.color = alpha(primary, if (active) 210 else 105)
            canvas.drawRoundRect(start + i * (barWidth + gap), height - dp(16f) - h,
                start + i * (barWidth + gap) + barWidth, height - dp(16f),
                dp(2f), dp(2f), paint)
        }
    }
}
