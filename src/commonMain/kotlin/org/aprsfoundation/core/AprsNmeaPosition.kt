// SPDX-License-Identifier: AGPL-3.0-only
package org.aprsfoundation.core

/** APRS101 raw GPS position reports. Reception age is independent of the remote GPS clock. */
internal object AprsNmeaPosition {
 // GPS destination mnemonics in APRS101 Appendix 2, in symbol-code order.
 private val destinations = buildMap<String, Pair<Char,Char>> {
  fun group(primary:Char, alternate:Char, suffixes:CharRange, first:Char) {
   suffixes.forEachIndexed { index, suffix ->
    put("$primary$suffix", '/' to first + index)
    put("$alternate$suffix", '\\' to first + index)
   }
  }
  group('B','O','B'..'P','!')
  group('P','A','0'..'9','0')
  group('M','N','R'..'X',':')
  group('P','A','A'..'Z','A')
  group('H','D','S'..'X','[')
  group('L','S','A'..'Z','a')
  group('J','Q','1'..'4','{')
 }

 private fun symbol(destination:String):Pair<Char,Char>? {
  val address=destination.substringBefore('-')
  if (address.take(3) !in listOf("GPS","SPC","SYM")) return null
  val code=address.drop(3)
  if (code.length==3 && address.startsWith("GPS") && code[0] in "CE" && code.drop(1).all {it in '0'..'9'}) {
   val index=code.drop(1).toInt()
   return if(index in 1..94) (if(code[0]=='C') '/' else '\\') to (' '+index) else null
  }
  if(code.length !in 2..3) return null
  val base=destinations[code.take(2)] ?: return null
  val overlay=code.getOrNull(2) ?: return base
  return if(base.first=='\\' && (overlay in '0'..'9' || overlay in 'A'..'Z')) overlay to base.second else null
 }

 fun decode(call:String,destination:String,body:String,now:Long):AprsStation?=runCatching {
  require(body.startsWith('$'))
  val star=body.indexOf('*')
  val end=if(star<0) body.length else star+3
  require(end in 10..160 && end<=body.length)
  val comment=body.substring(end)
  if(star>=0) {
   require(comment.isEmpty() || comment.startsWith('/'))
   val hex=body.substring(star+1,end)
   require(hex.all {it in "0123456789abcdefABCDEF"})
   require(body.substring(1,star).fold(0){v,c->v xor c.code}==hex.toInt(16))
  }
  val f=body.substring(1,if(star<0)body.length else star).split(',')
  require(f[0].length==5 && f[0].all {it in 'A'..'Z'})
  fun coordinate(value:String,hemisphere:String,latitude:Boolean):Double {
   val width=if(latitude)2 else 3
   require(value.length>=width+2 && value.take(width).all {it.isDigit()})
   require(hemisphere in if(latitude)listOf("N","S")else listOf("E","W"))
   val minutes=value.substring(width).toDouble();require(minutes in 0.0..<60.0)
   return (value.take(width).toInt()+minutes/60)*(if(hemisphere in listOf("S","W"))-1 else 1)
  }
  var altitude:Double?=null;var speed:Double?=null;var course:Double?=null
  val lat:Double;val lon:Double
  when(f[0].takeLast(3)) {
   "RMC"->{require(f.size>=10 && f[2]=="A" && f.getOrNull(12)!="N")
    lat=coordinate(f[3],f[4],true);lon=coordinate(f[5],f[6],false)
    speed=f[7].toDoubleOrNull()?.takeIf {it.isFinite() && it>=0}
    course=f[8].toDoubleOrNull()?.takeIf {it in 0.0..360.0}
   }
   "GGA"->{require(f.size>=11 && (f[6].toIntOrNull()?:0)>0)
    lat=coordinate(f[2],f[3],true);lon=coordinate(f[4],f[5],false)
    altitude=f[9].toDoubleOrNull()?.takeIf {it.isFinite() && f[10]=="M"}
   }
   "GLL"->{require(f.size>=7 && f[6]=="A" && f.getOrNull(7)!="N")
    lat=coordinate(f[1],f[2],true);lon=coordinate(f[3],f[4],false)
   }
   else->return null
  }
  AprsFix(lat,lon,now)
  val (table,icon)=symbol(destination) ?: ('/' to '.')
  AprsStation(call,lat,lon,table,icon,comment.removePrefix("/"),now,course,speed,altitude)
 }.getOrNull()
}
