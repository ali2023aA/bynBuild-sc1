package com.arabic.scoreboard

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.*
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var status: TextView
    private val prefs by lazy { getSharedPreferences("s", Context.MODE_PRIVATE) }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(48, 48, 48, 48)
        }
        status = TextView(this).apply {
            textSize = 20f
            setTextColor(Color.WHITE)
            text = "اختر المباراة أو اتركها للتعرف التلقائي"
        }
        col.addView(status)
        fun button(label: String, action: () -> Unit) =
            col.addView(Button(this).apply { text = label; textSize = 18f; setOnClickListener { action() } })

        button("١. اختيار البطولة والمباراة") { pickLeague() }
        button("٢. منح إذن الظهور فوق التطبيقات") {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } catch (e: Exception) { toast("جهازك لا يعرض هذه الصفحة، استخدم أمر ADB المذكور في ملف README") }
        }
        button("٣. تشغيل السكوربورد") { start() }
        button("إيقاف") { stopService(Intent(this, OverlayService::class.java)) }

        button("تحريك لأعلى") { nudge("dy", -6) }
        button("تحريك لأسفل") { nudge("dy", 6) }
        button("تحريك لليمين") { nudge("dx", 6) }
        button("تحريك لليسار") { nudge("dx", -6) }
        button("تكبير") { nudge("size", 4, 100) }
        button("تصغير") { nudge("size", -4, 100) }
        button("زيادة تأخير النتيجة ٥ ثوانٍ") { delayBy(5) }
        button("تقليل تأخير النتيجة ٥ ثوانٍ") { delayBy(-5) }

        col.addView(CheckBox(this).apply {
            text = "أندرويد ١٤ فأحدث: سأختار (مشاركة تطبيق واحد)"
            isChecked = prefs.getBoolean("single", false)
            setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean("single", v).apply() }
        })
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.parseColor("#0D1230")); addView(col) })
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun nudge(key: String, step: Int, def: Int = 0) {
        prefs.edit().putInt(key, prefs.getInt(key, def) + step).apply()
        OverlayService.instance?.place()
    }

    private fun delayBy(s: Int) {
        val v = (prefs.getInt("delay", 30) + s).coerceIn(0, 180)
        prefs.edit().putInt("delay", v).apply()
        status.text = "تأخير النتيجة: $v ثانية"
    }

    private fun pickLeague() {
        AlertDialog.Builder(this).setTitle("البطولة")
            .setItems(LEAGUES.map { it.name }.toTypedArray()) { _, i -> pickMatch(LEAGUES[i]) }.show()
    }

    private fun pickMatch(l: League) {
        status.text = "جاري التحميل..."
        thread {
            val list = try { Api.matches(l) } catch (e: Exception) { null }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (list.isNullOrEmpty()) {
                    status.text = if (list == null) "تعذر الاتصال أو البطولة غير متاحة" else "لا توجد مباريات حالياً"
                } else AlertDialog.Builder(this).setTitle(l.name)
                    .setItems(list.map { it.title }.toTypedArray()) { _, i ->
                        OverlayService.selected = list[i]
                        status.text = "المباراة: ${list[i].title}"
                    }.show()
            }
        }
    }

    private fun start() {
        if (!Settings.canDrawOverlays(this)) { toast("امنح إذن الظهور أولاً"); return }
        startActivityForResult(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent(), 1)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, result: Int, data: Intent?) {
        if (req == 1 && result == RESULT_OK && data != null) {
            startForegroundService(Intent(this, OverlayService::class.java)
                .putExtra("code", result).putExtra("data", data))
            moveTaskToBack(true)
        }
    }
}
