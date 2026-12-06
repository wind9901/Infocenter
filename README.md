# 通勤看板 InfoCenter

給 Boox 電子紙用的 Android App：今天的天氣、月曆，以及 地下鐵東西線 → JR 千歳線（新札幌 → 南千歳）的班次與誤點狀況。預設每 30 分鐘更新。

## 安裝

每次推到 `main`，GitHub Actions 會自動編譯，APK 放在
[Releases → latest](../../releases/tag/latest)。在 Boox 上用瀏覽器下載 `InfoCenter.apk` 安裝即可（每版用同一把簽章，可以直接覆蓋安裝）。

Boox 會凍結背景 App：請到 系統設定 → 應用程式 → 通勤看板，關閉「凍結」／允許背景執行，背景才會定時更新。

## 資料來源（2026-12-06 核對）

| 資料 | 來源 | 備註 |
|---|---|---|
| JR 班次、停靠站與時刻 | JR 北海道 列車運行情報 `webunkou/json/daiya/daiya_05.json`（特急在 `daiya_00.json`） | 每班車列出停靠站，沒列到的站就是通過（畫面上以「レ」表示） |
| JR 各班誤點／停駛 | `webunkou/json/timetable/now/{站}_now.json` | `chien` = 誤點分鐘，`status` 0 停駛、2 部分停駛 |
| JR 路線概況 | `webunkou/json/area/area_01.json` | 札幌近郊；`senkuStatus.airport`、`hakochise` |
| 地下鐵東西線時刻 | 札幌市交通局 各駅時刻表（円山公園 T06、西18丁目 T07、新さっぽろ T19），內建於 `app/src/main/assets/subway_tozai.json` | 東西線現行時刻表為 2016-08-15 改正版；12/29～1/3 走土日祝時刻 |
| 地下鐵運行狀況 | 目前無 | 交通局網站自 2026-11-09 起暫停發布運行情報 |
| 天氣 | Open-Meteo | 札幌市中央区、千歳市 |
| 警報・注意報 | 氣象廳 `bosai/warning/data/warning/016000.json` | 札幌市 0110000、千歳市 0122400；資料超過 3 天沒更新就不顯示 |
| 國定假日 | holidays-jp.github.io | 用於地下鐵平日／假日時刻與月曆 |

JR 網站有防機器人保護，直接連線失敗時 App 會改用隱藏的 WebView 讀取。

站名代碼（JR 千歳線）：H05 新札幌、H06 上野幌、H07 北広島、H08 島松、H09 恵み野、H10 恵庭、H11 サッポロビール庭園、H12 長都、H13 千歳、H14 南千歳。
