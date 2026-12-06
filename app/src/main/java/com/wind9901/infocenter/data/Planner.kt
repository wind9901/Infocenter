package com.wind9901.infocenter.data

/** 去程：新札幌 → 南千歳；回程（設定開啟且 12:00 以後）：南千歳 → 新札幌。 */
data class Direction(val outbound: Boolean, val origin: String, val dest: String)

data class SubwayLeg(val from: String, val to: String, val dep: Int, val arr: Int)

data class Suggestion(val subwayDep: Int?, val train: JrTrain, val trainDep: Int, val arrive: Int)

object Planner {
    const val SHIN_SAPPORO_SUBWAY = "T19"

    fun direction(s: Settings, nowMin: Int): Direction =
        if (s.autoReturn && nowMin >= 12 * 60) Direction(false, s.jrTo, s.jrFrom)
        else Direction(true, s.jrFrom, s.jrTo)

    fun candidates(trains: List<JrTrain>, d: Direction, includeExpress: Boolean): List<JrTrain> =
        trains.filter { (includeExpress || !it.express) && it.runs(d.origin, d.dest) }

    /** 在 station 上車、會開到 dest 的班次，依該站時刻排序。 */
    fun atStation(cands: List<JrTrain>, station: String, dest: String): List<JrTrain> =
        cands.filter { it.runs(station, dest) }.sortedBy { it.timeAt(station) ?: 0 }

    /** 去程：住家附近地鐵站 → 新さっぽろ。 */
    fun subwayOut(tt: SubwayTimetable, s: Settings, holiday: Boolean, at: Int): SubwayLeg? {
        val dep = tt.next(s.subwayHome, true, holiday, at) ?: return null
        return SubwayLeg(s.subwayHome, SHIN_SAPPORO_SUBWAY, dep, dep + tt.minutes(s.subwayHome, SHIN_SAPPORO_SUBWAY))
    }

    /** 回程：新さっぽろ → 住家附近地鐵站。 */
    fun subwayBack(tt: SubwayTimetable, s: Settings, holiday: Boolean, at: Int): SubwayLeg? {
        val dep = tt.next(SHIN_SAPPORO_SUBWAY, false, holiday, at) ?: return null
        return SubwayLeg(SHIN_SAPPORO_SUBWAY, s.subwayHome, dep, dep + tt.minutes(SHIN_SAPPORO_SUBWAY, s.subwayHome))
    }

    /**
     * 要在 arriveBy 前到 dest：找最晚一班來得及的 JR（扣掉已知誤點、停駛），
     * 再往回推要搭哪班地鐵。
     */
    fun suggestOutbound(
        cands: List<JrTrain>, d: Direction, s: Settings, tt: SubwayTimetable, holiday: Boolean,
        status: Map<String, TrainStatus>,
    ): Suggestion? {
        val ok = cands.mapNotNull { t ->
            val st = status[t.id]
            if (st?.cancelled == true) return@mapNotNull null
            val arr = (t.timeAt(d.dest) ?: return@mapNotNull null) + (st?.takeIf { it.delayed }?.delay ?: 0)
            if (arr <= s.arriveBy) t to arr else null
        }.maxByOrNull { it.second } ?: return null
        val dep = ok.first.timeAt(d.origin) ?: return null
        val subway = if (s.useSubway) {
            val ride = tt.minutes(s.subwayHome, SHIN_SAPPORO_SUBWAY)
            tt.last(s.subwayHome, true, holiday, dep - s.walkMinutes - ride)
        } else null
        return Suggestion(subway, ok.first, dep, ok.second)
    }
}

fun fmt(min: Int): String {
    val m = ((min % 1440) + 1440) % 1440
    return "%02d:%02d".format(m / 60, m % 60)
}
