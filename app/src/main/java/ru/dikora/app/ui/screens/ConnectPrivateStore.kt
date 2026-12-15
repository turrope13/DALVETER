package ru.dikora.app.ui.screens

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import ru.dikora.app.data.connect.*

/** Key never exported or included in portable backup. No plaintext fallback. */
private object AndroidConnectPreferencesProtection : ConnectPreferencesProtection {
    private const val ALIAS="dalveter.connect.preferences.v2"
    @Synchronized private fun key(create:Boolean):SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing=store.getKey(ALIAS,null)
        if(existing!=null) return existing as SecretKey
        require(create) { "Ключ настроек недоступен" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).setRandomizedEncryptionRequired(true).build()); generateKey()
        }
    }
    override fun seal(profileId:String,plain:ByteArray)=AesConnectPreferencesProtection(key(true)).seal(profileId,plain)
    override fun open(profileId:String,sealed:ByteArray)=AesConnectPreferencesProtection(key(false)).open(profileId,sealed)
}
internal fun privateConnectStore(context:Context)=ConnectStore(File(context.noBackupFilesDir,"dalveter-connect"),AndroidConnectPreferencesProtection)
