package com.funcgraph.app.math

import java.math.BigInteger

object ChineseConverter {
    private const val digits = "零〇一二两三四五六七八九十百千万亿廿"
    private const val scalar = "[0-9]+(?:\\.[0-9]+)?"
    private const val atom = "(?:\\([^()]*\\)|(?:(?<![a-zA-Z0-9πθ²³)])[−-])?(?:$scalar|[a-zA-Zπθ]))"

    private val dictionary = linkedMapOf(
        "大于等于" to "≥", "小于等于" to "≤", "不等于" to "≠",
        "加上" to "+", "减去" to "−", "乘以" to "×", "除以" to "÷",
        "等于" to "=", "大于" to ">", "小于" to "<",
        "加" to "+", "减" to "−", "乘" to "×", "除" to "÷", "负" to "−",
        "圆周率" to "π", "半径" to "r", "派" to "π",
        "自然对数" to "ln", "对数" to "log", "正弦" to "sin", "余弦" to "cos", "正切" to "tan",
        "立方根" to "∛", "开平方" to "√", "根号" to "√", "开方" to "√",
        "左括号" to "(", "右括号" to ")", "点" to ".", "度" to "°"
    )

    fun convert(input: String): String {
        var value = SymbolCodec.decode(input).replace(Regex("[\\t\\p{Zs}]+"), "")
        // 保留「百分之」关键字，并优先替换明确的左右括号。
        value = value.replace(Regex("(?!百分之)[$digits]+(?:点[零〇一二两三四五六七八九]+)?")) { number(it.value) }
        for ((keyword, replacement) in dictionary) value = value.replace(keyword, replacement)
        value = value.replace(Regex("括号([^括号]+)括号")) { "(${it.groupValues[1]})" }
        value = value.replace(Regex("百分之($scalar)")) { "${it.groupValues[1]}%" }
        value = value.replace(Regex("($scalar)分之($scalar)")) { "${it.groupValues[2]}/${it.groupValues[1]}" }
        value = value.replace(Regex("($atom)(?:的)?($scalar)次方")) { "${it.groupValues[1]}^${it.groupValues[2]}" }
        value = value.replace(Regex("的?平方"), "²").replace(Regex("的?立方"), "³")
        value = value.replace(Regex("($atom)的?绝对值")) { "abs(${it.groupValues[1]})" }
        value = value.replace(Regex("($atom)的?倒数")) { "1/(${it.groupValues[1]})" }
        value = value.replace(Regex("倒数($atom)")) { "1/(${it.groupValues[1]})" }
        value = value.replace(Regex("(?<![a-zA-Z])(sin|cos|tan|log(?!2[（(a-zA-Z])|ln)([−-]?$scalar°?)")) {
            "${it.groupValues[1]}(${it.groupValues[2]})"
        }
        return value
    }

    private fun digit(char: Char): Int = when (char) {
        '零', '〇' -> 0
        '两' -> 2
        else -> "零一二三四五六七八九".indexOf(char)
    }

    /** 万和亿分段，点后的数字逐位保留。 */
    private fun number(text: String): String {
        val parts = text.split('点', limit = 2)
        val whole = parts[0].replace("廿", "二十")
        val integer = if (whole.all { digit(it) >= 0 }) whole.map { digit(it) }.joinToString("")
        else integerWithUnits(whole).toString()
        return if (parts.size == 1) integer else integer + "." + parts[1].map { digit(it) }.joinToString("")
    }

    private fun integerWithUnits(text: String): BigInteger {
        var total = BigInteger.ZERO
        var section = BigInteger.ZERO
        var small = BigInteger.ZERO
        var pending = BigInteger.ZERO
        var hasDigits = false
        for (char in text) {
            val place = digit(char)
            if (place >= 0) {
                pending = pending * BigInteger.TEN + BigInteger.valueOf(place.toLong())
                hasDigits = true
                continue
            }
            val unit = when (char) {
                '十' -> 10
                '百' -> 100
                '千' -> 1_000
                '万' -> 10_000
                else -> 100_000_000
            }
            val multiplier = BigInteger.valueOf(unit.toLong())
            when (char) {
                '亿' -> {
                    total = (total + section + small + pending).max(BigInteger.ONE) * multiplier
                    section = BigInteger.ZERO
                    small = BigInteger.ZERO
                }
                '万' -> {
                    section += (small + pending).max(BigInteger.ONE) * multiplier
                    small = BigInteger.ZERO
                }
                else -> small += (if (hasDigits) pending else BigInteger.ONE) * multiplier
            }
            pending = BigInteger.ZERO
            hasDigits = false
        }
        return total + section + small + pending
    }
}
