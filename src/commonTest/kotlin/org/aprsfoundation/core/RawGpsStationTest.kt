package org.aprsfoundation.core
import kotlin.test.*
class RawGpsStationTest {
 @Test fun tinyTrackCommentAfterChecksum() {
  val sentence="WB4BYQ-3>APT311:"+ '$' +"GPRMC,235704,A,3242.4514,N,08527.2781,W,000,346,220407,,*0D"
  val bare=assertNotNull(AprsProtocol.parse(sentence,1))
  val annotated=assertNotNull(AprsProtocol.parse(sentence+"/Home Station by TinyTrack",1))
  assertEquals(bare.copy(comment="Home Station by TinyTrack"),annotated)
  for(bad in listOf(sentence.dropLast(2)+"00/comment",sentence+"F/comment",sentence.dropLast(2)+"+D/comment"))
   assertNull(AprsProtocol.parse(bad,1))
 }

 @Test fun sameBaseCallDifferentSsidsAndRawGpsAreVisible() {
  val store=AprsStationStore()
  store.receive("N0CALL-1>APRS:!3756.76N/02346.20E-Home",1000)
  store.receive("N0CALL-2>GPS:$"+"GPRMC,120000,A,3756.80,N,02346.21,E,0.0,0.0,010120,,,A",1001)
  assertEquals(setOf("N0CALL-1","N0CALL-2"),store.snapshot(1001).map {it.callsign}.toSet())
  assertEquals(37+56.80/60,store.snapshot(1001).first {it.callsign=="N0CALL-2"}.latitude,0.000001)
 }
 @Test fun invalidFixAndChecksumAreRejected() {
  assertNull(AprsProtocol.parse("N0CALL-2>GPS:$"+"GPRMC,120000,V,3756.80,N,02346.21,E,0,0,010120,,,N",1))
  assertNull(AprsProtocol.parse("N0CALL-2>GPS:$"+"GPGGA,120000,3756.80,N,02346.21,E,0,4,1,200,M,0,M,,",1))
  assertNull(AprsProtocol.parse("N0CALL-2>GPS:$"+"GPGLL,3756.80,N,02346.21,E,120000,A*00",1))
 }
 @Test fun rawGgaAltitudeAndMicEStillDecode() {
  val s=assertNotNull(AprsProtocol.parse("N0CALL-2>GPS:$"+"GPGGA,120000,3756.80,N,02346.21,E,1,4,1,200,M,0,M,,",1))
  assertEquals(200.0,s.altitudeMeters)
  val encoded=MicE.encode("N0CALL-2",BeaconPosition(AprsFix(37.94,23.77,1)),BeaconFormat())
  assertEquals("N0CALL-2",assertNotNull(AprsProtocol.parse(encoded.trimEnd('\r','\n'),1)).callsign)
 }
}
