package com.example.crypto

import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EcKeyPairData(
    val publicKeyBase64: String,
    val privateKeyBase64: String
)

data class EncryptedPayload(
    val ciphertextBase64: String,
    val ivBase64: String
)

/**
 * Real on-device End-to-End Encryption engine using ECDH (secp256r1 / P-256)
 * key agreement, SHA-256 key derivation, and AES-256-GCM authenticated encryption.
 */
object CryptoManager {

    private const val EC_CURVE = "secp256r1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    fun generateEcKeyPair(): EcKeyPairData {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec(EC_CURVE), secureRandom)
        val pair = generator.generateKeyPair()
        return EcKeyPairData(
            publicKeyBase64 = Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP),
            privateKeyBase64 = Base64.encodeToString(pair.private.encoded, Base64.NO_WRAP)
        )
    }

    private fun deriveSharedAesKey(myPrivateKeyBase64: String, peerPublicKeyBase64: String): SecretKeySpec {
        val keyFactory = KeyFactory.getInstance("EC")
        val privateBytes = Base64.decode(myPrivateKeyBase64, Base64.NO_WRAP)
        val publicBytes = Base64.decode(peerPublicKeyBase64, Base64.NO_WRAP)
        val privateKey = keyFactory.generatePrivate(PKCS8EncodedKeySpec(privateBytes))
        val publicKey = keyFactory.generatePublic(X509EncodedKeySpec(publicBytes))

        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(privateKey)
        agreement.doPhase(publicKey, true)
        val sharedSecret = agreement.generateSecret()

        val digest = MessageDigest.getInstance("SHA-256")
        val aesKeyBytes = digest.digest(sharedSecret)
        return SecretKeySpec(aesKeyBytes, "AES")
    }

    fun encrypt(
        plaintext: String,
        myPrivateKeyBase64: String,
        peerPublicKeyBase64: String
    ): EncryptedPayload {
        val aesKey = deriveSharedAesKey(myPrivateKeyBase64, peerPublicKeyBase64)
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedPayload(
            ciphertextBase64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        )
    }

    fun decrypt(
        ciphertextBase64: String,
        ivBase64: String,
        myPrivateKeyBase64: String,
        peerPublicKeyBase64: String
    ): String {
        if (ciphertextBase64.isBlank() || ivBase64.isBlank()) return ""
        return try {
            val aesKey = deriveSharedAesKey(myPrivateKeyBase64, peerPublicKeyBase64)
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val cipherBytes = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            "[Encrypted with a previous session key]"
        }
    }

    /**
     * Generates a 60-digit safety number (12 groups of 5 digits) deterministically
     * from both parties' sorted ECDH public keys, matching standard E2EE verification UX.
     */
    fun generateSafetyNumber(publicKeyA: String, publicKeyB: String): List<String> {
        val sorted = listOf(publicKeyA, publicKeyB).sorted()
        val digest = MessageDigest.getInstance("SHA-512")
        val hash = digest.digest((sorted[0] + "|" + sorted[1]).toByteArray(Charsets.UTF_8))
        return List(12) { index ->
            val offset = (index * 4) % (hash.size - 3)
            val unsigned = ((hash[offset].toInt() and 0xFF) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)
            val group = (unsigned.toLong() and 0xFFFFFFFFL) % 100_000L
            group.toString().padStart(5, '0')
        }
    }

    /**
     * Generates a short hex fingerprint for display in settings/profile.
     */
    fun shortFingerprint(publicKeyBase64: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(publicKeyBase64.toByteArray(Charsets.UTF_8))
        return bytes.take(12).joinToString(":") { "%02X".format(it) }
    }

    /**
     * Deterministic symmetric matrix for rendering a visual security verification grid.
     */
    fun verificationGrid(publicKeyA: String, publicKeyB: String, size: Int = 11): List<List<Boolean>> {
        val sorted = listOf(publicKeyA, publicKeyB).sorted()
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(("grid|" + sorted[0] + "|" + sorted[1]).toByteArray(Charsets.UTF_8))
        return List(size) { row ->
            List(size) { col ->
                val isCornerFinder = (row < 3 && col < 3) ||
                    (row < 3 && col >= size - 3) ||
                    (row >= size - 3 && col < 3)
                if (isCornerFinder) {
                    val r = if (row < 3) row else row - (size - 3)
                    val c = if (col < 3) col else col - (size - 3)
                    r == 0 || r == 2 || c == 0 || c == 2 || (r == 1 && c == 1)
                } else {
                    val mirrorCol = if (col > size / 2) size - 1 - col else col
                    val bitIndex = (row * size + mirrorCol) % (hash.size * 8)
                    val byteVal = hash[bitIndex / 8].toInt() and 0xFF
                    ((byteVal shr (bitIndex % 8)) and 1) == 1
                }
            }
        }
    }
}
