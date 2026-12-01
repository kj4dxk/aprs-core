// SPDX-License-Identifier: AGPL-3.0-only
package org.aprsfoundation.core

import kotlin.test.*

class OfflineTilesTest {
    @Test fun centerThenClockwiseRings() {
        val order = spiralTiles(listOf(TileBand(3, 3..5, 3..5)), -20.0, 10.0)
        assertEquals(listOf(44,54,55,45,35,34,33,43,53), order.map { it.x*10+it.y }.toList())
    }

    @Test fun wrappedAreaVisitsEachTileOnceInZoomOrder() {
        val bands = TilePlan.bands(-62.0, 160.0, 62.0, -135.0, 0, 8)
        val tiles = spiralTiles(bands.reversed(), 0.0, 179.0).toList()
        assertEquals(TilePlan.tiles(bands,100000).toSet(), tiles.toSet())
        assertEquals(tiles.size, tiles.toSet().size)
        assertEquals(tiles.map { it.z }.sorted(), tiles.map { it.z })
    }
}
