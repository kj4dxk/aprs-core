package org.aprsfoundation.core

import kotlin.test.*

class PacketTrialTest {
    @Test fun gpsDestinationsSelectMapSymbols() {
        assertEquals('>', AprsProtocol.parse("IK5PWS-9>GPSC30,IR5AE,WIDE1*,WIDE2-2,qAR,IR5AO:\$GPRMC,101909.000,A,4228.7481,N,01113.5622,E,47.82,287.93,250407,,,A*53",0)?.symbol)
        assertEquals('R', AprsProtocol.parse("KC7ILK-3>GPSPR,WIDE1-1,WIDE2-1,qAR,K7BCX-10:\$GPRMC,012510.000,A,4544.9676,N,12240.2962,W,0.00,221.04,271020,,,A*7D/W1",0)?.symbol)
    }

    @Test fun fixedWidthAltitudeCanTouchNumericComments() {
        assertEquals(0.0, assertNotNull(AprsSpatial.details(assertNotNull(AprsProtocol.parse("W0SDS-D>APCHP0,TCPIP*,qAC,W0SDS-DS:!3627.23NW09406.91Wi/A=00000070cm MMDVM Voice (DMR) 434.56250MHz +0.0000MHz, APRS for DMRGateway",0))).altitudeMeters),1e-8)
        assertEquals(29.8704, assertNotNull(AprsSpatial.details(assertNotNull(AprsProtocol.parse("YD1ASJ-P>APDG04,TCPIP*,qAC,YD1ASJ-PS:!0622.27SD10657.44E&/A=00009870cm MMDVM Voice (P25) 440.50000MHz +0.0000MHz, Pi-Star Hotspot",0))).altitudeMeters),1e-8)
        assertEquals(167.33520000000001, assertNotNull(AprsSpatial.details(assertNotNull(AprsProtocol.parse("K9DGY-5>APFII0,TCPIP*,qAC,APRSFI:@101706h3846.  N/08941.  Wk/A=000549146.520 listening / winlink / Il",0))).altitudeMeters),1e-8)
        assertEquals(0.0, assertNotNull(AprsSpatial.details(assertNotNull(AprsProtocol.parse("AA0SB-D>APCHP0,TCPIP*,qAC,AA0SB-DS:!4751.66NW11648.50Wi/A=00000070cm MMDVM Voice (DMR) 438.55000MHz +7.6000MHz, APRS for DMRGateway",0))).altitudeMeters),1e-8)
    }

    @Test fun missingDigitalChannelsRemainUnknown() {
        val zero=assertNotNull(AprsObservations.telemetry("N0CALL>APRS:!position|" + "!!".repeat(7) + "|",0))
        assertEquals("00000000",zero.bits)
        assertNull(assertNotNull(AprsObservations.telemetry("IK1NHL-7>APLRT1,WIDE1-1,qAR,IK1NHL-10:=/8@y@PGC&>8kQ|'5%V|",0)).bits)
        assertNull(assertNotNull(AprsObservations.telemetry("LB2VK-10>APLRG1,WIDE1-1,qAR,LA1KNX-11:=L0*pVPq;v# !GLoRa APRS experimental v3.2|\"R%0|",0)).bits)
        assertNull(assertNotNull(AprsObservations.telemetry("FLGSTF>APLRG1,WIDE1-1,WIDE2-2,qAR,N7UV-44:=L<^gY2;(e# !GLoRa APRS Digi TEST ONLY 433.775MHz BW125 SF7 CR4/5 de N7UV|.2%J(\$&j\"8%S|",0)).bits)
        assertNull(assertNotNull(AprsObservations.telemetry("KC1NJC-10>APLRG1,TCPIP*,qAC,T2SYDNEY:=L9B-y<!n8a !GLoRa APRS|#i%a!L|",0)).bits)
    }

    @Test fun internetTelemetryKeepsItsSender() {
        assertNotNull(AprsObservations.telemetry("EL-OE4XBJ>RXTLM-1,TCPIP,qAR,OE4XBJ:T#446,0.00,0.01,0,1,0.0,00000000,TetraLogic",0)).let {
            assertEquals("EL-OE4XBJ", it.call)
            assertEquals(listOf(0.00,0.01,0.00,1.00,0.00), it.analog)
        }
        assertNotNull(AprsObservations.telemetry("ER-N7JN>RXTLM-1,TCPIP,qAR,N7JN:T#503,0.00,0.00,0,0,0.0,00000000,SimplexLogic",0)).let {
            assertEquals("ER-N7JN", it.call)
            assertEquals(listOf(0.00,0.00,0.00,0.00,0.00), it.analog)
        }
    }

    @Test fun ultimeterRetainsFractionalHumidity() {
        val weather=assertNotNull(AprsObservations.weather("VE3KSR>APN382,WIDE2-1,qAR,VA3BAL-5:\$ULTW00000000FDDF3A2A----0000000000000375008B018B00000000",0))
        assertEquals(88.5, weather.humidity)
        assertTrue("h89" in WxNow.weatherFields(weather))
    }

}
