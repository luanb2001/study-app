package com.example.myapplication.feature.study.domain

import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Builds flashcards on the device from what the user wrote about each study, without
 * the AI. Definitions ("X é Y") become questions, other sentences become gaps to fill,
 * and the dates, sessions and minutes become questions about the user's own progress.
 */
internal object StudyNotesFlashcards {
    private const val MIN_CARDS = 3
    private const val MAX_TERM_LENGTH = 60
    private const val MIN_ANSWER_LENGTH = 3
    private const val MIN_GAP_SENTENCE_WORDS = 5
    private const val MIN_GAP_WORD_LENGTH = 5
    private const val MAX_ANSWER_LENGTH = 400
    private const val MINUTES_PER_HOUR = 60

    private val locale = Locale.forLanguageTag("pt-BR")
    private val dayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", this.locale)
    private val sentenceEnd = Regex("""(?<=[.!?;])\s+|\n+""")
    private val definitions = listOf(
        Regex("""^(.{2,60}?)\s+significa\s+(.+)$""", RegexOption.IGNORE_CASE) to "O que significa %s?",
        Regex("""^(.{2,60}?)\s+serve para\s+(.+)$""", RegexOption.IGNORE_CASE) to "Para que serve %s?",
        Regex("""^(.{2,60}?)\s+são\s+(.+)$""", RegexOption.IGNORE_CASE) to "O que são %s?",
        Regex("""^(.{2,60}?)\s+é\s+(.+)$""", RegexOption.IGNORE_CASE) to "O que é %s?",
        Regex("""^([^:]{2,60}):\s*(.+)$""") to "O que é %s?",
        Regex("""^(.{2,60}?)\s+[-–—]\s+(.+)$""") to "O que é %s?"
    )
    private val commonWords = setOf(
        "sobre", "entre", "quando", "porque", "também", "depois", "antes", "ainda", "outro", "outra",
        "outros", "outras", "sempre", "nunca", "muito", "muitos", "muita", "muitas", "estudo", "estudei",
        "aprendi", "revisei", "foram", "sendo", "tinha", "podem", "pode", "deve", "devem", "cada", "todos"
    )

    fun build(request: FlashcardGenerationRequest): List<Flashcard> {
        val notes = this.notesOf(request)
        val sentences = notes.flatMap { it.split(this.sentenceEnd) }
            .map { it.trim().trimEnd('.', ';', '!', '?').trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val cards = mutableListOf<Flashcard>()

        sentences.mapNotNullTo(cards) { this.definitionCard(it) }
        sentences.mapNotNullTo(cards) { sentence -> this.gapCard(sentence).takeIf { this.definitionCard(sentence) == null } }

        request.studies
            .filter { it.description.isNotBlank() }
            .sortedByDescending { it.date }
            .mapTo(cards) { study ->
                Flashcard(
                    question = "O que você estudou de ${request.subject} em ${study.date.format(this.dayFormatter)}?",
                    answer = study.description.trim().take(MAX_ANSWER_LENGTH)
                )
            }

        this.progressCard(request)?.let { cards += it }

        val unique = cards.distinctBy { it.question.lowercase(this.locale) }

        if (unique.size >= MIN_CARDS) return unique.take(request.cardCount.coerceAtLeast(MIN_CARDS))

        return (unique + this.reflectionCards(request.subject, notes)).distinctBy { it.question }.take(MIN_CARDS)
    }

    private fun notesOf(request: FlashcardGenerationRequest): List<String> =
        (request.studies.map { it.description } + request.studySummaries)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    private fun definitionCard(sentence: String): Flashcard? {

        for ((pattern, question) in this.definitions) {
            val match = pattern.find(sentence) ?: continue
            val term = match.groupValues[1].trim()
            val answer = match.groupValues[2].trim()

            if (term.length > MAX_TERM_LENGTH || answer.length < MIN_ANSWER_LENGTH) continue

            return Flashcard(
                question = question.format(term),
                answer = answer.replaceFirstChar { it.titlecase(this.locale) }.take(MAX_ANSWER_LENGTH)
            )
        }

        return null
    }

    /** Hides the most specific word of the sentence: the longest one that is not a common word. */
    private fun gapCard(sentence: String): Flashcard? {
        val words = sentence.split(Regex("""\s+"""))

        if (words.size < MIN_GAP_SENTENCE_WORDS) return null

        val hidden = words
            .map { it.trim(',', '(', ')', '"', '\'') }
            .filter { it.length >= MIN_GAP_WORD_LENGTH && it.lowercase(this.locale) !in this.commonWords }
            .maxByOrNull { it.length }
            ?: return null

        return Flashcard(
            question = "Complete: ${sentence.replaceFirst(hidden, "_____")}",
            answer = "$hidden\n\n$sentence".take(MAX_ANSWER_LENGTH)
        )
    }

    private fun progressCard(request: FlashcardGenerationRequest): Flashcard? {
        val studies = request.studies.takeIf { it.isNotEmpty() } ?: return null
        val minutes = studies.sumOf { it.durationMinutes }
        val sessions = studies.sumOf { it.sessionCount }
        val first = studies.minOf { it.date }.format(this.dayFormatter)
        val last = studies.maxOf { it.date }.format(this.dayFormatter)
        val time = if (minutes < MINUTES_PER_HOUR) {
            "$minutes min"
        } else {
            "${minutes / MINUTES_PER_HOUR} h ${minutes % MINUTES_PER_HOUR} min"
        }
        val records = if (studies.size == 1) "1 estudo" else "${studies.size} estudos"
        val period = if (first == last) "em $first" else "de $first a $last"

        return Flashcard(
            question = "Quanto você já se dedicou a ${request.subject}?",
            answer = "$records, $sessions sessões e $time, $period."
        )
    }

    private fun reflectionCards(subject: String, notes: List<String>): List<Flashcard> {
        val answer = notes.joinToString("\n\n").take(MAX_ANSWER_LENGTH)
            .ifBlank { "Escreva um resumo ao registrar o próximo estudo de $subject para ter respostas aqui." }

        return listOf(
            Flashcard("Qual foi a ideia principal que você estudou em $subject?", answer),
            Flashcard("Explique $subject com suas palavras, como se ensinasse alguém.", answer),
            Flashcard("Que dúvida sobre $subject você ainda precisa resolver?", answer)
        )
    }
}
