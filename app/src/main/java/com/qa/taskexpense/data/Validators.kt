package com.qa.taskexpense.data

import java.math.BigDecimal

/** Правила валидации; точные тексты сообщений проверяет NegativeBoundaryTest. */
object Validators {
    const val MAX_TITLE_LENGTH = 50
    val MAX_AMOUNT: BigDecimal = BigDecimal("1000000.00")

    /** @return текст ошибки или null, если значение корректно */
    fun taskTitleError(title: String): String? = when {
        title.isBlank() -> "Title is required"
        title.length > MAX_TITLE_LENGTH -> "Title too long (max $MAX_TITLE_LENGTH)"
        else -> null
    }

    /** @return Pair(сумма, null) или Pair(null, ошибка) */
    fun parseAmount(raw: String): Pair<BigDecimal?, String?> {
        val text = raw.trim()
        if (text.isEmpty()) return null to "Amount is required"
        val value = text.toBigDecimalOrNull() ?: return null to "Amount is not a number"
        return when {
            value.stripTrailingZeros().scale() > 2 -> null to "Max 2 decimal places"
            value.signum() <= 0 -> null to "Amount must be greater than 0"
            value > MAX_AMOUNT -> null to "Amount exceeds limit"
            else -> value to null
        }
    }
}
