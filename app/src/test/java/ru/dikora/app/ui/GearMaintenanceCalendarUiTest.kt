package ru.dikora.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dikora.app.data.gear.*
import ru.dikora.app.data.journal.JournalGearRepository
import ru.dikora.app.data.journal.SharedPreferencesJournalGearStorage
import ru.dikora.app.data.planner.PlannerRepository
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import ru.dikora.app.ui.screens.GearScreen
import ru.dikora.app.ui.theme.DikoraTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h900dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GearMaintenanceCalendarUiTest {
    @get:Rule val compose = createComposeRule()
    private val localDay = LocalDate.of(2026, 2, 2)
    private val moscow = ZoneId.of("Europe/Moscow")
    private val midnightUtc = localDay.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private val earlyNow = localDay.atTime(1, 20).atZone(moscow).toInstant().toEpochMilli()

    @Test fun defaultDateShownInTheEditorIsExactlyTheDateSaved() = atMoscowEarlyMorning {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val gear = GearRepository(SharedPreferencesGearStorage(ctx), InternalGearPhotoStorage(ctx))
        val saved = runBlocking {
            gear.saveItem(GearDraft(id = null, name = "Тестовый фонарь", category = GearCategory.OTHER,
                direction = GearDirection.UNIVERSAL, photoFileName = null, brand = "", model = "",
                purchasedAt = null, condition = GearCondition.GOOD, cost = null, quantity = 1,
                description = "", notes = ""), emptySet()).getOrThrow().item
        }
        val maintenance = testStore(ctx)
        val favorites = GearFavoriteStore(ctx)
        val planner = PlannerRepository(SharedPreferencesPlannerStorage(ctx))
        val journalGear = JournalGearRepository(SharedPreferencesJournalGearStorage(ctx))
        compose.setContent {
            DikoraTheme(darkTheme = false) {
                GearScreen(gear, favorites, maintenance, planner, journalGear, onBack = {}, initialItemId = saved.id)
            }
        }
        val open = "Добавить событие обслуживания"
        compose.waitUntil(15_000L) { compose.onAllNodesWithText(open).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(open).performScrollTo().performClick()
        compose.onNodeWithText("Дата: 02.02.2026").assertExists()
        compose.onNode(hasSetTextAction() and hasText("Что сделано *")).performTextReplacement("Сменил батарейки")
        compose.onNodeWithText("Сохранить событие").assertIsEnabled().performClick()
        compose.waitUntil(15_000L) { observed(maintenance).size == 1 }
        val event = observed(maintenance).single()
        assertEquals(saved.id, event.gearItemId)
        assertEquals(midnightUtc, event.performedAt)
        compose.waitUntil(15_000L) { compose.onAllNodesWithText("Сменил батарейки").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("02.02.2026").assertExists()
    }

    @Test fun utcCalendarEncodingOfLocalTodayCanBeSavedBeforeUtcMidnight() = atMoscowEarlyMorning {
        val maintenance = testStore(ApplicationProvider.getApplicationContext<Context>())
        assertTrue(midnightUtc > earlyNow)
        maintenance.add("synthetic", midnightUtc, "Заменил ремешок", "").getOrThrow()
        assertEquals(midnightUtc, observed(maintenance).single().performedAt)
    }

    @Test fun tomorrowAndFutureClockTimeRemainRejectedWithoutWritingHistory() = atMoscowEarlyMorning {
        val maintenance = testStore(ApplicationProvider.getApplicationContext<Context>())
        val yesterday = localDay.minusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        maintenance.add("synthetic", yesterday, "Исходная запись", "").getOrThrow()
        val before = observed(maintenance)
        val tomorrow = localDay.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val futureSameDayClock = Instant.parse("2026-02-02T12:30:00Z").toEpochMilli()
        assertTrue(maintenance.add("synthetic", tomorrow, "Завтра", "").isFailure)
        assertTrue(maintenance.add("synthetic", futureSameDayClock, "Позже сегодня", "").isFailure)
        assertEquals(before, observed(maintenance))
    }

    private fun testStore(ctx: Context) = GearMaintenanceStore(
        ctx.getSharedPreferences("gear-maintenance-calendar-test", Context.MODE_PRIVATE), nowMillis = { earlyNow }
    )

    private fun observed(store: GearMaintenanceStore) =
        (store.load() as GearMaintenanceLoadResult.Success).entries

    private fun atMoscowEarlyMorning(block: () -> Unit) {
        val original = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(moscow.id))
        try {
            assertEquals(localDay, Instant.ofEpochMilli(earlyNow).atZone(ZoneId.systemDefault()).toLocalDate())
            assertTrue(earlyNow < midnightUtc)
            block()
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
