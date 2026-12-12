package com.qa.taskexpense.framework

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import io.qameta.allure.kotlin.Allure
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.ByteArrayInputStream
import java.io.File

/**
 * Прикладывает к результату Allure скриншот и дамп logcat, когда тест падает.
 *
 * Должен быть САМЫМ ВНУТРЕННИМ правилом (см. RuleChain в BaseUiTest): тогда на момент вызова [failed]
 * Activity ещё на экране, иначе на скриншоте окажется лаунчер.
 */
class AllureFailureWatcher : TestWatcher() {

    override fun failed(e: Throwable, description: Description) {
        attachScreenshot(description)
        attachLogcat()
    }

    private fun attachScreenshot(description: Description) {
        runCatching {
            val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
            val file = File(dir, "fail_${description.methodName}_${System.currentTimeMillis()}.png")
            if (DeviceUtils.ui.takeScreenshot(file)) {
                file.inputStream().use {
                    Allure.attachment("Screenshot on failure", it, "image/png", "png")
                }
            }
            file.delete()
        }.onFailure { Log.w(TAG, "Could not attach screenshot", it) }
    }

    private fun attachLogcat() {
        runCatching {
            val log = DeviceUtils.logcat()
            Allure.attachment(
                "logcat (adb logcat -d -t 2000)",
                ByteArrayInputStream(log.toByteArray()),
                "text/plain",
                "txt",
            )
        }.onFailure { Log.w(TAG, "Could not attach logcat", it) }
    }

    private companion object {
        const val TAG = "AllureFailureWatcher"
    }
}
