package com.momken.health.healthconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class HealthConnectRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val arabic = resources.configuration.locales[0].language == "ar"
        setContent {
            MaterialTheme {
                Surface {
                    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (arabic) "خصوصية بيانات Health Connect" else "Health Connect data privacy", style = MaterialTheme.typography.headlineSmall)
                        Text(if (arabic) "يطلب Momken Health إذن قراءة الخطوات وسجل جلسات النوم فقط لعرض ملخصات العافية التي تختارها. لا نكتب بيانات إلى Health Connect، ولا نرفع هذه القراءات إلى خوادم Momken في هذه المرحلة. يمكنك سحب الإذن في أي وقت من إعدادات Health Connect." else "Momken Health requests read access only to steps and sleep sessions to show the wellness summaries you choose. We do not write to Health Connect or upload these readings to Momken servers in this phase. You can revoke access at any time in Health Connect settings.")
                    }
                }
            }
        }
    }
}
