package com.qa.taskexpense.tests

import com.qa.taskexpense.framework.BaseUiTest
import com.qa.taskexpense.framework.DeviceUtils
import com.qa.taskexpense.screens.ExpenseScreen
import com.qa.taskexpense.screens.MainScreen
import io.qameta.allure.kotlin.Description
import io.qameta.allure.kotlin.Epic
import io.qameta.allure.kotlin.Feature
import io.qameta.allure.kotlin.Severity
import io.qameta.allure.kotlin.SeverityLevel
import io.qameta.allure.kotlin.Story
import io.qameta.allure.kotlin.TmsLink
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runners.MethodSorters

/**
 * Сценарии runtime-разрешений. Без Test Orchestrator выданные разрешения сохраняются между тестами,
 * поэтому для каждого разрешения тест на ОТКАЗ идёт первым (сортировка по имени: `_1_` перед `_2_`):
 * после одного отказа Android всё ещё показывает диалог для теста на ВЫДАЧУ.
 * В обратном порядке диалог бы не появился. Запускать на чистой установке/AVD.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
@Epic("Task & Expense Tracker")
@Feature("Permissions")
class PermissionTest : BaseUiTest() {

    @Test
    @Story("Camera permission")
    @TmsLink("TC-401")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Выдача CAMERA в системном диалоге прикрепляет чек.")
    fun camera_2_allow_attachesReceipt() = run {
        step("Open expense form and tap Attach receipt") {
            MainScreen.openAddExpense()
            ExpenseScreen.tapAttachReceipt()
        }
        step("Allow CAMERA in the system dialog") { device.permissions.allowViaDialog() }
        step("Receipt is attached") { ExpenseScreen.assertReceiptStatus("Receipt attached") }
    }

    @Test
    @Story("Camera permission")
    @TmsLink("TC-402")
    @Severity(SeverityLevel.CRITICAL)
    fun camera_1_deny_showsMessageAndKeepsFormUsable() = run {
        step("Open expense form and tap Attach receipt") {
            MainScreen.openAddExpense()
            ExpenseScreen.tapAttachReceipt()
        }
        step("Deny CAMERA in the system dialog") { device.permissions.denyViaDialog() }
        step("App explains the denial and the form still works") {
            ExpenseScreen.assertReceiptStatus("Camera permission denied")
            ExpenseScreen.addExpense("3.00", "No receipt")
            MainScreen.assertExpenseCount("Expenses: 1")
        }
    }

    @Test
    @Story("Location permission")
    @TmsLink("TC-403")
    @Severity(SeverityLevel.NORMAL)
    fun location_2_allow_tagsExpense() = run {
        step("Open expense form and tap Tag location") {
            MainScreen.openAddExpense()
            ExpenseScreen.tapTagLocation()
        }
        step("Allow location in the system dialog") { DeviceUtils.allowForegroundPermission() }
        step("Location is tagged") { ExpenseScreen.assertLocationStatus("Location tagged") }
    }

    @Test
    @Story("Location permission")
    @TmsLink("TC-404")
    @Severity(SeverityLevel.NORMAL)
    fun location_1_deny_showsMessage() = run {
        step("Open expense form and tap Tag location") {
            MainScreen.openAddExpense()
            ExpenseScreen.tapTagLocation()
        }
        step("Deny location in the system dialog") { device.permissions.denyViaDialog() }
        step("App explains the denial") {
            ExpenseScreen.assertLocationStatus("Location permission denied")
        }
    }
}
