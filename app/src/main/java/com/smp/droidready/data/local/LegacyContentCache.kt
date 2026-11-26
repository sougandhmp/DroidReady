package com.smp.droidready.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/** Files that earlier versions of the app downloaded. Room replaces them. */
fun interface LegacyContentCache {
    fun delete()
}

class FileLegacyContentCache @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : LegacyContentCache {
    override fun delete() {
        File(context.filesDir, "content").deleteRecursively()
    }
}
