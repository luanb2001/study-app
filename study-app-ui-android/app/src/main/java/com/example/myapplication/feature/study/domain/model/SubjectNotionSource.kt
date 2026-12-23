package com.example.myapplication.feature.study.domain.model

const val MAX_NOTION_PAGE_TITLE_LENGTH = 200

/**
 * A Notion page linked to a subject, synchronized with the account. [subject] can change without losing the
 * link, so a renamed subject keeps its pages. [pageTitle] may be blank for links saved before titles were kept.
 */
data class SubjectNotionSource(
    val id: String,
    val subject: String,
    val connectionId: String,
    val pageId: String,
    val pageTitle: String
)
