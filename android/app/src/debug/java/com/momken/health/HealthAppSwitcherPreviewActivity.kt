package com.momken.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private enum class PreviewVariant(val language: String, val dark: Boolean) {
    ARABIC("ar", false),
    ENGLISH("en", false),
    DARK_ARABIC("ar", true)
}

class HealthAppSwitcherPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var variant by remember { mutableStateOf(PreviewVariant.ARABIC) }
            var showDrugs by remember { mutableStateOf(false) }
            MomkenHealthTheme(dark = variant.dark) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalLayoutDirection provides if (variant.language == "ar") {
                        LayoutDirection.Rtl
                    } else {
                        LayoutDirection.Ltr
                    }
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp)
                                .padding(top = 36.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "App Switcher · Visual QA",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    modifier = Modifier.weight(1f),
                                    onClick = { variant = PreviewVariant.ARABIC }
                                ) { Text("العربية") }
                                Button(
                                    modifier = Modifier.weight(1f),
                                    onClick = { variant = PreviewVariant.ENGLISH }
                                ) { Text("English") }
                                Button(
                                    modifier = Modifier.weight(1f),
                                    onClick = { variant = PreviewVariant.DARK_ARABIC }
                                ) { Text("داكن") }
                            }
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { showDrugs = !showDrugs }
                            ) { Text(if (showDrugs) "العودة إلى مبدّل التطبيقات" else "معاينة شاشة الأدوية") }
                            Spacer(Modifier.height(8.dp))
                            if (showDrugs) {
                                androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxWidth()) {
                                    androidx.compose.runtime.CompositionLocalProvider(
                                        LocalLayoutDirection provides if (variant.language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr
                                    ) {
                                        com.momken.health.ui.DrugCatalogScreen(language = variant.language, token = "")
                                    }
                                }
                            } else {
                                androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxWidth()) {
                                    HealthAppSwitcherContent(
                                        language = variant.language,
                                        onSelect = {},
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            HealthBottomNavigation(
                                currentPage = HealthPage.HOME,
                                language = variant.language,
                                onNavigate = {},
                                onOpenSwitcher = {}
                            )
                        }
                    }
                }
            }
        }
    }
}
