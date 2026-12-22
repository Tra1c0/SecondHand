// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.database

import android.database.sqlite.SQLiteDatabase
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.latin.LatinIME
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull

/** Stage 119: the clipboard history around backup and restore. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class DatabaseCopyTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val dao get() = assertNotNull(ClipboardDao.getInstance(latinIME))
    private fun texts() = dao.getAll().map { it.text }

    @Before fun setUp() { dao.clear(); dao.insertNewEntry(1, false, "eigener Text", null, null, null) }
    @After fun tearDown() = dao.clear()

    /** The database file of a backup with one clip, [broken] without the table of the gesture data. */
    private fun backup(broken: Boolean): File {
        val file = latinIME.getDatabasePath("restored.db").apply { parentFile!!.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use {
            it.execSQL(ClipboardDao.CREATE_TABLE)
            it.execSQL(ClipboardDao.ADD_FILE_COLUMN)
            it.execSQL(ClipboardDao.ADD_MIME_TYPE_COLUMN)
            if (!broken) it.execSQL(helium314.keyboard.latin.utils.GestureDataDao.CREATE_TABLE)
            it.execSQL("INSERT INTO CLIPBOARD (TIMESTAMP, PINNED, TEXT) VALUES (5, 0, 'aus der Sicherung')")
            it.version = 3
        }
        return file
    }

    @Test fun `a damaged backup changes nothing, also not the clips held in memory`() {
        assertFails { Database.copyFromDb(backup(broken = true), latinIME) }
        assertEquals(listOf("eigener Text"), texts())
    }

    @Test fun `a good backup replaces the clips`() {
        Database.copyFromDb(backup(broken = false), latinIME)
        assertEquals(listOf("aus der Sicherung"), texts())
    }

    @Test fun `the file holds the newest clip before it is copied`() {
        val db = Database.getInstance(latinIME)
        db.setWriteAheadLoggingEnabled(true)
        dao.insertNewEntry(2, false, "der neueste", null, null, null)
        Database.completeFile(latinIME)
        val copy = File(latinIME.cacheDir, "copy.db")
        File(assertNotNull(db.writableDatabase.path)).copyTo(copy, overwrite = true)
        val found = SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READONLY).use { it.rawQuery("SELECT TEXT FROM CLIPBOARD", null).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) } } }
        db.setWriteAheadLoggingEnabled(false)
        assertEquals(setOf("eigener Text", "der neueste"), found.toSet())
    }
}
