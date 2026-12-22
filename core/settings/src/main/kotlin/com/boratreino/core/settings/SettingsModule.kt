package com.boratreino.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object SettingsModule {
    private const val DATASTORE_NAME = "settings"

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile(DATASTORE_NAME) }

    @Provides
    @Singleton
    fun provideTrainingSettings(dataStore: DataStore<Preferences>): TrainingSettings =
        DataStoreTrainingSettings(dataStore)

    @Provides
    @Singleton
    fun provideHealthSettings(dataStore: DataStore<Preferences>): HealthSettings =
        DataStoreHealthSettings(dataStore)

    @Provides
    @Singleton
    fun provideBodySettings(dataStore: DataStore<Preferences>): BodySettings =
        DataStoreBodySettings(dataStore)

    @Provides
    @Singleton
    fun provideBackupSettings(dataStore: DataStore<Preferences>): BackupSettings =
        DataStoreBackupSettings(dataStore)

    @Provides
    @Singleton
    fun provideTodayOrderSettings(dataStore: DataStore<Preferences>): TodayOrderSettings =
        DataStoreTodayOrderSettings(dataStore)
}
