package com.geofield.studio.geology_engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TurkishAttitudeFormatterTest {

    @Test
    fun `formats K20B_40KD style Turkish geological notation`() {
        // Doğrultu 330° (K30B), Eğim 40° -> Eğim yönü 060° (KD) => K30B/40KD
        val res = TurkishAttitudeFormatter.format(strikeRhrDeg = 330.0, dipDeg = 40.0)
        assertEquals("K30B/40KD", res.compactNotation)
        assertEquals("K30B", res.strikeQuadrant)
        assertEquals("40KD", res.dipWithOctant)
        assertEquals(60.0, res.dipDirectionDeg, 0.01)
    }

    @Test
    fun `formats N20E dipping SE correctly`() {
        // Doğrultu 020° (K20D), Eğim 35° -> Eğim yönü 110° (D) => K20D/35D
        val res = TurkishAttitudeFormatter.format(strikeRhrDeg = 20.0, dipDeg = 35.0)
        assertEquals("K20D/35D", res.compactNotation)
    }

    @Test
    fun `handles horizontal and vertical beds`() {
        assertEquals("Yatay (0°)", TurkishAttitudeFormatter.format(45.0, 0.5).compactNotation)
        assertEquals("K45D/90°", TurkishAttitudeFormatter.format(45.0, 89.6).compactNotation)
    }
}
