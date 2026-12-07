package com.funcgraph.app.plot

import com.funcgraph.app.math.Classifier
import com.funcgraph.app.math.Compiler
import com.funcgraph.app.plot2d.PlotFormula
import com.funcgraph.app.plot2d.Sampler2D
import com.funcgraph.app.plot2d.Viewport
import com.funcgraph.app.plot3d.MeshBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PlotSamplingTest {
    @Test
    fun samplesCircleVerticalLineAndDiscontinuousFunctions() {
        val view = Viewport()
        val circle = Sampler2D.sample(formula("x²+y²=4"), view, 1010, false)
        assertTrue(circle.segments.size > 50)
        assertTrue(circle.segments.all { abs(it.a.x * it.a.x + it.a.y * it.a.y - 4) < 0.03 })
        val line = Sampler2D.sample(formula("x=2"), view, 1000, false).segments.single()
        assertEquals(2.0, line.a.x, 0.0)
        assertEquals(view.top, line.b.y, 0.0)
        val reciprocal = Sampler2D.sample(formula("1/x"), view, 1000, false)
        assertFalse(reciprocal.segments.any { it.a.x < 0 && it.b.x > 0 })
        val tangent = Sampler2D.sample(formula("tan(x)"), view, 1000, false)
        assertFalse(tangent.segments.any { it.a.x < Math.PI / 2 && it.b.x > Math.PI / 2 })
    }

    @Test
    fun meshesPlanesAndImplicitSpheresWithFiniteBuffers() {
        val progress = ArrayList<Int>()
        val graph = MeshBuilder.build(listOf(formula("z=x+y"), formula("x²+y²+z²=9")), true, progress = { progress.add(it) })
        assertEquals(listOf("z=x+y", "x²+y²+z²=9"), graph.labels)
        assertTrue(graph.mesh.triangleVertices > 40 * 40 * 6)
        assertEquals(0, graph.mesh.triangleVertices % 3)
        assertEquals(graph.mesh.triangleVertices * 9, graph.mesh.vertices.remaining())
        val data = graph.mesh.vertices.duplicate()
        while (data.hasRemaining()) assertTrue(data.get().isFinite())
        assertTrue(progress.zipWithNext().all { (a, b) -> a <= b })
        assertEquals(100, progress.last())
    }

    private fun formula(source: String): PlotFormula {
        val parsed = Classifier.classify(source).formulas.single()
        return PlotFormula(source, parsed.kind, Compiler.compile(parsed.ast))
    }
}
