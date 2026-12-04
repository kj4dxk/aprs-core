package org.aprsfoundation.core

import kotlin.test.*

class AprsPosFilesTest {
    @Test fun noaaOverlayPreservesChannelSymbolAndComment() {
        val p=AprsPosFiles.parse("* NOAA transmitters\r\nKIH58!3329.10N408548.53WU Anniston, AL 162.475 MHz\r\n").single()
        assertEquals("KIH58",p.callsign)
        assertEquals(33+29.10/60,p.latitude,0.000001)
        assertEquals(-(85+48.53/60),p.longitude,0.000001)
        assertEquals('4',p.symbolTable);assertEquals('U',p.symbol)
        assertTrue(p.comment.contains("162.475"))
    }
    @Test fun malformedAndOversizedOverlaysAreRejected() {
        assertFailsWith<IllegalArgumentException>{AprsPosFiles.parse("BAD!not a position")}
        assertFailsWith<IllegalArgumentException>{AprsPosFiles.parse("ABC!3329.10N408548.53WU\nDEF!3329.10N408548.53WU",1)}
    }
    @Test fun reportingImportRetainsValidRowsWithoutGuessingMissingDigits() {
        val report=AprsPosFiles.parseReport("KIH58!3329.10N408548.53WU Valid\nKIH51!3321.23N408909.WU Missing longitude digits\nWNG642!3420.66N608626.33WU Valid\n")
        assertEquals(listOf("KIH58","WNG642"),report.points.map {it.callsign})
        assertEquals(1,report.invalidEntries)
        assertTrue(report.problems.single().contains("line 2"))
    }
}
