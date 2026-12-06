package com.wind9901.infocenter.data

import org.json.JSONObject
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.roundToInt

data class HourWx(val hour: Int, val temp: Int, val snowCm: Double, val code: Int, val pop: Int)

data class Weather(
    val place: String,
    val temp: Int,
    val feels: Int,
    val code: Int,
    val windMs: Int,
    val windDir: String,
    val max: Int,
    val min: Int,
    val popMax: Int,
    val snowSumCm: Double,
    val snowDepthCm: Int?,
    val summary: String,
    val hours: List<HourWx>,   // 今天 06、09、12、15、18、21 時
)

object WeatherApi {
    fun url(p: Place): String =
        "https://api.open-meteo.com/v1/forecast?latitude=${p.lat}&longitude=${p.lon}" +
            "&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m,wind_direction_10m" +
            "&hourly=temperature_2m,snowfall,weather_code,precipitation_probability,snow_depth" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,snowfall_sum,weather_code" +
            "&timezone=Asia%2FTokyo&wind_speed_unit=ms&forecast_days=2"

    fun parse(place: String, json: String): Weather {
        val root = JSONObject(json)
        val cur = root.getJSONObject("current")
        val daily = root.getJSONObject("daily")
        val hourly = root.getJSONObject("hourly")
        val times = hourly.getJSONArray("time")
        val temps = hourly.getJSONArray("temperature_2m")
        val snows = hourly.getJSONArray("snowfall")
        val codes = hourly.getJSONArray("weather_code")
        val pops = hourly.getJSONArray("precipitation_probability")
        val depth = hourly.optJSONArray("snow_depth")

        val today = daily.getJSONArray("time").getString(0)
        val nowHour = ZonedDateTime.now(ZoneId.of("Asia/Tokyo")).hour
        val hours = ArrayList<HourWx>()
        var depthNow: Int? = null
        var afternoonCode = -1
        for (i in 0 until times.length()) {
            val t = times.getString(i)               // 2026-12-07T09:00
            if (!t.startsWith(today)) continue
            val h = t.substring(11, 13).toInt()
            if (h == nowHour && depth != null && !depth.isNull(i)) depthNow = (depth.getDouble(i) * 100).roundToInt()
            if (h in 12..17) afternoonCode = maxOf(afternoonCode, severity(codes.optInt(i)))
            if (h % 3 == 0 && h in 6..21) {
                hours += HourWx(
                    hour = h,
                    temp = temps.optDouble(i).roundToInt(),
                    snowCm = if (snows.isNull(i)) 0.0 else snows.getDouble(i),
                    code = codes.optInt(i),
                    pop = if (pops.isNull(i)) 0 else pops.getInt(i),
                )
            }
        }
        val code = cur.optInt("weather_code")
        var summary = describe(code)
        if (nowHour < 12 && afternoonCode > severity(code)) {
            summary += "，午後轉" + describe(codeFromSeverity(afternoonCode))
        }
        return Weather(
            place = place,
            temp = cur.optDouble("temperature_2m").roundToInt(),
            feels = cur.optDouble("apparent_temperature").roundToInt(),
            code = code,
            windMs = cur.optDouble("wind_speed_10m").roundToInt(),
            windDir = direction(cur.optDouble("wind_direction_10m")),
            max = daily.getJSONArray("temperature_2m_max").optDouble(0).roundToInt(),
            min = daily.getJSONArray("temperature_2m_min").optDouble(0).roundToInt(),
            popMax = daily.getJSONArray("precipitation_probability_max").optInt(0),
            snowSumCm = daily.getJSONArray("snowfall_sum").optDouble(0),
            snowDepthCm = depthNow,
            summary = summary,
            hours = hours,
        )
    }

    fun describe(code: Int): String = when (code) {
        0 -> "晴"
        1 -> "大致晴"
        2 -> "晴時多雲"
        3 -> "陰"
        45, 48 -> "霧"
        51, 53, 55 -> "毛毛雨"
        56, 57 -> "凍毛雨"
        61 -> "小雨"
        63 -> "雨"
        65 -> "大雨"
        66, 67 -> "凍雨"
        71 -> "小雪"
        73 -> "雪"
        75 -> "大雪"
        77 -> "霰"
        80, 81 -> "陣雨"
        82 -> "強陣雨"
        85 -> "陣雪"
        86 -> "強陣雪"
        95 -> "雷雨"
        96, 99 -> "雷雨夾冰雹"
        else -> "—"
    }

    // 只用來比較「午後會不會變差」
    private val order = listOf(0, 1, 2, 3, 45, 51, 61, 71, 80, 85, 63, 73, 65, 82, 86, 75, 95)
    private fun severity(code: Int): Int {
        val norm = when (code) {
            48 -> 45; 53, 55, 56, 57 -> 51; 66, 67 -> 63; 77 -> 71; 81 -> 80; 96, 99 -> 95; else -> code
        }
        return order.indexOf(norm).coerceAtLeast(0)
    }
    private fun codeFromSeverity(s: Int) = order.getOrElse(s) { 3 }

    private fun direction(deg: Double): String {
        if (deg.isNaN()) return ""
        val names = listOf("北", "東北", "東", "東南", "南", "西南", "西", "西北")
        return names[(((deg + 22.5) % 360) / 45).toInt().coerceIn(0, 7)]
    }
}

/** 氣象廳 警報・注意報（石狩・空知・後志地方 016000）。 */
object JmaWarnings {
    const val URL = "https://www.jma.go.jp/bosai/warning/data/warning/016000.json"

    private val names = mapOf(
        "02" to "暴風雪警報", "03" to "大雨警報", "04" to "洪水警報", "05" to "暴風警報", "06" to "大雪警報",
        "07" to "波浪警報", "08" to "高潮警報", "10" to "大雨注意報", "12" to "大雪注意報", "13" to "風雪注意報",
        "14" to "雷注意報", "15" to "強風注意報", "16" to "波浪注意報", "17" to "融雪注意報", "18" to "洪水注意報",
        "19" to "高潮注意報", "20" to "濃霧注意報", "21" to "乾燥注意報", "22" to "なだれ注意報", "23" to "低温注意報",
        "24" to "霜注意報", "25" to "着氷注意報", "26" to "着雪注意報",
        "32" to "暴風雪特別警報", "33" to "大雨特別警報", "35" to "暴風特別警報", "36" to "大雪特別警報",
    )

    /** 回傳 地區代碼 → 生效中的警報名稱。資料超過 3 天沒更新就當作沒有（避免顯示過期警報）。 */
    fun parse(json: String): Map<String, List<String>> {
        val root = JSONObject(json)
        val reported = try {
            OffsetDateTime.parse(root.getString("reportDatetime"))
        } catch (e: Exception) {
            null
        }
        if (reported == null || reported.isBefore(OffsetDateTime.now().minusDays(3))) return emptyMap()
        val out = HashMap<String, List<String>>()
        val types = root.optJSONArray("areaTypes") ?: return out
        for (t in 0 until types.length()) {
            val areas = types.getJSONObject(t).optJSONArray("areas") ?: continue
            for (a in 0 until areas.length()) {
                val area = areas.getJSONObject(a)
                val ws = area.optJSONArray("warnings") ?: continue
                val list = ArrayList<String>()
                for (w in 0 until ws.length()) {
                    val o = ws.getJSONObject(w)
                    val st = o.optString("status")
                    if (st == "解除" || st == "発表警報・注意報はなし") continue
                    names[o.optString("code")]?.let { list += it }
                }
                out[area.getString("code")] = list.distinct()
            }
        }
        return out
    }
}
