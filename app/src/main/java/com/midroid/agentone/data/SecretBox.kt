package com.midroid.agentone.data

interface SecretBox {
    fun encrypt(plaintext: String): String
    fun decrypt(ciphertext: String): String
}
/**
 * Used when the Android Keystore cannot be created/unlocked at startup.
 * The app keeps running: no saved key can be read, and saving a key fails
 * with [EncryptionException] (shown as an error) instead of crashing or
 * storing the key in plaintext.
 */
object UnavailableSecretBox : SecretBox {
    override fun encrypt(plaintext: String): String =
        throw EncryptionException("Android Keystore unavailable")

    override fun decrypt(ciphertext: String): String = ""
}
