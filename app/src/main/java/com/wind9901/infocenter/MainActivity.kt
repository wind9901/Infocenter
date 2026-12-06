package com.wind9901.infocenter

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.wind9901.infocenter.data.Repository
import com.wind9901.infocenter.data.Settings
import com.wind9901.infocenter.data.SettingsStore
import com.wind9901.infocenter.data.SubwayTimetable
import com.wind9901.infocenter.ui.Ink
import com.wind9901.infocenter.ui.MainScreen
import com.wind9901.infocenter.ui.SettingsScreen
import com.wind9901.infocenter.work.RefreshWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    private val tz = ZoneId.of("Asia/Tokyo")
    private var settings by mutableStateOf(Settings())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsStore.load(this)
        applyKeepScreenOn()
        RefreshWorker.schedule(this)
        val tt = SubwayTimetable(this)

        lifecycleScope.launch { Repository.loadCache(this@MainActivity) }

        // 前景時：每分鐘更新時鐘，到了更新間隔就重抓資料
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val st = Repository.state.value
                    val s = settings
                    val now = LocalTime.now(tz)
                    val age = System.currentTimeMillis() - st.updatedAt
                    if (!st.loading && !s.isNight(now.hour * 60 + now.minute) && age >= s.refreshMinutes * 60_000L - 30_000L) {
                        Repository.refresh(this@MainActivity)
                    }
                    delay(60_000L)
                }
            }
        }

        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color.Black, onPrimary = Color.White,
                    background = Color.White, surface = Color.White, onSurface = Color.Black,
                ),
            ) {
                val data by Repository.state.collectAsStateWithLifecycle()
                val scope = rememberCoroutineScope()
                var showSettings by remember { mutableStateOf(false) }
                var tick by remember { mutableIntStateOf(0) }
                var flash by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    while (true) {
                        delay(60_000L - (System.currentTimeMillis() % 60_000L))
                        tick++
                    }
                }

                // 每更新 N 次閃一次黑底，讓電子紙做一次完整刷新去殘影
                LaunchedEffect(data.refreshCount) {
                    val n = settings.fullRefreshEvery
                    if (n > 0 && data.refreshCount > 0 && data.refreshCount % n == 0) {
                        flash = true
                        delay(350)
                        flash = false
                    }
                }

                // tick 每分鐘變一次，讓時鐘相關的畫面跟著更新
                val now = remember(tick, data.updatedAt) { LocalTime.now(tz) }
                val today = remember(tick) { LocalDate.now(tz) }

                Box(Modifier.fillMaxSize().background(Ink.white)) {
                    if (showSettings) {
                        BackHandler { showSettings = false }
                        SettingsScreen(
                            initial = settings,
                            onSave = { ns ->
                                SettingsStore.save(this@MainActivity, ns)
                                val needFetch = ns.includeExpress != settings.includeExpress ||
                                    ns.jrFrom != settings.jrFrom || ns.jrTo != settings.jrTo ||
                                    ns.homePlace != settings.homePlace || ns.workPlace != settings.workPlace ||
                                    ns.showWork != settings.showWork
                                val reschedule = ns.refreshMinutes != settings.refreshMinutes
                                settings = ns
                                applyKeepScreenOn()
                                if (reschedule) RefreshWorker.schedule(this@MainActivity)
                                showSettings = false
                                scope.launch {
                                    if (needFetch) Repository.refresh(this@MainActivity) else Repository.rebuild(this@MainActivity)
                                }
                            },
                            onCancel = { showSettings = false },
                        )
                    } else {
                        MainScreen(
                            data = data,
                            s = settings,
                            tt = tt,
                            today = today,
                            nowMin = now.hour * 60 + now.minute,
                            onRefresh = { scope.launch { Repository.refresh(this@MainActivity) } },
                            onSettings = { showSettings = true },
                        )
                    }
                    if (flash) Box(Modifier.fillMaxSize().background(Ink.black))
                }
            }
        }
    }

    private fun applyKeepScreenOn() {
        if (settings.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
