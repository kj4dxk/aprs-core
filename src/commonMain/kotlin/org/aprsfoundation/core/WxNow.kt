// SPDX-License-Identifier: AGPL-3.0-only
package org.aprsfoundation.core

import kotlinx.datetime.*
import kotlin.math.roundToInt

object WxNow {
    private val months = "Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec".split(" ")
    private val timestamp = Regex("""([A-Za-z]{3})\s+(\d{1,2})\s+(\d{4})\s+(\d{2}):(\d{2})""")
    private val direction = Regex("""(\d{1,3}|\.\.\.)""")
    private val speed = Regex("""^(\d{3}|\.\.\.)(?![\d.])""")

    /** Returns null for other input formats. Recognized wxnow errors identify the offending field. */
    fun decode(call:String, input:String, now:Long, maximumAgeSeconds:Int, zoneId:String):AprsWeather? {
        val lines = input.trim().lines()
        val first = lines.first().trim()
        if (months.none { first.startsWith("$it ", ignoreCase=true) || first.startsWith("$it\t", ignoreCase=true) }) return null
        val match = timestamp.matchEntire(first) ?: error("Invalid wxnow timestamp '$first' (expected MMM d yyyy HH:mm)")
        val (month,day,year,hour,minute) = match.destructured
        val zone = TimeZone.of(zoneId)
        val stamp = try {
            LocalDateTime(year.toInt(), months.indexOfFirst { it.equals(month,true) }+1, day.toInt(),hour.toInt(),minute.toInt()).toInstant(zone)
        } catch(e:IllegalArgumentException) { throw IllegalArgumentException("Invalid wxnow timestamp '$first' in $zoneId",e) }
        require(now-stamp.toEpochMilliseconds() in -60000L..maximumAgeSeconds*1000L) {
            "wxnow embedded timestamp '$first' in $zoneId is outside the freshness window: $stamp (maximum age "+maximumAgeSeconds+"s, future allowance 60s)"
        }
        val data = lines.drop(1).joinToString("").trim()
        val wind = data.substringBefore('/')
        require('/' in data && direction.matches(wind) && (wind=="..." || wind.toInt() in 0..360)) { "Invalid wxnow wind direction '$wind' (expected 0–360 or ... before /)" }
        val rest = data.substringAfter('/')
        require(speed.containsMatchIn(rest)) { "Invalid wxnow wind speed (expected three digits or ... after /)" }
        val payload = "c"+wind.padStart(3,'0')+"s"+rest
        return AprsObservations.weather("$call>APRS:_00000000$payload",stamp.toEpochMilliseconds()) ?: error("No usable wxnow weather fields")
    }

    fun weatherFields(weather:AprsWeather):String {
  fun digits(value:Double?,width:Int)=value?.roundToInt()?.coerceIn(0,("9".repeat(width)).toInt())?.toString()?.padStart(width,'0')?:".".repeat(width)
  return buildString {
   append(digits(weather.windDegrees?.toDouble(),3));append('/');append(digits(weather.windKph?.div(1.609344),3))
   append("g"+digits(weather.gustKph?.div(1.609344),3))
   append("t")
   if(weather.temperatureC==null)append("...") else {val f=(weather.temperatureC*1.8+32).roundToInt();append(if(f<0)"-"+(-f).coerceAtMost(99).toString().padStart(2,'0') else f.coerceAtMost(999).toString().padStart(3,'0'))}
   weather.rainHourMm?.let {append("r"+digits(it/0.254,3))};weather.rainDayMm?.let {append("p"+digits(it/0.254,3))}
   weather.rainMidnightMm?.let {append("P"+digits(it/0.254,3))}
   weather.humidity?.takeIf { it > 0.0 && it <= 100.0 }?.let {
    val percent=it.roundToInt().coerceAtLeast(1)
    append("h"+(percent % 100).toString().padStart(2,'0'))
   }
   weather.pressureHpa?.let {append("b"+digits(it*10,5))}
  }
    }
}
