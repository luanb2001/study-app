package com.example.myapplication

import com.example.myapplication.feature.study.domain.NotionAccountLinks
import com.example.myapplication.feature.study.domain.model.SubjectNotionSource
import org.junit.Assert.assertEquals
import org.junit.Test

class NotionAccountLinksTest {
    @Test
    fun countsThePagesOfOneAccountAndTheSubjectsTheyBelongTo() {
        val sources = listOf(
            SubjectNotionSource("1", "Física", "c1", "p1", "Leis"),
            // The same subject typed another way counts once.
            SubjectNotionSource("2", " FÍSICA ", "c1", "p2", "Energia"),
            SubjectNotionSource("3", "Química", "c1", "p3", "Ligações"),
            SubjectNotionSource("4", "Química", "c2", "p4", "Ácidos")
        )

        assertEquals(NotionAccountLinks(3, 2), NotionAccountLinks.of("c1", sources))
        assertEquals(NotionAccountLinks(1, 1), NotionAccountLinks.of("c2", sources))
        assertEquals(NotionAccountLinks(0, 0), NotionAccountLinks.of("c3", sources))
    }
}
