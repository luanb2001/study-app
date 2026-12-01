package com.example.myapplication

import com.example.myapplication.feature.study.domain.model.fitsStudyDuration
import com.example.myapplication.feature.study.domain.model.isValidStudyDescription
import com.example.myapplication.feature.study.domain.model.isValidStudySubject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyLimitsTest {
    @Test
    fun subjectAccepts120CharactersAndRejectsBlankAndOverLimit() {
        assertTrue(isValidStudySubject("a".repeat(120)))
        assertFalse(isValidStudySubject("a".repeat(121)))
        assertFalse(isValidStudySubject(" ".repeat(120)))
    }

    @Test
    fun descriptionAcceptsEmptyAnd2000CharactersAndRejectsLargerValues() {
        assertTrue(isValidStudyDescription(""))
        assertTrue(isValidStudyDescription("a".repeat(2000)))
        assertFalse(isValidStudyDescription("a".repeat(2001)))
    }

    @Test
    fun pomodoroCountsPreviousCyclesWithoutOverflow() {
        assertTrue(fitsStudyDuration(360, 4))
        assertFalse(fitsStudyDuration(361, 4))
        assertTrue(fitsStudyDuration(25, 1, completedMinutes = 1415))
        assertFalse(fitsStudyDuration(25, 1, completedMinutes = 1416))
        assertFalse(fitsStudyDuration(1440, Int.MAX_VALUE))
    }
}
