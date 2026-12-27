package com.musicai.assistant

import android.content.Context

object MusicCommandProcessor {
    private val pauseWords = listOf("пауза", "поставь на паузу", "приостанови", "останови музыку", "выключи музыку", "хватит играть", "замолчи", "стоп музыка")
    private val stopWords = listOf("останови плеер", "полностью останови", "останови воспроизведение")
    private val playWords = listOf("играй", "продолжи", "продолжай", "возобнови", "включи музыку", "запусти музыку", "сними с паузы", "поехали", "плей")
    private val nextWords = listOf("следующий", "следующая", "дальше", "след трек", "новую песню", "переключи", "вперед", "next")
    private val previousWords = listOf("предыдущий", "предыдущая", "назад", "прошлый трек", "пред трек", "верни песню", "previous")
    private val trackWords = listOf("что играет", "какой трек", "какая песня", "название песни", "кто поет", "исполнитель", "что за музыка", "что сейчас играет", "назови трек")
    private val helpWords = listOf("помощь", "команды", "список команд", "что ты умеешь", "как пользоваться", "что умеешь")
    private val shuffleWords = listOf("перемешай", "включи перемешивание", "случайный порядок", "выключи перемешивание", "шафл", "shuffle")
    private val repeatWords = listOf("повтор", "повторяй", "режим повтора", "повтор трека", "повтор плейлиста", "repeat")
    private val forwardWords = listOf("перемотай вперед", "перемотай вперед на 30 секунд", "вперед на 30 секунд", "пропусти 30 секунд")
    private val backWords = listOf("перемотай назад", "назад на 30 секунд", "вернись на 30 секунд")
    
    fun execute(context: Context, rawCommand: String): String {
        val command = normalize(rawCommand)
        if (command.isBlank()) return "Скажи или напиши команду — я помогу."
        return when {
            matches(command, helpWords) -> availableCommands()
            matches(command, shuffleWords) -> result(PlayerCommands.toggleShuffle(context), "🔀 Переключил режим перемешивания.", "Яндекс Музыка не предоставляет управление перемешиванием для текущего сеанса.")
            matches(command, repeatWords) -> result(PlayerCommands.cycleRepeat(context), "🔁 Переключил режим повтора.", "Управление повтором недоступно в текущем сеансе.")
            matches(command, forwardWords) -> result(PlayerCommands.seekBy(context, 30_000), "⏩ Перемотал на 30 секунд.", "Перемотка недоступна для текущего трека.")
            matches(command, backWords) -> result(PlayerCommands.seekBy(context, -30_000), "⏪ Вернул на 30 секунд назад.", "Перемотка недоступна для текущего трека.")
            matches(command, stopWords) -> result(PlayerCommands.stop(context), "⏹ Воспроизведение остановлено.", "Остановка недоступна в текущем сеансе.")
            matches(command, pauseWords) -> result(PlayerCommands.pause(context), "⏸ Музыка на паузе.", "Не удалось поставить музыку на паузу.")
            matches(command, nextWords) -> result(PlayerCommands.next(context), "⏭ Переключаю следующий трек.", "Следующий трек сейчас недоступен.")
            matches(command, previousWords) -> result(PlayerCommands.previous(context), "⏮ Возвращаю предыдущий трек.", "Предыдущий трек сейчас недоступен.")
            matches(command, trackWords) -> PlayerCommands.currentTrack(context)
            matches(command, playWords) -> result(PlayerCommands.play(context), "▶ Продолжаю воспроизведение.", "Не удалось продолжить воспроизведение.")
            extractSearchQuery(command) != null -> {
                val query = extractSearchQuery(command).orEmpty()
                if (PlayerCommands.searchAndPlay(context, query)) "🔎 Передал запрос «$query» в Яндекс Музыку. Начало воспроизведения зависит от поддержки голосового поиска приложением."
                else "Не удалось передать поиск в Яндекс Музыку. Убедись, что официальное приложение установлено."
            }
            else -> "Не понял команду «$rawCommand». Попробуй «дальше», «пауза», «перемешай», «повтор» или напиши «команды»."
        }
    }

    private fun extractSearchQuery(command: String): String? {
        val moods = mapOf("грустное" to "грустная музыка", "грустную" to "грустная музыка", "веселое" to "весёлая музыка", "веселую" to "весёлая музыка", "спокойное" to "спокойная музыка", "энергичное" to "энергичная музыка", "для тренировки" to "музыка для тренировки", "для сна" to "спокойная музыка для сна", "романтичное" to "романтичная музыка")
        moods[command]?.let { return it }
        val prefixes = listOf("включи песни ", "включи песню ", "включи треки ", "включи трек ", "включи исполнителя ", "включи артиста ", "найди ", "найди песню ", "найди исполнителя ", "поставь ", "вруби ")
        val prefix = prefixes.firstOrNull { command.startsWith(it) } ?: return null
        val query = command.removePrefix(prefix).trim()
        if (query.isBlank() || query in listOf("музыку", "плейлист", "что нибудь")) return null
        return query
    }
    fun availableCommands(): String = """КОМАНДЫ MUSIC AI

ПЛЕЕР
• «играй», «продолжи», «пауза»
• «дальше», «следующий трек», «назад»
• «останови воспроизведение»
• «перемотай вперед на 30 секунд», «назад на 30 секунд»
• «перемешай» — переключить shuffle
• «повтор» — цикл: выкл. → всё → один трек
• «включи песни Miyagi», «найди исполнителя …» — передать поиск в Яндекс Музыку
• «грустное», «спокойное», «для тренировки» — поиск по настроению

ИНФОРМАЦИЯ
• «что играет?», «кто поёт?»

ПОМОЩЬ
• «команды», «что ты умеешь?»

Примечание: расширенные действия выполняются только если их поддерживает активная MediaSession Яндекс Музыки.

ПОКА НЕ ПОДДЕРЖИВАЕТСЯ
Поиск по исполнителю и плейлистам, чтение лайков и истории, подбор похожих треков и музыкальных настроений. Для этого нет публичного доступа через Android MediaSession.
"""

    private fun normalize(value: String) = value.lowercase().replace('ё', 'е')
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun matches(command: String, phrases: List<String>): Boolean {
        if (phrases.any { phrase ->
            val candidate = normalize(phrase)
            command == candidate || command.contains(candidate) || (candidate.contains(command) && command.length >= 4)
        }) return true
        val words = command.split(" ").filter { it.length >= 3 }
        val vocabulary = phrases.flatMap { normalize(it).split(" ") }.filter { it.length >= 4 }.distinct()
        return words.any { word -> vocabulary.any { target ->
            kotlin.math.abs(word.length - target.length) <= 2 && editDistance(word, target) <= if (word.length >= 7) 2 else 1
        } }
    }

    private fun editDistance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val current = IntArray(b.length + 1); current[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                current[j + 1] = minOf(current[j] + 1, previous[j + 1] + 1, previous[j] + cost)
            }
            previous = current
        }
        return previous[b.length]
    }

    private fun result(ok: Boolean, success: String, unavailable: String) = if (ok) success else unavailable
}
