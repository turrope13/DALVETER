package ru.dikora.app.data.backup

import org.json.JSONException
import ru.dikora.app.data.gear.GearUpdateResult
import ru.dikora.app.data.gear.SharedPreferencesGearStorage
import ru.dikora.app.data.planner.PlannerUpdateResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Logical readback of the two primary documents only. Does not authorize restore or write it.
 * The caller must supply confirmed receipts from the same isolated operation and role;
 * Android's in-process preferences visibility alone is not a durable write receipt.
 * Favorites, maintenance, preparation, trip links, and media are not covered.
 */
internal class RestorePrimaryReadbackSources(
    private val gear: SharedPreferencesGearStorage,
    private val planner: SharedPreferencesPlannerStorage
) {
    fun forReadback(
        gearReceipt: GearUpdateResult,
        plannerReceipt: PlannerUpdateResult,
        checkCancellation: () -> Unit = {}
    ): List<RestoreSnapshotSource> {
        checkCancellation()
        val confirmedGear = gearReceipt as? GearUpdateResult.Updated
            ?: throw IOException("GEAR primary write not confirmed")
        val confirmedPlans = plannerReceipt as? PlannerUpdateResult.Updated
            ?: throw IOException("PLANNER primary write not confirmed")
        val gearExpected = confirmedGear.snapshot.copy(
            items = confirmedGear.snapshot.items.toList(),
            kits = confirmedGear.snapshot.kits.map { it.copy(itemIds = it.itemIds.toList()) }
        )
        val plannerExpected = confirmedPlans.plans.map {
            it.copy(gearKitIds = it.gearKitIds.toList(), checklist = it.checklist.toList(),
                linkedOutingIds = it.linkedOutingIds.toList())
        }
        checkCancellation()
        return listOf(
            RestoreSnapshotSource(GEAR_PRIMARY_NAME) { gear.readRestorePrimaryDocument(confirmedGear, gearExpected, checkCancellation) },
            RestoreSnapshotSource(PLANNER_PRIMARY_NAME) { planner.readRestorePrimaryDocument(confirmedPlans, plannerExpected, checkCancellation) }
        )
    }

    companion object {
        internal const val GEAR_PRIMARY_NAME = "gear.primary-v1.json"
        internal const val PLANNER_PRIMARY_NAME = "planner.primary-v1.json"
    }
}

private const val MAX_PRIMARY_READBACK_BYTES = 4 * 1024 * 1024

/** The caller holds the store's read lock and supplies its existing strict codec. */
internal fun <T> readConfirmedRestorePrimaryDocument(
    module: String,
    expected: T,
    read: () -> String?,
    strictDecode: (String) -> T,
    canonicalEncode: (T) -> String,
    checkCancellation: () -> Unit
): InputStream {
    checkCancellation()
    val raw = try {
        read()
    } catch (_: ClassCastException) {
        throw IOException("$module primary document has the wrong preference type")
    } ?: throw IOException("$module primary document missing")
    checkCancellation()
    // Check the character budget before allocating the UTF-8 buffer or JSON tree.
    if (raw.length > MAX_PRIMARY_READBACK_BYTES) throw IOException("$module primary document exceeds readback limit")
    val observed = try {
        strictDecode(raw)
    } catch (_: JSONException) {
        throw IOException("$module primary document is invalid")
    } catch (_: IllegalArgumentException) {
        throw IOException("$module primary document is invalid")
    }
    checkCancellation()
    if (observed != expected) throw IOException("$module primary document does not match the confirmed write")
    // Reject omitted/defaulted fields and noncanonical values instead of normalizing an incomplete read.
    if (canonicalEncode(observed) != raw) throw IOException("$module primary document is not canonical")
    val bytes = raw.toByteArray(Charsets.UTF_8)
    try {
        checkCancellation()
        if (bytes.size > MAX_PRIMARY_READBACK_BYTES) throw IOException("$module primary document exceeds readback limit")
        return object : ByteArrayInputStream(bytes) {
            override fun close() { bytes.fill(0) }
        }
    } catch (error: java.util.concurrent.CancellationException) {
        bytes.fill(0)
        throw error
    } catch (error: IOException) {
        bytes.fill(0)
        throw error
    }
}
