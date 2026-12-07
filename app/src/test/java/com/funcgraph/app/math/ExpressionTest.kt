package com.funcgraph.app.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class ExpressionTest {
    @Test
    fun precedenceUnaryAndPostfix() {
        expect("2+3*4", 14.0)
        expect("2^3^2", 512.0)
        expect("−2²", -4.0)
        expect("(-2)^2", 4.0)
        expect("2^-3", 0.125)
        expect("(3+2)! ÷ 4", 30.0)
        expect("200×15%", 30.0)
        expect("√(9)+∛(−8)+2³", 9.0)
        expect("√9 + 2·3", 9.0)
        expect("2≤3", 1.0)
        expect("2≥3", 0.0)
        expect("2≠3", 1.0)
        expect("|−5|", 5.0)
    }

    @Test
    fun implicitMultiplicationAndVariableSlots() {
        expect("2x", 6.0)
        expect("3(x+1)", 12.0)
        expect("(x+1)(x-1)", 8.0)
        expect("2sin x", 2.0 * kotlin.math.sin(3.0))
        expect("sin x^2", kotlin.math.sin(9.0))
        expect("sin x²", kotlin.math.sin(9.0))
        expect("sin(x)cos(y)", kotlin.math.sin(3.0) * kotlin.math.cos(4.0))
        expect("xy", 12.0)
        expect("2π", 2.0 * PI)
        expect("x²−2x+1", 4.0)
        expect("θ+t+z", 18.0)
    }

    @Test
    fun functionsAndAngles() {
        expect("log(2,8)+log(100)+log2(8)+ln(e)", 9.0)
        expect("floor(2.9)+ceil(2.1)+round(2.6)+sign(−2)", 7.0)
        expect("min(4,5,2)+max(1,7,6)+abs(−4)", 13.0)
        expect("sinh(0)+cosh(0)+tanh(0)+exp(0)", 2.0)
        expect("sin(30°)", 0.5)
        expect("sin(30°)", 0.5, AngleMode.DEG)
        expect("sin 30", 0.5, AngleMode.DEG)
        expect("asin(0.5)+acos(0.5)+atan(1)", 135.0, AngleMode.DEG)
        expect("atan(1)", PI / 4)
    }

    @Test
    fun compilerReadsNewValuesAndErrorsHavePositions() {
        val formula = Compiler.compile(Parser.parse("(2+3)^2+x*y"))
        assertEquals(31.0, formula(doubleArrayOf(2.0, 3.0)), 0.0)
        assertEquals(45.0, formula(doubleArrayOf(4.0, 5.0)), 0.0)
        val error = assertThrows(FormulaException::class.java) { Parser.parse("2+(x") }
        assertEquals(4, error.position)
        assertTrue(error.message.orEmpty().contains("括号没配对"))
        assertThrows(FormulaException::class.java) { Parser.parse("sin()") }
        assertThrows(FormulaException::class.java) { Parser.parse("(".repeat(90) + "x" + ")".repeat(90)) }
        assertTrue(Evaluator.evaluate(Parser.parse("1/0")).isInfinite())
        assertTrue(Compiler.compile(Parser.parse("sqrt(−1)"))(doubleArrayOf()).isNaN())
        assertTrue(Evaluator.evaluate(Parser.parse("171!")).isNaN())
    }

    @Test
    fun numberFormatting() {
        assertEquals("1.25", NumberFormat.format(1.250))
        assertEquals("1e-8", NumberFormat.format(1e-8))
        assertEquals("2.5e12", NumberFormat.format(2.5e12))
        assertEquals("1/3", NumberFormat.format(1.0 / 3, fraction = true))
        assertEquals("无定义", NumberFormat.format(Double.POSITIVE_INFINITY))
        assertEquals("0", NumberFormat.format(-0.0))
    }

    private fun expect(source: String, expected: Double, mode: AngleMode = AngleMode.RAD) {
        val vars = doubleArrayOf(3.0, 4.0, 5.0, 6.0, 7.0, 8.0)
        val ast = Parser.parse(source)
        assertEquals(source, expected, Evaluator.evaluate(ast, vars, mode), 1e-10)
        assertEquals(source, expected, Compiler.compile(ast, mode)(vars), 1e-10)
    }
}
