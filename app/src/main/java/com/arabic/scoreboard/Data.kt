package com.arabic.scoreboard

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class League(val code: String, val name: String, c1: String, c2: String) {
    val primary = Color.parseColor(c1)
    val accent = Color.parseColor(c2)
}

val LEAGUES = listOf(
    League("eng.1", "الدوري الإنجليزي", "#3D195B", "#00FF85"),
    League("esp.1", "الدوري الإسباني", "#1B1B2F", "#FF4B44"),
    League("ita.1", "الدوري الإيطالي", "#061B5B", "#20C5E8"),
    League("ger.1", "الدوري الألماني", "#B0000F", "#FFFFFF"),
    League("fra.1", "الدوري الفرنسي", "#091C3E", "#DAE025"),
    League("ksa.1", "دوري روشن السعودي", "#0B3D2E", "#27D39F"),
    League("uefa.champions", "دوري أبطال أوروبا", "#0A1046", "#7FB2FF"),
    League("uefa.europa", "الدوري الأوروبي", "#1A0E05", "#FF7A00"),
    League("uefa.europa.conf", "دوري المؤتمر", "#06210F", "#19D36B"),
    League("afc.champions", "دوري أبطال آسيا", "#101A44", "#E9B44C"),
    League("caf.champions", "دوري أبطال أفريقيا", "#14301C", "#E2C044"),
    League("afc.asian.cup", "كأس آسيا", "#3A0B45", "#F2C14E"),
    League("caf.nations", "كأس أمم أفريقيا", "#0E3B2C", "#F4A300"),
    League("fifa.world", "كأس العالم", "#4A0D2A", "#FFD166"),
    League("fifa.friendly", "مباريات ودية", "#222831", "#00ADB5"),
    League("eng.2", "دوري الدرجة الأولى الإنجليزي", "#0B1E4B", "#E0002B"),
    League("eng.fa", "كأس الاتحاد الإنجليزي", "#7A0019", "#FFFFFF"),
    League("esp.copa_del_rey", "كأس ملك إسبانيا", "#3B0A0A", "#F6C453"),
    League("ned.1", "الدوري الهولندي", "#10151F", "#FF6A13"),
    League("por.1", "الدوري البرتغالي", "#062A55", "#FFCC00"),
    League("tur.1", "الدوري التركي", "#5A0010", "#FFFFFF"),
    League("usa.1", "الدوري الأمريكي", "#001F5B", "#E4002B"),
    League("bra.1", "الدوري البرازيلي", "#00361F", "#FFDF00"),
    League("arg.1", "الدوري الأرجنتيني", "#0A2A43", "#75AADB")
)

private val AR = mapOf(
    "Manchester City" to "مانشستر سيتي", "Manchester United" to "مانشستر يونايتد",
    "Liverpool" to "ليفربول", "Arsenal" to "آرسنال", "Chelsea" to "تشيلسي",
    "Tottenham Hotspur" to "توتنهام", "Everton" to "إيفرتون", "Brighton & Hove Albion" to "برايتون",
    "Newcastle United" to "نيوكاسل", "Aston Villa" to "أستون فيلا", "West Ham United" to "وست هام",
    "Crystal Palace" to "كريستال بالاس", "Fulham" to "فولهام", "Brentford" to "برينتفورد",
    "AFC Bournemouth" to "بورنموث", "Nottingham Forest" to "نوتنغهام فورست",
    "Wolverhampton Wanderers" to "وولفرهامبتون", "Leeds United" to "ليدز يونايتد",
    "Sunderland" to "سندرلاند", "Burnley" to "بيرنلي", "Coventry City" to "كوفنتري",
    "Ipswich Town" to "إيبسويتش", "Hull City" to "هال سيتي",
    "Real Madrid" to "ريال مدريد", "Barcelona" to "برشلونة", "Atlético Madrid" to "أتلتيكو مدريد",
    "Sevilla" to "إشبيلية", "Valencia" to "فالنسيا", "Villarreal" to "فياريال",
    "Real Betis" to "ريال بيتيس", "Athletic Club" to "أتلتيك بلباو", "Real Sociedad" to "ريال سوسيداد",
    "Juventus" to "يوفنتوس", "Internazionale" to "إنتر ميلان", "AC Milan" to "ميلان",
    "Napoli" to "نابولي", "AS Roma" to "روما", "Lazio" to "لاتسيو", "Atalanta" to "أتالانتا",
    "Bayern Munich" to "بايرن ميونخ", "Borussia Dortmund" to "بوروسيا دورتموند",
    "Bayer Leverkusen" to "باير ليفركوزن", "RB Leipzig" to "لايبزيغ",
    "Paris Saint-Germain" to "باريس سان جيرمان", "Marseille" to "مارسيليا", "Lyon" to "ليون",
    "AS Monaco" to "موناكو", "Al Hilal" to "الهلال", "Al Nassr" to "النصر",
    "Al Ittihad" to "الاتحاد", "Al Ahli" to "الأهلي", "Al Shabab" to "الشباب",
    "Al Ettifaq" to "الاتفاق", "Al Taawoun" to "التعاون", "Al Fateh" to "الفتح",
    "Al Qadsiah" to "القادسية", "Ajax Amsterdam" to "أياكس", "Benfica" to "بنفيكا",
    "FC Porto" to "بورتو", "Sporting CP" to "سبورتينغ", "Galatasaray" to "غلطة سراي",
    "Fenerbahce" to "فنربخشة", "Inter Miami CF" to "إنتر ميامي",
    "Iraq" to "العراق", "Saudi Arabia" to "السعودية", "Qatar" to "قطر", "Egypt" to "مصر",
    "Morocco" to "المغرب", "Algeria" to "الجزائر", "Tunisia" to "تونس", "Jordan" to "الأردن",
    "United Arab Emirates" to "الإمارات", "Syria" to "سوريا", "Palestine" to "فلسطين",
    "Argentina" to "الأرجنتين", "Brazil" to "البرازيل", "France" to "فرنسا", "Spain" to "إسبانيا"
)

fun arabicName(en: String) = AR[en] ?: en

data class Team(val en: String, val abbr: String, val logo: String, val score: Int) {
    val name get() = arabicName(en)
}

data class Match(
    val id: String, val league: League, val home: Team, val away: Team,
    val state: String, val clock: String, val detail: String
) {
    val title get() = "${home.name}  ${home.score} - ${away.score}  ${away.name}"
}

object Api {
    private val logos = HashMap<String, Bitmap>()

    private fun bytes(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        try { return c.inputStream.readBytes() } finally { c.disconnect() }
    }

    fun matches(league: League): List<Match> {
        val url = "https://site.api.espn.com/apis/site/v2/sports/soccer/${league.code}/scoreboard"
        return parse(String(bytes(url)), league)
    }

    private fun parse(json: String, league: League): List<Match> {
        val events = JSONObject(json).optJSONArray("events") ?: return emptyList()
        val out = ArrayList<Match>()
        for (i in 0 until events.length()) {
            val e = events.getJSONObject(i)
            val comp = e.getJSONArray("competitions").getJSONObject(0)
            val list = comp.getJSONArray("competitors")
            var home: Team? = null
            var away: Team? = null
            for (k in 0 until list.length()) {
                val c = list.getJSONObject(k)
                val t = c.getJSONObject("team")
                val team = Team(
                    t.optString("displayName"), t.optString("abbreviation"),
                    t.optString("logo"), c.optString("score").toIntOrNull() ?: 0
                )
                if (c.optString("homeAway") == "home") home = team else away = team
            }
            val st = e.getJSONObject("status")
            val type = st.getJSONObject("type")
            if (home != null && away != null) out.add(
                Match(e.getString("id"), league, home, away, type.optString("state"),
                    st.optString("displayClock"), type.optString("name"))
            )
        }
        return out
    }

    fun logo(url: String): Bitmap? {
        if (url.isEmpty()) return null
        synchronized(logos) { logos[url]?.let { return it } }
        return try {
            val b = bytes(url)
            BitmapFactory.decodeByteArray(b, 0, b.size)?.also { synchronized(logos) { logos[url] = it } }
        } catch (e: Exception) { null }
    }
}
