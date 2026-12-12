package com.qa.taskexpense

import kotlin.random.Random

/** Настройки времени выполнения. Тесты направляют [baseUrl] на MockWebServer. */
object AppConfig {
    const val DEFAULT_BASE_URL = "https://api.example.invalid/"

    @Volatile
    var baseUrl: String = DEFAULT_BASE_URL

    const val CONNECT_TIMEOUT_MS = 2_000
    const val READ_TIMEOUT_MS = 2_000

    /** Задержка перед показом баннера "совет дня" (намеренно плавающая, см. KnownIssuesTest). */
    fun tipDelayMs(): Long = Random.nextLong(300, 1_200)

    fun reset() {
        baseUrl = DEFAULT_BASE_URL
    }
}
