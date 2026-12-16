package ro.blematrix.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import kotlin.random.Random

/** Ploaie de cod binar 0/1, verde și albastru, cu dâră care se estompează. */
class MatrixRainView(ctx: Context) : View(ctx) {
    private val glyph = 15f * resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        textSize = glyph
    }
    private val fade = Paint().apply { color = Color.argb(34, 0, 0, 0) }
    private var bmp: Bitmap? = null
    private var buf: Canvas? = null
    private var drops = FloatArray(0)
    private var speeds = FloatArray(0)
    private var blue = BooleanArray(0)

    /** 1 = normal, mai mare = mai rapid (scanare). */
    var intensity = 1f
    /** Culoarea dominantă: 0 = mix, 1 = verde, 2 = albastru. */
    var tint = 0

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        bmp?.recycle()
        bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            buf = Canvas(it); it.eraseColor(Color.BLACK)
        }
        val cols = (w / glyph).toInt() + 1
        drops = FloatArray(cols) { -Random.nextFloat() * (h / glyph) }
        speeds = FloatArray(cols) { 0.25f + Random.nextFloat() * 0.6f }
        blue = BooleanArray(cols) { Random.nextFloat() < 0.35f }
    }

    override fun onDraw(canvas: Canvas) {
        val c = buf ?: return
        val b = bmp ?: return
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fade)
        for (i in drops.indices) {
            val y = drops[i] * glyph
            if (y > 0) {
                val isBlue = when (tint) { 1 -> false; 2 -> true; else -> blue[i] }
                // corpul coloanei
                paint.color = if (isBlue) 0xFF0090FF.toInt() else 0xFF00D455.toInt()
                c.drawText(if (Random.nextBoolean()) "1" else "0", i * glyph + glyph / 2, y - glyph, paint)
                // capul luminos
                paint.color = if (isBlue) 0xFFC8F0FF.toInt() else 0xFFD0FFE0.toInt()
                c.drawText(if (Random.nextBoolean()) "1" else "0", i * glyph + glyph / 2, y, paint)
            }
            drops[i] += speeds[i] * intensity
            if (y > height && Random.nextFloat() > 0.97f) {
                drops[i] = 0f
                speeds[i] = 0.25f + Random.nextFloat() * 0.6f
                blue[i] = Random.nextFloat() < 0.35f
            }
        }
        canvas.drawBitmap(b, 0f, 0f, null)
        postInvalidateOnAnimation()
    }
}
