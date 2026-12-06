package org.aprsfoundation.core

/** Bounded APRS-IS octet framing. A bad line must not lose the next packet. */
class AprsIsLineDecoder(limit: Int) {
    private val bytes = ByteArray(limit.also { require(it in 1..65536) })
    private var size = 0
    private var oversized = false

    fun accept(octet: Int): String? {
        require(octet in 0..255)
        if (octet == 10) {
            val line = if (oversized) null else text()
            size = 0
            oversized = false
            return line
        }
        if (size < bytes.size) bytes[size++] = octet.toByte() else oversized = true
        return null
    }

    fun finish(): String? = if (oversized || size == 0) null else text()

    private fun text(): String {
        val end = size - if (size > 0 && bytes[size - 1] == 13.toByte()) 1 else 0
        val raw = bytes.copyOf(end)
        // Unicode comments are common, but APRS-IS is not a UTF-8-only protocol.
        return try { raw.decodeToString(throwOnInvalidSequence = true) }
        catch (_: CharacterCodingException) { raw.map { (it.toInt() and 255).toChar() }.joinToString("") }
    }
}
