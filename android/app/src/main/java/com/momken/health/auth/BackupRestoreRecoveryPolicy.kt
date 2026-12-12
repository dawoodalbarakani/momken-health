package com.momken.health.auth

enum class BackupRestoreRecoveryDecision {
    KEEP_NEW,
    RESTORE_OLD,
    KEEP_OLD,
    BLOCK_AND_PRESERVE_JOURNAL
}

/** Deterministic recovery decision based on the durable vault commit marker (snapshot hash). */
object BackupRestoreRecoveryPolicy {
    fun decide(activeSnapshotHash: String?, targetSnapshotHash: String, rollbackExists: Boolean): BackupRestoreRecoveryDecision =
        when {
            activeSnapshotHash == null -> BackupRestoreRecoveryDecision.BLOCK_AND_PRESERVE_JOURNAL
            activeSnapshotHash == targetSnapshotHash -> BackupRestoreRecoveryDecision.KEEP_NEW
            rollbackExists -> BackupRestoreRecoveryDecision.RESTORE_OLD
            else -> BackupRestoreRecoveryDecision.KEEP_OLD
        }
}

