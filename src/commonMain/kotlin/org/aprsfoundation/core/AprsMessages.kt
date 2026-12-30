package org.aprsfoundation.core

/** APRS 1.0 messages, explicit ACK/REJ, and APRS 1.1 reply-ack suffixes. */
data class AprsMessage(val sender: String, val recipient: String, val text: String,
                       val id: String? = null, val acknowledgement: String? = null,
                       val rejected: Boolean = false, val replyAck: String? = null,
                       val acknowledgementId: String? = id, val replyPort:String? = null)

object AprsMessages {
    // APRSIS32 uses UTF-8 for Greek message bodies. Protocol identifiers remain ASCII.
    internal fun greek(c: Char): Boolean =
        ((c in '\u0370'..'\u03ff' || c in '\u1f00'..'\u1fff') && c.isLetter()) ||
            c in ";·΄΅" || c in "\u0300\u0301\u0304\u0306\u0308\u0313\u0314\u0342\u0343\u0344\u0345"

    private fun messageChar(c: Char) = (c.code in 32..126 && c !in "|~{") || greek(c)
    fun validLongText(text: String) = text.isNotBlank() && text.length <= 300 && text.all(::messageChar)

    /** Split supported message characters by wire bytes, retaining spaces and accents. */
    fun chunksByBytes(text: String, budget: Int): List<String> {
        require(budget > 0 && text.all(::messageChar))
        val parts = mutableListOf<String>()
        var start = 0
        var size = 0
        for ((index, c) in text.withIndex()) {
            val bytes = when { c.code < 128 -> 1; c.code < 2048 -> 2; else -> 3 }
            require(bytes <= budget)
            if (size + bytes > budget) {
                parts.add(text.substring(start, index))
                start = index
                size = 0
            }
            size += bytes
        }
        if (start < text.length) parts.add(text.substring(start))
        return parts
    }

    fun split(text: String): List<String> {
        require(validLongText(text))
        if (validText(text)) return listOf(text)
        var parts = chunksByBytes(text, 61) // "(1/2) " occupies six bytes.
        if (parts.size >= 10) parts = chunksByBytes(text, 59)
        return parts.mapIndexed { index, part -> "(${index + 1}/${parts.size}) $part" }
    }
    fun validAddressee(value:String)=value.length in 1..9 && value.all {it.code in 33..126 && it !in ":{}|~"}
    private val idPattern = Regex("[A-Za-z0-9]{1,5}")
    fun validText(text: String) = text.isNotBlank() && text.length <= 67 &&
        text.all(::messageChar) && text.encodeToByteArray().size <= 67

    fun packet(sender: String, recipient: String, text: String, id: String): String {
        require(validText(text) && idPattern.matches(id))
        return envelope(sender, recipient, "$text{$id")
    }

    fun ack(sender: String, recipient: String, id: String): String {
        require(Regex("[A-Za-z0-9]{1,5}(?:\\}[A-Za-z0-9]{0,5})?").matches(id))
        return envelope(sender, recipient, "ack$id")
    }
    fun unnumbered(sender:String,recipient:String,text:String):String {
        require(validText(text));return envelope(sender,recipient,text)
    }

    private fun envelope(sender: String, recipient: String, payload: String): String {
        require(AprsProtocol.validCallsign(sender) && validAddressee(recipient))
        return "$sender>APRS,TCPIP*::${recipient.padEnd(9)}:$payload\r\n"
    }

    fun parse(packet: String): AprsMessage? = runCatching {
        require(packet.length <= 510 && packet.encodeToByteArray().size <= 510 && packet.none { it == '\r' || it == '\n' })
        val split = packet.indexOf(':')
        val sender = packet.substringBefore('>')
        require(AprsProtocol.validCallsign(sender))
        val body = packet.substring(split + 1)
        require(split > packet.indexOf('>') && body.length >= 11 && body[0] == ':' && body[10] == ':')
        val recipient = body.substring(1, 10).trimEnd()
        require(validAddressee(recipient))
        val payload = body.substring(11)
        val response = Regex("^(ack|rej)([A-Za-z0-9]{1,5})(?:\\}([A-Za-z0-9]{0,5}))?$").matchEntire(payload)
        if (response != null) return AprsMessage(sender, recipient, "", acknowledgement = response.groupValues[2],
            rejected = response.groupValues[1] == "rej", replyAck = response.groupValues[3].ifEmpty { null })
        val suffix = payload.indexOf('{')
        val text = if (suffix < 0) payload else payload.substring(0, suffix)
        require(validText(text))
        var id: String? = null
        var reply: String? = null
        if (suffix >= 0) {
            val ids = payload.substring(suffix + 1).split('}')
            require(ids.size <= 2 && idPattern.matches(ids[0]))
            id = ids[0]
            reply = ids.getOrNull(1)?.ifEmpty { null }
            require(reply == null || idPattern.matches(reply))
        }
        // Echo the complete received message number in an explicit ACK.
        // Keeping only MM from MM}AA makes APRSIS32 flag a non-reply ACK.
        AprsMessage(sender, recipient, text, id, replyAck = reply,
            acknowledgementId = if(suffix>=0) payload.substring(suffix+1) else null)
    }.getOrNull()
}

/** Never display a stale fix as a current speed. Android and future iOS share conversions. */
object AprsSpeed {
    fun value(metersPerSecond: Double?, ageMillis: Long, metric: Boolean): Int? {
        if (metersPerSecond == null || !metersPerSecond.isFinite() || metersPerSecond < 0 || ageMillis !in 0..15_000) return null
        return kotlin.math.round(metersPerSecond * if (metric) 3.6 else 2.2369362921).toInt()
    }
}
