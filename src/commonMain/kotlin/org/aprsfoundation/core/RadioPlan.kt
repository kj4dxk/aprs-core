// SPDX-License-Identifier: AGPL-3.0-only
package org.aprsfoundation.core

/** Immutable port settings. A cursor belongs to a live output, never to a callsign. */
class RadioPlan(val ssid:String="", messages:String="", selected:Int=0, reports:String="") {
    private fun paths(value:String):List<List<String>> {
        if(value.isBlank())return emptyList()
        return value.split(';').map { raw ->
            require(raw.split(',').none {it.trim().startsWith("qA")}) {"APRS-IS paths cannot be used on radio"}
            val path=raw.trim().uppercase()
            if(path=="DIRECT")emptyList() else path.split(',').map { it.trim() }.also { hops ->
                require(hops.size<=8 && hops.all { RadioPacket.address(it) &&
                    it.substringBefore('-') !in setOf("TCPIP","TCPXX","NOGATE","RFONLY") }) {
                    "Use RF paths separated by semicolons or DIRECT"
                }
            }
        }
    }
    private val choices=paths(messages)
    private val rotation=paths(reports)
    init {
        require(ssid.isEmpty() || ssid.toIntOrNull() in 0..15 && ssid.toInt().toString()==ssid) {"SSID must be blank or 0–15"}
        require(choices.size<=8 && selected in 0..choices.size) {"Select an existing message path (0 = normal path)"}
        require(rotation.size<=3) {"Choose up to three report paths"}
    }
    private val overridePath=choices.getOrNull(selected-1)
    fun source(account:String)=when(ssid) {
        "" -> account
        "0" -> account.substringBefore('-')
        else -> account.substringBefore('-')+"-"+ssid
    }
    fun message(default:List<String>)=overridePath ?: default
    fun report(default:List<String>,successfulWrites:Long)=if(rotation.isEmpty())default
        else rotation[(successfulWrites%rotation.size).toInt()]
}
