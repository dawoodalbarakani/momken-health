package com.momken.health.features

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momken.health.ui.HealthModalSheet

private data class ServiceInfoCopy(val ar: List<String>, val en: List<String>)

private val serviceInfoCopy = mapOf(
    "appointments" to ServiceInfoCopy(listOf("مواعيد الزيارات والمتابعة الطبية", "تاريخ الموعد وحالته والجهة الطبية"), listOf("Visits and follow-up appointments", "Appointment date, status and care provider")),
    "medications" to ServiceInfoCopy(listOf("الأدوية والجرعات المسجلة", "تعليمات الاستخدام ومواعيد التناول"), listOf("Recorded medicines and doses", "Usage instructions and schedules")),
    "vaccinations" to ServiceInfoCopy(listOf("اللقاحات والجرعات التي تلقيتها", "تواريخ الجرعات والجرعات القادمة عند توفرها"), listOf("Vaccines and doses received", "Dose dates and upcoming doses when available")),
    "labs" to ServiceInfoCopy(listOf("نتائج التحاليل المخبرية", "القيم والوحدات والمدى المرجعي ومصدر التقرير"), listOf("Laboratory test results", "Values, units, reference ranges and report source")),
    "imaging" to ServiceInfoCopy(listOf("تقارير الأشعة والفحوصات التصويرية", "نوع الفحص وتاريخه والملفات المرتبطة به"), listOf("Radiology and imaging reports", "Study type, date and related files")),
    "procedures" to ServiceInfoCopy(listOf("الإجراءات والعمليات الطبية", "تاريخ الإجراء والجهة المنفذة والملاحظات"), listOf("Medical procedures and surgeries", "Procedure date, provider and notes")),
    "activity" to ServiceInfoCopy(listOf("الخطوات والحركة اليومية", "التمارين ومدد النشاط من المصادر المتصلة"), listOf("Daily steps and movement", "Workouts and activity duration from connected sources")),
    "sleep" to ServiceInfoCopy(listOf("مدد النوم وسجلاته", "أوقات النوم والاستيقاظ من المصادر المصرح بها"), listOf("Sleep duration and history", "Sleep and wake times from authorized sources")),
    "nutrition" to ServiceInfoCopy(listOf("الوجبات والعادات الغذائية", "كمية الماء والترطيب اليومي"), listOf("Meals and nutrition habits", "Daily water intake and hydration")),
    "reminders" to ServiceInfoCopy(listOf("تنبيهات الأدوية والمتابعة", "مواعيد التذكير وحالة كل تنبيه"), listOf("Medication and follow-up alerts", "Reminder schedules and alert status")),
    "care-plan" to ServiceInfoCopy(listOf("خطوات خطة الرعاية المتفق عليها", "المهام والأهداف ومتابعة الإنجاز"), listOf("Agreed care-plan steps", "Tasks and progress tracking")),
    "consents" to ServiceInfoCopy(listOf("الموافقات التي منحتها لمشاركة البيانات", "الجهات المصرح لها ونطاق الوصول"), listOf("Consents you grant for data sharing", "Authorized parties and access scope")),
    "vitals" to ServiceInfoCopy(listOf("النبض والضغط والقياسات الحيوية", "الوحدة والتاريخ ومصدر كل قراءة"), listOf("Heart rate, blood pressure and vital readings", "Unit, timestamp and source for each reading")),
    "allergies" to ServiceInfoCopy(listOf("الحساسية المسجلة والأعراض المرتبطة", "المواد المسببة وردود الفعل والملاحظات"), listOf("Recorded allergies and related reactions", "Triggers, reactions and notes")),
    "conditions" to ServiceInfoCopy(listOf("الحالات الصحية الموثقة", "تاريخ الحالة ومصدر التوثيق وملاحظاته"), listOf("Documented health conditions", "Condition history, documentation source and notes")),
    "documents" to ServiceInfoCopy(listOf("التقارير والملفات الصحية", "تصنيف المستند وتاريخه والجهة المصدرة"), listOf("Medical reports and health files", "Document category, date and issuing provider")),
    "providers" to ServiceInfoCopy(listOf("الأطباء والمنشآت المرتبطة برعايتك", "التخصص وبيانات التواصل والملفات المرتبطة"), listOf("Clinicians and organizations involved in your care", "Specialty, contact details and linked records")),
    "devices" to ServiceInfoCopy(listOf("الأجهزة ومصادر القياسات المتصلة", "نوع البيانات وحالة الاتصال والصلاحيات"), listOf("Connected devices and measurement sources", "Data types, connection status and permissions")),
    "family" to ServiceInfoCopy(listOf("الأشخاص الذين اخترت مشاركة بيانات معهم", "نطاق المشاركة والصلاحيات التي منحتها"), listOf("People you choose to share information with", "Sharing scope and permissions you grant")),
    "insurance" to ServiceInfoCopy(listOf("بيانات التغطية وشبكة التأمين", "وثائق البوليصة وتواريخ صلاحيتها"), listOf("Coverage details and insurance network", "Policy documents and validity dates")),
    "emergency" to ServiceInfoCopy(listOf("معلومات الطوارئ التي تختار حفظها", "جهات الاتصال والتنبيهات الصحية الاختيارية"), listOf("Emergency details you choose to store", "Contacts and optional health alerts")),
    "health-connect" to ServiceInfoCopy(listOf("البيانات الصحية التي تسمح بقراءتها", "مصادر الخطوات والنوم ونطاق الصلاحيات"), listOf("Health data you authorize for reading", "Step and sleep sources and permission scope")),
    "health-goals" to ServiceInfoCopy(listOf("أهداف العافية التي تحددها بنفسك", "مؤشرات التقدم والإنجاز بمرور الوقت"), listOf("Wellness goals you set yourself", "Progress and achievement over time"))
)

fun hasServiceInfoContent(featureId: String): Boolean =
    serviceInfoCopy[featureId]?.let { it.ar.size >= 2 && it.en.size >= 2 } == true

@Composable
fun HealthServiceInfoSheet(featureId: String, language: String, onDismiss: () -> Unit) {
    val feature = featureById(featureId) ?: return
    val isArabic = language == "ar"
    val details = serviceInfoCopy[featureId]
    val title = if (isArabic) feature.titleAr else feature.titleEn
    val description = if (isArabic) feature.descriptionAr else feature.descriptionEn
    val points = if (isArabic) details?.ar.orEmpty() else details?.en.orEmpty()
    val group = when (feature.group) {
        "medical" -> if (isArabic) "الرعاية الطبية" else "Medical care"
        "wellness" -> if (isArabic) "العافية ونمط الحياة" else "Wellness"
        else -> if (isArabic) "أدواتك الصحية" else "Health tools"
    }

    HealthModalSheet(title = title, onDismiss = onDismiss, showHeader = false) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            // Editorial hero: the service-specific character scene is the visual anchor.
            Box(
                Modifier.fillMaxWidth().height(276.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                HealthServiceIllustration(featureId, height = 264.dp)
                Surface(
                    modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        group,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 27.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = if (isArabic) TextAlign.Start else TextAlign.Start
                )
                Text(
                    description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    lineHeight = 24.sp
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Text(
                    if (isArabic) "ماذا يمكنك أن تفعل هنا؟" else "What you can do here",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(horizontal = 17.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
                        points.forEachIndexed { index, point ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            (index + 1).toString(),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    point,
                                    modifier = Modifier.weight(1f).padding(top = 3.dp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    lineHeight = 22.sp
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(21.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            if (isArabic) "خصوصيتك أولاً" else "Your privacy comes first",
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (isArabic) "أنت تتحكم في مصادر بياناتك الصحية والأذونات ومشاركة معلوماتك. لا تتم مشاركة بياناتك تلقائياً." else "You control your health data sources, permissions and sharing. Your information is never shared automatically.",
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontSize = 12.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }

            Text(
                if (isArabic) "هذه نبذة عن الخدمة، ولا تعني وجود سجلات فعلية أو اتصال بمقدم رعاية." else "This is a service overview; it does not imply real records or a connected care provider.",
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(17.dp)
            ) {
                Text(if (isArabic) "ابدأ" else "Got it", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
