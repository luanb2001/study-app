package com.example.myapplication.feature.study.domain.model

import java.util.Locale
import java.util.UUID

internal fun studySubjectKey(subject: String): String = subject.trim().lowercase(Locale.ROOT)

internal fun stableReviewId(accountId: String, subject: String): String {
    val key = "$accountId:${studySubjectKey(subject)}"
    return UUID.nameUUIDFromBytes(key.toByteArray(Charsets.UTF_8)).toString()
}
