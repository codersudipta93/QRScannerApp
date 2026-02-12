package com.example.qrscannerapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, "qr_logs.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE logs (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "decrypted_text TEXT," +
                    "timestamp TEXT)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS logs")
        onCreate(db)
    }

    fun insertLog(decryptedText: String, timestamp: String): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("decrypted_text", decryptedText)
            put("timestamp", timestamp)
        }
        return db.insert("logs", null, values)
    }

    fun getAllLogs(): List<Pair<String, String>> {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT decrypted_text, timestamp FROM logs ORDER BY id DESC", null)
        val logs = mutableListOf<Pair<String, String>>()

        while (cursor.moveToNext()) {
            val text = cursor.getString(0)
            val time = cursor.getString(1)
            logs.add(Pair(text, time))
        }
        cursor.close()
        return logs
    }
}
