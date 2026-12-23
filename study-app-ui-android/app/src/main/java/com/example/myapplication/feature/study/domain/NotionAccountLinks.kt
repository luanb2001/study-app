package com.example.myapplication.feature.study.domain

import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import com.example.myapplication.feature.study.domain.model.studySubjectKey

/** How much of the app uses one Notion account: its linked pages and the subjects they belong to. */
internal data class NotionAccountLinks(val pageCount: Int, val subjectCount: Int) {
    companion object {
        fun of(connectionId: String, sources: List<SubjectNotionSource>): NotionAccountLinks {
            val linked = sources.filter { it.connectionId == connectionId }
            return NotionAccountLinks(linked.size, linked.map { studySubjectKey(it.subject) }.distinct().size)
        }
    }
}
