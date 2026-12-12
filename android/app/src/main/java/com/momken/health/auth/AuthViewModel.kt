package com.momken.health.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val phone: String = "", val otp: String = "", val step: AuthStep = AuthStep.LOCAL_SETUP,
    val loading: Boolean = false, val message: String? = null, val error: String? = null,
    val session: UserSession? = null, val profile: PatientProfile = PatientProfile(userId = "local-device"),
    val profileLoading: Boolean = false, val profileSaved: Boolean = false,
    val dashboard: HealthDashboard = HealthDashboard(), val records: List<MedicalRecord> = emptyList(),
    val healthDataLoading: Boolean = false, val roles: List<String> = emptyList(), val rolesLoaded: Boolean = false,
    val attachments: List<LocalHealthAttachment> = emptyList()
)
enum class AuthStep { LOCAL_SETUP, PHONE, OTP, SIGNED_IN }

class AuthViewModel(
    private val repository: AuthRepository,
    private val sessions: SessionStore,
    private val vault: AndroidLocalHealthVault
) : ViewModel() {
    private val localSnapshotResult = runCatching(vault::read)
    private val localSnapshot = localSnapshotResult.getOrElse { LocalHealthSnapshot() }
    private val restoredSession = sessions.read()
    private val mutable = MutableStateFlow(
        AuthUiState(
            step = if (localSnapshot.onboardingComplete) AuthStep.SIGNED_IN else AuthStep.LOCAL_SETUP,
            session = restoredSession, profile = localSnapshot.profile,
            dashboard = localSnapshot.dashboard, records = localSnapshot.records, attachments = localSnapshot.attachments,
            error = if (localSnapshotResult.isFailure) "تعذّر فتح الملف الصحي المحلي المحمي. لن يتم استبدال بياناته تلقائيًا." else null
        )
    )
    val state = mutable.asStateFlow()

    /** First-run setup is entirely on-device; it does not create an account or call the API. */
    fun completeLocalSetup() {
        val current = mutable.value
        if (current.profile.fullName.isBlank()) {
            mutable.value = current.copy(error = "أدخل الاسم للمتابعة")
            return
        }
        val dashboard = localDashboard(current)
        runCatching { persistLocal(current.copy(dashboard = dashboard, step = AuthStep.SIGNED_IN), onboardingComplete = true) }
            .onSuccess { mutable.value = current.copy(step = AuthStep.SIGNED_IN, dashboard = dashboard, message = "تم إنشاء ملفك الصحي محليًا على هذا الجهاز", error = null) }
            .onFailure { mutable.value = current.copy(error = "تعذّر حفظ الملف الصحي محليًا. لم يتم إرسال بياناتك إلى الخادم.") }
    }

    fun updateProfile(transform: (PatientProfile) -> PatientProfile) {
        mutable.value = mutable.value.copy(profile = transform(mutable.value.profile), profileSaved = false, error = null)
    }

    /** Saving a health profile never uploads it, even when an account session exists. */
    fun saveProfile() {
        val current = mutable.value
        if (current.profile.fullName.isBlank()) {
            mutable.value = current.copy(error = "أدخل الاسم الكامل")
            return
        }
        val dashboard = localDashboard(current)
        runCatching { persistLocal(current.copy(dashboard = dashboard), onboardingComplete = true) }
            .onSuccess { mutable.value = current.copy(dashboard = dashboard, profileLoading = false, profileSaved = true, message = "تم حفظ الملف الصحي على هذا الجهاز", error = null) }
            .onFailure { mutable.value = current.copy(profileLoading = false, error = "تعذّر حفظ الملف الصحي محليًا") }
    }

    fun addMedicalRecord(title: String, recordType: String, facility: String, clinician: String, date: String, summary: String) {
        val current = mutable.value
        if (title.isBlank()) { mutable.value = current.copy(error = "أدخل عنوان السجل الطبي"); return }
        val allowedTypes = setOf("visit", "lab", "imaging", "prescription", "vaccination", "discharge", "other")
        if (recordType !in allowedTypes) { mutable.value = current.copy(error = "نوع السجل الطبي غير صالح"); return }
        if (date.isNotBlank() && runCatching { java.time.LocalDate.parse(date) }.isFailure) { mutable.value = current.copy(error = "أدخل التاريخ بصيغة YYYY-MM-DD"); return }
        val record = MedicalRecord(java.util.UUID.randomUUID().toString(), title.trim(), recordType, facility.trim(), clinician.trim(), date.ifBlank { java.time.LocalDate.now().toString() }, summary.trim())
        commitLocalRecords(current, LocalMedicalRecordCollection.add(current.records, record), "تم حفظ السجل الطبي على هذا الجهاز")
    }

    fun updateMedicalRecord(record: MedicalRecord) {
        val current = mutable.value
        if (record.id.startsWith("demo-")) { mutable.value = current.copy(error = "لا يمكن تعديل بيانات المعاينة التجريبية"); return }
        if (record.title.isBlank()) { mutable.value = current.copy(error = "أدخل عنوان السجل الطبي"); return }
        if (record.date.isNotBlank() && runCatching { java.time.LocalDate.parse(record.date) }.isFailure) { mutable.value = current.copy(error = "أدخل التاريخ بصيغة YYYY-MM-DD"); return }
        if (current.records.none { it.id == record.id }) { mutable.value = current.copy(error = "السجل المحلي غير موجود"); return }
        commitLocalRecords(current, LocalMedicalRecordCollection.update(current.records, record.copy(title = record.title.trim(), facility = record.facility.trim(), clinician = record.clinician.trim(), summary = record.summary.trim())), "تم تحديث السجل الطبي محليًا")
    }

    fun deleteMedicalRecord(id: String) {
        val current = mutable.value
        if (id.startsWith("demo-")) { mutable.value = current.copy(error = "لا يمكن حذف بيانات المعاينة التجريبية"); return }
        if (current.records.none { it.id == id }) return
        commitLocalRecords(current.copy(attachments = current.attachments.map { if (it.linkedRecordId == id) it.copy(linkedRecordId = null) else it }), LocalMedicalRecordCollection.delete(current.records, id), "تم حذف السجل من هذا الجهاز")
    }

    fun importHealthAttachment(uri: Uri, linkedRecordId: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val store = LocalAttachmentVaultRegistry.current ?: error("Local attachment storage is unavailable")
                store.importDocument(uri, linkedRecordId)
            }
            mutable.value = if (result.isSuccess) {
                val item = result.getOrThrow()
                mutable.value.copy(attachments = mutable.value.attachments + item, message = "تم حفظ المرفق مشفرًا على هذا الجهاز", error = null)
            } else mutable.value.copy(error = "تعذّر استيراد المرفق إلى التخزين المحلي الآمن")
        }
    }

    fun deleteHealthAttachment(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val store = LocalAttachmentVaultRegistry.current ?: error("Local attachment storage is unavailable")
                store.deleteDocument(id)
            }
            mutable.value = if (result.isSuccess) mutable.value.copy(attachments = mutable.value.attachments.filterNot { it.id == id }, message = "تم حذف المرفق من هذا الجهاز", error = null)
            else mutable.value.copy(error = "تعذّر حذف المرفق المحلي")
        }
    }

    private fun commitLocalRecords(current: AuthUiState, records: List<MedicalRecord>, message: String) {
        val updated = current.copy(records = records, dashboard = current.dashboard.copy(medicalRecordCount = records.size))
        runCatching { persistLocal(updated, onboardingComplete = true) }
            .onSuccess { mutable.value = updated.copy(message = message, error = null) }
            .onFailure { mutable.value = current.copy(error = "تعذّر حفظ التغيير في الملف الصحي المحلي") }
    }

    private fun localDashboard(current: AuthUiState) = current.dashboard.copy(
        hasProfile = current.profile.fullName.isNotBlank(), fullName = current.profile.fullName, bloodType = current.profile.bloodType,
        heightCm = current.profile.heightCm.toDoubleOrNull(), weightKg = current.profile.weightKg.toDoubleOrNull(),
        bmi = null, allergies = current.profile.allergies, conditions = current.profile.conditions,
        medicalRecordCount = current.records.size
    )

    private fun persistLocal(current: AuthUiState, onboardingComplete: Boolean) {
        val profile = current.profile.copy(userId = "local-device")
        vault.update { stored -> stored.copy(profile = profile, dashboard = current.dashboard, records = current.records, onboardingComplete = onboardingComplete, attachments = current.attachments) }
    }

    /** Refreshes the in-memory UI after an explicitly confirmed local backup restore. */
    fun refreshLocalDataAfterRestore() {
        runCatching(vault::read)
            .onSuccess { snapshot ->
                mutable.value = mutable.value.copy(
                    step = if (snapshot.onboardingComplete) AuthStep.SIGNED_IN else AuthStep.LOCAL_SETUP,
                    profile = snapshot.profile,
                    dashboard = snapshot.dashboard,
                    records = snapshot.records,
                    attachments = snapshot.attachments,
                    message = "تم تحديث واجهة الملف الصحي من النسخة المستعادة",
                    error = null
                )
            }
            .onFailure {
                mutable.value = mutable.value.copy(error = "تعذّر إعادة تحميل الملف الصحي المحلي بعد الاستعادة")
            }
    }

    fun onPhoneChanged(value: String) { mutable.value = mutable.value.copy(phone = value, error = null) }
    fun onOtpChanged(value: String) { mutable.value = mutable.value.copy(otp = PhoneNumber.digitsOnly(value).take(6), error = null) }

    /** Optional account linking. It does not import or upload health records. */
    fun requestOtp() {
        val current = mutable.value
        val phone = PhoneNumber.toE164(current.phone)
        if (phone == null) { mutable.value = current.copy(error = "أدخل رقم هاتف صحيحًا مع رمز الدولة"); return }
        mutable.value = current.copy(loading = true, error = null, message = null)
        viewModelScope.launch {
            runCatching { repository.requestOtp(phone) }
                .onSuccess { mutable.value = mutable.value.copy(phone = phone, step = AuthStep.OTP, loading = false, message = "تم إرسال رمز التحقق") }
                .onFailure { mutable.value = mutable.value.copy(loading = false, error = it.message ?: "حدث خطأ غير متوقع") }
        }
    }

    fun verifyOtp() {
        val current = mutable.value
        if (!PhoneNumber.isValidOtp(current.otp)) { mutable.value = current.copy(error = "أدخل رمزًا مكوّنًا من 6 أرقام"); return }
        mutable.value = current.copy(loading = true, error = null, message = null)
        viewModelScope.launch {
            runCatching {
                val phone = PhoneNumber.toE164(mutable.value.phone) ?: error("رقم الهاتف غير صحيح")
                repository.verifyOtp(phone, mutable.value.otp)
            }.onSuccess {
                mutable.value = mutable.value.copy(loading = false, step = AuthStep.SIGNED_IN, session = it, message = "تم ربط الحساب. بياناتك الصحية ما زالت محلية")
            }.onFailure { mutable.value = mutable.value.copy(loading = false, error = it.message ?: "تعذّر التحقق من الرمز") }
        }
    }

    fun startAccountLink() { mutable.value = mutable.value.copy(step = AuthStep.PHONE, otp = "", error = null, message = "ربط الحساب اختياري ولا يرفع بياناتك الصحية") }
    fun editPhone() { mutable.value = mutable.value.copy(step = AuthStep.PHONE, otp = "", error = null, message = null) }

    /** Disconnects the optional account while retaining every local health record. */
    fun signOut() {
        sessions.clear()
        mutable.value = mutable.value.copy(session = null, roles = emptyList(), rolesLoaded = false, message = "تم فصل الحساب. ملفك الصحي المحلي ما زال محفوظًا", error = null)
    }
}
