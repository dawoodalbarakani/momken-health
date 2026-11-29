package com.momken.health.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
 val phone:String="",val otp:String="",val step:AuthStep=AuthStep.PHONE,
 val loading:Boolean=false,val message:String?=null,val error:String?=null,val session:UserSession?=null, val profile:PatientProfile=PatientProfile(), val profileLoading:Boolean=false, val profileSaved:Boolean=false
)
enum class AuthStep { PHONE, OTP, SIGNED_IN }

class AuthViewModel(private val repository:AuthRepository,private val sessions:SessionStore):ViewModel() {
 private val restoredSession=sessions.read()
 private val mutable=MutableStateFlow(AuthUiState(step=if(restoredSession!=null) AuthStep.SIGNED_IN else AuthStep.PHONE,session=restoredSession))
 val state=mutable.asStateFlow()
 init { restoredSession?.let { loadProfile(it) } }
 private fun loadProfile(session:UserSession) { mutable.value=mutable.value.copy(profileLoading=true,error=null); viewModelScope.launch { runCatching { repository.getPatientProfile(session.accessToken) }.onSuccess { mutable.value=mutable.value.copy(profile=it,profileLoading=false) }.onFailure { mutable.value=mutable.value.copy(profileLoading=false,error=it.message?:"تعذّر تحميل الملف الصحي") } } }
 fun updateProfile(transform:(PatientProfile)->PatientProfile) { mutable.value=mutable.value.copy(profile=transform(mutable.value.profile),profileSaved=false,error=null) }
 fun saveProfile() { val session=mutable.value.session ?: return; mutable.value=mutable.value.copy(profileLoading=true,error=null,message=null); viewModelScope.launch { runCatching { repository.savePatientProfile(session.accessToken,mutable.value.profile) }.onSuccess { mutable.value=mutable.value.copy(profile=it,profileLoading=false,profileSaved=true,message="تم حفظ ملفك الصحي") }.onFailure { mutable.value=mutable.value.copy(profileLoading=false,error=it.message?:"تعذّر حفظ الملف الصحي") } } }
 fun onPhoneChanged(value:String){mutable.value=mutable.value.copy(phone=value,error=null)}
 fun onOtpChanged(value:String){mutable.value=mutable.value.copy(otp=PhoneNumber.digitsOnly(value).take(6),error=null)}
 fun requestOtp(){
  val current=mutable.value;val phone=PhoneNumber.toE164(current.phone)
  if(phone==null){mutable.value=current.copy(error="أدخل رقم هاتف صحيحًا مع رمز الدولة");return}
  mutable.value=current.copy(loading=true,error=null,message=null)
  viewModelScope.launch {
   runCatching{repository.requestOtp(phone)}
    .onSuccess{mutable.value=mutable.value.copy(phone=phone,step=AuthStep.OTP,loading=false,message="تم قبول طلب التحقق للرقم $phone")}
    .onFailure{mutable.value=mutable.value.copy(loading=false,error=it.message?:"حدث خطأ غير متوقع")}
  }
 }
 fun verifyOtp(){
  val current=mutable.value
  if(!PhoneNumber.isValidOtp(current.otp)){mutable.value=current.copy(error="أدخل رمزًا مكوّنًا من 6 أرقام");return}
  mutable.value=current.copy(loading=true,error=null,message=null)
  viewModelScope.launch {
   runCatching {
    val phone=PhoneNumber.toE164(mutable.value.phone)?:error("رقم الهاتف غير صحيح")
    repository.verifyOtp(phone,mutable.value.otp)
   }.onSuccess{mutable.value=mutable.value.copy(loading=false,step=AuthStep.SIGNED_IN,session=it,message="تم تسجيل الدخول بنجاح");loadProfile(it)}
    .onFailure{mutable.value=mutable.value.copy(loading=false,error=it.message?:"تعذّر التحقق من الرمز")}
  }
 }
 fun editPhone(){mutable.value=mutable.value.copy(step=AuthStep.PHONE,otp="",error=null,message=null)}
 fun signOut(){
  val current=mutable.value.session
  viewModelScope.launch {
   runCatching { current?.let { repository.logout(it.accessToken) } }
   sessions.clear()
   mutable.value=AuthUiState()
  }
 }
}
