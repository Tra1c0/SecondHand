// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.screens.PlanRow
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.SettingsPlan
import helium314.keyboard.settings.screens.createGestureTypingSettings
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.lang.reflect.Modifier
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Stage 134: the plan of the settings pages. No setting may get lost or stand in two places, and every page and every old
 * link has to lead somewhere.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de")
class SettingsPlanTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val plans = SettingsArea.entries.map { SettingsPlan.of(it) }
    private val rows: List<PlanRow> = plans.flatMap { plan -> plan.groups.flatMap { it.rows } }

    @Before fun load() = initPreview(app)

    @Test fun everyRegisteredSettingHasExactlyOnePlace() {
        val places = plans.flatMap { plan -> plan.head?.let { listOf(it.id) + it.covers } ?: emptyList() } + rows.flatMap { listOf(it.id) + it.covers }
        val twice = places.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertEquals(emptySet(), twice, "in more than one place")
        val registered = SettingsActivity.settingsContainer.keys + createGestureTypingSettings(app).map { it.key }
        assertTrue(registered.size > 100, "registered: ${registered.size}")
        assertEquals(emptySet(), registered - places.toSet(), "without a place")
    }

    /** The other way round: a row for a registered setting would stay empty if the key were wrong. */
    @Test fun everyRowThatStandsForAnOldSettingFindsIt() {
        val own = rows.filter { SettingsActivity.settingsContainer[it.id] == null && it.route == null }.map { it.id }.toSet()
        val gestureLibrary = if (JniUtils.sHaveGestureLib) emptySet() else createGestureTypingSettings(app).map { it.key }.toSet()
        println("rows of the fork without a registered setting: ${(own - gestureLibrary).sorted()}")
        // the actions of the space bar are preferences of the fork, chosen in the fan
        val fan = (SpaceGesture.entries - SpaceGesture.DOUBLE_TAP).map { it.key } // the double tap has a row of its own
        assertEquals(fan.toSet(), rows.single { it.id == "space_fan" }.covers.toSet() - SettingsActivity.settingsContainer.keys)
        rows.flatMap { it.covers }.filter { it !in gestureLibrary && it !in fan }.forEach { assertNotNull(SettingsActivity.settingsContainer[it], "covered but not registered: $it") }
    }

    @Test fun thePagesKeepTheirMeasure() {
        for (plan in plans) {
            assertTrue(plan.groups.size in 4..6, "${plan.area}: ${plan.groups.size} groups")
            assertEquals(plan.groups.size, plan.groups.map { it.id }.distinct().size, "${plan.area}: ids of the groups")
            assertEquals(plan.groups.size, plan.groups.map { it.icon }.distinct().size, "${plan.area}: icons of the groups")
            for (group in plan.groups) {
                assertTrue(group.rows.any { !it.seldom }, "${plan.area}/${group.id} has only seldom used settings")
                // an id is looked for among the groups and the rows of a page: a row may not hide a group
                assertTrue(group.rows.none { row -> plan.groups.any { it.id == row.id } }, "${plan.area}/${group.id}")
                val names = group.rows.filter { it.shown(app) }.map { app.getString(it.title) }
                assertEquals(names.distinct(), names, "${plan.area}/${group.id}: names")
            }
        }
    }

    @Test fun aPlaceIsAGroupOrARowOfItsPage() {
        for (plan in plans) for (group in plan.groups) {
            assertEquals(group to null, plan.place(group.id))
            for (row in group.rows) assertEquals(group to row, plan.place(row.id), row.id)
        }
        assertEquals(null, plans[0].place(null))
        assertEquals(null, plans[0].place("no such setting"))
        assertEquals("area_keys/rows", SettingsPlan.route(SettingsArea.KEYS, "rows"))
        assertEquals("area_keys", SettingsPlan.route(SettingsArea.KEYS))
    }

    /** Pages that open from another page than an area page: with an argument, or one step further. */
    private val further = mapOf(
        SettingsDestination.Settings to "the start page", SettingsDestination.Search to "the search stone",
        SettingsDestination.Subtype to "a language", SettingsDestination.PersonalDictionary to "a language of the personal dictionaries",
        SettingsDestination.Colors to "the colours of a theme", SettingsDestination.ColorsNight to "the colours of a theme",
        SettingsDestination.DataReview to "the page of the gesture data", SettingsDestination.Debug to "the debug row",
    )

    @Test fun everyPageOpensFromAnAreaPageAndEveryOldLinkHasAPlace() {
        val destinations = SettingsDestination::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .map { it.isAccessible = true; it.get(null) as String }
        assertTrue(destinations.size > 30, "destinations: $destinations")
        val opened = rows.mapNotNull { it.route }.toSet()
        val areas = SettingsArea.entries.map { it.route }.toSet()
        for (route in destinations) assertTrue(route in opened || route in areas || route in further || route in SettingsPlan.MOVED, "nothing opens $route")
        // a page is either still there or moved, and what moved leads to a group that exists
        assertEquals(emptySet(), opened intersect SettingsPlan.MOVED.keys)
        for ((route, place) in SettingsPlan.MOVED) {
            val (area, group) = place
            if (group != null) assertTrue(SettingsPlan.of(area).groups.any { it.id == group }, "$route leads to $area/$group")
        }
        assertEquals(setOf("text_correction", "preferences", "toolbar", "agent_screenshots", "gesture_typing", "agent_space", "appearance", "advanced", "about"),
            SettingsPlan.MOVED.keys)
    }

    @Test fun theLinksOfTheKeyboardLeadToTheirGroup() {
        // InputLogic and the panels send these routes to the settings (fixed texts, because they must not depend on Compose)
        assertEquals(AgentPreferences.CLIPBOARD_DESTINATION, SettingsPlan.route(SettingsArea.BAR, "clipboard"))
        assertEquals(AgentPreferences.PROVIDER_DESTINATION, SettingsPlan.route(SettingsArea.AI, "provider"))
        assertNotNull(SettingsPlan.of(SettingsArea.BAR).place("clipboard"))
        assertNotNull(SettingsPlan.of(SettingsArea.AI).place("provider"))
    }
}
