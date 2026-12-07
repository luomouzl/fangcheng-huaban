package com.funcgraph.app.math

object SymbolCodec {
    val symbols: Map<String, String> = linkedMapOf(
        "π" to "PI", "√" to "SQ", "²" to "P2", "³" to "P3",
        "×" to "MU", "÷" to "DV", "−" to "MI", "≤" to "LE",
        "≥" to "GE", "≠" to "NE", "°" to "DG", "θ" to "TH", "∛" to "CR", "·" to "DT"
    )
    private val codes = symbols.entries.associate { it.value to it.key }
    private val pattern = Regex("[#＃]([a-zA-Z0-9]{2})[#＃]")

    data class Decoded(val text: String, val offsets: IntArray) {
        fun offset(original: Int): Int = offsets[original.coerceIn(offsets.indices)]
    }

    fun encode(text: String): String = buildString {
        for (char in text) {
            val code = symbols[char.toString()]
            if (code == null) append(char) else append("#").append(code).append("#")
        }
    }

    fun decode(text: String): String = decodeWithOffsets(text).text

    /** 偏移映射可同时修正输入框光标和选区。 */
    fun decodeWithOffsets(text: String): Decoded {
        val offsets = IntArray(text.length + 1)
        val output = StringBuilder(text.length)
        var index = 0
        for (match in pattern.findAll(text)) {
            val symbol = codes[match.groupValues[1].uppercase()] ?: continue
            while (index < match.range.first) {
                offsets[index] = output.length
                output.append(text[index++])
            }
            offsets[index++] = output.length
            output.append(symbol)
            while (index <= match.range.last) offsets[index++] = output.length
        }
        while (index < text.length) {
            offsets[index] = output.length
            output.append(text[index++])
        }
        offsets[index] = output.length
        return Decoded(output.toString(), offsets)
    }
}
