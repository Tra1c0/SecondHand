// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Looper
import android.text.InputType
import androidx.core.view.inputmethod.InputContentInfoCompat
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.TypingRig
import helium314.keyboard.latin.database.ClipboardDao
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Stage 119: images for fields that name no image types go through the system clipboard; and what the user reads when one is not taken. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class, ShadowProximityInfo::class])
class ImagePasteTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val rig = TypingRig(latinIME)
    private val manager get() = latinIME.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val dao get() = ClipboardDao.getInstance(latinIME)!!
    private val image = InputContentInfoCompat(Uri.parse("content://stage119/bild.png"), ClipDescription("", arrayOf("image/png")), null)

    @Before fun setUp() {
        Robolectric.buildContentProvider(Stage65ImageProvider::class.java).create("stage119")
        rig.setUp {
            latinIME.prefs().edit().putBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, true).putBoolean(Settings.PREF_CLIPBOARD_USE_FILES, true).commit()
        }
        dao.clear()
    }
    @After fun tearDown() { dao.clear(); ShadowInputMethodService.reset() }

    /** Android reports a new clip after the call has returned, on the main thread (`ClipboardManager` posts it). */
    private fun reported() { latinIME.clipboardHistoryManager.onPrimaryClipChanged(); shadowOf(Looper.getMainLooper()).idle() }
    private fun entries() = dao.getAll().map { Triple(it.text, it.filename, it.timeStamp) }
    private fun clip() = manager.primaryClip?.getItemAt(0)?.text?.toString()
    private fun waitUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < end) { Thread.sleep(20); shadowOf(Looper.getMainLooper()).idle() }
        assertTrue(condition())
    }

    @Test fun `the pasted image and the clip brought back are no new entries`() {
        manager.setPrimaryClip(ClipData.newPlainText("", "vorher"))
        val before = entries()
        assertEquals(listOf("vorher"), before.map { it.first })
        latinIME.clipboardHistoryManager.pasteWithoutChangingClips(image)
        reported()
        assertEquals(before, entries())
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(5)) // so that a new entry would have another time
        waitUntil { clip() == "vorher" } // Robolectric reports it inside the call, once
        assertEquals(before, entries())
        manager.setPrimaryClip(ClipData.newPlainText("", "danach"))
        assertTrue("danach" in entries().map { it.first }) // and the next clip is kept as usual
    }

    // stage 123 (review): with an empty clipboard nothing is brought back, and the report still comes later
    @Test fun `the pasted image is no entry when the clipboard was empty`() {
        manager.clearPrimaryClip()
        dao.clear()
        latinIME.clipboardHistoryManager.pasteWithoutChangingClips(image)
        reported()
        assertEquals(emptyList(), entries())
        manager.setPrimaryClip(ClipData.newPlainText("", "danach"))
        assertEquals(listOf("danach"), entries().map { it.first })
        manager.setPrimaryClip(ClipData("", arrayOf("image/png"), ClipData.Item(image.contentUri)))
        waitUntil { entries().size == 2 } // copied by the owner later: kept as usual
    }

    @Test fun `something copied right after pasting an image stays`() {
        manager.setPrimaryClip(ClipData.newPlainText("", "vorher"))
        latinIME.clipboardHistoryManager.pasteWithoutChangingClips(image)
        reported()
        manager.setPrimaryClip(ClipData.newPlainText("", "neu"))
        Thread.sleep(700)
        assertEquals("neu", clip())
    }

    @Test fun `an image the app does not take is said`() {
        fun toast() = ShadowToast.getTextOfLatestToast()
        val expected = latinIME.getString(R.string.agent_image_not_taken)
        ShadowInputMethodService.acceptedMimeTypes = arrayOf("image/gif")
        rig.startField("", inputType = InputType.TYPE_CLASS_TEXT)
        latinIME.mKeyboardActionListener.onContent(image)
        assertEquals(expected, toast())
        ShadowToast.reset()
        ShadowInputMethodService.acceptedMimeTypes = arrayOf("image/png")
        ShadowInputMethodService.contentCommit = { false }
        latinIME.mKeyboardActionListener.onContent(image)
        assertEquals(expected, toast())
        ShadowToast.reset()
        ShadowInputMethodService.contentCommit = { true }
        latinIME.mKeyboardActionListener.onContent(image)
        assertEquals(null, toast())
    }
}
