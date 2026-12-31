package com.example.myapplication

import com.example.myapplication.feature.study.data.sync.StudySyncWorker
import com.example.myapplication.feature.study.data.sync.SyncRejection
import com.example.myapplication.feature.study.data.sync.refusedStatusCode
import com.example.myapplication.feature.study.data.sync.refusedSyncStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncRefusalTest {
    @Test
    fun onlyARefusalCarriesAStatusCode() {
        assertEquals(403, refusedStatusCode(refusedSyncStatus(403)))
        assertNull(refusedStatusCode(StudySyncWorker.RETRY_STATUS))
        assertNull(refusedStatusCode("o servidor recusou o envio (erro 403)."))
        assertNull(refusedStatusCode(null))
    }

    @Test
    fun textStoredByOlderVersionsAndNewCodesFallBackToTheGeneralMessage() {
        assertEquals(SyncRejection.NOTION_PAGE_LIMIT, SyncRejection.from("NOTION_PAGE_LIMIT"))
        assertEquals(SyncRejection.INVALID_CHANGE, SyncRejection.from("durationMinutes: deve ser menor"))
        assertEquals(SyncRejection.INVALID_CHANGE, SyncRejection.from("CODE_FROM_THE_FUTURE"))
        assertEquals(SyncRejection.INVALID_CHANGE, SyncRejection.from(""))
    }
}
