package com.qa.taskexpense.tests

import com.qa.taskexpense.framework.BaseUiTest
import com.qa.taskexpense.framework.DeviceUtils
import com.qa.taskexpense.screens.ExpenseScreen
import com.qa.taskexpense.screens.MainScreen
import io.qameta.allure.kotlin.Epic
import io.qameta.allure.kotlin.Feature
import io.qameta.allure.kotlin.Severity
import io.qameta.allure.kotlin.SeverityLevel
import io.qameta.allure.kotlin.Story
import io.qameta.allure.kotlin.TmsLink
import org.junit.Test

@Epic("Task & Expense Tracker")
@Feature("Lifecycle")
class LifecycleTest : BaseUiTest() {

    @Test
    @Story("Device rotation")
    @TmsLink("TC-501")
    @Severity(SeverityLevel.CRITICAL)
    fun rotation_keepsTasks() = run {
        step("Add a task and mark it done") {
            MainScreen.addTask("Survive rotation")
            MainScreen.toggleTask(0)
        }
        step("Rotate to landscape: state is preserved") {
            DeviceUtils.rotateToLandscape()
            MainScreen.assertTask(0, "Survive rotation", "Done")
            MainScreen.assertTaskCounter("Tasks: 1 (1 done)")
        }
        step("Rotate back to portrait: state is still preserved") {
            DeviceUtils.rotateToPortrait()
            MainScreen.assertTaskListSize(1)
        }
    }

    @Test
    @Story("Device rotation")
    @TmsLink("TC-502")
    @Severity(SeverityLevel.NORMAL)
    fun rotation_keepsUnsavedExpenseInput() = run {
        step("Start an expense and type, but do not save") {
            MainScreen.openAddExpense()
            ExpenseScreen.enterAmount("42.10")
            ExpenseScreen.enterDescription("Half-typed")
        }
        step("Rotate: typed input is not lost") {
            DeviceUtils.rotateToLandscape()
            ExpenseScreen.assertAmount("42.10")
            ExpenseScreen.assertDescription("Half-typed")
        }
    }

    @Test
    @Story("Backgrounding")
    @TmsLink("TC-503")
    @Severity(SeverityLevel.NORMAL)
    fun backgroundingTheApp_keepsTasks() = run {
        step("Add a task") { MainScreen.addTask("Still here after HOME") }
        step("Press HOME, wait, then return to the app") { DeviceUtils.backgroundAndReturn() }
        step("Task survived") {
            MainScreen.assertTaskListSize(1)
            MainScreen.assertTask(0, "Still here after HOME", "Open")
        }
    }
}
