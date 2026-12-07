package com.funcgraph.app.plot2d

import com.funcgraph.app.math.Ast
import com.funcgraph.app.math.CompiledFormula
import com.funcgraph.app.math.PlotKind
import kotlin.math.abs

data class Viewport(val centerX: Double = 0.0, val centerY: Double = 0.0, val width: Double = 20.0, val aspect: Double = 1.0) {
    val height get() = width / aspect
    val left get() = centerX - width / 2
    val right get() = centerX + width / 2
    val bottom get() = centerY - height / 2
    val top get() = centerY + height / 2

    fun transform(panX: Double, panY: Double, zoom: Double, focusX: Double, focusY: Double): Viewport {
        val nextWidth = (width / zoom).coerceIn(0.001, 1e6)
        val ratio = nextWidth / width
        return copy(
            centerX = (centerX + (focusX - 0.5) * width * (1 - ratio) - panX * nextWidth).coerceIn(-1e8, 1e8),
            centerY = (centerY + (0.5 - focusY) * height * (1 - ratio) + panY * nextWidth / aspect).coerceIn(-1e8, 1e8),
            width = nextWidth
        )
    }
}

/** ast 保留未代入参数的语法树，拖动参数滑块时用它重新编译。 */
data class PlotFormula(val label: String, val kind: PlotKind, val evaluate: CompiledFormula, val ast: Ast? = null)
data class Curve2D(val formula: PlotFormula, val segments: List<Segment2D>)
data class Graph2D(val formulas: List<PlotFormula>, val curves: List<Curve2D>, val keyPoints: List<KeyPoint> = emptyList())

object Sampler2D {
    fun sample(
        formula: PlotFormula, viewport: Viewport, widthPixels: Int, tablet: Boolean, check: () -> Unit = {}
    ): Curve2D {
        val vars = DoubleArray(3)
        fun evaluate(x: Double, y: Double): Double {
            vars[0] = x
            vars[1] = y
            return formula.evaluate(vars)
        }
        val segments = when (formula.kind) {
            PlotKind.VERTICAL_2D -> {
                val x = evaluate(0.0, 0.0)
                if (!x.isFinite()) emptyList() else listOf(
                    Segment2D(Point2D(x, viewport.bottom), Point2D(x, viewport.top))
                )
            }
            PlotKind.IMPLICIT_2D -> MarchingSquares.trace(viewport, if (tablet) 180 else 120, ::evaluate, check)
            PlotKind.FUNCTION_2D -> explicit(viewport, (widthPixels / 2).coerceIn(2, 1200), check) { evaluate(it, 0.0) }
            else -> emptyList()
        }
        return Curve2D(formula, segments)
    }

    private inline fun explicit(view: Viewport, count: Int, check: () -> Unit, value: (Double) -> Double): List<Segment2D> {
        val result = ArrayList<Segment2D>()
        val step = view.width / (count - 1)
        var x0 = view.left
        var y0 = value(x0)
        for (i in 1 until count) {
            if (i % 32 == 0) check()
            val x1 = view.left + i * step
            val y1 = value(x1)
            if (y0.isFinite() && y1.isFinite()) {
                val visible = maxOf(y0, y1) >= view.bottom && minOf(y0, y1) <= view.top
                if (visible && abs(y1 - y0) < view.height * 4) {
                    val midpoint = value((x0 + x1) / 2)
                    if (midpoint.isFinite() && abs(midpoint - (y0 / 2 + y1 / 2)) <= view.height * 0.18) {
                        result += Segment2D(Point2D(x0, y0), Point2D(x1, y1))
                    }
                }
            }
            x0 = x1
            y0 = y1
        }
        return result
    }
}
