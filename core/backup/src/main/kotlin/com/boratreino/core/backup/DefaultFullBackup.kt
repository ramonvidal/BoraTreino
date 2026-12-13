package com.boratreino.core.backup

import com.boratreino.core.data.BackupPreview
import com.boratreino.core.data.BackupRepository
import com.boratreino.core.model.BackupData
import com.boratreino.core.settings.BodySettings
import kotlinx.coroutines.flow.first
import javax.inject.Inject

internal class DefaultFullBackup @Inject constructor(
    private val repository: BackupRepository,
    private val body: BodySettings,
) : FullBackup {

    override suspend fun export(): String {
        val data = repository.exportData()
        val profile = body.profile.first()
        val weights = body.weights.first()
        return repository.encode(data.copy(body = profile, weights = weights))
    }

    override fun preview(text: String): BackupPreview = repository.preview(text)

    override suspend fun import(data: BackupData) {
        repository.import(data)
        // Weights oldest first: addWeight also moves an existing profile's weight to the one it just got.
        data.weights.sortedBy { it.date }.forEach { body.addWeight(it.date, it.kg) }
        data.body?.let { body.setProfile(it) }
    }

    override fun suggestedFileName(): String = repository.suggestedFileName()
}
