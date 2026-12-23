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
import com.example.myapplication.feature.study.domain.FlashcardSubjects
import com.example.myapplication.feature.study.domain.NotionAuthorization
import com.example.myapplication.feature.study.domain.NotionAuthorizationRequest
import com.example.myapplication.feature.study.domain.NotionAuthorizationStatus
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPagePreview
import com.example.myapplication.feature.study.domain.NotionPageReference
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.ui.FlashcardSubjectScreen
import com.example.myapplication.feature.study.ui.StoredFlashcardsScreen
import com.example.myapplication.ui.theme.StudyTheme
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlashcardSubjectsUiTest : OfflineStudyUiTest() {
    private val owner = UUID.randomUUID().toString()
    private val databaseName = "subjects-${this.owner}.db"
    private val notion = FakeNotion()
    @Volatile private var opened: String? = null
    @Volatile private var reviewed: String? = null
    @Volatile private var examples = 0
    private lateinit var studyDatabase: StudyDatabase
    private lateinit var studyRepository: LocalStudyRepository

    @Before
    fun setUp() {
        this.assertOfflineAndSignedOut()
        this.studyDatabase = StudyDatabase(this.context, this.databaseName)
        this.studyDatabase.replaceStudies(
            this.owner, listOf(StudyEntry(LocalDate.now(), "Biologia", "As células são a unidade da vida.", 25))
        )
        this.studyDatabase.replaceReviews(this.owner, listOf(ReviewSchedule("Física", LocalDate.now(), 1)))
        this.studyRepository = LocalStudyRepository(
            this.context,
            LocalStudyDataStore(this.context, this.owner, this.studyDatabase),
            ReviewScheduleStore(this.context, this.owner, this.studyDatabase),
            authenticatedAccountId = null,
            accountId = this.owner
        )
        runBlocking {
            assertTrue(this@FlashcardSubjectsUiTest.studyRepository.saveGeneratedFlashcards(listOf(
                StoredFlashcard("Física", "Primeira lei?", "Inércia"),
                StoredFlashcard("Física", "Unidade de força?", "Newton")
            )))
        }
    }

    @After
    fun tearDown() {
        this.studyDatabase.close()
        this.context.deleteDatabase(this.databaseName)
    }

    @Test
    fun listsEverySubjectAndReviewsOrOpensIt() {
        val due = runBlocking { FlashcardSubjects.summaries(this@FlashcardSubjectsUiTest.studyRepository) }
            .single { it.subject == "Física" }
            .dueCount
        assertTrue(due > 0)

        this.launch({
            StoredFlashcardsScreen(
                this.studyRepository,
                onBack = {},
                onOpenSubject = { this.opened = it },
                onReviewSubject = { this.reviewed = it },
                onGenerateExamples = {}
            )
        }) {
            // A study alone is enough to show its subject, ready for the examples or a card.
            this.awaitVisible("Biologia")
            this.click(this.context.getString(R.string.flashcards_review_first, "Física"))
            assertEquals("Física", this.reviewed)
            this.reviewed = null
            this.click(this.context.resources.getQuantityString(
                R.plurals.flashcards_review_count_accessibility, due, due, "Física"
            ))
            assertEquals("Física", this.reviewed)
            this.click("Biologia")
            assertEquals("Biologia", this.opened)
        }
    }

    @Test
    fun showsTheCardsAndLinksAndUnlinksNotionPagesOfTheSubject() {
        this.notion.connections += NotionConnection("c1", "Workspace 1", "", "c1@notion.test")
        runBlocking {
            assertTrue(this@FlashcardSubjectsUiTest.studyRepository.linkNotionPage("física", "c1", "antiga", "Leis"))
        }

        this.launch({
            FlashcardSubjectScreen(
                subject = "Física",
                studyRepository = this.studyRepository,
                notionPageSourceProvider = this.notion,
                onBack = {},
                onReview = {},
                onGenerateFromStudies = null,
                onGenerateFromText = null,
                onGenerateExamples = { this.examples += 1 }
            )
        }) {
            this.awaitVisible("Leis", scroll = true)
            this.awaitVisible("Workspace 1", scroll = true)
            this.click("Primeira lei?", scroll = true)
            this.awaitVisible("Inércia", scroll = true)
            this.awaitVisible(this.context.getString(R.string.flashcard_edit), scroll = true)
            this.assertNotVisible("Newton")

            this.scrollToTop()
            this.click(this.context.getString(R.string.flashcards_generate))
            this.click(this.context.getString(R.string.flashcards_generate_examples))
            assertEquals(1, this.examples)
            this.awaitVisible(this.context.getString(R.string.flashcards_generate_sign_in), scroll = true)

            this.click(this.context.getString(R.string.flashcards_notion_unlink_accessibility, "Leis"), scroll = true)
            this.awaitVisible(this.context.getString(R.string.flashcards_notion_sources_empty), scroll = true)
            assertTrue(this.studyRepository.subjectNotionSources().isEmpty())

            this.click(this.context.getString(R.string.flashcards_notion_link_page), scroll = true)
            this.click(this.context.getString(R.string.flashcards_notion_search), scroll = true)
            this.click(this.context.getString(R.string.flashcards_notion_select_page, "Página nova"), scroll = true)
            // A new page is read before being linked.
            this.assertDisabled(this.context.getString(R.string.flashcards_notion_link_confirm))
            this.click(this.context.getString(R.string.flashcards_notion_preview), scroll = true)
            this.awaitVisible("Texto da página", scroll = true)
            this.click(this.context.getString(R.string.flashcards_notion_link_confirm))
            this.awaitVisible("Página nova", scroll = true)

            val source = this.studyRepository.subjectNotionSources().single()
            assertEquals(listOf("Física", "c1", "nova", "Página nova"),
                listOf(source.subject, source.connectionId, source.pageId, source.pageTitle))
        }
    }

    private fun launch(content: @Composable () -> Unit, test: () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> activity.setContent { StudyTheme { content() } } }
            test()
        }
    }

    private class FakeNotion : NotionPageSourceProvider {
        val connections = mutableListOf<NotionConnection>()

        override suspend fun notionConnections() = Result.success(this.connections.toList())

        override suspend fun startNotionAuthorization() =
            Result.success(NotionAuthorizationRequest("https://api.notion.com/v1/oauth/authorize?x", "state"))

        override suspend fun notionAuthorization(state: String) =
            Result.success(NotionAuthorization(NotionAuthorizationStatus.CANCELLED, null))

        override suspend fun disconnectNotion(connectionId: String) = Result.success(Unit)

        override suspend fun searchNotionPages(connectionId: String, query: String) =
            Result.success(listOf(NotionPageReference("nova", "Página nova", "", "")))

        override suspend fun previewNotionPages(connectionId: String, pageIds: List<String>) = Result.success(
            pageIds.map { NotionPagePreview(it, "Página nova", "", "Texto da página", false) }
        )
    }
}
