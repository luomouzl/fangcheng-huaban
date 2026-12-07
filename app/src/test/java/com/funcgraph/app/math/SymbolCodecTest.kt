package com.funcgraph.app.math

import org.junit.Assert.assertEquals
import org.junit.Test

class SymbolCodecTest {
    @Test
    fun allCodesFromDesignRoundTrip() {
        val symbols = "π√²³×÷−≤≥≠°θ∛·"
        val codes = "#PI##SQ##P2##P3##MU##DV##MI##LE##GE##NE##DG##TH##CR##DT#"
        assertEquals(codes, SymbolCodec.encode(symbols))
        assertEquals(symbols, SymbolCodec.decode(codes))
        val formula = "y=√(π×x²)−∛8"
        assertEquals(formula, SymbolCodec.decode(SymbolCodec.encode(formula)))
    }

    @Test
    fun pasteIgnoresCaseAndAcceptsFullWidthHashes() {
        val decoded = SymbolCodec.decodeWithOffsets("x＃p2＃+#sq#2")
        assertEquals("x²+√2", decoded.text)
        assertEquals(1, decoded.offset(1))
        assertEquals(2, decoded.offset(5))
        assertEquals(3, decoded.offset(6))
        assertEquals(4, decoded.offset(10))
        assertEquals(5, decoded.offset(11))
        assertEquals("#XX#2#", SymbolCodec.decode("#XX#2#"))
        assertEquals(3.0, Evaluator.evaluate(Parser.parse("＃sQ＃9")), 0.0)
    }
}
