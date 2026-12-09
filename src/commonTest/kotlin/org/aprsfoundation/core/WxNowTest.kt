// SPDX-License-Identifier: AGPL-3.0-only
package org.aprsfoundation.core

import kotlinx.datetime.Instant
import kotlin.test.*

class WxNowTest {
    @Test fun unknownWindGustAndTemperatureKeepRequiredWeatherSlots() {
        val weather=AprsWeather("N0CALL",0,null,null,null,null,70.0,null,null,null)
        assertEquals(".../...g...t...h70",WxNow.weatherFields(weather))
        val report=BeaconPackets.position("N0CALL",BeaconPosition(AprsFix(49.2,-122.9,0)),
            BeaconFormat(symbol='_',courseSpeed=false,altitude=false),WxNow.weatherFields(weather))
        val packet=RadioPacket.parse(report.trimEnd())!!
        val received=Ax25Ui.decode(Ax25Ui.encode(packet))!!
        assertEquals(70.0,AprsObservations.weather(received.line(),0)?.humidity)
        assertNull(AprsObservations.weather(received.line(),0)?.temperatureC)
    }
    private val data = "36/002g003t043r002p005P005h99b10044"
    private val now = Instant.parse("2026-11-29T21:25:30Z").toEpochMilliseconds()

    @Test fun localAndUtcProduceSameRfWeather() {
        val utc = WxNow.decode("N0CALL","Nov 29 2026 21:25\n$data",now,600,"UTC")!!
        val local = WxNow.decode("N0CALL","Nov 29 2026 16:25\n$data",now,600,"America/New_York")
        assertEquals(utc,local)
        val packet = BeaconPackets.position("N0CALL",BeaconPosition(AprsFix(42.0,-83.0,now)),
            BeaconFormat(symbol='_',courseSpeed=false,altitude=false),WxNow.weatherFields(utc))
        assertContains(packet,"_036/002g003t043")
        assertContains(packet,"b10044")
        val rf = RadioPacket.parse(packet.trimEnd())!!.copy(path=listOf("WIDE1-1"))
        val received = Ax25Ui.decode(Ax25Ui.encode(rf))!!
        assertEquals(99.0,AprsObservations.weather(received.line(),now)?.humidity)
    }

    @Test fun invalidFieldsAndStaleOrFutureTimestampsAreDiagnosed() {
        fun message(time:String,body:String) = assertFails {
            WxNow.decode("N0CALL","Nov 29 2026 $time\n$body",now,600,"America/New_York")
        }.message.orEmpty()
        assertContains(message("11:25",data),"America/New_York")
        assertContains(message("16:27",data),"future allowance")
        assertContains(message("16:25","999/002"),"wind direction")
        assertContains(message("16:25","36/ab"),"wind speed")
        assertNull(WxNow.decode("N0CALL","N0CALL>APRS:>status",now,600,"UTC"))
    }
}
