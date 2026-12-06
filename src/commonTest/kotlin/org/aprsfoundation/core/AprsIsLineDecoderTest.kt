package org.aprsfoundation.core

import kotlin.test.*

class AprsIsLineDecoderTest {
    @Test fun nonUtf8OctetsDoNotCorruptMicEOrDropFollowingPackets() {
        val first = "N0CALL>SUSUR1:`CF\"l#![/`\"3z}caf\u00e9"
        val second = "N1CALL>APRS:!4903.50N/07201.75W>next"
        val decoder = AprsIsLineDecoder(512)
        val wire = (first + "\r\n" + second + "\r\n").map { it.code }
        val lines = wire.mapNotNull(decoder::accept)
        assertEquals(listOf(first, second), lines)
        assertNotNull(AprsProtocol.parse(lines[0], 0))
        assertNotNull(AprsProtocol.parse(lines[1], 0))
    }

    @Test fun unicodeCommentsAndSplitMultibyteSequencesSurvive() {
        val line = "N0CALL>APRS:!4903.50N/07201.75W>café 无线"
        val decoder = AprsIsLineDecoder(512)
        val lines = (line + "\r\n").encodeToByteArray().asSequence().mapNotNull { decoder.accept(it.toInt() and 255) }.toList()
        assertEquals(listOf(line), lines)
    }

    @Test fun oversizedLineIsDiscardedWithoutTruncatingOrReconnecting() {
        val decoder = AprsIsLineDecoder(32)
        val lines = ("x".repeat(10000) + "\r\nN0CALL>APRS:>ok\r\n").mapNotNull { decoder.accept(it.code) }
        assertEquals(listOf("N0CALL>APRS:>ok"), lines)
        assertNull(decoder.finish())
    }

    @Test fun eofKeepsACompletePartialLineButNotAnOversizedOne() {
        val decoder = AprsIsLineDecoder(8)
        "abc\r".forEach { decoder.accept(it.code) }
        assertEquals("abc", decoder.finish())
        "123456789".forEach { decoder.accept(it.code) }
        assertNull(decoder.finish())
    }
}
