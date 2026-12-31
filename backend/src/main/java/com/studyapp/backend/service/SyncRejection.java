package com.studyapp.backend.service;

/** The app stores and translates these names, so a published one must not change. */
public enum SyncRejection {
    CHANGE_ALREADY_SENT,
    INVALID_CHANGE,
    NOTION_PAGE_LIMIT,
    STUDY_DATE_IN_FUTURE;

    IllegalArgumentException because(String detail) {
        return new RejectedContentException(this, detail);
    }

    static SyncRejection of(IllegalArgumentException exception) {
        return exception instanceof RejectedContentException rejected ? rejected.syncRejection : INVALID_CHANGE;
    }

    private static final class RejectedContentException extends IllegalArgumentException {
        private final SyncRejection syncRejection;

        private RejectedContentException(SyncRejection syncRejection, String detail) {
            super(detail);
            this.syncRejection = syncRejection;
        }
    }
}
