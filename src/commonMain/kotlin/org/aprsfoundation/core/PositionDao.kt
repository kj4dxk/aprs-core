package org.aprsfoundation.core

/** APRS !DAO! precision applies to both uncompressed and Mic-E positions. */
internal object PositionDao {
    fun refine(latitude: Double, longitude: Double, comment: String, ambiguity: Int,
               north: Boolean, west: Boolean): Pair<Double, Double> {
        if (ambiguity != 0) return latitude to longitude
        val text = comment.replace(Regex("\\|[!-{]{4,14}\\|"), "")
        val dao = Regex("!([Ww])(.)(.)!").find(text) ?: return latitude to longitude
        fun offset(index: Int): Double? {
            val c = dao.groupValues[index][0]
            return if (dao.groupValues[1] == "W") c.digitToIntOrNull()?.div(60000.0)
            else if (c.code in 33..123) (c.code - 33) / 91.0 / 6000.0 else null
        }
        val a = offset(2) ?: return latitude to longitude
        val b = offset(3) ?: return latitude to longitude
        val lat = latitude + a * if (north) 1 else -1
        val lon = longitude + b * if (west) -1 else 1
        AprsFix(lat, lon, 0)
        return lat to lon
    }
}
