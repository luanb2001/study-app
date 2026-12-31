package com.studyapp.backend.api;

/** The app translates these names, so a published one must not change. */
enum ApiErrorCode {
    CODE_SENDING_LIMIT,
    EMAIL_NOT_VERIFIED,
    INVALID_ACTION_CODE,
    INVALID_CREDENTIALS,
    INVALID_REQUEST,
    INVALID_SESSION,
    NOTION_RECONNECT_REQUIRED,
    NOTION_UNAVAILABLE,
    RESOURCE_NOT_FOUND,
    SYNC_CONFLICT,
    TOO_MANY_ATTEMPTS
}
