package com.sigmex.game

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * START screen (v187: shown at EVERY start, after the intro animation + the loading screen; a tap opens the welcome flow for a new player or the lobby for a player with an ID):
 * the supplied key-art fills the screen edge to edge (all 4 corners), the game logo sits top-right, the version top-left and a
 * pulsing "TAP TO BEGIN" at the bottom centre. A tap plays a short zoom + fade and hands over to the WelcomeView (nickname -> ID card -> experience).
 * Art: assets/ui/start_screen.jpg
 */
class StartScreenView(ctx: Context) : View(ctx) {
    /** the tap: the WelcomeView is created UNDER this view at that moment, this view then fades away by itself */
    var onBegin: (() -> Unit)? = null
    /** the fade-out is over: the view can be removed */
    var onGone: (() -> Unit)? = null
    var onSound: ((String) -> Unit)? = null

    private val art: Bitmap? = try { ctx.assets.open("ui/start_screen.jpg").use { BitmapFactory.decodeStream(it) } } catch (e: Throwable) { null }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val version: String = try { "v" + ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (e: Throwable) { "" }

    private val t0 = System.nanoTime()
    private var tapAt = 0L            // ms since t0 when the tap happened (0 = not tapped yet)
    private var gone = false
    private val exitMs = 650f

    private fun nowMs() = (System.nanoTime() - t0) / 1_000_000L

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val s = h / 360f                                  // 1 design unit (the layout is designed on a 640 x 360 screen)
        val tm = nowMs()

        // exit animation: slow zoom-in + fade (the WelcomeView is already running underneath)
        val ex = if (tapAt > 0L) ((tm - tapAt) / exitMs).coerceIn(0f, 1f) else 0f
        val exE = ex * ex * (3f - 2f * ex)

        if (tapAt == 0L) c.drawColor(Color.BLACK)         // after the tap nothing is painted black: the WelcomeView underneath shines through while the picture fades
        val a = art
        if (a != null) {
            // FIT: the picture covers the screen edge to edge. The wider the screen, the more it is cropped AND stretched by the SAME
            // amount (geometric mean), so on a 20:9 phone the picture is only cropped ~10 % and stretched ~12 % (nothing important is cut, nothing looks squashed).
            val ia = a.width.toFloat() / a.height
            val sa = w / h
            val ea = sqrt(ia * sa)
            val srcW: Float; val srcH: Float
            if (ea >= ia) { srcW = a.width.toFloat(); srcH = a.width / ea } else { srcH = a.height.toFloat(); srcW = a.height * ea }
            // slow breathing zoom (only zooms INTO the picture, so the corners are never exposed)
            val breathe = 1.0f + 0.018f * (0.5f - 0.5f * kotlin.math.cos(tm / 3200.0)).toFloat() + 0.10f * exE
            val vw = srcW / breathe; val vh = srcH / breathe
            val sl = (a.width - vw) / 2f; val st = (a.height - vh) / 2f
            paint.alpha = ((1f - exE) * 255).toInt()
            c.drawBitmap(a, Rect(sl.toInt(), st.toInt(), (sl + vw).toInt().coerceAtMost(a.width), (st + vh).toInt().coerceAtMost(a.height)), RectF(0f, 0f, w, h), paint)
            paint.alpha = 255
        }
        val uiA = (1f - ex * 1.6f).coerceIn(0f, 1f)        // texts leave faster than the picture

        // bottom + top shade so the texts always read
        paint.shader = LinearGradient(0f, h * 0.70f, 0f, h, 0x00000000, Color.argb((150 * uiA).toInt(), 0, 0, 0), Shader.TileMode.CLAMP)
        c.drawRect(0f, h * 0.70f, w, h, paint)
        paint.shader = LinearGradient(0f, 0f, 0f, h * 0.20f, Color.argb((110 * uiA).toInt(), 0, 0, 0), 0x00000000, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h * 0.20f, paint)
        paint.shader = null

        if (uiA > 0f) {
            val ins = 14f * s
            // version, top-left
            paint.typeface = Ui.FONT_MED; paint.textSize = 8.5f * s; paint.textAlign = Paint.Align.LEFT; paint.letterSpacing = 0.06f
            paint.color = Color.argb((200 * uiA).toInt(), 255, 255, 255)
            paint.setShadowLayer(3f * s, 0f, 1f * s, Color.argb((200 * uiA).toInt(), 0, 0, 0))
            c.drawText(version, ins, ins + 8.5f * s, paint)
            paint.clearShadowLayer(); paint.letterSpacing = 0f

            // game logo, top-right
            drawLogo(c, w - ins, ins + 20f * s, s, uiA)

            // TAP TO BEGIN: pulsing, bottom centre, thin lines either side
            val pulse = 0.45f + 0.55f * (0.5f + 0.5f * kotlin.math.sin(tm / 330.0)).toFloat()
            val ts = 15f * s
            val label = "TAP TO BEGIN"
            val base = h * 0.915f
            val tw = Glow.measure(label, ts, 0.22f)
            val fill = Color.argb((255 * pulse * uiA).toInt(), 255, 255, 255)
            Glow.text(c, label, w / 2f, base, ts, fill, s, Paint.Align.CENTER, skew = 0f, outline = Color.argb((190 * uiA).toInt(), 0, 0, 0), ow = 0.9f, spacing = 0.22f)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.2f * s; paint.color = Color.argb((190 * pulse * uiA).toInt(), 253, 185, 19)
            val ly = base - ts * 0.34f
            c.drawLine(w / 2f - tw / 2f - 46f * s, ly, w / 2f - tw / 2f - 12f * s, ly, paint)
            c.drawLine(w / 2f + tw / 2f + 12f * s, ly, w / 2f + tw / 2f + 46f * s, ly, paint)
            paint.style = Paint.Style.FILL
        }

        if (tapAt > 0L && ex >= 1f) {
            if (!gone) { gone = true; visibility = GONE; onGone?.invoke() }
            return
        }
        postInvalidateOnAnimation()
    }

    /** "BIJNOR" gold + "BATTLE ROYAL & SURVIVAL" under it, right aligned at x, first baseline at y */
    private fun drawLogo(c: Canvas, x: Float, y: Float, s: Float, a: Float) {
        val a255 = (255 * a).toInt()
        Glow.text(c, "BIJNOR", x, y, 24f * s, Color.argb(a255, 255, 214, 82), s, Paint.Align.RIGHT, skew = -0.18f, outline = Color.argb((235 * a).toInt(), 40, 22, 0), ow = 2.6f, spacing = 0.10f)
        Glow.text(c, "BATTLE ROYAL & SURVIVAL", x, y + 12f * s, 8.5f * s, Color.argb(a255, 255, 255, 255), s, Paint.Align.RIGHT, skew = -0.12f, outline = Color.argb((220 * a).toInt(), 5, 10, 36), ow = 1.8f, spacing = 0.16f)
        // gold underline accent
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(x - 150f * s, 0f, x, 0f, 0x00FDB913, Color.argb(a255, 253, 185, 19), Shader.TileMode.CLAMP)
        c.drawRect(x - 150f * s, y + 17f * s, x, y + 19f * s, paint)
        paint.shader = null
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP && tapAt == 0L) {
            tapAt = max(1L, nowMs())
            onSound?.invoke("tap")
            onBegin?.invoke()
            invalidate()
        }
        return true
    }

    fun release() { /* the bitmap is small enough to be collected with the view */ }
}
