package com.smp.droidready.core.di

import javax.inject.Qualifier

/** For blocking input and output. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** For CPU work such as parsing and searching. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher
