package com.arabic.scoreboard

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.*
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.*
import android.widget.Toast
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors

class OverlayService : Service() {
    companion object {
        var selected: Match? = null
        var instance: OverlayService? = null
    }

    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val ocr by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private lateinit var wm: WindowManager
    private var view: ScoreView? = null
    private lateinit var lp: WindowManager.LayoutParams
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var screenW = 0
    private var screenH = 0

    private var detected: Rect? = null
    private var synced = false
    private var missed = 0
    private var lastAutoSearch = 0L
    private val history = ArrayList<Pair<Long, Match>>()

    private val prefs by lazy { getSharedPreferences("s", Context.MODE_PRIVATE) }

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || projection != null) return START_NOT_STICKY
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("s", "سكوربورد", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "s").setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("السكوربورد العربي يعمل").build()
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(1, n)

        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        instance = this
        wm = getSystemService(WindowManager::class.java)
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(dm)
        screenW = dm.widthPixels
        screenH = dm.heightPixels

        lp = WindowManager.LayoutParams(
            1, 1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.LEFT
        if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        view = ScoreView(this)
        place()
        wm.addView(view, lp)

        @Suppress("DEPRECATION")
        val data = intent.getParcelableExtra<Intent>("data")!!
        projection = getSystemService(MediaProjectionManager::class.java)
            .getMediaProjection(intent.getIntExtra("code", 0), data)
        projection!!.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopSelf() }
        }, ui)
        reader = ImageReader.newInstance(screenW, screenH, PixelFormat.RGBA_8888, 2)
        display = projection!!.createVirtualDisplay("ocr", screenW, screenH, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, null)

        ui.postDelayed(scan, 1500)
        ui.post(poll)
        return START_NOT_STICKY
    }

    /** مكان اللوحة = المكان المكتشف أو أعلى اليسار، مع تعديلات المستخدم */
    fun place() {
        val v = view ?: return
        val r = detected
        val scale = prefs.getInt("size", 100) / 100f
        val baseW = r?.width()?.toFloat() ?: (screenW * 0.42f)
        val w = maxOf(baseW, screenW * 0.34f)
        val h = maxOf(r?.height()?.toFloat() ?: 0f, w * 0.13f)
        lp.width = (w * scale).toInt()
        lp.height = (h * scale).toInt()
        val x = r?.let { it.exactCenterX() - lp.width / 2f } ?: (screenW * 0.04f)
        val y = r?.let { it.exactCenterY() - lp.height / 2f } ?: (screenH * 0.05f)
        lp.x = x.toInt() + prefs.getInt("dx", 0)
        lp.y = y.toInt() + prefs.getInt("dy", 0)
        if (v.isAttachedToWindow) wm.updateViewLayout(v, lp)
    }

    private val scan = object : Runnable {
        override fun run() {
            val v = view ?: return
            // في وضع "تطبيق واحد" لا تظهر لوحتنا في الالتقاط فلا حاجة لإخفائها
            val single = prefs.getBoolean("single", false)
            if (!single) v.visibility = View.INVISIBLE
            drain()
            ui.postDelayed({ read() }, 350)
            val next = if (single) 4000L else if (synced) 60000L else 8000L
            ui.postDelayed(this, next)
        }
    }

    private fun drain() { reader?.acquireLatestImage()?.close() }

    private fun read() {
        val image = reader?.acquireLatestImage()
        if (image == null) { view?.visibility = View.VISIBLE; return }
        val at = SystemClock.elapsedRealtime()
        val plane = image.planes[0]
        val full = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, image.height, Bitmap.Config.ARGB_8888)
        full.copyPixelsFromBuffer(plane.buffer)
        image.close()
        view?.visibility = View.VISIBLE
        val top = Bitmap.createBitmap(full, 0, 0, screenW, screenH / 4)
        ocr.process(InputImage.fromBitmap(top, 0)).addOnSuccessListener { text ->
            if (view == null) return@addOnSuccessListener
            val f = Detector.find(text, screenW, screenH)
            if (f == null) {
                if (++missed >= 3) synced = false
            } else {
                missed = 0
                synced = true
                // +500ms تعويض متوسط لأن الثانية المقروءة قد تكون في منتصفها
                view?.syncClock(f.seconds, at - 500, true)
                if (f.box != null && moved(f.box)) { detected = f.box; place() }
                autoSelect(f.words)
            }
        }
    }

    private fun moved(r: Rect): Boolean {
        val old = detected ?: return true
        return kotlin.math.abs(r.centerX() - old.centerX()) > 25 ||
            kotlin.math.abs(r.centerY() - old.centerY()) > 15 ||
            kotlin.math.abs(r.width() - old.width()) > 60
    }

    /** يتعرف على المباراة من اختصارَي الفريقين المكتوبين في سكوربورد القناة */
    private fun autoSelect(words: Set<String>) {
        fun fits(m: Match) = m.home.abbr.uppercase() in words && m.away.abbr.uppercase() in words
        if (words.size < 2 || selected?.let(::fits) == true) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastAutoSearch < 60000) return
        lastAutoSearch = now
        io.execute {
            for (l in LEAGUES) {
                val found = try { Api.matches(l).firstOrNull { fits(it) && it.state == "in" } }
                catch (e: Exception) { null }
                if (found != null) {
                    ui.post {
                        selected = found
                        history.clear()
                        Toast.makeText(this, "تم التعرف: ${found.title}", Toast.LENGTH_LONG).show()
                        refresh()
                    }
                    break
                }
            }
        }
    }

    private val poll = object : Runnable {
        override fun run() {
            refresh()
            ui.postDelayed(this, 10000)
        }
    }

    private fun refresh() {
        val want = selected ?: return
        io.execute {
            try {
                val m = Api.matches(want.league).firstOrNull { it.id == want.id } ?: return@execute
                val h = Api.logo(m.home.logo)
                val a = Api.logo(m.away.logo)
                ui.post { show(m, h, a) }
            } catch (e: Exception) { /* نحاول في الدورة القادمة */ }
        }
    }

    /** تأخير النتيجة حتى لا يظهر الهدف قبل أن يصل في البث */
    private fun show(m: Match, h: Bitmap?, a: Bitmap?) {
        if (selected?.id != m.id) return
        val now = SystemClock.elapsedRealtime()
        history.add(now to m)
        val delay = prefs.getInt("delay", 30) * 1000L
        while (history.size > 1 && history[1].first <= now - delay) history.removeAt(0)
        val visible = history[0].second
        view?.setMatch(visible, h, a)
        if (!synced) {
            val minute = visible.clock.takeWhile(Char::isDigit).toIntOrNull()
            if (minute != null) view?.syncClock(minute * 60, now, false)
        }
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        view?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        view = null
        display?.release()
        reader?.close()
        projection?.stop()
        io.shutdownNow()
        instance = null
        super.onDestroy()
    }
}
