//package com.example.qrscannerapp
//import java.nio.charset.StandardCharsets
//import javax.crypto.Cipher
//import javax.crypto.spec.IvParameterSpec
//import javax.crypto.spec.SecretKeySpec
//
//object AESUtil {
//
//    private const val algorithm = "AES/CTR/NoPadding"
//
//    fun decrypt(value: String, key: String): String {
//        try {
//            val textParts = value.split(":")
//            val ivHex = textParts[0]
//            val encryptedHex = textParts[1]
//
//            val ivBytes = hexToBytes(ivHex)
//            val encryptedBytes = hexToBytes(encryptedHex)
//            val keyBytes = key.toByteArray(StandardCharsets.UTF_8)
//
//            val secretKey = SecretKeySpec(keyBytes, "AES")
//            val ivSpec = IvParameterSpec(ivBytes)
//            val cipher = Cipher.getInstance(algorithm)
//            cipher.init(Cipher.DECRYPT_MODE, secretKey, ivSpec)
//
//            val decryptedBytes = cipher.doFinal(encryptedBytes)
//            return String(decryptedBytes, StandardCharsets.UTF_8)
//        } catch (e: Exception) {
//            e.printStackTrace()
//            return "Decryption Failed: ${e.message}"
//        }
//    }
//
//    private fun hexToBytes(hex: String): ByteArray {
//        val result = ByteArray(hex.length / 2)
//        for (i in hex.indices step 2) {
//            val byte = hex.substring(i, i + 2).toInt(16)
//            result[i / 2] = byte.toByte()
//        }
//        return result
//    }
//}

package com.example.qrscannerapp

import java.nio.charset.StandardCharsets
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object AESUtil {

    private const val algorithm = "AES/CTR/NoPadding"

    fun decrypt(value: String, key: String): String? {
        return try {
            val textParts = value.split(":")
            if (textParts.size != 2) return null

            val ivBytes = hexToBytes(textParts[0])
            val encryptedBytes = hexToBytes(textParts[1])
            val keyBytes = key.toByteArray(StandardCharsets.UTF_8)

            val secretKey = SecretKeySpec(keyBytes, "AES")
            val ivSpec = IvParameterSpec(ivBytes)
            val cipher = Cipher.getInstance(algorithm)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, ivSpec)

            String(cipher.doFinal(encryptedBytes), StandardCharsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        val result = ByteArray(hex.length / 2)
        for (i in hex.indices step 2) {
            val byte = hex.substring(i, i + 2).toInt(16)
            result[i / 2] = byte.toByte()
        }
        return result
    }
}

