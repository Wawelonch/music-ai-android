package com.musicai.assistant

import android.content.Context

object MusicCommandProcessor {
    fun execute(context: Context, rawCommand: String): String {
        val command = rawCommand.trim().lowercase()
        if (command.isBlank()) return "Напиши команду."
        return when {
            listOf("пауза", "поставь на паузу", "останови музыку", "выключи музыку").any { command.contains(it) } ->
                result(PlayerCommands.pause(context), "Пауза включена.")
            listOf("следующий", "следующая", "дальше", "переключи трек").any { command.contains(it) } ->
                result(PlayerCommands.next(context), "Переключаю на следующий трек.")
            listOf("предыдущий", "предыдущая", "назад", "прошлый трек").any { command.contains(it) } ->
                result(PlayerCommands.previous(context), "Переключаю на предыдущий трек.")
            listOf("что играет", "какой трек", "название песни", "кто поёт").any { command.contains(it) } ->
                PlayerCommands.currentTrack(context)
            command == "играй" || command == "продолжи" || command == "продолжай" || command == "возобнови музыку" || command == "включи музыку" ->
                result(PlayerCommands.play(context), "Возобновляю воспроизведение.")
            else ->
                "Пока доступны команды: «пауза», «продолжи», «следующий трек», «предыдущий трек», «что играет». Выбор исполнителя и фильтрация плейлистов ещё не реализованы."
        }
    }

    private fun result(success: Boolean, successMessage: String): String =
        if (success) successMessage else "Не удалось связаться с Яндекс Музыкой. Открой её и разреши Music AI доступ к уведомлениям."
}
