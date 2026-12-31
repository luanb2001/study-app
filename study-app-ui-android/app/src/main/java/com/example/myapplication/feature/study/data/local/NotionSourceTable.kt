package com.example.myapplication.feature.study.data.local

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.DELETE
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.SUBJECT_NOTION_SOURCE
import com.example.myapplication.feature.study.data.local.StudyDatabase.Companion.UPSERT
import com.example.myapplication.feature.study.domain.MAX_NOTION_FLASHCARD_PAGES
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.domain.model.studySubjectKey

internal class NotionSourceTable(
    private val sqLiteOpenHelper: SQLiteOpenHelper,
    private val syncTables: SyncTables
) {
    fun loadSubjectNotionSources(accountId: String): List<SubjectNotionSource> = this.sqLiteOpenHelper.readableDatabase.rawQuery(
        "SELECT id, subject, connection_id, page_id, page_title FROM subject_notion_sources " +
            "WHERE account_id = ? ORDER BY subject_key, page_title, id",
        arrayOf(accountId)
    ).use { cursor ->
        buildList {

            while (cursor.moveToNext()) {
                add(
                    SubjectNotionSource(
                        cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3),
                        cursor.getString(4)
                    )
                )
            }

        }
    }

    fun linkNotionPage(
        accountId: String, subject: String, connectionId: String, pageId: String, pageTitle: String
    ): Boolean = this.sqLiteOpenHelper.inTransaction {
        this.writeNotionSource(accountId, subject, connectionId, pageId, pageTitle)
    }

    fun unlinkNotionPage(accountId: String, id: String): Boolean = this.sqLiteOpenHelper.inTransaction {
        this.deleteNotionSource(accountId, id)
    }

    fun replaceNotionPages(
        accountId: String, subject: String, connectionId: String, pages: Map<String, String>
    ): Boolean = this.sqLiteOpenHelper.inTransaction {
        val subjectKey = studySubjectKey(subject)
        val linked = this.loadSubjectNotionSources(accountId).filter { studySubjectKey(it.subject) == subjectKey }
        val others = linked.count { it.connectionId != connectionId }

        if (others + pages.size > MAX_NOTION_FLASHCARD_PAGES) return@inTransaction false

        linked
            .filter { it.connectionId == connectionId && it.pageId !in pages }
            .forEach { this.deleteNotionSource(accountId, it.id) }

        pages
            .filter { (pageId, title) ->
                linked.none { it.connectionId == connectionId && it.pageId == pageId && it.pageTitle == title.take(MAX_TITLE) }
            }
            .forEach { (pageId, title) -> this.writeNotionSource(accountId, subject, connectionId, pageId, title) }

        true
    }

    fun writeNotionSource(
        accountId: String, subject: String, connectionId: String, pageId: String, pageTitle: String
    ): Boolean {
        val subjectKey = studySubjectKey(subject)
        val linked = this.loadSubjectNotionSources(accountId).filter { studySubjectKey(it.subject) == subjectKey }
        val existing = linked.firstOrNull { it.connectionId == connectionId && it.pageId == pageId }

        if (existing == null && linked.size >= MAX_NOTION_FLASHCARD_PAGES) return false

        val source = SubjectNotionSource(
            existing?.id ?: notionSourceId(accountId, subjectKey, connectionId, pageId),
            existing?.subject ?: subject.trim(), connectionId, pageId, pageTitle.trim().take(MAX_TITLE)
        )
        this.sqLiteOpenHelper.writableDatabase.insertWithOnConflict(
            "subject_notion_sources", null, notionSourceValues(accountId, source.id, source.toPayload()),
            SQLiteDatabase.CONFLICT_REPLACE
        )
        this.syncTables.enqueueChange(accountId, SUBJECT_NOTION_SOURCE, source.id, UPSERT, source.toPayload())
        return true
    }

    private fun deleteNotionSource(accountId: String, id: String): Boolean {
        val removed = this.sqLiteOpenHelper.writableDatabase.delete(
            "subject_notion_sources", "account_id = ? AND id = ?", arrayOf(accountId, id)
        )

        if (removed > 0) this.syncTables.enqueueChange(accountId, SUBJECT_NOTION_SOURCE, id, DELETE, null)

        return removed > 0
    }

    private companion object {
        const val MAX_TITLE = 200
    }
}
