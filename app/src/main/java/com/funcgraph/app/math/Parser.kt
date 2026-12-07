package com.funcgraph.app.math

object Parser {
    fun parse(formula: String): Ast {
        val decoded = SymbolCodec.decode(formula)
        if (decoded.length > 2_000) throw FormulaException(2_000, "公式太长啦，请分成几个式子")
        val tokens = Lexer.scan(decoded)
        if (tokens.size > 513) throw FormulaException(tokens[512].position, "公式太长啦，请分成几个式子")
        return Reader(tokens).parse()
    }

    private class Reader(private val tokens: List<Token>) {
        private var index = 0
        private var barDepth = 0
        private var depth = 0
        private val current get() = tokens[index]

        fun parse(): Ast {
            val result = expression()
            if (current.kind != TokenKind.END) {
                fail(if (current.kind == TokenKind.RIGHT) "括号没配对哦" else "多了一个符号哦")
            }
            return result
        }

        private fun expression(minimum: Int = 0): Ast {
            if (++depth > 80) fail("公式嵌套太多层啦")
            var left = prefix()
            while (true) {
                val token = current
                val implicit = token.kind in atomKinds || (token.kind == TokenKind.BAR && barDepth == 0)
                val operator = if (implicit) "*" else token.text
                val priority = when {
                    implicit -> 20
                    token.kind != TokenKind.OP -> break
                    operator in comparisons -> 5
                    operator == "+" || operator == "-" -> 10
                    operator == "*" || operator == "/" -> 20
                    operator == "^" -> 30
                    operator in postfix -> 40
                    else -> break
                }
                if (priority < minimum) break
                if (!implicit) index++
                left = if (operator in postfix) {
                    when (operator) {
                        "²" -> Ast.Binary("^", left, Ast.Number(2.0))
                        "³" -> Ast.Binary("^", left, Ast.Number(3.0))
                        else -> Ast.Unary(operator, left)
                    }
                } else {
                    val right = expression(if (operator == "^") priority else priority + 1)
                    Ast.Binary(operator, left, right)
                }
            }
            depth--
            return left
        }

        private fun prefix(): Ast {
            val token = current
            return when (token.kind) {
                TokenKind.NUMBER -> { index++; Ast.Number(token.number) }
                TokenKind.VARIABLE -> { index++; Ast.Variable(token.number.toInt()) }
                TokenKind.OP -> {
                    if (token.text != "+" && token.text != "-") fail("这里需要一个数字、变量或函数哦")
                    index++
                    Ast.Unary(token.text, expression(30))
                }
                TokenKind.LEFT -> {
                    index++
                    if (current.kind == TokenKind.END || current.kind == TokenKind.RIGHT) fail("括号里需要写一个式子哦")
                    val value = expression()
                    close(TokenKind.RIGHT)
                    value
                }
                TokenKind.BAR -> {
                    index++
                    barDepth++
                    val value = expression()
                    close(TokenKind.BAR)
                    barDepth--
                    Ast.Call("abs", listOf(value))
                }
                TokenKind.FUNCTION -> function(token)
                TokenKind.RIGHT -> fail("括号没配对哦")
                else -> fail("这里还缺一个式子哦")
            }
        }

        private fun function(token: Token): Ast {
            index++
            val arguments = ArrayList<Ast>()
            if (current.kind == TokenKind.LEFT) {
                index++
                if (current.kind == TokenKind.END) fail("括号没配对哦")
                if (current.kind != TokenKind.RIGHT) {
                    arguments += expression()
                    while (current.kind == TokenKind.COMMA) {
                        index++
                        arguments += expression()
                    }
                }
                close(TokenKind.RIGHT)
            } else {
                arguments += expression(30)
            }
            if (arguments.size !in Evaluator.functions.getValue(token.text)) {
                throw FormulaException(token.position, "函数的参数数量不对哦")
            }
            return Ast.Call(token.text, arguments)
        }

        private fun close(kind: TokenKind) {
            if (current.kind != kind) fail("括号没配对哦")
            index++
        }

        private fun fail(reason: String): Nothing = throw FormulaException(current.position, reason)

        private companion object {
            val atomKinds = setOf(TokenKind.NUMBER, TokenKind.VARIABLE, TokenKind.LEFT, TokenKind.FUNCTION)
            val comparisons = setOf("=", "<", ">", "<=", ">=", "!=")
            val postfix = setOf("!", "%", "°", "²", "³")
        }
    }
}
