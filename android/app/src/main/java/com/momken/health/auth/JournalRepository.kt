package com.momken.health.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

data class JournalEntry(
    val id: String,
    val category: String,
    val title: String,
    val note: String,
    val moodScore: Int?,
    val energyScore: Int?,
    val isPrivate: Boolean = true,
    val occurredAt: String,
    val createdAt: String
)

/** Personal journal entries are always stored in the encrypted device vault. */
class JournalRepository {
    suspend fun list(token: String): List<JournalEntry> = withContext(Dispatchers.IO) {
        LocalHealthVaultRegistry.current?.read()?.journalEntries?.sortedByDescending { it.occurredAt }
            ?: error("التخزين الصحي المحلي غير مهيأ")
    }

    suspend fun createMoodEntry(token: String, title: String, mood: Int, energy: Int, note: String, isPrivate: Boolean = true): JournalEntry = withContext(Dispatchers.IO) {
        require(mood in 1..5 && energy in 1..5)
        save(JournalEntry(UUID.randomUUID().toString(), "mood", title.trim(), note.trim(), mood, energy, isPrivate, Instant.now().toString(), Instant.now().toString()))
    }

    suspend fun createNoteEntry(token: String, title: String, note: String, isPrivate: Boolean = true): JournalEntry = withContext(Dispatchers.IO) {
        require(title.isNotBlank())
        save(JournalEntry(UUID.randomUUID().toString(), "personal", title.trim(), note.trim(), null, null, isPrivate, Instant.now().toString(), Instant.now().toString()))
    }

    suspend fun delete(token: String, id: String) = withContext(Dispatchers.IO) {
        require(id.matches(Regex("[A-Za-z0-9-]{1,64}")))
        val vault = LocalHealthVaultRegistry.current ?: error("التخزين الصحي المحلي غير مهيأ")
        vault.update { snapshot -> snapshot.copy(journalEntries = snapshot.journalEntries.filterNot { it.id == id }) }
    }

    private fun save(entry: JournalEntry): JournalEntry {
        val vault = LocalHealthVaultRegistry.current ?: error("التخزين الصحي المحلي غير مهيأ")
        vault.update { snapshot -> snapshot.copy(journalEntries = snapshot.journalEntries + entry) }
        return entry
    }
}
