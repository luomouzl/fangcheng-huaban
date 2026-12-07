package com.funcgraph.app.math

import org.junit.Assert.assertEquals
import org.junit.Test

class ChineseConverterTest {
    @Test
    fun allDesignExamples() {
        val cases = linkedMapOf(
            "x的平方加3x减2" to "x²+3x−2",
            "根号2乘3" to "√2×3",
            "二分之一加三分之一" to "1/2+1/3",
            "三的四次方" to "3^4",
            "y等于x的立方减x" to "y=x³−x",
            "sin三十度" to "sin(30°)",
            "正弦30度" to "sin(30°)",
            "派乘以半径的平方" to "π×r²",
            "负五的绝对值" to "abs(−5)",
            "十二点五除以五" to "12.5÷5",
            "x平方加y平方等于九" to "x²+y²=9"
        )
        for ((chinese, formula) in cases) assertEquals(chinese, formula, ChineseConverter.convert(chinese))
    }

    @Test
    fun keywordsAndLargeNumbers() {
        assertEquals("∛8+√9", ChineseConverter.convert("立方根八加上开方九"))
        assertEquals("1/(2)+20%", ChineseConverter.convert("二的倒数加百分之廿"))
        assertEquals("ln(2)+log(10)−3", ChineseConverter.convert("自然对数二加对数十减去三"))
        assertEquals("(x+1)²", ChineseConverter.convert("左括号x加一右括号的平方"))
        assertEquals("(2+3)×4", ChineseConverter.convert("括号二加三括号乘以四"))
        assertEquals("123405678.07", ChineseConverter.convert("一亿两千三百四十万五千六百七十八点零七"))
        assertEquals("2−abs(3)", ChineseConverter.convert("二减三的绝对值"))
        assertEquals("log2(8)", ChineseConverter.convert("log2(8)"))
        assertEquals("1000000000000", ChineseConverter.convert("一万亿"))
        assertEquals("2≥1", ChineseConverter.convert("二大于等于一"))
        assertEquals("1≤2", ChineseConverter.convert("一小于等于二"))
        assertEquals("1≠2", ChineseConverter.convert("一不等于二"))
        assertEquals("cos(60°)+tan(45°)", ChineseConverter.convert("余弦六十度加正切四十五度"))
        val formula = ChineseConverter.convert("正弦三十度")
        assertEquals(0.5, Evaluator.evaluate(Parser.parse(formula), mode = AngleMode.DEG), 1e-12)
    }
}
