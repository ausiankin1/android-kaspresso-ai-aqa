package com.qa.taskexpense.framework

import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.kaspersky.kaspresso.kaspresso.Kaspresso
import com.kaspersky.kaspresso.params.FlakySafetyParams
import com.kaspersky.kaspresso.testcases.api.testcase.TestCase
import com.qa.taskexpense.AppConfig
import com.qa.taskexpense.data.Repository
import com.qa.taskexpense.ui.MainActivity
import org.junit.Rule
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/**
 * Базовый класс всех UI-тестов.
 *
 * - Kaspresso даёт flaky-safe взаимодействия Kakao (повторы до истечения [FlakySafetyParams]),
 *   логирование шагов и хелперы `device`/`adbServer`.
 * - Порядок правил (снаружи внутрь): сброс состояния -> MockWebServer -> запуск Activity -> перехват падений.
 *   Перехватчик намеренно самый внутренний, чтобы скриншот снимался, пока приложение ещё на экране.
 */
abstract class BaseUiTest : TestCase(
    kaspressoBuilder = Kaspresso.Builder.simple(
        customize = {
            flakySafetyParams = FlakySafetyParams.custom(timeoutMs = 8_000, intervalMs = 250)
        }
    )
) {
    protected val mockServer = MockServerRule()
    private val activityRule = ActivityScenarioRule(MainActivity::class.java)

    protected val scenario get() = activityRule.scenario

    @get:Rule
    val ruleChain: RuleChain = RuleChain
        .outerRule(ResetStateRule())
        .around(mockServer)
        .around(activityRule)
        .around(AllureFailureWatcher())

    private class ResetStateRule : ExternalResource() {
        override fun before() {
            Repository.clear()
            AppConfig.reset()
            DeviceUtils.restoreOrientation()
        }

        override fun after() {
            DeviceUtils.restoreOrientation()
        }
    }
}
