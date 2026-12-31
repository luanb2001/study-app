package com.example.myapplication.feature.study.domain.model

const val MAX_NOTION_PAGE_TITLE_LENGTH = 200

data class SubjectNotionSource(
    val id: String,
    val subject: String,
    val connectionId: String,
    val pageId: String,
    val pageTitle: String
)
