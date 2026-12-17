package com.hebo.codex

import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

// Local JVM tests have no Android Resources. Exercise the same Chinese strings as the UI.
internal class TestTextSource : AppTextSource {
    private val values = localizedStrings("values-zh").mapKeys { (name, _) ->
        R.string::class.java.getField(name).getInt(null)
    }

    override fun resolve(id: Int, args: Array<out Any?>): String =
        String.format(Locale.CHINA, values.getValue(id), *args)
}

internal fun localizedStrings(directory: String): Map<String, String> {
    val file = File("src/main/res/$directory/strings.xml")
    val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
    return (0 until nodes.length).associate { index ->
        val item = nodes.item(index)
        item.attributes.getNamedItem("name").nodeValue to item.textContent.trim('"').replace("\\n", "\n")
    }
}
