package com.vigilantcare.android.util

import android.util.Base64
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.math.*

object CryptoHelper {

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun decryptChildQrPayload(cipherText: String): String {
        return try {
            val keyBytes = sha256("SafeOrbit_2026_SecretKey").take(16).toByteArray(Charsets.UTF_8)
            val keySpec = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec)
            val decoded = Base64.decode(cipherText.trim(), Base64.DEFAULT)
            String(cipher.doFinal(decoded), Charsets.UTF_8)
        } catch (_: Exception) {
            cipherText.trim()
        }
    }

    fun extractRawPairingCode(input: String): String {
        val decrypted = decryptChildQrPayload(input)
        return if (decrypted.startsWith("SAFEORBIT|")) {
            val parts = decrypted.split("|")
            if (parts.size >= 2) parts[1].uppercase().replace("-", "").trim() else ""
        } else {
            decrypted.uppercase().replace("-", "").replace(" ", "").trim()
        }
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        if (lat1 == 0.0 && lon1 == 0.0) return 0.0
        if (lat2 == 0.0 && lon2 == 0.0) return 0.0
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
