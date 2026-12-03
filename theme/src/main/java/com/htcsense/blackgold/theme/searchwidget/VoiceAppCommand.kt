package com.htcsense.blackgold.theme.searchwidget

import java.util.Locale

internal object VoiceAppCommand {
    private val launch = Regex(
        "^(?:пожалуйста[,\\s]+)?(?:запусти(?:те)?|открой(?:те)?|включи(?:те)?|open|launch)\\s+" +
            "(?:(?:приложение|app)\\s+)?(.+)$",
        RegexOption.IGNORE_CASE,
    )
    private val politeness = Regex("[,\\s]+(?:пожалуйста|please)$", RegexOption.IGNORE_CASE)
    private val maps = setOf("2гис", "2gis", "двагис", "тугис", "двугис", "doublegis")
    private val calculator = setOf("калькулятор", "calculator")
    private val calculatorPackages = setOf("com.miui.calculator", "com.google.android.calculator", "com.android.calculator2")
    private val settings = setOf("настройки", "settings", "настройкителефона")

    enum class SystemApp { CALCULATOR, SETTINGS }

    fun target(phrase: String): String? = launch.matchEntire(phrase.trim())?.groupValues?.get(1)
        ?.trimEnd('.', '!', '?')
        ?.replace(politeness, "")
        ?.trim(' ', '«', '»', '"', '“', '”')
        ?.takeIf { key(it).isNotEmpty() }

    fun systemApp(query: String): SystemApp? = when (key(query)) {
        in calculator -> SystemApp.CALCULATOR
        in settings -> SystemApp.SETTINGS
        else -> null
    }

    fun rank(query: String, activityLabel: String, appLabel: String, packageName: String): Int? {
        val needle = key(query)
        if (needle.isEmpty()) return null
        val labels = listOf(key(activityLabel), key(appLabel))
        val knownAlias = when (needle) {
            in maps -> packageName == "ru.dublgis.dgismobile"
            in calculator -> packageName in calculatorPackages
            in settings -> packageName == "com.android.settings"
            else -> false
        }
        return when {
            needle in labels || knownAlias -> 0
            labels.any { it.startsWith(needle) } -> 1
            labels.any { it.contains(needle) } -> 2
            else -> null
        }
    }

    private fun key(value: String): String = value.lowercase(Locale.ROOT)
        .replace('ё', 'е').filter { it.isLetterOrDigit() }
}
