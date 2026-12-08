package com.example

import android.service.textservice.SpellCheckerService
import android.view.textservice.SentenceSuggestionsInfo
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo

class RgbSpellCheckerService : SpellCheckerService() {

    override fun createSession(): Session = RgbSpellSession()

    private inner class RgbSpellSession : Session() {
        override fun onCreate() {
            // Session ready across configured spellchecker subtypes
        }

        private fun hasAnyLetterCodePoint(s: String): Boolean {
            var i = 0
            while (i < s.length) {
                val cp = Character.codePointAt(s, i)
                if (Character.isLetter(cp)) return true
                i += Character.charCount(cp)
            }
            return false
        }

        override fun onGetSuggestions(textInfo: TextInfo?, suggestionsLimit: Int): SuggestionsInfo {
            val word = textInfo?.text?.trim() ?: ""
            if (!KeyboardPrefs.isSpellCheckWaveEnabled(this@RgbSpellCheckerService) ||
                word.isEmpty() ||
                !hasAnyLetterCodePoint(word)
            ) {
                return SuggestionsInfo(0, emptyArray())
            }

            val suggestions = buildSuggestionsForWord(word, suggestionsLimit)
            return SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO, suggestions)
        }

        override fun onGetSentenceSuggestionsMultiple(
            textInfos: Array<out TextInfo>?,
            suggestionsLimit: Int
        ): Array<SentenceSuggestionsInfo> {
            if (textInfos.isNullOrEmpty()) return emptyArray()
            val waveOn = KeyboardPrefs.isSpellCheckWaveEnabled(this@RgbSpellCheckerService)

            return Array(textInfos.size) { idx ->
                val info = textInfos[idx]
                val rawText = info.text ?: ""
                if (!waveOn || rawText.isBlank()) {
                    return@Array SentenceSuggestionsInfo(emptyArray(), IntArray(0), IntArray(0))
                }

                val wordMatches = Regex("\\S+").findAll(rawText)
                    .filter { hasAnyLetterCodePoint(it.value) }
                    .toList()

                if (wordMatches.isEmpty()) {
                    return@Array SentenceSuggestionsInfo(emptyArray(), IntArray(0), IntArray(0))
                }

                val infos = Array(wordMatches.size) { i ->
                    val token = wordMatches[i].value
                    val suggs = buildSuggestionsForWord(token, suggestionsLimit)
                    SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO, suggs)
                }
                val offsets = IntArray(wordMatches.size) { i -> wordMatches[i].range.first }
                val lengths = IntArray(wordMatches.size) { i -> wordMatches[i].value.length }
                SentenceSuggestionsInfo(infos, offsets, lengths)
            }
        }

        private fun buildSuggestionsForWord(word: String, limit: Int): Array<String> {
            val maxItems = limit.coerceIn(1, 6)
            return try {
                val learned = KeyboardPrefs.getLearnedWordsRanked(this@RgbSpellCheckerService)
                val list = HinglishTranslator.suggestWordCompletions(
                    prefix = word,
                    limit = maxItems,
                    learnedWords = learned
                )
                if (list.isNotEmpty()) list.take(maxItems).toTypedArray() else arrayOf(word)
            } catch (_: Exception) {
                arrayOf(word)
            }
        }
    }
}
