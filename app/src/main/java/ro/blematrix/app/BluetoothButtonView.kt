package ro.blematrix.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** Butonul mare cu logo-ul Bluetooth, inele neon și unde de scanare. */
class BluetoothButtonView(ctx: Context) : View(ctx) {
    enum class Mode { IDLE, SCANNING, CONNECTING, CONNECTED }

    var mode = Mode.IDLE
        set(v) { field = v; invalidate() }

    private var t = 0f
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 6000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
    }
    private val d = resources.displayMetrics.density
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ripple = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val arcs = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val disk = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sweep = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pillEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x88FFFFFF.toInt() }
    private val rune = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND; color = 0xFFFFFFFF.toInt()
    }
    private val runeGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()
    private val rect = RectF()

    init { isClickable = true; isFocusable = true; contentDescription = "Buton Bluetooth" }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    private fun a(c: Int, alpha: Int) = (c and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f
        if (r <= 0) return
        val green = 0xFF00FF66.toInt()
        val blue = 0xFF00B4FF.toInt()
        val col = when (mode) { Mode.IDLE -> green; Mode.SCANNING, Mode.CONNECTING -> blue; Mode.CONNECTED -> green }
        val busy = mode == Mode.SCANNING || mode == Mode.CONNECTING
        val pulse = ((sin(t * 2 * PI * (if (busy) 6 else 3)) + 1) / 2).toFloat()

        // halo neon
        halo.shader = RadialGradient(cx, cy, r, intArrayOf(a(col, 150), a(col, 45), 0), floatArrayOf(0.42f, 0.72f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r * (0.9f + 0.1f * pulse), halo)

        // unde de scanare
        if (busy) {
            ripple.strokeWidth = 2.2f * d
            for (k in 0 until 3) {
                val p = (t * 5 + k / 3f) % 1f
                ripple.color = a(col, (220 * (1 - p)).toInt())
                c.drawCircle(cx, cy, r * 0.6f + r * 0.4f * p, ripple)
            }
        }

        // inel rotativ verde-albastru
        c.save()
        c.rotate(t * 360f * (if (busy) 4 else 1), cx, cy)
        ring.strokeWidth = 4f * d
        ring.shader = SweepGradient(cx, cy, intArrayOf(green, blue, a(blue, 0), green), floatArrayOf(0f, 0.45f, 0.75f, 1f))
        c.drawCircle(cx, cy, r * 0.66f, ring)
        arcs.strokeWidth = 2f * d
        arcs.color = a(if (col == green) blue else green, 200)
        rect.set(cx - r * 0.76f, cy - r * 0.76f, cx + r * 0.76f, cy + r * 0.76f)
        for (k in 0 until 4) c.drawArc(rect, k * 90f + 10f, 40f, false, arcs)
        c.restore()

        // disc interior
        disk.shader = RadialGradient(cx, cy - r * 0.15f, r * 0.62f, intArrayOf(0xFF0B2238.toInt(), 0xFF000000.toInt()), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r * 0.6f, disk)

        // radar la scanare
        if (busy) {
            c.save()
            c.rotate(t * 360f * 6, cx, cy)
            sweep.shader = SweepGradient(cx, cy, intArrayOf(0, 0, a(col, 150)), floatArrayOf(0f, 0.75f, 1f))
            c.drawCircle(cx, cy, r * 0.6f, sweep)
            c.restore()
        }

        // logo Bluetooth: forma ovală albastră cu runa albă
        val pw = r * 0.5f
        val ph = r * 0.74f
        rect.set(cx - pw / 2, cy - ph / 2, cx + pw / 2, cy + ph / 2)
        pill.shader = LinearGradient(0f, rect.top, 0f, rect.bottom, 0xFF2E9BFF.toInt(), 0xFF0057D8.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, pw / 2, pw / 2, pill)
        pillEdge.strokeWidth = 1.2f * d
        c.drawRoundRect(rect, pw / 2, pw / 2, pillEdge)

        val l = rect.left; val tp = rect.top; val w = rect.width(); val h = rect.height()
        val mid = l + w / 2
        val left = l + w * 0.24f
        val right = l + w * 0.74f
        path.reset()
        path.moveTo(left, tp + h * 0.33f)
        path.lineTo(right, tp + h * 0.66f)
        path.lineTo(mid, tp + h * 0.85f)
        path.lineTo(mid, tp + h * 0.15f)
        path.lineTo(right, tp + h * 0.34f)
        path.lineTo(left, tp + h * 0.67f)
        runeGlow.strokeWidth = r * 0.12f
        runeGlow.color = a(if (mode == Mode.CONNECTED) green else 0xFF9FD8FF.toInt(), (70 + 80 * pulse).toInt())
        c.drawPath(path, runeGlow)
        rune.strokeWidth = r * 0.055f
        c.drawPath(path, rune)
    }
}
