package com.example.smartclick.app.ads

object AdGuard {
    private const val GRACE_PERIOD_MS = 60_000L

    fun shouldSuppress(lastPairedAt: Long, now: Long = System.currentTimeMillis()): Boolean {
        if (lastPairedAt <= 0L) return false
        val diff = now - lastPairedAt
        if (diff < 0L) return false
        return diff < GRACE_PERIOD_MS
    }
}
