// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

object AgentPreferences {
    /** Opt-in wheel on space hold from before the per-gesture settings; read only while [SpaceGesture.HOLD] has no own value. */
    const val SPACE_LONG_PRESS = "agent_space_long_press"
    const val OPEN_AI_SETTINGS = "agent_open_ai_settings"
    /** Intent extra: one of [SETTINGS_DESTINATIONS], opened instead of the settings start page. */
    const val OPEN_SETTINGS_DESTINATION = "agent_open_settings_destination"
    /** The commands page (SettingsDestination.AgentCommands), opened by commands to ask for permissions or services. */
    const val COMMANDS_DESTINATION = "agent_commands"
    /** The Updates page (SettingsDestination.AgentUpdates), opened by the update notification. */
    const val UPDATES_DESTINATION = "agent_updates"
    /** Own shortcuts and places (SettingsDestination.AgentSnippets). */
    const val SNIPPETS_DESTINATION = "agent_snippets"
    /** Groups of the settings page of the bar (stage 134). */
    const val BAR_DESTINATION = "area_bar/bar"
    const val CLIPBOARD_DESTINATION = "area_bar/clipboard"
    /** The AI provider and its key on the page of the AI. */
    const val PROVIDER_DESTINATION = "area_ai/provider"
    /** Rows of the dictation there (stage 135): the permission and the speech packs. */
    const val MICROPHONE_DESTINATION = "area_ai/dictation_microphone"
    const val SPEECH_PACK_DESTINATION = "area_ai/dictation_pack"
    val SETTINGS_DESTINATIONS = setOf(BAR_DESTINATION, CLIPBOARD_DESTINATION, "area_look", COMMANDS_DESTINATION, SNIPPETS_DESTINATION,
        MICROPHONE_DESTINATION, SPEECH_PACK_DESTINATION,
        "agent_workflows", // stage 24f
        UPDATES_DESTINATION,
        "languages", // stage 24g: @lang with only one enabled language
        "agent_symbols", // stage 27: "Nicht erkannt" opens the own drawn symbols
        MY_DATA_DESTINATION) // stage 45: "Meine Daten" from the vault
    /** Keeps what was learned but adds nothing new. Different from switching learning off, which deletes. */
    const val LEARNING_PAUSED = "agent_learning_paused"
    /** Never replace a known word automatically (default off: known words may still be corrected when clearly wrong). */
    const val AUTOCORRECT_KEEP_VALID_WORDS = "agent_autocorrect_keep_valid_words"
    const val AUTOCORRECT_SENTENCE_CONTEXT = "agent_autocorrect_sentence_context"
    /** Stage 104: a word of the sentence is corrected once the rest of the sentence shows it is wrong (default on). */
    const val AUTOCORRECT_RETRO_REPAIR = "agent_autocorrect_retro_repair"
    /** Stage 105: missing commas before subordinate clauses and the mark at the end of a line are added (default on). */
    const val AUTO_PUNCTUATION = "agent_auto_punctuation"
    /** Stage 75: a very common short word typed with two letters swapped ("idr" -> "dir") is corrected (default on). */
    const val AUTOCORRECT_SWAPPED_LETTERS = "agent_autocorrect_swapped_letters"
    /** Never replace a known word by one that differs only by an umlaut, e.g. mochte/möchte (default on). */
    const val AUTOCORRECT_KEEP_UMLAUT_VARIANTS = "agent_autocorrect_keep_umlaut_variants"
    /** Opt-in: remember corrections undone with backspace and never apply them again. */
    const val AUTOCORRECT_REMEMBER_REJECTED = "agent_autocorrect_remember_rejected"
    /** Opt-in: learn own typos from words picked in the suggestion strip (stage 20b). */
    const val AUTOCORRECT_LEARN_TYPOS = "agent_autocorrect_learn_typos"
    /** Reversible: context-boosted tap-typing ranking, OOV prefix recovery, and smart typo recovery (default off). */
    const val AUTOCORRECT_ENHANCED_RANKING = "agent_autocorrect_enhanced_ranking"
    /** Reversible: instant 0ms live word state in the strip while deleting / backing into a previous word (default off). */
    const val REACTIVE_DELETE_LIVE_WORD = "agent_reactive_delete_live_word"
    /** Reversible: pill highlight on the active autocorrect candidate and clearer slot hierarchy in the strip (default on). */
    const val REACTIVE_STRIP_HIGHLIGHT = "agent_reactive_strip_highlight"
    /** Reversible: compact one-tap revert chip in the strip after autocorrect or retro-correction (default on). */
    const val REACTIVE_CORRECTION_UNDO_CHIP = "agent_reactive_correction_undo_chip"
    /** Reversible: corrects typos toward the own slang words of the memory; does nothing without [MEMORY] (default on). */
    const val AUTOCORRECT_SLANG_LEARNING = "agent_autocorrect_slang_learning"
    /** Reversible: Gboard-style emoji ranking (up to 5 emojis, recency boost, phrase-to-emoji) (default off). */
    const val REACTIVE_EMOJI_RANKING = "agent_reactive_emoji_ranking"
    /** Reversible: one-tap email domain chips on '@' (default on). Password fields are recognised whether it is on or not. */
    const val SMART_FIELD_DETECTION = "agent_smart_field_detection"
    /** Reversible: built-in DE/EN bigram predictions, ambiguity margin check, and merged-word split recovery (default on). */
    const val SMART_BIGRAM_PREDICTIONS = "agent_smart_bigram_predictions"
    /** Opt-in: personal hit boxes for letter keys (stage 22). */
    const val ADAPT_TOUCH = "agent_adapt_touch"
    /**
     * Stage 87: the space bar cursor and the delete slider as a trackpad (boolean, default true). Off is "Wie bisher": 10 dp per
     * character, left/right only. The space bar only becomes a trackpad where its sideways swipes move the cursor.
     */
    const val CURSOR_TRACKPAD = "agent_cursor_trackpad"
    /** Stage 87: magnetism of the trackpad at word edges, 0..100 percent (int, default [CURSOR_MAGNETISM_DEFAULT]). */
    const val CURSOR_MAGNETISM = "agent_cursor_magnetism"
    const val CURSOR_MAGNETISM_DEFAULT = 35
    /** Stage 133: bars for the words around the cursor on the rail of a swipe (boolean, default true). Lengths only, never in a password field. */
    const val SWIPE_WORDS = "agent_swipe_words"
    /** Opt-in on top of [ADAPT_TOUCH]: short-term layer and scene profiles of the hit zones (stage 50). */
    const val ADAPT_TOUCH_DYNAMIC = "agent_adapt_touch_dynamic"
    const val SCREENSHOT_CHIP = "agent_screenshot_chip"
    /** Stage 61: packages whose text fields get suggestions, autocorrect and sentence capitals although the app forbids them (string set, default Instagram). */
    const val FORCED_CORRECTION_APPS = "agent_forced_correction_apps"
    /** Stage 41: hint chips for e-mail, phone, IBAN and decimal fields (default on). */
    const val FORMAT_GUARD = "agent_format_guard"
    /** Stage 45: field and context suggestions in the strip (default on; "Meine Daten" starts empty). */
    const val FIELD_SUGGESTIONS = "agent_field_suggestions"
    /**
     * Stage 85: the tools of the fixed bar in `NAME:true|NAME:false` form (enabled entries in bar order, at most 8).
     * Missing for a user who never edited the bar: it is then derived from the old toolbar preferences and not written.
     */
    const val BAR_TOOLS = "agent_bar_tools"
    /**
     * Stage 85: the mode "toolbar keys and suggestions" shows the fixed bar (default on). Off brings back the expandable bar of
     * before (arrow, scrolling toolbar, pinned keys, in the flat style the menu), as a way back until the new bar has been seen on a device.
     */
    const val FIXED_BAR = "agent_fixed_bar"
    /**
     * Stage 106 (owner: "Standardmäßig auf aus. Ich brauche das alles nicht in der Zwischenablage."): the row of tools above the
     * clipboard history (default off). Off: no row and no room for it; the chosen keys (`Settings.PREF_CLIPBOARD_TOOLBAR_KEYS`) stay
     * stored and count again when it is switched on. See [clipboardToolbarShown].
     */
    const val CLIPBOARD_TOOLBAR = "agent_clipboard_toolbar"
    const val CLIPBOARD_TOOLBAR_DEFAULT = false

    @JvmStatic
    fun clipboardToolbarShown(prefs: android.content.SharedPreferences) = prefs.getBoolean(CLIPBOARD_TOOLBAR, CLIPBOARD_TOOLBAR_DEFAULT)
    /** Stage 82: copy, cut, paste and delete chips in the strip while text is selected (default on). */
    const val SELECTION_CHIPS = "agent_selection_chips_on"
    /** Stage 40: Smart Paste chips with the clipboard pill and in the clipboard history (default on). */
    const val SMART_PASTE = "agent_smart_paste"
    /** The page "Meine Daten & Vorschläge" (SettingsDestination.AgentMyData), opened from the vault. */
    const val MY_DATA_DESTINATION = "agent_my_data"
    /** Stage 46: the memory learns phrases, own words and abbreviations from typed words (opt-in, default off). */
    const val MEMORY = "agent_memory"
    /** Stage 46: a fitting snippet as a chip while typing (default on; learns nothing, works without [MEMORY]). */
    const val MEMORY_SNIPPETS = "agent_memory_snippets"
    /** Typed commands like "@math" (stage 24, default on). */
    const val COMMANDS = "agent_commands"
    /** One character from CommandSyntax.ALLOWED_PREFIXES. */
    const val COMMAND_PREFIX = "agent_command_prefix"
    /** Names of switched-off commands. */
    const val COMMANDS_DISABLED = "agent_commands_disabled"
    /** Last output format of the calculator, a MathExpression.Style name. */
    const val CALCULATOR_STYLE = "agent_calculator_style"
    /** Stage 53: last art style of the character art window (an ArtStyle name), no content. */
    const val CHAR_ART_STYLE = "agent_char_art_style"
    /** Stage 53: the width chosen per target app, key + lower-case TargetApp name, an Int. */
    const val CHAR_ART_WIDTH_PREFIX = "agent_char_art_width_"
    /** Stage 27: drawn symbols instead of gesture typing (default off). */
    const val SYMBOL_DRAWING = "agent_symbol_drawing"
    /** Stage 132: the emoji page is higher than the keyboard and shows more rows (default off, switched on the page itself). */
    const val EMOJI_OVERVIEW = "agent_emoji_overview"
    /** Stage 36: a picked alternative keeps the drawing as a personal template (learning, default off). */
    const val SYMBOL_LEARNING = "agent_symbol_learning"
    /** privateImeOptions of the calibration field in the settings: the keyboard records touches there. */
    const val TOUCH_CALIBRATION_FIELD = "dev.personal.agentkeyboard.touchCalibration"
    /**
     * privateImeOptions of own settings fields whose text is never learned ("Meine Daten", review of
     * stage 45): InputAttributes counts them as no-learning fields, i.e. incognito.
     */
    const val NO_LEARNING_FIELD = "dev.personal.agentkeyboard.noLearning"
}
