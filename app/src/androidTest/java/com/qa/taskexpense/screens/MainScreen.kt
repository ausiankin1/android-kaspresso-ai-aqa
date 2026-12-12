package com.qa.taskexpense.screens

import android.view.View
import io.github.kakaocup.kakao.edit.KEditText
import io.github.kakaocup.kakao.recycler.KRecyclerItem
import io.github.kakaocup.kakao.recycler.KRecyclerView
import io.github.kakaocup.kakao.text.KButton
import io.github.kakaocup.kakao.text.KTextView
import com.qa.taskexpense.R
import com.qa.taskexpense.ui.MainActivity
import io.qameta.allure.kotlin.Step
import org.hamcrest.Matcher

/** Одна строка списка задач. */
class TaskItem(parent: Matcher<View>) : KRecyclerItem<TaskItem>(parent) {
    val title = KTextView(parent) { withId(R.id.tvItemTitle) }
    val status = KTextView(parent) { withId(R.id.tvItemStatus) }
    val toggle = KButton(parent) { withId(R.id.btnToggle) }
    val delete = KButton(parent) { withId(R.id.btnDelete) }
}

object MainScreen : AppScreen<MainScreen>() {
    override val layoutId: Int? = R.layout.activity_main
    override val viewClass: Class<*>? = MainActivity::class.java

    private val taskInput = KEditText { withId(R.id.etTaskTitle) }
    private val addTaskButton = KButton { withId(R.id.btnAddTask) }
    private val taskError = KTextView { withId(R.id.tvTaskError) }
    private val taskCount = KTextView { withId(R.id.tvTaskCount) }
    private val taskList = KRecyclerView({ withId(R.id.rvTasks) }, { itemType(::TaskItem) })
    private val expenseCount = KTextView { withId(R.id.tvExpenseCount) }
    private val expenseTotal = KTextView { withId(R.id.tvExpenseTotal) }
    private val addExpenseButton = KButton { withId(R.id.btnAddExpense) }
    private val syncButton = KButton { withId(R.id.btnSync) }
    private val syncStatus = KTextView { withId(R.id.tvSyncStatus) }
    private val tip = KTextView { withId(R.id.tvTip) }

    // ------------------------------------------------------------------ действия

    @Step("Add task")
    fun addTask(title: String) = allureStep("Add task \"$title\"") {
        taskInput.replaceText(title)
        addTaskButton.click()
    }

    @Step("Toggle task by position")
    fun toggleTask(position: Int) = allureStep("Toggle task at position $position") {
        taskList.childAt<TaskItem>(position) { toggle.click() }
    }

    @Step("Delete task by position")
    fun deleteTask(position: Int) = allureStep("Delete task at position $position") {
        taskList.childAt<TaskItem>(position) { delete.click() }
    }

    @Step("Open the Add expense screen")
    fun openAddExpense() = allureStep("Open the Add expense screen") {
        addExpenseButton.scrollTo()
        addExpenseButton.click()
    }

    @Step("Tap Sync")
    fun sync() = allureStep("Tap Sync") {
        syncButton.scrollTo()
        syncButton.click()
    }

    // ------------------------------------------------------------------ проверки

    @Step("Task list has N items")
    fun assertTaskListSize(size: Int) = allureStep("Task list contains $size item(s)") {
        taskList.hasSize(size)
    }

    @Step("Task at position has title and status")
    fun assertTask(position: Int, title: String, status: String) =
        allureStep("Task #$position is \"$title\" with status \"$status\"") {
            taskList.childAt<TaskItem>(position) {
                this.title.hasText(title)
                this.status.hasText(status)
            }
        }

    fun assertTaskCounter(text: String) = allureStep("Task counter reads \"$text\"") {
        taskCount.hasText(text)
    }

    fun assertTaskError(message: String) = allureStep("Task error \"$message\" is shown") {
        taskError.isVisible()
        taskError.hasText(message)
    }

    fun assertNoTaskError() = allureStep("No task error is shown") { taskError.isGone() }

    fun assertExpenseCount(text: String) = allureStep("Expense counter reads \"$text\"") {
        expenseCount.hasText(text)
    }

    fun assertExpenseTotal(text: String) = allureStep("Expense total reads \"$text\"") {
        expenseTotal.hasText(text)
    }

    fun assertSyncStatus(text: String) = allureStep("Sync status reads \"$text\"") {
        syncStatus.hasText(text)
    }

    fun assertTipVisible() = allureStep("Tip banner is visible") { tip.isVisible() }
}
