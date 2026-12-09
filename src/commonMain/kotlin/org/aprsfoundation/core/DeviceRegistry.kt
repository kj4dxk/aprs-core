// SPDX-License-Identifier: AGPL-3.0-only
package org.aprsfoundation.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.*
import kotlin.random.Random

/** An immutable index of the upstream destination, Mic-E and class records. */
class DeviceCatalog private constructor(private val data: JsonObject) {
    private val tocalls = data.getValue("tocalls").jsonObject
    private val modern = data.getValue("mice").jsonObject
    private val legacy = data.getValue("micelegacy").jsonObject.entries.sortedByDescending { it.key.length }
    private val patterns = tocalls.entries.filter { (id, _) -> id.any { it in "?n*" } }
        .sortedWith(compareByDescending<Map.Entry<String, JsonElement>> { it.key.takeWhile { c -> c !in "?n*" }.length }
            .thenByDescending { it.key.count { c -> c !in "?n*" } }.thenBy { it.key })
        .map { (id, record) -> Regex(id.map { when (it) {
            '?' -> "."; 'n' -> "[0-9]"; '*' -> ".*"; else -> Regex.escape(it.toString())
        } }.joinToString("")) to record }

    val count get() = tocalls.size + modern.size + legacy.size

    fun identify(destination: String, payload: String): String? {
        val record = if (payload.firstOrNull() in listOf('`', '\'', '\u001c', '\u001d')) {
            val comment = payload.drop(9)
            when (comment.firstOrNull()) {
                '`', '\'' -> modern[comment.takeLast(2).takeIf { comment.length >= 3 }]
                else -> legacy.firstOrNull { (_, record) ->
                    val fields = record.jsonObject
                    comment.startsWith(fields.getValue("prefix").jsonPrimitive.content) &&
                        comment.endsWith(fields["suffix"]?.jsonPrimitive?.content.orEmpty())
                }?.value
            }
        } else {
            val dest = destination.substringBefore('-').uppercase()
            tocalls[dest] ?: patterns.firstOrNull { it.first.matches(dest) }?.second
        }
        return record?.jsonObject?.let { fields ->
            listOfNotNull(fields["vendor"], fields["model"]).joinToString(" ") { it.jsonPrimitive.content }.ifBlank { null }
        }
    }

    /** This generated TOML file is independent of credentials and hand-edited station settings. */
    fun toToml(nextCheck: Long): String = buildString {
        appendLine("# APRS device identification © aprs.fi / OH7LZB, CC BY-SA 2.0")
        appendLine("# https://github.com/aprsorg/aprs-deviceid")
        appendLine("next_check_ms = $nextCheck")
        for (section in sections) for ((id, value) in data.getValue(section).jsonObject) {
            appendLine("[$section.${JsonPrimitive(id)}]")
            for ((key, field) in value.jsonObject) appendLine("${JsonPrimitive(key)} = $field")
        }
    }

    companion object {
        private val sections = listOf("tocalls","mice","micelegacy","classes")
        private const val LIMIT = 2_000_000
        fun fromJson(text: String): DeviceCatalog {
            require(text.length <= LIMIT)
            return validated(Json.parseToJsonElement(text).jsonObject)
        }
        fun fromCustomJson(text: String): DeviceCatalog {
            require(text.length <= LIMIT)
            val partial = Json.parseToJsonElement(text).jsonObject
            val baseline = Json.parseToJsonElement(deviceRegistrySeed).jsonObject
            return validated(JsonObject(baseline + partial))
        }
        private fun validated(root: JsonObject): DeviceCatalog {
            for (section in sections) {
                val records = root.getValue(section).jsonObject
                require(records.isNotEmpty())
                for ((id, entry) in records) {
                    require(id.isNotEmpty())
                    val obj = entry.jsonObject
                    require(obj.isNotEmpty() && obj.values.all { it is JsonPrimitive && it.isString ||
                        it is JsonArray && it.all { value -> value is JsonPrimitive && value.isString } })
                    if (section == "micelegacy") require(!obj["prefix"]?.jsonPrimitive?.content.isNullOrEmpty())
                }
            }
            return DeviceCatalog(root)
        }
        internal fun fromToml(text: String): Pair<Long, DeviceCatalog> {
            require(text.length <= LIMIT)
            val sectionsMap = sections.associateWith { linkedMapOf<String, MutableMap<String, JsonElement>>() }
            var current: MutableMap<String, JsonElement>? = null
            var next: Long? = null
            for (raw in text.lineSequence()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith('#')) continue
                if (line.startsWith('[')) {
                    require(line.endsWith(']'))
                    val header = line.substring(1,line.lastIndex)
                    val records = sectionsMap.getValue(header.substringBefore('.'))
                    val id = Json.parseToJsonElement(header.substringAfter('.')).jsonPrimitive.content
                    current = linkedMapOf()
                    require(records.put(id,current) == null)
                } else {
                    val key = line.substringBefore(" = ")
                    val value = line.substringAfter(" = ")
                    if (current == null) {
                        require(key == "next_check_ms" && next == null)
                        next = value.toLong()
                    } else current[Json.parseToJsonElement(key).jsonPrimitive.content] = Json.parseToJsonElement(value)
                }
            }
            val root = JsonObject(sectionsMap.mapValues { (_, entries) -> JsonObject(entries.mapValues { JsonObject(it.value) }) })
            return requireNotNull(next) to validated(root)
        }
    }
}

object DeviceRegistry {
    const val sourceUrl = "https://aprs-deviceid.aprsfoundation.org/tocalls.dense.json"
    const val fileName = "device-ids.toml"
    const val weekMillis = 604800000L
    const val retryMillis = 21600000L
    private val active by lazy { MutableStateFlow(DeviceCatalog.fromJson(deviceRegistrySeed)) }
    val catalog get() = active.value
    @Throws(Exception::class)
    fun installFile(text: String): Long {
        val (next, catalog) = DeviceCatalog.fromToml(text)
        active.value = catalog
        return next
    }
    fun validNextCheck(next: Long, now: Long) = next.coerceIn(now, now + weekMillis)
    fun initialFile(now: Long) = catalog.toToml(now + Random.nextLong(1, 3600001))
    @Throws(Exception::class)
    fun updatedFile(json: String, now: Long) = DeviceCatalog.fromJson(json).toToml(now + weekMillis)
}
