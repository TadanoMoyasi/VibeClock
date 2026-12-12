package me.TadanoMoyasi.VibeClock


import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Parcel
import android.os.Parcelable
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import java.time.LocalDateTime
//import com.google.android.gms.ads.MobileAds
import me.TadanoMoyasi.VibeClock.ui.theme.VibeClockTheme
import java.util.Locale

class MainActivity() : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        //MobileAds.initialize(this) {}
        setContent {
            VibeClockTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    VibeClockApp()
                }
            }
        }
    }
}

@Preview
@Composable
fun VibeClockApp() {
    val context = LocalContext.current
    var showHelpScreen by remember { mutableStateOf(false) }
    var lastCheckedText by remember { mutableStateOf("") }
    var currentMode by remember { mutableStateOf(VibeMode.EXACT) }
    var use24Hour by remember { mutableStateOf(true) }

    if (showHelpScreen) {
        HelpScreen(
            onBack = { showHelpScreen = false }
        )
    } else {
        MainTimeCheckScreen(
            currentMode = currentMode,
            onModeChange = { currentMode = it },
            use24Hour = use24Hour,
            onToggle24Hour = { use24Hour = !use24Hour },
            lastCheckedText = lastCheckedText,
            onOpenHelp = { showHelpScreen = true },
            onCheckTime = {
                val now = LocalDateTime.now()
                val hour = now.hour
                val minute = now.minute
                lastCheckedText = String.format(Locale.US, "%02d:%02d", hour, minute)

                vibrateByMode(
                    context = context,
                    hour = hour,
                    minute = minute,
                    mode = currentMode,
                    use24Hour = use24Hour
                )
            }
        )
    }
}

@Composable
private fun MainTimeCheckScreen(
    currentMode: VibeMode,
    onModeChange: (VibeMode) -> Unit,
    use24Hour: Boolean,
    onToggle24Hour: () -> Unit,
    lastCheckedText: String,
    onOpenHelp: () -> Unit,
    onCheckTime: () -> Unit
) {
    val clockTypeText = if (currentMode == VibeMode.MINUTE_ONLY) {
        "分のみ"
    } else if (use24Hour) {
        "24時間制"
    } else {
        "12時間制"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                listOf(VibeMode.EXACT, VibeMode.APPROXIMATE),
                listOf(VibeMode.MINUTE_ONLY, VibeMode.MORSE)
            ).forEach { rowModes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowModes.forEach { mode ->
                        val selected = currentMode == mode
                        Button(
                            onClick = { onModeChange(mode) },
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .semantics {
                                    contentDescription = "${mode.label}モード。${mode.description}"
                                    stateDescription = if (selected) "選択中" else "未選択"
                                },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                        ) {
                            Text(text = mode.label, maxLines = 1)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onOpenHelp,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .size(44.dp)
                    .semantics {
                        contentDescription = "使い方と振動ルールのヘルプを開く"
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "?",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }

            val hourFormatEnabled = currentMode != VibeMode.MINUTE_ONLY
            Button(
                onClick = onToggle24Hour,
                shape = RoundedCornerShape(4.dp),
                enabled = hourFormatEnabled,
                modifier = Modifier.semantics {
                    contentDescription = if (!hourFormatEnabled) {
                        "分だけモードのため時間制の切り替えは無効です"
                    } else if (use24Hour) {
                        "現在24時間制。タップで12時間制に切り替え"
                    } else {
                        "現在12時間制。タップで24時間制に切り替え"
                    }
                }
            ) {
                Text(text = if (use24Hour) "24時間制" else "12時間制")
            }
        }

        Button(
            onClick = onCheckTime,
            shape = RoundedCornerShape(36.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clearAndSetSemantics {
                    contentDescription = "時刻を振動で確認。現在のモードは${currentMode.label}、表示方式は$clockTypeText です"
                }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Check",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${currentMode.label} / $clockTypeText",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (lastCheckedText.isEmpty()) {
                        "タップして振動で時刻を確認"
                    } else {
                        "最終確認: $lastCheckedText"
                    },
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}