package com.hebo.codex.ui.screens.home

import com.hebo.codex.domain.ThreadOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirstTurnOptionsTest {
    @Test
    fun forwardsOnlySelectedEffort() {
        assertNull(ThreadOptions().toTurnOptions().reasoningEffort)
        val options = ThreadOptions(model = "custom", reasoningEffort = "high").toTurnOptions()
        assertEquals("custom", options.model)
        assertEquals("high", options.reasoningEffort)
    }
}
