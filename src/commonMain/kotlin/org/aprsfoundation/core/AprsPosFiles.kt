package org.aprsfoundation.core

/** Local APRS .pos overlays. These entries are never queued for transmission. */
object AprsPosFiles {
    fun parse(text:String,maximumPoints:Int=10000):List<AprsStation> {
        require(maximumPoints>0)
        require(text.length<=20_000_000){"POS file exceeds 20 MB"}
        val points=linkedMapOf<String,AprsStation>()
        text.removePrefix("\uFEFF").lineSequence().forEachIndexed {index,raw->
            val line=raw.trim()
            if(line.isNotEmpty() && !line.startsWith('*') && !line.startsWith('#')) {
                val separator=line.indexOf('!')
                require(separator in 1..9){"Invalid POS name on line ${index+1}"}
                val name=line.substring(0,separator).trim()
                require(name.isNotEmpty() && name.all {it.code in 32..126}){"Invalid POS name on line ${index+1}"}
                val station=AprsProtocol.parse("N0CALL>APRS:"+line.substring(separator),0)
                requireNotNull(station){"Invalid POS position on line ${index+1}"}
                points[name]=station.copy(callsign=name)
                require(points.size<=maximumPoints){"Too many POS points"}
            }
        }
        return points.values.toList()
    }
}
