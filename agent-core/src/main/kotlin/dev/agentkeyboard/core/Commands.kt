// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core

/**
 * Commands typed into the field, like `@math` or `@contact Anna`. This file only recognizes them
 * in the text before the cursor; nothing here edits text or runs anything.
 *
 * Rules: the prefix starts the text or follows whitespace or an opening bracket, so that mail
 * addresses (`a@b.de`) never count. The name consists of ASCII letters and is compared without
 * case. A known name may be followed by one space and an argument on the same line.
 *
 * Stage 24g, both opt-in: with `fuzzyNames` an unknown name that is a typo of a known one
 * ([closeNames], `@mtah`) offers that name to complete, never runs it. With `claim` a command may
 * take an unknown word as its own (`@sp` for the language command); such a word may contain any
 * letters (`@español`) and takes no argument. Order: exact name, started name, name with a typo,
 * claim. A typo or a claim inside the argument of an earlier command typed by its exact name on
 * the same line never takes over from it (`@ki frag @matt`).
 *
 * Stage 52, both opt-in: [aliases] are second names of a command (`@sprache` for `@lang`, also with
 * umlauts: `@wächter`); an alias counts like the name, takes an argument and is compared after
 * [LanguageNames.normalize] (`waechter` and `wachter` alike), never started (`@sp` stays Spanish).
 * With [help] the prefix followed by `?` (`@?`) lists [help] as [CommandNames] with the name "?".
 */
object CommandSyntax {
    /**
     * Prefixes that are no word separators in the keyboard: the command stays one word while it is
     * typed, so the autocorrection sees and protects it. `/`, `!` or `#`-like separators would not work.
     */
    val ALLOWED_PREFIXES: List<Char> = listOf('@', '#', '$', '%', '~', '§')
    const val DEFAULT_PREFIX: Char = '@'
    const val MAX_NAME = 16
    const val MAX_ARGUMENT = 200
    /** The argument limit of the few commands that name themselves in `longArguments` (`@translate`). */
    const val MAX_LONG_ARGUMENT = 500
    /** Stage 59: the argument limit of the commands that name themselves in `aiArguments` (`@ki`, `@translate`). */
    const val MAX_AI_ARGUMENT = 2000
    /**
     * Characters the caller reads before the cursor on the normal typing path; one more tells whether
     * the field starts there. Deliberately not grown by stage 59: a larger constant would make the
     * cache of the input connection miss on every keystroke in long texts.
     */
    const val LOOKBACK = 1 + MAX_NAME + 1 + MAX_LONG_ARGUMENT
    /** Stage 59: the window while an `aiArguments` command is being typed, name and argument up to [MAX_AI_ARGUMENT]. */
    const val LONG_LOOKBACK = 1 + MAX_NAME + 1 + MAX_AI_ARGUMENT

    private val OPENERS = setOf('(', '[', '{', '"', '\'', '„', '“', '«', '¿', '¡')

    fun isAllowedPrefix(prefix: Char) = prefix in ALLOWED_PREFIXES

    /**
     * What is typed before the cursor, or null. [before] is the text before the cursor, up to
     * [lookback] + 1 characters ([LOOKBACK] normally, [LONG_LOOKBACK] while a command of
     * [aiArguments] is typed); [names] are the enabled command names in lower case. Commands in
     * [aiArguments] take up to [MAX_AI_ARGUMENT] characters, also over several lines (every other command
     * ends at a line break); those in [longArguments] up to
     * [MAX_LONG_ARGUMENT], all others [MAX_ARGUMENT].
     */
    fun parse(before: CharSequence, prefix: Char, names: Collection<String>,
              longArguments: Collection<String> = emptySet(), fuzzyNames: Boolean = false,
              claim: ((String) -> String?)? = null, aliases: Map<String, String> = emptyMap(),
              help: List<String>? = null, aiArguments: Collection<String> = emptySet(),
              lookback: Int = LOOKBACK, normalizedAliases: Map<String, String>? = null): CommandContext? {
        if (!isAllowedPrefix(prefix) || names.isEmpty()) return null
        val aliasNames = normalizedAliases ?: aliasTable(aliases, names)
        // stage 52: "@?" lists the areas of the unified commands
        if (help != null && help.isNotEmpty() && before.length >= 2 && before[before.length - 1] == '?' &&
            before[before.length - 2] == prefix) {
            val at = before.length - 2
            val boundary = if (at == 0) before.length <= lookback else before[at - 1].isWhitespace() || before[at - 1] in OPENERS
            if (boundary) return CommandNames(at, before.substring(at), prefix, HELP, help)
        }
        // a window cut by the caller does not tell what precedes its first character
        val fieldStartsInWindow = before.length <= lookback
        var index = before.length - 1
        val lowest = maxOf(0, before.length - lookback)
        // stage 24g after review: a claimed word or a typo of a name only counts when no command
        // typed by its exact name is running earlier on the line (`@ki frag @matt`, `@translate … @es`)
        var weak: CommandContext? = null
        while (index >= lowest) {
            // commands never span lines, except the argument of [aiArguments] commands (stage 59): parseAt
            // refuses a line break in the argument of every other command, so the search goes on
            if (before[index] == prefix) {
                val atBoundary = if (index == 0) fieldStartsInWindow else before[index - 1].isWhitespace() || before[index - 1] in OPENERS
                val found = if (atBoundary) parseAt(before, index, prefix, names, longArguments, aiArguments, fuzzyNames, claim, aliasNames) else null
                when {
                    found == null -> {}
                    found.isWeak() -> if (weak == null) weak = found
                    // the first exact command wins; behind a weak one only an exact call can take over
                    weak == null || found is CommandCall -> return found
                }
            }
            index--
        }
        return weak
    }

    private fun CommandContext.isWeak() = (this is CommandNames && fuzzy) || (this is CommandCall && claimed != null)

    /** The word "?" of the [CommandNames] that `@?` lists (stage 52). */
    const val HELP = "?"

    /** Normalized alias table (also with ae/oe/ue for umlauts) to the enabled command name it stands for (stage 64c, P4). */
    fun aliasTable(aliases: Map<String, String>, names: Collection<String>): Map<String, String> {
        if (aliases.isEmpty()) return emptyMap()
        val out = HashMap<String, String>()
        for ((alias, name) in aliases) {
            if (name !in names) continue
            val lower = alias.lowercase()
            for (form in listOf(lower, lower.replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")))
                LanguageNames.normalize(form).takeIf { it.length >= 2 && it !in names }?.let { out[it] = name }
        }
        return out
    }

    private fun parseAt(before: CharSequence, start: Int, prefix: Char, names: Collection<String>,
                        longArguments: Collection<String>, aiArguments: Collection<String>, fuzzyNames: Boolean,
                        claim: ((String) -> String?)?, aliases: Map<String, String>): CommandContext? {
        var end = start + 1
        while (end < before.length && end - start - 1 < MAX_NAME && before[end].isAsciiLetter()) end++
        // only a claim or an alias can take a word with other letters (`@español`, `@wächter`)
        if (claim != null || aliases.isNotEmpty())
            while (end < before.length && end - start - 1 < MAX_NAME && before[end].isLetter()) end++
        val typed = before.substring(start + 1, end).lowercase()
        val text = before.substring(start)
        // stage 52: a second name counts like the name itself (only whole, never started)
        val alias = if (aliases.isEmpty() || typed in names) null else aliases[LanguageNames.normalize(typed)]
        if (end == before.length) {
            if (typed in names) return CommandCall(start, text, prefix, typed, "")
            if (alias != null) return CommandCall(start, text, prefix, alias, "", alias = typed)
            val candidates = names.filter { it.startsWith(typed) }.sorted()
            if (candidates.isNotEmpty()) return CommandNames(start, text, prefix, typed, candidates)
            val close = if (fuzzyNames) closeNames(typed, names) else emptyList()
            if (close.isNotEmpty()) return CommandNames(start, text, prefix, typed, close, fuzzy = true)
            return claimed(typed, names, claim)?.let { CommandCall(start, text, prefix, it, "", claimed = typed) }
        }
        if (before[end] != ' ') return null
        if (alias != null) {
            val argument = before.substring(end + 1)
            val limit = limitOf(alias, longArguments, aiArguments)
            if (argument.length > limit || (alias !in aiArguments && argument.any { it == '\n' || it == '\r' })) return null
            if (alias in aiArguments && endsQuestion(argument)) return null
            return CommandCall(start, text, prefix, alias, argument, alias = typed)
        }
        val name = if (typed in names) typed else {
            // a typo of a command name is never claimed by another command
            if (fuzzyNames && closeNames(typed, names).isNotEmpty()) return null
            claimed(typed, names, claim) ?: return null
        }
        val argument = before.substring(end + 1)
        // a claimed word takes no argument: after "@sp hola" the line is text again (autocorrect on)
        if (name != typed && argument.isNotEmpty()) return null
        val limit = limitOf(name, longArguments, aiArguments)
        if (argument.length > limit || (name !in aiArguments && argument.any { it == '\n' || it == '\r' })) return null
        if (name in aiArguments && endsQuestion(argument)) return null
        return CommandCall(start, text, prefix, name, argument, claimed = typed.takeIf { name != typed })
    }

    /**
     * Stage 59: two empty lines in a row (three line breaks with only white space between them) end the
     * argument of an AI command; one empty line between paragraphs does not. Without this a question left
     * in the field would swallow everything typed after it, up to [MAX_AI_ARGUMENT] characters.
     */
    fun endsQuestion(argument: CharSequence): Boolean {
        var breaks = 0
        for (c in argument) when {
            c == '\n' -> if (++breaks >= 3) return true
            c.isWhitespace() -> {}
            else -> breaks = 0
        }
        return false
    }

    private fun limitOf(name: String, longArguments: Collection<String>, aiArguments: Collection<String>) =
        if (name in aiArguments) MAX_AI_ARGUMENT else if (name in longArguments) MAX_LONG_ARGUMENT else MAX_ARGUMENT

    private fun claimed(typed: String, names: Collection<String>, claim: ((String) -> String?)?): String? {
        if (claim == null || typed.isEmpty()) return null
        return claim(typed)?.takeIf { it in names }
    }

    /**
     * Known names that [typed] misses by a typo ([LanguageNames.isTypo]: both at least four letters,
     * same first letter, up to four letters only a swap), closest first; e.g. `mtah` → `math`,
     * `tranlate` → `translate`, but not `matt`, `uri` or `lana`.
     */
    fun closeNames(typed: String, names: Collection<String>): List<String> {
        if (typed.any { !it.isAsciiLetter() }) return emptyList()
        return names.filter { LanguageNames.isTypo(typed, it) }
            .sortedWith(compareBy({ LanguageNames.distance(typed, it) }, { it }))
    }

    /** True for a word that is a command name with its prefix, e.g. `@math`; used to keep it from learning and correction. */
    fun isCommandWord(word: CharSequence, prefix: Char, names: Collection<String>,
                      claim: ((String) -> String?)? = null, aliases: Map<String, String> = emptyMap(),
                      normalizedAliases: Map<String, String>? = null): Boolean {
        if (word.length < 2 || word[0] != prefix || !isAllowedPrefix(prefix)) return false
        val name = word.substring(1).lowercase()
        if (name in names) return true
        // stage 52: a second name of a command (`@sprache`, `@wächter`)
        val aliasMap = normalizedAliases ?: if (aliases.isEmpty()) emptyMap() else aliasTable(aliases, names)
        if (aliasMap.isNotEmpty() && name.length <= MAX_NAME && name.all { it.isLetter() } &&
            LanguageNames.normalize(name) in aliasMap) return true
        // stage 24g: a word a command claims (`@sp`) is no word of the user's either
        return name.length <= MAX_NAME && name.all { it.isLetter() } && claimed(name, names, claim) != null
    }

    private fun Char.isAsciiLetter() = this in 'a'..'z' || this in 'A'..'Z'
}

/** A recognized command before the cursor. [text] is exactly what was typed, from the prefix to the cursor. */
sealed interface CommandContext {
    /** Index of the prefix in the text that was parsed. */
    val start: Int
    val text: String
    val prefix: Char
}

/**
 * A prefix with a name that is not complete yet: offer the [candidates]. An empty name offers all.
 * [fuzzy]: the typed name is no start of them but a typo of them (stage 24g).
 */
data class CommandNames(
    override val start: Int,
    override val text: String,
    override val prefix: Char,
    val typed: String,
    val candidates: List<String>,
    val fuzzy: Boolean = false,
) : CommandContext

/**
 * A complete name, maybe with an argument (empty when none was typed). [claimed] is the typed word
 * when the command [name] took a word that is not its name (stage 24g: `@sp` for `lang`), else null.
 * [alias] is the typed second name (stage 52: `sprache` for `lang`), else null; unlike a claimed
 * word it takes an argument.
 */
data class CommandCall(
    override val start: Int,
    override val text: String,
    override val prefix: Char,
    val name: String,
    val argument: String,
    val claimed: String? = null,
    val alias: String? = null,
) : CommandContext
