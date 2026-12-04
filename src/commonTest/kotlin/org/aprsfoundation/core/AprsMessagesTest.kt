package org.aprsfoundation.core

import kotlin.test.*

class AprsMessagesTest {
    @Test fun explicitAckEchoesReplyAckSuffixWithoutChangingStoredMessageId() {
        for(number in listOf("RU}","RU}AB","RU")) {
            val received=AprsMessages.parse("SV1GY>APRS::SV1UY    :Καλησπέρα{$number")!!
            assertEquals("RU",received.id)
            assertEquals(number,received.acknowledgementId)
            val ack=AprsMessages.ack("SV1UY",received.sender,received.acknowledgementId!!)
            assertTrue(ack.endsWith(":ack$number\r\n"))
            assertEquals("RU",AprsMessages.parse(ack.trimEnd())!!.acknowledgement)
        }
        assertFailsWith<IllegalArgumentException>{AprsMessages.ack("SV1UY","SV1GY","RU}\r\n")}
    }
    @Test fun roundTripsAndPadsRecipient() {
        val packet = AprsMessages.packet("N0CALL-12", "N1CALL-7", "Hello", "A12")
        assertEquals("N0CALL-12>APRS,TCPIP*::N1CALL-7 :Hello{A12\r\n", packet)
        assertEquals(AprsMessage("N0CALL-12", "N1CALL-7", "Hello", "A12"), AprsMessages.parse(packet.trimEnd()))
    }
    @Test fun handlesAcknowledgementsRejectsAndReplyAcks() {
        assertEquals("42", AprsMessages.parse("N1CALL>APRS::N0CALL   :ack42")?.acknowledgement)
        assertEquals(true, AprsMessages.parse("N1CALL>APRS::N0CALL   :rej42")?.rejected)
        val reply = AprsMessages.parse("N1CALL>APRS::N0CALL   :Roger{AB}CD")!!
        assertEquals("AB", reply.id); assertEquals("CD", reply.replyAck)
        assertEquals("CD", AprsMessages.parse("N1CALL>APRS::N0CALL   :ackAB}CD")?.replyAck)
    }
    @Test fun greekTextUsesUtf8WireBudgetsAndKeepsReplyAck() {
        val exact = "α".repeat(33) + "!"
        assertTrue(AprsMessages.validText(exact))
        assertFalse(AprsMessages.validText(exact + "!"))
        val packet = AprsMessages.packet("SV1UY","N0CALL",exact,"A1").trimEnd()
        assertEquals(exact, AprsMessages.parse(packet + "}42")?.text)
        assertEquals("42", AprsMessages.parse(packet + "}42")?.replyAck)
        for (body in listOf("Χαίρετε ".repeat(35), "ἄ".repeat(300), "Καλημε\u0301ρα ".repeat(30))) {
            val parts = AprsMessages.split(body)
            assertTrue(parts.all { it.encodeToByteArray().size <= 67 && AprsMessages.validText(it) })
            assertEquals(body, parts.joinToString("") { it.substringAfter(") ") })
        }
    }

    @Test fun greekRadioMessagesSurviveFragmentedUtf8OnEveryTnc() {
        val text = "Καλημέρα από Αθήνα"
        val packet = AprsTnc.message("SV1UY","N0CALL",text,"31",listOf("WIDE1-1"))
        for (protocol in AprsTnc.Protocol.values()) {
            val tnc = AprsTnc(protocol)
            val encoded = tnc.encode(packet)
            val decoded = encoded.flatMap { byte -> tnc.receive(byteArrayOf(byte)) }
            assertEquals(listOf(packet), decoded)
            assertEquals(text, AprsMessages.parse(decoded.single().line())?.text)
        }
        // Literal UTF-8 wire bytes for the Greek capital delta, independent of our encoder.
        val delta = "SV1UY>APRS::N0CALL   :".encodeToByteArray() +
            byteArrayOf(0xce.toByte(), 0x94.toByte()) + "{31\r\n".encodeToByteArray()
        val message = AprsTnc(AprsTnc.Protocol.TNC2).receive(delta).single()
        assertEquals("Δ", AprsMessages.parse(message.line())?.text)
        assertContentEquals(delta, AprsTnc(AprsTnc.Protocol.TNC2).encode(message))
        val legacy = "!" + 0xff.toChar() + 0xc0.toChar()
        assertEquals(legacy, RadioPacket.decodeMonitorText(legacy))
    }

    @Test fun rejectsInjectionUnsupportedTextAndOverlongMessages() {
        for(text in listOf("", " ", "hello\r\nuser", "café", "a".repeat(68), "bad|", "bad~", "bad{")) {
            assertFailsWith<IllegalArgumentException> { AprsMessages.packet("N0CALL", "N1CALL", text, "1") }
        }
        assertTrue(AprsMessages.validText("x".repeat(67)))
        assertFailsWith<IllegalArgumentException> { AprsMessages.ack("N0CALL", "N1CALL", "1\r\n") }
    }
    @Test fun ignoresOtherPacketTypesAndMalformedMessageIds() {
        for(packet in listOf("N1CALL>APRS:!4903.50N/07201.75W>", "N1CALL>APRS::N0CALL:bad padding", "N1CALL>APRS::N0CALL   :hello{123456", "N1CALL>APRS::N0CALL   :hello\n")) {
            assertNull(AprsMessages.parse(packet))
        }
    }
    @Test fun speedUnitsAndStaleFixes() {
        assertEquals(36, AprsSpeed.value(10.0, 500, true))
        assertEquals(22, AprsSpeed.value(10.0, 500, false))
        assertEquals(0, AprsSpeed.value(0.0, 1000, false))
        assertNull(AprsSpeed.value(10.0, 15_001, false))
        assertNull(AprsSpeed.value(null, 1000, false))
        assertNull(AprsSpeed.value(Double.NaN, 1000, false))
        assertNull(AprsSpeed.value(-1.0, 1000, false))
        assertNull(AprsSpeed.value(10.0, -1, false))
    }
}
