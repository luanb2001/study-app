package com.example.myapplication

import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element

/** A text missing in the default language closes the app, and a wrong parameter does it when the text is shown. */
class TranslationsTest {
    private val default = this.texts("values")
    private val portuguese = this.texts("values-pt")
    private val spanish = this.texts("values-es")

    @Test
    fun everyLanguageHasTheSameTexts() {
        assertEquals(this.portuguese.keys, this.default.keys)
        assertEquals(this.portuguese.keys, this.spanish.keys)
    }

    @Test
    fun everyTranslationKeepsTheParameters() {

        for ((name, text) in this.portuguese) {
            assertEquals("Inglês: $name", this.parameters(text), this.parameters(this.default.getValue(name)))
            assertEquals("Espanhol: $name", this.parameters(text), this.parameters(this.spanish.getValue(name)))
        }

    }

    @Test
    fun datesFollowTheOrderOfEachLanguage() {
        assertEquals("December 1, 2026", this.longDate(this.default))
        assertEquals("1 de dezembro de 2026", this.longDate(this.portuguese))
        assertEquals("1 de diciembre de 2026", this.longDate(this.spanish))
    }

    private fun longDate(texts: Map<String, String>): String {
        val pattern = texts.getValue("date_format_long").replace("\\'", "'")
        val locale = Locale.forLanguageTag(texts.getValue("app_language_tag"))

        return LocalDate.of(2026, 12, 1).format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    private fun parameters(text: String): List<String> =
        Regex("""%(\d\$)?\d*[ds]""").findAll(text).map { it.value }.sorted().toList()

    /** Texts by name; each quantity of a plural is a text of its own. */
    private fun texts(folder: String): Map<String, String> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/$folder/strings.xml"))
        val strings = document.getElementsByTagName("string")
        val items = document.getElementsByTagName("item")

        return (0 until strings.length).map { strings.item(it) as Element }
            .associate { it.getAttribute("name") to it.textContent } +
            (0 until items.length).map { items.item(it) as Element }.associate {
                val plural = (it.parentNode as Element).getAttribute("name")
                "$plural/${it.getAttribute("quantity")}" to it.textContent
            }
    }
}
