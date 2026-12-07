package com.funcgraph.app.math

import java.math.BigDecimal
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

object NumberFormat {
    fun format(value: Double, fraction: Boolean = false): String {
        if (!value.isFinite()) return "无定义"
        if (value == 0.0) return "0"
        if (fraction) approximateFraction(value)?.let { return it }
        val magnitude = abs(value)
        if (magnitude >= 1e10 || magnitude < 1e-6) {
            val parts = String.format(Locale.ROOT, "%.9e", value).split('e')
            return parts[0].trimEnd('0').trimEnd('.') + "e" + parts[1].toInt()
        }
        val rounded = BigDecimal.valueOf(value).round(java.math.MathContext(12))
        return rounded.stripTrailingZeros().toPlainString()
    }

    private fun approximateFraction(value: Double): String? {
        if (abs(value) > 1e6 || value == round(value)) return null
        for (denominator in 2..1_000) {
            val numerator = round(value * denominator)
            if (abs(numerator / denominator - value) < 1e-10) return "${numerator.toLong()}/$denominator"
        }
        return null
    }
}
