package com.example.myapplication

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.data.local.FlashcardConsentStore
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.LocalStudyRepository
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardChoiceBuilder
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardReviewLoader
import com.example.myapplication.feature.study.domain.FlashcardReviewSettings
import com.example.myapplication.feature.study.domain.FlashcardStudyMetadata
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.SpacedRepetitionSchedule
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.ui.FlashcardReviewEntry
import com.example.myapplication.feature.study.ui.FlashcardReviewScreen
import com.example.myapplication.ui.theme.StudyTheme
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashcardReviewUiTest : OfflineStudyUiTest() {
    private val subject = "Física"
    private val owner = UUID.randomUUID().toString()
    private val databaseName = "review-${this.owner}.db"
    private val generator = FakeGenerator()
    @Volatile private var exits = 0
    private lateinit var studyDatabase: StudyDatabase
    private lateinit var studyRepository: LocalStudyRepository

    @Before
    fun setUp() {
        this.assertOfflineAndSignedOut()
        this.studyDatabase = StudyDatabase(this.context, this.databaseName)
        this.studyDatabase.replaceStudies(
            this.owner, listOf(StudyEntry(LocalDate.now(), this.subject, "Forças e movimento.", 25))
        )
        this.studyDatabase.replaceReviews(this.owner, listOf(ReviewSchedule(this.subject, LocalDate.now(), 1)))
        this.studyRepository = LocalStudyRepository(
            this.context,
            LocalStudyDataStore(this.context, this.owner, this.studyDatabase),
            ReviewScheduleStore(this.context, this.owner, this.studyDatabase),
            authenticatedAccountId = null,
            accountId = this.owner
        )
    }

    @After
    fun tearDown() {
        this.studyDatabase.close()
        this.context.deleteDatabase(this.databaseName)
    }

    @Test
    fun reviewsSavedAndGeneratedCardsAndAdjustsTheNextReview() {
        val saved = (1..3).map { StoredFlashcard(this.subject, "Salva $it", "Resposta") }
        runBlocking {
            assertTrue(this@FlashcardReviewUiTest.studyRepository.saveGeneratedFlashcards(saved))
            assertTrue(this@FlashcardReviewUiTest.studyRepository.linkNotionPage(
                " física ", "conexao", "pagina", "Leis de Newton"
            ))
        }

        this.launch { scenario ->
            this.awaitVisible(this.context.getString(R.string.flashcard_progress, 1, 10))
            val request = this.generator.requests.single()
            assertEquals(7, request.cardCount)
            assertEquals(saved.map { it.question }.toSet(), request.previousQuestions.toSet())
            assertEquals(listOf(NotionPageLink("conexao", "pagina")), request.notionPages)
            assertEquals("Forças e movimento.", request.studies.single().description)

            this.rate(1..4, 10, R.string.flashcard_hard)
            scenario.recreate()
            this.show(scenario)
            this.rate(5..5, 10, R.string.flashcard_hard)
            this.rate(6..10, 10, R.string.flashcard_easy)
            this.awaitVisible(this.context.getString(R.string.flashcards_next_count, 12))
            this.awaitVisible(this.context.getString(R.string.flashcards_completed_title))
        }

        assertEquals(1, this.generator.requests.size)
        assertEquals(
            listOf("", "Forças e movimento."), this.studyDatabase.loadStudies(this.owner).map { it.description }.sorted()
        )
        assertEquals(LocalDate.now().plusDays(7), this.studyDatabase.loadReviews(this.owner).single().dueDate)
        assertEquals(10, this.studyDatabase.loadFlashcards(this.owner).size)

        val state = this.studyDatabase.loadFlashcardReviewState(this.owner, this.subject)
        val difficult = state.ratings.filterValues { it.difficulty == ReviewDifficulty.HARD }.keys
        val easy = state.ratings.keys - difficult
        val next = runBlocking { this@FlashcardReviewUiTest.loader().load(this@FlashcardReviewUiTest.subject) }
        assertEquals(12, next.cards.size)
        assertEquals(7, this.generator.requests.last().cardCount)
        assertTrue(next.cards.map { it.id }.containsAll(difficult))
        assertTrue(next.cards.none { it.id in easy })
    }

    @Test
    fun retriesWithoutCardsAndFallsBackToSavedOnesWhenGenerationFails() {
        this.generator.failure = FlashcardGenerationError.CONNECTION
        this.launch {
            this.awaitVisible(this.context.getString(R.string.flashcards_generation_connection))
            this.generator.failure = null
            this.click(this.context.getString(R.string.flashcards_retry))
            this.awaitVisible(this.context.getString(R.string.flashcard_progress, 1, 10))
        }

        val cards = this.studyDatabase.loadFlashcards(this.owner)
        this.studyDatabase.completeFlashcardReviewAndEnqueue(
            this.owner, "sessao", this.subject, cards.associate { it.id to ReviewDifficulty.EASY }, 5
        )
        this.generator.failure = FlashcardGenerationError.QUOTA
        this.launch {
            this.awaitVisible(this.context.getString(R.string.flashcards_review_saved_only))
            this.awaitVisible(this.context.getString(R.string.flashcard_progress, 1, 8))
        }
    }

    @Test
    fun startsWithSavedCardsWhileGeneratingAndConfirmsBeforeLeaving() {
        val saved = (1..2).map { StoredFlashcard(this.subject, "Salva $it", "Resposta") }
        runBlocking { assertTrue(this@FlashcardReviewUiTest.studyRepository.saveGeneratedFlashcards(saved)) }
        this.generator.gate = CompletableDeferred()

        this.launch { scenario ->
            this.awaitVisible(this.context.getString(R.string.flashcards_preparing_more))
            this.rate(1..2, 2, R.string.flashcard_easy)
            this.awaitVisible(this.context.getString(R.string.flashcards_continue_without_new))
            this.click(this.context.getString(R.string.back))
            this.click(this.context.getString(R.string.flashcards_exit_dismiss))
            assertEquals(0, this.exits)

            // The answers already given keep their place when the new questions arrive.
            this.generator.gate?.complete(Unit)
            this.awaitVisible(this.context.getString(R.string.flashcard_progress, 3, 10))
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            this.click(this.context.getString(R.string.flashcards_exit_confirm))
            assertEquals(1, this.exits)
        }

        assertTrue(this.studyDatabase.loadFlashcardReviewState(this.owner, this.subject).ratings.isEmpty())
        assertEquals(LocalDate.now(), this.studyDatabase.loadReviews(this.owner).single().dueDate)
    }

    @Test
    fun answersMultipleChoiceQuestionsAndRatesByTheChoice() {
        val saved = (1..2).map {
            StoredFlashcard(this.subject, "Escolha $it", "Newton", wrongOptions = listOf("Pascal", "Joule", "Watt"))
        }
        runBlocking { assertTrue(this@FlashcardReviewUiTest.studyRepository.saveGeneratedFlashcards(saved)) }
        this.generator.failure = FlashcardGenerationError.REMOTE
        val confirm = this.context.getString(R.string.flashcard_confirm_choice)

        this.launch {
            this.awaitVisible(this.context.getString(R.string.flashcard_progress, 1, 2))
            this.assertDisabled(confirm)
            this.click("Pascal", scroll = true)
            this.click("Joule", scroll = true)
            this.click(confirm)
            this.awaitVisible(this.context.getString(R.string.flashcard_choice_wrong_help), scroll = true)
            this.assertNotVisible(this.context.getString(R.string.flashcard_choice_hard))
            this.click(this.context.getString(R.string.flashcard_next))

            this.awaitVisible(this.context.getString(R.string.flashcard_progress, 2, 2))
            this.click("Newton", scroll = true)
            this.click(confirm)
            this.awaitVisible(this.context.getString(R.string.flashcard_choice_right), scroll = true)
            this.click(this.context.getString(R.string.flashcard_choice_hard))
            this.awaitVisible(this.context.getString(R.string.flashcards_completed_title))
        }

        val ratings = this.studyDatabase.loadFlashcardReviewState(this.owner, this.subject).ratings
        assertEquals(listOf(ReviewDifficulty.AGAIN, ReviewDifficulty.HARD), ratings.values.map { it.difficulty }.sorted())
    }

    @Test
    fun explainsTheRightAndTheChosenOptionAndOpensTheOthersOnRequest() {
        val card = StoredFlashcard(
            this.subject, "Unidade de força?", "Newton", wrongOptions = listOf("Pascal", "Joule", "Watt"),
            explanations = listOf("Motivo newton", "Motivo pascal", "Motivo joule", "Motivo watt")
        )
        runBlocking { assertTrue(this@FlashcardReviewUiTest.studyRepository.saveGeneratedFlashcards(listOf(card))) }
        this.generator.failure = FlashcardGenerationError.REMOTE

        this.launch { scenario ->
            this.awaitVisible(this.context.getString(R.string.flashcard_progress, 1, 1))
            this.assertNotVisible("Motivo newton")
            this.click("Pascal", scroll = true)
            this.click(this.context.getString(R.string.flashcard_confirm_choice))
            this.awaitVisible("Motivo newton", scroll = true)
            this.awaitVisible("Motivo pascal", scroll = true)
            this.awaitVisible(this.context.getString(R.string.flashcard_choice_wrong_help))
            this.assertNotVisible("Motivo joule")

            this.click("Joule", scroll = true)
            this.awaitVisible("Motivo joule", scroll = true)
            this.assertNotVisible("Motivo watt")
            scenario.recreate()
            this.show(scenario)
            this.awaitVisible("Motivo joule", scroll = true)
            this.click("Joule", scroll = true)
            this.assertNotVisible("Motivo joule")

            this.click(this.context.getString(R.string.flashcard_next))
            this.awaitVisible(this.context.getString(R.string.flashcards_completed_title))
        }
    }

    @Test
    fun olderCardsGetTheirOwnWrongOptionsOnceAndTheOthersKeepRevealing() {
        val long = "x".repeat(301)
        val old = listOf(
            StoredFlashcard(this.subject, "Unidade de força?", "Newton"),
            StoredFlashcard(this.subject, "Unidade de energia?", "Joule"),
            StoredFlashcard(this.subject, "Explique a inércia.", long)
        )
        runBlocking { assertTrue(this@FlashcardReviewUiTest.studyRepository.saveGeneratedFlashcards(old)) }
        this.generator.failure = FlashcardGenerationError.REMOTE
        this.generator.wrongOptions["Unidade de força?"] = listOf("Pascal", "Watt", "Volt")
        // Options that repeat the answer are refused, and the card keeps revealing its answer.
        this.generator.wrongOptions["Unidade de energia?"] = listOf("joule ", "Watt", "Volt")
        // A long answer comes back with a short version, which stands among the choices.
        this.generator.wrongOptions["Explique a inércia."] = listOf("Atrito", "Gravidade", "Empuxo")
        this.generator.shortAnswers["Explique a inércia."] = " Tendência de manter o movimento "

        val deck = runBlocking { this@FlashcardReviewUiTest.loader().load(this@FlashcardReviewUiTest.subject) }

        val asked = this.generator.optionRequests.single()
        // The review keeps related questions apart, so the order may change.
        assertEquals(
            setOf("Unidade de força?", "Unidade de energia?", "Explique a inércia."), asked.map { it.question }.toSet()
        )
        assertEquals("Forças e movimento.", this.generator.optionStudies.single().single().description)
        val saved = this.studyDatabase.loadFlashcards(this.owner).associateBy { it.question }
        assertEquals(listOf("Pascal", "Watt", "Volt"), saved.getValue("Unidade de força?").wrongOptions)
        assertTrue(saved.getValue("Unidade de energia?").wrongOptions.isEmpty())
        assertEquals(listOf("Atrito", "Gravidade", "Empuxo"), saved.getValue("Explique a inércia.").wrongOptions)
        assertEquals("Tendência de manter o movimento", saved.getValue("Explique a inércia.").shortAnswer)
        assertNull(saved.getValue("Unidade de força?").shortAnswer)
        assertEquals(
            listOf("Pascal", "Watt", "Volt"), deck.cards.single { it.question == "Unidade de força?" }.wrongOptions
        )
        assertTrue(
            this.studyDatabase.pendingChanges(this.owner, 50).any { change ->
                change.payload?.optJSONArray("wrongOptions")?.getString(0) == "Pascal"
            }
        )

        val next = runBlocking { this@FlashcardReviewUiTest.loader().load(this@FlashcardReviewUiTest.subject) }
        assertEquals(listOf("Unidade de energia?"), this.generator.optionRequests.last().map { it.question })

        // Whatever the order of the review, only the card without valid options keeps revealing its answer.
        val withChoices = next.cards.associate { card ->
            card.question to (FlashcardChoiceBuilder.build(
                Flashcard(card.question, card.answer, card.wrongOptions, card.shortAnswer), seed = 1
            ) != null)
        }
        assertEquals(
            mapOf("Unidade de força?" to true, "Unidade de energia?" to false, "Explique a inércia." to true),
            withChoices
        )
    }

    @Test
    fun aLongAnswerIsChosenByItsSummaryAndShownInFullAfterConfirming() {
        val full = "Inércia é a tendência de um corpo manter seu estado de repouso ou de movimento. ".repeat(4).trim()
        val card = StoredFlashcard(
            this.subject, "O que é inércia?", full, wrongOptions = listOf("Atrito", "Gravidade", "Empuxo"),
            shortAnswer = "Tendência de manter o movimento"
        )
        runBlocking { assertTrue(this@FlashcardReviewUiTest.studyRepository.saveGeneratedFlashcards(listOf(card))) }
        this.generator.failure = FlashcardGenerationError.REMOTE

        this.launch {
            this.awaitVisible(this.context.getString(R.string.flashcard_progress, 1, 1))
            this.assertNotVisible(full)
            this.click("Tendência de manter o movimento", scroll = true)
            this.click(this.context.getString(R.string.flashcard_confirm_choice))
            this.awaitVisible(this.context.getString(R.string.flashcard_choice_right), scroll = true)
            this.awaitVisible(this.context.getString(R.string.flashcard_full_answer), scroll = true)
            this.awaitVisible(full, scroll = true)
            this.click(this.context.getString(R.string.flashcard_choice_easy), scroll = true)
            this.awaitVisible(this.context.getString(R.string.flashcards_completed_title))
        }
    }

    @Test
    fun continuesWithMoreCardsByChoiceUntilOnlyKnownOnesAreLeft() {
        val saved = (1..25).map { StoredFlashcard(this.subject, "Salva $it", "Resposta $it") }
        runBlocking { assertTrue(this@FlashcardReviewUiTest.studyRepository.saveGeneratedFlashcards(saved)) }
        val more = { count: Int -> this.context.resources.getQuantityString(R.plurals.flashcards_continue_part, count, count) }

        this.launch {
            this.rate(1..10, 10, R.string.flashcard_easy)
            this.awaitVisible(this.context.getString(R.string.flashcards_completed_title))
            this.awaitVisible(this.context.getString(R.string.flashcards_stop_for_today), scroll = true)
            this.click(more(10), scroll = true)

            this.awaitVisible(this.context.getString(R.string.flashcards_review_part_label, 2))
            this.rate(1..10, 10, R.string.flashcard_hard)
            this.click(more(5), scroll = true)

            this.awaitVisible(this.context.getString(R.string.flashcards_review_part_label, 3))
            this.rate(1..5, 5, R.string.flashcard_easy)
            this.awaitVisible(this.context.getString(R.string.flashcards_completed_title))
            // The hard cards of part 2 were already shown today, so nothing else follows.
            this.awaitVisible(this.context.getString(R.string.flashcards_finish), scroll = true)
            this.assertNotVisible(this.context.getString(R.string.flashcards_stop_for_today))
            // Only the review the calendar asked for sets the size of the next one: ten easy answers, two fewer.
            this.awaitVisible(this.context.getString(R.string.flashcards_next_count, 8), scroll = true)
        }

        assertTrue(this.generator.requests.isEmpty())
        val state = this.studyDatabase.loadFlashcardReviewState(this.owner, this.subject)
        assertEquals(25, state.ratings.size)
        assertEquals(8, state.settings.cardCount)
        // Each part is recorded as its own study, and the extra ones keep the calendar of the first.
        assertEquals(3, this.studyDatabase.loadStudies(this.owner).count { it.description.isEmpty() })
        val afterFirstPart = SpacedRepetitionSchedule.dueDate(
            LocalDate.now(), SpacedRepetitionSchedule.intervalIndexAfterReview(1, ReviewDifficulty.EASY)
        )
        assertEquals(afterFirstPart, this.studyDatabase.loadReviews(this.owner).single().dueDate)
    }

    @Test
    fun continuesWithoutNewQuestionsAndDeletesACardDuringTheReview() {
        val saved = (1..3).map { StoredFlashcard(this.subject, "Salva $it", "Resposta") }
        runBlocking { assertTrue(this@FlashcardReviewUiTest.studyRepository.saveGeneratedFlashcards(saved)) }
        this.generator.gate = CompletableDeferred()

        this.launch {
            this.awaitVisible(this.context.getString(R.string.flashcard_progress, 1, 3))
            this.click(this.context.getString(R.string.reveal_flashcard_answer))
            this.click(this.context.getString(R.string.flashcard_delete), scroll = true)
            this.click(this.context.getString(R.string.delete))
            this.rate(1..2, 2, R.string.flashcard_easy)
            this.click(this.context.getString(R.string.flashcards_continue_without_new))
            this.awaitVisible(this.context.getString(R.string.flashcards_completed_title))
            this.generator.gate?.complete(Unit)
        }

        assertEquals(2, this.studyDatabase.loadFlashcardReviewState(this.owner, this.subject).ratings.size)
    }

    @Test
    fun asksPermissionOnceAndReviewsSavedCardsWithoutSendingData() {
        val card = StoredFlashcard(this.subject, "Salva", "Resposta")
        runBlocking { assertTrue(this@FlashcardReviewUiTest.studyRepository.saveGeneratedFlashcards(listOf(card))) }
        val store = FlashcardConsentStore(this.context, this.owner)

        try {
            this.launchEntry(store) {
                this.click(this.context.getString(R.string.flashcards_use_saved_only))
                this.awaitVisible(this.context.getString(R.string.flashcard_progress, 1, 1))
            }
            assertTrue(this.generator.requests.isEmpty())
            assertFalse(store.isGranted())

            this.launchEntry(store) {
                this.click(this.context.getString(R.string.flashcards_privacy_accept))
                this.awaitVisible(this.context.getString(R.string.flashcard_progress, 1, 10))
            }
            assertTrue(store.isGranted())

            this.launchEntry(store) { this.awaitVisible(this.context.getString(R.string.flashcard_progress, 1, 10)) }
        } finally {
            store.clear()
        }
    }

    @Test
    fun theFirstStudyOfASubjectIsReviewedTheNextDayHoweverWellItWent() {
        val card = StoredFlashcard("Química", "Pergunta", "Resposta")
        this.studyDatabase.saveFlashcard(this.owner, card, creating = true)

        val result = this.studyDatabase.completeFlashcardReviewAndEnqueue(
            this.owner, "primeiro", "Química", mapOf(card.id to ReviewDifficulty.EASY), 5
        )

        assertEquals(LocalDate.now().plusDays(1), result.schedule.dueDate)
        assertEquals(0, result.schedule.intervalIndex)
        // The part continued by choice on the same day keeps that date.
        val extra = this.studyDatabase.completeFlashcardReviewAndEnqueue(
            this.owner, "continuacao", "Química", mapOf(card.id to ReviewDifficulty.EASY), 5, extraPart = true
        )
        assertEquals(result.schedule, extra.schedule)
    }

    @Test
    fun reviewingBeforeTheDueDateKeepsTheCalendar() {
        val card = StoredFlashcard(this.subject, "Pergunta", "Resposta")
        val future = this.studyDatabase.loadReviews(this.owner).single().copy(dueDate = LocalDate.now().plusDays(5))
        this.studyDatabase.saveFlashcard(this.owner, card, creating = true)
        this.studyDatabase.replaceReviews(this.owner, listOf(future))
        val changes = this.studyDatabase.pendingChangeCount(this.owner)

        val result = this.studyDatabase.completeFlashcardReviewAndEnqueue(
            this.owner, "antecipada", this.subject, mapOf(card.id to ReviewDifficulty.EASY), 5
        )

        assertEquals(future.dueDate, result.schedule.dueDate)
        assertEquals(future.dueDate, this.studyDatabase.loadReviews(this.owner).single().dueDate)
        assertEquals(1, this.studyDatabase.loadReviews(this.owner).single().intervalIndex)
        assertEquals(changes + 1, this.studyDatabase.pendingChangeCount(this.owner))
        assertEquals(5, this.studyDatabase.loadStudies(this.owner).single { it.id == "antecipada" }.durationMinutes)
        assertEquals(1, this.studyDatabase.loadFlashcardReviewState(this.owner, this.subject).ratings.size)
    }

    @Test
    fun usesOnlyTheStudiesWhenTheNotionConnectionIsGone() = runBlocking {
        val test = this@FlashcardReviewUiTest
        assertTrue(test.studyRepository.linkNotionPage(test.subject, "conexao", "pagina", "Leis"))
        test.generator.notionFailure = FlashcardGenerationError.NOTION_MISSING

        val deck = test.loader().load(test.subject)

        assertNull(deck.failure)
        assertEquals(10, deck.cards.size)
        assertEquals(
            listOf(listOf("pagina"), emptyList()), test.generator.requests.map { it.notionPages.map { page -> page.pageId } }
        )
    }

    @Test
    fun aSubjectWithoutStudyDescriptionsIsReviewedWithItsLinkedPages() = runBlocking {
        val test = this@FlashcardReviewUiTest
        assertTrue(test.studyRepository.linkNotionPage("Química", "conexao", "pagina-1", "Ligações"))
        assertTrue(test.studyRepository.linkNotionPage("Química", "outra-conta", "pagina-2", "Ácidos"))

        val deck = test.loader().load("Química")

        val request = test.generator.requests.single()
        assertNull(deck.failure)
        assertTrue(request.studies.isEmpty())
        assertEquals(
            setOf(NotionPageLink("conexao", "pagina-1"), NotionPageLink("outra-conta", "pagina-2")),
            request.notionPages.toSet()
        )
    }

    @Test
    fun wrongOptionsAreAskedWithTheLinkedPagesOfTheSubject() = runBlocking {
        val test = this@FlashcardReviewUiTest
        assertTrue(test.studyRepository.saveGeneratedFlashcards(List(10) { StoredFlashcard(test.subject, "P$it", "R$it") }))
        assertTrue(test.studyRepository.linkNotionPage(test.subject, "conexao", "pagina", "Leis"))

        test.loader().load(test.subject)

        assertEquals(listOf(NotionPageLink("conexao", "pagina")), test.generator.optionNotionPages.single())
    }

    @Test
    fun aSubjectLinksAtMostFivePagesAndKeepsTheLinkThroughTheSync() = runBlocking {
        val test = this@FlashcardReviewUiTest

        for (page in 1..5) {
            assertTrue(test.studyRepository.linkNotionPage(test.subject, "conexao", "pagina-$page", "Página $page"))
        }

        assertFalse(test.studyRepository.linkNotionPage(test.subject, "conexao", "pagina-6", "Página 6"))
        // The same page again only renames it; it does not count as a new one.
        assertTrue(test.studyRepository.linkNotionPage(" FÍSICA ", "conexao", "pagina-1", "Primeira"))
        val sources = test.studyRepository.subjectNotionSources()
        assertEquals(5, sources.size)
        assertEquals("Primeira", sources.single { it.pageId == "pagina-1" }.pageTitle)

        assertTrue(test.studyRepository.unlinkNotionPage(sources.first().id))
        assertEquals(4, test.studyRepository.subjectNotionSources().size)
    }

    @Test
    fun appliesASessionOnceAndKeepsProgressThroughUpgradeAndAccountLink() {
        val card = StoredFlashcard(this.subject, "Pergunta", "Resposta")
        this.studyDatabase.saveFlashcard(this.owner, card, creating = true)

        // Recreate the previous schema with existing data.
        this.studyDatabase.writableDatabase.execSQL("DROP TABLE flashcard_ratings")
        this.studyDatabase.writableDatabase.execSQL("DROP TABLE flashcard_review_settings")
        this.studyDatabase.writableDatabase.version = 5
        this.studyDatabase.close()
        this.studyDatabase = StudyDatabase(this.context, this.databaseName)
        assertEquals(listOf(card), this.studyDatabase.loadFlashcards(this.owner))
        assertEquals(FlashcardReviewSettings(),
            this.studyDatabase.loadFlashcardReviewState(this.owner, this.subject).settings)

        val ratings = mapOf(card.id to ReviewDifficulty.AGAIN)
        val first = this.studyDatabase.completeFlashcardReviewAndEnqueue(this.owner, "s1", this.subject, ratings, 7)
        val changes = this.studyDatabase.pendingChangeCount(this.owner)
        assertEquals(first, this.studyDatabase.completeFlashcardReviewAndEnqueue(this.owner, "s1", this.subject, ratings, 7))
        assertEquals(changes, this.studyDatabase.pendingChangeCount(this.owner))
        assertEquals(
            listOf(StudyEntry(LocalDate.now(), this.subject, "", 7, id = "s1")),
            this.studyDatabase.loadStudies(this.owner).filter { it.id == "s1" }
        )
        assertEquals(LocalDate.now().plusDays(1), first.schedule.dueDate)
        assertEquals(12, first.nextCardCount)

        this.studyDatabase.claimDeviceData(this.owner, "conta")
        val claimed = this.studyDatabase.loadFlashcardReviewState("conta", this.subject)
        assertEquals(12, claimed.settings.cardCount)
        assertEquals(ReviewDifficulty.AGAIN, claimed.ratings.getValue(card.id).difficulty)
        assertTrue(this.studyDatabase.loadFlashcardReviewState(this.owner, this.subject).ratings.isEmpty())
        this.studyDatabase.deleteAccountData("conta")
        assertTrue(this.studyDatabase.loadFlashcardReviewState("conta", this.subject).ratings.isEmpty())
    }

    @Test
    fun signedOutDemoWithoutSavedCardsKeepsTheReviewUnchanged() {
        val installation = DeviceIdentityStore(this.context).installationId()
        val review = ReviewSchedule(this.subject, LocalDate.now(), 0)
        assertTrue(this.context.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean("has_completed_onboarding", true).commit())
        StudyDatabase(this.context).use { database ->
            database.replaceStudies(installation, listOf(StudyEntry(LocalDate.now(), this.subject, "Resumo", 25)))
            database.replaceReviews(installation, listOf(review))

            ActivityScenario.launch(MainActivity::class.java).use {
                this.click(this.subject, scroll = true)
                this.click(this.context.getString(R.string.flashcards_demo_open))
                this.rate(1..3, 3, R.string.flashcard_easy)
                this.click(this.context.getString(R.string.flashcards_demo_exit))
            }

            assertEquals(listOf(review), database.loadReviews(installation))
        }
    }

    private fun rate(positions: IntRange, total: Int, rating: Int) {

        for (position in positions) {
            this.awaitVisible(this.context.getString(R.string.flashcard_progress, position, total))
            this.click(this.context.getString(R.string.reveal_flashcard_answer), scroll = true)
            this.click(this.context.getString(rating), scroll = true)
        }

    }

    private fun loader() = FlashcardReviewLoader(this.studyRepository, this.generator)

    private fun launch(test: (ActivityScenario<ComponentActivity>) -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            this.show(scenario)
            test(scenario)
        }
    }

    private fun launchEntry(store: FlashcardConsentStore, test: () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    StudyTheme {
                        FlashcardReviewEntry(
                            this.subject, this.studyRepository, this.generator, hasSavedFlashcards = true,
                            isConsentGranted = store::isGranted, onConsentGranted = store::grant,
                            onBack = {}, onFinish = {}
                        )
                    }
                }
            }
            test()
        }
    }

    private fun show(scenario: ActivityScenario<ComponentActivity>) {
        scenario.onActivity { activity ->
            activity.setContent {
                StudyTheme {
                    FlashcardReviewScreen(this.subject, this.studyRepository, this.generator, onBack = { this.exits++ }, onFinish = {})
                }
            }
        }
    }

    private class FakeGenerator : FlashcardGenerator {
        val requests = mutableListOf<FlashcardGenerationRequest>()
        @Volatile var gate: CompletableDeferred<Unit>? = null
        @Volatile var failure: FlashcardGenerationError? = null
        @Volatile var notionFailure: FlashcardGenerationError? = null
        private var created = 0
        val wrongOptions = mutableMapOf<String, List<String>>()
        val shortAnswers = mutableMapOf<String, String>()
        val optionRequests = mutableListOf<List<Flashcard>>()
        val optionStudies = mutableListOf<List<FlashcardStudyMetadata>>()
        val optionNotionPages = mutableListOf<List<NotionPageLink>>()

        override suspend fun completeWrongOptions(
            subject: String, cards: List<Flashcard>, studies: List<FlashcardStudyMetadata>,
            notionPages: List<NotionPageLink>
        ): Result<List<Flashcard>> {
            this.optionRequests += cards
            this.optionStudies += studies
            this.optionNotionPages += notionPages

            return Result.success(cards.mapNotNull { card ->
                this.wrongOptions[card.question]?.let {
                    card.copy(wrongOptions = it, shortAnswer = this.shortAnswers[card.question])
                }
            })
        }

        override suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>> {
            this.requests += request
            this.gate?.await()
            val reason = this.failure ?: this.notionFailure?.takeIf { request.notionPages.isNotEmpty() }

            if (reason != null) return Result.failure(FlashcardGenerationFailure(reason))

            return Result.success(List(request.cardCount) { Flashcard("Nova ${++this.created}", "Resposta") })
        }
    }
}
