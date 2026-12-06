package com.wind9901.infocenter.data

import android.content.Context

data class Place(val name: String, val lat: Double, val lon: Double, val jmaCode: String)

object Places {
    // 氣象廳警報的地區代碼：札幌市只分到「札幌市」整體（0110000），千歳市是 0122400。
    val sapporoChuo = Place("札幌市中央区", 43.0555, 141.3410, "0110000")
    val chitose = Place("千歳市", 42.8210, 141.6510, "0122400")
    val all = listOf(sapporoChuo, chitose)
    fun byName(n: String) = all.firstOrNull { it.name == n }
}

data class Settings(
    val useSubway: Boolean = true,
    val subwayHome: String = "T07",          // 西18丁目
    val walkMinutes: Int = 7,                // 新さっぽろ → JR 新札幌 轉乘步行
    val jrFrom: String = "235",              // 新札幌
    val jrTo: String = "245",                // 南千歳
    val includeExpress: Boolean = false,     // 特急（全車指定席）預設不列入
    val autoReturn: Boolean = true,          // 12:00 之後顯示回程
    val leaveHome: Int = 6 * 60 + 40,
    val arriveBy: Int = 8 * 60,
    val homePlace: String = Places.sapporoChuo.name,
    val workPlace: String = Places.chitose.name,
    val showWork: Boolean = true,
    val refreshMinutes: Int = 30,
    val nightPause: Boolean = true,
    val nightFrom: Int = 22 * 60,
    val nightTo: Int = 5 * 60 + 30,
    val fullRefreshEvery: Int = 4,           // 0 = 關閉
    val keepScreenOn: Boolean = true,
) {
    fun isNight(minuteOfDay: Int): Boolean {
        if (!nightPause) return false
        return if (nightFrom > nightTo) minuteOfDay >= nightFrom || minuteOfDay < nightTo
        else minuteOfDay in nightFrom until nightTo
    }
}

object SettingsStore {
    private const val NAME = "settings"

    fun load(ctx: Context): Settings {
        val p = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        val d = Settings()
        return Settings(
            useSubway = p.getBoolean("useSubway", d.useSubway),
            subwayHome = p.getString("subwayHome", d.subwayHome) ?: d.subwayHome,
            walkMinutes = p.getInt("walkMinutes", d.walkMinutes),
            jrFrom = p.getString("jrFrom", d.jrFrom) ?: d.jrFrom,
            jrTo = p.getString("jrTo", d.jrTo) ?: d.jrTo,
            includeExpress = p.getBoolean("includeExpress", d.includeExpress),
            autoReturn = p.getBoolean("autoReturn", d.autoReturn),
            leaveHome = p.getInt("leaveHome", d.leaveHome),
            arriveBy = p.getInt("arriveBy", d.arriveBy),
            homePlace = p.getString("homePlace", d.homePlace) ?: d.homePlace,
            workPlace = p.getString("workPlace", d.workPlace) ?: d.workPlace,
            showWork = p.getBoolean("showWork", d.showWork),
            refreshMinutes = p.getInt("refreshMinutes", d.refreshMinutes),
            nightPause = p.getBoolean("nightPause", d.nightPause),
            nightFrom = p.getInt("nightFrom", d.nightFrom),
            nightTo = p.getInt("nightTo", d.nightTo),
            fullRefreshEvery = p.getInt("fullRefreshEvery", d.fullRefreshEvery),
            keepScreenOn = p.getBoolean("keepScreenOn", d.keepScreenOn),
        )
    }

    fun save(ctx: Context, s: Settings) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("useSubway", s.useSubway)
            .putString("subwayHome", s.subwayHome)
            .putInt("walkMinutes", s.walkMinutes)
            .putString("jrFrom", s.jrFrom)
            .putString("jrTo", s.jrTo)
            .putBoolean("includeExpress", s.includeExpress)
            .putBoolean("autoReturn", s.autoReturn)
            .putInt("leaveHome", s.leaveHome)
            .putInt("arriveBy", s.arriveBy)
            .putString("homePlace", s.homePlace)
            .putString("workPlace", s.workPlace)
            .putBoolean("showWork", s.showWork)
            .putInt("refreshMinutes", s.refreshMinutes)
            .putBoolean("nightPause", s.nightPause)
            .putInt("nightFrom", s.nightFrom)
            .putInt("nightTo", s.nightTo)
            .putInt("fullRefreshEvery", s.fullRefreshEvery)
            .putBoolean("keepScreenOn", s.keepScreenOn)
            .apply()
    }
}
