package com.example.myapplication

import android.net.ConnectivityManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAccessor
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

private const val CLICK_ATTEMPTS = 3

abstract class OfflineStudyUiTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    protected val context = this.instrumentation.targetContext
    protected val uiAutomation = this.instrumentation.uiAutomation
    protected val locale: Locale = Locale.forLanguageTag(this.context.getString(R.string.app_language_tag))

    protected fun format(date: TemporalAccessor, pattern: Int): String =
        DateTimeFormatter.ofPattern(this.context.getString(pattern), this.locale).format(date)

    protected fun assertPendingCount(expected: Int = 2) {
        this.awaitVisible(this.context.resources.getQuantityString(R.plurals.sync_pending_trial, expected, expected))
    }

    protected fun assertOfflineAndSignedOut() {
        val connectivityManager = this.context.getSystemService(ConnectivityManager::class.java)
        assertNull("Desative a rede no emulador descartável antes de executar.", connectivityManager.activeNetwork)
        assertNull("Use uma instalação sem conta autenticada.", AccountSessionStore(this.context).load())
    }

    protected fun click(label: String, scroll: Boolean = false) {
        val action = AccessibilityAction.ACTION_CLICK

        // A node can leave the screen between being found and being clicked. A refused click did nothing.
        repeat(CLICK_ATTEMPTS) {
            val node = this.awaitNode(label, scroll) { it.supports(action) && it.isEnabled }

            if (node.performAction(action.id)) return

            SystemClock.sleep(100L)
        }

        error("Não foi possível clicar em '$label'.")
    }

    protected fun setText(label: String, value: String, scroll: Boolean = false) {
        val action = AccessibilityAction.ACTION_SET_TEXT
        val node = this.awaitNode(label, scroll) { it.supports(action) && it.isEnabled }
        val arguments = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        assertTrue("Não foi possível preencher '$label'.", node.performAction(action.id, arguments))
    }

    protected fun awaitVisible(label: String, scroll: Boolean = false) {
        this.awaitNode(label, scroll) { true }
    }

    protected fun assertDisabled(label: String) {
        this.awaitNode(label, scroll = false) { !it.isEnabled }
    }

    protected fun assertNotVisible(label: String) {
        assertTrue("Controle inesperado: '$label'", this.visibleNodes().none { it.matches(label) })
    }

    protected fun assertOneVisible(label: String) {
        this.awaitVisible(label, scroll = true)
        assertEquals("Ocorrências de '$label'", 1, this.visibleNodes().count { it.matches(label) })
    }

    private fun awaitNode(
        label: String,
        scroll: Boolean,
        matchesAction: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo {
        val deadline = SystemClock.elapsedRealtime() + 5_000L

        do {
            val nodes = this.visibleNodes()
            val node = nodes.asSequence()
                .filter { it.matches(label) }
                .flatMap { generateSequence(it) { ancestor -> ancestor.parent } }
                .firstOrNull(matchesAction)

            if (node != null) return node

            if (scroll) {
                // A sheet that opened halfway hides its last options until it is expanded.
                listOf(AccessibilityAction.ACTION_EXPAND, AccessibilityAction.ACTION_SCROLL_FORWARD)
                    .firstNotNullOfOrNull { action -> nodes.firstOrNull { it.supports(action) }?.let { it to action } }
                    ?.let { (node, action) -> node.performAction(action.id) }
            }

            SystemClock.sleep(if (scroll) 300L else 50L)
        } while (SystemClock.elapsedRealtime() < deadline)

        error("Controle '$label' indisponível. Visíveis: " +
            this.visibleNodes().mapNotNull { it.text ?: it.contentDescription })
    }

    private fun visibleNodes(): List<AccessibilityNodeInfo> {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            this.uiAutomation.clearCache()
        }

        return this.uiAutomation.rootInActiveWindow
            ?.let { root -> this.descendants(root).filter { it.isVisibleToUser }.toList() }
            .orEmpty()
    }

    private fun descendants(node: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
        yield(node)

        for (index in 0 until node.childCount) {
            node.getChild(index)?.let { yieldAll(this@OfflineStudyUiTest.descendants(it)) }
        }

    }

    private fun AccessibilityNodeInfo.matches(label: String): Boolean =
        this.text?.toString() == label || this.contentDescription?.toString() == label

    private fun AccessibilityNodeInfo.supports(action: AccessibilityAction): Boolean = action in this.actionList

    protected fun selectCalendarDate(date: LocalDate, from: LocalDate = LocalDate.now()) {
        this.scrollToTop()
        val dateLabel = this.context.getString(
            R.string.calendar_selected_day, this.format(date, R.string.date_format_numeric)
        )
        var month = YearMonth.from(from)
        val targetMonth = YearMonth.from(date)

        while (month != targetMonth) {
            val forward = targetMonth > month
            this.click(this.context.getString(if (forward) R.string.calendar_next_month else R.string.calendar_previous_month))
            month = month.plusMonths(if (forward) 1 else -1)
            val title = this.format(month, R.string.date_format_calendar_title)
                .replaceFirstChar { it.titlecase(this.locale) }
            this.awaitVisible(title)
        }

        this.click(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(this.locale)), scroll = true)
        this.awaitVisible(dateLabel, scroll = true)
    }

    protected fun scrollToTop() {
        val action = AccessibilityAction.ACTION_SCROLL_BACKWARD

        repeat(6) {
            val scrollContainer = this.visibleNodes().firstOrNull { it.supports(action) } ?: return

            if (!scrollContainer.performAction(action.id)) return

            SystemClock.sleep(300L)
        }

    }
}
