package com.example.smartclick.app.tvconnection.adb

import android.util.Base64
import com.example.smartclick.app.domain.connection.AdbKeyMaterial
import com.example.smartclick.app.domain.connection.Credentials
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.math.BigInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdbCredentialFactory @Inject constructor() {
    fun createCredentials(): Credentials {
        val pair = KeyPairGenerator.getInstance("RSA").run {
            initialize(RSA_BITS)
            generateKeyPair()
        }
        val publicAuthBytes = encodePublicAuthBytes(pair.public as RSAPublicKey)
        return Credentials(
            mapOf(
                PRIVATE_KEY to Base64.encodeToString(pair.private.encoded, Base64.NO_WRAP),
                PUBLIC_KEY_AUTH to Base64.encodeToString(publicAuthBytes, Base64.NO_WRAP)
            )
        )
    }

    fun keyMaterial(credentials: Credentials?): AdbKeyMaterial? {
        val values = credentials?.protocolValues ?: return null
        val privateKey = values[PRIVATE_KEY]?.let { Base64.decode(it, Base64.DEFAULT) } ?: return null
        val publicKey = values[PUBLIC_KEY_AUTH]?.let { Base64.decode(it, Base64.DEFAULT) } ?: return null
        return AdbKeyMaterial(privateKey, publicKey)
    }

    fun createPrivateKey(pkcs8Bytes: ByteArray): PrivateKey =
        KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(pkcs8Bytes))

    private fun encodePublicAuthBytes(publicKey: RSAPublicKey): ByteArray {
        val modulus = publicKey.modulus
        require(modulus.bitLength() == RSA_BITS) { "ADB keys must use RSA-2048" }
        val radix = BigInteger.ONE.shiftLeft(32)
        val r = BigInteger.ONE.shiftLeft(RSA_BITS)
        var n = modulus
        var rr = r.modPow(BigInteger.valueOf(2), modulus)
        val n0inv = modulus.mod(radix).modInverse(radix).negate().toInt()
        val modulusWords = IntArray(RSA_WORDS)
        val rrWords = IntArray(RSA_WORDS)
        repeat(RSA_WORDS) { index ->
            val nParts = n.divideAndRemainder(radix)
            n = nParts[0]
            modulusWords[index] = nParts[1].toInt()
            val rrParts = rr.divideAndRemainder(radix)
            rr = rrParts[0]
            rrWords[index] = rrParts[1].toInt()
        }

        val blob = ByteBuffer.allocate(ADB_RSA_STRUCT_BYTES).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(RSA_WORDS)
            .putInt(n0inv)
        modulusWords.forEach(blob::putInt)
        rrWords.forEach(blob::putInt)
        blob.putInt(publicKey.publicExponent.toInt())

        val encoded = Base64.encodeToString(blob.array(), Base64.NO_WRAP)
        return "$encoded smartclick@android\u0000".toByteArray(Charsets.US_ASCII)
    }

    companion object {
        const val PRIVATE_KEY = "adb_rsa_private_pkcs8"
        const val PUBLIC_KEY_AUTH = "adb_rsa_public_auth"
        private const val RSA_BITS = 2048
        private const val RSA_WORDS = RSA_BITS / 32
        private const val ADB_RSA_STRUCT_BYTES = 4 + 4 + RSA_BITS / 8 + RSA_BITS / 8 + 4
    }
}
