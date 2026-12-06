package com.wind9901.infocenter.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wind9901.infocenter.data.AppData
import com.wind9901.infocenter.data.DayType
import com.wind9901.infocenter.data.Direction
import com.wind9901.infocenter.data.JrLine
import com.wind9901.infocenter.data.JrNames
import com.wind9901.infocenter.data.JrTrain
import com.wind9901.infocenter.data.Places
import com.wind9901.infocenter.data.Planner
import com.wind9901.infocenter.data.Settings
import com.wind9901.infocenter.data.SubwayLeg
import com.wind9901.infocenter.data.SubwayTimetable
import com.wind9901.infocenter.data.Tozai
import com.wind9901.infocenter.data.TrainStatus
import com.wind9901.infocenter.data.Weather
import com.wind9901.infocenter.data.fmt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

private val weekNames = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun MainScreen(
    data: AppData,
    s: Settings,
    tt: SubwayTimetable,
    today: LocalDate,
    nowMin: Int,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Ink.white)) {
        val land = maxWidth > maxHeight
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 30.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header(data, s, today, onRefresh, onSettings)
            if (land) {
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    Column(Modifier.width(330.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        WeatherBlock(data, s)
                        data.home?.let { HourlyStrip(it) }
                        CalendarBlock(today, data.holidays)
                    }
                    CommuteBlock(data, s, tt, today, nowMin, Modifier.weight(1f))
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    WeatherBlock(data, s, Modifier.weight(1f))
                    CalendarBlock(today, data.holidays, Modifier.width(236.dp))
                }
                CommuteBlock(data, s, tt, today, nowMin, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Header(data: AppData, s: Settings, today: LocalDate, onRefresh: () -> Unit, onSettings: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("${today.monthValue}月${today.dayOfMonth}日 星期${weekNames[today.dayOfWeek.value - 1]}", 28.sp, FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 12.dp)) {
                if (data.loading) {
                    T("更新中…", 15.sp, FontWeight.Bold)
                } else if (data.updatedAt > 0) {
                    val m = minuteOf(data.updatedAt)
                    T("${fmt(m)} 更新", 15.sp, FontWeight.Bold)
                    T("下次 ${fmt(m + s.refreshMinutes)}", 13.sp, color = Ink.gray)
                } else {
                    T("尚未更新", 15.sp, FontWeight.Bold)
                }
            }
            InkButton("更新", onClick = onRefresh)
            Spacer(Modifier.width(10.dp))
            InkButton("設定", onClick = onSettings)
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(4.dp).background(Ink.black))
    }
}

private fun minuteOf(epochMs: Long): Int {
    val t = Instant.ofEpochMilli(epochMs).atZone(ZoneId.of("Asia/Tokyo"))
    return t.hour * 60 + t.minute
}

// ───────────────────────────── 天氣

@Composable
private fun WeatherBlock(data: AppData, s: Settings, modifier: Modifier = Modifier) {
    val w = data.home
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val homeCode = (Places.byName(s.homePlace) ?: Places.sapporoChuo).jmaCode
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            T(s.homePlace, 14.sp, color = Ink.gray)
            data.warnings[homeCode].orEmpty().take(2).forEach { Tag(it, 12.sp) }
        }
        if (w == null) {
            T(if (data.weatherOk) "—" else "還沒有天氣資料，請確認網路後按「更新」", 16.sp, FontWeight.Bold)
            return@Column
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            T("${signed(w.temp)}°", 84.sp, FontWeight.SemiBold, num = true)
            Column(Modifier.padding(bottom = 10.dp)) {
                T(w.summary, 18.sp, FontWeight.ExtraBold)
                T("最高 ${signed(w.max)}° 最低 ${signed(w.min)}°，體感 ${signed(w.feels)}°", 14.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("降水機率", "${w.popMax}", "%", Modifier.weight(1f))
            Stat("積雪深", w.snowDepthCm?.toString() ?: "—", "cm", Modifier.weight(1f))
            Stat("風 ${w.windDir}", "${w.windMs}", "m/s", Modifier.weight(1f))
        }
        if (w.snowSumCm >= 0.5) T("今日預估降雪 ${w.snowSumCm.roundToInt()} cm", 14.sp, FontWeight.Bold)
        val work = data.work
        if (s.showWork && work != null) {
            val workCode = (Places.byName(s.workPlace) ?: Places.chitose).jmaCode
            Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.black))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                T("工作地點 ${work.place}", 14.sp, color = Ink.gray)
                T("${signed(work.temp)}°", 22.sp, FontWeight.SemiBold, num = true)
                T(work.summary.substringBefore("，"), 14.sp, FontWeight.Bold)
                T("降水 ${work.popMax}%", 14.sp)
                data.warnings[workCode].orEmpty().take(1).forEach { Tag(it, 12.sp) }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, unit: String, modifier: Modifier) {
    Column(modifier) {
        T(label, 12.sp, color = Ink.gray)
        Row(verticalAlignment = Alignment.Bottom) {
            T(value, 24.sp, FontWeight.SemiBold, num = true)
            T(" $unit", 14.sp, FontWeight.Bold, modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}

@Composable
private fun HourlyStrip(w: Weather) {
    Column {
        Box(Modifier.fillMaxWidth().height(2.dp).background(Ink.black))
        Row(Modifier.fillMaxWidth()) {
            w.hours.forEach { h ->
                Column(
                    Modifier.weight(1f).padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    T("${h.hour}時", 14.sp, num = true)
                    T("${signed(h.temp)}°", 20.sp, FontWeight.SemiBold, num = true)
                    T(if (h.snowCm > 0) "雪 ${"%.1f".format(h.snowCm)}" else "${h.pop}%", 12.sp, color = Ink.gray)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Ink.black))
    }
}

private fun signed(v: Int) = if (v < 0) "−${-v}" else "$v"

// ───────────────────────────── 月曆

@Composable
private fun CalendarBlock(today: LocalDate, holidays: Map<String, String>, modifier: Modifier = Modifier) {
    val first = today.withDayOfMonth(1)
    val lead = first.dayOfWeek.value % 7          // 週日開頭
    val days = today.lengthOfMonth()
    val rows = (lead + days + 6) / 7
    Column(modifier) {
        T("${today.year}年${today.monthValue}月", 16.sp, FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("日", "一", "二", "三", "四", "五", "六").forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { T(it, 12.sp, color = Ink.gray) }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.black))
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val n = r * 7 + c - lead + 1
                    Box(Modifier.weight(1f).height(26.dp), contentAlignment = Alignment.Center) {
                        if (n in 1..days) {
                            val date = today.withDayOfMonth(n)
                            val isToday = n == today.dayOfMonth
                            val off = c == 0 || c == 6 || holidays.containsKey(date.toString())
                            Box(
                                Modifier
                                    .size(25.dp)
                                    .background(if (isToday) Ink.black else Ink.white, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                T(
                                    "$n", 15.sp,
                                    if (isToday) FontWeight.ExtraBold else if (off) FontWeight.Normal else FontWeight.SemiBold,
                                    if (isToday) Ink.white else if (off) Ink.gray else Ink.black,
                                    num = true,
                                )
                            }
                        }
                    }
                }
            }
        }
        holidays.entries.firstOrNull { it.key >= today.toString() && it.key.startsWith(today.toString().substring(0, 7)) }
            ?.let { T("${it.key.substring(8).trimStart('0')}日 ${it.value}", 12.sp, color = Ink.gray) }
    }
}

// ───────────────────────────── 通勤

@Composable
private fun CommuteBlock(
    data: AppData, s: Settings, tt: SubwayTimetable, today: LocalDate, nowMin: Int, modifier: Modifier,
) {
    val dir = Planner.direction(s, nowMin)
    val holiday = DayType.isSubwayHoliday(today, data.holidays)
    val cands = remember(data.trains, dir, s.includeExpress) { Planner.candidates(data.trains, dir, s.includeExpress) }
    val status: Map<String, TrainStatus> = data.status[dir.origin].orEmpty()
    val route = JrLine.between(dir.origin, dir.dest)

    // 點選狀態：切換去／回程時重設
    var pickStation by remember(dir) { mutableStateOf<String?>(null) }
    var pickTime by remember(dir) { mutableStateOf<Int?>(null) }
    var offset by remember(dir) { mutableStateOf(0) }
    var pickTrain by remember(dir) { mutableStateOf<String?>(null) }

    val subwayOut: SubwayLeg? = if (dir.outbound && s.useSubway) Planner.subwayOut(tt, s, holiday, nowMin) else null
    val defaultTime = subwayOut?.let { it.arr + s.walkMinutes } ?: nowMin
    val station = pickStation ?: dir.origin
    val qTime = pickTime ?: defaultTime
    val list = Planner.atStation(cands, station, dir.dest)
    var base = list.indexOfFirst { (it.timeAt(station) ?: 0) >= qTime }
    if (base < 0) base = list.size - 1
    val cur = if (list.size < 3) 0 else (base + offset).coerceIn(1, list.size - 2)
    val window = if (list.size < 3) list else list.subList(cur - 1, cur + 2)
    val selected: JrTrain? = list.firstOrNull { it.id == pickTrain } ?: if (list.size < 3) list.firstOrNull() else list.getOrNull(cur)
    val selStatus = selected?.let { status[it.id] }
    val subwayBack: SubwayLeg? = if (!dir.outbound && s.useSubway && selected != null) {
        val arr = (selected.timeAt(dir.dest) ?: 0) + (selStatus?.takeIf { it.delayed }?.delay ?: 0)
        Planner.subwayBack(tt, s, holiday, arr + s.walkMinutes)
    } else null

    val lineAbnormal = data.line?.normal == false
    val anyDelay = window.any { status[it.id]?.let { st -> st.delayed || st.cancelled || st.partCancelled } == true }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (dir.outbound && subwayOut != null) {
            SubwayRow(subwayOut, holiday)
            T("新さっぽろ 轉乘 JR 新札幌，步行約 ${s.walkMinutes} 分", 13.sp, color = Ink.gray)
        }

        if (!data.jrOk) {
            Box(Modifier.fillMaxWidth().border(2.dp, Ink.black, Ink.corner).padding(12.dp)) {
                T("JR 資料還沒抓到。請確認網路後按「更新」；若一直失敗，可能是 JR 網站暫時擋下連線。", 15.sp, FontWeight.Bold)
            }
        }

        if (lineAbnormal || anyDelay) {
            Column(
                Modifier.fillMaxWidth().background(Ink.black, Ink.corner).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val maxDelay = window.mapNotNull { status[it.id]?.takeIf { st -> st.delayed }?.delay }.maxOrNull()
                val title = when {
                    maxDelay != null -> "JR 誤點 最多約 $maxDelay 分"
                    window.any { status[it.id]?.cancelled == true } -> "JR 有班次停駛"
                    else -> "JR 札幌近郊 有運行異常"
                }
                T(title, 22.sp, FontWeight.ExtraBold, Ink.white)
                data.line?.notices?.take(2)?.forEach { T(it, 14.sp, color = Ink.white) }
                data.line?.asOf?.takeIf { it.isNotBlank() }?.let { T("JR 北海道 $it", 12.sp, color = Ink.white) }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tag("JR 千歳線")
            T(
                selected?.let { "${fmt(it.timeAt(dir.origin) ?: 0)} ${JrNames.name(dir.origin)}發 ${it.displayName}" } ?: "這個時段沒有班次",
                15.sp, FontWeight.ExtraBold, modifier = Modifier.weight(1f), maxLines = 1,
            )
            T("時刻＝停車　レ＝通過", 13.sp, color = Ink.gray)
            if (!lineAbnormal && !anyDelay && data.jrOk) T("平常運行", 15.sp, FontWeight.ExtraBold)
        }

        RouteDiagram(route, selected, selStatus, station, lineAbnormal || selStatus?.delayed == true) { key ->
            pickStation = key; offset = 0; pickTrain = null
        }

        TrainPicker(
            dir = dir, station = station, qTime = qTime, window = window, selected = selected,
            status = status,
            onTime = { pickTime = it; offset = 0; pickTrain = null },
            onPrev = { offset -= 1; pickTrain = null },
            onNext = { offset += 1; pickTrain = null },
            onPick = { pickTrain = it },
            onReset = { pickStation = null; pickTime = null; offset = 0; pickTrain = null },
            showReset = pickStation != null || pickTime != null || offset != 0 || pickTrain != null,
        )

        if (!dir.outbound && subwayBack != null) {
            T("新札幌 轉乘地下鐵，步行約 ${s.walkMinutes} 分", 13.sp, color = Ink.gray)
            SubwayRow(subwayBack, holiday)
        }

        if (dir.outbound && data.jrOk) {
            val sug = Planner.suggestOutbound(cands, dir, s, tt, holiday, status)
            if (sug != null) {
                val leave = sug.subwayDep?.let { "搭 ${fmt(it)} 地下鐵，" } ?: ""
                T(
                    "要在 ${fmt(s.arriveBy)} 前到${JrNames.name(dir.dest)}：${leave}${fmt(sug.trainDep)} ${sug.train.displayName}（著 ${fmt(sug.arrive)}）",
                    14.sp, FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SubwayRow(leg: SubwayLeg, holiday: Boolean) {
    Row(
        Modifier.fillMaxWidth().border(2.dp, Ink.black, Ink.corner).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Tag("地下鉄 東西線")
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
            T(Tozai.name(leg.from) + " ", 15.sp, FontWeight.Bold)
            T(fmt(leg.dep), 19.sp, FontWeight.Bold, num = true)
            T(" 到 " + Tozai.name(leg.to) + " ", 15.sp, FontWeight.Bold)
            T(fmt(leg.arr), 19.sp, FontWeight.Bold, num = true)
        }
        T(if (holiday) "假日時刻" else "平日時刻", 13.sp, color = Ink.gray)
    }
}

@Composable
private fun RouteDiagram(
    route: List<com.wind9901.infocenter.data.JrStation>,
    train: JrTrain?,
    st: TrainStatus?,
    selectedKey: String,
    hatch: Boolean,
    onPick: (String) -> Unit,
) {
    if (route.isEmpty()) return
    val delay = st?.takeIf { it.delayed }?.delay ?: 0
    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.matchParentSize()) {
            val n = route.size
            val colW = size.width / n
            val y = 14.dp.toPx()
            val x0 = colW / 2
            val x1 = size.width - colW / 2
            if (hatch) {
                val h = 20.dp.toPx()
                val top = y - h / 2
                clipRect(x0, top, x1, top + h) {
                    drawRect(Color.White, Offset(x0, top), androidx.compose.ui.geometry.Size(x1 - x0, h))
                    var x = x0 - h
                    while (x < x1) {
                        drawLine(Color.Black, Offset(x, top + h), Offset(x + h, top), strokeWidth = 5.dp.toPx())
                        x += 11.dp.toPx()
                    }
                }
                drawRect(Color.Black, Offset(x0, top), androidx.compose.ui.geometry.Size(x1 - x0, h), style = Stroke(3.dp.toPx()))
            } else {
                drawLine(Color.Black, Offset(x0, y), Offset(x1, y), strokeWidth = 10.dp.toPx())
            }
        }
        Row(Modifier.fillMaxWidth()) {
            route.forEachIndexed { i, stn ->
                val end = i == 0 || i == route.size - 1
                val t = train?.timeAt(stn.key)
                val stops = t != null
                val isSel = stn.key == selectedKey
                Column(
                    Modifier.weight(1f).tap { onPick(stn.key) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                        when {
                            end -> Box(
                                Modifier.size(28.dp).background(Ink.black, CircleShape).padding(4.dp)
                                    .background(Ink.white, CircleShape).padding(4.dp).background(Ink.black, CircleShape),
                            )
                            stops || train == null -> Box(
                                Modifier.size(18.dp).background(Ink.black, CircleShape).padding(4.dp).background(Ink.white, CircleShape),
                            )
                            else -> Unit   // 通過：線上不畫圓點
                        }
                    }
                    T(stn.code, 11.sp, color = Ink.gray, num = true)
                    val timeText = when {
                        train == null -> ""
                        st?.cancelled == true -> "—"
                        t == null -> "レ"
                        else -> fmt(t + if (i > 0) delay else 0)
                    }
                    T(timeText, 15.sp, FontWeight.Bold, if (stops || train == null) Ink.black else Ink.gray, num = true)
                    VerticalName(
                        stn.name,
                        weight = if (stops || train == null) FontWeight.ExtraBold else FontWeight.Medium,
                        fg = if (isSel) Ink.white else if (stops || train == null) Ink.black else Ink.gray,
                        bg = if (isSel) Ink.black else Ink.white,
                    )
                }
            }
        }
    }
}

/** 直書站名（Compose 沒有直排，這裡一字一行；長音符號改成直線）。 */
@Composable
private fun VerticalName(name: String, weight: FontWeight, fg: Color, bg: Color, size: TextUnit = 13.sp) {
    Column(
        Modifier.background(bg, RoundedCornerShape(4.dp)).padding(horizontal = 3.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        name.forEach { ch ->
            Text(
                text = if (ch == 'ー') "｜" else ch.toString(),
                style = TextStyle(fontSize = size, fontWeight = weight, color = fg, lineHeight = size * 1.08f),
            )
        }
    }
}

@Composable
private fun TrainPicker(
    dir: Direction,
    station: String,
    qTime: Int,
    window: List<JrTrain>,
    selected: JrTrain?,
    status: Map<String, TrainStatus>,
    onTime: (Int) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPick: (String) -> Unit,
    onReset: () -> Unit,
    showReset: Boolean,
) {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(Ink.black))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            T("${JrNames.name(station)} 發，往${JrNames.name(dir.dest)}", 17.sp, FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            if (showReset) InkButton("現在", size = 15.sp, onClick = onReset)
            InkButton(fmt(qTime), size = 20.sp) {
                TimePickerDialog(ctx, { _, h, m -> onTime(h * 60 + m) }, (qTime / 60) % 24, qTime % 60, true).show()
            }
            InkButton("▲", onClick = onPrev)
            InkButton("▼", onClick = onNext)
        }
        if (window.isEmpty()) {
            T("這個時段之後沒有開往${JrNames.name(dir.dest)}的班次", 15.sp)
        }
        window.forEach { t ->
            val on = t.id == selected?.id
            val st = status[t.id]
            val fg = if (on) Ink.white else Ink.black
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp)
                    .background(if (on) Ink.black else Ink.white, RoundedCornerShape(6.dp))
                    .border(2.dp, Ink.black, RoundedCornerShape(6.dp))
                    .tap { onPick(t.id) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                T(fmt(t.timeAt(station) ?: 0), 22.sp, FontWeight.Bold, fg, Modifier.width(66.dp), num = true)
                T(t.displayName, 15.sp, FontWeight.Bold, fg, Modifier.weight(1f), maxLines = 1)
                val arr = t.timeAt(dir.dest)?.let { it + (st?.takeIf { s -> s.delayed }?.delay ?: 0) }
                T(if (st?.cancelled == true || arr == null) "著 —" else "著 ${fmt(arr)}", 17.sp, FontWeight.SemiBold, fg, Modifier.width(96.dp), num = true)
                T(st?.label() ?: "—", 15.sp, FontWeight.ExtraBold, fg, Modifier.width(92.dp))
            }
        }
    }
}
