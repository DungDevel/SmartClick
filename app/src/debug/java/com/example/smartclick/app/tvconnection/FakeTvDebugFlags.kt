package com.example.smartclick.app.tvconnection

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

object FakeTvDebugFlags {
    val failCasts = AtomicBoolean(false)
    val videoDurationMs = AtomicLong(0L)
}
