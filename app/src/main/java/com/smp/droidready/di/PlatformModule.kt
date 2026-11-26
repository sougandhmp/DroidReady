package com.smp.droidready.di

import com.smp.droidready.core.di.DefaultDispatcher
import com.smp.droidready.core.di.IoDispatcher
import com.smp.droidready.data.repository.TimeSource
import com.smp.droidready.domain.usecase.StudyDays
import com.smp.droidready.domain.usecase.Today
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Threads and time, which tests replace. */
@Module
@InstallIn(SingletonComponent::class)
object PlatformModule {
    @Provides
    @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @DefaultDispatcher
    fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    fun today(): Today = Today { StudyDays.today() }

    @Provides
    fun timeSource(): TimeSource = TimeSource { System.currentTimeMillis() }
}
