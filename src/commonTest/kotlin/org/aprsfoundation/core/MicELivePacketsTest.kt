package org.aprsfoundation.core

import kotlin.test.*

class MicELivePacketsTest {
    // Payloads captured receive-only from APRS-IS on 2026-12-06.
    // Station identities/paths and unrelated free text are omitted.
    @Test fun yaesuPrefixDoesNotHideAltitude() {
        val p=assertNotNull(AprsProtocol.parse("N0CALL>FF2R64:`&8ip*\">/`\"4!}_4",0))
        assertEquals(55.37733333333333,p.latitude,1e-9)
        assertEquals(10.4795,p.longitude,1e-9)
        assertEquals(10.0,p.altitudeMeters)
        assertEquals(41.0,p.speedKnots)
        assertEquals(6.0,p.courseDegrees)
        assertEquals("Custom 1",p.micEStatus)
    }

    @Test fun micEDaoPrecisionAndAltitudeSurviveCommentTelemetry() {
        val line="N0CALL>S6QU2Y:`{<alr_j/'\"60}|!#&5'R|!wi8!|3"
        val p=assertNotNull(AprsProtocol.parse(line,0))
        assertEquals(36.2549652014652,p.latitude,1e-9)
        assertEquals(-95.54487545787545,p.longitude,1e-9)
        assertEquals(207.0,p.altitudeMeters)
        assertEquals(8.0,p.speedKnots)
        assertEquals(267.0,p.courseDegrees)
        assertEquals("In Service",p.micEStatus)
        val store=AprsStationStore();store.receive(line,0)
        assertEquals(p,store.snapshot(0).single())
    }

    @Test fun compressedNumericOverlayAndInternetIdentityAreReceived() {
        val p=assertNotNull(AprsProtocol.parse("N0CALL>APDW18:!b:<Cs8d\$5#  !",0))
        assertEquals(39.948184161753204,p.latitude,1e-9)
        assertEquals(-86.08541816520794,p.longitude,1e-9)
        assertEquals('1',p.symbolTable)
        val line="TEST-135>APRS:!3444.40N/08500.60Wr"
        assertNotNull(AprsProtocol.parse(line,0))
        assertNull(RadioPacket.parse(line))
        assertFalse(RadioPacket.address("TEST-135"))
    }

    @Test fun longitudeFoldsAndHemisphereFlagsMatchProtocolVectors() {
        val vectors=listOf(0 to 118,9 to 127,10 to 38,99 to 127,100 to 108,109 to 117,110 to 38,179 to 107)
        for((degrees,octet) in vectors) for(north in listOf(false,true)) for(west in listOf(false,true)) {
            val offset=degrees<10 || degrees>=100
            val dest="SSU"+(if(north)'P' else '0')+(if(offset)'P' else '0')+(if(west)'P' else '0')
            val body="`"+octet.toChar()+"X\u001cl\u001c\u001c>/"
            val p=assertNotNull(MicE.decode("N0CALL",dest,body,0))
            assertEquals((33+50/60.0)*(if(north)1 else -1),p.latitude,1e-9)
            assertEquals(degrees.toDouble()*(if(west)-1 else 1),p.longitude,1e-9)
        }
    }

    @Test fun daoHonorsSouthernEasternZeroAndAmbiguity() {
        val p=PositionDao.refine(-0.0,0.0,"!W23!",0,false,false)
        assertEquals(-2/60000.0,p.first,1e-12)
        assertEquals(3/60000.0,p.second,1e-12)
        assertEquals(1.0 to 2.0,PositionDao.refine(1.0,2.0,"!wzz!",2,true,false))
        assertEquals(1.0 to 2.0,PositionDao.refine(1.0,2.0,"|!wzz!|",0,true,false))
    }

    @Test fun legacyPrefixAndNullCommentDoNotHideValidPositions() {
        val position="!3855.34NR09220.76W& BCARES Digi"
        val plain=assertNotNull(AprsProtocol.parse("N0CALL>APRS:$position",0))
        assertEquals(plain,AprsProtocol.parse("N0CALL>APRS: <UI>:$position",0))
        assertEquals(plain,AprsProtocol.parse("N0CALL>APRS:"+"x".repeat(39)+position,0))
        assertNull(AprsProtocol.parse("N0CALL>APRS:"+"x".repeat(40)+position,0))
        val nullComment="N0CALL>APRS:!4822.32N/00938.11E_WX\u0000"
        assertNotNull(AprsProtocol.parse(nullComment,0))
        assertNull(RadioPacket.parse(nullComment))
        // A permissive reference decoder normalizes these invalid minutes.
        // Retain strict coordinate validation rather than invent a location.
        assertNull(AprsProtocol.parse("N0CALL>APRS:!1488.93NU09062.91W#",0))
    }

    @Test fun malformedNumericPositionsCannotFallThroughToCompressedCoordinates() {
        for(body in listOf("!48.640815/8.627701I", "!12051.13ND05614.36W&", "!312057.00ND641444.40E&")) {
            assertNull(AprsProtocol.parse("N0CALL>APRS:$body",0),body)
        }
    }
}
