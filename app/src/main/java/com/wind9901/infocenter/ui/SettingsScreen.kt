package com.wind9901.infocenter.ui

import android.app.TimePickerDialog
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wind9901.infocenter.data.JrLine
import com.wind9901.infocenter.data.Places
import com.wind9901.infocenter.data.Settings
import com.wind9901.infocenter.data.Tozai
import com.wind9901.infocenter.data.fmt

@Composable
fun SettingsScreen(initial: Settings, onSave: (Settings) -> Unit, onCancel: () -> Unit) {
    var s by remember { mutableStateOf(initial) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Ink.white)) {
        val land = maxWidth > maxHeight
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 30.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("設定", 28.sp, FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                InkButton("取消", onClick = onCancel)
                Spacer(Modifier.width(10.dp))
                InkButton("儲存", filled = true) { onSave(s) }
            }
            Box(Modifier.fillMaxWidth().height(4.dp).background(Ink.black))

            if (land) {
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Column(Modifier.width(320.dp)) { RouteSettings(s) { s = it } }
                    Column(Modifier.weight(1f)) { OtherSettings(s) { s = it } }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Column(Modifier.width(300.dp)) { RouteSettings(s) { s = it } }
                    Column(Modifier.weight(1f)) { OtherSettings(s) { s = it } }
                }
            }
            T(
                "資料來源：JR 北海道 列車運行情報、札幌市交通局 東西線時刻表、Open-Meteo、氣象廳。\n" +
                    "Boox 使用者：請在系統設定把本 App 從「凍結／省電」清單移除，背景才會定時更新。",
                13.sp, color = Ink.gray,
            )
        }
    }
}

@Composable
private fun RouteSettings(s: Settings, set: (Settings) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        T("通勤區間", 20.sp, FontWeight.ExtraBold)

        // 第 1 段：地下鐵
        LegCard(1) {
            CheckRow("搭地下鐵 東西線", "到 新さっぽろ 轉乘 JR", s.useSubway) { set(s.copy(useSubway = it)) }
            if (s.useSubway) {
                T("上車站", 12.sp, color = Ink.gray)
                Segmented(Tozai.homeChoices.map { it to Tozai.name(it) }, s.subwayHome) { set(s.copy(subwayHome = it)) }
            }
        }
        if (s.useSubway) {
            Row(
                Modifier.padding(start = 12.dp).heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.width(4.dp).height(40.dp).background(Ink.black))
                T("轉乘步行", 14.sp)
                InkButton("−") { set(s.copy(walkMinutes = (s.walkMinutes - 1).coerceAtLeast(0))) }
                T("${s.walkMinutes}", 22.sp, FontWeight.SemiBold, num = true)
                InkButton("+") { set(s.copy(walkMinutes = (s.walkMinutes + 1).coerceAtMost(30))) }
                T("分", 14.sp)
            }
        }

        // 第 2 段：JR
        LegCard(2) {
            T("JR 千歳線", 16.sp, FontWeight.ExtraBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StationPicker("上車", s.jrFrom, Modifier.weight(1f)) { set(s.copy(jrFrom = it)) }
                StationPicker("下車", s.jrTo, Modifier.weight(1f)) { set(s.copy(jrTo = it)) }
            }
            CheckRow("包含特急", "特急全車指定席，預設不列入", s.includeExpress) { set(s.copy(includeExpress = it)) }
        }
    }
}

@Composable
private fun LegCard(n: Int, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().border(2.dp, Ink.black, Ink.corner).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(26.dp).background(Ink.black, CircleShape), contentAlignment = Alignment.Center) {
            T("$n", 15.sp, FontWeight.Bold, Ink.white, num = true)
        }
        content()
    }
}

@Composable
private fun StationPicker(label: String, key: String, modifier: Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        T(label, 12.sp, color = Ink.gray)
        Box {
            InkButton(JrLine.byKey(key)?.name ?: key, Modifier.fillMaxWidth(), size = 15.sp) { open = true }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                JrLine.chitose.forEach { st ->
                    DropdownMenuItem(
                        text = { T("${st.code}  ${st.name}", 16.sp, if (st.key == key) FontWeight.ExtraBold else FontWeight.Normal) },
                        onClick = { onPick(st.key); open = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun OtherSettings(s: Settings, set: (Settings) -> Unit) {
    val ctx = LocalContext.current
    fun pickTime(v: Int, cb: (Int) -> Unit) {
        TimePickerDialog(ctx, { _, h, m -> cb(h * 60 + m) }, v / 60, v % 60, true).show()
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CheckRow("下午自動顯示回程", "12:00 以後顯示 ${JrLine.byKey(s.jrTo)?.name} 到 ${JrLine.byKey(s.jrFrom)?.name}", s.autoReturn) {
            set(s.copy(autoReturn = it))
        }
        Divider()
        T("需要抵達時間", 13.sp, color = Ink.gray)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InkButton(fmt(s.arriveBy), size = 20.sp) { pickTime(s.arriveBy) { set(s.copy(arriveBy = it)) } }
            T("主畫面會算出最晚要搭哪班車", 13.sp, color = Ink.gray, modifier = Modifier.weight(1f))
        }
        Divider()
        T("住家天氣", 13.sp, color = Ink.gray)
        Segmented(Places.all.map { it.name to it.name }, s.homePlace) { set(s.copy(homePlace = it)) }
        CheckRow("也顯示工作地點天氣", s.workPlace, s.showWork) { set(s.copy(showWork = it)) }
        if (s.showWork) Segmented(Places.all.map { it.name to it.name }, s.workPlace) { set(s.copy(workPlace = it)) }
        Divider()
        T("自動更新", 17.sp, FontWeight.ExtraBold)
        Segmented(listOf(15 to "15 分", 30 to "30 分", 60 to "60 分"), s.refreshMinutes) { set(s.copy(refreshMinutes = it)) }
        CheckRow("夜間暫停更新", "${fmt(s.nightFrom)} 到 ${fmt(s.nightTo)} 不連網，省電", s.nightPause) { set(s.copy(nightPause = it)) }
        if (s.nightPause) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                InkButton(fmt(s.nightFrom)) { pickTime(s.nightFrom) { set(s.copy(nightFrom = it)) } }
                T("到", 14.sp)
                InkButton(fmt(s.nightTo)) { pickTime(s.nightTo) { set(s.copy(nightTo = it)) } }
            }
        }
        Divider()
        T("定期全畫面刷新（清掉殘影）", 17.sp, FontWeight.ExtraBold)
        Segmented(listOf(0 to "關閉", 4 to "每 4 次", 8 to "每 8 次"), s.fullRefreshEvery) { set(s.copy(fullRefreshEvery = it)) }
        CheckRow("保持螢幕常亮", "當作桌上看板使用時建議開啟", s.keepScreenOn) { set(s.copy(keepScreenOn = it)) }
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.black))
}
