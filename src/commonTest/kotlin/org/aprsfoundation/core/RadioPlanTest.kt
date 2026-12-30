package org.aprsfoundation.core

import kotlin.test.*

class RadioPlanTest {
    @Test fun profiles() {
        val plan=RadioPlan("14","DIRECT;WIDE1-1,WIDE2-1",2,"DIRECT;WIDE1-1;TEST")
        assertEquals("N0ABC-14",plan.source("N0ABC-8"))
        assertEquals("N0ABC",RadioPlan("0").source("N0ABC-8"))
        assertEquals("N0ABC-8",RadioPlan().source("N0ABC-8"))
        assertEquals(listOf("WIDE1-1","WIDE2-1"),plan.message(emptyList()))
        assertEquals(listOf("","WIDE1-1","TEST",""),(0L..3L).map {plan.report(emptyList(),it).joinToString()})
        assertFails { RadioPlan("16") }
        assertFails { RadioPlan(reports="A;B;C;D") }
        assertFails { RadioPlan(messages="TCPIP") }
        assertFails { RadioPlan(messages="qAR,TEST") }
        assertFails { RadioPlan(selected=1) }
    }
}
