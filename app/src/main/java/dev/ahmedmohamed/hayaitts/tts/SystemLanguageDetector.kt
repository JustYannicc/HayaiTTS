package dev.ahmedmohamed.hayaitts.tts

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.textclassifier.TextClassificationManager
import android.view.textclassifier.TextLanguage

/**
 * Language id through Android's TextClassifier (API 29+), so no model ships
 * with the app. That is a system component the phone's maker can replace;
 * the API doesn't promise how it works inside.
 *
 * Use one instance per request, off the main thread: the call blocks, and
 * after one slow answer the instance gives up so it can't stall every
 * sentence.
 */
class SystemLanguageDetector(private val context: Context) : (String) -> Map<String, Float>? {

    private var tooSlow = false

    override fun invoke(text: String): Map<String, Float>? {
        if (tooSlow || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val classifier = context.getSystemService(TextClassificationManager::class.java)?.textClassifier
            ?: return null
        val startedAt = SystemClock.elapsedRealtime()
        val result = classifier.detectLanguage(TextLanguage.Request.Builder(text).build())
        tooSlow = SystemClock.elapsedRealtime() - startedAt > SLOW_MS
        val scores = HashMap<String, Float>()
        for (i in 0 until result.localeHypothesisCount) {
            val locale = result.getLocale(i)
            // Script variants (`zh`, `zh-Latn`) share a language; keep the best score.
            scores[locale.language] = maxOf(scores[locale.language] ?: 0f, result.getConfidenceScore(locale))
        }
        return scores
    }

    companion object {
        private const val SLOW_MS = 1_000L

        val isSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    }
}
