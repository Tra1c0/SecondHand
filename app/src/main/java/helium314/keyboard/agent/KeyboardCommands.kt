// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import dev.agentkeyboard.core.ApplyOutcome
import dev.agentkeyboard.core.CommandCall
import dev.agentkeyboard.core.CommandContext
import dev.agentkeyboard.core.CommandNames
import dev.agentkeyboard.core.CommandSyntax
import dev.agentkeyboard.core.MathExpression
import helium314.keyboard.keyboard.FlatStyle
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.SuggestedWords
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.InputTypeUtils
import helium314.keyboard.latin.utils.prefs

internal typealias FieldKey = helium314.keyboard.agent.updates.UpdateOnOpen.FieldKey

/**
 * Commands typed into the field (stage 24), e.g. `@math`. While the text before the cursor is a
 * command, the strip shows chips instead of word suggestions; only a tap on a chip removes the
 * command text and runs something. Recognition rules: [CommandSyntax].
 *
 * Nothing here logs or stores what is typed. Commands are off in password fields, in incognito mode
 * and while the device is locked; typed command words are neither corrected nor learned
 * ([isCommandWord], used by Suggest and InputLogic).
 */
object KeyboardCommands {
    /** A chip in the strip. [onTap] runs on the main thread. */
    class Chip(val label: CharSequence, val description: CharSequence = label, val kind: Kind = Kind.ACTION, val onTap: () -> Unit) {
        internal var source: String = ""

        enum class Kind {
            /** A chip that does what it says. */
            ACTION,
            /** A secondary chip: cancel, discard, retry, an error that opens the details. */
            MUTED,
            /** Waiting for an answer: moving dots before the label ([LoadingDotsView]); a tap does nothing. */
            LOADING,
            /** An answer: as wide as its label (the row scrolls), a tap inserts it. */
            RESULT,
            /** A template of the command ([Template]): outlined; a tap only writes it after the command name. */
            TEMPLATE,
        }
    }

    private fun tag(chips: List<Chip>, source: String): List<Chip> {
        for (chip in chips) if (chip.source.isEmpty()) chip.source = source
        return chips
    }

    /**
     * An argument pattern a command accepts, shown after the command's own chips while its argument
     * is empty. [text] is what a tap writes after "@name " (e.g. "pfeile", "oz in g ", `spanisch "`);
     * nothing runs and nothing is sent, the strip then shows the command's chips for that argument.
     */
    class Template(val label: String, val text: String = label)

    /** The controller that runs typed AI requests from the strip; set by the controller of the running keyboard. */
    internal var aiRequests: java.lang.ref.WeakReference<AgentEditorController>? = null

    /** Cancels a typed AI request sent from the strip and drops its answer (no command typed any more, blocked field). */
    fun dropAiRequests() { aiRequests?.get()?.dropCommandRequest() }

    /** What a command may do: replace its own text, nothing else of the field. */
    interface Host {
        val context: Context
        val editorInfo: EditorInfo?
        /** Language of the current input, e.g. "de". */
        val language: String
        /** Replaces the typed command (exactly [CommandContext.text]) by [replacement] in one commit; false if the field changed. */
        fun replace(command: CommandContext, replacement: String): Boolean
        /**
         * Second review of stage 52: [replace] with the editor's answer. [ApplyOutcome.UNKNOWN] says
         * nothing sure (third review): the commit may have gone in and only the check after it failed,
         * or the editor refused a step or something threw after the attempt; a caller that needs to
         * know reads the text before the cursor again ([editorTextBeforeCursor]).
         */
        fun replaceOutcome(command: CommandContext, replacement: String): ApplyOutcome =
            if (replace(command, replacement)) ApplyOutcome.SUBMITTED else ApplyOutcome.REJECTED
        /** Shows the calculator in place of the keys (stage 24b); "Insert" replaces [command]. */
        fun openCalculator(command: CommandCall): Boolean
        val canOpenCalculator: Boolean
        /** The cursor the chips were built for, or -1 when unknown; lets a command tell a tap's context apart. */
        val cursor: Int get() = -1
        /** Builds the chips again for the current text, e.g. after a chip changed what a command shows. */
        fun refresh() {}
        /** Up to [length] characters of the field before the cursor (ending with the command), or null (stage 24d). */
        fun textBeforeCursor(length: Int): CharSequence? = null
        /**
         * Up to [length] characters before the cursor as the editor reports them now, not from the
         * keyboard's cache; e.g. after an image went in (P83). By default [textBeforeCursor].
         */
        fun editorTextBeforeCursor(length: Int): CharSequence? = textBeforeCursor(length)
        /** Up to [length] characters of the field after the cursor, or null (stage 24d). */
        fun textAfterCursor(length: Int): CharSequence? = null
        /** Replaces the chips in the strip, e.g. after a read; false if the strip shows something else by now. */
        fun showChips(chips: List<Chip>): Boolean = false
        /**
         * Hands the saved workflow [workflowId] to the text actions (stage 24f `@wf`): prepared like a
         * skill key with selected text, otherwise remembered until the panel opens with a selection.
         * The field stays unchanged. False if the panel cannot open now.
         */
        fun openWorkflow(workflowId: String): Boolean = false
        /** Display name of the AI provider a send chip sends to (`@ki`, `@translate`), or null without AI here. */
        val aiProvider: String? get() = null
        /** The typed AI request sent for exactly [command] at this cursor, or null; its changes rebuild these chips. */
        fun aiRequest(command: CommandCall): helium314.keyboard.agent.commands.CommandAiRequest? = null
        /**
         * The tap on a send chip: the one-time approval of exactly [request] for [command], consumed by
         * starting one run (or a failed request that says why nothing was sent). The field stays unchanged.
         */
        fun sendAi(command: CommandCall, request: String, action: dev.agentkeyboard.core.AiTextAction):
            helium314.keyboard.agent.commands.CommandAiRequest? = null
        /** Cancels the request of [command] or discards its answer; nothing is inserted. */
        fun dropAi(command: CommandCall) {}
        /** The tap on an answer: replaces [command] by it in one commit (or inserts it at the cursor). */
        fun insertAi(command: CommandCall): Boolean = false
        /** The tap on a failed request: the panel with the details, or the AI settings for a missing key or model. */
        fun aiDetails(command: CommandCall): Boolean = false
        /** Switches the keyboard to the enabled [subtype] (stage 24g), like the language key; false if it cannot. */
        fun switchSubtype(subtype: android.view.inputmethod.InputMethodSubtype): Boolean = false
        /** The subtype the keyboard uses now (stage 24g), or null when unknown; it gets no switch chip. */
        val currentSubtype: android.view.inputmethod.InputMethodSubtype? get() = null
        /** Stage 42: moves the plain cursor [count] characters back, right after a replacement; false if it cannot. */
        fun moveCursorBack(count: Int): Boolean = false
        /** Stage 42 after review: false while [replace] would be refused for now (a gesture still being processed). */
        val canReplaceNow: Boolean get() = true
        /**
         * Stage 45: inserts [text] at the plain cursor the chips were built for, like a paste from the
         * clipboard view and only while the cursor is still there (a field suggestion in an empty
         * field); false otherwise. [privateText] (review B4): a vault secret, a code or a value of
         * "Meine Daten" is never composed or learned afterwards; the owner's own text of the memory
         * (a phrase rest, a snippet) goes in like a normal paste (review M4 of stage 46).
         */
        fun insertAtCursor(text: String, privateText: Boolean = true): Boolean = false
        /** Stage 46: the word predictions the normal strip would show now (no typed word), at most [max]. */
        fun predictions(max: Int): List<String> = emptyList()
        /** Stage 46: picks [word] like a tap on it in the normal strip; false if it cannot now. */
        fun pickPrediction(word: String): Boolean = false
        /** Stage 46, second review: whether a dictionary of the keyboard knows [word] as written; false if unknown. */
        fun isKnownWord(word: String): Boolean = false
        /**
         * Review of stages 44/45 (B4): [text] was just put before the cursor from "Meine Daten" or a
         * fresh clip; it must not become the composing word and is not learned.
         */
        fun markPrivate(text: String) {}
    }

    /** A built-in command. Commands never come from files or models. */
    interface Command {
        /** Lower-case ASCII letters, as typed after the prefix. */
        val name: String
        /** One line for the settings page. */
        fun description(context: Context): String
        /** True if the words of the argument are text the user writes and must not be autocorrected. */
        val protectsArgument: Boolean get() = false
        /** Review of stage 52: whether the words of this typed [call] are kept from the autocorrection; [protectsArgument] by default. */
        fun protects(context: Context, call: CommandCall): Boolean = protectsArgument
        /** True if the argument may be up to [CommandSyntax.MAX_LONG_ARGUMENT] characters instead of [CommandSyntax.MAX_ARGUMENT]. */
        val longArgument: Boolean get() = false
        /**
         * Stage 59: true if the argument may be up to [CommandSyntax.MAX_AI_ARGUMENT] characters (`@ki`,
         * `@translate`). The editor is then read further back only while such a command is typed ([readLength]).
         */
        val aiArgument: Boolean get() = false
        /** The chips for a complete command; empty to show nothing (then the normal strip stays). */
        fun chips(host: Host, call: CommandCall): List<Chip>
        /** The runtime permission the command needs, requested on the settings page; null for none. */
        val permission: String? get() = null
        /** Forgets what the command keeps in memory; called when no command is typed any more. */
        fun reset() {}
        /** The argument patterns offered while the argument is empty ([Template]); none by default. */
        fun templates(host: Host): List<Template> = emptyList()
        /**
         * True if the command takes the unknown typed [word] as its own (stage 24g: `@sp` for `@lang`).
         * Asked only after every command name, started name and typo of a name; may run on the suggestion thread.
         */
        fun claims(word: String): Boolean = false
        /** Reads what the command needs before it is typed, e.g. the enabled languages; called by [load] while enabled. */
        fun load(context: Context) {}
        /**
         * Stage 42: the Enter key while [call] is before the cursor. True if the command used the key
         * (it is then neither typed nor sent to the app); false lets Enter work as usual (the default).
         */
        fun onEnter(host: Host, call: CommandCall): Boolean = false
        /**
         * Stage 52: second names typed like the name (`@sprache` for `@lang`, `@wächter` for `@guard`);
         * whole words only, compared without case, accents and umlauts.
         */
        val aliases: List<String> get() = emptyList()
    }

    /** Built-in commands in the order of the settings page; each stage adds its own. */
    val BUILT_IN: List<Command> = listOf(
        MathCommand,
        ContactCommand,
        helium314.keyboard.agent.commands.UrlCommand,
        SearchCommand,
        CharacterCommand,
        EmojiCommand,
        ConvertCommand,
        helium314.keyboard.agent.commands.SnipCommand,
        helium314.keyboard.agent.commands.ClipCommand,
        helium314.keyboard.agent.commands.WorkflowCommand,
        helium314.keyboard.agent.commands.AskCommand,
        DateCommand,
        EventCommand,
        PlaceCommand,
        helium314.keyboard.agent.commands.QrCommand,
        helium314.keyboard.agent.commands.TranslateCommand,
        helium314.keyboard.agent.commands.AlarmCommand,
        helium314.keyboard.agent.commands.TimerCommand,
        helium314.keyboard.agent.commands.LanguageCommand,
        helium314.keyboard.agent.commands.EmojiMixCommand,
        // stage 52: the areas of the unified command system without an older command
        helium314.keyboard.agent.commands.GuardCommand,
        helium314.keyboard.agent.commands.MemoryCommand,
        helium314.keyboard.agent.commands.GroupCommand,
    )

    /** Replaced in tests. */
    @JvmStatic var registry: List<Command> = BUILT_IN

    @Volatile private var active: Active? = null
    /** True while the text before the cursor is a complete command: its words are not autocorrected. */
    @Volatile private var inCommand = false
    /** Stage 64c (P4): whether any command held state or claims since the last [forget]. */
    @Volatile private var commandsDirty = false

    private class ReadCache(
        val field: FieldKey?,
        val active: Active?,
        val registry: List<Command>,
        val cursor: Int,
        val reqLen: Int,
        val cachedText: String,
        /** Review of 64c: a chain parse also reads the installed apps and what [CommandSystem.dropReadings] drops. */
        val readingsStamp: helium314.keyboard.agent.commands.CommandSystem.ReadingsStamp,
        val before: CharSequence?,
        val rawContext: CommandContext?,
    )
    private class ParsedRead(val before: CharSequence?, val reqLen: Int, val rawContext: CommandContext?)
    @Volatile private var lastRead: ReadCache? = null
    @Volatile internal var readsFromIme = 0
        internal set
    @Volatile internal var parses = 0
        internal set

    internal fun invalidateReadCache() { lastRead = null }

    private fun recordFailure(name: String, e: Throwable) {
        if (e is VirtualMachineError) throw e
        TypingPerf.commandFailed(name, e)
    }

    private fun commandNamed(current: Active?, name: String): Command? =
        current?.byName?.get(name) ?: registry.firstOrNull { it.name == name }

    private class Active(val prefix: Char, val names: Set<String>, val longNames: Set<String>, val aiNames: Set<String>, val claimers: List<Command>,
                         val aliases: Map<String, String>, val context: Context) {
        /** Stage 64c (P4): precomputed once at field start instead of rebuilt on every strip update. */
        val normalizedAliases: Map<String, String> = CommandSyntax.aliasTable(aliases, names)
        val byName: Map<String, Command> = claimers.associateBy { it.name }

        /** Stage 24g: the enabled command that takes an unknown word as its own, or null. */
        val claim: (String) -> String? = { word ->
            claimers.firstOrNull { c ->
                try { c.claims(word) } catch (e: Throwable) { recordFailure(c.name, e); false }
            }?.name
        }

        /** Stage 52: the enabled areas of the unified command system, in their order; `@?` lists them. */
        val areas: List<String> = helium314.keyboard.agent.commands.CommandSystem.AREAS.keys.filter { it in names }

        /**
         * Stage 59: the characters the caller asked for decide the window. At most LOOKBACK + 1 is the normal
         * read; more only comes from [readLength] while an AI command is typed, then the window reaches back
         * to its start ([CommandSyntax.LONG_LOOKBACK]).
         */
        private fun lookbackFor(before: CharSequence) =
            if (before.length > CommandSyntax.LOOKBACK + 1) CommandSyntax.LONG_LOOKBACK else CommandSyntax.LOOKBACK

        private fun syntax(before: CharSequence, lookback: Int) = CommandSyntax.parse(before, prefix, names, longNames,
            fuzzyNames = true, claim = claim.takeIf { claimers.isNotEmpty() }, aliases = aliases,
            help = areas.ifEmpty { null }, aiArguments = aiNames, lookback = lookback, normalizedAliases = normalizedAliases)

        /**
         * Typos of names offer the name to complete (stage 24g); every reader parses the same way.
         * Stage 52: an area command right after another one on the same line continues its chain
         * (`@lang whatsapp german; @guard banking off`): the call then spans the whole chain. Review:
         * only across a separator or after a complete command ([CommandSystem.continuesChain]), so
         * "@gruppe hey, hier meine Adresse: @snip adr" is the snippet, not a chain of the group.
         */
        fun parse(before: CharSequence): CommandContext? {
            val lookback = lookbackFor(before)
            val found = syntax(before, lookback)
            if (found !is CommandCall || found.name !in areas) return found
            var first: CommandCall = found
            for (step in 1 until MAX_CHAIN) {
                if (first.start == 0) break
                val earlier = syntax(before.subSequence(0, first.start), lookback) as? CommandCall ?: break
                // a window cut by the caller does not tell what precedes its first character
                if (earlier.name !in areas || (earlier.start == 0 && before.length > lookback)) break
                if (!helium314.keyboard.agent.commands.CommandSystem.continuesChain(context, prefix,
                        before.substring(earlier.start, first.start))) break
                first = earlier
            }
            if (first === found) return found
            val text = before.substring(first.start)
            return first.copy(text = text, argument = first.argument + found.text)
        }
    }

    /** Stage 52: at most this many area commands in one chain. */
    const val MAX_CHAIN = 8

    /** Stage 52: the names of the enabled commands (empty while commands are off). */
    fun activeNames(): Set<String> = active?.names.orEmpty()

    fun isEnabled(context: Context) = context.prefs().getBoolean(AgentPreferences.COMMANDS, true)

    fun prefix(context: Context): Char {
        val stored = context.prefs().getString(AgentPreferences.COMMAND_PREFIX, null)
        val char = stored?.singleOrNull()
        return if (char != null && CommandSyntax.isAllowedPrefix(char)) char else CommandSyntax.DEFAULT_PREFIX
    }

    fun setPrefix(context: Context, prefix: Char) {
        require(CommandSyntax.isAllowedPrefix(prefix))
        context.prefs().edit { putString(AgentPreferences.COMMAND_PREFIX, prefix.toString()) }
        load(context)
    }

    fun isCommandEnabled(context: Context, name: String) =
        name !in context.prefs().getStringSet(AgentPreferences.COMMANDS_DISABLED, emptySet()).orEmpty()

    fun setCommandEnabled(context: Context, name: String, enabled: Boolean) {
        val disabled = context.prefs().getStringSet(AgentPreferences.COMMANDS_DISABLED, emptySet()).orEmpty().toMutableSet()
        if (enabled) disabled.remove(name) else disabled.add(name)
        context.prefs().edit { putStringSet(AgentPreferences.COMMANDS_DISABLED, disabled) }
        load(context)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.prefs().edit { putBoolean(AgentPreferences.COMMANDS, enabled) }
        load(context)
    }

    /** Reads the settings; called when an input view starts and when the settings page changes them. */
    @JvmStatic fun load(context: Context) = load(context, FieldKey.of((context as? LatinIME)?.currentInputEditorInfo))

    /** [field]: the field of the input view that starts, null when unknown (then a long command in progress is dropped). */
    internal fun load(context: Context, field: FieldKey?) = TypingPerf.measure(TypingPerf.Hook.FIELD_START) {
        try {
            loadNow(context, field)
        } catch (e: Throwable) {
            // review of 64c (S9): whatever breaks while the commands load, the field starts without commands
            recordFailure("load", e)
            active = null
            inCommand = false
            endLong()
            invalidateReadCache()
        }
    }

    private fun loadNow(context: Context, field: FieldKey?) {
        invalidateReadCache()
        lockContext = context.applicationContext ?: context
        val names = registry.map { it.name }.filter { isCommandEnabled(context, it) }.toSet()
        val longNames = registry.filter { it.longArgument && it.name in names }.map { it.name }.toSet()
        val aiNames = registry.filter { it.aiArgument && it.name in names }.map { it.name }.toSet()
        val enabled = registry.filter { it.name in names }
        val aliases = enabled.flatMap { command -> command.aliases.map { it to command.name } }.toMap()
        // stage 52: the areas read the enabled command names (and the language words) while they load
        active = if (isEnabled(context) && names.isNotEmpty())
            Active(prefix(context), names, longNames, aiNames, enabled, aliases, context.applicationContext ?: context) else null
        if (isEnabled(context)) {
            for (command in enabled) try { command.load(context) } catch (e: Throwable) { recordFailure(command.name, e) }
        }
        inCommand = false
        helium314.keyboard.agent.FieldSuggestionChips.fieldStarted()
        // a new input view is another field, unless the app only restarted the same one (stage 59)
        val kept = longRun
        if (kept == null || field == null || kept.field != field) endLong() else { readCursor = -1; overflowing = false }
        currentField = field
        forget()
    }

    /** Lets every command drop what it holds in memory (e.g. contacts found for the typed name). */
    fun forget() {
        commandsDirty = false
        for (command in registry) try { command.reset() } catch (e: Throwable) { recordFailure(command.name, e) }
        try {
            helium314.keyboard.agent.commands.CommandSystem.dropReadings()
        } catch (e: Throwable) {
            recordFailure("system", e)
        }
    }

    private fun forgetIfDirty() { if (commandsDirty) forget() }

    /** A typed command word like "@math" (trailing punctuation ignored); never corrected or learned. */
    @JvmStatic fun isCommandWord(word: CharSequence?): Boolean {
        val current = active ?: return false
        if (word.isNullOrEmpty()) return false
        val trimmed = word.trimEnd { !it.isLetter() }
        return CommandSyntax.isCommandWord(trimmed, current.prefix, current.names, current.claim.takeIf { current.claimers.isNotEmpty() },
            current.aliases, normalizedAliases = current.normalizedAliases)
    }

    /**
     * True while the word at the cursor belongs to a command: its name (with URL detection off the
     * prefix is not part of the composing word, so the engine only sees "math") or the argument of
     * a command that protects it. Set from the text before the cursor on the main thread
     * ([updateGuard]); read by the suggestion worker.
     */
    @JvmStatic fun suppressesCorrection(): Boolean = inCommand && active != null

    /**
     * Whether the text before the cursor ends in a command name or a protected argument. Stage 59: the
     * engine calls this with the short window; while an AI command is typed whose start lies before
     * that window ([longRun]), it is still a command, so its words are neither learned nor corrected.
     */
    @JvmStatic fun guardsTextBefore(before: CharSequence?): Boolean {
        val current = active ?: return false
        if (before == null) return false
        // second review of stage 52: also called from the engine while typing. Third review: a text that
        // cannot be read is no command (not protected); only a command whose check fails stays protected
        val context = try {
            current.parse(before)
        } catch (e: Throwable) {
            recordFailure("parse", e)
            null
        }
        // review of 64c: this parse (also on the suggestion worker) may cache readings of the command; forget() must run once it is gone
        if (context != null) commandsDirty = true
        if (context == null) {
            val run = longRun ?: return false
            // a longer window than the short one was read for the long command itself (its argument may have several lines)
            return run.guards && run.active && before.length <= CommandSyntax.LOOKBACK + 1
        }
        return guards(current, context)
    }

    private fun guards(current: Active, context: CommandContext?): Boolean = when (context) {
        null -> false
        is CommandNames -> true
        is CommandCall -> context.argument.isBlank() || try {
            commandNamed(current, context.name)?.protects(current.context, context) == true
        } catch (e: Throwable) {
            recordFailure(context.name, e)
            true
        }
    }

    /**
     * Stage 59: a typed AI command ([Command.aiArgument]) whose start was found, as an absolute offset in
     * the field, with the typed [head] (`@ki`) and the [field] it belongs to. While it is set, the reads
     * for the strip reach back to that start instead of the short window ([readLength]), so no other
     * keystroke costs more than before. It ends only when a read that reaches the start no longer finds the
     * command there (deleted, replaced, ended by two empty lines), when the cursor is more than the limit
     * (plus [OVERFLOW_GRACE]) behind it, when another `@ki`/`@translate` takes over, or when another field
     * starts. A selection or a cursor in front of the start only make it dormant ([active] false): the
     * next plain cursor behind the start lets the parse decide. Another command or a started name typed
     * inside the question does not end it.
     */
    private class LongRun(val start: Int, val head: String, val guards: Boolean, val field: FieldKey?) {
        /** False while the cursor is somewhere the command cannot be checked (selection, in front of it). */
        @Volatile var active = true
    }
    @Volatile private var longRun: LongRun? = null
    /** True while the argument of the running AI command is longer than the limit (a muted hint chip shows). */
    @Volatile private var overflowing = false
    /** The cursor of the read just announced by [readLength], for the update that follows it on the same thread. */
    @Volatile private var readCursor = -1

    /** For tests: whether the hint "too long" would show now. */
    internal val overflowHint: Boolean get() = overflowing

    /** Review of stage 59: extra characters read in front of the tracked start, for text deleted in front of it. */
    const val START_SLACK = 64

    /** Stage 59: characters past the limit the long state is still read for, to show the "too long" hint. */
    const val OVERFLOW_GRACE = 500

    private fun endLong() { longRun = null; overflowing = false; readCursor = -1; enterHintFor = Int.MIN_VALUE }

    /**
     * How many characters before the plain cursor at [cursor] the strip update reads: [CommandSyntax.LOOKBACK]
     * + 1 as always, and only while an `@ki` or `@translate` command is typed back to its start, never more
     * than [CommandSyntax.LONG_LOOKBACK] + [OVERFLOW_GRACE] + 1. Never throws. Call right before the read,
     * with its result.
     */
    @JvmStatic fun readLength(cursor: Int): Int {
        val normal = CommandSyntax.LOOKBACK + 1
        return try {
            readCursor = cursor
            val run = longRun
            if (run == null) normal else {
                val span = cursor - run.start
                when {
                    cursor < 0 || span < 0 -> { run.active = false; normal } // dormant, not dropped
                    span > CommandSyntax.LONG_LOOKBACK + OVERFLOW_GRACE -> { endLong(); normal }
                    // some slack in front: text deleted in front of the command moves its start left, and the
                    // parse of the longer window then finds it again and re-anchors (trackLong)
                    else -> maxOf(normal, span + 1 + START_SLACK)
                }
            }
        } catch (e: Throwable) {
            if (e is VirtualMachineError) throw e
            normal
        }
    }

    private fun hasTwoEmptyLines(argument: CharSequence) = CommandSyntax.endsQuestion(argument)

    /** The field of the current input view (set by [load]); a [LongRun] belongs to it. */
    @Volatile private var currentField: FieldKey? = null

    private enum class Tracked { INTACT, OVER, GONE, UNKNOWN }

    /** Whether [run] still stands at its start in [before] (the text before the plain cursor [cursor]). */
    private fun check(run: LongRun, before: CharSequence, cursor: Int): Tracked {
        val span = cursor - run.start
        val index = before.length - span
        if (span < 0 || index < 0) return Tracked.UNKNOWN
        val head = run.head
        val afterHead = index + head.length
        val intact = afterHead <= before.length && head.indices.all { before[index + it].equals(head[it], ignoreCase = true) } &&
            (afterHead >= before.length || before[afterHead] == ' ')
        if (!intact) return Tracked.GONE
        val argument = if (afterHead < before.length) before.subSequence(afterHead + 1, before.length) else ""
        return when {
            hasTwoEmptyLines(argument) -> Tracked.GONE
            argument.length > CommandSyntax.MAX_AI_ARGUMENT -> Tracked.OVER
            else -> Tracked.INTACT
        }
    }

    /**
     * Remembers, keeps or forgets [longRun] from what the parse of the window [before] (the text before
     * the plain cursor [cursor]) found. [before] null or an unknown cursor (selection) only make it dormant.
     * Another command or a started name found inside the question does not end it; another AI command
     * found inside it only takes over when the first one is gone.
     */
    private fun trackLong(found: CommandContext?, before: CharSequence?, cursor: Int) {
        val current = active
        if (current == null) { endLong(); return }
        if (before == null || cursor < 0) { longRun?.active = false; overflowing = false; return }
        val run = longRun
        val call = found as? CommandCall
        if (call != null && call.name in current.aiNames) {
            val start = cursor - (before.length - call.start)
            // an outer question that is still intact stays the tracked one, so deleting an inner "@ki" loses nothing
            if (run != null && run.start < start && check(run, before, cursor).let { it == Tracked.INTACT || it == Tracked.OVER }) {
                run.active = true; overflowing = false
                return
            }
            longRun = if (start < 0) null else LongRun(start, call.text.substringBefore(' '), guards(current, call), currentField)
            overflowing = false
            return
        }
        if (run == null) { overflowing = false; return }
        when (check(run, before, cursor)) {
            Tracked.UNKNOWN -> { run.active = false; overflowing = false }
            Tracked.GONE -> endLong()
            Tracked.INTACT -> { run.active = true; overflowing = false }
            // longer than the limit: no command (nothing protected), but the hint chip says why
            Tracked.OVER -> { run.active = false; overflowing = true }
        }
    }

    private fun readAndParse(ime: LatinIME, position: Int): ParsedRead {
        if (position < 0) return ParsedRead(null, 0, null)
        val current = active
        val currentReg = registry
        val reqLen = readLength(position)
        val cached = ime.agentCachedTextBeforeCursor
        val hit = lastRead
        if (cached != null && (cached.length >= reqLen || cached.length >= position) && hit != null &&
            hit.field == currentField && hit.active === current && hit.registry === currentReg &&
            hit.cursor == position && hit.reqLen == reqLen && hit.cachedText == cached &&
            hit.readingsStamp == helium314.keyboard.agent.commands.CommandSystem.readingsStamp()) {
            return ParsedRead(hit.before, reqLen, hit.rawContext)
        }
        readsFromIme++
        // taken before the parse: a parse that reads newer apps or readings is stored under the older stamp and only misses once
        val stamp = helium314.keyboard.agent.commands.CommandSystem.readingsStamp()
        val before = ime.getAgentTextBeforeCursor(reqLen)
        var parseFailed = false
        val rawFound = if (current == null || before == null) null else try {
            parses++
            current.parse(before)
        } catch (e: Throwable) {
            parseFailed = true
            recordFailure("parse", e)
            null
        }
        val postCached = ime.agentCachedTextBeforeCursor
        if (!parseFailed && before != null && postCached != null &&
            (postCached.length >= reqLen || postCached.length >= position)) {
            lastRead = ReadCache(currentField, current, currentReg, position, reqLen, postCached, stamp, before, rawFound)
        }
        return ParsedRead(before, reqLen, rawFound)
    }

    /** The command before the plain cursor [position], read with [readLength]; null for none. */
    private fun findAtCursor(ime: LatinIME, position: Int): CommandContext? {
        if (position < 0) return null
        val blocked = isBlocked(Settings.getValues(), ime.currentInputEditorInfo)
        if (blocked) {
            endLong()
            return null
        }
        val parsed = readAndParse(ime, position)
        val effective = parsed.rawContext
        trackLong(effective, parsed.before, position)
        readCursor = -1
        return effective
    }

    /**
     * The guard from a given text before the cursor (null while text is selected), for tests. Since 64c the
     * keyboard calls [updateForStrip], which reads once, checks [isBlocked] first and then runs the same
     * [applyGuard]: leaving a command lets every command drop what it found, also when no chips are built.
     */
    @JvmStatic internal fun updateGuard(before: CharSequence?) = TypingPerf.measure(TypingPerf.Hook.COMMAND) { updateGuardNow(before) }

    private fun updateGuardNow(before: CharSequence?) {
        val current = active
        val found = if (current == null || before == null) null else try {
            parses++
            current.parse(before)
        } catch (e: Throwable) {
            recordFailure("parse", e)
            null
        }
        applyGuard(current, found, before, readCursor)
    }

    /** The guard, the long command and forget-on-leaving from one parse (shared by [updateGuard] and [updateForStrip]). */
    private fun applyGuard(current: Active?, found: CommandContext?, before: CharSequence?, cursor: Int) {
        inCommand = current != null && guards(current, found)
        trackLong(found, before, cursor)
        readCursor = -1
        if (found != null) commandsDirty = true else forgetIfDirty()
    }

    /**
     * Stage 64c (P3): updates the command guard and (if [parent] is non-null) builds the strip chips
     * from ONE read and ONE parse of the text before the cursor.
     */
    @JvmStatic fun updateForStrip(ime: LatinIME, parent: ViewGroup?): View? {
        val position = ime.agentCommandCursor
        val current = active
        val blocked = isBlocked(Settings.getValues(), ime.currentInputEditorInfo)
        var parsed: ParsedRead? = null
        TypingPerf.measure(TypingPerf.Hook.COMMAND) {
            if (blocked) {
                inCommand = false
                endLong()
                forgetIfDirty()
            } else {
                val read = readAndParse(ime, position)
                parsed = read
                applyGuard(current, read.rawContext, read.before, position)
            }
        }
        if (parent == null) return null
        return TypingPerf.measure(TypingPerf.Hook.STRIP_CHIPS) {
            val effective = if (blocked) null else parsed?.rawContext
            if (effective == null) forgetIfDirty()
            createChipsViewWithContext(ime, parent, position, parsed?.before, parsed?.reqLen ?: 0, effective)
        }
    }

    /** Remembered at field start so that [isBlocked] can ask the live lock state of the device ([LockState]). */
    @Volatile private var lockContext: Context? = null

    fun isBlocked(settings: SettingsValues?, editorInfo: EditorInfo?): Boolean {
        if (settings == null || settings.mIncognitoModeEnabled || settings.mIsLocked) return true
        // the flag above is set once per field start; the device may be locked since (same short-lived answer as the chips)
        if (lockContext?.let { LockState.isLocked(it) } == true) return true
        val inputType = editorInfo?.inputType ?: return true
        // only text fields: the insertion checks refuse anything else anyway
        if (inputType and android.text.InputType.TYPE_MASK_CLASS != android.text.InputType.TYPE_CLASS_TEXT) return true
        return InputTypeUtils.isAnyPasswordInputType(inputType)
    }

    /** The command before the cursor, or null. [before] is the text before a plain cursor. */
    fun find(before: CharSequence?, settings: SettingsValues?, editorInfo: EditorInfo?): CommandContext? {
        val current = active ?: return null
        if (before == null || isBlocked(settings, editorInfo)) return null
        return try {
            current.parse(before)
        } catch (e: Throwable) {
            recordFailure("parse", e)
            null
        }.also { if (it != null) commandsDirty = true } // review of 64c: see guardsTextBefore
    }

    /**
     * The chips view for the strip, or null when no command is typed. Reads only the text before
     * the cursor that the keyboard already holds.
     */
    @JvmStatic fun createChipsView(ime: LatinIME, parent: ViewGroup): View? = TypingPerf.measure(TypingPerf.Hook.STRIP_CHIPS) {
        val position = ime.agentCommandCursor
        val blocked = isBlocked(Settings.getValues(), ime.currentInputEditorInfo)
        val parsed = if (blocked) null else readAndParse(ime, position)
        val effective = if (!blocked) parsed?.rawContext else null
        if (blocked) endLong() else trackLong(effective, parsed?.before, position)
        readCursor = -1
        if (effective != null) commandsDirty = true else forgetIfDirty()
        createChipsViewWithContext(ime, parent, position, parsed?.before, parsed?.reqLen ?: 0, effective)
    }

    private fun createChipsViewWithContext(
        ime: LatinIME,
        parent: ViewGroup,
        position: Int,
        prefetchedBefore: CharSequence?,
        prefetchedReqLen: Int,
        prefetchedContext: CommandContext?,
    ): View? = createChipsViewInternal(ime, parent, position, prefetchedBefore, prefetchedReqLen, prefetchedContext) {
        ime.setNeutralSuggestionStrip()
    }
        // stage 55: whether the keyboard's chips stood in the strip instead of suggestions, for the diagnose page
        .also { LastField.onStrip(chips = it != null, insideCommand = suppressesCorrection()) }

    /** [neutral] shows the normal strip again when a rebuilt row would be empty. */
    internal fun createChipsView(ime: LatinIME, parent: ViewGroup, neutral: () -> Unit): View? {
        val position = ime.agentCommandCursor
        val blocked = isBlocked(Settings.getValues(), ime.currentInputEditorInfo)
        val parsed = if (blocked) null else readAndParse(ime, position)
        val effective = if (!blocked) parsed?.rawContext else null
        if (blocked) endLong() else trackLong(effective, parsed?.before, position)
        readCursor = -1
        if (effective != null) commandsDirty = true else forgetIfDirty()
        return createChipsViewInternal(ime, parent, position, parsed?.before, parsed?.reqLen ?: 0, effective, neutral)
    }

    private fun createChipsViewInternal(
        ime: LatinIME,
        parent: ViewGroup,
        position: Int,
        prefetchedBefore: CharSequence?,
        prefetchedReqLen: Int,
        prefetchedContext: CommandContext?,
        neutral: () -> Unit,
    ): View? {
        var view: HorizontalScrollView? = null
        // a chip asked to show other chips for the same command: swap the row in place
        fun swap(chips: List<Chip>, onlyIfShown: Boolean): Boolean {
            val shown = view ?: return false
            // a later answer (e.g. a screen read) only while the strip still shows this row
            if (chips.isEmpty() || (onlyIfShown && shown.parent == null)) return false
            val row = chipRow(parent, chips) as HorizontalScrollView
            val inner = row.getChildAt(0)
            row.removeView(inner)
            shown.removeAllViews()
            shown.addView(inner)
            shown.scrollTo(0, 0)
            // the row of the next update is compared with what it shows now (stage 64b)
            lastRow?.takeIf { it.view === shown }?.let { lastRow = Built(it.parent, it.colors, signature(chips), shown) }
            return true
        }
        fun build(usePrefetch: Boolean): List<Chip>? {
            var live = !usePrefetch
            return try {
                buildChips(
                    ime = ime,
                    position = position,
                    prefetchedBefore = if (usePrefetch) prefetchedBefore else null,
                    prefetchedReqLen = prefetchedReqLen,
                    prefetchedParsed = usePrefetch,
                    prefetchedContext = prefetchedContext,
                    isLive = { live },
                    onRefresh = {
                        invalidateReadCache()
                        val rebuilt = build(usePrefetch = false)
                        // nothing left to show for this text: the normal strip, not the old row
                        if (rebuilt.isNullOrEmpty()) { if (view?.parent != null) neutral() }
                        else swap(rebuilt, onlyIfShown = false)
                    },
                    onShow = { swap(it, onlyIfShown = true) },
                )
            } finally {
                live = true
            }
        }
        val chips = build(usePrefetch = true)
        if (chips.isNullOrEmpty()) return null
        return rowFor(parent, chips).also { view = it; rowCursor = position }
    }

    /** The cursor the command row [lastRow] was built for; [NO_ROW] when the last row was not one of a command. */
    private var rowCursor = NO_ROW
    private const val NO_ROW = -2

    /**
     * Stage 120, LatinIME.onUpdateSelection after the input logic: the chips of a command belong to one cursor. A move of the space bar inside
     * the word being typed does not rebuild the strip; the chips stayed although their request had ended with the move ("Asking…" and
     * "Cancel" for ever, an answer that could not be inserted) or named a question that no longer stood before the cursor.
     */
    @JvmStatic fun afterSelectionUpdate(ime: LatinIME) {
        if (rowCursor == NO_ROW || rowCursor == ime.agentCommandCursor || lastRow?.view?.parent == null) return
        if (!ime.mHandler.hasPendingUpdateSuggestions()) ime.mHandler.postUpdateSuggestionStrip(SuggestedWords.INPUT_STYLE_TYPING)
    }

    /** The row for [chips] in the strip [parent]: the one of the last update when nothing visible changed, else a new one. */
    internal fun rowFor(parent: ViewGroup, chips: List<Chip>): HorizontalScrollView {
        rowCursor = NO_ROW
        return reusedRow(parent, chips)
            ?: (chipRow(parent, chips) as HorizontalScrollView).also { lastRow = Built(java.lang.ref.WeakReference(parent), colorsNow(), signature(chips), it) }
    }

    /**
     * Stage 64b (P8): the row of the last update, kept for the next one. What a strip update shows is often
     * the same as before (a second update for the same key, a cursor move that changes nothing visible): then
     * the views are not built again; only the taps are bound to the new chips, because what a tap does
     * (the command text it replaces, the cursor it was built for) belongs to this update. The row is the same
     * only for the same strip, the same colours and chips with the same labels, descriptions and kinds.
     */
    private class Built(val parent: java.lang.ref.WeakReference<ViewGroup>, val colors: Any?, val signature: String, val view: HorizontalScrollView)
    private var lastRow: Built? = null
    /** Rows built by [chipRow] for the strip since the process started (tests). */
    @Volatile internal var rowsBuilt = 0
        private set

    private fun colorsNow(): Any? = Settings.getValues()?.mColors

    private fun signature(chips: List<Chip>): String = buildString {
        for (chip in chips) append(chip.label).append('\u0000').append(chip.description).append('\u0000').append(chip.kind.ordinal).append('\u0001')
    }

    private fun reusedRow(parent: ViewGroup, chips: List<Chip>): HorizontalScrollView? {
        val last = lastRow ?: return null
        if (last.parent.get() !== parent || last.colors !== colorsNow() || last.signature != signature(chips)) return null
        val line = last.view.getChildAt(0) as? LinearLayout ?: return null
        if (line.childCount != chips.size) return null
        bindTaps(line, chips)
        return last.view
    }

    private fun safeTap(chip: Chip) {
        try {
            LockState.drop()
            chip.onTap()
        } catch (e: Throwable) {
            recordFailure(chip.source.ifEmpty { "chip" }, e)
        }
    }

    private fun bindTaps(line: LinearLayout, chips: List<Chip>) {
        chips.forEachIndexed { index, chip ->
            if (chip.kind != Chip.Kind.LOADING) line.getChildAt(index).setOnClickListener { safeTap(chip) }
        }
    }

    /**
     * Stage 42: the Enter key (soft key in `LatinIME.onEvent`, hardware key in
     * `KeyboardActionListenerImpl.onKeyDown`), before the engine sees it. Only a command that is before a plain
     * cursor and wants the key ([Command.onEnter]) takes it; otherwise false and Enter works as usual.
     */
    @JvmStatic fun onEnter(ime: LatinIME): Boolean {
        val position = ime.agentCommandCursor
        if (position < 0) return false
        val call = findAtCursor(ime, position) as? CommandCall ?: return false
        val command = commandNamed(active, call.name) ?: return false
        commandsDirty = true
        // the strip is rebuilt by the normal update after the command changed the field
        val handled = try {
            if (command.onEnter(host(ime, position, onRefresh = {}, onShow = { false }), call)) true
            else holdsEnterForQuestion(ime, call)
        } catch (e: Throwable) {
            recordFailure(command.name, e)
            false
        }
        if (handled) invalidateReadCache()
        return handled
    }

    /** Stage 59 (review): the text of the question, never an editor action; see [holdsEnterForQuestion]. */
    private var enterHintFor = Int.MIN_VALUE

    /**
     * Enter inside a typed `@ki` or `@translate` question (with an argument, before the plain cursor). If Enter
     * would run the field's editor action here (send, go, done, a custom label; decided by the same function the
     * engine uses, [InputTypeUtils.getImeOptionsActionIdFromEditorInfo], so both always agree), the key is taken:
     * the action is not performed and the question is never sent as a message. In a multi-line field the line
     * break is then entered through the engine's own text input ([LatinIME.onTextInput], which keeps its caches
     * and composing state consistent); in any other field nothing is inserted and a toast says why, once per
     * command. Without an editor action the engine inserts the line break itself, as before (false).
     */
    private fun holdsEnterForQuestion(ime: LatinIME, call: CommandCall): Boolean {
        val current = active ?: return false
        if (call.name !in current.aiNames || call.argument.isBlank()) return false
        val info = ime.currentInputEditorInfo ?: return false
        if (InputTypeUtils.getImeOptionsActionIdFromEditorInfo(info) == EditorInfo.IME_ACTION_NONE) return false
        val type = info.inputType
        val multiLine = type and android.text.InputType.TYPE_MASK_CLASS == android.text.InputType.TYPE_CLASS_TEXT &&
            type and (android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_IME_MULTI_LINE) != 0
        if (multiLine) { ime.onTextInput("\n"); return true }
        val key = longRun?.start ?: Int.MAX_VALUE
        if (enterHintFor != key) {
            enterHintFor = key
            android.widget.Toast.makeText(ime, R.string.agent_command_enter_blocked, android.widget.Toast.LENGTH_LONG).show()
        }
        return true
    }

    private fun buildChips(
        ime: LatinIME,
        position: Int,
        prefetchedBefore: CharSequence?,
        prefetchedReqLen: Int,
        prefetchedParsed: Boolean,
        prefetchedContext: CommandContext?,
        isLive: () -> Boolean,
        onRefresh: () -> Unit,
        onShow: (List<Chip>) -> Boolean,
    ): List<Chip>? {
        val curPos = if (prefetchedParsed) position else ime.agentCommandCursor
        val context = if (prefetchedParsed) prefetchedContext else findAtCursor(ime, curPos)
        if (context == null) {
            forgetIfDirty() // nothing a command found stays in memory once the command is gone
            if (curPos < 0) return null
        }
        val host = host(ime, curPos, onRefresh, onShow, prefetchedBefore, prefetchedReqLen, isLive)
        // stage 52: a command just ran here: "Undo" for a few seconds
        if (context == null) {
            val undo = try {
                tag(helium314.keyboard.agent.commands.CommandSystem.undoChips(host), "undo")
            } catch (e: Throwable) {
                recordFailure("undo", e)
                emptyList()
            }
            if (undo.isNotEmpty()) return undo
        }
        // stage 59: the running AI command is longer than its limit: say so instead of letting the chip vanish
        if (context == null && overflowing && !isBlocked(Settings.getValues(), ime.currentInputEditorInfo)) {
            val text = ime.getString(R.string.agent_command_ai_over_limit, CommandSyntax.MAX_AI_ARGUMENT)
            return tag(listOf(Chip(text, text, Chip.Kind.MUTED) { android.widget.Toast.makeText(ime, text, android.widget.Toast.LENGTH_LONG).show() }), "ai_limit")
        }
        // stage 41: no command, but a hint for a field with an unambiguous type (e-mail, phone, IBAN, decimal)
        if (context == null) {
            val format = TypingPerf.measure(TypingPerf.Hook.FORMAT_CHIPS) {
                try { tag(FormatGuardChips.stripChips(host), "format") } catch (e: Throwable) { recordFailure("format", e); emptyList() }
            }
            if (format.isNotEmpty()) return format
        }
        // stage 45: no command, but the field asks for something or cue words announce a fresh clip or own data
        if (context == null) {
            val field = TypingPerf.measure(TypingPerf.Hook.FIELD_CHIPS) {
                try { tag(FieldSuggestionChips.stripChips(host), "field") } catch (e: Throwable) { recordFailure("field", e); emptyList() }
            }
            if (field.isNotEmpty()) return field
        }
        // stage 46: no command, but the memory has a sure rest of a phrase, a fitting snippet or an abbreviation offer
        if (context == null) {
            val memory = TypingPerf.measure(TypingPerf.Hook.MEMORY_CHIPS) {
                try { tag(MemoryChips.stripChips(host), "memory") } catch (e: Throwable) { recordFailure("memory", e); emptyList() }
            }
            if (memory.isNotEmpty()) return memory
        }
        // stage 25a: no command, but two typed emojis with a mix
        if (context == null) {
            val mixBefore = host.textBeforeCursor(helium314.keyboard.agent.commands.EmojiMixCommand.LOOKBACK)
            return try {
                tag(helium314.keyboard.agent.commands.EmojiMixCommand.stripChips(host, mixBefore), "mix")
            } catch (e: Throwable) {
                recordFailure("mix", e)
                emptyList()
            }.ifEmpty { null }
        }
        return chipsFor(context, host)
    }

    /** The real host for chips built (or the Enter key pressed) at the cursor [position]. */
    private fun host(
        ime: LatinIME,
        position: Int,
        onRefresh: () -> Unit,
        onShow: (List<Chip>) -> Boolean,
        prefetchedBefore: CharSequence? = null,
        prefetchedReqLen: Int = 0,
        isLive: () -> Boolean = { true },
    ): Host =
        object : Host {
            override val context: Context get() = ime
            override val editorInfo: EditorInfo? get() = ime.currentInputEditorInfo
            override val language: String get() = Settings.getValues()?.mLocale?.language.orEmpty()
            override fun replace(command: CommandContext, replacement: String): Boolean =
                replaceOutcome(command, replacement) == ApplyOutcome.SUBMITTED
            override fun replaceOutcome(command: CommandContext, replacement: String): ApplyOutcome {
                val outcome = ime.replaceCommandText(command.text, replacement, position)
                invalidateReadCache()
                if (outcome == ApplyOutcome.REJECTED)
                    android.widget.Toast.makeText(ime, R.string.agent_command_expired, android.widget.Toast.LENGTH_SHORT).show()
                return outcome
            }
            override fun openCalculator(command: CommandCall) =
                ime.agentEditorController.openCalculator(command.argument, command.text, position)
            override val canOpenCalculator: Boolean get() = ime.agentEditorController.canOpenCalculator
            override val cursor: Int get() = position
            override fun refresh() { invalidateReadCache(); onRefresh() }
            override fun textBeforeCursor(length: Int): CharSequence? {
                if (!isLive() && prefetchedBefore != null && length <= prefetchedReqLen) {
                    return when {
                        length <= 0 -> ""
                        prefetchedBefore.length <= length -> prefetchedBefore
                        else -> prefetchedBefore.subSequence(prefetchedBefore.length - length, prefetchedBefore.length)
                    }
                }
                return ime.getAgentTextBeforeCursor(length)
            }
            // these two ask the app directly, not through RichInputConnection: counted here (stage 64)
            override fun editorTextBeforeCursor(length: Int): CharSequence? { TypingPerf.app(); return ime.currentInputConnection?.getTextBeforeCursor(length, 0) }
            override fun textAfterCursor(length: Int): CharSequence? { TypingPerf.app(); return ime.currentInputConnection?.getTextAfterCursor(length, 0) }
            // e.g. after reading the screen: only while the strip still shows this command at this cursor
            override fun showChips(chips: List<Chip>): Boolean = ime.agentCommandCursor == position && onShow(chips)
            override fun openWorkflow(workflowId: String) = ime.agentEditorController.openWorkflow(workflowId)
            override val aiProvider: String? get() = ime.agentEditorController.commandProviderName
            // the chips built last for this request are the ones its answer updates
            override fun aiRequest(command: CommandCall) =
                ime.agentEditorController.commandRequest(command.text, position)?.also { it.onChange = onRefresh }
            override fun sendAi(command: CommandCall, request: String, action: dev.agentkeyboard.core.AiTextAction) =
                ime.agentEditorController.sendCommandRequest(request, command.text, position, action, onRefresh)
            override fun dropAi(command: CommandCall) { ime.agentEditorController.dropCommandRequest(command.text, position) }
            override fun insertAi(command: CommandCall) = ime.agentEditorController.insertCommandAnswer(command.text, position)
            override fun aiDetails(command: CommandCall) = ime.agentEditorController.openCommandRequestDetails(command.text, position)
            // called after the command is gone, so the new keyboard starts on the changed field
            override fun switchSubtype(subtype: android.view.inputmethod.InputMethodSubtype): Boolean {
                ime.switchToSubtypeByCommand(subtype)
                return true
            }
            override val currentSubtype: android.view.inputmethod.InputMethodSubtype?
                get() = runCatching { helium314.keyboard.latin.RichInputMethodManager.getInstance().currentSubtype.rawSubtype }.getOrNull()
            override fun moveCursorBack(count: Int) = ime.moveAgentCursorBack(count)
            override val canReplaceNow: Boolean get() = ime.canReplaceAgentCommand()
            // the paste path of the clipboard view (also phone and number fields), only at the cursor the chips were built for
            override fun insertAtCursor(text: String, privateText: Boolean): Boolean {
                if (text.isEmpty() || !ime.canReplaceAgentCommand() || ime.agentCommandCursor != position) return false
                val taken = if (privateText) ime.onPrivateTextInput(text) // never composed or learned (review B4)
                else { ime.onTextInput(text); ime.agentFieldTook(text) } // the owner's own text, like a paste from the clipboard history
                invalidateReadCache()
                return taken
            }
            // stage 46: the suggestions InputLogic holds for the strip, picked through the normal path
            override fun predictions(max: Int): List<String> {
                val words = ime.agentEditorController.suggestedWords
                if (!words.isPrediction) return emptyList()
                return (0 until words.size()).map { words.getInfo(it) }
                    .filter { !it.isKindOf(helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo.KIND_TYPED) && it.mWord.isNotBlank() }
                    .map { it.mWord }.distinct().take(max)
            }
            override fun pickPrediction(word: String): Boolean {
                if (!ime.canReplaceAgentCommand() || ime.agentCommandCursor != position) return false
                val words = ime.agentEditorController.suggestedWords
                // review N3: still predictions at tap time, never the suggestions of a word being typed
                if (!words.isPrediction) return false
                val info = (0 until words.size()).map { words.getInfo(it) }.firstOrNull { it.mWord == word } ?: return false
                ime.pickSuggestionManually(info)
                return true
            }
            override fun isKnownWord(word: String) = ime.agentEditorController.isKnownWord(word)
            override fun markPrivate(text: String) = ime.markAgentPrivateText(text)
        }

    /** Name candidates complete the name; a complete command asks the command. */
    fun chipsFor(context: CommandContext, host: Host): List<Chip> {
        commandsDirty = true
        return when (context) {
            // stage 52: "@?" lists the areas of the unified command system
            is CommandNames -> if (context.typed == CommandSyntax.HELP) {
                try {
                    tag(helium314.keyboard.agent.commands.CommandSystem.helpChips(host, context), "help")
                } catch (e: Throwable) {
                    recordFailure("help", e)
                    emptyList()
                }
            } else tag(context.candidates.map { name ->
                val word = "${context.prefix}$name"
                Chip(word, host.context.getString(R.string.agent_command_complete, word)) { host.replace(context, "$word ") }
            }, "complete")
            is CommandCall -> commandNamed(active, context.name)?.let { command ->
                val own = try {
                    tag(command.chips(host, context), command.name)
                } catch (e: Throwable) {
                    recordFailure(command.name, e)
                    emptyList()
                }
                if (context.argument.isNotBlank()) own else own + templateChips(command, context, host)
            }.orEmpty()
        }
    }

    /**
     * The templates of [command] for a call without argument: a tap replaces the typed command
     * (e.g. "@zeichen" or "@zeichen ") by "@zeichen pfeile" in one commit, nothing else.
     */
    internal fun templateChips(command: Command, call: CommandCall, host: Host): List<Chip> {
        // like the commands themselves: nothing in a protected field (find() already refuses those)
        if (isBlocked(Settings.getValues(), host.editorInfo)) return emptyList()
        val templates = try {
            command.templates(host)
        } catch (e: Throwable) {
            recordFailure(command.name, e)
            emptyList()
        }
        return tag(templates.map { template ->
            Chip(template.label, host.context.getString(R.string.agent_command_template, template.label), Chip.Kind.TEMPLATE) {
                host.replace(call, "${call.prefix}${command.name} ${template.text}")
            }
        }, command.name)
    }

    /** The background of a chip in the strip (stage 52: the command colours are chosen for it). */
    fun chipBackground(): Int {
        val colors = Settings.getValues()?.mColors ?: return 0xFF191919.toInt()
        helium314.keyboard.keyboard.BlockStyle.paletteOf(colors)?.let { return it.key } // stage 115c: chips are stones
        return if (FlatStyle.isActive(colors)) 0xFF191919.toInt() else colors.get(ColorType.KEY_BACKGROUND)
    }

    /** The fill of a chip that is not a template: a muted one at half the strength. */
    internal fun chipFill(chipColor: Int = chipBackground(), muted: Boolean) =
        if (muted) ColorUtils.setAlphaComponent(chipColor, Color.alpha(chipColor) / 2) else chipColor

    internal fun chipRow(parent: ViewGroup, chips: List<Chip>): View {
        rowsBuilt++
        val context = parent.context
        val colors = Settings.getValues().mColors
        val flat = FlatStyle.isActive(colors)
        val block = helium314.keyboard.keyboard.BlockStyle.paletteOf(colors)
        val chipColor = chipBackground()
        val textColor = if (block != null) block.ink else if (flat) FlatStyle.LABEL else colors.get(ColorType.KEY_TEXT)
        fun dp(value: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics).toInt()
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isBaselineAligned = false // two-line labels must not move down (P35)
            setPadding(dp(4f), 0, dp(4f), 0)
            id = R.id.agent_command_chips
        }
        val accent = if (block != null) block.lit else if (flat) FlatStyle.ACCENT else colors.get(ColorType.ACTION_KEY_BACKGROUND)
        for (chip in chips) {
            val muted = chip.kind == Chip.Kind.MUTED
            val template = chip.kind == Chip.Kind.TEMPLATE
            val label = TextView(context).apply {
                text = chip.label
                setSingleLine()
                ellipsize = TextUtils.TruncateAt.END
                // an answer is as wide as its (already shortened) label: the row scrolls instead
                maxWidth = if (chip.kind == Chip.Kind.RESULT) Int.MAX_VALUE else context.resources.displayMetrics.widthPixels * 2 / 3
                setTextColor(if (muted) ColorUtils.setAlphaComponent(textColor, 0x99)
                    else if (template) ColorUtils.setAlphaComponent(textColor, 0xCC) else textColor)
                setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
                if (block != null) typeface = helium314.keyboard.keyboard.BlockStyle.textTypeface()
                else if (flat) typeface = FlatStyle.labelTypeface
                gravity = Gravity.START or Gravity.CENTER_VERTICAL // centred single lines do not draw in render tests (P40)
            }
            val view: View = if (chip.kind == Chip.Kind.LOADING) LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isBaselineAligned = false
                addView(LoadingDotsView(context, accent), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8f) })
                addView(label, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
            } else label
            view.apply {
                contentDescription = chip.description
                setPadding(dp(14f), 0, dp(14f), 0)
                background = GradientDrawable().apply {
                    cornerRadius = dp(17f).toFloat()
                    // a template is outlined, so it stands apart from results and actions
                    if (template) {
                        setColor(Color.TRANSPARENT)
                        setStroke(dp(1f), ColorUtils.setAlphaComponent(textColor, 0x66))
                    } else setColor(chipFill(chipColor, muted))
                }
                if (chip.kind != Chip.Kind.LOADING) {
                    isClickable = true
                    isFocusable = true
                    // stage 64b: what a tap inserts is checked against the lock state asked now, not the cached one
                    setOnClickListener { safeTap(chip) }
                }
            }
            row.addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34f)).apply { marginEnd = dp(6f) })
        }
        return HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }
}

/** `@math` (stage 24b): a chip with the result of a typed calculation and one that opens the calculator. */
object MathCommand : KeyboardCommands.Command {
    override val name = "math"

    override fun description(context: Context) = context.getString(R.string.agent_command_math, KeyboardCommands.prefix(context).toString())

    fun storedStyle(context: Context) = runCatching {
        MathExpression.Style.valueOf(context.prefs().getString(AgentPreferences.CALCULATOR_STYLE, null) ?: "EQUATION")
    }.getOrDefault(MathExpression.Style.EQUATION)

    override fun chips(host: KeyboardCommands.Host, call: CommandCall): List<KeyboardCommands.Chip> {
        val chips = mutableListOf<KeyboardCommands.Chip>()
        val outcome = if (call.argument.isBlank()) null else MathExpression.evaluate(call.argument) as? MathExpression.Value
        if (outcome != null) {
            val text = MathExpression.format(outcome, storedStyle(host.context), MathExpression.Locale.forLanguage(host.language))
            chips += KeyboardCommands.Chip(text, host.context.getString(R.string.agent_command_math_insert, text)) { host.replace(call, text) }
        }
        // without a calculator to open, the command text stays
        if (host.canOpenCalculator) chips += KeyboardCommands.Chip(host.context.getString(R.string.agent_command_math_open)) {
            // the field stays unchanged until "Insert" replaces the command by the result
            if (host.canOpenCalculator) host.openCalculator(call)
        }
        return chips
    }

    /** Characters that are not on the letter keys: tapped, the user types the number after them. */
    override fun templates(host: KeyboardCommands.Host) = listOf(KeyboardCommands.Template("√"), KeyboardCommands.Template("π"))
}
