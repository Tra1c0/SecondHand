// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.getStringOrNull
import androidx.core.database.sqlite.transaction
import helium314.keyboard.latin.utils.GestureDataDao
import helium314.keyboard.latin.utils.Log
import java.io.File

class Database private constructor(context: Context, name: String = NAME) : SQLiteOpenHelper(context, name, null, VERSION) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(ClipboardDao.CREATE_TABLE)
        onUpgrade(db, 0, VERSION)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion <= 1) {
            db.execSQL(GestureDataDao.CREATE_TABLE)
        }
        if (oldVersion <= 2) {
            db.execSQL(ClipboardDao.ADD_FILE_COLUMN)
            db.execSQL(ClipboardDao.ADD_MIME_TYPE_COLUMN)
        }
    }

    /** Fork, stage 119: a row of the clipboard table of a backup. */
    private class SavedClip(val timestamp: Long, val pinned: Boolean, val text: String?, val file: String?, val mimeTypes: List<String>?)

    companion object {
        private val TAG = Database::class.java.simpleName
        private const val VERSION = 3
        const val NAME = "heliboard.db"
        private var instance: Database? = null
        fun getInstance(context: Context): Database {
            if (instance == null)
                instance = Database(context)
            return instance!!
        }

        /**
         * Fork, stage 119: writes what is still in the write-ahead log into the file, for the backup, which copies only the file. Without
         * a log (it depends on the device) nothing happens.
         */
        fun completeFile(context: Context) {
            runCatching { getInstance(context).writableDatabase.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() } }
                .onFailure { Log.w(TAG, "could not complete the database file: ${it.javaClass.simpleName}") }
        }

        // needs to be in sync with db version
        fun copyFromDb(file: File, context: Context) {
            if (!file.exists())
                return
            val otherDb = Database(context, file.name) // this upgrades the DB if necessary
            val clipDao = ClipboardDao.getInstance(context) // insert to dao because of cache
            val db = getInstance(context)

            try {
                // fork, stage 119: the file is read to its end before anything here is cleared. The roll-back of the transaction does not
                // reach the clips ClipboardDao holds in memory: a damaged file left them empty or foreign until the keyboard restarted.
                val clips = otherDb.readableDatabase.rawQuery("SELECT TIMESTAMP, PINNED, TEXT, FILE, MIME_TYPE FROM CLIPBOARD", null).use {
                    buildList {
                        while (it.moveToNext()) add(SavedClip(it.getLong(0), it.getInt(1) != 0, it.getStringOrNull(2), it.getStringOrNull(3),
                            it.getStringOrNull(4)?.split("§")))
                    }
                }
                otherDb.readableDatabase.rawQuery("SELECT TIMESTAMP, WORD, EXPORTED, SOURCE_ACTIVE, DATA FROM GESTURE_DATA", null).use { c ->
                    while (c.moveToNext()) { c.getLong(0); c.getString(1); c.getInt(2); c.getInt(3); c.getString(4) }
                    c.moveToPosition(-1)
                    db.writableDatabase.transaction {
                        execSQL("DELETE FROM GESTURE_DATA")
                        while (c.moveToNext()) {
                            execSQL("INSERT INTO GESTURE_DATA (TIMESTAMP, WORD, EXPORTED, SOURCE_ACTIVE, DATA) " +
                                "VALUES (${c.getLong(0)},?,${c.getInt(2)},${c.getInt(3)},?)", arrayOf(c.getString(1), c.getString(4)))
                        }
                        if (clipDao == null) {
                            Log.e(TAG, "can't transfer clipboard data because ClipboardDao is null")
                        } else {
                            clipDao.clear()
                            clips.forEach { clipDao.insertNewEntry(it.timestamp, it.pinned, it.text, it.file, it.mimeTypes, null) }
                        }
                    }
                }
            } finally {
                otherDb.close()
                file.delete()
            }
        }
    }
}
