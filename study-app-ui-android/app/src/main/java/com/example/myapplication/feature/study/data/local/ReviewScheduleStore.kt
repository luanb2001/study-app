package com.example.myapplication.feature.study.data.local

import android.content.Context
import com.example.myapplication.feature.account.data.local.AccountSessionStore
import com.example.myapplication.feature.account.data.local.DeviceIdentityStore
import com.example.myapplication.feature.study.domain.model.ReviewSchedule

class ReviewScheduleStore(
    context: Context,
    private val accountId: String =
        AccountSessionStore(context).load()?.accountId
            ?: DeviceIdentityStore(context).installationId(),
    private val studyDatabase: StudyDatabase = StudyDatabase.shared(context)
) {

    fun load(): List<ReviewSchedule> = this@ReviewScheduleStore.studyDatabase.loadReviews(this@ReviewScheduleStore.accountId)

    fun save(schedules: List<ReviewSchedule>) = this@ReviewScheduleStore.studyDatabase.replaceReviews(this@ReviewScheduleStore.accountId, schedules)
}
