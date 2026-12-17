package ru.dikora.app.data.export

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.dikora.app.data.journal.*
import ru.dikora.app.data.planner.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ru-rRU")
class LocalExportTextTimeRoundTripTest {
    private val note = "Лагерь, \"берег\"\r\nСтрока с табуляцией\tи значком 🏕"
    private val visit = OffsetDateTime.parse("2026-12-17T13:05:06.789+09:00").toInstant()
    private val exported = Instant.parse("2026-12-17T04:20:00Z")

    @Test fun diaryJsonAndManifestPreserveNeutralTextInstantAndEqualTimeEvents() = inNonUtcLocale {
        val ms = visit.toEpochMilli()
        val outing = OutingEntity(id = "fixture-outing", kind = OutingKind.REST, title = "Утренний отдых",
            startedAt = ms, place = null, note = note, updatedAt = ms + 123L)
        fun event(id: String, occurredAt: Long) = JournalEventWithPhotos(
            JournalEventEntity(id = id, outingId = outing.id, type = JournalEventType.NOTE,
                title = "Дневная заметка", occurredAt = occurredAt, comment = note), emptyList()
        )
        val record = journalExportRecord(
            OutingWithEvents(outing, listOf(event("b", ms), event("later", ms + 7L), event("a", ms))),
            gear = null, photoFile = { error("Text-only test must not access photo storage") }, allPhotos = emptyList()
        )

        val (manifest, payload) = roundTrip(record)
        assertEquals("JOURNAL", manifest.getString("module"))
        assertEquals(outing.id, manifest.getString("recordId"))
        assertEquals("2026-12-17T04:20:00Z", manifest.getString("exportedAt"))
        val row = payload.getJSONObject("outing")
        assertEquals(note, row.getString("note"))
        assertTrue(row.isNull("place"))
        assertEquals(visit, Instant.ofEpochMilli(row.getLong("startedAt")))
        assertTrue(row.get("startedAt") is Number)
        assertEquals(ms + 123L, row.getLong("updatedAt"))
        val events = payload.getJSONArray("events")
        assertEquals(listOf("a", "b", "later"), (0 until events.length()).map { events.getJSONObject(it).getString("id") })
        assertEquals(listOf(ms, ms, ms + 7L), (0 until events.length()).map { events.getJSONObject(it).getLong("occurredAt") })
        assertEquals(note, events.getJSONObject(0).getString("comment"))
        assertEquals(0, payload.getJSONArray("unassignedPhotos").length())
    }

    @Test fun plannerRoundTripKeepsNotesIdsDurationAndNumericStartUnderRussianLocale() = inNonUtcLocale {
        val plan = fixture()
        val (manifest, payload) = roundTrip(plannerExportRecord(plan))
        assertEquals("PLANNER", manifest.getString("module"))
        assertEquals(plan.id, manifest.getString("recordId"))
        assertEquals(note, payload.getString("notes"))
        assertEquals(note, payload.getString("goals"))
        assertEquals(plan.startsAt, payload.getLong("startsAt"))
        assertTrue(payload.get("startsAt") is Number)
        assertEquals(plan.durationMinutes, payload.getInt("durationMinutes"))
        assertTrue(payload.isNull("placeId"))
        assertEquals("diary-id", payload.getJSONArray("linkedOutingIds").getString(0))
        val task = payload.getJSONArray("checklist").getJSONObject(0)
        assertEquals(note, task.getString("title"))
        assertTrue(task.getBoolean("isCompleted"))
    }

    @Test fun ambiguousPlannerIdNeverSelectsDifferentRecordEvenAtSameTime() {
        val plan = fixture()
        val storage = object : PlannerStorage {
            override fun load() = PlannerLoadResult.Success(listOf(plan, plan.copy(notes = "Другая запись")))
            override fun update(transform: (List<PlannerPlan>) -> List<PlannerPlan>): PlannerUpdateResult =
                error("Resolving a local export must not write")
        }
        val failure = assertThrows(IllegalArgumentException::class.java) {
            resolvePlannerExport(LocalExportRequest("PLANNER", "PLAN", plan.id, "synthetic"),
                PlannerRepository(storage))
        }
        assertTrue(failure.message.orEmpty().contains("неоднозначный ID"))
    }

    private fun fixture() = PlannerPlan(
        "fixture-plan", "План прогулки", PlannerTripType.REST, visit.toEpochMilli(), 95,
        null, note, note, PlannerStatus.PLANNED, listOf("kit-id"),
        listOf(PlannerChecklistEntry("check-id", note, PlannerChecklistKind.TASK, true)),
        listOf("diary-id"), visit.toEpochMilli() - 1L, visit.toEpochMilli() + 1L
    )

    private fun roundTrip(record: DikoraExportRecord): Pair<JSONObject, JSONObject> {
        val bytes = ByteArrayOutputStream().also { DikoraExportFormat.write(it, record, exported) }.toByteArray()
        val entries = ZipInputStream(ByteArrayInputStream(bytes), Charsets.UTF_8).use { stream ->
            buildMap {
                while (true) {
                    val entry = stream.nextEntry ?: break
                    put(entry.name, stream.readBytes().toString(Charsets.UTF_8))
                    stream.closeEntry()
                }
            }
        }
        assertEquals(setOf("manifest.json", "record.json"), entries.keys)
        return JSONObject(entries.getValue("manifest.json")) to JSONObject(entries.getValue("record.json"))
    }

    private inline fun inNonUtcLocale(block: () -> Unit) {
        val locale = Locale.getDefault()
        val zone = TimeZone.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ru-RU"))
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Yakutsk"))
            block()
        } finally {
            TimeZone.setDefault(zone)
            Locale.setDefault(locale)
        }
    }
}
