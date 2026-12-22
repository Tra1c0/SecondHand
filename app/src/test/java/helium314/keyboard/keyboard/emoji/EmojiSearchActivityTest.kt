// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import android.os.Bundle
import android.os.Looper
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.LatinIME
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import kotlin.test.AfterTest
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Stage 116 (owner: "Das zuletzt gesuchte Wort bleibt stehen, ich muss es von Hand löschen"). */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class])
class EmojiSearchActivityTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)

    @Test fun everyOpeningStartsEmpty() {
        latinIME.toString()
        val first = Robolectric.buildActivity(EmojiSearchActivity::class.java).create()
        first.get().searchText = "Katze"
        first.start().resume().pause().stop().destroy()
        assertEquals("", Robolectric.buildActivity(EmojiSearchActivity::class.java).create().get().searchText)
    }

    @Test fun theSameSearchKeepsItsWordWhenTheSystemRebuildsIt() {
        val first = Robolectric.buildActivity(EmojiSearchActivity::class.java).create()
        first.get().searchText = "Katze"
        val state = Bundle()
        first.start().resume().pause().saveInstanceState(state).stop().destroy()
        assertEquals("Katze", Robolectric.buildActivity(EmojiSearchActivity::class.java).create(state).get().searchText)
    }

    /**
     * Stage 126, seen in the emulator (run 51026356046): the keyboard of the app's field is still visible when the search opens, goes for a
     * moment when the field changes and comes back for the search. On a slow device that takes longer than 200 ms: the search closed itself.
     */
    @Test fun aSlowChangeOfTheKeyboardDoesNotCloseTheSearch() {
        val search = openSearch()
        assertTrue(search.onKeyboardPlaced(true)) // still the keyboard of the app
        ShadowInputMethodService.currentPrivateImeOptions = null // which works for the field of the app
        search.onKeyboardPlaced(false)
        idle(1500)
        assertFalse(search.isFinishing, "the search waits for its keyboard")
        search.onKeyboardPlaced(true)
        idle(6000)
        assertFalse(search.isFinishing, "the keyboard came")
    }

    @Test fun theSearchStillGoesWithItsKeyboard() {
        val search = openSearch()
        search.onKeyboardPlaced(true)
        ShadowInputMethodService.currentPrivateImeOptions = SEARCH_FIELD
        ShadowInputMethodService.inputViewShown = false // hidden by the user, at once after the opening
        search.onKeyboardPlaced(false)
        idle(400)
        assertTrue(search.isFinishing, "the user hid the keyboard of the search")
    }

    @Test fun aSearchWhoseKeyboardNeverComesDoesNotStay() {
        val search = openSearch()
        search.onKeyboardPlaced(true)
        search.onKeyboardPlaced(false)
        idle(6000)
        assertTrue(search.isFinishing)
    }

    private fun openSearch(): EmojiSearchActivity {
        val switcher = KeyboardSwitcher.getInstance()
        latinIME.setInputView(switcher.onCreateInputView(latinIME, true))
        switcher.reloadMainKeyboard()
        assertNotNull(switcher.keyboard)
        val controller = Robolectric.buildActivity(EmojiSearchActivity::class.java).create().start().resume()
        controller.get().onEnterAnimationComplete()
        return controller.get()
    }

    private fun idle(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @AfterTest fun reset() = ShadowInputMethodService.reset()

    private companion object {
        const val SEARCH_FIELD = "helium314.keyboard.keyboard.emoji.search.300,"
    }
}
