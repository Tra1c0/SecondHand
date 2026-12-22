// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import org.junit.After
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import java.io.File

/**
 * A tool, not a check: plays a script against the real engine and writes what the bar shows (`-PengineProbe=<file>`, answer in `<file>.out`).
 * One command per line: `use de`, `field <text>`, `type <text>` (state after every key), `play <text>` (only the end), `delete <n>`,
 * `raw <word>` (what the engine answers, before the rules), `cursor <position>`, `wait <millis>`, `show`, `finish` (the app ends the composition), `restart` (the app starts the same field again),
 * `pref <key> true|false` (a switch of the settings).
 */
@RunWith(RealEngineRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class], qualifiers = "w400dp-h890dp-xxhdpi")
class EngineProbeTest {
    init { RealEngine.load() } // before the keyboard starts: it reads dictionary headers at once
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    @After fun tearDown() = ShadowInputMethodService.reset()

    @Test fun probe() {
        val script = System.getProperty("secondhand.engineProbe")?.let(::File)
        Assume.assumeTrue("no script", script?.isFile == true)
        val engine = EngineRig(latinIME)
        val out = StringBuilder()
        engine.setUp("de")
        for (line in script!!.readLines().filter { it.isNotBlank() && !it.startsWith("#") }) {
            val command = line.substringBefore(' ')
            val argument = line.substringAfter(' ', "").replace("\\s", " ")
            out.append("> ").append(line).append('\n')
            try { when (command) {
                "use" -> engine.use(argument)
                "pref" -> engine.preference(argument.substringBefore(' '), argument.endsWith("true"))
                "field" -> engine.field(argument)
                "type" -> for (c in argument) { engine.tap(c); out.append("  ").append(engine.state()).append('\n') }
                "play" -> { for (c in argument) engine.tap(c); out.append("  ").append(engine.state()).append('\n') }
                "delete" -> repeat(argument.toInt()) { engine.tapCode(KeyCode.DELETE); out.append("  ").append(engine.state()).append('\n') }
                "cursor" -> { engine.moveCursor(argument.toInt()); out.append("  ").append(engine.state()).append('\n') }
                "wait" -> { engine.rig.idle(argument.toLong()); out.append("  ").append(engine.state()).append('\n') }
                "finish" -> { engine.appFinishesComposing(); out.append("  ").append(engine.state()).append('\n') }
                "restart" -> { engine.restartSameField(); out.append("  ").append(engine.state()).append('\n') }
                "raw" -> out.append(engine.raw(argument))
                "show" -> out.append("  ").append(engine.state()).append('\n')
                else -> out.append("  unknown command\n")
            } } catch (t: Throwable) { out.append("  FAILED ").append(t.stackTraceToString().take(1500)).append('\n') }
        }
        File(script.path + ".out").writeText(out.toString())
    }
}
