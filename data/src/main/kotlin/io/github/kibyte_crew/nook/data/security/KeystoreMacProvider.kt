package io.github.kibyte_crew.nook.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

/** HMAC-SHA256 with a non-exportable Android Keystore key. */
class KeystoreMacProvider(private val alias: String = DEFAULT_ALIAS) : MacProvider {
    override fun mac(data: ByteArray): ByteArray = try {
        Mac.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256).run {
            init(getOrCreateKey())
            doFinal(data)
        }
    } catch (e: java.security.GeneralSecurityException) {
        throw PinKeyUnavailableException(e)
    }

    /** Called by the lost-PIN reset so a fresh install-equivalent state is reached. */
    fun deleteKey() {
        keyStore().deleteEntry(alias)
    }

    private fun getOrCreateKey(): SecretKey {
        (keyStore().getKey(alias, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
            .setKeySize(256)
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setUserAuthenticationRequired(false)
            .setInvalidatedByBiometricEnrollment(false)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE).run {
            init(spec)
            generateKey()
        }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    companion object {
        const val DEFAULT_ALIAS = "nook_pin_hmac_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}
