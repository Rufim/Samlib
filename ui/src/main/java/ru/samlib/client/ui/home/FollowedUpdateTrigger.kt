package ru.samlib.client.ui.home

/**
 * Разовая проверка обновлений отслеживаемых (воркер физически в `:app`) — развязка `:ui` от WorkManager.
 * Результат приходит уведомлениями и пометками в списке «Отслеживаемые».
 */
fun interface FollowedUpdateTrigger {
    fun checkNow()
}
