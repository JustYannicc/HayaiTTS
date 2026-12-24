package dev.ahmedmohamed.hayaitts.tts

import dev.ahmedmohamed.hayaitts.tts.SectionLanguages.Choice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SectionLanguagesTest {

    private val german = "Dieser deutsche Satz ist lang genug, um den Kontext zu wechseln."
    private val shortGerman = "Das ist ein kurzer Satz."
    private val english = "This English sentence is long enough to move the context along."
    private val french = "Cette phrase est en français et elle est assez longue."

    private fun detect(text: String): Map<String, Float>? = when (text) {
        german, shortGerman -> mapOf("de" to 0.95f, "nl" to 0.05f)
        english -> mapOf("en" to 0.99f)
        french -> mapOf("fr" to 0.99f, "en" to 0.01f)
        else -> mapOf("de" to 0.5f, "en" to 0.4f)
    }

    private fun assign(vararg texts: String): List<String?> {
        val s = SectionLanguages(setOf("de", "en"), ::detect)
        return texts.map(s::next)
    }

    @Test
    fun `sections switch language and fragments keep the surrounding one`() {
        assertEquals(listOf("en", "de", "de", "en"), assign(english, german, "OK.", english))
    }

    @Test
    fun `a short quote is read in its language without dragging the rest along`() {
        assertEquals(listOf("en", "de", "en"), assign(english, shortGerman, "OK."))
    }

    @Test
    fun `other languages and unsure guesses keep the surrounding language`() {
        assertEquals(listOf("en", "en", "en"), assign(english, french, "Something nobody can really classify."))
    }

    @Test
    fun `before the first confident guess the request's own voice reads`() {
        assertEquals(listOf(null, null, "de"), assign("OK.", french, german))
    }

    @Test
    fun `fragments never reach the detector`() {
        var calls = 0
        val s = SectionLanguages(setOf("de", "en")) { calls++; mapOf("de" to 1f) }
        assertNull(s.next("Guten Morgen!"))
        assertEquals(0, calls)
        assertEquals("de", s.next(german))
        assertEquals(1, calls)
    }

    @Test
    fun `a short Chinese sentence is long enough to detect`() {
        assertEquals("zh", SectionLanguages(setOf("zh", "en")) { mapOf("zh" to 1f) }.next("我明天去北京见你。"))
    }

    @Test
    fun `a missing or failing detector keeps the request's own voice`() {
        assertNull(SectionLanguages(setOf("de", "en")) { null }.next(german))
        assertNull(SectionLanguages(setOf("de", "en")) { error("no classifier") }.next(german))
    }

    @Test
    fun `old and new codes for one language match`() {
        assertEquals("id", SectionLanguages.base("in-ID"))
        assertEquals("id", SectionLanguages(setOf("id", "en")) { mapOf("in" to 1f) }.next("Kalimat ini cukup panjang."))
    }

    @Test
    fun `other languages get their default voice and the main voice keeps its own`() {
        assertEquals(
            mapOf("en" to Choice("amy", "en-US"), "de" to Choice("thorsten", "de-DE")),
            SectionLanguages.choices("amy", listOf("en-US"), mapOf("de-DE" to "thorsten")),
        )
    }

    @Test
    fun `the main voice wins where it is one of several defaults for a language`() {
        assertEquals(
            Choice("amy", "en-US"),
            SectionLanguages.choices(
                "amy", listOf("en-US"), mapOf("en-GB" to "alan", "en-US" to "amy", "de-DE" to "thorsten"),
            )?.get("en"),
        )
    }

    @Test
    fun `a multilingual main voice leaves a language to the voice pinned for it`() {
        assertEquals(
            mapOf("zh" to Choice("huayan", "zh-CN"), "en" to Choice("kokoro", "en-US")),
            SectionLanguages.choices("kokoro", listOf("zh-CN", "en-US"), mapOf("en-US" to "kokoro", "zh-CN" to "huayan")),
        )
    }

    @Test
    fun `nothing to switch to turns the feature off`() {
        assertNull(SectionLanguages.choices("amy", listOf("en-US"), emptyMap()))
        assertNull(SectionLanguages.choices("amy", listOf("en-US"), mapOf("en-US" to "amy")))
    }
}
