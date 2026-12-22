// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import android.os.Bundle
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.LatinIME
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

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
}
