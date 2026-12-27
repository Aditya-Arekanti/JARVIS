package dev.jarvis.screencast

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.*

/** MARK 85 inspired JARVIS HUD: luminous core, orbital energy paths and a live voice trace. */
class Mark85HudView(context: Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cyan = Color.rgb(0, 218, 255)
    private val blue = Color.rgb(0, 105, 255)
    private val amber = Color.rgb(255, 170, 48)
    private var phase = 0f
    private var mode = "IDLE"
    private val d = resources.displayMetrics.density
    private fun dp(v: Float) = v * d

    private val ticker = object : Runnable {
        override fun run() { phase += if (mode == "LISTENING") .075f else .027f; invalidate(); postDelayed(this, 33) }
    }
    fun setMode(value: String) { mode = value.uppercase(); invalidate() }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); removeCallbacks(ticker); post(ticker) }
    override fun onDetachedFromWindow() { removeCallbacks(ticker); super.onDetachedFromWindow() }

    private fun glowCircle(c: Canvas, x: Float, y: Float, r: Float, color: Int, alpha: Int) {
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(x, y, r, intArrayOf(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)), Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))), null, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, p); p.shader = null
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        c.drawColor(Color.rgb(2, 12, 25))
        // Deep technical atmosphere and scattered stars.
        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        bg.shader = RadialGradient(w*.63f, h*.48f, w*.78f, intArrayOf(Color.rgb(0,55,94), Color.rgb(2,18,37), Color.rgb(1,8,19)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,w,h,bg); bg.shader = null
        for (i in 0 until 95) {
            val x = ((i*73.7f + 17f) % w); val y = ((i*131.3f + 29f) % h)
            p.color = Color.argb((75 + 80*(.5+.5*sin(phase+i))).toInt().coerceIn(20,155), 105,220,255)
            p.strokeWidth = dp(if (i%9==0) 1.7f else .75f)
            c.drawPoint(x,y,p)
        }
        val cx = w*.64f; val cy = h*.46f
        val r = min(w*.31f, h*.30f)
        glowCircle(c,cx,cy,r*1.85f,blue,75)
        glowCircle(c,cx,cy,r*1.38f,cyan,65)

        // Concentric instrument rings and calibrated ticks.
        p.style = Paint.Style.STROKE
        for (i in 0..5) {
            p.color = Color.argb(if(i%2==0) 110 else 55, 0,190,255)
            p.strokeWidth = dp(if(i==2) 1.5f else .7f)
            c.drawCircle(cx,cy,r*(1.12f+i*.17f),p)
        }
        for (i in 0 until 120) {
            val a = Math.toRadians(i*3.0)
            val inner = r*(1.78f + if(i%10==0) -.10f else 0f)
            val outer = inner + if(i%10==0) dp(10f) else dp(3f)
            p.color = Color.argb(if(i%10==0) 180 else 75,0,205,255)
            p.strokeWidth = dp(if(i%10==0) 1.4f else .65f)
            c.drawLine(cx+cos(a).toFloat()*inner,cy+sin(a).toFloat()*inner,cx+cos(a).toFloat()*outer,cy+sin(a).toFloat()*outer,p)
        }
        // Rotating elliptical energy paths.
        for (i in 0..2) {
            c.save(); c.rotate((phase*22 + i*63f)%360f,cx,cy)
            p.color = if(i==1) Color.argb(225,255,174,65) else Color.argb(205,0,190,255)
            p.strokeWidth = dp(if(i==1) 2.2f else 1.7f)
            p.setShadowLayer(dp(8f),0f,0f,p.color)
            c.drawOval(cx-r*1.72f,cy-r*(.42f+i*.11f),cx+r*1.72f,cy+r*(.42f+i*.11f),p)
            p.clearShadowLayer(); c.restore()
        }
        // Core sphere with layered light and a fine latitude/longitude mesh.
        glowCircle(c,cx,cy,r*1.16f,cyan,190)
        p.style=Paint.Style.FILL
        p.shader=RadialGradient(cx-r*.22f,cy-r*.30f,r*1.35f,intArrayOf(Color.rgb(70,225,255),Color.rgb(0,102,235),Color.rgb(0,28,87),Color.rgb(1,9,31)),floatArrayOf(0f,.25f,.72f,1f),Shader.TileMode.CLAMP)
        c.drawCircle(cx,cy,r,p); p.shader=null
        p.style=Paint.Style.STROKE; p.color=Color.argb(190,80,230,255); p.strokeWidth=dp(1f)
        for (i in -4..4) {
            val yy=cy+i*r*.19f
            val half=sqrt(max(0f,r*r-(yy-cy)*(yy-cy)))
            c.drawOval(cx-half,yy-r*.12f,cx+half,yy+r*.12f,p)
        }
        for (i in 0..11) {
            c.save(); c.rotate(i*15f,cx,cy)
            p.color=Color.argb(100,70,220,255); p.strokeWidth=dp(.8f)
            c.drawOval(cx-r*.34f,cy-r,cx+r*.34f,cy+r,p); c.restore()
        }
        // Central label.
        p.style=Paint.Style.FILL; p.textAlign=Paint.Align.CENTER; p.typeface=Typeface.create("sans-serif-condensed",Typeface.BOLD)
        p.setShadowLayer(dp(14f),0f,0f,cyan); p.color=Color.WHITE; p.textSize=dp(min(34f,w*.095f))
        c.drawText("JARVIS",cx,cy+dp(7f),p); p.clearShadowLayer()
        p.color=cyan; p.textSize=dp(13f); p.letterSpacingHack()
        c.drawText("A I   C O R E",cx,cy+dp(34f),p)
        p.color=Color.rgb(190,240,255); p.textSize=dp(11f)
        c.drawText("MARK 85  •  ONLINE",cx,cy+dp(57f),p)

        // Lower emitter platform.
        p.style=Paint.Style.STROKE; p.color=Color.argb(170,0,205,255); p.strokeWidth=dp(2f)
        for(i in 0..4) c.drawOval(cx-r*(1.55f+i*.11f),cy+r*(1.48f+i*.045f),cx+r*(1.55f+i*.11f),cy+r*(1.73f+i*.045f),p)
        glowCircle(c,cx,cy+r*1.55f,r*.75f,cyan,85)
    }

    private fun Paint.letterSpacingHack() { isSubpixelText = true }
}
