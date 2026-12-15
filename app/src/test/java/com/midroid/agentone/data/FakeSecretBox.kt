package com.midroid.agentone.data

import java.util.HashMap

class FakeSecretBox : SecretBox {
    private val storage = HashMap<String, String>()
    private val key = "test_key"

    override fun encrypt(plaintext: String): String {
        val encrypted = "ENC:$plaintext"
        storage[key] = encrypted
        return encrypted
    }

    override fun decrypt(ciphertext: String): String {
        if (ciphertext.startsWith("ENC:")) {
            return ciphertext.substring(4)
        }
        throw IllegalArgumentException("Invalid ciphertext format")
    }

    fun getStoredCiphertext(): String? = storage[key]
    fun clear() { storage.clear() }
}