package org.aprsfoundation.core

import kotlinx.serialization.json.*
import kotlin.test.*

class SharedCatalogTest {
    private fun catalog(name: String) = checkNotNull(javaClass.getResourceAsStream("/$name"))
        .bufferedReader().use { Json.parseToJsonElement(it.readText()).jsonObject }

    @Test fun deviceIdentificationAndServerPresetsAreAvailableFromCore() {
        val devices = catalog("tocalls.json")
        assertTrue(devices.getValue("tocalls").jsonObject.isNotEmpty())
        assertTrue(devices.getValue("mice").jsonObject.isNotEmpty())
        val servers = catalog("aprs_servers.json").getValue("servers").jsonArray
        assertTrue(servers.isNotEmpty())
        for (entry in servers) {
            assertTrue(entry.jsonObject.getValue("host").jsonPrimitive.content.isNotBlank())
            assertTrue(entry.jsonObject.getValue("port").jsonPrimitive.int in 1..65535)
        }
    }
}
