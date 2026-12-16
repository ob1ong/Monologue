package com.example.esp32aiglasses

import android.content.Context
import android.util.Base64
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class SecureKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences(
        "monologue_secure", Context.MODE_PRIVATE
    )
    private val alias = "monologue_api_key_v2"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore")
        store.load(null)
        (store.getKey(alias, null) as? SecretKey)?.let {
            return it
        }
        return KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        ).apply {
            init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or
                        KeyProperties.PURPOSE_DECRYPT
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                 .setEncryptionPaddings(
                     KeyProperties.ENCRYPTION_PADDING_NONE
                 ).build()
            )
        }.generateKey()
    }

    fun save(value: String) {
        if (value.isBlank()) {
            prefs.edit()
                .remove("ciphertext")
                .remove("iv")
                .apply()
            return
        }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())

        val encrypted = cipher.doFinal(
            value.trim().toByteArray(Charsets.UTF_8)
        )

        prefs.edit()
            .putString(
                "ciphertext",
                Base64.encodeToString(encrypted, Base64.NO_WRAP)
            )
            .putString(
                "iv",
                Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            )
            .apply()
    }

    fun load(): String = runCatching {
        val encrypted = prefs.getString("ciphertext", null)
            ?: return ""
        val iv = prefs.getString("iv", null) ?: return ""

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")

        cipher.init(
            Cipher.DECRYPT_MODE,
            key(),
            GCMParameterSpec(
                128,
                Base64.decode(iv, Base64.NO_WRAP)
            )
        )

        String(
            cipher.doFinal(
                Base64.decode(encrypted, Base64.NO_WRAP)
            ),
            Charsets.UTF_8
        )
    }.getOrDefault("")
}
