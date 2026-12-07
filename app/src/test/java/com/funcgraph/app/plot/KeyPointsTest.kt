package com.funcgraph.app.plot

import com.funcgraph.app.math.Classifier
import com.funcgraph.app.math.Compiler
import com.funcgraph.app.math.Parameters
import com.funcgraph.app.math.PlotKind
import com.funcgraph.app.math.Pretty
import com.funcgraph.app.plot2d.KeyPointType
import com.funcgraph.app.plot2d.KeyPoints
import com.funcgraph.app.plot2d.PlotFormula
import com.funcgraph.app.plot2d.Viewport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class KeyPointsTest {
    private fun formula(source: String, params: Map<String, Double> = emptyMap()): PlotFormula {
        val parsed = Classifier.classify(source).formulas.single()
        val values = params.mapKeys { Parameters.index(it.key) }
        return PlotFormula(source, parsed.kind, Compiler.compile(parsed.ast.substitute(values)), parsed.ast)
    }

    @Test
    fun quadraticRootsVertexAndIntercept() {
        val points = KeyPoints.find(listOf(formula("y=x²−2x−3")), Viewport(aspect = 1.0))
        val roots = points.filter { it.type == KeyPointType.ROOT }.map { it.x }.sorted()
        assertEquals(2, roots.size)
        assertEquals(-1.0, roots[0], 1e-6)
        assertEquals(3.0, roots[1], 1e-6)
        val vertex = points.single { it.type == KeyPointType.MINIMUM }
        assertEquals(1.0, vertex.x, 1e-5)
        assertEquals(-4.0, vertex.y, 1e-6)
        val intercept = points.single { it.type == KeyPointType.Y_INTERCEPT }
        assertEquals(-3.0, intercept.y, 1e-9)
    }

    @Test
    fun intersectionsAndNoFakeRootsAtAsymptotes() {
        val points = KeyPoints.find(listOf(formula("y=x"), formula("y=−x+4")), Viewport(aspect = 1.0))
        val cross = points.single { it.type == KeyPointType.INTERSECTION }
        assertEquals(2.0, cross.x, 1e-6)
        assertEquals(2.0, cross.y, 1e-6)
        val tangent = KeyPoints.find(listOf(formula("y=tan x")), Viewport(aspect = 1.0))
        // tan 在 ±π/2 处变号但不是零点
        assertTrue(tangent.filter { it.type == KeyPointType.ROOT }.all { abs(Math.sin(it.x)) < 1e-6 })
        // 碰到 x 轴的顶点也算零点
        val touch = KeyPoints.find(listOf(formula("y=x²")), Viewport(aspect = 1.0))
        assertTrue(touch.any { it.type == KeyPointType.ROOT && abs(it.x) < 1e-4 })
    }

    @Test
    fun parametersBecomeSliders() {
        val classification = Classifier.classify("y=kx+b")
        assertEquals(listOf("k", "b"), classification.parameters)
        assertEquals(listOf("a", "h", "k"), Classifier.classify("y=a(x−h)²+k").parameters)
        assertEquals(PlotKind.FUNCTION_2D, classification.formulas.single().kind)
        assertEquals(PlotKind.IMPLICIT_2D, Classifier.classify("(x−a)²+(y−b)²=4").formulas.single().kind)
        assertEquals(PlotKind.SURFACE_3D, Classifier.classify("z=a·x²+y").formulas.single().kind)
        val line = formula("y=kx+b", mapOf("k" to 2.0, "b" to -1.0))
        assertEquals(5.0, line.evaluate(doubleArrayOf(3.0, 0.0, 0.0)), 1e-12)
        // 函数名不会被拆成参数
        assertEquals(PlotKind.FUNCTION_2D, Classifier.classify("y=cos x + abs(x)").formulas.single().kind)
        assertTrue(Classifier.classify("y=cos x + abs(x)").parameters.isEmpty())
    }

    @Test
    fun prettyFormula() {
        assertEquals("y=x²−2x+√(x)", Pretty.formula("y=x^2-2x+sqrt(x)"))
        assertEquals("x^(2+1)", Pretty.formula("x^(2+1)").replace('−', '-'))
        assertEquals("(1, −4)", Pretty.point(1.0000000001, -3.99999999998))
    }
}
