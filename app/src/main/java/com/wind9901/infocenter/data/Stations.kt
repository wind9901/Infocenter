package com.wind9901.infocenter.data

/** JR 北海道 千歳線（札幌～新千歳空港）。key 是 JR 運行情報網站 eki_master.json 的站代碼。 */
data class JrStation(val key: String, val code: String, val name: String)

object JrLine {
    /** 由札幌往新千歳空港的順序（已核對 JR 北海道運行情報 eki_master.json，2026-12-06）。 */
    val chitose = listOf(
        JrStation("091", "01", "札幌"),
        JrStation("092", "H02", "苗穂"),
        JrStation("093", "H03", "白石"),
        JrStation("234", "H04", "平和"),
        JrStation("235", "H05", "新札幌"),
        JrStation("236", "H06", "上野幌"),
        JrStation("238", "H07", "北広島"),
        JrStation("239", "H08", "島松"),
        JrStation("240", "H09", "恵み野"),
        JrStation("241", "H10", "恵庭"),
        JrStation("242", "H11", "サッポロビール庭園"),
        JrStation("243", "H12", "長都"),
        JrStation("244", "H13", "千歳"),
        JrStation("245", "H14", "南千歳"),
        JrStation("246", "AP15", "新千歳空港"),
    )

    fun byKey(key: String): JrStation? = chitose.firstOrNull { it.key == key }
    fun indexOf(key: String): Int = chitose.indexOfFirst { it.key == key }

    /** 起訖之間（含兩端）的車站，依行進方向排列。 */
    fun between(fromKey: String, toKey: String): List<JrStation> {
        val a = indexOf(fromKey)
        val b = indexOf(toKey)
        if (a < 0 || b < 0) return emptyList()
        return if (a <= b) chitose.subList(a, b + 1) else chitose.subList(b, a + 1).reversed()
    }

    /** 千歳線的運行情報分在 daiya_05（普通・快速エアポート等）；特急在 daiya_00。 */
    const val SENKU_LOCAL = "05"
    const val SENKU_EXPRESS = "00"
}

/** 札幌市營地下鐵東西線。 */
data class SubwayStation(val code: String, val name: String)

object Tozai {
    val stations = listOf(
        SubwayStation("T01", "宮の沢"), SubwayStation("T02", "発寒南"), SubwayStation("T03", "琴似"),
        SubwayStation("T04", "二十四軒"), SubwayStation("T05", "西28丁目"), SubwayStation("T06", "円山公園"),
        SubwayStation("T07", "西18丁目"), SubwayStation("T08", "西11丁目"), SubwayStation("T09", "大通"),
        SubwayStation("T10", "バスセンター前"), SubwayStation("T11", "菊水"), SubwayStation("T12", "東札幌"),
        SubwayStation("T13", "白石"), SubwayStation("T14", "南郷7丁目"), SubwayStation("T15", "南郷13丁目"),
        SubwayStation("T16", "南郷18丁目"), SubwayStation("T17", "大谷地"), SubwayStation("T18", "ひばりが丘"),
        SubwayStation("T19", "新さっぽろ"),
    )

    /** 目前內建時刻表的上車站（使用者在 円山公園 或 西18丁目 搭車）。 */
    val homeChoices = listOf("T06", "T07")

    fun name(code: String) = stations.firstOrNull { it.code == code }?.name ?: code
}
