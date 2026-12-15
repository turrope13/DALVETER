package ru.dikora.app.data.journal

import android.content.Context
import androidx.room.withTransaction
import java.io.File
import kotlinx.coroutines.CancellationException
import ru.dikora.app.data.core.PlannerJournalIntegrity
import ru.dikora.app.data.core.inspectPlannerJournalLinks
import ru.dikora.app.data.planner.PlannerLoadResult
import ru.dikora.app.data.planner.SharedPreferencesPlannerStorage

data class JournalIntegrityReport(
    val outings: Int, val events: Int, val photos: Int,
    val orphanEvents: Int, val invalidPhotoLinks: Int, val missingPhotoFiles: Int,
    val plannerLinks: PlannerJournalIntegrity? = null,
    val invalidIdentities: Int = 0, val incompatibleEvents: Int = 0
)

suspend fun inspectJournalIntegrity(context: Context): JournalIntegrityReport {
    val db = JournalDatabase.get(context)
    val dao = db.journalDao()
    val (outings, events, photos) = db.withTransaction {
        Triple(dao.getAllOutingsForBackup(), dao.getAllEventsForBackup(), dao.getAllPhotosForBackup())
    }
    val audit = inspectJournalRows(outings, events, photos)
    val directory = File(context.filesDir, "journal_photos")
    val plannerLinks = try {
        (SharedPreferencesPlannerStorage(context).load() as? PlannerLoadResult.Success)?.let {
            inspectPlannerJournalLinks(it.plans, outings.map { outing -> outing.id })
        }
    } catch (e: CancellationException) { throw e }
      catch (_: Exception) { null }
    return JournalIntegrityReport(outings.size, events.size, photos.size,
        audit.orphanEvents, audit.invalidPhotoLinks,
        photos.count {
            val name = it.localFileName
            !isSafeJournalPhotoPath(directory, name) || File(directory, name).let { file ->
                !file.isFile || file.length() == 0L
            }
        }, plannerLinks, audit.invalidIdentities, audit.incompatibleEvents)
}
