package com.wind9901.infocenter.data

import org.json.JSONArray
import org.json.JSONObject

/** 一班車：stops 依行駛順序排列，(站 key, 分鐘數)。沒列在 stops 的站就是通過。 */
data class JrTrain(
    val id: String,          // 列車番號，例如 3824M
    val rawName: String,     // エアポート２４号 / 普通列車 / すずらん１号
    val destKey: String,
    val express: Boolean,    // 來自 daiya_00（特急）
    val stops: List<Pair<String, Int>>,
) {
    private val index: Map<String, Int> = stops.withIndex().associate { it.value.first to it.index }

    fun timeAt(key: String): Int? = index[key]?.let { stops[it].second }
    fun stopsAt(key: String) = index.containsKey(key)

    /** 從 a 開往 b（兩站都停，且 a 在前）。 */
    fun runs(a: String, b: String): Boolean {
        val i = index[a] ?: return false
        val j = index[b] ?: return false
        return i < j
    }

    /** 種別：daiya 檔沒有種別欄位，依停靠站判斷（已對照 JR 公布的停車站）。 */
    val kind: String
        get() = when {
            express -> "特急"
            rawName.startsWith("エアポート") -> when {
                stopsAt("239") || stopsAt("240") -> "区間快速"          // 島松・恵み野 只有区間快速停
                !stopsAt("238") && !stopsAt("241") && !stopsAt("244") -> "特別快速"
                else -> "快速"
            }
            else -> "普通"
        }

    val displayName: String
        get() {
            val n = rawName.substringBefore("（").replace("普通列車", "").trim()
            val dest = JrNames.name(destKey)
            return when {
                kind == "普通" -> if (dest.isNotEmpty()) "普通 ${dest}行" else "普通"
                kind == "特急" -> "特急 $n"
                else -> "$kind $n".trim()
            }
        }
}

/** 運行狀況（各駅運行情報 now JSON）。 */
data class TrainStatus(
    val status: Int,        // 0 全區間停駛, 1 運行, 2 部分停駛
    val runStatus: Int,
    val delay: Int,         // 分
    val detail: String,
) {
    val cancelled get() = status == 0
    val partCancelled get() = status == 2
    val delayed get() = runStatus != 0 && delay >= 5

    fun label(): String = when {
        cancelled -> "停駛"
        partCancelled -> "部分停駛"
        delayed -> if (delay >= 60) "晚 ${delay / 60} 小時 ${delay % 60} 分" else "晚 $delay 分"
        else -> "準時"
    }
}

data class JrLineStatus(
    val asOf: String,
    val airport: Int,     // senkuStatus.airport：0 = 沒有運休・遲延資訊
    val chitose: Int,     // senkuStatus.hakochise（函館・千歳線）
    val notices: List<String>,
) {
    val normal get() = airport == 0 && chitose == 0
}

object JrNames {
    private val extra = mapOf(
        "215" to "苫小牧", "076" to "小樽", "085" to "手稲", "028" to "函館", "201" to "東室蘭",
        "090" to "桑園",
    )
    fun name(key: String): String = JrLine.byKey(key)?.name ?: extra[key] ?: ""
}

object JrParse {
    /** day = "today" 或 "tomorrow" */
    fun daiya(json: String, day: String, express: Boolean): List<JrTrain> {
        val root = JSONObject(json)
        val arr = root.optJSONArray(day) ?: return emptyList()
        val out = ArrayList<JrTrain>(arr.length())
        for (i in 0 until arr.length()) {
            val t = arr.getJSONObject(i)
            val st = t.getJSONArray("stations")
            val stops = ArrayList<Pair<String, Int>>(st.length())
            var last = -1
            for (k in 0 until st.length()) {
                val s = st.getJSONObject(k)
                var m = toMinute(s.optString("time")) ?: continue
                while (last >= 0 && m < last - 600) m += 24 * 60   // 跨午夜
                last = m
                stops += s.getString("key") to m
            }
            out += JrTrain(
                id = t.getString("cbango"),
                rawName = t.optString("name"),
                destKey = t.optString("shuEkiKey"),
                express = express,
                stops = stops,
            )
        }
        return out
    }

    fun now(json: String, day: String): Map<String, TrainStatus> {
        val arr: JSONArray = JSONObject(json).optJSONArray(day) ?: return emptyMap()
        val out = HashMap<String, TrainStatus>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out[o.getString("cbango")] = TrainStatus(
                status = o.optInt("status", 1),
                runStatus = o.optInt("runStatus", 0),
                delay = o.optInt("chien", 0),
                detail = o.optString("statusDetail").let { if (it == "─") "" else it },
            )
        }
        return out
    }

    fun area(json: String, day: String): JrLineStatus {
        val root = JSONObject(json)
        val d = root.optJSONObject(day) ?: JSONObject()
        val senku = d.optJSONObject("senkuStatus") ?: JSONObject()
        val notices = ArrayList<String>()
        d.optJSONArray("gaikyo")?.let { g ->
            for (i in 0 until g.length()) {
                val o = g.getJSONObject(i)
                val text = listOf(o.optString("title"), o.optString("honbun")).filter { it.isNotBlank() }.joinToString(" ")
                if (text.isNotBlank()) notices += text.trim()
            }
        }
        return JrLineStatus(
            asOf = root.optString("time"),
            airport = senku.optInt("airport", 0),
            chitose = senku.optInt("hakochise", 0),
            notices = notices,
        )
    }

    fun toMinute(hhmm: String): Int? {
        val p = hhmm.split(":")
        if (p.size != 2) return null
        val h = p[0].toIntOrNull() ?: return null
        val m = p[1].toIntOrNull() ?: return null
        return h * 60 + m
    }
}
