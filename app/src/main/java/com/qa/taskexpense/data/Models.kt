package com.qa.taskexpense.data

import java.math.BigDecimal

data class Task(val id: Long, val title: String, val done: Boolean = false)

data class Expense(
    val id: Long,
    val amount: BigDecimal,
    val description: String,
    val hasReceipt: Boolean,
    val hasLocation: Boolean,
)
