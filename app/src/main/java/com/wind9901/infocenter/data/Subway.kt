package com.wind9901.infocenter.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate
import java.time.DayOfWeek

/** 東西線時刻表（內建，來源：札幌市交通局各駅時刻表）。 */
class SubwayTimetable(ctx: Context) {
    private val travel: Map<String, Int>
    private val table: Map<String, IntArray>   // "T07|E|wd" → 分鐘

    init {
        val root = JSONObject(ctx.assets.open("subway_tozai.json").bufferedReader().use { it.readText() })
        val tr = root.getJSONObject("travelFromMiyanosawa")
        travel = tr.keys().asSequence().associateWith { tr.getInt(it) }
        val st = root.getJSONObject("stations")
        val t = HashMap<String, IntArray>()
        for (code in st.keys()) {
            val o = st.getJSONObject(code)
            for (k in o.keys()) {
                val a = o.getJSONArray(k)
                t["$code|$k"] = IntArray(a.length()) { a.getInt(it) }
            }
        }
        table = t
    }

    /** 兩站之間的乘車分鐘數。 */
    fun minutes(from: String, to: String): Int =
        kotlin.math.abs((travel[to] ?: 0) - (travel[from] ?: 0))

    fun departures(station: String, eastbound: Boolean, holiday: Boolean): IntArray =
        table["$station|${if (eastbound) "E" else "W"}|${if (holiday) "hd" else "wd"}"] ?: IntArray(0)

    /** at 之後（含）最早一班。 */
    fun next(station: String, eastbound: Boolean, holiday: Boolean, at: Int): Int? =
        departures(station, eastbound, holiday).firstOrNull { it >= at }

    /** at 之前（含）最晚一班。 */
    fun last(station: String, eastbound: Boolean, holiday: Boolean, at: Int): Int? =
        departures(station, eastbound, holiday).lastOrNull { it <= at }
}

object DayType {
    /** 地下鐵假日時刻表：週六日、國定假日、以及 12/29～1/3（交通局公告年末年始走土日祝ダイヤ）。 */
    fun isSubwayHoliday(date: LocalDate, holidays: Map<String, String>): Boolean {
        if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) return true
        if (holidays.containsKey(date.toString())) return true
        val md = date.monthValue * 100 + date.dayOfMonth
        return md >= 1229 || md <= 103
    }
}

object HolidayApi {
    const val URL = "https://holidays-jp.github.io/api/v1/date.json"

    fun parse(json: String): Map<String, String> {
        val o = JSONObject(json)
        return o.keys().asSequence().associateWith { o.getString(it) }
    }
}
