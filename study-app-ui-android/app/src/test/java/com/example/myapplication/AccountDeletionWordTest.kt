package com.example.myapplication

import com.example.myapplication.feature.account.ui.isDeletionWordTyped
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDeletionWordTest {
    @Test
    fun acceptsTheWordIgnoringCaseAndSurroundingSpaces() {
        assertTrue(isDeletionWordTyped("EXCLUIR", "EXCLUIR"))
        assertTrue(isDeletionWordTyped("  excluir ", "EXCLUIR"))
    }

    @Test
    fun rejectsAnythingElse() {
        assertFalse(isDeletionWordTyped("", "EXCLUIR"))
        assertFalse(isDeletionWordTyped("exclui", "EXCLUIR"))
        assertFalse(isDeletionWordTyped("excluir conta", "EXCLUIR"))
        assertFalse(isDeletionWordTyped("ex cluir", "EXCLUIR"))
    }
}
