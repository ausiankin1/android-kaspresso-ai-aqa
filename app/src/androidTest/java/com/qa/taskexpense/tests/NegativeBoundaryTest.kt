package com.qa.taskexpense.tests

import com.qa.taskexpense.framework.BaseUiTest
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
@Feature("Validation")
class NegativeBoundaryTest : BaseUiTest() {

    // ---------------------------------------------------------------- название задачи

    @Test
    @Story("Task title validation")
    @TmsLink("TC-301")
    @Severity(SeverityLevel.CRITICAL)
    fun emptyTaskTitle_isRejected() = run {
        step("Submit an empty title") { MainScreen.addTask("") }
        step("Error is shown and nothing is added") {
            MainScreen.assertTaskError("Title is required")
            MainScreen.assertTaskListSize(0)
        }
    }

    @Test
    @Story("Task title validation")
    @TmsLink("TC-302")
    @Severity(SeverityLevel.NORMAL)
    fun taskTitleOfExactlyMaxLength_isAccepted() = run {
        val title = "x".repeat(50)
        step("Submit a 50-character title (upper boundary)") { MainScreen.addTask(title) }
        step("Task is created, no error") {
            MainScreen.assertNoTaskError()
            MainScreen.assertTaskListSize(1)
        }
    }

    @Test
    @Story("Task title validation")
    @TmsLink("TC-303")
    @Severity(SeverityLevel.NORMAL)
    fun taskTitleOneOverMaxLength_isRejected() = run {
        step("Submit a 51-character title (boundary + 1)") { MainScreen.addTask("x".repeat(51)) }
        step("Error is shown and nothing is added") {
            MainScreen.assertTaskError("Title too long (max 50)")
            MainScreen.assertTaskListSize(0)
        }
    }

    // ---------------------------------------------------------------- сумма расхода

    @Test
    @Story("Expense amount validation")
    @TmsLink("TC-304")
    @Severity(SeverityLevel.CRITICAL)
    fun emptyAmount_isRejected() = run {
        step("Save with empty amount") {
            MainScreen.openAddExpense()
            ExpenseScreen.save()
        }
        step("Error is shown, user stays on the form") {
            ExpenseScreen.assertAmountError("Amount is required")
            ExpenseScreen.assertStillOnScreen()
        }
    }

    @Test
    @Story("Expense amount validation")
    @TmsLink("TC-305")
    @Severity(SeverityLevel.NORMAL)
    fun zeroAmount_isRejected() = run {
        step("Save amount 0") {
            MainScreen.openAddExpense()
            ExpenseScreen.addExpense("0")
        }
        step("Error is shown") { ExpenseScreen.assertAmountError("Amount must be greater than 0") }
    }

    @Test
    @Story("Expense amount validation")
    @TmsLink("TC-306")
    @Severity(SeverityLevel.NORMAL)
    fun amountAtUpperLimit_isAccepted() = run {
        step("Save 1000000.00 (upper boundary)") {
            MainScreen.openAddExpense()
            ExpenseScreen.addExpense("1000000.00")
        }
        step("Expense is recorded") { MainScreen.assertExpenseCount("Expenses: 1") }
    }

    @Test
    @Story("Expense amount validation")
    @TmsLink("TC-307")
    @Severity(SeverityLevel.NORMAL)
    fun amountOneCentOverLimit_isRejected() = run {
        step("Save 1000000.01 (boundary + 1 cent)") {
            MainScreen.openAddExpense()
            ExpenseScreen.addExpense("1000000.01")
        }
        step("Error is shown") { ExpenseScreen.assertAmountError("Amount exceeds limit") }
    }

    @Test
    @Story("Expense amount validation")
    @TmsLink("TC-308")
    @Severity(SeverityLevel.MINOR)
    fun amountWithThreeDecimals_isRejected() = run {
        step("Save 0.001") {
            MainScreen.openAddExpense()
            ExpenseScreen.addExpense("0.001")
        }
        step("Error is shown") { ExpenseScreen.assertAmountError("Max 2 decimal places") }
    }
}
