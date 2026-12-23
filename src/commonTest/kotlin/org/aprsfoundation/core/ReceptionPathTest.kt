// SPDX-License-Identifier: AGPL-3.0-only
package org.aprsfoundation.core

import kotlin.test.*

class ReceptionPathTest {
    private fun parse(line: String) = requireNotNull(RadioPacket.parse(line))
    private val phone = parse("N0ABC>APSTKI,TCPIP*,qAS,N0ABC-GM:=3900.00N/08400.00W-via https://aprsconnect.com")
    private val router = RadioRouter("K0XYZ", RadioRules())

    @Test fun internetAndThirdPartyPacketsDoNotEstablishRadioReachability() {
        router.observeInternet(phone, 1000)
        assertFalse(AprsSpatial.directlyHeard(phone))
        assertFalse(router.messageReachable("VHF", phone.source, 1100))
        val wrapped = parse("N1IGT>APRS:}" + phone.copy(path=listOf("TCPIP","N1IGT*")).line())
        val rf = assertNotNull(Ax25Ui.decode(Ax25Ui.encode(wrapped)))
        assertEquals(phone.source, rf.content()?.source)
        assertEquals("N1IGT", rf.source)
        assertFalse(AprsSpatial.directlyHeard(rf))
        val receiver = RadioRouter("K0XYZ", RadioRules())
        receiver.observeRf("VHF", rf, 1200)
        assertFalse(receiver.messageReachable("VHF", phone.source, 1300))
        assertNull(receiver.toInternet(rf, false))
    }

    @Test fun isPathsOnMonitorInputAreNotLocalRadioHearings() {
        for (path in listOf("qAR,N1IGT", "WIDE1-1*,qAO,N1IGT", "TCPIP*", "TCPXX*")) {
            val p = parse("N0ABC>APRS,$path:>test")
            assertFalse(AprsSpatial.directlyHeard(p))
            router.observeRf("VHF", p, 1000)
            assertFalse(router.messageReachable("VHF", p.source, 1100), path)
        }
        val digi = parse("N0ABC>APRS,N1DIG*:>test")
        router.observeRf("VHF", digi, 1300)
        assertFalse(AprsSpatial.directlyHeard(digi))
        assertTrue(router.messageReachable("VHF", digi.source, 1400))
        assertFalse(router.messageReachable("UHF", digi.source, 1400))
    }
}
