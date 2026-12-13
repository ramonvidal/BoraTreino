package com.boratreino.core.backup

/** Turns the weekly automatic backup on and off. Never part of logging a set. */
interface AutoBackupScheduler {
    /** Turns it on for [folderUri], a document tree Uri (as text) the owner picked and a permission was taken for. */
    fun enable(folderUri: String)

    /** Turns it off. The folder choice and the files already written stay. */
    fun disable()

    /** Writes a backup now, in the background. */
    fun runNow()

    /** Re-arms (or cancels) the weekly work to match the stored choice; the app calls it on every start. */
    fun reschedule()

    /** The display name of the folder behind [folderUri], or null when it cannot be read any more. */
    fun folderName(folderUri: String): String?
}
