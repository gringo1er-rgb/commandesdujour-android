package fr.delaguila.commandesdujour

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class ApiException(message: String, val httpCode: Int = 0) : Exception(message)

object Api {
    private val executor = Executors.newCachedThreadPool()
    private val main = Handler(Looper.getMainLooper())

    private fun endpoint(action: String): String =
        Prefs.baseUrl.trimEnd('/') + "/index.php?fc=module&module=commandesdujour&controller=api&action=" + action

    private fun encode(params: Map<String, String>): String =
        params.entries.joinToString("&") {
            it.key + "=" + URLEncoder.encode(it.value, "UTF-8")
        }

    private fun doRequest(action: String, params: Map<String, String>, method: String): JSONObject {
        var url = endpoint(action)
        var body: String? = null
        if (method == "GET" && params.isNotEmpty()) {
            url += "&" + encode(params)
        } else if (method == "POST") {
            body = encode(params)
        }

        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 25000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("X-Api-Token", Prefs.token)
            conn.setRequestProperty("Accept", "application/json")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }

            val json = try {
                JSONObject(text)
            } catch (e: Exception) {
                val snippet = text.trim().replace(Regex("\\s+"), " ").take(140)
                throw ApiException(
                    if (code == 401) "Token refusé par la boutique (401)."
                    else "Réponse non-JSON (HTTP $code) : $snippet",
                    code
                )
            }

            if (!json.optBoolean("ok", false)) {
                val msg = json.optString("message", "Erreur API (${json.optString("error")})")
                throw ApiException(msg, code)
            }
            return json
        } finally {
            conn.disconnect()
        }
    }

    fun get(action: String, params: Map<String, String> = emptyMap(), cb: (Result<JSONObject>) -> Unit) =
        send(action, params, "GET", cb)

    fun post(action: String, params: Map<String, String>, cb: (Result<JSONObject>) -> Unit) =
        send(action, params, "POST", cb)

    private fun send(action: String, params: Map<String, String>, method: String, cb: (Result<JSONObject>) -> Unit) {
        executor.execute {
            val result = try {
                Result.success(doRequest(action, params, method))
            } catch (e: Exception) {
                Result.failure<JSONObject>(e)
            }
            main.post { cb(result) }
        }
    }
}
