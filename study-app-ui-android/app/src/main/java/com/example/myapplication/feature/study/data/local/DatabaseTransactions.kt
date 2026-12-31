package com.example.myapplication.feature.study.data.local

import android.database.sqlite.SQLiteOpenHelper

internal fun <T> SQLiteOpenHelper.inTransaction(operation: () -> T): T {
    val db = this.writableDatabase
    db.beginTransaction()

    try {
        val result = operation()
        db.setTransactionSuccessful()
        return result
    } finally {
        db.endTransaction()
    }
}
