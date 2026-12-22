// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
import android.view.LayoutInflater
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertSame

/**
 * Stage 126, seen in the emulator (runs 51037979724 and 51040499308): the back button Android draws below the keyboard with gesture
 * navigation did nothing. Android inflates it with the inflater of the keyboard service, and the button asks whether its context is an
 * input method; the storage context of the fork below the service had an inflater of its own.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class])
class SystemBackButtonTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)

    @Test fun viewsOfTheServiceKnowTheService() {
        assertSame<Context>(latinIME, LayoutInflater.from(latinIME).context)
        assertSame(LayoutInflater.from(latinIME), LayoutInflater.from(latinIME), "one inflater, as Android gives it")
        assertSame<Context>(latinIME, (latinIME.getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater).context)
    }
}
