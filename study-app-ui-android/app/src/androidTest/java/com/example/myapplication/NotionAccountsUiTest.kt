package com.example.myapplication

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.feature.profile.ui.NotionAccountsScreen
import com.example.myapplication.feature.profile.ui.ProfileScreen
import com.example.myapplication.feature.study.data.local.LocalStudyDataStore
import com.example.myapplication.feature.study.data.local.LocalStudyRepository
import com.example.myapplication.feature.study.data.local.ReviewScheduleStore
import com.example.myapplication.feature.study.data.local.StudyDatabase
import com.example.myapplication.feature.study.domain.FlashcardGenerationError
import com.example.myapplication.feature.study.domain.FlashcardGenerationFailure
import com.example.myapplication.feature.study.domain.NotionAuthorization
import com.example.myapplication.feature.study.domain.NotionAuthorizationRequest
import com.example.myapplication.feature.study.domain.NotionAuthorizationStatus
import com.example.myapplication.feature.study.domain.NotionConnection
import com.example.myapplication.feature.study.domain.NotionPagePreview
import com.example.myapplication.feature.study.domain.NotionPageReference
import com.example.myapplication.feature.study.domain.NotionPageSourceProvider
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.ui.theme.StudyTheme
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotionAccountsUiTest : OfflineStudyUiTest() {
    private val notion = FakeNotion()
    @Volatile private var openedAccounts = 0

    @Test
    fun listsTheAccountsWithTheirLinksConnectsAndDisconnectsAfterConfirming() {
        this.notion.connect()
        this.notion.connect()
        val sources = listOf(
            SubjectNotionSource("1", "Física", "c1", "p1", "Leis"),
            SubjectNotionSource("2", " física ", "c1", "p2", "Energia"),
            SubjectNotionSource("3", "Química", "c1", "p3", "Ligações")
        )

        this.launch({ NotionAccountsScreen(this.notion, sources, onBack = {}) }) {
            this.awaitVisible(this.plural(R.plurals.notion_accounts_count, 2))
            this.awaitVisible("Workspace 1")
            this.awaitVisible(this.text(
                R.string.notion_accounts_links,
                this.plural(R.plurals.notion_accounts_pages, 3),
                this.plural(R.plurals.notion_accounts_subjects, 2)
            ))
            this.awaitVisible(this.text(R.string.notion_accounts_no_links))

            this.click(this.text(R.string.flashcards_notion_connect), scroll = true)
            this.awaitVisible("Workspace 3", scroll = true)
            this.awaitVisible(this.plural(R.plurals.notion_accounts_count, 3))
            assertEquals(1, this.notion.openedUrls.size)

            this.scrollToTop()
            val disconnect = this.text(R.string.flashcards_notion_disconnect_accessibility, "Workspace 1")
            this.click(disconnect, scroll = true)
            this.awaitVisible(this.context.resources.getQuantityString(
                R.plurals.notion_accounts_disconnect_links, 3, 3, this.plural(R.plurals.notion_accounts_subjects, 2)
            ))
            this.click(this.text(R.string.cancel))
            assertTrue(this.notion.disconnected.isEmpty())
            this.awaitVisible("Workspace 1")

            this.click(disconnect, scroll = true)
            this.click(this.text(R.string.flashcards_notion_disconnect))
            this.awaitVisible(this.plural(R.plurals.notion_accounts_count, 2))
            this.assertNotVisible("Workspace 1")
            assertEquals(listOf("c1"), this.notion.disconnected)
        }
    }

    @Test
    fun offlineShowsTheLastListAndWaitsForTheNetworkToChangeIt() {
        this.notion.connect()
        this.notion.cached = this.notion.connections.toList()
        this.notion.offline = true

        this.launch({ NotionAccountsScreen(this.notion, emptyList(), onBack = {}) }) {
            this.awaitVisible(this.text(R.string.notion_accounts_offline))
            this.awaitVisible("Workspace 1")
            this.assertDisabled(this.text(R.string.flashcards_notion_connect))
            this.assertDisabled(this.text(R.string.flashcards_notion_disconnect_accessibility, "Workspace 1"))
        }
    }

    @Test
    fun theProfileShowsTheEntryOnlyWithAnAccount() {
        this.notion.connect()
        val owner = UUID.randomUUID().toString()
        val databaseName = "notion-accounts-$owner.db"
        val studyDatabase = StudyDatabase(this.context, databaseName)
        val studyRepository = LocalStudyRepository(
            this.context,
            LocalStudyDataStore(this.context, owner, studyDatabase),
            ReviewScheduleStore(this.context, owner, studyDatabase),
            authenticatedAccountId = null,
            accountId = owner
        )

        try {
            this.launch({
                ProfileScreen(
                    studyRepository = studyRepository,
                    accountEmail = "pessoa@example.test",
                    notionPageSourceProvider = this.notion,
                    onOpenNotionAccounts = { this.openedAccounts += 1 }
                )
            }) {
                this.click(this.text(R.string.profile_settings))
                this.awaitVisible(this.plural(R.plurals.notion_accounts_count, 1), scroll = true)
                this.click(this.text(R.string.notion_accounts_title), scroll = true)
                assertEquals(1, this.openedAccounts)
            }

            this.launch({
                ProfileScreen(
                    studyRepository = studyRepository,
                    accountEmail = null,
                    notionPageSourceProvider = this.notion,
                    onOpenNotionAccounts = { this.openedAccounts += 1 }
                )
            }) {
                this.click(this.text(R.string.profile_settings))
                this.awaitVisible(this.text(R.string.profile_about), scroll = true)
                this.assertNotVisible(this.text(R.string.notion_accounts_title))
            }
        } finally {
            studyDatabase.close()
            this.context.deleteDatabase(databaseName)
        }
    }

    private fun launch(content: @Composable () -> Unit, test: () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalUriHandler provides this.notion) { StudyTheme { content() } }
                }
            }
            test()
        }
    }

    private fun text(resource: Int, vararg arguments: Any): String = this.context.getString(resource, *arguments)

    private fun plural(resource: Int, count: Int): String =
        this.context.resources.getQuantityString(resource, count, count)

    private class FakeNotion : NotionPageSourceProvider, UriHandler {
        val openedUrls = CopyOnWriteArrayList<String>()
        val disconnected = CopyOnWriteArrayList<String>()
        val connections = CopyOnWriteArrayList<NotionConnection>()
        @Volatile var cached: List<NotionConnection>? = null
        @Volatile var offline = false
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

        override suspend fun notionConnections(): Result<List<NotionConnection>> =
            if (this.offline) {
                Result.failure(FlashcardGenerationFailure(FlashcardGenerationError.CONNECTION))
            } else {
                Result.success(this.connections.toList())
            }

        override fun cachedNotionConnections(): List<NotionConnection>? = this.cached

        override suspend fun startNotionAuthorization() =
            Result.success(NotionAuthorizationRequest("https://api.notion.com/v1/oauth/authorize?x", "state"))

        override suspend fun notionAuthorization(state: String) =
            Result.success(NotionAuthorization(NotionAuthorizationStatus.CONNECTED, this.connect()))

        override suspend fun disconnectNotion(connectionId: String): Result<Unit> {
            this.disconnected += connectionId
            this.connections.removeIf { it.id == connectionId }
            return Result.success(Unit)
        }

        override suspend fun searchNotionPages(connectionId: String, query: String) =
            Result.success(emptyList<NotionPageReference>())

        override suspend fun previewNotionPages(connectionId: String, pageIds: List<String>) =
            Result.success(emptyList<NotionPagePreview>())
    }
}
