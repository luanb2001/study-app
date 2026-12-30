package com.example.myapplication.feature.study.domain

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

    private val sentenceEnd = Regex("""(?<=[.!?;])\s+|\n+""")
    // Notes can be in any language of the app, whatever the one on screen.
    private val definitions = listOf<Pair<Regex, StudyNotesTexts.(String) -> String>>(
        this.definedBy("significa|means") to StudyNotesTexts::meaning,
        this.definedBy("serve para|sirve para|is used for|is used to") to StudyNotesTexts::purpose,
        this.definedBy("são|son|are") to StudyNotesTexts::pluralDefinition,
        this.definedBy("é|es|is") to StudyNotesTexts::definition,
        Regex("""^([^:]{2,60}):\s*(.+)$""") to StudyNotesTexts::definition,
        Regex("""^(.{2,60}?)\s+[-–—]\s+(.+)$""") to StudyNotesTexts::definition
    )
    private val commonWords = setOf(
        "sobre", "entre", "quando", "porque", "também", "depois", "antes", "ainda", "outro", "outra",
        "outros", "outras", "sempre", "nunca", "muito", "muitos", "muita", "muitas", "estudo", "estudei",
        "aprendi", "revisei", "foram", "sendo", "tinha", "podem", "pode", "deve", "devem", "cada", "todos",
        "about", "between", "because", "after", "before", "still", "other", "others", "always", "never",
        "study", "studied", "learned", "reviewed", "being", "could", "should", "would", "every", "which",
        "where", "there", "their", "these", "those", "through", "cuando", "también", "después", "todavía",
        "otros", "otras", "siempre", "mucho", "muchos", "mucha", "muchas", "estudio", "estudié", "aprendí",
        "repasé", "fueron", "siendo", "tenía", "pueden", "puede", "deben", "donde"
    )

    private fun definedBy(verbs: String): Regex =
        Regex("""^(.{2,60}?)\s+(?:$verbs)\s+(.+)$""", RegexOption.IGNORE_CASE)

    fun build(request: FlashcardGenerationRequest, texts: StudyNotesTexts): List<Flashcard> {
        val notes = this.notesOf(request)
        val sentences = notes.flatMap { it.split(this.sentenceEnd) }
            .map { it.trim().trimEnd('.', ';', '!', '?').trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val cards = mutableListOf<Flashcard>()

        sentences.mapNotNullTo(cards) { this.definitionCard(it, texts) }
        sentences.mapNotNullTo(cards) { sentence ->
            this.gapCard(sentence, texts).takeIf { this.definitionCard(sentence, texts) == null }
        }

        request.studies
            .filter { it.description.isNotBlank() }
            .sortedByDescending { it.date }
            .mapTo(cards) { study ->
                Flashcard(
                    question = texts.studiedOn(request.subject, study.date),
                    answer = study.description.trim().take(MAX_ANSWER_LENGTH)
                )
            }

        this.progressCard(request, texts)?.let { cards += it }

        val unique = cards.distinctBy { it.question.lowercase(texts.locale) }

        if (unique.size >= MIN_CARDS) return unique.take(request.cardCount.coerceAtLeast(MIN_CARDS))

        return (unique + this.reflectionCards(request.subject, notes, texts)).distinctBy { it.question }.take(MIN_CARDS)
    }

    private fun notesOf(request: FlashcardGenerationRequest): List<String> =
        (request.studies.map { it.description } + request.studySummaries)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    private fun definitionCard(sentence: String, texts: StudyNotesTexts): Flashcard? {

        for ((pattern, question) in this.definitions) {
            val match = pattern.find(sentence) ?: continue
            val term = match.groupValues[1].trim()
            val answer = match.groupValues[2].trim()

            if (term.length > MAX_TERM_LENGTH || answer.length < MIN_ANSWER_LENGTH) continue

            return Flashcard(
                question = texts.question(term),
                answer = answer.replaceFirstChar { it.titlecase(texts.locale) }.take(MAX_ANSWER_LENGTH)
            )
        }

        return null
    }

    /** Hides the most specific word of the sentence: the longest one that is not a common word. */
    private fun gapCard(sentence: String, texts: StudyNotesTexts): Flashcard? {
        val words = sentence.split(Regex("""\s+"""))

        if (words.size < MIN_GAP_SENTENCE_WORDS) return null

        val hidden = words
            .map { it.trim(',', '(', ')', '"', '\'') }
            .filter { it.length >= MIN_GAP_WORD_LENGTH && it.lowercase(texts.locale) !in this.commonWords }
            .maxByOrNull { it.length }
            ?: return null

        return Flashcard(
            question = texts.gap(sentence.replaceFirst(hidden, "_____")),
            answer = "$hidden\n\n$sentence".take(MAX_ANSWER_LENGTH)
        )
    }

    private fun progressCard(request: FlashcardGenerationRequest, texts: StudyNotesTexts): Flashcard? {
        val studies = request.studies.takeIf { it.isNotEmpty() } ?: return null
        val progress = StudyNotesProgress(
            studies = studies.size,
            sessions = studies.sumOf { it.sessionCount },
            minutes = studies.sumOf { it.durationMinutes },
            firstDay = studies.minOf { it.date },
            lastDay = studies.maxOf { it.date }
        )

        return Flashcard(
            question = texts.progressQuestion(request.subject),
            answer = texts.progressAnswer(progress)
        )
    }

    private fun reflectionCards(subject: String, notes: List<String>, texts: StudyNotesTexts): List<Flashcard> {
        val answer = notes.joinToString("\n\n").take(MAX_ANSWER_LENGTH).ifBlank { texts.withoutNotes(subject) }

        return texts.reflections(subject).map { Flashcard(it, answer) }
    }
}
