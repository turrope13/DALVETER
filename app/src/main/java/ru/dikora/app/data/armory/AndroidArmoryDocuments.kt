package ru.dikora.app.data.armory

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import ru.dikora.app.data.backup.withRestoreWriter

/** Dedicated non-exported key. A missing key for an existing record is an error. */
private object ArmoryAndroidKey {
    private const val ALIAS = "dalveter.armory.documents.v1"
    @Synchronized fun get(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(ALIAS, null)
        if (existing != null) return existing as SecretKey
        check(create && !store.containsAlias(ALIAS)) { "Ключ ARMORY недоступен" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build())
            generateKey()
        }
    }
}

internal class AndroidArmoryDocuments(context: Context) {
    private val store = ArmoryDocumentStore(File(context.applicationContext.noBackupFilesDir, "dalveter-armory"), ArmoryAndroidKey::get)
    fun load(): ArmorySnapshot = store.load()
    suspend fun save(records: List<ArmoryDocument>, revision: String?): ArmorySnapshot =
        withRestoreWriter { store.save(records, revision) }
}
