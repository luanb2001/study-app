package com.example.myapplication

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.feature.study.domain.Flashcard
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.FlashcardGenerationRequest
import com.example.myapplication.feature.study.domain.FlashcardGenerator
import com.example.myapplication.feature.study.domain.NotionAuthorization
import com.example.myapplication.feature.study.domain.NotionAuthorizationRequest
import com.example.myapplication.feature.study.domain.NotionAuthorizationStatus
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPagePreview
import com.example.myapplication.feature.study.domain.NotionPageLink
import com.example.myapplication.feature.study.domain.NotionPageReference
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.StudyEntry
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.ui.StudyMetadataFlashcardGenerationScreen
import com.example.myapplication.ui.theme.StudyTheme
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotionConnectionsUiTest : OfflineStudyUiTest() {
    private val notion = FakeNotion()

    @Test
    fun connectsSeveralAccountsAndGeneratesOnlyWithTheChosenOne() {
        this.launch {
            this.awaitVisible(this.text(R.string.flashcards_notion_no_connections), scroll = true)

            this.notion.next = NotionAuthorizationStatus.CANCELLED
            this.click(this.text(R.string.flashcards_notion_connect), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_notion_cancelled), scroll = true)

            this.notion.next = NotionAuthorizationStatus.CONNECTED
            this.click(this.text(R.string.flashcards_notion_connect), scroll = true)
            this.awaitVisible("Workspace 1", scroll = true)
            this.click(this.text(R.string.flashcards_notion_connect), scroll = true)
            this.awaitVisible("Workspace 2", scroll = true)
            assertEquals(3, this.notion.openedUrls.size)

            // The newest connection starts selected. Pages chosen there must not leak into another one.
            this.click(this.text(R.string.flashcards_notion_search), scroll = true)
            this.click(this.text(R.string.flashcards_notion_select_page, "Página c2"), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_notion_selected, 1, 5), scroll = true)
            this.scrollToTop()
            this.click("Workspace 1", scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_notion_selected, 0, 5), scroll = true)
            this.assertNotVisible("Página c2")

            this.click(this.text(R.string.flashcards_notion_search), scroll = true)
            this.click(this.text(R.string.flashcards_notion_select_page, "Página c1"), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_study_generation_confirm), scroll = true)
            this.assertDisabled(this.text(R.string.flashcards_study_generation_confirm))
            this.scrollToTop()
            this.click(this.text(R.string.flashcards_notion_preview), scroll = true)
            this.awaitVisible("Texto c1", scroll = true)
            this.click(this.text(R.string.flashcards_study_generation_confirm), scroll = true)
            this.awaitVisible("Pergunta")

            assertEquals("c1", this.notion.generated.single().notionConnectionId)
            assertEquals("c1" to mapOf("page-c1" to "Página c1"), this.notion.reviewSource)
            assertEquals(listOf("page-c1"), this.notion.generated.single().notionPageIds)
        }
    }

    @Test
    fun startsWithThePagesLinkedToTheSubjectAndSendsThemWithoutAnotherPreview() {
        val first = this.notion.connect()
        val second = this.notion.connect()
        val linked = listOf(
            SubjectNotionSource("1", "Biologia", first, "page-$first", "Células"),
            SubjectNotionSource("2", "Biologia", second, "page-$second", "Tecidos")
        )

        this.launch(linked) {
            this.awaitVisible(this.text(R.string.flashcards_notion_selected, 1, 4), scroll = true)
            this.click(this.text(R.string.flashcards_study_generation_confirm), scroll = true)
            this.awaitVisible("Pergunta")

            val request = this.notion.generated.single()
            assertEquals(first to listOf("page-$first"), request.notionConnectionId to request.notionPageIds)
            // The page of the other account goes along, as a linked page of the subject.
            assertEquals(listOf(NotionPageLink(second, "page-$second")), request.notionPages)
            assertEquals(first to mapOf("page-$first" to "Células"), this.notion.reviewSource)
        }
    }

    @Test
    fun disconnectsOneAccountAndKeepsTheOther() {
        this.notion.connect()
        this.notion.connect()
        this.launch {
            this.click(this.text(R.string.flashcards_notion_disconnect_accessibility, "Workspace 1"), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_notion_disconnect_title))
            this.click(this.text(R.string.cancel))
            assertTrue(this.notion.disconnected.isEmpty())

            this.click(this.text(R.string.flashcards_notion_disconnect_accessibility, "Workspace 1"), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_notion_disconnect_title))
            this.click(this.text(R.string.flashcards_notion_disconnect))
            this.awaitVisible("Workspace 2", scroll = true)
            this.assertNotVisible("Workspace 1")
            assertEquals(listOf("c1"), this.notion.disconnected)
        }
    }

    @Test
    fun explainsWhenNotionRequiresReconnecting() {
        this.notion.connect()
        this.notion.searchFailure = FlashcardGenerationError.NOTION_RECONNECT
        this.launch {
            this.click(this.text(R.string.flashcards_notion_search), scroll = true)
            this.awaitVisible(this.text(R.string.flashcards_notion_reconnect), scroll = true)
            this.notion.searchFailure = null
            this.scrollToTop()
            this.click(this.text(R.string.flashcards_notion_search), scroll = true)
            this.awaitVisible("Página c1", scroll = true)
        }
    }

    private fun launch(notionSources: List<SubjectNotionSource> = emptyList(), test: () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalUriHandler provides this.notion) {
                        StudyTheme {
                            StudyMetadataFlashcardGenerationScreen(
                                subject = "Biologia",
                                studies = listOf(StudyEntry(LocalDate.of(2026, 12, 16), "Biologia", "Células.", 25, 1)),
                                flashcardGenerator = this.notion,
                                notionPageSourceProvider = this.notion,
                                onSave = { true },
                                onNotionSourceChosen = { connectionId, pages ->
                                    this.notion.reviewSource = connectionId to pages
                                    true
                                },
                                onClose = {},
                                notionSources = notionSources
                            )
                        }
                    }
                }
            }
            test()
        }
    }

    private fun text(resource: Int, vararg arguments: Any): String = this.context.getString(resource, *arguments)

    private class FakeNotion : FlashcardGenerator, NotionPageSourceProvider, UriHandler {
        val openedUrls = CopyOnWriteArrayList<String>()
        val disconnected = CopyOnWriteArrayList<String>()
        val generated = CopyOnWriteArrayList<FlashcardGenerationRequest>()
        @Volatile var next = NotionAuthorizationStatus.CONNECTED
        @Volatile var searchFailure: FlashcardGenerationError? = null
        private val connections = CopyOnWriteArrayList<NotionConnection>()
        @Volatile var reviewSource: Pair<String, Map<String, String>>? = null
        private var created = 0

        fun connect(): String {
            this.created += 1
            val id = "c${this.created}"
            this.connections += NotionConnection(id, "Workspace ${this.created}", "", "$id@notion.test")
            return id
        }

        override fun openUri(uri: String) {
            this.openedUrls += uri
        }

        override suspend fun notionConnections() = Result.success(this.connections.toList())

        override suspend fun startNotionAuthorization() =
            Result.success(NotionAuthorizationRequest("https://api.notion.com/v1/oauth/authorize?x", "state"))

        override suspend fun notionAuthorization(state: String) = Result.success(
            NotionAuthorization(
                this.next, if (this.next == NotionAuthorizationStatus.CONNECTED) this.connect() else null
            )
        )

        override suspend fun disconnectNotion(connectionId: String): Result<Unit> {
            this.disconnected += connectionId
            this.connections.removeIf { it.id == connectionId }
            return Result.success(Unit)
        }

        override suspend fun searchNotionPages(connectionId: String, query: String) =
            this.searchFailure?.let { Result.failure(FlashcardGenerationFailure(it)) }
                ?: Result.success(listOf(NotionPageReference("page-$connectionId", "Página $connectionId", "", "")))

        override suspend fun previewNotionPages(connectionId: String, pageIds: List<String>) = Result.success(
            pageIds.map { NotionPagePreview(it, "Página $connectionId", "", "Texto $connectionId", false) }
        )

        override suspend fun generate(request: FlashcardGenerationRequest): Result<List<Flashcard>> {
            this.generated += request
            return Result.success(listOf(Flashcard("Pergunta", "Resposta")))
        }
    }
}
