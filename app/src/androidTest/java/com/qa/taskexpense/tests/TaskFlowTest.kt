package com.qa.taskexpense.tests

import com.qa.taskexpense.framework.BaseUiTest
import com.qa.taskexpense.screens.MainScreen
import io.qameta.allure.kotlin.Description
import io.qameta.allure.kotlin.Epic
import io.qameta.allure.kotlin.Feature
import io.qameta.allure.kotlin.Severity
import io.qameta.allure.kotlin.SeverityLevel
import io.qameta.allure.kotlin.Story
import io.qameta.allure.kotlin.TmsLink
import org.junit.Test

@Epic("Task & Expense Tracker")
@Feature("Tasks")
class TaskFlowTest : BaseUiTest() {

    @Test
    @Story("Create a task")
    @TmsLink("TC-101")
    @Severity(SeverityLevel.BLOCKER)
    @Description("Корректное название создаёт открытую задачу в списке.")
    fun addTask_appearsInList() = run {
        step("Add task 'Buy milk'") { MainScreen.addTask("Buy milk") }
        step("Task is listed as Open") {
            MainScreen.assertTaskListSize(1)
            MainScreen.assertTask(0, "Buy milk", "Open")
            MainScreen.assertTaskCounter("Tasks: 1 (0 done)")
        }
    }

    @Test
    @Story("Create a task")
    @TmsLink("TC-102")
    @Severity(SeverityLevel.NORMAL)
    fun addMultipleTasks_updatesCounter() = run {
        step("Add three tasks") {
            MainScreen.addTask("One")
            MainScreen.addTask("Two")
            MainScreen.addTask("Three")
        }
        step("List and counter reflect all of them, in insertion order") {
            MainScreen.assertTaskListSize(3)
            MainScreen.assertTask(0, "One", "Open")
            MainScreen.assertTask(2, "Three", "Open")
            MainScreen.assertTaskCounter("Tasks: 3 (0 done)")
        }
    }

    @Test
    @Story("Complete a task")
    @TmsLink("TC-103")
    @Severity(SeverityLevel.CRITICAL)
    fun toggleTask_marksItDoneAndBack() = run {
        step("Add task and mark it done") {
            MainScreen.addTask("Pay rent")
            MainScreen.toggleTask(0)
        }
        step("Task is Done and counter shows 1 done") {
            MainScreen.assertTask(0, "Pay rent", "Done")
            MainScreen.assertTaskCounter("Tasks: 1 (1 done)")
        }
        step("Toggle again: task re-opens") {
            MainScreen.toggleTask(0)
            MainScreen.assertTask(0, "Pay rent", "Open")
        }
    }

    @Test
    @Story("Delete a task")
    @TmsLink("TC-104")
    @Severity(SeverityLevel.NORMAL)
    fun deleteTask_removesItFromList() = run {
        step("Add two tasks and delete the first") {
            MainScreen.addTask("Keep me")
            MainScreen.addTask("Delete me")
            MainScreen.deleteTask(1)
        }
        step("Only the remaining task is listed") {
            MainScreen.assertTaskListSize(1)
            MainScreen.assertTask(0, "Keep me", "Open")
            MainScreen.assertTaskCounter("Tasks: 1 (0 done)")
        }
    }
}
