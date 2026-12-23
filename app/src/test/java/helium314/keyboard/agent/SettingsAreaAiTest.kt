// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.os.UserManager
import android.view.WindowManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import dev.agentkeyboard.core.BuiltinAction
import dev.agentkeyboard.core.LocalTextAction
import dev.agentkeyboard.core.TranslationLanguage
import dev.agentkeyboard.core.WorkflowDefinition
import dev.agentkeyboard.core.WorkflowInput
import dev.agentkeyboard.core.WorkflowProvider
import dev.agentkeyboard.core.WorkflowStep
import dev.agentkeyboard.core.WritingTone
import dev.agentkeyboard.core.SkillBinding
import helium314.keyboard.agent.providers.CloudProviders
import helium314.keyboard.agent.security.AesGcmSecretCipher
import helium314.keyboard.agent.security.CredentialSlot
import helium314.keyboard.agent.security.EncryptedCredentialStore
import helium314.keyboard.agent.security.credentialContext
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.addPinnedKey
import helium314.keyboard.latin.utils.getPinnedToolbarKeys
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.screens.AgentAiScreen
import helium314.keyboard.settings.screens.CHOICE_TAG
import helium314.keyboard.settings.screens.PLAN_ROW_TAG
import helium314.keyboard.settings.screens.PROVIDER_TAG
import helium314.keyboard.settings.screens.SKILL_PIN_TAG
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.dictationAvailable
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.crypto.KeyGenerator
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The area page "KI & Automationen" (stage 38g, in groups since stage 134) on the real provider, key, skill, workflow and dictation state. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h2400dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsAreaAiTest : SettingsPageTest(SettingsArea.AI) {
    private val keyguard get() = shadowOf(app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager)
    private val credentials get() = File(credentialContext(app).noBackupFilesDir, "agent_credentials")
    private val aesKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val secret = "sk-offline-test-SECRET-4711"
    private val realCheck = dictationAvailable

    @Before fun unlockedAndEmpty() {
        keyguard.setKeyguardLocked(false)
        shadowOf(app.getSystemService(Context.USER_SERVICE) as UserManager).setUserUnlocked(true)
        for (name in listOf("agent_skill_keys.json", "agent_workflows.json")) {
            val file = File(credentialContext(app).noBackupFilesDir, name)
            file.delete(); File(file.path + ".bak").delete()
        }
        credentials.listFiles()?.forEach { it.delete() }
        credentialContext(app).getSharedPreferences("agent_models", Context.MODE_PRIVATE).edit().clear().commit()
        shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)
    }

    @After fun reset() {
        keyguard.setKeyguardLocked(false)
        credentials.listFiles()?.forEach { it.delete() }
        dictationAvailable = realCheck
    }

    private fun provider(id: String) = compose.onNodeWithTag(CHOICE_TAG + PROVIDER_TAG + id)
    private fun chooseProvider(id: String) = press(CHOICE_TAG + PROVIDER_TAG + id)
    /** The values that come from files stand there a moment later. */
    private fun waitForRow(id: String, text: String) = compose.waitUntil(10_000) {
        row(id).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }
    }
    private fun secure() = compose.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

    private fun workflow(name: String) = WorkflowDefinition(UUID.randomUUID().toString(), 1, name,
        listOf(WorkflowStep.Local("first", WorkflowInput.Selection, LocalTextAction.UPPERCASE)))

    /** Every text, editable text and description of the page, merged and unmerged. */
    private fun allTexts(): List<String> = listOf(false, true).flatMap { unmerged ->
        compose.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = unmerged).fetchSemanticsNodes().flatMap { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                listOfNotNull(node.config.getOrNull(SemanticsProperties.EditableText)?.text) +
                listOfNotNull(node.config.getOrNull(SemanticsProperties.StateDescription)) +
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        }
    }

    @Test fun showsTheTextsOfTheConcept() {
        page()
        assertShows("KI & Automationen", "Nur mit deinem eigenen Schlüssel – nichts geht ohne deinen Tipp raus.", "Anbieter und Schlüssel", "Skill-Tasten",
            "Workflows", "Diktat", "Auftragsstatus", "Letzte 20 Läufe")
        // like the pages it opens: no screenshots while it is shown
        assertTrue(secure())
        open("provider")
        waitForRow(SettingsDestination.AgentAi, "Keiner")
        assertShows("Anbieter", "Schlüssel", "Modell")
        open("skills", seldom = true)
        assertShows("Taste 1", "Taste 2", "Taste 3", "In der Leiste zeigen", "Übersetzen nach", "Für @translate und die Skill-Tasten", "Tonfall", "Beim Umformulieren",
            "Belegung als Datei", "Sichern und laden")
        open("workflows", seldom = true)
        assertShows("Meine Workflows", "Mehrere Schritte mit einem Tipp", "Neuer Workflow", "Import und Export", "Workflows als Datei", "Noch keine")
        open("dictation")
        assertShows("Auf dem Gerät", "Deine Stimme verlässt das Telefon nicht", "Mikrofon", "Hört nur zu, während du diktierst")
        assertTrue(!hasRow("dictation_pack"), "Android 9 can load no speech pack")
        open("runs")
        assertShows("Letzte Läufe", "Was fertig ist, wartet oder gescheitert ist")
    }

    @Test fun providerSegmentsMapToTheRealPreferenceBothWays() {
        ModelSettings(app).setProvider(WorkflowProvider.CLAUDE)
        ModelSettings(app).setModel(WorkflowProvider.OPENAI, "gpt-own-model")
        page()
        open("provider")
        provider("claude").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).assertIsSelected()
        provider("openai").assertIsNotSelected(); provider("gemini").assertIsNotSelected()
        // the row below names the real model id of the provider that is chosen, Gemini has no default
        row("ai_model").assert(says(ModelSettings.DEFAULT_ANTHROPIC_MODEL))
        // writing: a tap stores the provider the keyboard's AI actions use
        chooseProvider("gemini")
        assertEquals(WorkflowProvider.GEMINI, ModelSettings(app).provider)
        provider("gemini").assertIsSelected(); provider("claude").assertIsNotSelected()
        row("ai_model").assert(says("Keines gewählt"))
        chooseProvider("openai")
        assertEquals(WorkflowProvider.OPENAI, ModelSettings(app).provider)
        row("ai_model").assert(says("gpt-own-model"))
        assertSummary("provider", CloudProviders.displayName(WorkflowProvider.OPENAI))
        // the model ids are not touched by choosing a provider
        assertEquals("gpt-own-model", ModelSettings(app).model(WorkflowProvider.OPENAI))
        assertEquals(ModelSettings.DEFAULT_ANTHROPIC_MODEL, ModelSettings(app).model(WorkflowProvider.CLAUDE))
        click("ai_model")
        assertEquals(listOf(SettingsDestination.AgentAi), routes)
    }

    @Test fun keyStatusFollowsTheProviderAndNeverShowsTheKey() {
        EncryptedCredentialStore(app, AesGcmSecretCipher { aesKey }).save(CredentialSlot.OPENAI, secret.toCharArray())
        page()
        open("provider")
        chooseProvider("openai")
        waitForRow(SettingsDestination.AgentAi, "Gespeichert")
        assertTrue(allTexts().none { secret in it || it.contains("SECRET") }, "the key must never appear")
        // another provider has its own slot
        chooseProvider("claude")
        waitForRow(SettingsDestination.AgentAi, "Keiner")
        chooseProvider("openai")
        waitForRow(SettingsDestination.AgentAi, "Gespeichert")
        assertTrue(allTexts().none { secret in it || it.contains("SECRET") }, "the key must never appear")
        // the key itself is still where it was, and unchanged
        EncryptedCredentialStore(app, AesGcmSecretCipher { aesKey }).read(CredentialSlot.OPENAI)!!.use { assertEquals(secret, it.value()) }
        // the row opens the page with the key entry
        click(SettingsDestination.AgentAi)
        assertEquals(listOf(SettingsDestination.AgentAi), routes)
    }

    @Test fun aLockedDeviceOpensNoProtectedStorage() {
        ModelSettings(app).setProvider(WorkflowProvider.CLAUDE)
        ModelSettings(app).setModel(WorkflowProvider.CLAUDE, "claude-own-model")
        SkillBindingStore(app).set(SkillBinding(1, "Geheime Taste", BuiltinAction.CORRECT))
        keyguard.setKeyguardLocked(true)
        page()
        val needs = "Erst das Gerät entsperren"
        assertSummary("provider", needs)
        open("provider")
        listOf("ai_provider", "ai_model", SettingsDestination.AgentAi).forEach { row(it).assert(says(needs)) }
        CloudProviders.SUPPORTED.forEach { provider(it.id).assertIsNotEnabled().assertIsNotSelected() }
        open("skills", seldom = true)
        listOf("skill_1", "skill_2", "skill_3", "ai_language", "ai_tone", SettingsDestination.AgentSkills).forEach { assertNeeds(it, needs) }
        assertUsable("skills_in_bar") // a setting of the bar, not of the protected storage
        open("workflows", seldom = true)
        listOf(SettingsDestination.AgentWorkflows, "workflow_new", "workflow_file").forEach { assertNeeds(it, needs) }
        open("runs")
        assertNeeds(SettingsDestination.AgentRuns, needs)
        assertTrue(allTexts().none { "claude-own-model" in it || "Geheime Taste" in it })
        assertTrue(secure())
        // after unlocking, the next resume shows them
        keyguard.setKeyguardLocked(false)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        open("provider")
        provider("claude").assertIsEnabled().assertIsSelected()
        row("ai_model").assert(says("claude-own-model"))
    }

    @Test fun skillRowsShowTheRealNamesAndOpenTheSkillPage() {
        val workflows = WorkflowStore(app)
        val mail = workflow("Mail")
        workflows.save(mail, expectedGeneration = workflows.snapshot().generation)
        val skills = SkillBindingStore(app)
        skills.set(SkillBinding(1, "Korrigieren", BuiltinAction.CORRECT))
        skills.set(SkillBinding(2, "", BuiltinAction.NONE))
        skills.set(SkillBinding(3, "Workflow „Mail“", BuiltinAction.WORKFLOW, mail.id))
        page()
        open("skills", seldom = true)
        waitForRow("skill_1", "Korrigieren")
        // an empty slot shows what the skill page shows for it
        row("skill_2").assert(says("Nicht belegt"))
        row("skill_3").assert(says("Workflow „Mail“"))
        assertSummary("skills", "2 von 3 belegt")
        val ids = listOf("skill_1", "skill_2", "skill_3", SettingsDestination.AgentSkills)
        ids.forEach(::click)
        assertEquals(List(ids.size) { SettingsDestination.AgentSkills }, routes)
    }

    @Test fun theSkillKeysInTheBar() {
        addPinnedKey(prefs, ToolbarKey.SKILL_1)
        addPinnedKey(prefs, ToolbarKey.SKILL_3)
        page()
        open("skills")
        row("skills_in_bar").assert(says("2 von 3"))
        click("skills_in_bar")
        press(SKILL_PIN_TAG + 2)
        press(SKILL_PIN_TAG + 3)
        val pinned = getPinnedToolbarKeys(prefs)
        assertTrue(ToolbarKey.SKILL_1 in pinned && ToolbarKey.SKILL_2 in pinned && ToolbarKey.SKILL_3 !in pinned, "$pinned")
        row("skills_in_bar").assert(says("2 von 3"))
        // a bar without words shows no pinned key: the row says so and can be used all the same
        val hidden = app.getString(R.string.plan_needs_bar_words)
        assertTrue(!shows(hidden))
        for (mode in listOf(ToolbarMode.TOOLBAR_KEYS, ToolbarMode.HIDDEN)) {
            prefs.edit().putString(Settings.PREF_TOOLBAR_MODE, mode.name).commit(); compose.waitForIdle()
            row("skills_in_bar").assert(says(hidden))
            assertUsable("skills_in_bar")
        }
    }

    @Test fun damagedFilesAreCalledUnreadable() {
        for (name in listOf("agent_skill_keys.json", "agent_workflows.json"))
            File(credentialContext(app).noBackupFilesDir, name).apply { parentFile?.mkdirs() }.writeText("{ broken")
        page()
        open("skills")
        for (slot in 1..3) waitForRow("skill_$slot", "Nicht lesbar")
        assertSummary("skills", "Nicht lesbar")
        open("workflows")
        waitForRow(SettingsDestination.AgentWorkflows, "Nicht lesbar")
        assertSummary("workflows", "Nicht lesbar")
    }

    @Test fun textsAndWorkflowsShowTheRealValues() {
        val models = ModelSettings(app)
        models.setTranslationLanguage(TranslationLanguage.FRENCH)
        models.setWritingTone(WritingTone.FRIENDLY)
        val workflows = WorkflowStore(app)
        workflows.save(workflow("Eins"), expectedGeneration = workflows.snapshot().generation)
        workflows.save(workflow("Zwei"), expectedGeneration = workflows.snapshot().generation)
        page()
        fun name(language: TranslationLanguage) = Locale.forLanguageTag(language.code).getDisplayLanguage(Locale.getDefault())
        open("skills")
        row("ai_language").assert(says(name(TranslationLanguage.FRENCH)))
        row("ai_tone").assert(says("Freundlich"))
        choose("ai_language", name(TranslationLanguage.SPANISH))
        assertEquals(TranslationLanguage.SPANISH, ModelSettings(app).translationLanguage)
        row("ai_language").assert(says(name(TranslationLanguage.SPANISH)))
        choose("ai_tone", "Professionell")
        assertEquals(WritingTone.PROFESSIONAL, ModelSettings(app).writingTone)
        row("ai_tone").assert(says("Professionell"))
        // the workflow rows and the run status open their pages
        open("workflows", seldom = true)
        waitForRow(SettingsDestination.AgentWorkflows, "2")
        assertSummary("workflows", "2 angelegt")
        listOf(SettingsDestination.AgentWorkflows, "workflow_new", "workflow_file").forEach(::click)
        open("runs")
        click(SettingsDestination.AgentRuns)
        assertEquals(List(3) { SettingsDestination.AgentWorkflows } + SettingsDestination.AgentRuns, routes)
    }

    /** Stage 120: "Save model" stayed grey without a word when the ID could not be one. */
    @Test fun aModelIdThatCannotBeOneIsExplained() {
        ModelSettings(app).setProvider(WorkflowProvider.GEMINI)
        initPreview(app)
        compose.setContent { Theme(dark = true) { AgentAiScreen {} } }
        val explanation = app.getString(R.string.agent_ai_model_form)
        val field = compose.onNodeWithText(app.getString(R.string.agent_ai_model))
        compose.onNodeWithText(explanation).assertDoesNotExist() // an empty field is no mistake
        field.performScrollTo().performTextInput("Gemini 3 Flash")
        compose.onNodeWithText(explanation).assertExists()
        compose.onNodeWithText(app.getString(R.string.agent_ai_save_model)).assertIsNotEnabled()
        field.performTextReplacement("gemini-3-flash")
        compose.onNodeWithText(explanation).assertDoesNotExist()
        compose.onNodeWithText(app.getString(R.string.agent_ai_save_model)).assertIsEnabled()
    }

    @Test fun dictationShowsTheRecognizerAndTheMicrophonePermission() {
        // Android 9 has no on-device recognizer
        page()
        assertSummary("dictation", "Nicht verfügbar")
        open("dictation")
        row(SettingsDestination.AgentDictation).assert(says("Nicht verfügbar"))
        node(PLAN_ROW_TAG + "dictation_microphone").assert(hasText("Erlauben"))
        click(SettingsDestination.AgentDictation)
        assertEquals(listOf(SettingsDestination.AgentDictation), routes)
    }

    @Test fun dictationAsksForThePermissionInItsRow() {
        dictationAvailable = { true }
        page()
        assertSummary("dictation", "Mikrofon fehlt noch")
        open("dictation")
        row(SettingsDestination.AgentDictation).assert(says("Bereit"))
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        click("dictation_microphone")
        row("dictation_microphone").assert(says("Erlaubt"))
        assertSummary("dictation", "Auf dem Gerät")
    }
}
