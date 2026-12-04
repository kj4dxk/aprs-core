package org.aprsfoundation.core

/** Local APRS .pos overlays. These entries are never queued for transmission. */
data class AprsPosContent(val points:List<AprsStation>,val problems:List<String>,val invalidEntries:Int)

object AprsPosFiles {
    fun parse(text:String,maximumPoints:Int=10000):List<AprsStation> {
        val result=parseReport(text,maximumPoints)
        require(result.invalidEntries==0){result.problems.first()}
        return result.points
    }
    fun parseReport(text:String,maximumPoints:Int=10000):AprsPosContent {
        require(maximumPoints>0)
        require(text.length<=20_000_000){"POS file exceeds 20 MB"}
        val points=linkedMapOf<String,AprsStation>()
        val problems=mutableListOf<String>();var invalid=0
        text.removePrefix("\uFEFF").lineSequence().forEachIndexed {index,raw->
            val line=raw.trim()
            if(line.isNotEmpty() && !line.startsWith('*') && !line.startsWith('#')) {
              val station=runCatching {
                val separator=line.indexOf('!')
                require(separator in 1..9){"Invalid POS name on line ${index+1}"}
                val name=line.substring(0,separator).trim()
                require(name.isNotEmpty() && name.all {it.code in 32..126}){"Invalid POS name on line ${index+1}"}
                val station=AprsProtocol.parse("N0CALL>APRS:"+line.substring(separator),0)
                requireNotNull(station){"Invalid POS position on line ${index+1}"}
                station.copy(callsign=name)
              }.getOrElse {
                  invalid++
                  if(problems.size<100)problems.add(it.message?:"Invalid POS entry on line ${index+1}")
                  null
              }
                if(station!=null)points[station.callsign]=station
                require(points.size<=maximumPoints){"Too many POS points"}
            }
        }
        return AprsPosContent(points.values.toList(),problems,invalid)
    }
}
