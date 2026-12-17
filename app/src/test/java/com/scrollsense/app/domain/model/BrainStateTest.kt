package com.scrollsense.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BrainStateTest {

    @Test
    fun `maps exact daily count thresholds to all five brain states`() {
        assertEquals(BrainState.HEALTHY, BrainState.fromDailyCount(0))
        assertEquals(BrainState.HEALTHY, BrainState.fromDailyCount(49))

        assertEquals(BrainState.TIRED, BrainState.fromDailyCount(50))
        assertEquals(BrainState.TIRED, BrainState.fromDailyCount(99))

        assertEquals(BrainState.CRACKING, BrainState.fromDailyCount(100))
        assertEquals(BrainState.CRACKING, BrainState.fromDailyCount(149))

        assertEquals(BrainState.DAMAGED, BrainState.fromDailyCount(150))
        assertEquals(BrainState.DAMAGED, BrainState.fromDailyCount(199))

        assertEquals(BrainState.GONE, BrainState.fromDailyCount(200))
        assertEquals(BrainState.GONE, BrainState.fromDailyCount(420))
    }
}
