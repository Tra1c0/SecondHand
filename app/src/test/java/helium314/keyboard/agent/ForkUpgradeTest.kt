// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.App
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Build 12 fix (P84): an update of the fork must not run HeliBoard's old version migrations. They
 * reset the owner's settings on every update. What the update does to the look: [BlockLooksTest].
 */
@RunWith(RobolectricTestRunner::class)
class ForkUpgradeTest {
    private val context = ApplicationProvider.getApplicationContext<App>()
    private val prefs get() = context.prefs()

    @Before fun setUp() {
        prefs.edit(commit = true) { clear() }
        // the version stored before the update must differ from the running one, else nothing upgrades
        assertTrue(BuildConfig.VERSION_CODE !in listOf(12, 13))
    }

    @Test fun aLaterUpdateLeavesEverySettingOfTheMigrationsAlone() {
        prefs.edit(commit = true) {
            putInt(Settings.PREF_VERSION_CODE, 13)
            putFloat(Settings.PREF_FONT_SCALE, 1.3f)
            putBoolean(Settings.PREF_SUGGEST_PUNCTUATION, true)
            putBoolean(Settings.PREF_BIGRAM_PREDICTIONS, true) // <= 3201 forced punctuation to !bigram
        }
        checkVersionUpgrade(context)
        assertEquals(1.3f, prefs.getFloat(Settings.PREF_FONT_SCALE, -1f))
        assertTrue(prefs.getBoolean(Settings.PREF_SUGGEST_PUNCTUATION, false))
        assertEquals(BuildConfig.VERSION_CODE, prefs.getInt(Settings.PREF_VERSION_CODE, 0))
    }

    // stage 62: the shipped APK is no longer debuggable, a stored "debug mode on" is reset once
    private val debugKey = helium314.keyboard.latin.settings.DebugSettings.PREF_DEBUG_MODE

    @Test fun aStoredDebugModeIsSwitchedOffOnceOnTheFirstUpdate() {
        prefs.edit(commit = true) {
            putInt(Settings.PREF_VERSION_CODE, 13)
            putBoolean(debugKey, true)
        }
        helium314.keyboard.latin.define.DebugFlags.DEBUG_ENABLED = true // as App.onCreate read it before the upgrade
        checkVersionUpgrade(context)
        assertFalse(prefs.getBoolean(debugKey, true))
        assertFalse(helium314.keyboard.latin.define.DebugFlags.DEBUG_ENABLED, "the running flag follows the reset")
        // the owner switches it on again later; the next update leaves it alone
        prefs.edit(commit = true) { putBoolean(debugKey, true); putInt(Settings.PREF_VERSION_CODE, 14) }
        checkVersionUpgrade(context)
        assertTrue(prefs.getBoolean(debugKey, false))
    }

    @Test fun debugModeThatIsOffOrUnsetStaysAsItIs() {
        prefs.edit(commit = true) { putInt(Settings.PREF_VERSION_CODE, 13); putBoolean(debugKey, false) }
        checkVersionUpgrade(context)
        assertFalse(prefs.getBoolean(debugKey, true))
        prefs.edit(commit = true) { clear(); putInt(Settings.PREF_VERSION_CODE, 13) }
        checkVersionUpgrade(context)
        assertFalse(prefs.contains(debugKey))
        assertTrue(prefs.getBoolean(DebugModeReset.DONE_KEY, false))
    }

    @Test fun aFreshInstallCountsAsDoneSoALaterOnPurposeDebugModeStays() {
        checkVersionUpgrade(context) // no stored version: fresh install
        assertTrue(prefs.getBoolean(DebugModeReset.DONE_KEY, false))
        prefs.edit(commit = true) { putBoolean(debugKey, true); putInt(Settings.PREF_VERSION_CODE, 13) }
        checkVersionUpgrade(context)
        assertTrue(prefs.getBoolean(debugKey, false))
    }
}
