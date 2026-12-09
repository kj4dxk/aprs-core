package org.aprsfoundation.core
import kotlin.test.*

class DeviceRegistryTest {
    @Test fun catalogSurvivesOfflineRoundTripAndBadUpdates() {
        val file = DeviceRegistry.initialFile(1000)
        val next = DeviceRegistry.installFile(file)
        assertTrue(next in 1001..3601000)
        assertTrue(DeviceRegistry.catalog.count > 400)
        assertEquals("Kenwood TM-D700", DeviceRegistry.catalog.identify("ABC123", "`12345678]comment"))
        assertEquals("Kenwood TH-D74", DeviceRegistry.catalog.identify("ABC123", "`12345678>comment^"))
        assertEquals("Yaesu FT5D", DeviceRegistry.catalog.identify("ABC123", "`12345678`comment_3"))
        assertTrue(DeviceRegistry.catalog.identify("APDW17","!position")!!.contains("Dire"))
        assertNull(DeviceRegistry.catalog.identify("ZZZZZZ","!position"))
        val original=DeviceRegistry.catalog
        assertFails { DeviceRegistry.installFile("next_check_ms = 123") }
        assertFails { DeviceRegistry.updatedFile("{}",1000) }
        assertSame(original,DeviceRegistry.catalog)
        assertEquals(1000 + DeviceRegistry.weekMillis,DeviceRegistry.installFile(DeviceRegistry.updatedFile(deviceRegistrySeed,1000)))
    }
}
