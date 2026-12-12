package com.momken.health.auth

/** Pure local collection operations; no network or account dependency. */
object LocalMedicalRecordCollection {
    fun add(records: List<MedicalRecord>, record: MedicalRecord): List<MedicalRecord> {
        require(record.title.isNotBlank()) { "Record title is required" }
        require(records.none { it.id == record.id }) { "Record already exists" }
        return records + record
    }

    fun update(records: List<MedicalRecord>, record: MedicalRecord): List<MedicalRecord> {
        require(record.title.isNotBlank()) { "Record title is required" }
        require(records.any { it.id == record.id }) { "Record not found" }
        return records.map { if (it.id == record.id) record else it }
    }

    fun delete(records: List<MedicalRecord>, id: String): List<MedicalRecord> =
        records.filterNot { it.id == id }
}
