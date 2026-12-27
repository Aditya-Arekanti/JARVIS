package dev.jarvis.screencast

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Organic JARVIS energy field.
 *
 * Deliberately avoids a circular orb, rings, or a spherical outline. The
 * intelligence field is an asymmetric, continuously deforming plasma mass
 * with independent filaments, colour currents and state-reactive motion.
 */
class JarvisCoreView(context: Context) : View(context) {
    private val cyan = Color.rgb(70, 232, 255)
    private val blue = Color.rgb(30, 115, 255)
    private val violet = Color.rgb(164, 74, 255)
    private val magenta = Color.rgb(255, 62, 191)
    private val amber = Color.rgb(255, 174, 86)
    private val white = Color.rgb(235, 250, 255)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = 0f
    private var state = "IDLE"
    private var statusText = "AWAITING COMMAND"
    private val density = resources.displayMetrics.density
    private val ticker = object : Runnable {
        override fun run() {
            phase = (phase + speed()) % 10000f
            invalidate()
            postDelayed(this, 32L)
        }
    }

    fun setState(value: String) {
        if (state != value) { state = value; invalidate() }
    }

    fun setStatusText(value: String) {
        val safe = value.replace('\n', ' ').take(56)
        if (safe.isNotBlank() && statusText != safe) {
            statusText = safe.uppercase()
            invalidate()
        }
    }

    private fun speed(): Float = when (state) {
        "LISTENING" -> 2.0f
        "THINKING" -> 2.8f
        "ACTIVE" -> 2.4f
        "ALERT" -> 1.5f
        else -> 0.8f
    }

    private fun dp(value: Float) = value * density
    private fun alpha(color: Int, amount: Int) =
        Color.argb(amount.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(ticker)
        post(ticker)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    private fun organicPath(cx: Float, cy: Float, rx: Float, ry: Float, t: Float, offset: Float = 0f): Path {
        val points = 96
        val coords = ArrayList<Pair<Float, Float>>(points)
        for (i in 0 until points) {
            val a = 2.0 * PI * i / points
            val wave = 1.0 +
                0.105 * sin(3.0 * a + t * 0.030 + offset) +
                0.070 * cos(5.0 * a - t * 0.023 + offset * 1.7) +
                0.045 * sin(2.0 * a + t * 0.017) +
                0.025 * cos(7.0 * a + t * 0.013)
            val x = cx + (cos(a) * rx * wave).toFloat()
            val y = cy + (sin(a) * ry * wave * (1.0 + 0.06 * sin(a * 2.0 + t * 0.02))).toFloat()
            coords.add(Pair(x, y))
        }
        val path = Path()
        for (i in coords.indices) {
            val p = coords[i]
            val next = coords[(i + 1) % coords.size]
            val midX = (p.first + next.first) / 2f
            val midY = (p.second + next.second) / 2f
            if (i == 0) path.moveTo(midX, midY)
            path.quadTo(p.first, p.second, midX, midY)
        }
        path.close()
        return path
    }

    private fun drawFilament(canvas: Canvas, cx: Float, cy: Float, reach: Float, angle: Double, t: Float, color: Int, width: Float, alphaValue: Int) {
        val startX = cx + cos(angle).toFloat() * dp(13f)
        val startY = cy + sin(angle).toFloat() * dp(10f)
        val bend = sin(t * 0.025 + angle * 3.0).toFloat()
        val endX = cx + cos(angle + bend * 0.22).toFloat() * reach
        val endY = cy + sin(angle + bend * 0.22).toFloat() * reach * 0.78f
        val path = Path().apply {
            moveTo(startX, startY)
            cubicTo(
                cx + cos(angle - 0.5).toFloat() * reach * 0.38f,
                cy + sin(angle + 0.8).toFloat() * reach * 0.34f,
                cx + cos(angle + 0.7).toFloat() * reach * 0.72f + bend * dp(9f),
                cy + sin(angle - 0.4).toFloat() * reach * 0.66f,
                endX, endY
            )
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = width
        paint.color = alpha(color, alphaValue)
        canvas.drawPath(path, paint)
        paint.strokeWidth = maxOf(dp(0.7f), width * 0.24f)
        paint.color = alpha(white, alphaValue / 2)
        canvas.drawPath(path, paint)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0 || height == 0) return

        val cx = width * 0.5f
        val cy = height * 0.405f
        val scale = minOf(width * 0.34f, height * 0.36f).coerceAtLeast(dp(62f))
        val active = state == "LISTENING" || state == "THINKING" || state == "ACTIVE"
        val alert = state == "ALERT"
        val t = phase
        val pulse = 1f + (if (active) 0.075f else 0.025f) * sin(t * 0.035).toFloat()
        val warm = if (alert) amber else magenta

        // Soft atmospheric colour, deliberately broad and asymmetrical.
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx - scale * 0.12f, cy + scale * 0.04f, scale * 2.15f,
            intArrayOf(alpha(blue, 52), alpha(violet, 25), Color.TRANSPARENT),
            floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        // Floating colour currents behind the main field.
        val outer = organicPath(cx, cy, scale * 1.18f, scale * 0.79f, t * 0.8f, 0.6f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2.2f)
        paint.color = alpha(blue, 105)
        canvas.drawPath(outer, paint)

        // Layered, non-uniform plasma body.
        val body = organicPath(cx, cy, scale * 0.91f * pulse, scale * 0.66f * pulse, t)
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx - scale * 0.19f, cy - scale * 0.12f, scale * 1.08f,
            intArrayOf(
                alpha(white, 245),
                alpha(cyan, 238),
                alpha(violet, 220),
                alpha(magenta, 185),
                alpha(blue, 110),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.16f, 0.39f, 0.62f, 0.84f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(body, paint)
        paint.shader = null

        // Internal moving plasma folds: overlapping translucent lobes.
        for (i in 0 until 5) {
            val a = t * 0.012 + i * (2.0 * PI / 5.0)
            val lx = cx + cos(a).toFloat() * scale * 0.25f
            val ly = cy + sin(a * 1.3).toFloat() * scale * 0.17f
            val r = scale * (0.40f + 0.06f * sin(t * 0.025 + i).toFloat())
            val color = when (i % 3) { 0 -> cyan; 1 -> magenta; else -> violet }
            paint.shader = RadialGradient(
                lx, ly, r,
                intArrayOf(alpha(color, 105), alpha(color, 28), Color.TRANSPARENT),
                floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawCircle(lx, ly, r, paint)
        }
        paint.shader = null

        // Long, curved energy filaments break the silhouette and create flow.
        val filamentColors = intArrayOf(cyan, violet, magenta, blue, warm, cyan, violet, magenta, blue)
        for (i in 0 until filamentColors.size) {
            val angle = (i * 40.0 + t * (if (i % 2 == 0) 0.16 else -0.11)) * PI / 180.0
            val reach = scale * (0.72f + 0.22f * ((i % 3) / 2f))
            drawFilament(canvas, cx, cy, reach, angle, t, filamentColors[i], dp(if (i % 3 == 0) 2.3f else 1.35f), if (active) 210 else 125)
        }

        // Drifting sparks, not arranged on an orbit.
        for (i in 0 until 28) {
            val seed = i * 12.9898
            val a = seed + t * (0.004 + (i % 4) * 0.001)
            val drift = 0.72 + 0.35 * sin(t * 0.018 + i * 1.7)
            val x = cx + (cos(a) * scale * drift).toFloat()
            val y = cy + (sin(a * 1.17) * scale * 0.66 * drift).toFloat()
            val radius = dp(0.8f + (i % 3) * 0.45f)
            paint.style = Paint.Style.FILL
            paint.color = alpha(if (i % 2 == 0) cyan else magenta, if (active) 210 else 125)
            canvas.drawCircle(x, y, radius, paint)
        }

        // Small identity mark sits in the plasma, not inside a spherical shell.
        paint.style = Paint.Style.FILL
        paint.color = alpha(Color.rgb(5, 18, 36), 175)
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        paint.textSize = dp(27f)
        canvas.drawText("J", cx, cy + dp(9f), paint)

        val stateColor = if (alert) amber else cyan
        paint.textSize = dp(10f)
        paint.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        paint.color = stateColor
        canvas.drawText("J.A.R.V.I.S.", cx, cy + scale * 1.04f, paint)
        paint.textSize = dp(8f)
        paint.color = alpha(white, 190)
        canvas.drawText(state.replace('_', ' '), cx, cy + scale * 1.22f, paint)

        // Minimal edge telemetry; no HUD rings or circular frame.
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = dp(8f)
        paint.color = alpha(cyan, 180)
        canvas.drawText("NEURAL FIELD", dp(17f), dp(18f), paint)
        paint.textAlign = Paint.Align.RIGHT
        paint.color = alpha(if (alert) amber else magenta, 205)
        canvas.drawText(if (active) "PROCESSING" else if (alert) "ATTENTION" else "STANDBY", width - dp(17f), dp(18f), paint)

        // Low-profile live signal waveform.
        val bars = 48
        val barWidth = dp(1.8f)
        val gap = dp(2.1f)
        val total = bars * (barWidth + gap)
        val start = cx - total / 2f
        for (i in 0 until bars) {
            val wave = (sin(i * 0.39 + t * 0.045) + 1.0) / 2.0
            val heightPx = dp(2f) + dp(if (active) 10f else 3f) * wave.toFloat()
            paint.color = alpha(if (i % 4 == 0) magenta else cyan, if (active) 210 else 105)
            canvas.drawRoundRect(
                start + i * (barWidth + gap), height - dp(18f) - heightPx,
                start + i * (barWidth + gap) + barWidth, height - dp(18f),
                dp(1.2f), dp(1.2f), paint
            )
        }
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = dp(7f)
        paint.color = alpha(Color.rgb(150, 193, 211), 220)
        canvas.drawText(statusText, cx, height - dp(3f), paint)
    }
}
