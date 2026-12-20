package com.insightsforgelabs.kharchai.domain

object CsvCodec {
    fun escape(value: Any?): String {
        var text = value?.toString().orEmpty()
        if (text.trimStart().startsWithAny("=", "+", "-", "@")) text = "'$text"
        if (text.any { it == '"' || it == ',' || it == '\n' || it == '\r' }) {
            return "\"${text.replace("\"", "\"\"")}\""
        }
        return text
    }

    private fun String.startsWithAny(vararg prefixes: String): Boolean = prefixes.any { startsWith(it) }
}
