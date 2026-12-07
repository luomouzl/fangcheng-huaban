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

    /** 按从左到右的书写顺序收集变量，用来决定参数滑块的排列顺序。 */
    fun collectInOrder(out: MutableSet<Int>) {
        when (this) {
            is Number -> Unit
            is Variable -> out.add(index)
            is Unary -> operand.collectInOrder(out)
            is Binary -> { left.collectInOrder(out); right.collectInOrder(out) }
            is Call -> arguments.forEach { it.collectInOrder(out) }
        }
    }

    /** 把参数（a、b、k…）替换成当前滑块数值，生成作图用的新语法树。 */
    fun substitute(values: Map<Int, Double>): Ast = if (values.isEmpty()) this else when (this) {
        is Number -> this
        is Variable -> values[index]?.let { Number(it) } ?: this
        is Unary -> Unary(operator, operand.substitute(values))
        is Binary -> Binary(operator, left.substitute(values), right.substitute(values))
        is Call -> Call(name, arguments.map { it.substitute(values) })
    }
}

/** 作图参数：公式里出现这些字母时，会自动生成滑块。 */
object Parameters {
    const val FIRST_INDEX = 6
    val names = listOf("a", "b", "c", "k", "m", "n", "h")
    fun isParameter(index: Int) = index >= FIRST_INDEX
    fun name(index: Int) = names[index - FIRST_INDEX]
    fun index(name: String) = FIRST_INDEX + names.indexOf(name)
}

class FormulaException(val position: Int, val reason: String) :
    IllegalArgumentException("第 ${position + 1} 个字符附近$reason")
