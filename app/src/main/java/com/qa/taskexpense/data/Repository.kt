package com.qa.taskexpense.data

import java.math.BigDecimal

/** Хранилище в памяти: достаточно, чтобы пережить поворот экрана и сворачивание. */
object Repository {
    private val tasks = mutableListOf<Task>()
    private val expenses = mutableListOf<Expense>()
    private var nextId = 1L

    @Synchronized
    fun tasks(): List<Task> = tasks.toList()

    @Synchronized
    fun expenses(): List<Expense> = expenses.toList()

    @Synchronized
    fun addTask(title: String): Task = Task(nextId++, title).also { tasks += it }

    /** Для синхронизации: пропускает уже существующие названия. Возвращает число реально добавленных. */
    @Synchronized
    fun importTasks(titles: List<String>): Int {
        var added = 0
        titles.forEach { t ->
            if (tasks.none { it.title == t }) {
                addTask(t)
                added++
            }
        }
        return added
    }

    @Synchronized
    fun toggleTask(id: Long) {
        val i = tasks.indexOfFirst { it.id == id }
        if (i >= 0) tasks[i] = tasks[i].copy(done = !tasks[i].done)
    }

    @Synchronized
    fun deleteTask(id: Long) {
        tasks.removeAll { it.id == id }
    }

    @Synchronized
    fun addExpense(amount: BigDecimal, description: String, receipt: Boolean, location: Boolean) {
        expenses += Expense(nextId++, amount, description, receipt, location)
    }

    /**
     * НАМЕРЕННЫЙ ДЕФЕКТ (BUG-4711): каждая сумма обрезается до целых перед сложением,
     * поэтому 10.99 + 5.50 показывается как 15.00 вместо 16.49.
     * На нём построен намеренно падающий тест ExpenseFlowTest.addDecimalExpenses_totalIsExact.
     */
    @Synchronized
    fun totalExpenses(): BigDecimal =
        expenses.fold(BigDecimal.ZERO) { acc, e -> acc + BigDecimal(e.amount.toInt()) }

    @Synchronized
    fun clear() {
        tasks.clear()
        expenses.clear()
        nextId = 1L
    }
}
