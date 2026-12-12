package com.momken.health.auth

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupRestoreRecoveryPolicyTest {
    @Test fun commitsWhenVaultContainsTheTargetSnapshotAfterProcessDeath() {
        assertEquals(BackupRestoreRecoveryDecision.KEEP_NEW,
            BackupRestoreRecoveryPolicy.decide("new", "new", rollbackExists = true))
    }

    @Test fun rollsBackWhenVaultStillContainsThePreviousSnapshot() {
        assertEquals(BackupRestoreRecoveryDecision.RESTORE_OLD,
            BackupRestoreRecoveryPolicy.decide("old", "new", rollbackExists = true))
    }

    @Test fun keepsOriginalDirectoryWhenCrashHappenedBeforeFirstRename() {
        assertEquals(BackupRestoreRecoveryDecision.KEEP_OLD,
            BackupRestoreRecoveryPolicy.decide("old", "new", rollbackExists = false))
    }

    @Test fun refusesAmbiguousRecoveryWhenRollbackAndActiveDataAreMissing() {
        assertEquals(BackupRestoreRecoveryDecision.BLOCK_AND_PRESERVE_JOURNAL,
            BackupRestoreRecoveryPolicy.decide(null, "new", rollbackExists = false))
    }
}

