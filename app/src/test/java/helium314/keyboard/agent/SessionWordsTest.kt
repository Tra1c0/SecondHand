// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import org.junit.Test
import kotlin.test.assertEquals

class SessionWordsTest {
    private val words = SessionWords()
    private fun write(vararg text: String) = text.forEach { words.typed(it, resumed = false, secret = false) }
    /** What is kept of [text] when the owner taps into [before] and makes it [after]. */
    private fun mend(before: String, after: String): String {
        words.takenUp(before)
        words.typed(after, resumed = true, secret = false)
        return words.only(after)
    }

    @Test fun keepsOnlyWhatWasWritten() {
        write("Heute", "Sparring")
        assertEquals("heute   sparring", words.only("heute geheim sparring"))
        words.typed("verraten", resumed = false, secret = true)
        assertEquals(" ", words.only("verraten"))
        words.clear()
        assertEquals(" ", words.only("heute"))
    }

    @Test fun aForeignWordStaysForeign() {
        write("hallo")
        assertEquals(" ", mend("geheim", "geheimnis"))
        assertEquals(" ", mend("geheimnis", "geheim"))
        write("kaktus")
        assertEquals("kaktus", words.only("kaktus"))
    }

    @Test fun aMendedWordStaysTheOwners() {
        write("sparing")
        assertEquals("sparring", mend("sparring", "sparring")) // a letter more, put in while nothing was composed
        write("sparrring")
        assertEquals("sparring", mend("sparring", "sparring"))
        write("Kaktus")
        assertEquals("kakteen", mend("kakt", "kakteen")) // the rest of a shortened word
        write("Haus", "Tür")
        assertEquals("Haustür", words.only("Haustür"))
        assertEquals(" ", words.only("Haustier"))
    }

    @Test fun codesGoAndEmojisBehindThemStay() {
        assertEquals("um  😂😂", EmojiMemory.withoutCodes("um 18:30😂😂"))
        assertEquals("mein  ", EmojiMemory.withoutCodes("mein kaktus!77geheim"))
        assertEquals(" ", EmojiMemory.withoutCodes("anna.87@web.de"))
    }
}
