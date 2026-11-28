package com.eclipseaudio.studiotuner

import android.Manifest
import android.content.pm.PackageManager
import android.media.*
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlin.math.*

val BgDark = Color(0xFF0B0D12)
val SurfaceDark = Color(0xFF151922)
val SurfaceLight = Color(0xFF1E2430)
val AccentCyan = Color(0xFF00E5FF)
val AccentGreen = Color(0xFF00E676)
val AccentGold = Color(0xFFFFC400)
val AccentRed = Color(0xFFFF5252)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

data class TuningPreset(val name: String, val notes: List<Pair<String, Int>>)

val TUNING_PRESETS = listOf(
    TuningPreset("Cromático", emptyList()),
    TuningPreset("Guitarra E Std", listOf("E2" to 40, "A2" to 45, "D3" to 50, "G3" to 55, "B3" to 59, "E4" to 64)),
    TuningPreset("Drop D", listOf("D2" to 38, "A2" to 45, "D3" to 50, "G3" to 55, "B3" to 59, "E4" to 64)),
    TuningPreset("Open G", listOf("D2" to 38, "G2" to 43, "D3" to 50, "G3" to 55, "B3" to 59, "D4" to 62)),
    TuningPreset("12 Cuerdas", listOf("E3" to 52, "E2" to 40, "A3" to 57, "A2" to 45, "D4" to 62, "D3" to 50, "G4" to 67, "G3" to 55, "B3" to 59, "E4" to 64)),
    TuningPreset("Bajo 4C", listOf("E1" to 28, "A1" to 33, "D2" to 38, "G2" to 43)),
    TuningPreset("Ukelele", listOf("G4" to 67, "C4" to 60, "E4" to 64, "A4" to 69))
)

val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = BgDark,
                    surface = SurfaceDark,
                    primary = AccentCyan
                )
            ) {
                StudioTunerApp()
            }
        }
    }
}

@Composable
fun StudioTunerApp() {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            NavigationBar(containerColor = SurfaceDark) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.GraphicEq, contentDescription = "Afinador") },
                    label = { Text("Afinador") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = BgDark,
                        indicatorColor = AccentCyan,
                        selectedTextColor = AccentCyan,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Timer, contentDescription = "Metrónomo") },
                    label = { Text("Metrónomo") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = BgDark,
                        indicatorColor = AccentCyan,
                        selectedTextColor = AccentCyan,
                        unselectedIconColor = TextSecondary,
                        unselectedTextColor = TextSecondary
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            if (selectedTab == 0) {
                TunerScreen()
            } else {
                MetronomeScreen()
            }
        }
    }
}

// ==========================================
// PANTALLA 1: AFINADOR CROMÁTICO ALTA SENSIBILIDAD
// ==========================================
@Composable
fun TunerScreen() {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    var a4Ref by remember { mutableIntStateOf(440) }
    var selectedPreset by remember { mutableStateOf(TUNING_PRESETS[0]) }
    var detectedFreq by remember { mutableFloatStateOf(0f) }
    var detectedNote by remember { mutableStateOf("--") }
    var detectedOctave by remember { mutableStateOf("") }
    var centsOff by remember { mutableFloatStateOf(0f) }
    var isSignalActive by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!hasPermission) launcher.launch(Manifest.permission.RECORD_AUDIO)
    }

    DisposableEffect(hasPermission, a4Ref) {
        if (!hasPermission) return@DisposableEffect onDispose {}

        val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
        val job = scope.launch {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val sampleRate = 44100
            val bufferSize = 2048
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            // VOICE_RECOGNITION aplica preamplificación limpia ideal para instrumentos acústicos y eléctricos
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
