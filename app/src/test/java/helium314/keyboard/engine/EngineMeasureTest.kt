// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import dev.agentkeyboard.core.spelling.SpellingVerdict
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.agent.SpellingGuard
import helium314.keyboard.latin.LatinIME
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Stage 113, the owner's hard limit: no correctly spelled word of the list is replaced by the autocorrection, and no kind of typo is
 * corrected less often than before. The real engine, the shipped dictionaries and the owner's settings answer for all 18 000 lines of
 * `resources/engine/correction_list.tsv`, in three classes that can run side by side.
 *
 * Also a tool: `-PengineMeasure=<file>` measures another list and writes `<file>.out0` … (each line of the list, then the automatic
 * correction or nothing, then the suggestions the bar has room for); with `-PengineGuard=off` as before stage 113.
 */
@RunWith(RealEngineRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class], qualifiers = "w400dp-h890dp-xxhdpi")
abstract class EngineMeasure(private val part: Int, private val least: Counts) {
    /** Typos with the right correction, with a wrong one, and with the right word in the bar. */
    class Counts(val right: Int, val wrong: Int, val offered: Int)

    init { RealEngine.load() }
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    @Before fun setUp() { if (System.getProperty("secondhand.engineGuard") == "off") SpellingGuard.languages = emptySet() }
    @After fun tearDown() { SpellingGuard.languages = SpellingGuard.LANGUAGES; ShadowInputMethodService.reset() }

    /** [meant] with a capital where that is a word too: the list is made from lower-case word frequencies ("schritte", "martin"). */
    private fun withCapital(meant: String, layout: String): String? = meant.replaceFirstChar { it.uppercaseChar() }.takeIf {
        meant[0].isLowerCase() && SpellingGuard.of(latinIME, layout.substringBefore('-'))?.check(it) == SpellingVerdict.CORRECT
    }

    @Test fun `correct words stay and typos are corrected`() {
        val own = System.getProperty("secondhand.engineMeasure")?.let(::File)
        val list = own?.readLines() ?: javaClass.getResource("/engine/correction_list.tsv")!!.readText().lines()
        val answers = own?.let { File(it.path + ".out$part").bufferedWriter() }
        val engine = EngineRig(latinIME)
        engine.setUp("de")
        var layout = "de"
        val replaced = ArrayList<String>()
        val cut = ArrayList<String>()
        var right = 0; var wrong = 0; var offered = 0
        for (line in list.filter { it.isNotEmpty() && !it.startsWith("#") }.filterIndexed { i, _ -> i % PARTS == part }) {
            val (category, wanted, before, typed, meant) = line.split('\t')
            if (wanted != layout) { layout = wanted; engine.use(layout) }
            val words = engine.suggest(typed, before.split(' ').filter { it.isNotEmpty() })
            val correction = EngineRig.correction(words)?.takeIf { it != typed }
            val visible = EngineRig.visible(words)
            answers?.append(line)?.append('\t')?.append(EngineRig.correction(words).orEmpty())?.append('\t')?.append(visible.joinToString("|"))?.append('\n')
            when {
                category.startsWith("mehrdeutig") -> {}
                typed == meant -> {
                    if (correction != null) replaced += "$category: $before $typed -> $correction"
                    if (visible.any { ' ' in it }) cut += "$typed: $visible"
                }
                else -> {
                    val noun = withCapital(meant, layout)
                    if (correction == meant || correction != null && correction == noun) right++ else if (correction != null) wrong++
                    if (meant in visible || noun != null && noun in visible) offered++
                }
            }
        }
        answers?.close()
        println("part $part: right $right, wrong $wrong, offered $offered, cut ${cut.size}")
        if (own != null) return
        assertEquals(emptyList(), replaced, "correct words that were replaced")
        assertTrue(cut.size <= MAX_CUT, "correct words with a suggestion that cuts them: $cut")
        assertTrue(right >= least.right && wrong <= least.wrong && offered >= least.offered, "typos: right $right, wrong $wrong, offered $offered")
    }
}

private const val PARTS = 3
/** Of 14 000: rare compounds of a foreign word ("Opinionleader"). */
private const val MAX_CUT = 3
class EngineMeasure0Test : EngineMeasure(0, Counts(right = 1097, wrong = 73, offered = 1251))
class EngineMeasure1Test : EngineMeasure(1, Counts(right = 1140, wrong = 55, offered = 1250))
class EngineMeasure2Test : EngineMeasure(2, Counts(right = 1099, wrong = 76, offered = 1234))
