package com.example.smartclick.app.ads

/** Small clock-driven state holder so fullscreen-show recovery can be unit tested. */
internal class AdShowingState(private val timeoutMs: Long) {
    private var shownAt: Long? = null

    fun setShowing(now: Long) {
        shownAt = now
    }

    fun reset() {
        shownAt = null
    }

    fun isShowing(now: Long): Boolean {
        val startedAt = shownAt ?: return false
        if (now - startedAt >= timeoutMs) {
            shownAt = null
            return false
        }
        return true
    }
}
