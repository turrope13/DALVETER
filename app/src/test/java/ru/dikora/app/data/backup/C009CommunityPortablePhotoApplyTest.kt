package ru.dikora.app.data.backup

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ru.dikora.app.data.community.*

/** Real backup export + isolated internal COMMUNITY payload apply, synthetic data only. No public restore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class C009CommunityPortablePhotoApplyTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val jpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAf/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFAEBAAAAAAAAAAAAAAAAAAAABf/EABQRAQAAAAAAAAAAAAAAAAAAAAD/2gAMAwEAAhEDEQA/AI+AXGP/2Q=="
    )
    private val targetJpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAb/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAABAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCJART3/9k="
    )

    private enum class Kind { NONE, AVATAR, DRAFT }

    private fun profile(name: String, avatar: String?) = CommunityProfile(
        displayName = name, avatarFileName = avatar, bio = "Synthetic local profile",
        createdAt = 1000L
    )
    private fun draft(id: String, photos: List<String>) = CommunityDraft(
        id = id, title = "Synthetic local draft", body = "Synthetic manual text",
        photoFileNames = photos, happenedAt = 1500L, createdAt = 1000L, updatedAt = 2000L
    )

    @Test fun metadataOnlyCommunityExportCanApplyToIndependentStore() = runBlocking {
        exercise(Kind.NONE)
    }
    @Test fun canonicalCommunityAvatarCannotReportDanglingSuccess() = runBlocking {
        exercise(Kind.AVATAR)
    }
    @Test fun canonicalCommunityDraftPhotoCannotReportDanglingSuccess() = runBlocking {
        exercise(Kind.DRAFT)
    }

    private suspend fun exercise(kind: Kind) {
        val token = UUID.randomUUID().toString()
        val photo = kind != Kind.NONE
        val sourcePrefs = context.getSharedPreferences(SharedPreferencesCommunityStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val sourceStore = SharedPreferencesCommunityStorage(context)
        val sourceDir = File(context.filesDir, "community_media")
        assertTrue(sourceDir.isDirectory || sourceDir.mkdirs())
        // CommunityPhotoStore and CommunityStorage both require UUID.img local names.
        val sourceFile = File(sourceDir, "$token.img")
        assertFalse(sourceFile.exists())
        val sourceProfile = profile("Synthetic source", if (kind == Kind.AVATAR) sourceFile.name else null)
        val sourceDraft = draft("source-draft", if (kind == Kind.DRAFT) listOf(sourceFile.name) else emptyList())
        val sourceSnapshot = CommunitySnapshot(sourceProfile, listOf(sourceDraft))
        val root = Files.createTempDirectory(context.cacheDir.toPath(), "c009-community-target-").toFile()
        val targetFiles = File(root, "files").apply { check(mkdir()) }
        val targetCache = File(root, "cache").apply { check(mkdir()) }
        val targetNoBackup = File(root, "no_backup").apply { check(mkdir()) }
        val targetDir = File(targetFiles, "community_media").apply { check(mkdir()) }
        val existingAvatar = File(targetDir, "${UUID.randomUUID()}.img").apply { writeBytes(targetJpeg) }
        val existingDraftPhoto = File(targetDir, "${UUID.randomUUID()}.img").apply { writeBytes(jpeg) }
        assertNotEquals(existingAvatar.name, existingDraftPhoto.name)
        assertNotEquals(sourceFile.name, existingAvatar.name)
        assertNotEquals(sourceFile.name, existingDraftPhoto.name)
        val prefix = "c009_target_${token}_"
        val names = linkedSetOf<String>()
        val targetContext = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getApplicationInfo(): ApplicationInfo = ApplicationInfo(super.getApplicationInfo()).apply { dataDir = root.path }
            override fun getDataDir(): File = root
            override fun getFilesDir(): File = targetFiles
            override fun getCacheDir(): File = targetCache
            override fun getNoBackupFilesDir(): File = targetNoBackup
            override fun getDatabasePath(name: String): File = error("COMMUNITY subset must not open Room")
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                require(name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..")
                names.add(name)
                return super.getSharedPreferences(prefix + name, mode)
            }
        }
        try {
            assertTrue(sourcePrefs.edit().clear().commit())
            if (photo) sourceFile.writeBytes(jpeg)
            assertTrue(sourceStore.update { sourceSnapshot } is CommunityWriteResult.Saved)
            val sourceBefore = requireNotNull(sourcePrefs.getString(SharedPreferencesCommunityStorage.SNAPSHOT_KEY, null))
            val sourceManager = BackupArchiveManager(context)
            val plan = sourceManager.prepare()
            val photoSources = plan.sources.filter { it.module == "COMMUNITY" && it.mediaKind == "photo" }
            fun segment(s: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray())
            val owner = if (kind == Kind.AVATAR) sourceProfile.id else sourceDraft.id
            val mediaId = if (kind == Kind.AVATAR) "$owner#avatar" else "$owner#photo-0"
            val expectedPath = "media/photos/community/${segment(owner)}/${segment(mediaId)}.jpg"
            if (photo) {
                val entry = photoSources.single()
                assertEquals(expectedPath, entry.path)
                assertEquals(owner, entry.ownerRecordId)
                assertEquals(mediaId, entry.mediaId)
                assertEquals(sourceFile.name, entry.localReference)
            } else assertTrue(photoSources.isEmpty())
            val output = ByteArrayOutputStream()
            sourceManager.write(output, plan)
            val archive = output.toByteArray()
            val report = sourceManager.validate(ByteArrayInputStream(archive))
            assertTrue("Actual archive validation failed: ${report.errors}", report.status in setOf(
                BackupValidationStatus.VALID, BackupValidationStatus.VALID_WITH_WARNINGS))
            assertEquals(BackupVerificationStatus.VALID, report.sha256Integrity)
            assertEquals(BackupVerificationStatus.VALID, report.mediaValidation)
            val (entries, media) = sourceManager.extractArchiveEntries(archive)
            val communityJson = entries.getValue("data/community.json")
            val exported = JSONObject(JSONObject(communityJson).getJSONObject("stores").getJSONObject("dikora_community")
                .getJSONObject("community_v1").getString("value"))
            val avatar = exported.getJSONObject("profile")
            assertEquals(sourceProfile.id, avatar.getString("id"))
            if (kind == Kind.AVATAR) assertEquals(sourceFile.name, avatar.getString("avatarFileName"))
            else assertTrue(avatar.isNull("avatarFileName"))
            val exportedDraft = exported.getJSONArray("drafts").getJSONObject(0)
            assertEquals(sourceDraft.id, exportedDraft.getString("id"))
            val draftNames = exportedDraft.getJSONArray("photoFileNames")
            if (kind == Kind.DRAFT) {
                assertEquals(1, draftNames.length())
                assertEquals(sourceFile.name, draftNames.getString(0))
            } else assertEquals(0, draftNames.length())
            val communityMedia = media.filter { it.first.startsWith("media/photos/community/") }
            if (photo) {
                assertEquals(expectedPath, communityMedia.single().first)
                assertArrayEquals(jpeg, communityMedia.single().second)
            } else assertTrue(communityMedia.isEmpty())

            val targetStore = SharedPreferencesCommunityStorage(targetContext)
            val targetBefore = CommunitySnapshot(profile("Synthetic target", existingAvatar.name),
                listOf(draft("target-draft", listOf(existingDraftPhoto.name))))
            assertTrue(targetStore.update { targetBefore } is CommunityWriteResult.Saved)
            val targetPrefs = targetContext.getSharedPreferences(SharedPreferencesCommunityStorage.PREFERENCES_NAME, Context.MODE_PRIVATE)
            val targetRaw = requireNotNull(targetPrefs.getString(SharedPreferencesCommunityStorage.SNAPSHOT_KEY, null))
            val targetPrefsBefore = targetPrefs.all.toMap()
            val targetIncomingPhoto = File(targetDir, sourceFile.name)
            assertFalse(targetIncomingPhoto.exists())
            val targetManager = BackupArchiveManager(targetContext) { error("COMMUNITY subset must not open Room") }
            val result = targetManager.applyPayload(mapOf("data/community.json" to communityJson), communityMedia,
                BackupRestoreMode.FULL_REPLACE, "synthetic-community-preimage")
            val after = (targetStore.load() as CommunityLoadResult.Success).snapshot
            val unchanged = after == targetBefore && targetRaw == targetPrefs.getString(SharedPreferencesCommunityStorage.SNAPSHOT_KEY, null) &&
                targetPrefsBefore == targetPrefs.all.toMap() &&
                existingAvatar.isFile && existingAvatar.readBytes().contentEquals(targetJpeg) &&
                existingDraftPhoto.isFile && existingDraftPhoto.readBytes().contentEquals(jpeg) &&
                targetDir.list().orEmpty().toSet() == setOf(existingAvatar.name, existingDraftPhoto.name)
            val avatarPresent = after.profile.avatarFileName == sourceFile.name
            val draftPresent = after.drafts.any { it.id == sourceDraft.id && it.photoFileNames == listOf(sourceFile.name) }
            val referenceBytes = targetIncomingPhoto.isFile && targetIncomingPhoto.readBytes().contentEquals(jpeg)
            val success = result.status == BackupRestoreExecutionStatus.SUCCESS
            println("C009_COMMUNITY_PORTABLE_APPLY kind=$kind archiveMedia=${communityMedia.size} success=$success restoredDrafts=${result.communityDraftsRestored} restoredPhotos=${result.photosRestored} avatarPresent=$avatarPresent draftPresent=$draftPresent referenceBytes=$referenceBytes unchanged=$unchanged")
            assertEquals(sourceBefore, sourcePrefs.getString(SharedPreferencesCommunityStorage.SNAPSHOT_KEY, null))
            assertEquals(sourceSnapshot, (sourceStore.load() as CommunityLoadResult.Success).snapshot)
            if (photo) assertArrayEquals(jpeg, sourceFile.readBytes())
            if (!photo) {
                assertEquals(BackupRestoreExecutionStatus.SUCCESS, result.status)
                assertEquals(1, result.communityDraftsRestored)
                assertEquals(0, result.photosRestored)
                assertEquals(sourceSnapshot, after)
            } else if (success) {
                assertEquals(sourceSnapshot, after)
                assertEquals(kind == Kind.AVATAR, avatarPresent)
                assertEquals(kind == Kind.DRAFT, draftPresent)
                assertTrue("COMMUNITY_CANONICAL_${kind}_DANGLING_SUCCESS", referenceBytes)
                assertEquals(1, result.communityDraftsRestored)
                assertEquals(1, result.photosRestored)
            } else {
                assertEquals(BackupRestoreExecutionStatus.FAILED, result.status)
                assertTrue("COMMUNITY photo-bearing apply cannot mutate target on refusal", unchanged)
                assertEquals(0, result.communityDraftsRestored)
                assertEquals(0, result.photosRestored)
                assertFalse(result.errorMessage.isNullOrBlank())
            }
        } finally {
            assertTrue(sourcePrefs.edit().clear().commit())
            if (sourceFile.exists()) assertTrue(sourceFile.delete())
            for (name in names) {
                val pref = context.getSharedPreferences(prefix + name, Context.MODE_PRIVATE)
                assertTrue(pref.edit().clear().commit())
                context.deleteSharedPreferences(prefix + name)
            }
            assertTrue(root.deleteRecursively())
        }
    }
}
