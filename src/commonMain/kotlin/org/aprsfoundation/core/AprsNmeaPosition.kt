// SPDX-License-Identifier: AGPL-3.0-only
package org.aprsfoundation.core

/** APRS101 raw GPS position reports. Reception age is independent of the remote GPS clock. */
internal object AprsNmeaPosition {
 fun decode(call:String,body:String,now:Long):AprsStation?=runCatching {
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
  AprsStation(call,lat,lon,'/','.',comment.removePrefix("/"),now,course,speed,altitude)
 }.getOrNull()
}
