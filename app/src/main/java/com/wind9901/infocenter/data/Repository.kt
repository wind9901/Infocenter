package com.wind9901.infocenter.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

data class AppData(
    val trains: List<JrTrain> = emptyList(),
    val status: Map<String, Map<String, TrainStatus>> = emptyMap(),   // 站 key → 列車番號 → 狀態
    val line: JrLineStatus? = null,
    val home: Weather? = null,
    val work: Weather? = null,
    val warnings: Map<String, List<String>> = emptyMap(),
    val holidays: Map<String, String> = emptyMap(),
    val updatedAt: Long = 0L,
    val jrOk: Boolean = false,
    val weatherOk: Boolean = false,
    val refreshCount: Int = 0,
    val loading: Boolean = false,
)

object Repository {
    private const val JR = "https://www3.jrhokkaido.co.jp/webunkou/"
    private val tz = ZoneId.of("Asia/Tokyo")
    private val mutex = Mutex()
    private val _state = MutableStateFlow(AppData())
    val state: StateFlow<AppData> = _state

    private fun dir(ctx: Context) = File(ctx.filesDir, "cache").apply { mkdirs() }
    private fun file(ctx: Context, name: String) = File(dir(ctx), name)
    private fun read(ctx: Context, name: String): String? = file(ctx, name).takeIf { it.exists() }?.readText()
    private fun write(ctx: Context, name: String, body: String) = file(ctx, name).writeText(body)

    /** App 開啟時先用上次存下來的資料畫面，不用等網路。 */
    suspend fun loadCache(ctx: Context) = withContext(Dispatchers.IO) {
        val s = SettingsStore.load(ctx)
        _state.value = build(ctx, s, _state.value.refreshCount)
    }

    suspend fun refresh(ctx: Context): Boolean = mutex.withLock {
        val s = SettingsStore.load(ctx)
        _state.value = _state.value.copy(loading = true)
        val ok = withContext(Dispatchers.IO) { fetchAll(ctx, s) }
        val prefs = ctx.getSharedPreferences("cache", Context.MODE_PRIVATE)
        val count = prefs.getInt("refreshCount", 0) + 1
        prefs.edit().putInt("refreshCount", count).apply()
        _state.value = withContext(Dispatchers.IO) { build(ctx, s, count) }.copy(loading = false)
        ok
    }

    private suspend fun fetchAll(ctx: Context, s: Settings): Boolean = coroutineScope {
        val home = Places.byName(s.homePlace) ?: Places.sapporoChuo
        val work = Places.byName(s.workPlace) ?: Places.chitose

        // 天氣、警報、假日：一般 API
        val wxHome = async { Net.get(WeatherApi.url(home)) }
        val wxWork = async { if (s.showWork) Net.get(WeatherApi.url(work)) else null }
        val jma = async { Net.get(JmaWarnings.URL) }
        val hol = async {
            val f = file(ctx, "holidays.json")
            val stale = !f.exists() || System.currentTimeMillis() - f.lastModified() > 7L * 24 * 3600 * 1000
            if (stale) Net.get(HolidayApi.URL) else null
        }

        // JR：先直接連，被防機器人擋下就改用 WebView
        val jrFiles = linkedMapOf(
            "area.json" to "json/area/area_01.json",
            "daiya_local.json" to "json/daiya/daiya_${JrLine.SENKU_LOCAL}.json",
            "now_${s.jrFrom}.json" to "json/timetable/now/${s.jrFrom}_now.json",
            "now_${s.jrTo}.json" to "json/timetable/now/${s.jrTo}_now.json",
        )
        if (s.includeExpress) jrFiles["daiya_express.json"] = "json/daiya/daiya_${JrLine.SENKU_EXPRESS}.json"

        val direct = jrFiles.mapValues { (_, path) -> async { Net.get(JR + path, JR + "area_spo.html") } }
            .mapValues { it.value.await() }
        val missing = direct.filterValues { !Net.looksLikeJson(it) }.keys
        val viaWeb: Map<String, String?> = if (missing.isEmpty()) emptyMap() else {
            val urls = missing.associateWith { JR + jrFiles.getValue(it) }
            val got = WebViewFetcher.fetchAll(ctx, urls.values.toList())
            urls.mapValues { got[it.value] }
        }
        var jrOk = true
        for ((name, _) in jrFiles) {
            val body = direct[name]?.takeIf { Net.looksLikeJson(it) } ?: viaWeb[name]?.takeIf { Net.looksLikeJson(it) }
            if (body != null) write(ctx, name, body) else jrOk = false
        }
        if (jrOk) {
            ctx.getSharedPreferences("cache", Context.MODE_PRIVATE).edit()
                .putString("jrDate", LocalDate.now(tz).toString()).apply()
        }

        var wxOk = true
        wxHome.await()?.let { write(ctx, "wx_home.json", it) } ?: run { wxOk = false }
        wxWork.await()?.let { write(ctx, "wx_work.json", it) }
        jma.await()?.takeIf { Net.looksLikeJson(it) }?.let { write(ctx, "jma.json", it) }
        hol.await()?.takeIf { Net.looksLikeJson(it) }?.let { write(ctx, "holidays.json", it) }

        ctx.getSharedPreferences("cache", Context.MODE_PRIVATE).edit()
            .putBoolean("jrOk", jrOk).putBoolean("wxOk", wxOk)
            .putLong("updatedAt", System.currentTimeMillis()).apply()
        jrOk && wxOk
    }

    private fun build(ctx: Context, s: Settings, count: Int): AppData {
        val prefs = ctx.getSharedPreferences("cache", Context.MODE_PRIVATE)
        val today = LocalDate.now(tz)
        val jrDate = prefs.getString("jrDate", null)
        // JR 的 JSON 有 today / tomorrow 兩份；如果快取是昨天抓的，就用它的 tomorrow
        val day = when (jrDate) {
            today.toString() -> "today"
            today.minusDays(1).toString() -> "tomorrow"
            else -> null
        }

        val trains = ArrayList<JrTrain>()
        val status = HashMap<String, Map<String, TrainStatus>>()
        var line: JrLineStatus? = null
        if (day != null) {
            runCatching { read(ctx, "daiya_local.json")?.let { trains += JrParse.daiya(it, day, express = false) } }
            if (s.includeExpress) runCatching { read(ctx, "daiya_express.json")?.let { trains += JrParse.daiya(it, day, express = true) } }
            for (k in listOf(s.jrFrom, s.jrTo)) {
                runCatching { read(ctx, "now_$k.json")?.let { status[k] = JrParse.now(it, day) } }
            }
            line = runCatching { read(ctx, "area.json")?.let { JrParse.area(it, day) } }.getOrNull()
        }

        val home = runCatching { read(ctx, "wx_home.json")?.let { WeatherApi.parse(s.homePlace, it) } }.getOrNull()
        val work = if (s.showWork) runCatching { read(ctx, "wx_work.json")?.let { WeatherApi.parse(s.workPlace, it) } }.getOrNull() else null
        val warnings = runCatching { read(ctx, "jma.json")?.let { JmaWarnings.parse(it) } }.getOrNull() ?: emptyMap()
        val holidays = runCatching { read(ctx, "holidays.json")?.let { HolidayApi.parse(it) } }.getOrNull() ?: emptyMap()

        return AppData(
            trains = trains,
            status = status,
            line = line,
            home = home,
            work = work,
            warnings = warnings,
            holidays = holidays,
            updatedAt = prefs.getLong("updatedAt", 0L),
            jrOk = prefs.getBoolean("jrOk", false) && trains.isNotEmpty(),
            weatherOk = prefs.getBoolean("wxOk", false),
            refreshCount = count,
        )
    }

    /** 改了設定之後重新整理畫面（不重抓網路）。 */
    suspend fun rebuild(ctx: Context) = withContext(Dispatchers.IO) {
        _state.value = build(ctx, SettingsStore.load(ctx), _state.value.refreshCount)
    }
}
