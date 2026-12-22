// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Links
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.SettingsPlan
import helium314.keyboard.settings.screens.SettingsSearch
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Stage 69 and 134: the search of the settings. It finds every setting by the name it has now, by the one it had before and
 * by further words in German and English, and each result opens the place of the setting.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w411dp-h1000dp")
class SettingsSearchTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private lateinit var search: SettingsSearch

    @Before fun load() {
        app.prefs().edit().clear().commit()
        initPreview(app)
        search = SettingsSearch(app)
    }

    private fun routes(term: String) = search.find(term).map { it.route }
    private fun place(area: SettingsArea, id: String? = null) = SettingsPlan.route(area, id)

    @Test fun everyPageEveryGroupAndEverySettingIsFoundByItsName() {
        for (area in SettingsArea.entries) {
            val plan = SettingsPlan.of(area)
            assertTrue(place(area) in routes(app.getString(area.title)), "$area")
            plan.head?.let { assertTrue(place(area, it.id) in routes(app.getString(it.title)), it.id) }
            for (group in plan.groups) {
                val rows = group.rows.filter { it.shown(app) }
                val found = routes(app.getString(group.title))
                assertTrue(place(area, group.id) in found || rows.any { it.title == group.title && place(area, it.id) in found }, "$area/${group.id}")
                for (row in rows) assertTrue(place(area, row.id) in routes(app.getString(row.title)), "$area/${group.id}/${row.id}: ${app.getString(row.title)}")
            }
        }
    }

    /** Every setting is also found by what HeliBoard and the fork called it before the pages were put in order. */
    @Test fun everySettingIsFoundByItsOldName() {
        for (area in SettingsArea.entries) for (group in SettingsPlan.of(area).groups) for (row in group.rows.filter { it.shown(app) }) {
            val old = (listOf(row.id) + row.covers).mapNotNull { SettingsActivity.settingsContainer[it]?.title } + row.old.map { app.getString(it) }
            for (name in old) assertTrue(place(area, row.id) in routes(name), "\"$name\" does not find $area/${row.id}")
        }
    }

    @Test fun thePagesThatWereMovedAreFoundByTheirOldNames() {
        mapOf(
            "Textkorrektur" to place(SettingsArea.TYPING, "correct"),
            "autocorrect" to place(SettingsArea.TYPING, "correct"),
            "backup" to place(SettingsArea.SYSTEM, SettingsWithoutKey.BACKUP_RESTORE),
            "Gestenschreiben" to place(SettingsArea.GESTURES, "letters"),
            "screenshots" to place(SettingsArea.BAR, "clipboard"),
            "claude" to place(SettingsArea.AI, "ai_provider"),
        ).forEach { (term, route) -> assertTrue(route in routes(term), "\"$term\" does not find $route: ${routes(term)}") }
    }

    @Test fun thePagesOfToolsAreFoundInGermanAndEnglish() {
        fun row(route: String) = SettingsArea.entries.firstNotNullOf { area ->
            SettingsPlan.of(area).groups.flatMap { it.rows }.firstOrNull { it.route == route }?.let { place(area, it.id) }
        }
        mapOf(
            "beleuchtung" to SettingsDestination.AgentRgb,
            "lighting" to SettingsDestination.AgentRgb,
            "RGB" to SettingsDestination.AgentRgb,
            "diagnostics" to SettingsDestination.AgentDiagnose,
            "Diagnose" to SettingsDestination.AgentDiagnose,
            "aktualisieren" to SettingsDestination.AgentUpdates,
            "Updates" to SettingsDestination.AgentUpdates,
            "Gelernte" to SettingsDestination.AgentLearning,
            "Tastaturprofile" to SettingsDestination.AgentProfiles,
            "Befehle" to SettingsDestination.AgentCommands,
            "openai" to SettingsDestination.AgentAi,
        ).forEach { (term, route) -> assertTrue(row(route) in routes(term), "\"$term\" does not find $route: ${routes(term)}") }
    }

    @Test fun aResultSaysWhereItIs() {
        val found = search.find("Zahlenzeile").first { it.route == place(SettingsArea.KEYS, Settings.PREF_SHOW_NUMBER_ROW) }
        assertEquals("Zahlenzeile", found.title)
        assertEquals("Tasten & Sprachen › Reihen und Zusatztasten", found.place)
        assertEquals("Gesten & Gefühl", search.find("Leertaste").first { it.route == place(SettingsArea.GESTURES, "space") }.place)
    }

    @Test fun namesThatBeginWithTheWordComeFirst() {
        val vibration = search.find("vibration")
        assertTrue(vibration.first().title.startsWith("Vibration"), vibration.map { it.title }.toString())
        // names that begin with it, names with a word that does, then settings that only mention it
        val ranks = vibration.map { found -> if (found.title.lowercase().startsWith("vibration")) 0 else if (found.title.lowercase().split(' ', '-').any { it.startsWith("vibration") }) 1 else 2 }
        assertEquals(ranks.sorted(), ranks)
        // two words, in any order, from the name and from the explanation
        assertTrue(place(SettingsArea.KEYS, Settings.PREF_SHOW_NUMBER_ROW) in routes("tasten zahlenzeile"))
        assertEquals(emptyList(), routes("xyzzy quux"))
        assertEquals(search.find("zahlenzeile").map { it.route }, routes("  ZAHLENZEILE "))
    }

    @Test fun theEmptySearchOffersWhatIsLookedForMost() {
        assertEquals(6, search.suggestions.size)
        assertEquals(search.suggestions, search.find("  "))
        for (found in search.suggestions) assertTrue(found.title.isNotBlank() && found.place.isNotBlank())
    }

    @Test fun noResultStandsTwice() {
        val all = routes("e") + routes("n")
        for (term in listOf("tast", "leiste", "ki", "an")) {
            val found = search.find(term)
            assertEquals(found.size, found.map { it.route }.distinct().size, term)
            assertEquals(found.size, found.map { it.title to it.place }.distinct().size, "$term: the same line twice")
        }
        assertTrue(all.size > 40)
    }

    @Test fun aboutLinksToTheForkAndKeepsTheCreditToHeliBoard() {
        val container = SettingsActivity.settingsContainer
        assertNotNull(container[SettingsWithoutKey.FORK_REPO])
        assertEquals("https://github.com/Tra1c0/SecondHandAgenticKeyboard", Links.FORK_REPO)
        assertEquals("Basiert auf HeliBoard", assertNotNull(container[SettingsWithoutKey.GITHUB]).title)
        assertNotNull(container[SettingsWithoutKey.LICENSE])
        // the wiki and community pages of HeliBoard are not offered any more
        assertTrue(search.find("Community").isEmpty(), search.find("Community").map { it.title }.toString())
        assertEquals(null, container["community_links"])
        assertEquals(null, container["github_wiki"])
    }

    @Test fun theSloganIsGerman() {
        assertEquals("Zu 100 % freie Tastatur, basiert auf AOSP.", app.getString(R.string.app_slogan))
    }
}
