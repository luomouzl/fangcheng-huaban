package com.funcgraph.app.math

import kotlin.math.abs
import kotlin.math.round

/** 把 x^2、sqrt、* 这类键盘写法美化成课本上的样子，只用于显示。 */
object Pretty {
    private val rules = listOf(
        Regex("\\^(?:2|\\(2\\))(?![0-9.])") to "²",
        Regex("\\^(?:3|\\(3\\))(?![0-9.])") to "³",
        Regex("sqrt", RegexOption.IGNORE_CASE) to "√",
        Regex("cbrt", RegexOption.IGNORE_CASE) to "∛",
        Regex("\\bpi\\b", RegexOption.IGNORE_CASE) to "π",
        Regex("\\*") to "·",
        Regex("-") to "−",
        Regex("<=") to "≤",
        Regex(">=") to "≥",
        Regex("!=") to "≠"
    )

    fun formula(source: String): String = rules.fold(source.trim()) { text, (pattern, replacement) ->
        pattern.replace(text, replacement)
    }

    /** 关键点坐标：去掉 1e-12 这类浮点误差，最多保留 4 位小数。 */
    fun coordinate(value: Double): String {
        if (!value.isFinite()) return NumberFormat.format(value)
        val snapped = round(value * 10_000) / 10_000
        val clean = if (abs(snapped) < 1e-9) 0.0 else snapped
        return NumberFormat.format(clean).replace('-', '−')
    }

    fun point(x: Double, y: Double) = "(${coordinate(x)}, ${coordinate(y)})"
}
