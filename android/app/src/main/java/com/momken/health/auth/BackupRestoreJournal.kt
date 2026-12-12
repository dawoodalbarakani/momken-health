package com.momken.health.auth

import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

internal data class BackupRestoreJournalEntry(
    val stageDirectory: String,
    val rollbackDirectory: String,
    val targetSnapshotHash: String
)

/** Durable, atomic marker for recovering interrupted multi-file local restore transactions. */
internal object BackupRestoreJournal {
    private const val FILE_NAME = "health-attachments-restore.journal"

    fun write(parent: File, entry: BackupRestoreJournalEntry) {
        validate(entry)
        val atomic = AtomicFile(File(parent, FILE_NAME))
        var stream: java.io.FileOutputStream? = null
        try {
            stream = atomic.startWrite()
            val bytes = JSONObject()
                .put("version", 1)
                .put("stage_directory", entry.stageDirectory)
                .put("rollback_directory", entry.rollbackDirectory)
                .put("target_snapshot_sha256", entry.targetSnapshotHash)
                .toString().toByteArray(StandardCharsets.UTF_8)
            stream.write(bytes)
            stream.fd.sync()
            atomic.finishWrite(stream)
            stream = null
        } catch (error: Throwable) {
            stream?.let(atomic::failWrite)
            throw error
        }
    }

    fun read(parent: File): BackupRestoreJournalEntry? {
        val atomic = AtomicFile(File(parent, FILE_NAME))
        val raw = try {
            atomic.openRead().use { String(it.readBytes(), StandardCharsets.UTF_8) }
        } catch (_: java.io.FileNotFoundException) {
            return null
        }
        val json = JSONObject(raw)
        require(json.optInt("version", -1) == 1) { "Unsupported local restore journal version" }
        return BackupRestoreJournalEntry(
            json.getString("stage_directory"),
            json.getString("rollback_directory"),
            json.getString("target_snapshot_sha256")
        ).also(::validate)
    }

    fun delete(parent: File) {
        AtomicFile(File(parent, FILE_NAME)).delete()
    }

    fun snapshotHash(snapshot: LocalHealthSnapshot): String =
        MessageDigest.getInstance("SHA-256")
            .digest(LocalHealthVaultCodec.encode(snapshot).toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun validate(entry: BackupRestoreJournalEntry) {
        require(entry.stageDirectory.matches(Regex("health-attachments-stage-[0-9a-fA-F-]{36}"))) {
            "Invalid restore staging directory in journal"
        }
        require(entry.rollbackDirectory.matches(Regex("health-attachments-rollback-[0-9a-fA-F-]{36}"))) {
            "Invalid restore rollback directory in journal"
        }
        require(entry.targetSnapshotHash.matches(Regex("[0-9a-f]{64}"))) {
            "Invalid target snapshot digest in journal"
        }
    }
}

