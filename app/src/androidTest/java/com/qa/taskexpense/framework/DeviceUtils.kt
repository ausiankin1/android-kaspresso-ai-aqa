package com.qa.taskexpense.framework

import android.content.Context
import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

/** Тонкая обёртка над UiAutomator для действий, о которых Screen Object знать не должен. */
object DeviceUtils {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    val ui: UiDevice get() = UiDevice.getInstance(instrumentation)
    private val context: Context get() = instrumentation.targetContext

    /** Нажимает "Разрешить" в диалоге геолокации: на API 29+ это кнопка "только во время использования". */
    fun allowForegroundPermission(timeoutMs: Long = 5_000) {
        val allow = Pattern.compile(".*:id/permission_allow(_foreground_only)?_button")
        val button = ui.wait(Until.findObject(By.res(allow)), timeoutMs)
        checkNotNull(button) { "Permission dialog with an Allow button did not appear" }.click()
        ui.waitForIdle()
    }

    fun rotateToLandscape() {
        ui.unfreezeRotation()
        ui.setOrientationLeft()
        ui.waitForIdle()
    }

    fun rotateToPortrait() {
        ui.setOrientationNatural()
        ui.waitForIdle()
    }

    fun restoreOrientation() {
        runCatching {
            ui.setOrientationNatural()
            ui.unfreezeRotation()
        }
    }

    /** Сворачивает приложение (HOME) и возвращает ту же задачу на передний план. */
    fun backgroundAndReturn(backgroundMs: Long = 1_500) {
        ui.pressHome()
        Thread.sleep(backgroundMs)
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        context.startActivity(launch)
        ui.waitForIdle()
    }

    /** Выполняется от имени shell, поэтому, в отличие от Runtime.exec("logcat"), видит все процессы. */
    fun logcat(lines: Int = 2_000): String =
        ui.executeShellCommand("logcat -d -v threadtime -t $lines")
}
