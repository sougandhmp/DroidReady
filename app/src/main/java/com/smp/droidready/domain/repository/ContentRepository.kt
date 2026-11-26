package com.smp.droidready.domain.repository

import com.smp.droidready.domain.model.StudyContent
import com.smp.droidready.domain.model.SyncResult
import com.smp.droidready.domain.model.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ContentRepository {
    /** The saved content, updated whenever a sync changes it. Works offline. */
    val content: Flow<StudyContent>

    val syncStatus: StateFlow<SyncStatus>

    /** When the content was last confirmed to be the latest, or null if never. */
    val lastSynced: Flow<Long?>

    /** The version of the saved content, or null before the first download. */
    suspend fun contentVersion(): Int?

    /** Downloads new content if the server has a higher version. */
    suspend fun sync(): SyncResult
}
