package com.musicai.assistant

import android.content.Context

object MusicCommandProcessor {
    private val pauseWords = listOf("пауза", "поставь на паузу", "приостанови", "останови музыку", "выключи музыку", "хватит играть", "замолчи", "стоп музыка", "остановись")
    private val playWords = listOf("играй", "продолжи", "продолжай", "возобнови", "включи музыку", "запусти музыку", "сними с паузы", "поехали", "плей")
    private val nextWords = listOf("следующий", "следующая", "дальше", "след трек", "новую песню", "переключи", "вперед", "вперёд", "next")
    private val previousWords = listOf("предыдущий", "предыдущая", "назад", "прошлый трек", "пред трек", "верни песню", "предыдущую песню", "previous")
    private val trackWords = listOf("что играет", "какой трек", "какая песня", "название песни", "кто поет", "кто поёт", "исполнитель", "что за музыка", "что сейчас играет", "назови трек")
    private val helpWords = listOf("помощь", "команды", "список команд", "что ты умеешь", "как пользоваться", "что умеешь")

    fun execute(context: Context, rawCommand: String): String {
        val command = normalize(rawCommand)
        if (command.isBlank()) return "Скажи или напиши команду — я помогу."
        return when {
            matches(command, helpWords) -> availableCommands()
            matches(command, pauseWords) -> result(PlayerCommands.pause(context), "⏸ Музыка на паузе.")
            matches(command, nextWords) -> result(PlayerCommands.next(context), "⏭ Переключаю следующий трек.")
            matches(command, previousWords) -> result(PlayerCommands.previous(context), "⏮ Возвращаю предыдущий трек.")
            matches(command, trackWords) -> PlayerCommands.currentTrack(context)
            matches(command, playWords) -> result(PlayerCommands.play(context), "▶ Продолжаю воспроизведение.")
            else -> "Не совсем понял команду «$rawCommand». Попробуй сказать короче или другими словами. Например: «дальше», «поставь на паузу», «вруби музыку», «кто поёт?». Напиши «команды», чтобы увидеть весь список."
        }
    }

    fun availableCommands(): String = """КОМАНДЫ MUSIC AI

ВОСПРОИЗВЕДЕНИЕ
• «включи», «играй», «продолжи», «сними с паузы»
• «пауза», «стоп», «останови музыку»
• «дальше», «следующий трек», «переключи песню»
• «назад», «предыдущий трек», «верни прошлую песню»

ИНФОРМАЦИЯ
• «что играет?», «что за песня?»
• «кто поёт?», «назови исполнителя»

ПОМОЩЬ
• «помощь», «команды», «что ты умеешь?»

ПАНЕЛЬ
• Кнопка «Убрать» полностью закрывает плавающий виджет.
• Чтобы открыть снова, запусти панель из Music AI.

Можно говорить свободно и использовать короткие фразы. Распознавание опечаток и близких формулировок включено.

ПОКА НЕ ПОДДЕРЖИВАЕТСЯ
Поиск по исполнителю, выбор песен из плейлиста, похожие треки и фильтрация музыки — будут добавлены позже."""

    private fun normalize(value: String): String = value.lowercase()
        .replace('ё', 'е')
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun matches(command: String, phrases: List<String>): Boolean {
        if (phrases.any { phrase ->
                val candidate = normalize(phrase)
                command == candidate || command.contains(candidate) || candidate.contains(command) && command.length >= 4
            }) return true

        val words = command.split(" ").filter { it.length >= 3 }
        val vocabulary = phrases.flatMap { normalize(it).split(" ") }.filter { it.length >= 4 }.distinct()
        return words.any { word ->
            vocabulary.any { target ->
                if (kotlin.math.abs(word.length - target.length) > 2) false
                else editDistance(word, target) <= if (word.length >= 7) 2 else 1
            }
        }
    }

    private fun editDistance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val current = IntArray(b.length + 1)
            current[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                current[j + 1] = minOf(current[j] + 1, previous[j + 1] + 1, previous[j] + cost)
            }
            previous = current
        }
        return previous[b.length]
    }

    private fun result(success: Boolean, successMessage: String): String =
        if (success) successMessage else "Не удалось связаться с Яндекс Музыкой. Открой её и проверь доступ Music AI к уведомлениям."
}
