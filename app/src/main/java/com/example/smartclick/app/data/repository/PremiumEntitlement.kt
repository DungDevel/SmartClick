package com.example.smartclick.app.data.repository

import com.example.smartclick.app.domain.model.AuthState
import java.security.MessageDigest

/** Returns the opaque account identifier expected by Google Play Billing. */
fun obfuscatedAccountId(firebaseUid: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(firebaseUid.toByteArray(Charsets.UTF_8))
    val hexChars = "0123456789abcdef"
    return buildString(digest.size * 2) {
        digest.forEach { byte ->
            val value = byte.toInt() and 0xff
            append(hexChars[value ushr 4])
            append(hexChars[value and 0x0f])
        }
    }
}

/** A purchase or local test entitlement is visible only to its signed-in owner. */
fun isPremiumForAccount(
    authState: AuthState,
    purchaseAccountHashes: Set<String>,
    testOwnerUidHash: String?
): Boolean {
    val uid = (authState as? AuthState.SignedIn)?.user?.uid ?: return false
    val accountHash = obfuscatedAccountId(uid)
    return accountHash in purchaseAccountHashes || accountHash == testOwnerUidHash
}
