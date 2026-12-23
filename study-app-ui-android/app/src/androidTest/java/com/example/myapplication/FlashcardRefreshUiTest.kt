package com.example.myapplication

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.LocalStudyRepository
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardRefresh
import com.example.myapplication.feature.study.domain.FlashcardRefreshAction
import com.example.myapplication.feature.study.domain.FlashcardRefreshResult
import com.example.myapplication.feature.study.domain.NotionAuthorization
import com.example.myapplication.feature.study.domain.NotionAuthorizationRequest
import com.example.myapplication.feature.study.domain.NotionAuthorizationStatus
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.NotionPagePreview
import com.example.myapplication.feature.study.domain.NotionPageReference
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.NotionPageStatus
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.ui.FlashcardSubjectScreen
import com.example.myapplication.ui.theme.StudyTheme
import android.os.SystemClock
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashcardRefreshUiTest : OfflineStudyUiTest() {
    private val owner = UUID.randomUUID().toString()
    private val databaseName = "refresh-${this.owner}.db"
    private val pageId = UUID.randomUUID().toString()
    private val gonePageId = UUID.randomUUID().toString()
    private val generatedAt = Instant.parse("2026-12-20T10:00:00Z")
    private val pageEdited = Instant.parse("2026-12-21T09:00:00Z")
    private val corrected = StoredFlashcard(
        "Biologia", "Quantas membranas tem o núcleo?", "Uma",
        wrongOptions = listOf("Duas", "Três", "Nenhuma"), sourcePageId = this.pageId, sourceEditedAt = this.generatedAt
    )
    private val removed = StoredFlashcard(
        "Biologia", "O que o Golgi armazena?", "Lipídios",
        wrongOptions = listOf("Proteínas", "Água", "DNA"), sourcePageId = this.pageId, sourceEditedAt = this.generatedAt
    )
    private val byHand = StoredFlashcard("Biologia", "O que é osmose?", "Passagem de água")
    private val ofGonePage = StoredFlashcard(
        "Biologia", "Fase do alinhamento?", "Metáfase",
        wrongOptions = listOf("Prófase", "Anáfase", "Telófase"), sourcePageId = this.gonePageId,
        sourceEditedAt = this.generatedAt
    )
    private val notion = FakeNotion()
    private lateinit var studyDatabase: StudyDatabase
    private lateinit var studyRepository: LocalStudyRepository

    @Before
    fun setUp() {
        this.assertOfflineAndSignedOut()
        this.studyDatabase = StudyDatabase(this.context, this.databaseName)
        this.studyRepository = LocalStudyRepository(
            this.context,
            LocalStudyDataStore(this.context, this.owner, this.studyDatabase),
            ReviewScheduleStore(this.context, this.owner, this.studyDatabase),
            authenticatedAccountId = null,
            accountId = this.owner
        )
        runBlocking {
            val repository = this@FlashcardRefreshUiTest.studyRepository
            assertTrue(repository.saveGeneratedFlashcards(listOf(this@FlashcardRefreshUiTest.corrected,
                this@FlashcardRefreshUiTest.removed, this@FlashcardRefreshUiTest.byHand, this@FlashcardRefreshUiTest.ofGonePage)))
            assertTrue(repository.linkNotionPage("Biologia", "c1", this@FlashcardRefreshUiTest.pageId, "Organelas"))
            assertTrue(repository.linkNotionPage("Biologia", "c1", this@FlashcardRefreshUiTest.gonePageId, "Mitose"))
        }
        this.notion.connections += NotionConnection("c1", "Workspace 1", "", "c1@notion.test")
    }

    @After
    fun tearDown() {
        this.studyDatabase.close()
        this.context.deleteDatabase(this.databaseName)
    }

    @Test
    fun marksChangedCardsShowsBeforeAndAfterAndSavesOnlyWhatWasConfirmed() {
        this.notion.refresh = Result.success(FlashcardRefresh(this.pageEdited, listOf(
            FlashcardRefreshResult(this.corrected.id, FlashcardRefreshAction.UPDATE,
                "Quantas membranas formam o envelope nuclear?", "Duas", listOf("Uma", "Três", "Nenhuma")),
            FlashcardRefreshResult(this.removed.id, FlashcardRefreshAction.REMOVE)
        )))

        this.launch {
            val changedTag = this.context.getString(R.string.flashcards_source_changed_tag)
            this.awaitVisible(this.context.resources.getQuantityString(R.plurals.flashcards_refresh_notice, 2, 2))
            this.awaitVisible(changedTag, scroll = true)
            this.awaitVisible(this.context.getString(R.string.flashcards_source_no_access_tag), scroll = true)
            this.scrollToTop()
            this.click(this.context.resources.getQuantityString(R.plurals.flashcards_refresh_button, 2, 2))

            this.awaitVisible(this.context.getString(R.string.flashcards_refresh_title))
            this.awaitVisible("Quantas membranas formam o envelope nuclear?", scroll = true)
            this.awaitVisible(this.context.getString(R.string.flashcards_refresh_removed_label), scroll = true)
            // The removal is declined: the card stays as it was and is no longer marked.
            this.click(this.context.getString(R.string.flashcard_include_accessibility, "O que o Golgi armazena?"), scroll = true)
            this.click(this.context.resources.getQuantityString(R.plurals.flashcards_refresh_apply, 1, 1), scroll = true)

            this.awaitVisible("Quantas membranas formam o envelope nuclear?", scroll = true)
            SystemClock.sleep(500L)
            this.assertNotVisible(changedTag)
        }

        val cards = this.studyRepository.flashcards().associateBy { it.id }
        assertEquals("Duas", cards[this.corrected.id]?.answer)
        assertEquals(this.pageEdited, cards[this.corrected.id]?.sourceEditedAt)
        assertEquals("Lipídios", cards[this.removed.id]?.answer)
        assertEquals(this.pageEdited, cards[this.removed.id]?.sourceEditedAt)
        // Hand-written and unreadable cards are never touched.
        assertEquals(this.byHand, cards[this.byHand.id])
        assertEquals(this.ofGonePage, cards[this.ofGonePage.id])
        assertEquals(1, this.notion.refreshCalls)
    }

    @Test
    fun anExhaustedQuotaKeepsTheCardsMarkedAndUnchanged() {
        this.notion.refresh = Result.failure(
            FlashcardGenerationFailure(FlashcardGenerationError.QUOTA, SystemClock.elapsedRealtime() + 3_600_000)
        )

        this.launch {
            this.click(this.context.resources.getQuantityString(R.plurals.flashcards_refresh_button, 2, 2))
            this.awaitVisible(this.context.getString(R.string.flashcards_refresh_quota_today))
            this.awaitVisible(this.context.getString(R.string.flashcards_source_changed_tag), scroll = true)
        }

        assertEquals(this.corrected, this.studyRepository.flashcards().single { it.id == this.corrected.id })
        assertEquals(this.removed, this.studyRepository.flashcards().single { it.id == this.removed.id })
    }

    private fun launch(test: () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    StudyTheme { this.subjectScreen() }
                }
            }
            test()
        }
    }

    @Composable
    private fun subjectScreen() {
        FlashcardSubjectScreen(
            subject = "Biologia",
            studyRepository = this.studyRepository,
            notionPageSourceProvider = this.notion,
            onBack = {},
            flashcardGenerator = this.notion,
            onReview = {},
            onGenerateFromStudies = null,
            onGenerateFromText = null,
            onGenerateExamples = {}
        )
    }

    private inner class FakeNotion : NotionPageSourceProvider, FlashcardGenerator {
        val connections = mutableListOf<NotionConnection>()
        @Volatile var refresh: Result<FlashcardRefresh> = Result.failure(IllegalStateException())
        @Volatile var refreshCalls = 0

        override suspend fun notionPageStatus(pages: List<NotionPageLink>) = Result.success(pages.map { page ->
            if (page.pageId == this@FlashcardRefreshUiTest.gonePageId) {
                NotionPageStatus(page.connectionId, page.pageId, false, null)
            } else {
                NotionPageStatus(page.connectionId, page.pageId, true, this@FlashcardRefreshUiTest.pageEdited)
            }
        })

        override suspend fun refreshFlashcards(subject: String, page: NotionPageLink, cards: List<StoredFlashcard>) =
            this.refresh.also { this.refreshCalls += 1 }

        override suspend fun generate(request: FlashcardGenerationRequest) = Result.success(emptyList<Flashcard>())

        override suspend fun notionConnections() = Result.success(this.connections.toList())

        override suspend fun startNotionAuthorization() =
            Result.success(NotionAuthorizationRequest("https://api.notion.com/v1/oauth/authorize?x", "state"))

        override suspend fun notionAuthorization(state: String) =
            Result.success(NotionAuthorization(NotionAuthorizationStatus.CANCELLED, null))

        override suspend fun disconnectNotion(connectionId: String) = Result.success(Unit)

        override suspend fun searchNotionPages(connectionId: String, query: String) =
            Result.success(emptyList<NotionPageReference>())

        override suspend fun previewNotionPages(connectionId: String, pageIds: List<String>) =
            Result.success(emptyList<NotionPagePreview>())
    }
}
