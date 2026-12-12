package com.qa.taskexpense.framework

import com.qa.taskexpense.AppConfig
import io.qameta.allure.kotlin.Allure
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.rules.ExternalResource

/**
 * Поднимает MockWebServer на устройстве и направляет на него [AppConfig.baseUrl] приложения.
 * Каждый хелпер ставит в очередь ровно один заготовленный ответ, поэтому тест читается как сценарий:
 *
 *     mockServer.respondWithTasks("A", "B")
 *     mockServer.respondWithServerError(503)
 */
class MockServerRule : ExternalResource() {

    lateinit var server: MockWebServer
        private set

    override fun before() {
        server = MockWebServer().also { it.start() }
        AppConfig.baseUrl = server.url("/").toString()
    }

    override fun after() {
        runCatching { server.shutdown() }
        AppConfig.reset()
    }

    fun respondWithTasks(vararg titles: String) = enqueue(
        "200 OK with ${titles.size} task(s)",
        MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(titles.joinToString(prefix = """{"tasks":[""", postfix = "]}") { """{"title":"$it"}""" }),
    )

    fun respondWithServerError(code: Int = 500) =
        enqueue("HTTP $code", MockResponse().setResponseCode(code).setBody("""{"error":"boom"}"""))

    fun respondWithMalformedJson() =
        enqueue("200 OK with malformed JSON", MockResponse().setResponseCode(200).setBody("""{"tasks":[{"title":"""))

    /** Сервер принимает соединение, но не отвечает -> таймаут чтения на клиенте. */
    fun respondWithNoResponse() =
        enqueue("no response (read timeout)", MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))

    /** Сервер сразу обрывает TCP-соединение -> IOException на клиенте. */
    fun respondWithDroppedConnection() =
        enqueue("connection dropped", MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

    private fun enqueue(description: String, response: MockResponse) {
        Allure.step("MockWebServer: next response = $description") { server.enqueue(response) }
    }
}
