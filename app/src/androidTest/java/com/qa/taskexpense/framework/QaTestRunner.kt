package com.qa.taskexpense.framework

import android.Manifest
import android.os.Bundle
import android.os.Environment
import io.qameta.allure.android.AllureAndroidLifecycle
import io.qameta.allure.android.runners.AllureAndroidJUnitRunner
import io.qameta.allure.kotlin.FileSystemResultsWriter
import java.io.File

/**
 * Instrumentation runner = раннер Allure (регистрирует Allure RunListener, поэтому каждый JUnit-тест
 * становится результатом Allure) + выдача приложению доступа к хранилищу.
 *
 * Зачем: allure-kotlin пишет в /sdcard/allure-results. Разрешение выдаётся при старте instrumentation-процесса
 * (до того как Allure откроет папку результатов), чтобы не зависеть от настройки через adb.
 *
 * API 30+ (scoped storage) дополнительно требует (см. scripts/ci-run-tests.sh):
 *   adb shell appops set --uid com.qa.taskexpense MANAGE_EXTERNAL_STORAGE allow
 */
class QaTestRunner : AllureAndroidJUnitRunner() {

    override fun onCreate(arguments: Bundle) {
        grantStoragePermissions()
        super.onCreate(arguments)
    }

    // По умолчанию allure-kotlin пишет в приватный files/ приложения, а Gradle удаляет APK после прогона
    // вместе с результатами. Поэтому пишем в общее хранилище: /sdcard/allure-results.
    @Suppress("DEPRECATION")
    override fun createAllureAndroidLifecycle(): AllureAndroidLifecycle =
        AllureAndroidLifecycle(
            FileSystemResultsWriter { File(Environment.getExternalStorageDirectory(), "allure-results") }
        )

    private fun grantStoragePermissions() {
        val pkg = targetContext.packageName
        listOf(
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE,
        ).forEach { permission ->
            runCatching {
                // Поток нужно вычитать до конца, иначе shell-команда может не завершиться.
                uiAutomation.executeShellCommand("pm grant $pkg $permission").use { pfd ->
                    java.io.FileInputStream(pfd.fileDescriptor).use { it.readBytes() }
                }
            }
        }
    }
}
