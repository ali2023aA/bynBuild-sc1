package com.arabic.scoreboard

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import android.view.animation.DecelerateInterpolator

/** لوحة النتيجة: تصميم أصلي بألوان كل بطولة، يُرسم بأي حجم */
class ScoreView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var match: Match? = null
    private var homeLogo: Bitmap? = null
    private var awayLogo: Bitmap? = null

    private var clockBase = -1
    private var clockAt = 0L
    private var running = false

    private var enter = 0f
    private var goal = 0f

    init { play(600) { enter = it } }

    private fun play(ms: Long, set: (Float) -> Unit) {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ms
            interpolator = DecelerateInterpolator()
            addUpdateListener { set(it.animatedValue as Float); invalidate() }
            start()
        }
    }

    fun setMatch(m: Match, h: Bitmap?, a: Bitmap?) {
        val old = match
        val scored = old != null && old.id == m.id &&
            (m.home.score > old.home.score || m.away.score > old.away.score)
        match = m
        homeLogo = h
        awayLogo = a
        if (scored) play(5000) { goal = if (it >= 1f) 0f else it }
        invalidate()
    }

    /** seconds: وقت المباراة، at: لحظة التقاط هذا الوقت */
    fun syncClock(seconds: Int, at: Long, run: Boolean) {
        clockBase = seconds
        clockAt = at
        running = run
        invalidate()
    }

    private fun now(): Int {
        if (clockBase < 0) return -1
        if (!running) return clockBase
        return clockBase + ((SystemClock.elapsedRealtime() - clockAt) / 1000).toInt()
    }

    private val tick = object : Runnable {
        override fun run() { invalidate(); postDelayed(this, 100) }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); post(tick) }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }

    private fun box(c: Canvas, r: RectF, color: Int, radius: Float) {
        p.color = color
        c.drawRoundRect(r, radius, radius, p)
    }

    private fun text(c: Canvas, s: String, r: RectF, size: Float, color: Int) {
        p.color = color
        p.textSize = size
        p.typeface = Typeface.DEFAULT_BOLD
        p.textAlign = Paint.Align.CENTER
        val w = p.measureText(s)
        if (w > r.width() * 0.94f) p.textSize = size * r.width() * 0.94f / w
        c.drawText(s, r.centerX(), r.centerY() - (p.ascent() + p.descent()) / 2, p)
    }

    private fun logo(c: Canvas, b: Bitmap?, cx: Float, cy: Float, s: Float) {
        if (b != null) c.drawBitmap(b, null, RectF(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2), p)
    }

    override fun onDraw(c: Canvas) {
        val m = match ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        val top = h * 0.32f
        val rad = h * 0.08f
        val mainW = w * 0.83f
        val cream = Color.parseColor("#F4F1E6")
        val dark = Color.parseColor("#0D0D12")

        c.save()
        c.translate(0f, -(1f - enter) * h)

        // الشريط العلوي: اسم البطولة والشوط
        box(c, RectF(0f, 0f, mainW, top + rad), m.league.primary, rad)
        p.color = m.league.accent
        c.drawRect(mainW / 2, 0f, mainW, top, p)
        val accentText = if (Color.luminance(m.league.accent) > 0.4f) dark else Color.WHITE
        text(c, m.league.name, RectF(mainW / 2, 0f, mainW, top), top * 0.62f, accentText)
        text(c, period(m), RectF(0f, 0f, mainW / 2, top), top * 0.62f, Color.WHITE)

        // صف الفريقين (صاحب الأرض على اليمين)
        p.color = cream
        c.drawRect(0f, top, mainW, h, p)
        val cy = (top + h) / 2
        val row = h - top
        logo(c, homeLogo, mainW - row * 0.6f, cy, row * 0.82f)
        logo(c, awayLogo, row * 0.6f, cy, row * 0.82f)
        text(c, m.home.name, RectF(mainW * 0.60f, top, mainW - row * 1.15f, h), row * 0.46f, dark)
        text(c, m.away.name, RectF(row * 1.15f, top, mainW * 0.40f, h), row * 0.46f, dark)
        text(c, "${m.home.score}", RectF(mainW * 0.50f, top, mainW * 0.60f, h), row * 0.82f, dark)
        text(c, "${m.away.score}", RectF(mainW * 0.40f, top, mainW * 0.50f, h), row * 0.82f, dark)
        box(c, RectF(mainW * 0.493f, top + row * 0.2f, mainW * 0.507f, h - row * 0.2f), m.league.primary, rad)

        // مربع الوقت
        val clock = RectF(mainW + w * 0.004f, 0f, w, h)
        box(c, clock, dark, rad)
        val s = now()
        val t = if (s < 0) "--:--" else "%02d:%02d".format(java.util.Locale.US, s / 60, s % 60)
        text(c, t, clock, h * 0.38f, Color.WHITE)
        p.color = m.league.accent
        val frac = if (s < 0) 0f else (s % 60) / 59f
        c.drawRect(clock.left + clock.width() * 0.1f, h * 0.8f,
            clock.left + clock.width() * (0.1f + 0.8f * frac), h * 0.86f, p)

        // حركة الهدف
        if (goal > 0f) {
            val k = minOf(1f, goal * 6f, (1f - goal) * 6f)
            c.save()
            c.clipRect(0f, 0f, mainW, h)
            c.translate((1f - k) * mainW, 0f)
            box(c, RectF(0f, 0f, mainW, h), m.league.primary, rad)
            val pulse = 1f + 0.08f * kotlin.math.sin(goal * 40f)
            text(c, "هـــدف!", RectF(0f, 0f, mainW, h), h * 0.55f * pulse, m.league.accent)
            c.restore()
        }
        c.restore()
    }

    private fun period(m: Match) = when {
        m.state == "pre" -> "قبل المباراة"
        m.state == "post" -> "انتهت المباراة"
        m.detail.contains("HALFTIME") -> "استراحة"
        now() in 0..(45 * 60) || m.detail.contains("FIRST") -> "الشوط الأول"
        now() > 90 * 60 + 600 || m.detail.contains("OVERTIME") -> "الأشواط الإضافية"
        else -> "الشوط الثاني"
    }
}
