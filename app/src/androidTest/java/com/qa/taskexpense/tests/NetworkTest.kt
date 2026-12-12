package com.qa.taskexpense.tests

import com.qa.taskexpense.framework.BaseUiTest
import com.qa.taskexpense.screens.MainScreen
import io.qameta.allure.kotlin.Epic
import io.qameta.allure.kotlin.Feature
import io.qameta.allure.kotlin.Severity
import io.qameta.allure.kotlin.SeverityLevel
import io.qameta.allure.kotlin.Story
import io.qameta.allure.kotlin.TmsLink
import org.junit.Test

/** Поведение сети эмулируется через MockWebServer (см. [com.qa.taskexpense.framework.MockServerRule]). */
@Epic("Task & Expense Tracker")
@Feature("Sync")
class NetworkTest : BaseUiTest() {

    @Test
    @Story("Successful sync")
    @TmsLink("TC-601")
    @Severity(SeverityLevel.CRITICAL)
    fun sync_success_importsRemoteTasks() = run {
        step("Server returns two tasks") { mockServer.respondWithTasks("Remote A", "Remote B") }
        step("Tap Sync") { MainScreen.sync() }
        step("Tasks are imported and status is reported") {
            MainScreen.assertSyncStatus("Synced 2 tasks")
            MainScreen.assertTaskListSize(2)
            MainScreen.assertTask(0, "Remote A", "Open")
        }
    }

    @Test
    @Story("Sync errors")
    @TmsLink("TC-602")
    @Severity(SeverityLevel.CRITICAL)
    fun sync_serverError_showsFailure() = run {
        step("Server answers HTTP 503") { mockServer.respondWithServerError(503) }
        step("Tap Sync") { MainScreen.sync() }
        step("Failure is reported and no tasks were added") {
            MainScreen.assertSyncStatus("Sync failed: server error (503)")
            MainScreen.assertTaskListSize(0)
        }
    }

    @Test
    @Story("Sync errors")
    @TmsLink("TC-603")
    @Severity(SeverityLevel.NORMAL)
    fun sync_noResponse_timesOut() = run {
        step("Server accepts the connection but never answers") { mockServer.respondWithNoResponse() }
        step("Tap Sync") { MainScreen.sync() }
        // Flaky-safe проверка повторяется, пока не сработает 2-секундный таймаут чтения приложения.
        step("Timeout is reported") { MainScreen.assertSyncStatus("Sync failed: timeout") }
    }

    @Test
    @Story("Sync errors")
    @TmsLink("TC-604")
    @Severity(SeverityLevel.NORMAL)
    fun sync_malformedJson_showsInvalidResponse() = run {
        step("Server returns truncated JSON") { mockServer.respondWithMalformedJson() }
        step("Tap Sync") { MainScreen.sync() }
        step("Invalid response is reported") {
            MainScreen.assertSyncStatus("Sync failed: invalid response")
        }
    }

    @Test
    @Story("Sync errors")
    @TmsLink("TC-605")
    @Severity(SeverityLevel.NORMAL)
    fun sync_connectionDropped_showsNetworkError() = run {
        step("Server drops the TCP connection") { mockServer.respondWithDroppedConnection() }
        step("Tap Sync") { MainScreen.sync() }
        step("Network error is reported") { MainScreen.assertSyncStatus("Sync failed: network error") }
    }
}
