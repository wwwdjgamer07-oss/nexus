package org.nexus.app.core

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.AtomicFile
import org.nexus.app.core.ffi.Core
import org.nexus.app.core.ffi.DeviceProfile
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEYSTORE = "AndroidKeyStore"
private const val ALIAS = "nexus.storage"
private const val CIPHER = "AES/GCM/NoPadding"
private const val IV_BYTES = 12
private const val KEY_BYTES = 32

/** Opens the Rust core with a storage key that only this phone's Keystore can unwrap. */
fun openCore(context: Context, profile: DeviceProfile): Core {
    val dir = File(context.noBackupFilesDir, "core").apply { mkdirs() }
    val key = storageKey(dir)
    try {
        return Core.open(dir.path, key, profile, System.currentTimeMillis())
    } finally {
        key.fill(0)
    }
}

/**
 * The random 32-byte key for private.db. On disk it is only ever stored encrypted by a Keystore key.
 * A lost key is an error, never a reason to make a new one: that would orphan the user's messages.
 */
internal fun storageKey(dir: File): ByteArray {
    val file = AtomicFile(File(dir, "storage.key"))
    if (file.baseFile.exists()) {
        val wrapped = file.readFully()
        val wrapper = checkNotNull(wrappingKey()) { "This phone no longer has the key to your messages." }
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.DECRYPT_MODE, wrapper, GCMParameterSpec(128, wrapped, 0, IV_BYTES))
        return cipher.doFinal(wrapped, IV_BYTES, wrapped.size - IV_BYTES)
    }
    check(!File(dir, "private.db").exists()) { "The key to your messages is missing." }

    val key = ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
    val cipher = Cipher.getInstance(CIPHER)
    cipher.init(Cipher.ENCRYPT_MODE, wrappingKey() ?: createWrappingKey())
    check(cipher.iv.size == IV_BYTES) { "Unexpected Keystore IV size." }
    val out = file.startWrite()
    try {
        out.write(cipher.iv + cipher.doFinal(key))
        file.finishWrite(out)
    } catch (e: Exception) {
        file.failWrite(out)
        throw e
    }
    // AtomicFile only logs a failed sync or rename, so check before anything is encrypted.
    check(file.baseFile.exists()) { "The storage key could not be saved." }
    return key
}

private fun wrappingKey() =
    KeyStore.getInstance(KEYSTORE).apply { load(null) }.getKey(ALIAS, null) as SecretKey?

private fun createWrappingKey(): SecretKey {
    fun create(strongBox: Boolean): SecretKey {
        // No unlock requirement: messages must arrive while the phone is locked.
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        if (strongBox && Build.VERSION.SDK_INT >= 28) spec.setIsStrongBoxBacked(true)
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(spec.build())
            generateKey()
        }
    }
    if (Build.VERSION.SDK_INT < 28) return create(strongBox = false)
    return try {
        create(strongBox = true)
    } catch (_: StrongBoxUnavailableException) {
        create(strongBox = false)
    }
}
