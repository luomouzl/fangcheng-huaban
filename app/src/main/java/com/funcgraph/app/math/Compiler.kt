package com.funcgraph.app.math

typealias CompiledFormula = (DoubleArray) -> Double

object Compiler {
    fun compile(ast: Ast, mode: AngleMode = AngleMode.RAD): CompiledFormula = build(ast, mode).evaluate

    private class Node(val constant: Double?, val evaluate: CompiledFormula)
    private fun constant(value: Double) = Node(value) { value }

    /** 常量子树在生成闭包时求值，采样热循环直接读取变量槽位。 */
    private fun build(ast: Ast, mode: AngleMode): Node = when (ast) {
        is Ast.Number -> constant(ast.value)
        is Ast.Variable -> Node(null) { vars -> vars.getOrElse(ast.index) { Double.NaN } }
        is Ast.Unary -> {
            val operand = build(ast.operand, mode)
            if (operand.constant != null) constant(Evaluator.unary(ast.operator, operand.constant, mode))
            else Node(null) { vars -> Evaluator.unary(ast.operator, operand.evaluate(vars), mode) }
        }
        is Ast.Binary -> {
            val left = build(ast.left, mode)
            val right = build(ast.right, mode)
            if (left.constant != null && right.constant != null) {
                constant(Evaluator.binary(ast.operator, left.constant, right.constant))
            } else Node(null) { vars -> Evaluator.binary(ast.operator, left.evaluate(vars), right.evaluate(vars)) }
        }
        is Ast.Call -> {
            val args = ast.arguments.map { build(it, mode) }
            if (args.all { it.constant != null }) {
                constant(Evaluator.call(ast.name, args.size, mode) { args[it].constant!! })
            } else Node(null) { vars -> Evaluator.call(ast.name, args.size, mode) { args[it].evaluate(vars) } }
        }
    }
}
