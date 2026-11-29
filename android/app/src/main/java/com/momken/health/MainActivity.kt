package com.momken.health
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
   Column(Modifier.fillMaxSize().padding(horizontal=24.dp,vertical=28.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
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
        Text("أهلًا بك في مُمكِن صحة",fontSize=21.sp,fontWeight=FontWeight.Bold,color=Ink);Spacer(Modifier.height(10.dp))
        Text("تم التحقق من رقم هاتفك وإنشاء جلسة آمنة.",fontSize=14.sp,color=Muted);Spacer(Modifier.height(12.dp))
        Text("معرّف الحساب: \${state.session?.userId.orEmpty()}",fontSize=12.sp,color=Muted);Spacer(Modifier.height(18.dp))
        PrimaryAction("تسجيل الخروج",false,vm::signOut)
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