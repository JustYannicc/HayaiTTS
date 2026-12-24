package dev.ahmedmohamed.hayaitts.tts

/**
 * Picks the language of each section of one request, in reading order.
 *
 * Only [languages] (base codes such as `de`) can be picked; a guess outside
 * them is ignored. A section that is too short or has no confident guess
 * keeps the surrounding language, since language id is unreliable on
 * fragments; before the first confident guess that is null, meaning the
 * request's own voice. Only a longer section changes what "surrounding"
 * means, so one short quote doesn't drag the text after it along.
 *
 * [detect] maps text to language -> confidence (0..1), or null when no
 * detection is available.
 */
class SectionLanguages(
    private val languages: Set<String>,
    private val detect: (String) -> Map<String, Float>?,
) {
    private var surrounding: String? = null

    fun next(text: String): String? {
        val length = TextSections.weight(text)
        if (length < MIN_DETECT_LENGTH) return surrounding
        val guess = runCatching { detect(text) }.getOrNull()
            ?.mapKeys { base(it.key) }
            ?.filterKeys { it in languages }
            ?.maxByOrNull { it.value }
            ?.takeIf { it.value >= CONFIDENT }
            ?.key
            ?: return surrounding
        if (length >= MOVE_SURROUNDING_LENGTH) surrounding = guess
        return guess
    }

    /** A voice for one language; [locale] is the tag to synthesize with. */
    data class Choice(val voiceId: String, val locale: String)

    companion object {
        /** In [TextSections.weight] units: Latin letters, or about a quarter as many CJK ones. */
        const val MIN_DETECT_LENGTH = 20
        const val MOVE_SURROUNDING_LENGTH = 48
        const val CONFIDENT = 0.8f

        /** Codes `java.util.Locale` still uses on older Android versions. */
        private val RENAMED = mapOf("in" to "id", "iw" to "he", "ji" to "yi")

        /** `de-DE` -> `de`. */
        fun base(tag: String): String =
            tag.substringBefore('-').lowercase().let { RENAMED[it] ?: it }

        /**
         * The voice for each language a request may switch between: the
         * user's per-locale default voices ([defaults], locale -> voice id),
         * and [mainVoiceId] for the languages it speaks itself unless only
         * another voice is the default there. Null when nothing would ever be
         * read by another voice.
         */
        fun choices(
            mainVoiceId: String,
            mainLanguages: List<String>,
            defaults: Map<String, String>,
        ): Map<String, Choice>? {
            val byLanguage = defaults.entries.sortedBy { it.key }.groupBy { base(it.key) }
            val out = HashMap<String, Choice>()
            for ((language, entries) in byLanguage) {
                val entry = entries.firstOrNull { it.value == mainVoiceId } ?: entries.first()
                out[language] = Choice(entry.value, entry.key)
            }
            for (tag in mainLanguages) if (base(tag) !in out) out[base(tag)] = Choice(mainVoiceId, tag)
            return out.takeIf { m -> m.values.any { it.voiceId != mainVoiceId } }
        }
    }
}
