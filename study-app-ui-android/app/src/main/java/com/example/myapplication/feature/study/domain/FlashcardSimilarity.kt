package com.example.myapplication.feature.study.domain

import java.text.Normalizer
import java.util.Locale

/** Compares questions by their relevant words, without a network call. */
internal object FlashcardSimilarity {
    private const val MIN_SHARED_WORDS = 3
    private const val SAME_QUESTION_RATIO = 0.85
    private const val RELATED_QUESTION_RATIO = 0.6
    private val accents = Regex("\\p{M}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")
    private val commonWords = setOf(
        "a", "as", "o", "os", "um", "uma", "uns", "umas", "e", "ou", "de", "da", "das", "do", "dos", "em", "no", "na",
        "nos", "nas", "por", "para", "com", "entre", "ao", "aos", "que", "qual", "quais", "como", "quando", "onde",
        "porque", "se", "sao", "ser", "foi", "deve", "cada", "principal", "principais"
    )

    /** Nearly the same wording. One different keyword in a short question still makes it a new one. */
    fun isSameQuestion(first: String, second: String): Boolean {

        if (first.trim().equals(second.trim(), ignoreCase = true)) return true

        val firstWords = this.keywords(first)
        val secondWords = this.keywords(second)
        val shared = firstWords.intersect(secondWords).size

        return shared >= MIN_SHARED_WORDS && shared >= firstWords.union(secondWords).size * SAME_QUESTION_RATIO
    }

    /** Questions about the same point, which should not come one after the other. */
    fun isRelatedQuestion(first: String, second: String): Boolean {
        val firstWords = this.keywords(first)
        val secondWords = this.keywords(second)
        val shared = firstWords.intersect(secondWords).size

        return shared >= MIN_SHARED_WORDS && shared >= minOf(firstWords.size, secondWords.size) * RELATED_QUESTION_RATIO
    }

    private fun keywords(question: String): Set<String> =
        Normalizer.normalize(question.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(this.accents, "")
            .split(this.separators)
            .filter { it.isNotEmpty() && it !in this.commonWords }
            .toSet()
}
