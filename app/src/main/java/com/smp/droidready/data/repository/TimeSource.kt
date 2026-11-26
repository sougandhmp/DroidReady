package com.smp.droidready.data.repository

/** The current time in milliseconds, injected so tests control it. */
fun interface TimeSource {
    fun now(): Long
}
