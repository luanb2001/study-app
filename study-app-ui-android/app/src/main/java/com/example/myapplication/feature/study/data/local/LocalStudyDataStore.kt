package com.example.myapplication.feature.study.data.local

import android.content.Context
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.domain.FlashcardRefreshChange
import com.example.myapplication.feature.study.domain.model.ReviewDifficulty
import com.example.myapplication.feature.study.domain.model.StoredFlashcard
import com.example.myapplication.feature.study.domain.model.ReviewSchedule
import com.example.myapplication.feature.study.domain.model.ScheduledStudy
import com.example.myapplication.feature.study.domain.model.StudyEntry
import java.time.LocalDate

class LocalStudyDataStore(
    private val context: Context,
    private val accountId: String =
        AccountSessionStore(context).load()?.accountId
            ?: DeviceIdentityStore(context).installationId(),
    private val studyDatabase: StudyDatabase = StudyDatabase.shared(context)
) {

    fun flashcards() = this.studyDatabase.loadFlashcards(this.accountId)

    fun saveFlashcard(card: StoredFlashcard, creating: Boolean) =
        this.studyDatabase.saveFlashcard(this.accountId, card, creating)

    fun saveGeneratedFlashcards(cards: List<StoredFlashcard>) =
        this.studyDatabase.saveGeneratedFlashcards(this.accountId, cards)

    fun deleteFlashcard(id: String) = this.studyDatabase.deleteFlashcard(this.accountId, id)

    fun applyFlashcardRefresh(changes: List<FlashcardRefreshChange>) =
        this.studyDatabase.applyFlashcardRefresh(this.accountId, changes)

    fun flashcardReviewState(subject: String) =
        this.studyDatabase.loadFlashcardReviewState(this.accountId, subject)

    fun subjectNotionSources() = this.studyDatabase.loadSubjectNotionSources(this.accountId)

    fun linkNotionPage(subject: String, connectionId: String, pageId: String, pageTitle: String) =
        this.studyDatabase.linkNotionPage(this.accountId, subject, connectionId, pageId, pageTitle)

    fun unlinkNotionPage(id: String) = this.studyDatabase.unlinkNotionPage(this.accountId, id)

    fun replaceNotionPages(subject: String, connectionId: String, pages: Map<String, String>) =
        this.studyDatabase.replaceNotionPages(this.accountId, subject, connectionId, pages)

    fun completeFlashcardReview(
        sessionId: String, subject: String, ratings: Map<String, ReviewDifficulty>, durationMinutes: Int,
        extraPart: Boolean = false
    ) = this.studyDatabase.completeFlashcardReviewAndEnqueue(
        this.accountId, sessionId, subject, ratings, durationMinutes, extraPart
    )

    fun recordStudy(entry: StudyEntry, review: ReviewSchedule) =
        this.studyDatabase.recordStudyAndEnqueue(this.accountId, entry, review)

    fun recordStudyOnce(entry: StudyEntry, isReview: Boolean, scheduledStudyId: String) =
        this.studyDatabase.recordStudyOnceAndEnqueue(this.accountId, entry, isReview, scheduledStudyId)

    fun pendingChangeCount(): Int = this.studyDatabase.pendingChangeCount(this.accountId)

    fun saveReview(review: ReviewSchedule) =
        this.studyDatabase.saveReviewAndEnqueue(this.accountId, review)

    fun scheduleStudy(study: ScheduledStudy) =
        this.studyDatabase.scheduleStudyAndEnqueue(this.accountId, study)

    fun rescheduleReview(reviewId: String, newDate: LocalDate) =
        this.studyDatabase.rescheduleReviewAndEnqueue(this.accountId, reviewId, newDate)

    fun deleteStudyAndReviewIfLast(studyId: String) =
        this.studyDatabase.deleteStudyAndReviewIfLast(this.accountId, studyId)

    fun cancelScheduledStudy(studyId: String) =
        this.studyDatabase.cancelScheduledStudyAndEnqueue(this.accountId, studyId)

    fun loadStudies(): List<StudyEntry> = this@LocalStudyDataStore.studyDatabase.loadStudies(this@LocalStudyDataStore.accountId)

    fun saveStudies(studies: List<StudyEntry>) {
        this@LocalStudyDataStore.studyDatabase.replaceStudies(this@LocalStudyDataStore.accountId, studies)
    }

    fun loadScheduledStudies(): List<ScheduledStudy> = this@LocalStudyDataStore.studyDatabase.loadScheduledStudies(this@LocalStudyDataStore.accountId)

    fun saveScheduledStudies(studies: List<ScheduledStudy>) {
        this@LocalStudyDataStore.studyDatabase.replaceScheduledStudies(this@LocalStudyDataStore.accountId, studies)
    }

    fun enqueueStudyUpsert(study: StudyEntry) = this@LocalStudyDataStore.studyDatabase.enqueueStudyUpsert(this@LocalStudyDataStore.accountId, study)

    fun enqueueStudyDelete(studyId: String) = this@LocalStudyDataStore.studyDatabase.enqueueStudyDelete(this@LocalStudyDataStore.accountId, studyId)

    fun deleteStudy(studyId: String) = this@LocalStudyDataStore.studyDatabase.deleteStudy(this@LocalStudyDataStore.accountId, studyId)

    fun enqueueScheduledStudyUpsert(study: ScheduledStudy) =
        this@LocalStudyDataStore.studyDatabase.enqueueScheduledStudyUpsert(this@LocalStudyDataStore.accountId, study)

    fun enqueueScheduledStudyDelete(studyId: String) =
        this@LocalStudyDataStore.studyDatabase.enqueueScheduledStudyDelete(this@LocalStudyDataStore.accountId, studyId)

    fun deleteScheduledStudy(studyId: String) =
        this@LocalStudyDataStore.studyDatabase.deleteScheduledStudy(this@LocalStudyDataStore.accountId, studyId)

    fun claimDeviceDataForAccount(installationId: String, accountId: String) =
        this@LocalStudyDataStore.studyDatabase.claimDeviceData(installationId, this@LocalStudyDataStore.accountId)
}
