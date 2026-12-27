package dev.jarvis.screencast

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.RuntimeShader
import android.os.Build
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * J.A.R.V.I.S. living field.
 *
 * Art direction: a naturally drifting aurora / ionised nebula suspended in a
 * dark environment. It is intentionally NOT an orb, sphere, bubble, nucleus,
 * wireframe, or collection of circular particles. The silhouette is open,
 * broken and asymmetrical; colour travels through smoke-like ribbons.
 */
class JarvisCoreView(context: Context) : View(context) {
    private val ink = Color.rgb(3, 8, 18)
    private val cyan = Color.rgb(73, 226, 255)
    private val blue = Color.rgb(38, 105, 255)
    private val violet = Color.rgb(133, 74, 255)
    private val magenta = Color.rgb(232, 67, 190)
    private val amber = Color.rgb(255, 174, 91)
    private val pale = Color.rgb(213, 250, 255)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var phase = 0f
    private var state = "IDLE"
    private var statusText = "AWAITING COMMAND"
    private val density = resources.displayMetrics.density

    private val gpuField: RuntimeShader? = if (Build.VERSION.SDK_INT >= 33) RuntimeShader(FIELD_SHADER) else null

    init {
        if (gpuField == null) setLayerType(View.LAYER_TYPE_SOFTWARE, null)
    }

    private val ticker = object : Runnable {
        override fun run() {
            phase = (phase + speed()) % 100000f
            invalidate()
            postDelayed(this, 33L)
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

    private fun speed() = when (state) {
        "LISTENING" -> 1.65f
        "THINKING" -> 2.2f
        "ACTIVE" -> 1.9f
        "ALERT" -> 1.25f
        else -> 0.48f
    }

    private fun dp(v: Float) = v * density
    private fun withAlpha(color: Int, a: Int) =
        Color.argb(a.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(ticker)
        post(ticker)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    private fun ribbon(
        cx: Float, cy: Float, w: Float, h: Float, t: Float,
        index: Int, colorA: Int, colorB: Int, opacity: Int
    ): Path {
        val drift = sin(t * 0.010f + index * 1.71f)
        val drift2 = cos(t * 0.008f + index * 2.13f)
        val direction = if (index % 2 == 0) 1f else -1f
        val x0 = cx - w * (0.62f + 0.06f * drift)
        val x1 = cx - w * (0.22f - 0.12f * drift2)
        val x2 = cx + w * (0.25f + 0.10f * drift)
        val x3 = cx + w * (0.66f - 0.07f * drift2)
        val y0 = cy + h * (0.20f * direction + 0.08f * drift)
        val y1 = cy - h * (0.50f + 0.12f * drift2)
        val y2 = cy + h * (0.48f + 0.10f * drift)
        val y3 = cy - h * (0.12f * direction - 0.08f * drift2)
        val thickness = h * (0.10f + (index % 3) * 0.025f)
        return Path().apply {
            moveTo(x0, y0)
            cubicTo(x1, y1, x2, y2, x3, y3)
            cubicTo(
                x3 - w * 0.08f, y3 + thickness * 1.35f,
                x2 - w * 0.08f, y2 + thickness,
                x1 - w * 0.04f, y1 + thickness * 0.9f
            )
            cubicTo(x0 + w * 0.12f, y0 + thickness * 0.8f, x0 - w * 0.05f, y0 + thickness * 0.28f, x0, y0)
            close()
        }
    }

    private fun drawRibbon(
        canvas: Canvas, cx: Float, cy: Float, w: Float, h: Float, t: Float,
        index: Int, a: Int, b: Int, opacity: Int, blur: Float
    ) {
        val path = ribbon(cx, cy, w, h, t, index, a, b, opacity)
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            cx - w * 0.55f, cy - h * 0.5f,
            cx + w * 0.55f, cy + h * 0.5f,
            intArrayOf(
                withAlpha(a, 0), withAlpha(a, opacity / 2),
                withAlpha(b, opacity), withAlpha(a, opacity / 3),
                withAlpha(b, 0)
            ),
            floatArrayOf(0f, 0.22f, 0.52f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        paint.maskFilter = if (blur > 0f) BlurMaskFilter(dp(blur), BlurMaskFilter.Blur.NORMAL) else null
        canvas.drawPath(path, paint)
        paint.shader = null
        paint.maskFilter = null
    }

    private fun drawTendril(
        canvas: Canvas, cx: Float, cy: Float, reach: Float, t: Float,
        index: Int, color: Int, opacity: Int, stroke: Float
    ) {
        val angle = index * 1.83 + t * (if (index % 2 == 0) 0.006 else -0.005)
        val sway = sin(t * 0.012 + index * 2.2).toFloat()
        val sx = cx + cos(angle).toFloat() * reach * 0.18f
        val sy = cy + sin(angle * 0.8).toFloat() * reach * 0.12f
        val ex = cx + cos(angle + sway * 0.25f).toFloat() * reach
        val ey = cy + sin(angle + sway * 0.25f).toFloat() * reach * 0.52f
        val path = Path().apply {
            moveTo(sx, sy)
            cubicTo(
                cx + cos(angle - 0.8).toFloat() * reach * 0.35f,
                cy + sin(angle + 0.7).toFloat() * reach * 0.34f,
                cx + cos(angle + 0.9).toFloat() * reach * 0.72f,
                cy + sin(angle - 0.6).toFloat() * reach * 0.42f,
                ex, ey
            )
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = dp(stroke)
        paint.color = withAlpha(color, opacity)
        paint.maskFilter = BlurMaskFilter(dp(3.2f), BlurMaskFilter.Blur.NORMAL)
        canvas.drawPath(path, paint)
        paint.maskFilter = null
        paint.strokeWidth = dp(maxOf(0.55f, stroke * 0.28f))
        paint.color = withAlpha(pale, opacity / 2)
        canvas.drawPath(path, paint)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w * 0.5f
        val cy = h * 0.47f
        val t = phase
        val active = state == "LISTENING" || state == "THINKING" || state == "ACTIVE"
        val alert = state == "ALERT"
        val accent = if (alert) amber else magenta
        val energy = if (active) 1f else 0.62f

        // Android 13+: domain-warped volumetric noise rendered on the GPU.
        // The field has no object boundary, shell, or spherical silhouette.
        val shader = gpuField
        if (shader != null) {
            shader.setFloatUniform("resolution", w, h)
            shader.setFloatUniform("time", t * 0.0018f)
            shader.setFloatUniform("energy", if (active) 1.0f else 0.68f)
            shader.setFloatUniform("alertMode", if (alert) 1.0f else 0.0f)
            paint.shader = shader
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
            drawFieldLabels(canvas, w, h, cx, pale, cyan, amber, alert)
            return
        }

        // Older Android fallback: layered smoke ribbons, never a closed orb.
        canvas.drawColor(ink)

        // Very broad, low-contrast colour haze; its edges dissolve into the background.
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f, h * 0.18f, w, h * 0.88f,
            intArrayOf(withAlpha(blue, 22), withAlpha(violet, 15), withAlpha(ink, 0)),
            floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Volumetric smoke layers: overlapping open ribbons, deliberately different in scale.
        val baseW = w * 0.82f
        val baseH = h * 0.52f
        val palette = arrayOf(
            Pair(blue, violet), Pair(violet, magenta), Pair(cyan, blue),
            Pair(violet, cyan), Pair(magenta, violet), Pair(blue, cyan),
            Pair(if (alert) amber else cyan, violet)
        )
        for (i in 0 until 7) {
            val p = palette[i]
            val yShift = sin(t * 0.009f + i * 1.3f) * h * 0.075f
            val xShift = cos(t * 0.007f + i * 1.8f) * w * 0.045f
            drawRibbon(
                canvas, cx + xShift, cy + yShift,
                baseW * (0.78f + (i % 3) * 0.12f),
                baseH * (0.58f + (i % 4) * 0.16f),
                t + i * 37f, i, p.first, p.second,
                ((if (i % 2 == 0) 42f else 27f) * energy).toInt(), 13f + (i % 3) * 4f
            )
        }

        // Narrow translucent currents add depth without making a closed silhouette.
        for (i in 0 until 11) {
            val p = palette[i % palette.size]
            drawRibbon(
                canvas,
                cx + sin(t * 0.006f + i) * w * 0.11f,
                cy + cos(t * 0.008f + i * 1.7f) * h * 0.15f,
                baseW * (0.34f + (i % 4) * 0.10f),
                baseH * (0.17f + (i % 3) * 0.08f),
                t * 1.2f + i * 53f, i + 9, p.second, p.first,
                if (active) 48 else 27, 5f + (i % 3) * 2f
            )
        }

        // Fine filaments peel away from the cloud and fade into darkness.
        for (i in 0 until 13) {
            val color = when (i % 4) { 0 -> cyan; 1 -> violet; 2 -> magenta; else -> blue }
            drawTendril(
                canvas, cx, cy, minOf(w, h) * (0.25f + (i % 4) * 0.075f),
                t, i, color, if (active) 92 else 52, if (i % 3 == 0) 1.35f else 0.8f
            )
        }

        // A few drifting motes, scattered through the field rather than orbiting it.
        for (i in 0 until 22) {
            val seed = i * 17.37
            val x = cx + (sin(seed + t * 0.004 + i) * w * (0.18 + (i % 4) * 0.055)).toFloat()
            val y = cy + (cos(seed * 0.71 + t * 0.006) * h * (0.12 + (i % 3) * 0.07)).toFloat()
            paint.style = Paint.Style.FILL
            paint.color = withAlpha(if (i % 5 == 0) magenta else cyan, if (active) 115 else 58)
            paint.maskFilter = BlurMaskFilter(dp(if (i % 4 == 0) 3.5f else 1.8f), BlurMaskFilter.Blur.NORMAL)
            canvas.drawCircle(x, y, dp(if (i % 4 == 0) 1.6f else 0.75f), paint)
            paint.maskFilter = null
        }

        drawFieldLabels(canvas, w, h, cx, pale, cyan, amber, alert)
    }

    private fun drawFieldLabels(canvas: Canvas, w: Float, h: Float, cx: Float,
        pale: Int, cyan: Int, amber: Int, alert: Boolean) {
        paint.shader = null
        paint.maskFilter = null
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        paint.textSize = dp(9f)
        paint.color = withAlpha(cyan, 175)
        canvas.drawText("J.A.R.V.I.S.  /  INTELLIGENCE FIELD", dp(14f), dp(17f), paint)
        paint.textAlign = Paint.Align.RIGHT
        paint.color = withAlpha(if (alert) amber else pale, 155)
        canvas.drawText(state.replace('_', ' '), w - dp(14f), dp(17f), paint)
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = dp(8f)
        paint.color = withAlpha(pale, 165)
        canvas.drawText(statusText, cx, h - dp(7f), paint)
    }

    companion object {
        private const val FIELD_SHADER = """
            uniform float2 resolution;
            uniform float time;
            uniform float energy;
            uniform float alertMode;

            float hash21(float2 p) {
                p = fract(p * float2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }
            float noise2(float2 p) {
                float2 i = floor(p);
                float2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + float2(1.0, 0.0));
                float c = hash21(i + float2(0.0, 1.0));
                float d = hash21(i + float2(1.0, 1.0));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }
            float fbm(float2 p) {
                float value = 0.0;
                float amplitude = 0.5;
                float total = 0.0;
                for (int i = 0; i < 5; i++) {
                    value += noise2(p) * amplitude;
                    total += amplitude;
                    p = float2(p.x * 1.83 - p.y * 0.31, p.x * 0.31 + p.y * 1.83);
                    amplitude *= 0.52;
                }
                return value / total;
            }
            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / resolution - 0.5;
                uv.x *= resolution.x / resolution.y;
                float2 p = uv * float2(3.15, 2.45);
                p.x += p.y * 0.28;
                float drift = time * (0.12 + energy * 0.10);
                float2 warp = float2(
                    fbm(p * 0.72 + float2(drift, -drift * 0.63)),
                    fbm(p * 0.72 + float2(8.4 - drift * 0.48, 3.7 + drift))
                );
                float2 flow = p + (warp - 0.5) * 2.25;
                flow += float2(drift * 0.72, -drift * 0.34);
                float cloud = fbm(flow * 1.18);
                float body = smoothstep(0.34, 0.73, cloud);
                float softVolume = smoothstep(0.22, 0.82, fbm(flow * 0.58 + warp * 1.4));
                float wisps = pow(1.0 - abs(fbm(flow * 2.65 + warp * 2.0) - 0.5) * 2.0, 5.0);
                float hueNoise = fbm(flow * 0.46 + float2(2.1, -1.8));
                float3 deepBlue = float3(0.018, 0.075, 0.28);
                float3 electricBlue = float3(0.035, 0.28, 0.82);
                float3 cyanTone = float3(0.12, 0.78, 0.96);
                float3 violetTone = float3(0.34, 0.16, 0.78);
                float3 magentaTone = float3(0.70, 0.12, 0.48);
                float3 amberTone = float3(0.95, 0.38, 0.12);
                float3 chroma = mix(electricBlue, violetTone, smoothstep(0.28, 0.78, hueNoise));
                chroma = mix(chroma, cyanTone, smoothstep(0.53, 0.88, fbm(flow * 0.82 + 4.0)) * 0.72);
                chroma = mix(chroma, magentaTone, smoothstep(0.57, 0.86, fbm(flow * 0.62 - 3.0)) * 0.48);
                chroma = mix(chroma, amberTone, alertMode * 0.68);
                float density = body * (0.48 + softVolume * 0.52) * (0.72 + energy * 0.28);
                float3 background = float3(0.006, 0.012, 0.029);
                float3 colour = mix(background, deepBlue, density * 0.52);
                colour = mix(colour, chroma, density * 0.72);
                colour += cyanTone * wisps * body * (0.045 + energy * 0.055);
                colour += violetTone * softVolume * body * 0.055;
                float atmosphere = 1.0 - smoothstep(0.12, 1.05, abs(uv.y) + abs(uv.x) * 0.16);
                colour *= 0.78 + atmosphere * 0.22;
                return half4(half3(colour), 1.0);
            }
        """
    }
}
