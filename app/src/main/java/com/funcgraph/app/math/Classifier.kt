package com.funcgraph.app.math

enum class PlotKind { FUNCTION_2D, VERTICAL_2D, IMPLICIT_2D, SURFACE_3D, IMPLICIT_3D, CALCULATION }

data class ClassifiedFormula(val source: String, val kind: PlotKind, val ast: Ast)

data class Classification(val formulas: List<ClassifiedFormula>) {
    /** 公式里用到的参数名，按书写顺序（y=kx+b → k、b）。 */
    val parameters: List<String> = LinkedHashSet<Int>()
        .also { found -> formulas.forEach { it.ast.collectInOrder(found) } }
        .filter { Parameters.isParameter(it) }
        .map { Parameters.name(it) }
    val is3D = formulas.any { it.kind == PlotKind.SURFACE_3D || it.kind == PlotKind.IMPLICIT_3D }
    val canPlot = formulas.any { it.kind != PlotKind.CALCULATION }
}

object Classifier {
    fun classify(input: String): Classification {
        if (input.length > 8_000) throw FormulaException(8_000, "公式太长啦")
        val decoded = SymbolCodec.decode(input)
        val formulas = Regex("[^;；\\r\\n]+").findAll(decoded).mapNotNull { match ->
            val source = match.value.trim()
            if (source.isEmpty()) null else {
                val start = match.range.first + match.value.indexOf(source)
                try {
                    classifyOne(source)
                } catch (error: FormulaException) {
                    throw FormulaException(start + error.position, error.reason)
                }
            }
        }.toList()
        return Classification(formulas)
    }

    private fun classifyOne(source: String): ClassifiedFormula {
        val ast = Parser.parse(source)
        // 参数（a、b、k…）不算坐标变量，只决定曲线形状
        val vars = ast.variables().filterNot { Parameters.isParameter(it) }.toSet()
        fun result(kind: PlotKind, node: Ast = ast) = ClassifiedFormula(source, kind, node)
        if (vars.isEmpty()) return result(PlotKind.CALCULATION)
        if (vars.any { it > 2 }) throw FormulaException(0, "作图支持 x、y、z 三个变量，参数可以用 a b c k m n h 哦")
        if (ast is Ast.Binary && ast.operator == "=") {
            for ((variable, other) in listOf(ast.left to ast.right, ast.right to ast.left)) {
                if (variable is Ast.Variable && !Parameters.isParameter(variable.index)) {
                    val otherVars = other.variables().filterNot { Parameters.isParameter(it) }.toSet()
                    when {
                        variable.index == 2 && 2 !in otherVars -> return result(PlotKind.SURFACE_3D, other)
                        variable.index == 1 && otherVars.all { it == 0 } -> return result(PlotKind.FUNCTION_2D, other)
                        variable.index == 0 && otherVars.isEmpty() -> return result(PlotKind.VERTICAL_2D, other)
                    }
                }
            }
            val difference = Ast.Binary("-", ast.left, ast.right)
            return result(if (2 in vars) PlotKind.IMPLICIT_3D else PlotKind.IMPLICIT_2D, difference)
        }
        if (ast is Ast.Binary && ast.operator in setOf("<", ">", "<=", ">=", "!=")) {
            throw FormulaException(0, "请用等号输入要绘制的方程哦")
        }
        return when {
            2 in vars -> result(PlotKind.IMPLICIT_3D)
            1 in vars -> result(PlotKind.SURFACE_3D)
            else -> result(PlotKind.FUNCTION_2D)
        }
    }
}
