package com.hebo.codex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LocalizationTest {
    private val english = localizedStrings("values")
    private val chinese = localizedStrings("values-zh")

    @Test
    fun allTranslationsHaveMatchingArguments() {
        assertEquals(english.keys, chinese.keys)
        val argument = Regex("%([0-9]+)[$]s")
        fun slots(value: String) = argument.findAll(value).map { it.groupValues[1].toInt() }.sorted().toList()
        for ((key, en) in english) {
            val zh = chinese.getValue(key)
            assertTrue(key, en.isNotBlank() && zh.isNotBlank())
            assertEquals(key, slots(en), slots(zh))
            assertFalse(key, en.any { it in '一'..'龥' })
            val args = Array(slots(en).maxOrNull() ?: 0) { "example" }
            if (args.isNotEmpty()) {
                String.format(Locale.ENGLISH, en, *args)
                String.format(Locale.CHINA, zh, *args)
            }
        }
    }

    @Test
    fun serverNameUsesLocalizedLabel() {
        assertEquals("Server name", english.getValue("server_name"))
        assertEquals("服务器名称", chinese.getValue("server_name"))
        assertFalse("Office Server" in english.values || "Office Server" in chinese.values)
    }
}
