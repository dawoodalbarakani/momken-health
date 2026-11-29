package com.momken.health
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momken.health.auth.*

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
  val sessions=AndroidSessionStore(applicationContext);val factory=AuthViewModelFactory(AuthRepository(sessions),sessions)
  setContent { val vm:AuthViewModel=viewModel(factory=factory);MomkenHealthTheme{AuthScreen(vm)} }
 }
}
private val Ink=Color(0xFF172B4D)
private val Teal=Color(0xFF087E80)
private val Canvas=Color(0xFFF5F8F8)
private val Muted=Color(0xFF657581)
@Composable private fun MomkenHealthTheme(content: @Composable () -> Unit){
 MaterialTheme(colorScheme=lightColorScheme(primary=Teal,onPrimary=Color.White,background=Canvas,surface=Color.White,onSurface=Ink,error=Color(0xFFB42318)),content=content)
}
@Composable private fun AuthScreen(vm:AuthViewModel){
 val state by vm.state.collectAsState()
 CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl){
  Surface(Modifier.fillMaxSize(),color=Canvas){
   Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=24.dp,vertical=28.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
    Box(Modifier.size(68.dp).background(Teal.copy(alpha=.10f),CircleShape),contentAlignment=Alignment.Center){Icon(Icons.Default.Favorite,null,tint=Teal,modifier=Modifier.size(32.dp))}
    Spacer(Modifier.height(18.dp));Text("مُمكِن صحة",fontSize=28.sp,fontWeight=FontWeight.Bold,color=Ink)
    Spacer(Modifier.height(6.dp));Text("رعايتك الصحية، في مكان واحد",fontSize=14.sp,color=Muted)
    Spacer(Modifier.height(28.dp))
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(28.dp),color=Color.White,shadowElevation=2.dp){
     Column(Modifier.padding(22.dp),horizontalAlignment=Alignment.End){
      when(state.step){
       AuthStep.PHONE->{
        Text("مرحبًا بك",fontSize=22.sp,fontWeight=FontWeight.Bold,color=Ink);Spacer(Modifier.height(8.dp))
        Text("أدخل رقم هاتفك للبدء أو للوصول إلى سجلك الصحي.",fontSize=14.sp,color=Muted,textAlign=TextAlign.Start)
        Spacer(Modifier.height(22.dp));Text("رقم الهاتف",fontWeight=FontWeight.SemiBold,color=Ink);Spacer(Modifier.height(8.dp))
        OutlinedTextField(value=state.phone,onValueChange=vm::onPhoneChanged,modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("7XXXXXXXX")},prefix={Text("+967")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone),shape=RoundedCornerShape(14.dp))
        Spacer(Modifier.height(18.dp));PrimaryAction("إرسال رمز التحقق",state.loading,vm::requestOtp)
       }
       AuthStep.OTP->{
        Text("تحقق من رقمك",fontSize=22.sp,fontWeight=FontWeight.Bold,color=Ink);Spacer(Modifier.height(8.dp))
        Text("أدخل الرمز المكوّن من 6 أرقام الذي أرسلناه إلى \${state.phone}",fontSize=14.sp,color=Muted)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(value=state.otp,onValueChange=vm::onOtpChanged,modifier=Modifier.fillMaxWidth(),singleLine=true,placeholder={Text("000000")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword),shape=RoundedCornerShape(14.dp))
        if(BuildConfig.DEBUG&&BuildConfig.DEV_OTP_HINT.isNotBlank()){
         Spacer(Modifier.height(12.dp));Surface(color=Color(0xFFEAF6F3),shape=RoundedCornerShape(12.dp)){
          Column(Modifier.fillMaxWidth().padding(12.dp)){Text("وضع التطوير",fontWeight=FontWeight.Bold,color=Teal,fontSize=12.sp);Text("رمز الاختبار: \${BuildConfig.DEV_OTP_HINT}",fontWeight=FontWeight.SemiBold,color=Ink,fontSize=16.sp)}
         }
        }
        Spacer(Modifier.height(18.dp));PrimaryAction("تأكيد الرمز",state.loading,vm::verifyOtp)
        Spacer(Modifier.height(8.dp));OutlinedButton(onClick=vm::editPhone,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp)){Text("تغيير رقم الهاتف")}
       }
       AuthStep.SIGNED_IN->{
        Text("ملفي الصحي",fontSize=22.sp,fontWeight=FontWeight.Bold,color=Ink)
        Spacer(Modifier.height(6.dp));Text("معلوماتك الأساسية وسجلّك الصحي الشخصي",fontSize=13.sp,color=Muted)
        Spacer(Modifier.height(8.dp));Text("حساب المريض: \${state.session?.userId.orEmpty()}",fontSize=11.sp,color=Muted)
        if(state.profileLoading){Spacer(Modifier.height(12.dp));LinearProgressIndicator(Modifier.fillMaxWidth())}
        Spacer(Modifier.height(16.dp));ProfileField("الاسم الكامل",state.profile.fullName){v->vm.updateProfile{it.copy(fullName=v)}}
        ProfileField("تاريخ الميلاد (YYYY-MM-DD)",state.profile.dateOfBirth){v->vm.updateProfile{it.copy(dateOfBirth=v)}}
        ProfileField("الجنس (female / male / other)",state.profile.sex){v->vm.updateProfile{it.copy(sex=v)}}
        ProfileField("فصيلة الدم",state.profile.bloodType){v->vm.updateProfile{it.copy(bloodType=v)}}
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Box(Modifier.weight(1f)){ProfileField("الطول (سم)",state.profile.heightCm){v->vm.updateProfile{it.copy(heightCm=v)}}};Box(Modifier.weight(1f)){ProfileField("الوزن (كجم)",state.profile.weightKg){v->vm.updateProfile{it.copy(weightKg=v)}}}}
        ProfileField("اسم جهة اتصال الطوارئ",state.profile.emergencyContactName){v->vm.updateProfile{it.copy(emergencyContactName=v)}}
        ProfileField("هاتف جهة اتصال الطوارئ",state.profile.emergencyContactPhone){v->vm.updateProfile{it.copy(emergencyContactPhone=v)}}
        ProfileField("الحساسية",state.profile.allergies){v->vm.updateProfile{it.copy(allergies=v)}}
        ProfileField("الحالات والأمراض المزمنة",state.profile.conditions){v->vm.updateProfile{it.copy(conditions=v)}}
        Spacer(Modifier.height(16.dp));PrimaryAction("حفظ الملف الصحي",state.profileLoading,vm::saveProfile)
        Spacer(Modifier.height(8.dp));OutlinedButton(onClick=vm::signOut,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp)){Text("تسجيل الخروج")}
       }
      }
      state.error?.let{Spacer(Modifier.height(12.dp));Text(it,color=MaterialTheme.colorScheme.error,fontSize=13.sp)}
      state.message?.let{Spacer(Modifier.height(12.dp));Text(it,color=Teal,fontSize=13.sp)}
     }
    }
    Spacer(Modifier.height(20.dp));Text("بياناتك الصحية ملكك. لا نشاركها دون موافقتك.",fontSize=12.sp,color=Muted,textAlign=TextAlign.Center)
   }
  }
 }
}
@Composable private fun PrimaryAction(label:String,loading:Boolean,onClick:()->Unit){
 Button(onClick=onClick,enabled=!loading,modifier=Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=Teal)){
  if(loading)CircularProgressIndicator(Modifier.size(20.dp),color=Color.White,strokeWidth=2.dp) else Text(label,fontWeight=FontWeight.SemiBold)
 }
}

@Composable private fun ProfileField(label:String,value:String,onValueChange:(String)->Unit){
 Column(Modifier.fillMaxWidth().padding(bottom=10.dp)){
  Text(label,fontWeight=FontWeight.SemiBold,color=Ink,fontSize=13.sp);Spacer(Modifier.height(5.dp))
  OutlinedTextField(value=value,onValueChange=onValueChange,modifier=Modifier.fillMaxWidth(),singleLine=true,shape=RoundedCornerShape(12.dp),textStyle=MaterialTheme.typography.bodyMedium)
 }
}
