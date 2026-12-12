package com.qa.taskexpense.tests

import com.qa.taskexpense.R
import com.qa.taskexpense.framework.BaseUiTest
import com.qa.taskexpense.screens.MainScreen
import io.qameta.allure.kotlin.Description
import io.qameta.allure.kotlin.Epic
import io.qameta.allure.kotlin.Feature
import io.qameta.allure.kotlin.Severity
import io.qameta.allure.kotlin.SeverityLevel
import io.qameta.allure.kotlin.Story
import io.qameta.allure.kotlin.TmsLink
import org.junit.Assert.assertTrue
import org.junit.Test
import android.view.View

/**
 * Демонстрация разбора падений: намеренно нестабильный тест и его стабильный двойник.
 *
 * Приложение показывает баннер с подсказкой через случайные 300–1200 мс (AppConfig.tipDelayMs).
 */
@Epic("Task & Expense Tracker")
@Feature("Known issues")
class KnownIssuesTest : BaseUiTest() {

    /**
     * НЕСТАБИЛЕН НАМЕРЕННО — антипаттерн: фиксированный sleep и обычная JUnit-проверка обходят
     * flaky-safe повторы Kaspresso. Проходит, только если случайная задержка меньше времени, прошедшего
     * с запуска Activity (~700 мс + накладные расходы), иначе падает с "Tip banner should be visible after 700 ms".
     * Как исправить: см. [tipBanner_appearsEventually] (пусть Kaspresso повторяет проверку View).
     */
    @Test
    @Story("Tip banner")
    @TmsLink("TC-701")
    @Severity(SeverityLevel.MINOR)
    @Description("НЕСТАБИЛЕН НАМЕРЕННО: Thread.sleep(700) гоняется со случайной задержкой 300-1200 мс.")
    fun tipBanner_visibleAfterFixedSleep_isFlaky() = run {
        step("Wait a fixed 700 ms (anti-pattern)") { Thread.sleep(700) }
        step("Read banner visibility immediately, without retry") {
            var visible = false
            scenario.onActivity {
                visible = it.findViewById<View>(R.id.tvTip).visibility == View.VISIBLE
            }
            assertTrue("Tip banner should be visible after 700 ms", visible)
        }
    }

    @Test
    @Story("Tip banner")
    @TmsLink("TC-702")
    @Severity(SeverityLevel.MINOR)
    @Description("Стабильная версия: Kaspresso повторяет проверку, пока баннер не появится.")
    fun tipBanner_appearsEventually() = run {
        step("Banner appears (flaky-safe assertion, up to 8 s)") { MainScreen.assertTipVisible() }
    }
}
