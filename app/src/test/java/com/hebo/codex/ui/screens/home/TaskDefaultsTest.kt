package com.hebo.codex.ui.screens.home

import com.hebo.codex.domain.ModelOption
import com.hebo.codex.domain.OptionValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TaskDefaultsTest {
    private val model = ModelOption(
        id = "a", model = "a", displayName = "A", description = "", isDefault = true,
        hidden = false, supportsPersonality = false, inputModalities = emptyList(),
        reasoningEfforts = listOf("low", "medium", "high").map { OptionValue(it, it) },
        defaultReasoningEffort = "low", serviceTiers = emptyList(), defaultServiceTier = null,
    )

    @Test fun savedSelectionWinsAndReachesFirstTurn() {
        val options = resolveTaskDefaults(listOf(model), "a", "high", "b", "low")
        assertEquals("a", options.model)
        assertEquals("high", options.toTurnOptions().reasoningEffort)
    }

    @Test fun serverDefaultsWinOverCatalog() {
        assertEquals("high", resolveTaskDefaults(listOf(model), null, null, "a", "high").reasoningEffort)
        assertEquals("b", resolveTaskDefaults(listOf(model), null, null, "b", "medium").model)
    }

    @Test fun oldEffortIsValidatedAndCannotCrossModels() {
        assertEquals("low", resolveTaskDefaults(listOf(model), "a", "xhigh", "b", "high").reasoningEffort)
        assertEquals("medium", resolveTaskDefaults(listOf(model.copy(defaultReasoningEffort = "")),
            null, null, null, null).reasoningEffort)
    }

    @Test fun customModelsSurviveAnIncompleteCatalog() {
        assertEquals("medium", resolveTaskDefaults(listOf(model), "custom", null, "a", "high").reasoningEffort)
        assertEquals("high", resolveTaskDefaults(emptyList(), "custom", "high", null, null).reasoningEffort)
        assertNull(resolveTaskDefaults(emptyList(), null, null, null, null).reasoningEffort)
    }
}
