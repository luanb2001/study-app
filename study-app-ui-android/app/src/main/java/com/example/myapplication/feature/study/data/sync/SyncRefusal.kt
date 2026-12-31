package com.example.myapplication.feature.study.data.sync

private const val REFUSED_STATUS_PREFIX = "SYNC_REFUSED_"

internal fun refusedSyncStatus(statusCode: Int): String = "$REFUSED_STATUS_PREFIX$statusCode"

internal fun refusedStatusCode(syncStatus: String?): Int? = syncStatus
    ?.takeIf { it.startsWith(REFUSED_STATUS_PREFIX) }
    ?.removePrefix(REFUSED_STATUS_PREFIX)
    ?.toIntOrNull()

/** The names are the codes sent by the server and are stored on the device, so they must not change. */
enum class SyncRejection {
    CHANGE_ALREADY_SENT, INVALID_CHANGE, NOTION_PAGE_LIMIT, STUDY_DATE_IN_FUTURE;

    companion object {
        /** Servers without codes, and rejections stored by older versions, have free text here. */
        fun from(code: String): SyncRejection = entries.firstOrNull { it.name == code } ?: INVALID_CHANGE
    }
}
