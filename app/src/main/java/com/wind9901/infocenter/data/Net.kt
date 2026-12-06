package com.wind9901.infocenter.data

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object Net {
    private const val UA =
        "Mozilla/5.0 (Linux; Android 12; Boox) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

    /** 直接 HTTP GET。回傳 null 代表失敗。 */
    suspend fun get(url: String, referer: String? = null): String? = withContext(Dispatchers.IO) {
        try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Accept", "application/json, text/plain, */*")
            c.setRequestProperty("Accept-Language", "ja,zh-TW;q=0.8")
            if (referer != null) c.setRequestProperty("Referer", referer)
            try {
                if (c.responseCode !in 200..299) return@withContext null
                c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                c.disconnect()
            }
        } catch (e: Exception) {
            null
        }
    }

    fun looksLikeJson(s: String?): Boolean {
        val t = s?.trimStart() ?: return false
        return t.startsWith("{") || t.startsWith("[")
    }
}

/**
 * JR 北海道的網站有防機器人保護（Incapsula）。直接連線被擋時，
 * 改用一個看不見的 WebView 先開運行情報頁，再在頁面裡用 fetch 讀 JSON，
 * 跟一般瀏覽器看網頁一樣。
 */
object WebViewFetcher {
    private const val WARMUP = "https://www3.jrhokkaido.co.jp/webunkou/area_spo.html"
    private val pending = ConcurrentHashMap<String, CompletableDeferred<String?>>()

    private class Bridge {
        @JavascriptInterface
        fun ok(id: String, body: String) {
            pending.remove(id)?.complete(body)
        }

        @JavascriptInterface
        fun fail(id: String, msg: String) {
            pending.remove(id)?.complete(null)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun fetchAll(ctx: Context, urls: List<String>): Map<String, String?> = withContext(Dispatchers.Main) {
        val loaded = CompletableDeferred<Unit>()
        val wv = WebView(ctx.applicationContext)
        try {
            wv.settings.javaScriptEnabled = true
            wv.settings.domStorageEnabled = true
            wv.addJavascriptInterface(Bridge(), "InfoBridge")
            wv.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    if (!loaded.isCompleted) loaded.complete(Unit)
                }
            }
            wv.loadUrl(WARMUP)
            withTimeout(30_000) { loaded.await() }
            val out = LinkedHashMap<String, String?>()
            for (u in urls) {
                val id = UUID.randomUUID().toString()
                val d = CompletableDeferred<String?>()
                pending[id] = d
                val js = "fetch('" + u + "',{cache:'no-store'}).then(function(r){return r.text();})" +
                    ".then(function(t){InfoBridge.ok('" + id + "',t);})" +
                    ".catch(function(e){InfoBridge.fail('" + id + "',String(e));});"
                wv.evaluateJavascript(js, null)
                out[u] = try {
                    withTimeout(25_000) { d.await() }
                } catch (e: Exception) {
                    pending.remove(id)
                    null
                }
            }
            out
        } catch (e: Exception) {
            urls.associateWith { null }
        } finally {
            wv.stopLoading()
            wv.destroy()
        }
    }
}
