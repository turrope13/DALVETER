package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.BuildConfig
import ru.dikora.app.DikoraApp
import ru.dikora.app.data.gear.*
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU-sw320dp-w320dp-h844dp-mdpi", fontScale = 2f, application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReleaseV110OrdinaryGearRootUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun ordinaryGearAddsAndEditsWithoutChangingHiddenFieldsOrKitsAtLargeFont() {
        assumeTrue(BuildConfig.DALVETER_RELEASE_NEXT)
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences(SharedPreferencesGearStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val previous = prefs.getString("snapshot_v1", null)
        assertTrue(prefs.edit().remove("snapshot_v1").commit())
        val photos = InternalGearPhotoStorage(app)
        val photo = photos.file("fixture-v110.png")
        val photoPrevious = if (photo.isFile) photo.readBytes() else null
        assertTrue(photo.parentFile!!.exists() || photo.parentFile!!.mkdirs())
        val fixture = byteArrayOf(1, 21, 33, 54)
        photo.writeBytes(fixture)
        val original = GearItem("fixture-gear", "Термос", GearCategory.CAMPING, GearDirection.UNIVERSAL,
            photo.name, "Марка", "Модель", 1000L, GearCondition.WORN, 12.34, 2,
            "Описание", "Заметки", 1000L, 2000L, GearCare(350L, LocalDate.of(2030, 1, 1), null))
        val excludedWeapon = original.copy(id = "fixture-excluded-1", name = "Архив 1", category = GearCategory.WEAPON_GEAR,
            direction = GearDirection.HUNTING, photoFileName = null)
        val excludedOptics = excludedWeapon.copy(id = "fixture-excluded-2", name = "Архив 2", category = GearCategory.OPTICS)
        val initial = GearSnapshot(listOf(original, excludedWeapon, excludedOptics),
            GearSnapshot.DEFAULT_KITS + GearKit("fixture-kit", "Комплект теста", listOf(original.id), false))
        fun load(): GearSnapshot = (GearRepository(SharedPreferencesGearStorage(app), InternalGearPhotoStorage(app)).load() as GearLoadResult.Success).snapshot
        try {
            assertTrue(SharedPreferencesGearStorage(app).update { initial } is GearUpdateResult.Updated)
            compose.setContent { DikoraApp() }
            for (tab in listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS")) {
                compose.onNodeWithTag("release-v102-tab-$tab").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            }
            compose.onNodeWithTag("release-v102-tab-MAP").performClick().assertIsSelected()
            compose.onNodeWithTag("map-tools-open").performScrollTo().assertHasClickAction().performClick()
            compose.onNodeWithTag("v102-open-preparation").performScrollTo().performClick()
            val checklist = compose.onNodeWithTag("v1-preparation-scroll")
            checklist.performScrollToNode(hasTestTag("v110-gear-open"))
            compose.onNodeWithTag("v110-gear-open").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("v110-gear-add").fetchSemanticsNodes().size == 1 }
            val list = compose.onNodeWithTag("v110-gear-list")
            list.performScrollToNode(hasTestTag("v110-gear-item-fixture-gear"))
            compose.onNodeWithTag("v110-gear-item-fixture-excluded-1").assertDoesNotExist()
            compose.onNodeWithTag("v110-gear-item-fixture-excluded-2").assertDoesNotExist()
            list.performScrollToNode(hasTestTag("v110-gear-add"))
            compose.onNodeWithTag("v110-gear-add").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
            compose.onNodeWithTag("v110-gear-name").performScrollTo().performTextReplacement("Плед тестовый")
            compose.onNodeWithTag("v110-gear-quantity").performScrollTo().performTextReplacement("3")
            compose.onNodeWithTag("v110-gear-save").performScrollTo().performClick()
            compose.waitUntil(20_000) { load().items.any { it.name == "Плед тестовый" && it.quantity == 3 } }
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("v110-gear-name").fetchSemanticsNodes().isEmpty() }
            val added = load().items.single { it.name == "Плед тестовый" }
            assertNotEquals(original.id, added.id)
            assertEquals(initial.kits, load().kits)
            assertEquals(original, load().items.single { it.id == original.id })
            list.performScrollToNode(hasTestTag("v110-gear-item-fixture-gear"))
            compose.onNodeWithTag("v110-gear-item-fixture-gear").performClick()
            compose.onNodeWithTag("v110-gear-name").performScrollTo().performTextReplacement("Термос зимний")
            compose.onNodeWithTag("v110-gear-quantity").performScrollTo().performTextReplacement("4")
            compose.onNodeWithTag("v110-gear-save").performScrollTo().performClick()
            compose.waitUntil(20_000) { load().items.any { it.id == original.id && it.name == "Термос зимний" && it.quantity == 4 } }
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("v110-gear-name").fetchSemanticsNodes().isEmpty() }
            val after = load()
            val edited = after.items.single { it.id == original.id }
            assertEquals(original, edited.copy(name = original.name, quantity = original.quantity, updatedAt = original.updatedAt))
            assertEquals(initial.kits, after.kits)
            assertEquals(excludedWeapon, after.items.single { it.id == excludedWeapon.id })
            assertEquals(excludedOptics, after.items.single { it.id == excludedOptics.id })
            assertArrayEquals(fixture, photo.readBytes())
            assertEquals(added, after.items.single { it.id == added.id })
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithTag("v1-preparation-scroll").assertExists()
            compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithTag("map-tools-back").assertExists()
            compose.onNodeWithTag("release-v102-tab-HOME").performClick().assertIsSelected()
            compose.onNodeWithTag("v104-editorial-weather-hero").assertExists()
            for (tab in listOf("HOME", "MAP", "COMMUNITY", "REFERENCE", "SETTINGS")) {
                compose.onNodeWithTag("release-v102-tab-$tab").assertExists()
            }
        } finally {
            assertTrue(prefs.edit().apply {
                if (previous == null) remove("snapshot_v1") else putString("snapshot_v1", previous)
            }.commit())
            if (photoPrevious == null) photo.delete() else photo.writeBytes(photoPrevious)
        }
    }
}
