package com.midroid.agentone.data

interface SecretBox {
    fun encrypt(plaintext: String): String
    fun decrypt(ciphertext: String): String
}