package com.funcgraph.app.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassifierTest {
    @Test
    fun examplesFromDesign() {
        val cases = linkedMapOf(
            "x^2-2x+1" to PlotKind.FUNCTION_2D,
            "y=x^2-2x+1" to PlotKind.FUNCTION_2D,
            "x^2-2x+1=y" to PlotKind.FUNCTION_2D,
            "x=2" to PlotKind.VERTICAL_2D,
            "2=x" to PlotKind.VERTICAL_2D,
            "x^2+y^2=4" to PlotKind.IMPLICIT_2D,
            "x^2+y^2" to PlotKind.SURFACE_3D,
            "sin(x)cos(y)" to PlotKind.SURFACE_3D,
            "z=x^2+y^2" to PlotKind.SURFACE_3D,
            "x^2+y^2=z" to PlotKind.SURFACE_3D,
            "x^2+y^2+z^2=9" to PlotKind.IMPLICIT_3D,
            "3+5" to PlotKind.CALCULATION
        )
        for ((formula, kind) in cases) {
            assertEquals(formula, kind, Classifier.classify(formula).formulas.single().kind)
        }
    }

    @Test
    fun equationCompilesToZeroOnItsContour() {
        val circle = Classifier.classify("x²+y²=4").formulas.single()
        val residual = Compiler.compile(circle.ast)
        assertEquals(0.0, residual(doubleArrayOf(2.0, 0.0)), 1e-12)
        assertEquals(-4.0, residual(doubleArrayOf(0.0, 0.0)), 1e-12)
    }

    @Test
    fun mixedInputAndOffsets() {
        assertFalse(Classifier.classify("  1; π").canPlot)
        assertFalse(Classifier.classify(" y=2x; x=1\n x²+y²=4 ").is3D)
        val mixed = Classifier.classify("x²; y=2x\n z=sin(x)cos(y)")
        assertEquals(3, mixed.formulas.size)
        assertTrue(mixed.canPlot)
        assertTrue(mixed.is3D)
        val error = assertThrows(FormulaException::class.java) { Classifier.classify("x²; (x") }
        assertEquals(6, error.position)
    }
}
