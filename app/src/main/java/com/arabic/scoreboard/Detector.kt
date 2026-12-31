package com.arabic.scoreboard

import android.graphics.Rect
import com.google.mlkit.vision.text.Text

class Found(val box: Rect?, val seconds: Int, val words: Set<String>)

/** يبحث عن وقت المباراة (مثل 47:08) في أعلى الشاشة ثم يحدد صف السكوربورد حوله */
object Detector {
    private val CLOCK = Regex("(?<!\\d)(1[0-2]\\d|\\d{1,2})[:.]([0-5]\\d)(?!\\d)")

    fun find(text: Text, w: Int, h: Int): Found? {
        val elements = text.textBlocks.flatMap { it.lines }.flatMap { it.elements }
            .filter { it.boundingBox != null && it.boundingBox!!.centerY() < h * 0.25f }
        for (e in elements) {
            val m = CLOCK.find(e.text.replace('O', '0')) ?: continue
            val c = e.boundingBox!!
            val seconds = m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()
            val row = elements.filter {
                val b = it.boundingBox!!
                kotlin.math.abs(b.centerY() - c.centerY()) < c.height() * 1.3f &&
                    kotlin.math.abs(b.centerX() - c.centerX()) < w * 0.32f
            }
            val words = row.map { it.text.uppercase().filter(Char::isLetter) }
                .filter { it.length in 2..5 }.toSet()
            var rect: Rect? = null
            if (row.size > 1) {
                rect = Rect(c)
                row.forEach { rect!!.union(it.boundingBox!!) }
                // هامش للشعارات والشريط العلوي
                rect.inset(-(c.height() * 2), -(c.height() * 9 / 10))
                rect.intersect(0, 0, w, h)
            }
            return Found(rect, seconds, words)
        }
        return null
    }
}
