package com.sigmex.game

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View

/**
 * v162 MATCHMAKING: shown on top of the lobby when START is pressed (Free Fire style): a round timer 00:00, "Matchmaking..." and a CANCEL button.
 * While it is on screen the island map is parsed and the match screen is built + uploaded to the GPU in the background (see MainActivity.startMatchLoading).
 */
class MatchmakingView(ctx: Context) : View(ctx) {
    var onCancel: (() -> Unit)? = null
    private var t0 = 0L
    private var running = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cancelRect = RectF()
    private var cancelDown = false

    fun start() {
        t0 = System.currentTimeMillis(); running = true; cancelDown = false
        visibility = VISIBLE; bringToFront(); invalidate()
    }
    fun stop() { running = false; visibility = GONE }
    fun elapsedMs(): Long = if (running) System.currentTimeMillis() - t0 else 0L

    override fun onDraw(c: Canvas) {
        if (!running) return
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val ms = System.currentTimeMillis() - t0
        val sec = (ms / 1000L).toInt()
        // v180: the lobby stays as it was; only the running time and CANCEL at the top centre
        val cx = w * 0.5f; val bh = h * 0.085f; val top = h * 0.14f
        p.style = Paint.Style.FILL; p.typeface = Ui.FONT_BOLD; p.textAlign = Paint.Align.CENTER
        p.color = Color.WHITE; p.textSize = bh * 0.75f
        p.setShadowLayer(4f * d, 0f, d, Color.BLACK)
        c.drawText(String.format(java.util.Locale.US, "%02d:%02d", sec / 60, sec % 60), cx, top + bh * 0.75f, p)
        p.clearShadowLayer()
        val bw = h * 0.28f; val bt = top + bh * 1.1f
        cancelRect.set(cx - bw / 2, bt, cx + bw / 2, bt + bh)
        p.color = if (cancelDown) 0xFFCCCCCC.toInt() else Color.WHITE
        c.drawRoundRect(cancelRect, 3f * d, 3f * d, p)
        p.color = 0xFF222222.toInt(); p.textSize = bh * 0.48f
        c.drawText("CANCEL", cx, cancelRect.centerY() + bh * 0.17f, p)
        p.textAlign = Paint.Align.LEFT
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { cancelDown = cancelRect.contains(e.x, e.y); invalidate() }
            MotionEvent.ACTION_UP -> { val hit = cancelDown && cancelRect.contains(e.x, e.y); cancelDown = false; invalidate(); if (hit) onCancel?.invoke() }
            MotionEvent.ACTION_CANCEL -> { cancelDown = false; invalidate() }
        }
        return true   // the lobby underneath gets no touches while matchmaking
    }
}
