package com.qa.taskexpense.screens

import com.kaspersky.kaspresso.screens.KScreen
import io.qameta.allure.kotlin.Allure

/**
 * Базовый Screen Object (Page Object для Kaspresso/Kakao).
 *
 * Правила архитектуры:
 *  1. Тесты не обращаются к Kakao-элементам напрямую, а вызывают говорящие методы экранов.
 *  2. В экранах нет бизнес-ожиданий (ожидаемые значения передаёт тест);
 *     экран знает только, *как* прочитать и проверить UI.
 *  3. Каждое публичное действие и проверка — шаг Allure, поэтому отчёт читается как ручной тест-кейс.
 *
 * Про @Step: аннотация `@Step` из allure-kotlin вплетается только на JVM (AspectJ). На Android она остаётся
 * декларативной документацией, а шаг в рантайме создаётся явно через [allureStep] без обработки байткода.
 */
abstract class AppScreen<T : AppScreen<T>> : KScreen<T>() {

    protected fun <R> allureStep(name: String, block: () -> R): R =
        Allure.step(name) { block() }
}
