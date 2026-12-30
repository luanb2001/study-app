package com.example.myapplication

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.feature.study.data.mock.ResourceStudyNotesTexts
import com.example.myapplication.feature.study.domain.StudyNotesProgress
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudyNotesTextsTest {
    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
    private val texts = ResourceStudyNotesTexts(this.resources)
    private val first = LocalDate.of(2026, 12, 1)
    private val last = LocalDate.of(2026, 12, 7)

    @Test
    fun theCardsKeepTheirPortugueseTexts() {
        assertEquals("O que é Índice?", this.texts.definition("Índice"))
        assertEquals("Complete: Usei _____ aqui", this.texts.gap("Usei _____ aqui"))
        assertEquals("O que você estudou de Banco em 07/12/2026?", this.texts.studiedOn("Banco", this.last))
        assertEquals(
            "2 estudos, 4 sessões e 1 h 40 min, de 01/12/2026 a 07/12/2026.",
            this.texts.progressAnswer(StudyNotesProgress(2, 4, 100, this.first, this.last))
        )
        assertEquals(
            "1 estudo, 1 sessão e 25 min, em 01/12/2026.",
            this.texts.progressAnswer(StudyNotesProgress(1, 1, 25, this.first, this.first))
        )
    }

    @Test
    fun everyDatePatternKeepsThePortugueseFormat() {
        val locale = Locale.forLanguageTag(this.resources.getString(R.string.app_language_tag))
        val expected = mapOf(
            R.string.date_format_numeric to "01/12/2026",
            R.string.date_format_day_and_month to "01/12",
            R.string.date_format_weekday to "terça-feira, 1 de dezembro",
            R.string.date_format_long to "1 de dezembro de 2026",
            R.string.date_format_long_without_year to "1 de dezembro",
            R.string.date_format_history to "01 de dezembro de 2026",
            R.string.date_format_calendar_title to "dezembro 2026",
            R.string.date_format_month_and_year to "dezembro de 2026",
            R.string.date_format_month to "dezembro"
        )

        expected.forEach { (pattern, text) ->
            assertEquals(text, this.first.format(DateTimeFormatter.ofPattern(this.resources.getString(pattern), locale)))
        }

    }
}
