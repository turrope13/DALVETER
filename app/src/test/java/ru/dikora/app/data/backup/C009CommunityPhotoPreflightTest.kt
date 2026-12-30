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

/** Isolated COMMUNITY photo preflight with real preferences and private media. No public restore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class C009CommunityPhotoPreflightTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val jpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAf/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFAEBAAAAAAAAAAAAAAAAAAAABf/EABQRAQAAAAAAAAAAAAAAAAAAAAD/2gAMAwEAAhEDEQA/AI+AXGP/2Q=="
    )
    private val targetJpeg = Base64.getDecoder().decode(
        "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAcFBQYFBAcGBgYIBwcICxILCwoKCxYPEA0SGhYbGhkWGRgcICgiHB4mHhgZIzAkJiorLS4tGyIyNTEsNSgsLSz/2wBDAQcICAsJCxULCxUsHRkdLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCwsLCz/wAARCAADAAMDASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAb/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAQAAAAAAAAAAAAAAAAAABAX/xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oADAMBAAIRAxEAPwCJART3/9k="
    )

    private inner class Fixture {
        val token = UUID.randomUUID().toString()
        val root = Files.createTempDirectory(context.cacheDir.toPath(), "c009-preflight-").toFile()
        val files = File(root, "files").apply { check(mkdir()) }
        val cache = File(root, "cache").apply { check(mkdir()) }
        val noBackup = File(root, "no_backup").apply { check(mkdir()) }
        val photos = File(files, "community_media").apply { check(mkdir()) }
        val avatar = File(photos, "$token.img").apply { writeBytes(jpeg) }
        val draftPhoto = File(photos, "${UUID.randomUUID()}.img").apply { writeBytes(targetJpeg) }
        val prefix = "c009_preflight_${token}_"
        val names = linkedSetOf<String>()
        var armed = false
        var prefAccesses = 0
        var fileAccesses = 0
        var dbAccesses = 0
        fun prefs(name: String): SharedPreferences = context.getSharedPreferences(prefix + name, Context.MODE_PRIVATE)
        val sandbox = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getApplicationInfo(): ApplicationInfo = ApplicationInfo(super.getApplicationInfo()).apply { dataDir = root.path }
            override fun getDataDir(): File = root
            override fun getFilesDir(): File { if (armed) fileAccesses++; return files }
            override fun getCacheDir(): File { if (armed) fileAccesses++; return cache }
            override fun getNoBackupFilesDir(): File { if (armed) fileAccesses++; return noBackup }
            override fun getDatabasePath(name: String): File { dbAccesses++; error("No database admitted") }
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                require(name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..")
                if (armed) prefAccesses++
                names.add(name)
                return prefs(name)
            }
        }
        val originalProfile = CommunityProfile(displayName = "Synthetic retained profile",
            avatarFileName = avatar.name, createdAt = 1000L)
        val originalDraft = CommunityDraft(id = "owned-draft", title = "Synthetic retained draft",
            body = "Original synthetic draft", photoFileNames = listOf(draftPhoto.name),
            happenedAt = 1000L, createdAt = 1000L, updatedAt = 1000L)
        val original = CommunitySnapshot(originalProfile, listOf(originalDraft))
        val store = SharedPreferencesCommunityStorage(sandbox)
        val manager = BackupArchiveManager(sandbox) { dbAccesses++; error("No database admitted") }
        val before: Map<String, Map<String, *>>

        init {
            assertTrue(store.update { original } is CommunityWriteResult.Saved)
            val independent = sandbox.getSharedPreferences("dikora_local", Context.MODE_PRIVATE)
            assertTrue(independent.edit().putBoolean("dark_theme", false).commit())
            before = names.associateWith { prefs(it).all.toMap() }
        }

        fun assertUntouched() {
            assertEquals(original, (store.load() as CommunityLoadResult.Success).snapshot)
            assertEquals(before, names.associateWith { prefs(it).all.toMap() })
            assertArrayEquals(jpeg, avatar.readBytes())
            assertArrayEquals(targetJpeg, draftPhoto.readBytes())
            assertEquals(setOf(avatar.name, draftPhoto.name), photos.list().orEmpty().toSet())
            assertEquals(setOf("community_media"), files.list().orEmpty().toSet())
        }

        fun close() {
            armed = false
            for (name in names) {
                assertTrue(prefs(name).edit().clear().commit())
                context.deleteSharedPreferences(prefix + name)
            }
            assertTrue(root.deleteRecursively())
        }
    }

    private fun profile(avatar: Any = JSONObject.NULL) = JSONObject()
        .put("id", CommunityProfile.LOCAL_PROFILE_ID).put("displayName", "Incoming synthetic profile")
        .put("avatarFileName", avatar).put("createdAt", 1000L)

    private fun draft(id: String = "incoming-draft", photos: Any = org.json.JSONArray()) = JSONObject()
        .put("id", id).put("title", "Incoming synthetic draft").put("body", "Synthetic manual text")
        .put("type", "USEFUL_NOTE").put("photoFileNames", photos).put("tags", org.json.JSONArray())
        .put("happenedAt", 1000L).put("createdAt", 1000L).put("updatedAt", 2000L)
        .put("status", "DRAFT").put("visibility", "PERSONAL").put("placeDisclosure", "HIDDEN")
        .put("photoPrivacyConfirmed", false).put("coordinateDisclosureConfirmed", false)

    private fun payload(profile: Any = profile(), drafts: Any = org.json.JSONArray().put(draft()),
        legacy: Boolean = false, independent: Boolean = true): Map<String, String> {
        val snapshot = JSONObject().put("profile", profile).put("drafts", drafts)
            .put("settings", JSONObject()).toString()
        val store = if (legacy) JSONObject().put("community_v1", snapshot).toString()
            else JSONObject().put("community_v1", JSONObject().put("type", "string").put("value", snapshot))
        val wrapped = JSONObject().put("schemaVersion", 1)
            .put("stores", JSONObject().put("dikora_community", store)).toString()
        val result = linkedMapOf("data/community.json" to wrapped)
        if (independent) {
            // An unrelated settings write would change the preimage if reached.
            result["data/settings.json"] = """{"schemaVersion":1,"stores":{"dikora_local":{"dark_theme":{"type":"boolean","value":"true"}}}}"""
        }
        return result
    }

    @Test fun canonicalCommunityMediaMergeRejectedBeforeAccess() = runBlocking {
        rejectMedia(BackupRestoreMode.MERGE_ADD_NEW)
    }
    @Test fun canonicalCommunityMediaReplaceRejectedBeforeAccess() = runBlocking {
        rejectMedia(BackupRestoreMode.FULL_REPLACE)
    }
    @Test fun communityPhotoReferencesMergeRejectedBeforeAccess() = runBlocking {
        rejectReferences(BackupRestoreMode.MERGE_ADD_NEW)
    }
    @Test fun communityPhotoReferencesReplaceRejectedBeforeAccess() = runBlocking {
        rejectReferences(BackupRestoreMode.FULL_REPLACE)
    }

    private suspend fun rejectMedia(mode: BackupRestoreMode) {
        val f = Fixture()
        try {
            val paths = mapOf(
                "canonical" to "media/photos/community/b3duZXI/cGhvdG8.jpg",
                "mixedCase" to "media/photos/CoMmUnItY/would-write.img",
                "nestedUpper" to "media/photos/COMMUNITY/owner/would-write.img",
                "legacyFlat" to "media/photos/COMMUNITY/${f.avatar.name}"
            )
            for ((case, path) in paths) rejected(f, mode, case, payload(), listOf(path to targetJpeg))
        } finally { f.close() }
    }

    private suspend fun rejectReferences(mode: BackupRestoreMode) {
        val f = Fixture()
        try {
            val name = "${UUID.randomUUID()}.img"
            val cases = mapOf(
                "avatarMissing" to payload(profile(name)),
                "avatarSameLocal" to payload(profile(f.avatar.name)),
                "avatarForeignDraft" to payload(profile(f.draftPhoto.name)),
                "avatarMalformed" to payload(profile(JSONObject().put("name", name))),
                "avatarBlank" to payload(profile("")),
                "draftMissing" to payload(drafts = org.json.JSONArray().put(draft(photos = org.json.JSONArray().put(name)))),
                "draftSameLocal" to payload(drafts = org.json.JSONArray().put(draft(f.originalDraft.id,
                    org.json.JSONArray().put(f.draftPhoto.name)))),
                "draftForeignAvatar" to payload(drafts = org.json.JSONArray().put(draft(photos = org.json.JSONArray().put(f.avatar.name)))),
                "draftListMalformed" to payload(drafts = org.json.JSONArray().put(draft(photos = JSONObject().put("name", name)))),
                "draftListNull" to payload(drafts = org.json.JSONArray().put(draft(photos = JSONObject.NULL))),
                "draftListMalformedElement" to payload(drafts = org.json.JSONArray().put(draft(photos = org.json.JSONArray().put(7)))),
                "profileNull" to payload(profile = JSONObject.NULL),
                "draftsNull" to payload(drafts = JSONObject.NULL),
                "draftsMalformed" to payload(drafts = org.json.JSONArray().put(7)),
                "legacyAvatar" to payload(profile(name), legacy = true),
                "legacyDraft" to payload(drafts = org.json.JSONArray().put(draft(photos = org.json.JSONArray().put(name))), legacy = true)
            )
            for ((case, json) in cases) rejected(f, mode, case, json, emptyList())
        } finally { f.close() }
    }

    @Test fun metadataOnlyMergeRetainsExistingCommunityAvatarAndDraftPhoto() = runBlocking {
        val f = Fixture()
        try {
            val outcome = f.manager.applyPayload(payload(independent = false), emptyList(),
                BackupRestoreMode.MERGE_ADD_NEW, null)
            assertEquals(BackupRestoreExecutionStatus.SUCCESS, outcome.status)
            assertEquals(1, outcome.communityDraftsRestored)
            assertEquals(0, outcome.photosRestored)
            val after = (f.store.load() as CommunityLoadResult.Success).snapshot
            assertEquals(f.originalProfile, after.profile)
            assertEquals(f.originalDraft, after.drafts.single { it.id == f.originalDraft.id })
            assertTrue(after.drafts.single { it.id == "incoming-draft" }.photoFileNames.isEmpty())
            assertArrayEquals(jpeg, f.avatar.readBytes())
            assertArrayEquals(targetJpeg, f.draftPhoto.readBytes())
            assertEquals(setOf(f.avatar.name, f.draftPhoto.name), f.photos.list().orEmpty().toSet())
            println("C009_COMMUNITY_METADATA_MERGE avatarRetained=1 draftPhotoRetained=1 bytesSame=1 photosRestored=0")
        } finally { f.close() }
    }

    private suspend fun rejected(f: Fixture, mode: BackupRestoreMode, case: String,
        json: Map<String, String>, media: List<Pair<String, ByteArray>>) {
        f.prefAccesses = 0; f.fileAccesses = 0; f.dbAccesses = 0; f.armed = true
        val result = f.manager.applyPayload(json, media, mode, "c009-preimage")
        f.armed = false
        assertEquals(BackupRestoreExecutionStatus.FAILED, result.status)
        assertEquals(mode, result.mode)
        assertEquals("c009-preimage", result.preRestoreBackupPath)
        assertEquals("COMMUNITY_PHOTO_RESTORE_UNSUPPORTED: Восстановление фотографий сообщества пока не подтверждено. Данные не изменены.", result.errorMessage)
        assertTrue(result.warnings.isEmpty())
        assertEquals(0, result.communityDraftsRestored)
        assertEquals(0, result.photosRestored)
        assertEquals(0, f.prefAccesses)
        assertEquals(0, f.fileAccesses)
        assertEquals(0, f.dbAccesses)
        f.assertUntouched()
        println("C009_COMMUNITY_PREFLIGHT mode=$mode case=$case failed=1 prefAccesses=0 fileAccesses=0 dbAccesses=0 unchanged=1")
    }
}
