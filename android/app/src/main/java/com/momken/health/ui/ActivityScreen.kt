package com.momken.health.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momken.health.auth.ActivityRepository
import com.momken.health.auth.PatientActivityEvent
import kotlinx.coroutines.launch

@Composable
fun ActivityScreen(language:String,token:String) {
    var events by remember { mutableStateOf<List<PatientActivityEvent>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }; var error by remember { mutableStateOf("") }
    val scope= rememberCoroutineScope(); val repo= remember { ActivityRepository() }
    LaunchedEffect(token) { if(token.isNotBlank()) runCatching { repo.list(token) }.onSuccess { events=it }.onFailure { error=it.message?:"Unable to load activity" }; loading=false }
    Column(Modifier.fillMaxSize().padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(if(language=="ar") "سجل النشاط الصحي" else "Health activity",fontSize=24.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onBackground)
        Text(if(language=="ar") "تسلسل زمني للتغييرات التي أُجريت على ملفك ورعايتك." else "A timeline of changes to your profile and care records.",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
        if(!loading && events.isEmpty() && error.isBlank()) Text(if(language=="ar") "لا توجد أنشطة مسجلة بعد." else "No activity recorded yet.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp)) {
            items(events,key={it.id}) { event ->
                Surface(color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(15.dp),border=androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outline)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                        Icon(Icons.Default.History,null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(24.dp)); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { Text(if(language=="ar") event.summaryAr else event.summaryEn,color=MaterialTheme.colorScheme.onSurface,fontWeight=FontWeight.SemiBold,fontSize=13.sp); Text(event.occurredAt,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=11.sp) }
                    }
                }
            }
        }
    }
}
