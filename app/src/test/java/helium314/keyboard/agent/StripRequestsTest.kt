// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.content.Intent
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import dev.agentkeyboard.core.CommandContext
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import dev.agentkeyboard.core.AvailableBuild
import dev.agentkeyboard.core.ReleaseAsset
import dev.agentkeyboard.core.UpdateReleases
import helium314.keyboard.agent.updates.UpdateChip
import helium314.keyboard.agent.updates.UpdateSettings
import helium314.keyboard.agent.updates.UpdateStatus
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Stage 64b: fewer requests to the system and to the app per strip update, with the behaviour unchanged:
 * the shared lock state ([LockState]) and what it must never do (miss a lock), the text behind the cursor
 * and the clipboard in field chips, the clip classification, Smart Paste, the rows and the update chip,
 * the haptic plan. Counts come from the code's own seams and from the [TypingPerf] counters.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class], qualifiers = "de")
class StripRequestsTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private var t = 0L
    private var raw = false
    private val defaultClip = ClipVault.currentClip
    private val defaultMyData = FieldSuggestionChips.myData

    @Before fun setUp() {
        LockState.resetForTest()
        t = 0L
        raw = false
        LockState.clock = { t }
        LockState.normal.read = { raw }
        LockState.credentials.read = { raw }
        latinIME.prefs().edit().clear().putBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, false).commit()
        ClipVault.clear()
    }

    @After fun tearDown() {
        helium314.keyboard.ShadowInputMethodService.reset()
        LockState.resetForTest()
        ClipVault.currentClip = defaultClip
        ClipVault.clear()
        ClipVault.clock = { System.currentTimeMillis() }
        FieldSuggestionChips.forget()
        FieldSuggestionChips.fieldStarted()
        FieldSuggestionChips.myData = defaultMyData
        latinIME.prefs().edit().clear().commit()
    }

    private fun broadcast(action: String) {
        RuntimeEnvironment.getApplication().sendBroadcast(Intent(action))
        shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    // --- the shared lock state ---

    @Test fun anUnlockedAnswerIsAskedOnceForAboutASecond() {
        repeat(50) { assertFalse(LockState.isLocked(latinIME)) }
        assertEquals(1, LockState.normal.reads, "fifty asks, one request to the system")
        t = LockState.UNLOCKED_MILLIS - 1
        assertFalse(LockState.isLocked(latinIME))
        assertEquals(1, LockState.normal.reads)
        t = LockState.UNLOCKED_MILLIS
        assertFalse(LockState.isLocked(latinIME))
        assertEquals(2, LockState.normal.reads, "after the cache time it asks again")
    }

    @Test fun aLockBetweenTwoKeyPressesIsSeenAtTheLatestAfterTheCacheTime() {
        assertFalse(LockState.isLocked(latinIME))
        raw = true
        t = 500
        assertFalse(LockState.isLocked(latinIME), "inside the cache time the old answer stands (this is the bound)")
        t = LockState.UNLOCKED_MILLIS
        assertTrue(LockState.isLocked(latinIME), "at the cache time the lock is seen")
    }

    @Test fun aScreenEventDropsTheAnswerAtOnce() {
        for (action in listOf(Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT)) {
            LockState.drop()
            raw = false
            assertFalse(LockState.isLocked(latinIME)) // also registers the receiver
            raw = true
            assertFalse(LockState.isLocked(latinIME), "still cached")
            broadcast(action)
            assertTrue(LockState.isLocked(latinIME), "$action: seen at once, no waiting for the cache time")
            raw = false
            broadcast(action)
            assertFalse(LockState.isLocked(latinIME), "$action: and unlocking is seen at once, too")
        }
    }

    @Test fun lockedIsKeptFromMemoryButNotForLongAndAFailingReadCountsAsLocked() {
        raw = true
        assertTrue(LockState.isLocked(latinIME))
        raw = false
        t = LockState.LOCKED_MILLIS - 1
        assertTrue(LockState.isLocked(latinIME), "from memory")
        t = LockState.LOCKED_MILLIS
        assertFalse(LockState.isLocked(latinIME))
        LockState.drop()
        LockState.normal.read = { error("the system does not answer") }
        assertTrue(LockState.isLocked(latinIME), "fail safe")
    }

    @Test fun everyCallerThatProtectsDataAsksTheSharedStateAndSeesALockAtOnce() {
        // the four seams of the strip path, as they are by default
        val callers = listOf<(Context) -> Boolean>(Memory.deviceLocked, MemoryChips.deviceLocked, FieldSuggestionChips.deviceLocked,
            SmartPasteChips.deviceLocked)
        repeat(10) { for (ask in callers) assertFalse(ask(latinIME)) }
        assertEquals(1, LockState.normal.reads, "forty asks of four callers, one request to the system")
        repeat(10) { assertFalse(UpdateChip.locked(latinIME)) }
        assertEquals(1, LockState.credentials.reads)
        raw = true
        broadcast(Intent.ACTION_SCREEN_OFF)
        for (ask in callers) assertTrue(ask(latinIME), "locked at once after the broadcast")
        assertTrue(UpdateChip.locked(latinIME))
        // and the blocks that use them
        val editor = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; packageName = "app" }
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(editor, false, latinIME.packageName))
        raw = false
        broadcast(Intent.ACTION_USER_PRESENT)
        assertFalse(SmartPasteChips.isBlocked(latinIME, Settings.getValues(), editor), "unlocked: a normal text field")
        assertFalse(FieldSuggestionChips.isBlocked(latinIME, Settings.getValues(), editor))
        raw = true
        broadcast(Intent.ACTION_SCREEN_OFF)
        assertTrue(SmartPasteChips.isBlocked(latinIME, Settings.getValues(), editor), "locked: blocked at once")
        assertTrue(FieldSuggestionChips.isBlocked(latinIME, Settings.getValues(), editor))
    }

    @Test fun aFieldStartAsksTheSystemOnceMoreAndATapOnAChipAsksLive() {
        assertFalse(LockState.isLocked(latinIME))
        assertEquals(1, LockState.normal.reads)
        raw = true
        val editor = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; packageName = "app"; fieldId = 7 }
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(editor, false, latinIME.packageName))
        TouchModel.load(latinIME, Settings.getValues(), editor, false)
        assertTrue(LockState.isLocked(latinIME), "a new field: the lock state of now")
        val reads = LockState.normal.reads
        for (i in 1..5) assertTrue(LockState.isLocked(latinIME))
        assertEquals(reads, LockState.normal.reads, "and then shared")
        // a tap
        raw = false
        var tapped = 0
        val row = KeyboardCommands.rowFor(FrameLayout(latinIME), listOf(KeyboardCommands.Chip("a") { tapped++ }))
        (row.getChildAt(0) as LinearLayout).getChildAt(0).performClick()
        assertEquals(1, tapped)
        assertFalse(LockState.isLocked(latinIME), "the tap dropped the old answer: asked live")
    }

    // --- the text behind the cursor and the clipboard in field chips (P1) ---

    private val email = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS; packageName = "app"; fieldId = 1
    }
    private var before = ""
    private var after = ""
    private var afterAsks = 0
    private val replaced = mutableListOf<String>()
    private val host = object : KeyboardCommands.Host {
        override val context: Context get() = latinIME
        override val editorInfo: EditorInfo? get() = email
        override val language = "de"
        override fun replace(command: CommandContext, replacement: String): Boolean {
            if (!before.endsWith(command.text)) return false
            before = before.dropLast(command.text.length) + replacement
            replaced += replacement
            return true
        }
        override fun openCalculator(command: dev.agentkeyboard.core.CommandCall) = false
        override val canOpenCalculator = false
        override val cursor: Int get() = before.length
        override fun textBeforeCursor(length: Int): CharSequence = before.takeLast(length)
        override fun textAfterCursor(length: Int): CharSequence { afterAsks++; return after.take(length) }
        override fun markPrivate(text: String) {}
    }

    private fun typeEmail(text: String): List<KeyboardCommands.Chip> {
        before = text
        return FieldSuggestionChips.stripChips(host)
    }

    private fun emailField() {
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(email, false, latinIME.packageName))
        FieldSuggestionChips.myData = { _, _ -> MyData(emails = listOf("max@example.com")) }
        FieldSuggestionChips.fieldStarted()
        after = ""
        afterAsks = 0
    }

    @Test fun typingInAnEmailFieldAsksTheAppForTheTextBehindTheCursorOnce() {
        emailField()
        val system = TypingPerf.systemRequestCount()
        for (typed in listOf("m", "ma", "max", "max@", "max@e", "max@ex", "max@exa", "max@exam", "max@examp")) {
            assertEquals(listOf("✉️ max@example.com"), typeEmail(typed).map { it.label.toString() }, typed)
        }
        assertEquals(1, afterAsks, "nine strip updates, one request to the app")
        assertTrue(TypingPerf.systemRequestCount() - system <= 2, "and at most two to the system (the lock state and the clipboard, once each)")
    }

    @Test fun aCursorThatWentBackAsksAgainAndTextBehindItIsAskedEveryTime() {
        emailField()
        typeEmail("max@exa"); typeEmail("max@exam")
        assertEquals(1, afterAsks)
        // the cursor moved back into the text: the old answer is void, and now there is text behind it
        after = "ple.com"
        assertEquals(emptyList(), typeEmail("max").map { it.label.toString() })
        assertEquals(2, afterAsks)
        typeEmail("max@"); typeEmail("max@e")
        assertEquals(4, afterAsks, "with text behind the cursor every update asks")
        // the text behind the cursor is gone again (the user went to the end): asked, found empty, remembered from there
        after = ""
        assertEquals(listOf("✉️ max@example.com"), typeEmail("max@ex").map { it.label.toString() })
        assertEquals(5, afterAsks)
        typeEmail("max@exa"); typeEmail("max@exam")
        assertEquals(5, afterAsks)
    }

    @Test fun aNewFieldAsksAgain() {
        emailField()
        typeEmail("ma"); typeEmail("max")
        assertEquals(1, afterAsks)
        after = "tail"
        KeyboardCommands.load(latinIME) // a field starts
        assertEquals(emptyList(), typeEmail("maxi").map { it.label.toString() })
        assertEquals(2, afterAsks, "the cursor is further than before, but this is another field")
    }

    @Test fun theTapAsksAgainSoNothingLandsInFrontOfText() {
        emailField()
        val chip = typeEmail("ma").single()
        assertEquals(1, afterAsks)
        after = "x" // text appeared behind the cursor after the chips were built
        chip.onTap()
        assertEquals(emptyList(), replaced, "nothing inserted")
        assertEquals("ma", before)
        // one tap, one attempt (as before): the refused chip is used up; the next strip update builds a new one
        after = ""
        chip.onTap()
        assertEquals(emptyList(), replaced)
        val again = typeEmail("ma").single()
        again.onTap()
        assertEquals(listOf("max@example.com"), replaced)
    }

    @Test fun theClipboardIsReadAndClassifiedOncePerClip() {
        var clock = 1_000_000L
        ClipVault.clock = { clock }
        var reads = 0
        ClipVault.currentClip = { reads++; Triple("max@example.com", clock - 1000, false) }
        val classified = ClipVault.classifications
        val system = TypingPerf.systemRequestCount()
        repeat(30) {
            val fresh = ClipVault.freshest(latinIME, dev.agentkeyboard.core.clip.ClipKind.EMAIL, 60_000L)
            assertEquals("max@example.com", fresh?.text)
            assertEquals(null, ClipVault.freshest(latinIME, dev.agentkeyboard.core.clip.ClipKind.PHONE, 60_000L))
        }
        assertEquals(1, reads, "sixty asks, one read of the system clipboard")
        assertEquals(1, ClipVault.classifications - classified, "and one classification of this text")
        assertEquals(1L, TypingPerf.systemRequestCount() - system)
        // after the reuse time the clipboard is read again; the same text is not classified again
        clock += ClipVault.LIVE_MILLIS
        ClipVault.freshest(latinIME, dev.agentkeyboard.core.clip.ClipKind.EMAIL, 60_000L)
        assertEquals(2, reads)
        assertEquals(1, ClipVault.classifications - classified)
        // a new clip (copied text arrives through offer) is read at once and classified
        ClipVault.offer("other@example.com", false, clock, "DE", false)
        ClipVault.currentClip = { reads++; Triple("other@example.com", clock, false) }
        assertEquals("other@example.com", ClipVault.freshest(latinIME, dev.agentkeyboard.core.clip.ClipKind.EMAIL, 60_000L)?.text)
        assertEquals(3, reads)
        assertTrue(ClipVault.classifications - classified >= 2)
    }

    @Test fun aSecretClipIsStillNeverOffered() {
        ClipVault.clock = { 1_000_000L }
        ClipVault.currentClip = { Triple("AKIAIOSFODNN7EXAMPLE secret key", 999_000L, false) }
        repeat(3) { assertEquals(null, ClipVault.freshest(latinIME, dev.agentkeyboard.core.clip.ClipKind.TEXT, 60_000L)) }
        // marked by the app: never, however often it is asked
        ClipVault.currentClip = { Triple("max@example.com", 999_000L, true) }
        ClipVault.clear()
        assertEquals(null, ClipVault.freshest(latinIME, dev.agentkeyboard.core.clip.ClipKind.EMAIL, 60_000L))
    }

    // --- Smart Paste (P7) ---

    @Test fun theSameClipIsRecognisedOnceNotOnEveryNeutralStrip() {
        val defaultClock = DateCommand.clock
        DateCommand.clock = { 1_800_000_000_000L } // a minute boundary must not fall into the test
        try { recognisedOnce() } finally { DateCommand.clock = defaultClock }
    }

    private fun recognisedOnce() {
        val settings = Settings.getValues()
        val link = "https://www.example.com/watch?v=abc&utm_source=newsletter"
        val before = SmartPasteChips.recognitions
        repeat(20) { assertTrue(SmartPasteChips.actions(latinIME, link, 5_000L, false, settings).isNotEmpty()) }
        assertEquals(1, SmartPasteChips.recognitions - before, "twenty strips, one recognition")
        // another clip, another copy time, another language: recognised again
        SmartPasteChips.actions(latinIME, "$link&x=1", 5_000L, false, settings)
        assertEquals(2, SmartPasteChips.recognitions - before)
        SmartPasteChips.actions(latinIME, "$link&x=1", 6_000L, false, settings)
        assertEquals(3, SmartPasteChips.recognitions - before)
        // marked sensitive: nothing, remembered or not
        assertEquals(emptyList(), SmartPasteChips.actions(latinIME, link, 5_000L, true, settings))
        // a secret by content stays refused
        assertEquals(emptyList(), SmartPasteChips.actions(latinIME, "AKIAIOSFODNN7EXAMPLE", 7_000L, false, settings))
    }

    // --- rows and the update chip (P8) ---

    @Test fun aRowIsNotBuiltAgainForTheSameChipsButItsTapsBelongToTheNewOnes() {
        val parent = FrameLayout(latinIME)
        val built = KeyboardCommands.rowsBuilt
        var first = 0
        var second = 0
        val a = KeyboardCommands.rowFor(parent, listOf(KeyboardCommands.Chip("@math 1+1") { first++ }, KeyboardCommands.Chip("Rechner") { first++ }))
        val b = KeyboardCommands.rowFor(parent, listOf(KeyboardCommands.Chip("@math 1+1") { second++ }, KeyboardCommands.Chip("Rechner") { second++ }))
        assertSame(a, b)
        assertEquals(1, KeyboardCommands.rowsBuilt - built, "one row for two updates")
        (b.getChildAt(0) as LinearLayout).getChildAt(1).performClick()
        assertEquals(0, first, "a tap never runs what the old chips would have done")
        assertEquals(1, second)
        // other text, another kind of chip, another strip: a new row each
        val c = KeyboardCommands.rowFor(parent, listOf(KeyboardCommands.Chip("@math 1+2") { }, KeyboardCommands.Chip("Rechner") { }))
        assertNotSame(b, c)
        val d = KeyboardCommands.rowFor(parent, listOf(KeyboardCommands.Chip("@math 1+2") { }, KeyboardCommands.Chip("Rechner", kind = KeyboardCommands.Chip.Kind.MUTED) { }))
        assertNotSame(c, d)
        val e = KeyboardCommands.rowFor(FrameLayout(latinIME), listOf(KeyboardCommands.Chip("@math 1+2") { }, KeyboardCommands.Chip("Rechner", kind = KeyboardCommands.Chip.Kind.MUTED) { }))
        assertNotSame(d, e)
        assertEquals(4, KeyboardCommands.rowsBuilt - built)
    }

    @Test fun theUpdateChipRowIsBuiltOnceForTheSameBuild() {
        val defaultLocked = UpdateChip.locked
        val defaultInstalled = UpdateChip.installed
        try {
            UpdateChip.locked = { false }
            UpdateChip.installed = { 20L }
            fun asset(name: String, size: Long, number: Long) = ReleaseAsset(name, size, UpdateReleases.downloadUrl("build-$number", name))
            UpdateSettings(latinIME).remember(AvailableBuild(22, asset(UpdateReleases.apkName(22), 1000, 22),
                asset(UpdateReleases.checksumName(22), 100, 22), "- Neu"), 20L)
            val parent = FrameLayout(latinIME)
            val built = UpdateChip.rowsBuilt
            val first = UpdateChip.createView(latinIME, parent)
            repeat(10) { assertSame(first, UpdateChip.createView(latinIME, parent)) }
            assertEquals(1, UpdateChip.rowsBuilt - built)
            assertNotSame(first, UpdateChip.createView(latinIME, FrameLayout(latinIME)), "another strip, another row")
            // a newer build is another chip; a lock is never hidden by the reuse
            UpdateSettings(latinIME).remember(AvailableBuild(23, asset(UpdateReleases.apkName(23), 1000, 23),
                asset(UpdateReleases.checksumName(23), 100, 23), "- Neu"), 20L)
            assertNotSame(first, UpdateChip.createView(latinIME, parent))
            UpdateChip.locked = { true }
            assertEquals(null, UpdateChip.createView(latinIME, parent))
        } finally {
            UpdateChip.locked = defaultLocked
            UpdateChip.installed = defaultInstalled
            UpdateSettings(latinIME).apply { status = UpdateStatus.Unknown; checkedAt = 0; remember(null, 0) }
        }
    }

    // --- haptics (P13) ---

    private class CountingDevice(override val sdk: Int = 33) : HapticChain.Device {
        var abilityQuestions = 0
        var played = 0
        override val hasVibrator: Boolean get() { abilityQuestions++; return true }
        override val hasAmplitudeControl: Boolean get() { abilityQuestions++; return true }
        override fun supportsPrimitive(primitive: Int): Boolean { abilityQuestions++; return true }
        override fun play(plan: HapticChain.Plan) { played++ }
    }

    @Test fun theVibratorsAbilitiesAreAskedOncePerVibratorNotPerDetent() {
        latinIME.prefs().edit().putBoolean(Settings.PREF_VIBRATE_ON, true).commit()
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(email, false, latinIME.packageName))
        val device = CountingDevice()
        val decisions = HapticChain.decisions
        repeat(30) { HapticChain.play(latinIME, Settings.getValues(), HapticChain.Feel.DETENT, device) }
        assertEquals(30, device.played, "every detent still plays")
        val asked = device.abilityQuestions
        assertTrue(asked in 1..6, "the abilities were asked $asked times for 30 detents")
        repeat(10) { HapticChain.play(latinIME, Settings.getValues(), HapticChain.Feel.DETENT, device) }
        assertEquals(asked, device.abilityQuestions, "no more questions for the same vibrator")
        HapticChain.play(latinIME, Settings.getValues(), HapticChain.Feel.STRETCH, device)
        assertEquals(2, HapticChain.decisions - decisions, "one plan per feel")
        // another vibrator decides again
        val other = CountingDevice(sdk = 26)
        HapticChain.play(latinIME, Settings.getValues(), HapticChain.Feel.DETENT, other)
        assertEquals(1, other.played)
        assertTrue(other.abilityQuestions > 0)
    }

    // --- Stage 64d (P6): "Meine Daten" are read in the background and come to the empty strip of the field ---

    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun myDataReadInTheBackgroundComeToTheEmptyStripOfTheField() {
        val rig = helium314.keyboard.latin.TypingRig(latinIME)
        rig.setUp()
        val key = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val store = MyDataStore(latinIME, helium314.keyboard.agent.security.AesGcmSecretCipher { key }) { true }
        val defaultStore = MyDataCache.store
        val defaultExecutor = MyDataCache.executor
        val defaultToMain = MyDataCache.toMain
        val background = ArrayDeque<Runnable>()
        val main = ArrayDeque<Runnable>()
        try {
            MyDataCache.runInlineForTest()
            MyDataCache.store = { store }
            store.save(MyData(emails = listOf("max@example.com")))
            MyDataCache.executor = java.util.concurrent.Executor { background.addLast(it) }
            MyDataCache.toMain = { main.addLast(it) }
            fun chips() = (KeyboardCommands.createChipsView(latinIME, FrameLayout(latinIME)) as android.view.ViewGroup?)
                ?.let { row -> (row.getChildAt(0) as android.view.ViewGroup).let { r -> (0 until r.childCount).map { (r.getChildAt(it) as android.widget.TextView).text.toString() } } }
                .orEmpty()
            rig.startField("", inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
            // the field asked for own data: the read waits for the background thread, the strip shows no entry yet
            assertEquals(1, background.size, "one read started, not on the main thread")
            assertEquals(1, MyDataCache.reads)
            assertFalse(chips().contains("✉️ max@example.com"))
            assertEquals(1, MyDataCache.reads, "asked again while it runs: no second read")
            val t = rig.record {
                while (background.isNotEmpty()) background.removeFirst().run()
                while (main.isNotEmpty()) main.removeFirst().run()
                rig.idle()
            }
            assertEquals(1, t.stripNeutral, "the empty strip of the field is made again once\n${t.names()}")
            assertEquals(listOf("✉️ max@example.com"), chips())
            assertEquals(1, MyDataCache.reads)
            // hidden while a read runs (the next field): the answer is thrown away and nothing is shown
            MyDataCache.drop()
            assertTrue(chips().isEmpty())
            assertEquals(1, background.size)
            latinIME.onFinishInputView(true)
            val hidden = rig.record {
                while (background.isNotEmpty()) background.removeFirst().run()
                while (main.isNotEmpty()) main.removeFirst().run()
                rig.idle()
            }
            assertEquals(0, hidden.stripNeutral, hidden.names())
        } finally {
            runCatching { store.delete() }
            MyDataCache.store = defaultStore
            MyDataCache.executor = defaultExecutor
            MyDataCache.toMain = defaultToMain
            MyDataCache.drop()
        }
    }

    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun aCueTypedBeforeMyDataArrivedGetsItsChipWhenTheyArriveAndEmptyDataChangeNothing() {
        val rig = helium314.keyboard.latin.TypingRig(latinIME)
        rig.setUp()
        val key = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val store = MyDataStore(latinIME, helium314.keyboard.agent.security.AesGcmSecretCipher { key }) { true }
        val defaultStore = MyDataCache.store
        val defaultExecutor = MyDataCache.executor
        val defaultToMain = MyDataCache.toMain
        val background = ArrayDeque<Runnable>()
        val main = ArrayDeque<Runnable>()
        fun arrive() = rig.record {
            while (background.isNotEmpty()) background.removeFirst().run()
            while (main.isNotEmpty()) main.removeFirst().run()
            rig.idle()
        }
        try {
            MyDataCache.store = { store }
            store.save(MyData(phones = listOf("+49 151 12345678")))
            MyDataCache.drop()
            MyDataCache.executor = java.util.concurrent.Executor { background.addLast(it) }
            MyDataCache.toMain = { main.addLast(it) }
            // the cue asked while the data were still being read
            rig.startField("meine Nummer ist ")
            assertEquals(1, background.size, "the cue started the read")
            val t = arrive()
            assertTrue(t.stripNeutral + t.stripWords >= 1, "the strip of the cue is built again once the data are there\n${t.names()}")
            assertTrue(t.chipEvaluations >= 1, t.names())
            // no data stored: kept as empty, nothing is built again
            store.delete()
            rig.startField("meine Nummer ist ")
            assertEquals(1, background.size)
            val empty = arrive()
            assertEquals(0, empty.stripNeutral + empty.stripWords, empty.names())
            kotlin.test.assertNull(MyDataCache.get(latinIME, false)?.takeIf { !it.isEmpty })
            assertTrue(background.isEmpty(), "empty data are kept: not read again")
        } finally {
            runCatching { store.delete() }
            MyDataCache.store = defaultStore
            MyDataCache.executor = defaultExecutor
            MyDataCache.toMain = defaultToMain
            MyDataCache.drop()
        }
    }

    // --- Stage 64c: command recognition once per strip, transition-only forget, neutral pass, error nets (P3, P4, P9, S9, K4) ---

    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun commandDetectionReadsAndParsesOnceWhileCursorAndCachedTextAreUnchanged() {
        val rig = helium314.keyboard.latin.TypingRig(latinIME)
        rig.setUp()
        rig.startField("@math 2+3")
        val parent = FrameLayout(latinIME)
        KeyboardCommands.invalidateReadCache()
        val readsBefore = KeyboardCommands.readsFromIme
        val parsesBefore = KeyboardCommands.parses
        repeat(5) {
            val view = KeyboardCommands.updateForStrip(latinIME, parent)
            assertTrue(view != null, "math chips built")
        }
        assertEquals(1, KeyboardCommands.readsFromIme - readsBefore, "five calls at unchanged cursor+cache: one read")
        assertEquals(1, KeyboardCommands.parses - parsesBefore, "five calls at unchanged cursor+cache: one parse")
        // cache invalidation triggers a fresh read & parse
        KeyboardCommands.invalidateReadCache()
        KeyboardCommands.updateForStrip(latinIME, parent)
        assertEquals(2, KeyboardCommands.readsFromIme - readsBefore)
        assertEquals(2, KeyboardCommands.parses - parsesBefore)
        // typing updates cached text & cursor and triggers a fresh read & parse; repeat strip calls hit the cache
        rig.type("4")
        val readsAfterType = KeyboardCommands.readsFromIme
        val parsesAfterType = KeyboardCommands.parses
        assertTrue(readsAfterType - readsBefore >= 3, "typing updated text and read again")
        assertTrue(parsesAfterType - parsesBefore >= 3, "typing updated text and parsed again")
        KeyboardCommands.updateForStrip(latinIME, parent)
        KeyboardCommands.updateForStrip(latinIME, parent)
        assertEquals(0, KeyboardCommands.readsFromIme - readsAfterType, "repeated strip calls after typing reuse cache")
        assertEquals(0, KeyboardCommands.parses - parsesAfterType)
    }

    // review of 64c (M1): through the keyboard's real path (keys -> strip update -> updateForStrip), not the test entry updateGuard
    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun commandsForgetOnlyWhenLeavingACommandNotOnNormalKeystrokes() {
        var resets = 0
        val spy = object : KeyboardCommands.Command {
            override val name = "spy"
            override val protectsArgument = true // so that the guard shows the command was recognized with an argument
            override fun description(context: Context) = "spy"
            override fun chips(host: KeyboardCommands.Host, call: dev.agentkeyboard.core.CommandCall) = emptyList<KeyboardCommands.Chip>()
            override fun reset() { resets++ }
        }
        val prev = KeyboardCommands.registry
        try {
            KeyboardCommands.registry = listOf(spy)
            val rig = helium314.keyboard.latin.TypingRig(latinIME)
            rig.setUp()
            rig.startField("")
            assertTrue(KeyboardCommands.isCommandWord("@spy"), "precondition: the spy command is active")
            resets = 0
            // ordinary typing: no reset on any key
            rig.type("hallo welt ")
            assertEquals(0, resets, "normal typing skips forget()")
            // typing the command: still no reset
            rig.type("@spy 1")
            assertTrue(KeyboardCommands.suppressesCorrection(), "precondition: the command was recognized on the strip path")
            assertEquals(0, resets)
            // deleting it back to plain text: exactly one forget on the way out
            repeat(6) { rig.backspace() }
            assertEquals("hallo welt ", rig.text)
            assertEquals(1, resets, "leaving the command forgets once")
            // further ordinary typing stays silent
            rig.type("weiter")
            assertEquals(1, resets, "stays silent after leaving")
        } finally {
            KeyboardCommands.registry = prev
            KeyboardCommands.load(latinIME)
        }
    }

    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun neutralStripEvaluatesEachChipSourceOnceAndStillChecksScreenshot() {
        val rig = helium314.keyboard.latin.TypingRig(latinIME)
        rig.setUp()
        KeyboardCommands.invalidateReadCache()
        val readsBefore = KeyboardCommands.readsFromIme
        val parsesBefore = KeyboardCommands.parses
        latinIME.setNeutralSuggestionStrip()
        // review of 64c (N4): the command sources (command, format, field, memory, mix) share one read and one parse per pass
        assertEquals(1, KeyboardCommands.readsFromIme - readsBefore, "one read for the neutral pass")
        assertTrue(KeyboardCommands.parses - parsesBefore <= 1, "at most one parse for the neutral pass")
        KeyboardCommands.invalidateReadCache()
        val timeline = rig.record {
            latinIME.setNeutralSuggestionStrip()
            rig.idle()
        }
        assertEquals(1, timeline.count("CHIPS_COMMAND"), timeline.names())
        assertEquals(1, timeline.count("CHIPS_SYMBOL"), timeline.names())
        assertEquals(1, timeline.count("CHIPS_SELECTION"), timeline.names())
        assertEquals(1, timeline.count("CHIPS_CLIPBOARD"), timeline.names())
        assertEquals(1, timeline.count("CHIPS_UPDATE"), timeline.names())
        assertEquals(1, timeline.count("CHIPS_SCREENSHOT"), timeline.names())
    }

    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun throwingCommandIsCaughtRecordedWithoutSecretAndDoesNotBlockOtherCommands() {
        val secret = "GEHEIMER-INHALT-64C"
        val broken = object : KeyboardCommands.Command {
            override val name = "broken"
            override fun description(context: Context) = "broken"
            override fun load(context: Context) = throw IllegalStateException(secret)
            override fun claims(word: String): Boolean = throw IllegalArgumentException(secret)
            override fun protects(context: Context, call: dev.agentkeyboard.core.CommandCall): Boolean = throw IllegalStateException(secret)
            override fun templates(host: KeyboardCommands.Host): List<KeyboardCommands.Template> = throw IllegalStateException(secret)
            override fun chips(host: KeyboardCommands.Host, call: dev.agentkeyboard.core.CommandCall): List<KeyboardCommands.Chip> =
                throw IllegalStateException(secret)
            override fun onEnter(host: KeyboardCommands.Host, call: dev.agentkeyboard.core.CommandCall): Boolean =
                throw IllegalStateException(secret)
            override fun reset() = throw IllegalStateException(secret)
        }
        val prev = KeyboardCommands.registry
        TypingPerf.resetFailures()
        try {
            val rig = helium314.keyboard.latin.TypingRig(latinIME)
            rig.setUp()
            KeyboardCommands.registry = listOf(broken, MathCommand)
            KeyboardCommands.load(latinIME)
            fun count() = TypingPerf.failures().firstOrNull { it.name == "broken" }?.count ?: 0
            assertTrue(count() >= 1, "load() failure counted at field start")
            // @broken argument: updateForStrip & onEnter survive without crashing; protection stays on
            rig.startField("@broken test")
            KeyboardCommands.invalidateReadCache()
            var before = count()
            assertEquals(null, KeyboardCommands.updateForStrip(latinIME, FrameLayout(latinIME)))
            assertTrue(count() > before, "chips() failure counted")
            assertTrue(KeyboardCommands.suppressesCorrection(), "failing protects() fails safe to protected")
            before = count()
            assertFalse(KeyboardCommands.onEnter(latinIME))
            assertTrue(count() > before, "onEnter() failure counted")
            // empty argument: the templates are asked as well
            rig.startField("@broken ")
            KeyboardCommands.invalidateReadCache()
            before = count()
            assertEquals(null, KeyboardCommands.updateForStrip(latinIME, FrameLayout(latinIME)))
            assertTrue(count() >= before + 2, "chips() and templates() failures counted: ${TypingPerf.failures()}")
            // @math still works despite broken sibling command
            rig.startField("@math 2+3")
            KeyboardCommands.invalidateReadCache()
            val mathView = KeyboardCommands.updateForStrip(latinIME, FrameLayout(latinIME))
            assertTrue(mathView != null, "other commands stay functional")
            // failing chip tap is also caught cleanly under the command source name
            val boomChip = KeyboardCommands.Chip("Boom") { throw ArithmeticException(secret) }.also { it.source = "broken" }
            val stripRow = KeyboardCommands.rowFor(FrameLayout(latinIME), listOf(boomChip))
            before = count()
            (stripRow.getChildAt(0) as LinearLayout).getChildAt(0).performClick()
            assertEquals(before + 1, count(), "the failing tap is counted once")

            assertTrue(TypingPerf.failures().all { it.errorClass != secret && secret !in it.name }, "no message in the counters")
            val diagnose = Diagnose.text(latinIME, listOf(Diagnose.typing(latinIME, TypingPerf.snapshot(), 0L)))
            assertFalse(secret in diagnose, "exception message must never appear in diagnose output")
            assertTrue("broken" in diagnose, diagnose)
        } finally {
            KeyboardCommands.registry = prev
            KeyboardCommands.load(latinIME)
            TypingPerf.resetFailures()
        }
    }

    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun readCacheSkipsPartialCacheAndNullBeforeCursorReads() {
        val rig = helium314.keyboard.latin.TypingRig(latinIME)
        rig.setUp()
        val parent = FrameLayout(latinIME)
        val logicField = LatinIME::class.java.getDeclaredField("mInputLogic").apply { isAccessible = true }
        val logic = logicField.get(latinIME)!!
        val connField = logic.javaClass.getDeclaredField("mConnection").apply { isAccessible = true }
        val rich = connField.get(logic)!!
        val committedField = rich.javaClass.getDeclaredField("mCommittedTextBeforeComposingText").apply { isAccessible = true }

        // Partial cache: cursor at 610 while RichInputConnection only caches trailing "+3"
        rig.startField("a".repeat(600) + " @math 2+3")
        val sb = committedField.get(rich) as StringBuilder
        sb.setLength(0)
        sb.append("+3")
        val cursor = latinIME.agentCommandCursor
        val cached = latinIME.agentCachedTextBeforeCursor
        assertTrue(cached == "+3" && cached.length < KeyboardCommands.readLength(cursor) && cached.length < cursor,
            "precondition: cached='$cached' shorter than reqLen and cursor=$cursor")
        KeyboardCommands.invalidateReadCache()
        val readsStart = KeyboardCommands.readsFromIme
        assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null)
        assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null)
        assertEquals(2, KeyboardCommands.readsFromIme - readsStart, "partial cache must never satisfy ReadCache")

        // App-side change at same cursor (610) and same partial tail ("+3") must still be read fresh
        helium314.keyboard.ShadowInputMethodService.text = "b".repeat(600) + " @math 9+3"
        assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null)
        assertEquals(3, KeyboardCommands.readsFromIme - readsStart, "partial cache miss reads updated editor text")

        // Null read: transient null from InputConnection.getTextBeforeCursor must never be cached.
        // The RichInputConnection cache is kept partial so the read really reaches the editor (the shadow answers null).
        // RichInputConnection takes its InputConnection from getCurrentInputConnection() on every read, so the
        // editor's answer is switched in the shadow, not by replacing the connection's field.
        val nullField = "a".repeat(600) + " @math 2+3"
        rig.startField(nullField)
        (committedField.get(rich) as StringBuilder).apply { setLength(0); append("+3") }
        KeyboardCommands.invalidateReadCache()
        val appReadsBefore = TypingPerf.appRequestCount()
        val beforeNull = KeyboardCommands.readsFromIme
        try {
            helium314.keyboard.ShadowInputMethodService.nullTextBeforeCursor = true
            assertEquals(null, KeyboardCommands.updateForStrip(latinIME, parent))
            assertEquals(beforeNull + 1, KeyboardCommands.readsFromIme)
            assertTrue(TypingPerf.appRequestCount() > appReadsBefore, "precondition: the read reached the editor")
        } finally {
            helium314.keyboard.ShadowInputMethodService.nullTextBeforeCursor = false
        }
        // Editor answers again and the cache is complete: a fresh read, nothing of the null answer is reused. (With a complete
        // RichInputConnection cache the read never reaches the editor, so a null answer can only come with a partial cache,
        // which ReadCache never stores; the `before != null` condition in readAndParse is a second guard, not tested on its own.)
        (committedField.get(rich) as StringBuilder).apply { setLength(0); append(nullField) }
        assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null)
        assertEquals(beforeNull + 2, KeyboardCommands.readsFromIme)
        // Now the complete non-null read IS cached cleanly
        assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null)
        assertEquals(beforeNull + 2, KeyboardCommands.readsFromIme)
    }

    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun blockedIncognitoAndLockedFieldsSkipCommandParsingAndOverflowChip() {
        val rig = helium314.keyboard.latin.TypingRig(latinIME)
        rig.setUp()
        // TypingRig.setUp() calls LockState.resetForTest(); rewire the test seam here
        LockState.clock = { t }
        LockState.normal.read = { raw }
        val parent = FrameLayout(latinIME)
        fun startOverflowingAi() {
            rig.startField("@ki a")
            assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null)
            latinIME.onTextInput("w".repeat(dev.agentkeyboard.core.CommandSyntax.MAX_AI_ARGUMENT + 20))
            rig.idle()
            assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null)
            assertTrue(KeyboardCommands.overflowHint, "precondition: overflowing active in normal text field")
        }

        // Password field: commands and overflowing chip stay off, zero command reads/parses
        startOverflowingAi()
        rig.startField("@math 2+3", inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        KeyboardCommands.invalidateReadCache()
        val pwReads = KeyboardCommands.readsFromIme
        val pwParses = KeyboardCommands.parses
        assertEquals(null, KeyboardCommands.updateForStrip(latinIME, parent))
        assertEquals(pwReads, KeyboardCommands.readsFromIme, "password field skips command read")
        assertEquals(pwParses, KeyboardCommands.parses, "password field skips command parse")
        assertFalse(KeyboardCommands.overflowHint)
        assertFalse(KeyboardCommands.suppressesCorrection())

        // Incognito mode: commands and command reads stay off
        latinIME.prefs().edit().putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true).commit()
        rig.startField("@math 2+3")
        KeyboardCommands.invalidateReadCache()
        val incReads = KeyboardCommands.readsFromIme
        val incParses = KeyboardCommands.parses
        assertEquals(null, KeyboardCommands.updateForStrip(latinIME, parent))
        assertEquals(incReads, KeyboardCommands.readsFromIme, "incognito field skips command read")
        assertEquals(incParses, KeyboardCommands.parses, "incognito field skips command parse")
        assertFalse(KeyboardCommands.suppressesCorrection())

        // Mid-field lock while an AI command is overflowing must drop overflowing and hide ai_limit
        latinIME.prefs().edit().putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false).commit()
        startOverflowingAi()
        raw = true
        t += LockState.UNLOCKED_MILLIS
        val lockReads = KeyboardCommands.readsFromIme
        val lockParses = KeyboardCommands.parses
        assertEquals(null, KeyboardCommands.updateForStrip(latinIME, parent))
        assertEquals(lockReads, KeyboardCommands.readsFromIme, "locked state skips command read")
        assertEquals(lockParses, KeyboardCommands.parses, "locked state skips command parse")
        assertFalse(KeyboardCommands.overflowHint, "ai_limit chip must be suppressed when locked")
        assertFalse(KeyboardCommands.suppressesCorrection())
    }

    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun phoneAndNumberFieldsStillShowFieldSuggestionsAndFormatGuardViaUpdateForStrip() {
        val rig = helium314.keyboard.latin.TypingRig(latinIME)
        rig.setUp()
        FieldSuggestionChips.myData = { _, _ -> MyData(phones = listOf("+49 151 12345678")) }
        val parent = FrameLayout(latinIME)

        // Phone field: KeyboardCommands.isBlocked is true, but FieldSuggestionChips still runs in STRIP_CHIPS
        rig.startField("", inputType = InputType.TYPE_CLASS_PHONE)
        val parsesPhone = KeyboardCommands.parses
        val phoneChips = KeyboardCommands.updateForStrip(latinIME, parent)
        assertTrue(phoneChips != null, "phone field keeps MyData field suggestion chip")
        assertEquals(parsesPhone, KeyboardCommands.parses, "phone field still skips command parsing")

        // Decimal number field: FormatGuardChips still runs in STRIP_CHIPS
        rig.startField("12,34", inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        val parsesNumber = KeyboardCommands.parses
        val numberChips = KeyboardCommands.updateForStrip(latinIME, parent)
        assertTrue(numberChips != null, "decimal number field keeps FormatGuard chip")
        assertEquals(parsesNumber, KeyboardCommands.parses, "number field still skips command parsing")
    }

    // review of 64c (N1, N4): what else a parse depends on is part of the cache key, not only cursor and text
    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun readCacheMissesWhenReadingsOrEnabledCommandsChangeAtTheSameText() {
        val rig = helium314.keyboard.latin.TypingRig(latinIME)
        rig.setUp()
        rig.startField("@math 2+3")
        val parent = FrameLayout(latinIME)
        KeyboardCommands.invalidateReadCache()
        val start = KeyboardCommands.readsFromIme
        assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null)
        assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null)
        assertEquals(1, KeyboardCommands.readsFromIme - start, "precondition: the second update is served from the cache")
        // something a chain parse reads changed (a group, a snippet, a command ran): read and parse again
        helium314.keyboard.agent.commands.CommandSystem.dropReadings()
        assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null)
        assertEquals(2, KeyboardCommands.readsFromIme - start, "dropped readings are not served from the cache")
        // the command is switched off on the settings page (load runs): same cursor and text, no chips any more
        try {
            KeyboardCommands.setCommandEnabled(latinIME, "math", false)
            assertEquals(null, KeyboardCommands.updateForStrip(latinIME, parent))
            assertFalse(KeyboardCommands.suppressesCorrection())
        } finally {
            KeyboardCommands.setCommandEnabled(latinIME, "math", true)
        }
        assertTrue(KeyboardCommands.updateForStrip(latinIME, parent) != null, "switched on again: chips again")
    }

    // review of 64c (N3): a command that breaks while the commands load (here: its second names) never breaks the field start
    @Test fun aBrokenCommandPropertyLeavesTheFieldWithoutCommandsInsteadOfFailingItsStart() {
        val broken = object : KeyboardCommands.Command {
            override val name = "broken"
            override fun description(context: Context) = "broken"
            override val aliases: List<String> get() = throw IllegalStateException("aliases")
            override fun chips(host: KeyboardCommands.Host, call: dev.agentkeyboard.core.CommandCall) = emptyList<KeyboardCommands.Chip>()
        }
        val prev = KeyboardCommands.registry
        TypingPerf.resetFailures()
        try {
            KeyboardCommands.registry = listOf(broken, MathCommand)
            KeyboardCommands.load(latinIME) // must not throw
            assertFalse(KeyboardCommands.isCommandWord("@math"), "no commands in this field")
            assertFalse(KeyboardCommands.suppressesCorrection())
            assertTrue(TypingPerf.failures().any { it.name == "load" && it.errorClass == "IllegalStateException" }, "${TypingPerf.failures()}")
        } finally {
            KeyboardCommands.registry = prev
            KeyboardCommands.load(latinIME)
            TypingPerf.resetFailures()
        }
    }

    // review of 64c (N4): the nets catch failures of a command, never errors of the virtual machine
    @Config(shadows = [ShadowInputMethodManager2::class, helium314.keyboard.ShadowInputMethodService::class,
        ShadowProximityInfo::class, helium314.keyboard.ShadowBinaryDictionaryUtils::class, helium314.keyboard.ShadowLocaleManagerCompat::class], qualifiers = "de")
    @Test fun anErrorOfTheVirtualMachineIsNotSwallowedByTheCommandNets() {
        val broken = object : KeyboardCommands.Command {
            override val name = "broken"
            override fun description(context: Context) = "broken"
            override fun chips(host: KeyboardCommands.Host, call: dev.agentkeyboard.core.CommandCall): List<KeyboardCommands.Chip> =
                throw StackOverflowError()
        }
        val prev = KeyboardCommands.registry
        TypingPerf.resetFailures()
        try {
            val rig = helium314.keyboard.latin.TypingRig(latinIME)
            rig.setUp()
            // the field starts first: the keyboard's own strip update would hit the error before the assertion
            rig.startField("@broken test")
            KeyboardCommands.registry = listOf(broken)
            KeyboardCommands.load(latinIME)
            KeyboardCommands.invalidateReadCache()
            kotlin.test.assertFailsWith<StackOverflowError> { KeyboardCommands.updateForStrip(latinIME, FrameLayout(latinIME)) }
            assertTrue(TypingPerf.failures().none { it.name == "broken" }, "not counted as a command failure")
        } finally {
            KeyboardCommands.registry = prev
            KeyboardCommands.load(latinIME)
            TypingPerf.resetFailures()
        }
    }
}
