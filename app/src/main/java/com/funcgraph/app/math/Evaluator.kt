package com.funcgraph.app.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

enum class AngleMode { RAD, DEG }

object Evaluator {
    internal val functions = (
        listOf("sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "sqrt", "cbrt",
            "abs", "ln", "log2", "exp", "floor", "ceil", "round", "sign").associateWith { 1..1 } +
            mapOf("log" to 1..2, "max" to 2..Int.MAX_VALUE, "min" to 2..Int.MAX_VALUE)
        )

    fun evaluate(ast: Ast, vars: DoubleArray = doubleArrayOf(), mode: AngleMode = AngleMode.RAD): Double =
        when (ast) {
            is Ast.Number -> ast.value
            is Ast.Variable -> vars.getOrElse(ast.index) { Double.NaN }
            is Ast.Unary -> unary(ast.operator, evaluate(ast.operand, vars, mode), mode)
            is Ast.Binary -> binary(ast.operator, evaluate(ast.left, vars, mode), evaluate(ast.right, vars, mode))
            is Ast.Call -> call(ast.name, ast.arguments.size, mode) { evaluate(ast.arguments[it], vars, mode) }
        }

    internal fun unary(operator: String, value: Double, mode: AngleMode): Double = when (operator) {
        "+" -> value
        "-" -> -value
        "%" -> value / 100.0
        "°" -> if (mode == AngleMode.DEG) value else value * PI / 180.0
        "!" -> {
            if (!value.isFinite() || value < 0 || value > 170 || value != floor(value)) Double.NaN
            else {
                var result = 1.0
                for (factor in 2..value.toInt()) result *= factor
                result
            }
        }
        else -> Double.NaN
    }

    internal fun binary(operator: String, left: Double, right: Double): Double = when (operator) {
        "+" -> left + right
        "-" -> left - right
        "*" -> left * right
        "/" -> left / right
        "^" -> left.pow(right)
        else -> if (!left.isFinite() || !right.isFinite()) Double.NaN else {
            val result = when (operator) {
                "=" -> left == right
                "!=" -> left != right
                "<" -> left < right
                ">" -> left > right
                "<=" -> left <= right
                ">=" -> left >= right
                else -> false
            }
            if (result) 1.0 else 0.0
        }
    }

    internal inline fun call(name: String, size: Int, mode: AngleMode, at: (Int) -> Double): Double {
        val a = at(0)
        val radians = if (mode == AngleMode.DEG) a * PI / 180.0 else a
        val angleScale = if (mode == AngleMode.DEG) 180.0 / PI else 1.0
        return when (name) {
            "sin" -> sin(radians)
            "cos" -> cos(radians)
            "tan" -> tan(radians)
            "asin" -> asin(a) * angleScale
            "acos" -> acos(a) * angleScale
            "atan" -> atan(a) * angleScale
            "sinh" -> sinh(a)
            "cosh" -> cosh(a)
            "tanh" -> tanh(a)
            "sqrt" -> sqrt(a)
            "cbrt" -> Math.cbrt(a)
            "abs" -> abs(a)
            "ln" -> ln(a)
            "log" -> if (size == 2) log(at(1), a) else log10(a)
            "log2" -> log2(a)
            "exp" -> exp(a)
            "floor" -> floor(a)
            "ceil" -> ceil(a)
            "round" -> round(a)
            "sign" -> sign(a)
            "min", "max" -> {
                var value = a
                for (index in 1 until size) {
                    value = if (name == "min") minOf(value, at(index)) else maxOf(value, at(index))
                }
                value
            }
            else -> Double.NaN
        }
    }
}
