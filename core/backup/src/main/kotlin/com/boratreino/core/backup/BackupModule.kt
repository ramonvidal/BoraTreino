package com.boratreino.core.backup

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class BackupModule {
    @Binds
    abstract fun bindFullBackup(impl: DefaultFullBackup): FullBackup

    @Binds
    @Singleton
    abstract fun bindAutoBackupScheduler(impl: WorkManagerAutoBackupScheduler): AutoBackupScheduler
}
