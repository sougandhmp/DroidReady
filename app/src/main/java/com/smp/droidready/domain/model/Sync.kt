package com.smp.droidready.domain.model

enum class SyncError {
    NoConnection,
    Unreachable,
    Server,
    /** The download doesn't match version.json, usually while a new release spreads. */
    ContentMismatch,
    InvalidContent,
    AppTooOld,
    Storage,
    ;

    /** Whether trying again later, without any change, could succeed. */
    val isTemporary: Boolean get() = this != InvalidContent && this != AppTooOld
}

sealed interface SyncResult {
    data class Updated(val version: Int) : SyncResult
    data object UpToDate : SyncResult
    /** Not attempted, because the user only wants updates over Wi-Fi. */
    data object WaitingForWifi : SyncResult
    data class Failed(val error: SyncError) : SyncResult
}

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Failed(val error: SyncError) : SyncStatus
}
