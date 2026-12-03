package ru.samlib.client.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Генерация baseline-профиля: запуск, лента «Новинки», открытие и прокрутка произведения.
 * Запуск: ./gradlew :app:generateBaselineProfile (устройство с Android 13–16 и сетью).
 * На Android 37+ и прошивках ZTE/Nubia — baselineprofile/collect-with-root.sh.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() =
        rule.collect(packageName = TARGET_PACKAGE, includeInStartupProfile = true) {
            pressHome()
            // startActivityAndWait() падает на прошивках без framestats (ZTE/Nubia) — запускаем через am start -W.
            device.executeShellCommand("am start -W -n $TARGET_PACKAGE/$MAIN_ACTIVITY")
            device.wait(Until.hasObject(By.textContains(LIST_ITEM_MARK)), TIMEOUT_MS)
            device.waitForIdle()

            retrying { flingScrollable(Direction.DOWN) }
            retrying { flingScrollable(Direction.UP) }

            val opened =
                retrying {
                    device.findObject(By.textContains(LIST_ITEM_MARK))?.click() != null
                } == true
            if (opened && device.wait(Until.hasObject(By.desc(READER_SEARCH)), TIMEOUT_MS)) {
                device.waitForIdle()
                retrying { flingScrollable(Direction.DOWN) }
                device.pressBack()
                device.wait(Until.hasObject(By.textContains(LIST_ITEM_MARK)), TIMEOUT_MS)
            }
        }

    private fun MacrobenchmarkScope.flingScrollable(direction: Direction) {
        val target = device.findObject(By.scrollable(true)) ?: return
        target.setGestureMargin(device.displayWidth / 5)
        target.fling(direction)
        device.waitForIdle()
    }

    private fun <T> retrying(block: () -> T): T? {
        repeat(ATTEMPTS) {
            try {
                return block()
            } catch (_: StaleObjectException) {
                Thread.sleep(RETRY_DELAY_MS)
            }
        }
        return null
    }

    private companion object {
        const val TARGET_PACKAGE = "ru.samlib.client.bp"
        const val MAIN_ACTIVITY = "ru.samlib.client.MainActivity"
        const val LIST_ITEM_MARK = "k • "
        const val READER_SEARCH = "Поиск по книге"
        const val TIMEOUT_MS = 20_000L
        const val ATTEMPTS = 3
        const val RETRY_DELAY_MS = 500L
    }
}
