package com.funcgraph.app.math

sealed interface Ast {
    data class Number(val value: Double) : Ast
    data class Variable(val index: Int) : Ast
    data class Unary(val operator: String, val operand: Ast) : Ast
    data class Binary(val operator: String, val left: Ast, val right: Ast) : Ast
    data class Call(val name: String, val arguments: List<Ast>) : Ast

    fun variables(): Set<Int> = when (this) {
        is Number -> emptySet()
        is Variable -> setOf(index)
        is Unary -> operand.variables()
        is Binary -> left.variables() + right.variables()
        is Call -> arguments.flatMapTo(mutableSetOf()) { it.variables() }
    }
}

class FormulaException(val position: Int, val reason: String) :
    IllegalArgumentException("第 ${position + 1} 个字符附近$reason")
