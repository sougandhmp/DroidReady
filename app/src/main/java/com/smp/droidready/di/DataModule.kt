package com.smp.droidready.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.smp.droidready.BuildConfig
import com.smp.droidready.data.local.ContentDao
import com.smp.droidready.data.local.DroidReadyDatabase
import com.smp.droidready.data.local.QuestionStateDao
import com.smp.droidready.data.remote.ContentApi
import com.smp.droidready.data.remote.RetrofitContentDataSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// The same file earlier versions used, so settings and progress carry over.
private val Context.progressDataStore by preferencesDataStore(
    name = "progress",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Creates the objects that come from libraries: Room, Retrofit and DataStore. */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): DroidReadyDatabase =
        DroidReadyDatabase.create(context)

    @Provides
    fun contentDao(database: DroidReadyDatabase): ContentDao = database.contentDao()

    @Provides
    fun questionStateDao(database: DroidReadyDatabase): QuestionStateDao =
        database.questionStateDao()

    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        context.progressDataStore

    @Provides
    @Singleton
    fun contentApi(): ContentApi =
        RetrofitContentDataSource.createApi(BuildConfig.CONTENT_BASE_URL)
}
