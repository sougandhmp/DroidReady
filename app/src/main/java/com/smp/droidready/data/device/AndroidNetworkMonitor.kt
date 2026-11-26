package com.smp.droidready.data.device

import android.content.Context
import android.net.ConnectivityManager
import com.smp.droidready.domain.repository.NetworkMonitor
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidNetworkMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : NetworkMonitor {
    override fun isMetered(): Boolean =
        context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered
}
