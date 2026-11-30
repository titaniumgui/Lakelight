package io.github.lakelight.backup

import io.github.lakelight.R
import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.IOException
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val STORE = "AndroidKeyStore"
private const val ALIAS = "backup-password"
private const val TRANSFORM = "AES/GCM/NoPadding"

/**
 * Remembers the backup password on this phone, unlockable only by fingerprint. It is a
 * shortcut, never the only way in: the backup file is still protected by the password, so it
 * opens on another phone even though this phone's fingerprint key cannot travel.
 */
class FingerprintVault(private val activity: Activity) {
    private val preferences = activity.getSharedPreferences("vault", Context.MODE_PRIVATE)

    val available: Boolean
        get() = activity.getSystemService(BiometricManager::class.java)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    val hasPassword: Boolean get() = preferences.contains("iv")

    fun forget() {
        preferences.edit().clear().apply()
        try {
            KeyStore.getInstance(STORE).apply { load(null) }.deleteEntry(ALIAS)
        } catch (e: GeneralSecurityException) {
            // Nothing usable is left either way: the encrypted password is already gone.
        }
    }

    /** Takes ownership of [password] and wipes it. [done] says whether it was remembered. */
    fun remember(password: CharArray, done: (Boolean) -> Unit) {
        fun finish(saved: Boolean) {
            password.fill(' ')
            done(saved)
        }
        val cipher = try {
            forget()
            Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, newKey()) }
        } catch (e: GeneralSecurityException) {
            return finish(false)
        }
        prompt(activity.getString(R.string.vault_remember), cipher, failed = { finish(false) }) { unlocked ->
            val encoded = Charsets.UTF_8.encode(java.nio.CharBuffer.wrap(password))
            val bytes = ByteArray(encoded.remaining()).also { encoded.get(it) }
            try {
                val sealed = unlocked.doFinal(bytes)
                preferences.edit()
                    .putString("iv", Base64.encodeToString(unlocked.iv, Base64.NO_WRAP))
                    .putString("password", Base64.encodeToString(sealed, Base64.NO_WRAP))
                    .apply()
                finish(true)
            } catch (e: GeneralSecurityException) {
                finish(false)
            } finally {
                bytes.fill(0)
            }
        }
    }

    /** Asks for a fingerprint, then hands over the password. [failed] gets a message, or null if cancelled. */
    fun recall(failed: (String?) -> Unit, done: (CharArray) -> Unit) {
        val cipher = try {
            val key = KeyStore.getInstance(STORE).apply { load(null) }.getKey(ALIAS, null) as SecretKey
            val iv = Base64.decode(preferences.getString("iv", null)!!, Base64.NO_WRAP)
            Cipher.getInstance(TRANSFORM).apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv)) }
        } catch (e: Exception) {
            // Adding a new fingerprint to the phone deliberately destroys the key.
            if (e !is GeneralSecurityException && e !is IOException && e !is NullPointerException) throw e
            forget()
            return failed(activity.getString(R.string.vault_changed))
        }
        prompt(activity.getString(R.string.vault_unlock), cipher, failed) { unlocked ->
            try {
                val bytes = unlocked.doFinal(Base64.decode(preferences.getString("password", "")!!, Base64.NO_WRAP))
                val decoded = Charsets.UTF_8.decode(ByteBuffer.wrap(bytes))
                val password = CharArray(decoded.remaining()).also { decoded.get(it) }
                bytes.fill(0)
                done(password)
            } catch (e: GeneralSecurityException) {
                forget()
                failed(activity.getString(R.string.vault_unreadable))
            }
        }
    }

    private fun newKey(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).run {
        init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                // Zero seconds: every single use needs a fresh fingerprint.
                .setUserAuthenticationRequired(true)
                .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                .setInvalidatedByBiometricEnrollment(true)
                .build()
        )
        generateKey()
    }

    private fun prompt(title: String, cipher: Cipher, failed: (String?) -> Unit, success: (Cipher) -> Unit) {
        BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButton(activity.getString(R.string.vault_use_password), activity.mainExecutor) { _, _ -> failed(null) }
            .build()
            .authenticate(
                BiometricPrompt.CryptoObject(cipher), CancellationSignal(), activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        result.cryptoObject?.cipher?.let(success) ?: failed(activity.getString(R.string.vault_failed))
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        val cancelled = errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        failed(if (cancelled) null else errString.toString())
                    }
                }
            )
    }
}
