package com.qa.taskexpense.screens

import io.github.kakaocup.kakao.edit.KEditText
import io.github.kakaocup.kakao.text.KButton
import io.github.kakaocup.kakao.text.KTextView
import com.qa.taskexpense.R
import com.qa.taskexpense.ui.ExpenseActivity
import io.qameta.allure.kotlin.Step

object ExpenseScreen : AppScreen<ExpenseScreen>() {
    override val layoutId: Int? = R.layout.activity_expense
    override val viewClass: Class<*>? = ExpenseActivity::class.java

    private val amountInput = KEditText { withId(R.id.etAmount) }
    private val descriptionInput = KEditText { withId(R.id.etDescription) }
    private val attachReceiptButton = KButton { withId(R.id.btnAttachReceipt) }
    private val receiptStatus = KTextView { withId(R.id.tvReceiptStatus) }
    private val tagLocationButton = KButton { withId(R.id.btnTagLocation) }
    private val locationStatus = KTextView { withId(R.id.tvLocationStatus) }
    private val amountError = KTextView { withId(R.id.tvAmountError) }
    private val saveButton = KButton { withId(R.id.btnSaveExpense) }

    // ------------------------------------------------------------------ действия

    @Step("Fill and save expense")
    fun addExpense(amount: String, description: String = "") =
        allureStep("Save expense amount=\"$amount\" description=\"$description\"") {
            enterAmount(amount)
            if (description.isNotEmpty()) descriptionInput.replaceText(description)
            save()
        }

    fun enterAmount(amount: String) = allureStep("Enter amount \"$amount\"") {
        amountInput.replaceText(amount)
    }

    fun enterDescription(text: String) = allureStep("Enter description \"$text\"") {
        descriptionInput.replaceText(text)
    }

    fun save() = allureStep("Tap Save expense") {
        saveButton.scrollTo()
        saveButton.click()
    }

    fun tapAttachReceipt() = allureStep("Tap Attach receipt") {
        attachReceiptButton.scrollTo()
        attachReceiptButton.click()
    }

    fun tapTagLocation() = allureStep("Tap Tag location") {
        tagLocationButton.scrollTo()
        tagLocationButton.click()
    }

    // ------------------------------------------------------------------ проверки

    fun assertAmountError(message: String) = allureStep("Amount error \"$message\" is shown") {
        amountError.isVisible()
        amountError.hasText(message)
    }

    fun assertAmount(text: String) = allureStep("Amount field holds \"$text\"") {
        amountInput.hasText(text)
    }

    fun assertDescription(text: String) = allureStep("Description field holds \"$text\"") {
        descriptionInput.hasText(text)
    }

    fun assertReceiptStatus(text: String) = allureStep("Receipt status reads \"$text\"") {
        receiptStatus.hasText(text)
    }

    fun assertLocationStatus(text: String) = allureStep("Location status reads \"$text\"") {
        locationStatus.hasText(text)
    }

    fun assertStillOnScreen() = allureStep("Expense form is still displayed") {
        saveButton.isDisplayed()
    }
}
