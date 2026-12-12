package com.qa.taskexpense.tests

import com.qa.taskexpense.framework.BaseUiTest
import com.qa.taskexpense.screens.ExpenseScreen
import com.qa.taskexpense.screens.MainScreen
import io.qameta.allure.kotlin.Description
import io.qameta.allure.kotlin.Epic
import io.qameta.allure.kotlin.Feature
import io.qameta.allure.kotlin.Issue
import io.qameta.allure.kotlin.Severity
import io.qameta.allure.kotlin.SeverityLevel
import io.qameta.allure.kotlin.Story
import io.qameta.allure.kotlin.TmsLink
import org.junit.Test

@Epic("Task & Expense Tracker")
@Feature("Expenses")
class ExpenseFlowTest : BaseUiTest() {

    @Test
    @Story("Record an expense")
    @TmsLink("TC-201")
    @Severity(SeverityLevel.BLOCKER)
    fun addWholeNumberExpenses_updatesCountAndTotal() = run {
        step("Add expenses 20 and 5") {
            MainScreen.openAddExpense()
            ExpenseScreen.addExpense("20", "Lunch")
            MainScreen.openAddExpense()
            ExpenseScreen.addExpense("5", "Coffee")
        }
        step("Counter and total are correct") {
            MainScreen.assertExpenseCount("Expenses: 2")
            MainScreen.assertExpenseTotal("Total: $25.00")
        }
    }

    /**
     * ОЖИДАЕМО ПАДАЕТ — продуктовый дефект BUG-4711 (см. Repository.totalExpenses): суммы обрезаются
     * до целых перед сложением, поэтому в UI видно $15.00 вместо $16.49.
     * Оставлен в наборе намеренно, чтобы показать разбор падений (скриншот + logcat +
     * автоматическая классификация первопричины как PRODUCT_BUG).
     */
    @Test
    @Story("Record an expense")
    @TmsLink("TC-202")
    @Issue("BUG-4711")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Сумма дробных значений должна быть точной до цента. ИЗВЕСТНОЕ ПАДЕНИЕ: BUG-4711.")
    fun addDecimalExpenses_totalIsExact() = run {
        step("Add expenses 10.99 and 5.50") {
            MainScreen.openAddExpense()
            ExpenseScreen.addExpense("10.99", "Dinner")
            MainScreen.openAddExpense()
            ExpenseScreen.addExpense("5.50", "Taxi")
        }
        step("Total is 16.49") {
            MainScreen.assertExpenseCount("Expenses: 2")
            MainScreen.assertExpenseTotal("Total: $16.49")
        }
    }
}
