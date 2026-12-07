package com.funcgraph.app.math

import kotlin.math.E
import kotlin.math.PI

internal enum class TokenKind {
    NUMBER, VARIABLE, FUNCTION, OP, LEFT, RIGHT, COMMA, BAR, END
}

internal data class Token(
    val kind: TokenKind, val text: String, val position: Int, val number: Double = 0.0
)

internal object Lexer {
    private val variableNames = listOf("x", "y", "z", "t", "θ", "r") + Parameters.names
    private val names = (Evaluator.functions.keys + listOf("pi", "e") + variableNames)
        .sortedByDescending { it.length }
    private val numberPattern = Regex("(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?")

    fun scan(source: String): List<Token> {
        val tokens = ArrayList<Token>()
        var index = 0
        while (index < source.length) {
            val ch = source[index]
            val start = index
            if (ch.isWhitespace()) {
                index++
                continue
            }
            if (ch in '0'..'9' || ch == '.') {
                val match = numberPattern.matchAt(source, index)
                    ?: throw FormulaException(start, "需要一个数字哦")
                index += match.value.length
                tokens += Token(TokenKind.NUMBER, match.value, start, match.value.toDouble())
                continue
            }
            if (ch == 'π' || ch == 'Π') {
                tokens += Token(TokenKind.NUMBER, "pi", start, PI)
                index++
                continue
            }
            if (ch.isLetter()) {
                val name = names.firstOrNull { source.startsWith(it, start, ignoreCase = true) }
                    ?: throw FormulaException(start, "有一个不认识的名称哦")
                val token = when {
                    name in Evaluator.functions -> Token(TokenKind.FUNCTION, name, start)
                    name == "pi" -> Token(TokenKind.NUMBER, name, start, PI)
                    name == "e" -> Token(TokenKind.NUMBER, name, start, E)
                    else -> Token(TokenKind.VARIABLE, name, start, variableNames.indexOf(name).toDouble())
                }
                tokens += token
                index += name.length
                continue
            }

            val pair = source.substring(start, (start + 2).coerceAtMost(source.length))
            if (pair in listOf("<=", ">=", "!=", "==")) {
                tokens += Token(TokenKind.OP, if (pair == "==") "=" else pair, start)
                index += 2
                continue
            }
            tokens += when (ch) {
                '(','（' -> Token(TokenKind.LEFT, "(", start)
                ')','）' -> Token(TokenKind.RIGHT, ")", start)
                ',','，' -> Token(TokenKind.COMMA, ",", start)
                '|' -> Token(TokenKind.BAR, "|", start)
                '√' -> Token(TokenKind.FUNCTION, "sqrt", start)
                '∛' -> Token(TokenKind.FUNCTION, "cbrt", start)
                '+','-','*','/','^','!','%','°','²','³','=','<','>' -> Token(TokenKind.OP, ch.toString(), start)
                '×','·' -> Token(TokenKind.OP, "*", start)
                '÷' -> Token(TokenKind.OP, "/", start)
                '−' -> Token(TokenKind.OP, "-", start)
                '≤' -> Token(TokenKind.OP, "<=", start)
                '≥' -> Token(TokenKind.OP, ">=", start)
                '≠' -> Token(TokenKind.OP, "!=", start)
                else -> throw FormulaException(start, "有一个不认识的符号哦")
            }
            index++
        }
        tokens += Token(TokenKind.END, "", source.length)
        return tokens
    }
}
