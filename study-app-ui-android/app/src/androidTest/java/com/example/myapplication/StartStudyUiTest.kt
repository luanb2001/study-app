package com.example.myapplication

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.LocalStudyRepository
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.FlashcardMaterialSize
import com.example.myapplication.feature.study.domain.NotionAuthorization
import com.example.myapplication.feature.study.domain.NotionAuthorizationRequest
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPagePreview
import com.example.myapplication.feature.study.domain.NotionPageReference
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.ui.StartStudyScreen
import com.example.myapplication.ui.theme.StudyTheme
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartStudyUiTest : OfflineStudyUiTest() {
    private val owner = UUID.randomUUID().toString()
    private val databaseName = "start-${this.owner}.db"
    private val remote = FakeRemote()
    @Volatile private var flashcards: String? = null
    @Volatile private var pomodoro: String? = null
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
    }

    @After
    fun tearDown() {
        this.studyDatabase.close()
        this.context.deleteDatabase(this.databaseName)
    }

    @Test
    fun linksAPageToANewSubjectAndStudiesItOnceItHasEnoughText() {
        this.launch(this.remote) {
            this.awaitVisible(this.text(R.string.study_notion_subject_first), scroll = true)
            this.scrollToTop()
            this.setText(this.context.getString(R.string.start_study_prompt), "Física")
            this.awaitVisible(this.text(R.string.study_flashcards_no_material), scroll = true)
            this.assertDisabled(this.text(R.string.study_method_flashcards))

            this.scrollToTop()
            this.click(this.text(R.string.flashcards_notion_link_page), scroll = true)
            this.click(this.text(R.string.flashcards_notion_search), scroll = true)
            this.click(this.text(R.string.flashcards_notion_select_page, "Leis"), scroll = true)
            this.click(this.text(R.string.flashcards_notion_preview), scroll = true)
            this.click(this.text(R.string.flashcards_notion_link_confirm))

            this.awaitVisible(this.text(R.string.study_flashcards_too_little), scroll = true)
            this.assertDisabled(this.text(R.string.study_method_flashcards))
            assertEquals("Física", this.studyRepository.subjectNotionSources().single().subject)

            // The page was filled in Notion meanwhile.
            this.remote.estimatedCards = 18
            this.click(this.text(R.string.study_flashcards_check_again), scroll = true)
            this.awaitVisible(
                this.context.resources.getQuantityString(R.plurals.study_flashcards_estimate, 18, 18), scroll = true
            )
            this.click(this.text(R.string.study_method_flashcards), scroll = true)
            this.awaitVisible(this.text(R.string.study_flashcards_help), scroll = true)
            this.assertNotVisible(this.text(R.string.number_of_sessions))
            this.clickStart()
            assertEquals("Física", this.flashcards)
            assertNull(this.pomodoro)
        }
    }

    @Test
    fun signedOutUsesSavedCardsAndKeepsThePomodoroAsTheFirstChoice() {
        runBlocking {
            assertTrue(this@StartStudyUiTest.studyRepository.saveGeneratedFlashcards(
                (1..5).map { StoredFlashcard("Física", "Pergunta $it?", "Resposta $it") }
            ))
        }

        this.launch(remote = null, initialSubject = "física") {
            this.awaitVisible(this.text(R.string.flashcards_notion_sources_sign_in), scroll = true)
            this.awaitVisible(this.text(R.string.study_flashcards_saved), scroll = true)
            this.clickStart()
            assertEquals("física", this.pomodoro)
            assertNull(this.flashcards)

            this.scrollToTop()
            this.click(this.text(R.string.study_method_flashcards), scroll = true)
            this.clickStart()
            assertEquals("física", this.flashcards)
        }
    }

    /** The title has the same text as the button; only the button can be clicked. */
    private fun clickStart() = this.click(this.text(R.string.start_study), scroll = true)

    private fun launch(remote: FakeRemote?, initialSubject: String = "", test: () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    StudyTheme {
                        StartStudyScreen(
                            initialSubject = initialSubject,
                            studyRepository = this.studyRepository,
                            flashcardGenerator = remote,
                            notionPageSourceProvider = remote,
                            onStartFlashcards = { this.flashcards = it },
                            onStartStudy = { subject, _, _, _ -> this.pomodoro = subject }
                        )
                    }
                }
            }
            test()
        }
    }

    private fun text(resource: Int, vararg arguments: Any): String = this.context.getString(resource, *arguments)

    private class FakeRemote : FlashcardGenerator, NotionPageSourceProvider {
        @Volatile var estimatedCards = 3

        override suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>> =
            error("Conferir o conteúdo não pode gerar cartões.")

        override suspend fun flashcardMaterialSize(request: FlashcardGenerationRequest) =
            Result.success(FlashcardMaterialSize(this.estimatedCards, 1))

        override suspend fun notionConnections() =
            Result.success(listOf(NotionConnection("c1", "Workspace 1", "", "c1@notion.test")))

        override suspend fun startNotionAuthorization(): Result<NotionAuthorizationRequest> = error("Não usado.")

        override suspend fun notionAuthorization(state: String): Result<NotionAuthorization> = error("Não usado.")

        override suspend fun disconnectNotion(connectionId: String) = Result.success(Unit)

        override suspend fun searchNotionPages(connectionId: String, query: String) =
            Result.success(listOf(NotionPageReference("leis", "Leis", "", "")))

        override suspend fun previewNotionPages(connectionId: String, pageIds: List<String>) =
            Result.success(pageIds.map { NotionPagePreview(it, "Leis", "", "Inércia.", false) })
    }
}
