package com.qa.taskexpense.data

import com.qa.taskexpense.AppConfig
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

sealed class SyncResult {
    data class Success(val titles: List<String>) : SyncResult()
    data class Failure(val message: String) : SyncResult()
}

/** Минимальный HTTP-клиент без сторонних зависимостей: GET {base}/tasks. Блокирующий — не вызывать из main-потока. */
object ApiClient {
    fun fetchTasks(): SyncResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(AppConfig.baseUrl + "tasks").openConnection() as HttpURLConnection).apply {
                connectTimeout = AppConfig.CONNECT_TIMEOUT_MS
                readTimeout = AppConfig.READ_TIMEOUT_MS
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code !in 200..299) return SyncResult.Failure("Sync failed: server error ($code)")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONObject(body).getJSONArray("tasks")
            SyncResult.Success((0 until arr.length()).map { arr.getJSONObject(it).getString("title") })
        } catch (e: SocketTimeoutException) {
            SyncResult.Failure("Sync failed: timeout")
        } catch (e: JSONException) {
            SyncResult.Failure("Sync failed: invalid response")
        } catch (e: IOException) {
            SyncResult.Failure("Sync failed: network error")
        } finally {
            conn?.disconnect()
        }
    }
}
