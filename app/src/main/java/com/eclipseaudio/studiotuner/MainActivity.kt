package com.eclipseaudio.studiotuner

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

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

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf, bufferSize * 2)
            )

            val shortBuffer = ShortArray(bufferSize)
            val floatBuffer = FloatArray(bufferSize)
            var lastValidTime = 0L

            try {
                recorder.startRecording()
                while (isActive) {
                    val read = recorder.read(shortBuffer, 0, bufferSize)
                    if (read == bufferSize) {
                        var rms = 0f
                        var peak = 0f
                        for (i in 0 until bufferSize) {
                            val sample = shortBuffer[i] / 32768f
                            floatBuffer[i] = sample
                            rms += sample * sample
                            val absSample = abs(sample)
                            if (absSample > peak) peak = absSample
                        }
                        rms = sqrt(rms / bufferSize)

                        if (rms > 0.0012f && peak > 0.003f) {
                            val normFactor = if (peak > 0f) (0.85f / peak).coerceAtMost(30f) else 1f
                            for (i in 0 until bufferSize) {
                                floatBuffer[i] *= normFactor
                            }

                            val pitch = detectPitchYin(floatBuffer, sampleRate, 0.22f)
                            if (pitch in 35f..1400f) {
                                lastValidTime = SystemClock.elapsedRealtime()
                                val midiFloat = 69f + 12f * log2(pitch / a4Ref.toFloat())
                                val midiNearest = midiFloat.roundToInt()
                                val cents = (midiFloat - midiNearest) * 100f
                                val noteIdx = ((midiNearest % 12) + 12) % 12
                                val octave = (midiNearest / 12) - 1

                                withContext(Dispatchers.Main) {
                                    detectedFreq = pitch
                                    detectedNote = NOTE_NAMES[noteIdx]
                                    detectedOctave = octave.toString()
                                    centsOff = cents
                                    isSignalActive = true
                                }
                            }
                        } else if (SystemClock.elapsedRealtime() - lastValidTime > 750L) {
                            withContext(Dispatchers.Main) {
                                isSignalActive = false
                                centsOff = 0f
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    recorder.stop()
                    recorder.release()
                } catch (_: Exception) {}
            }
        }

        onDispose { job.cancel() }
    }

    val isInTune = isSignalActive && abs(centsOff) <= 4.5f
    val indicatorColor = when {
        !isSignalActive -> TextSecondary
        isInTune -> AccentGreen
        abs(centsOff) <= 15f -> AccentGold
        else -> AccentRed
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("AFINADOR", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(SurfaceDark, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "-",
                    color = AccentCyan,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { if (a4Ref > 415) a4Ref-- }.padding(horizontal = 8.dp)
                )
                Text("A4 = ${a4Ref}Hz", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = "+",
                    color = AccentCyan,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { if (a4Ref < 466) a4Ref++ }.padding(horizontal = 8.dp)
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(TUNING_PRESETS) { preset ->
                val selected = preset == selectedPreset
                FilterChip(
                    selected = selected,
                    onClick = { selectedPreset = preset },
                    label = { Text(preset.name, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentCyan,
                        selectedLabelColor = BgDark,
                        containerColor = SurfaceDark,
                        labelColor = TextSecondary
                    )
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(210.dp)
                    .clip(CircleShape)
                    .background(SurfaceDark)
                    .border(4.dp, indicatorColor, CircleShape)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = detectedNote,
                            fontSize = 72.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isSignalActive) indicatorColor else TextSecondary
                        )
                        Text(
                            text = detectedOctave,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            modifier = Modifier.padding(bottom = 12.dp, start = 2.dp)
                        )
                    }
                    Text(
                        text = if (isSignalActive) String.format("%.1f Hz", detectedFreq) else "Tocá una cuerda",
                        color = TextSecondary,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Canvas(modifier = Modifier.fillMaxWidth().height(36.dp)) {
                val midX = size.width / 2f
                val midY = size.height / 2f
                drawLine(SurfaceLight, Offset(20f, midY), Offset(size.width - 20f, midY), 6.dp.toPx(), StrokeCap.Round)
                drawLine(AccentGreen, Offset(midX, midY - 14.dp.toPx()), Offset(midX, midY + 14.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)

                if (isSignalActive) {
                    val clamped = centsOff.coerceIn(-50f, 50f)
                    val offsetX = midX + (clamped / 50f) * (midX - 24f)
                    drawCircle(indicatorColor, 10.dp.toPx(), Offset(offsetX, midY))
                }
            }

            Text(
                text = if (!isSignalActive) "0 cents" else String.format("%+.1f cents", centsOff),
                color = indicatorColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
        }

        if (selectedPreset.notes.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                selectedPreset.notes.forEach { (noteLabel, midi) ->
                    val isMatched = isSignalActive && "$detectedNote$detectedOctave" == noteLabel
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (isMatched) AccentGreen else SurfaceLight)
                            .clickable {
                                val freq = a4Ref * 2.0.pow((midi - 69) / 12.0)
                                playReferenceTone(freq.toFloat())
                            }
                    ) {
                        Text(
                            text = noteLabel,
                            color = if (isMatched) BgDark else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(44.dp))
        }

        if (!hasPermission) {
            Button(
                onClick = { launcher.launch(Manifest.permission.RECORD_AUDIO) },
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgDark)
            ) {
                Text("Habilitar Micrófono", fontWeight = FontWeight.Bold)
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

fun detectPitchYin(buffer: FloatArray, sampleRate: Int, threshold: Float): Float {
    val halfSize = buffer.size / 2
    val yinBuffer = FloatArray(halfSize)

    for (tau in 1 until halfSize) {
        var sum = 0f
        for (i in 0 until halfSize) {
            val delta = buffer[i] - buffer[i + tau]
            sum += delta * delta
        }
        yinBuffer[tau] = sum
    }

    yinBuffer[0] = 1f
    var runningSum = 0f
    for (tau in 1 until halfSize) {
        runningSum += yinBuffer[tau]
        yinBuffer[tau] *= tau / runningSum
    }

    var tauEstimate = -1
    var tau = 2
    while (tau < halfSize) {
        if (yinBuffer[tau] < threshold) {
            while (tau + 1 < halfSize && yinBuffer[tau + 1] < yinBuffer[tau]) {
                tau++
            }
            tauEstimate = tau
            break
        }
        tau++
    }

    if (tauEstimate == -1) return -1f

    val betterTau = if (tauEstimate > 0 && tauEstimate < halfSize - 1) {
        val s0 = yinBuffer[tauEstimate - 1]
        val s1 = yinBuffer[tauEstimate]
        val s2 = yinBuffer[tauEstimate + 1]
        val denom = 2f * (2f * s1 - s2 - s0)
        if (denom != 0f) tauEstimate + (s2 - s0) / denom else tauEstimate.toFloat()
    } else {
        tauEstimate.toFloat()
    }

    return sampleRate / betterTau
}

fun playReferenceTone(freq: Float) {
    CoroutineScope(Dispatchers.IO).launch {
        val sampleRate = 44100
        val numSamples = (sampleRate * 0.6).toInt()
        val buffer = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val env = sin(PI * i / numSamples).toFloat()
            val sample = sin(2.0 * PI * i * freq / sampleRate).toFloat() * env * 0.4f
            buffer[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(buffer, 0, buffer.size)
        track.play()
        delay(650)
        track.release()
    }
}

@Composable
fun MetronomeScreen() {
    var bpm by remember { mutableIntStateOf(120) }
    var isPlaying by remember { mutableStateOf(false) }
    var beatsPerBar by remember { mutableIntStateOf(4) }
    var subdivision by remember { mutableIntStateOf(1) }
    var accentEnabled by remember { mutableStateOf(true) }
    var beatStates by remember { mutableStateOf(listOf(2, 1, 1, 1)) }
    var currentBeat by remember { mutableIntStateOf(-1) }
    var tapTimes by remember { mutableStateOf(listOf<Long>()) }

    val currentBpm by rememberUpdatedState(bpm)
    val currentBeats by rememberUpdatedState(beatsPerBar)
    val currentSub by rememberUpdatedState(subdivision)
    val currentAccent by rememberUpdatedState(accentEnabled)
    val currentStates by rememberUpdatedState(beatStates)

    fun updateBeats(newBeats: Int) {
        beatsPerBar = newBeats
        beatStates = List(newBeats) { idx -> if (idx == 0) 2 else 1 }
        currentBeat = -1
    }

    DisposableEffect(isPlaying) {
        if (!isPlaying) {
            currentBeat = -1
            return@DisposableEffect onDispose {}
        }

        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val job = scope.launch {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val sampleRate = 44100
            val accentClick = generateClickPcm(sampleRate, 1560.0, 0.025, 0.95f)
            val normalClick = generateClickPcm(sampleRate, 1040.0, 0.022, 0.75f)
            val subClick = generateClickPcm(sampleRate, 780.0, 0.018, 0.45f)

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val chunkSize = 512
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, chunkSize * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val outBuffer = ShortArray(chunkSize)
            var samplesUntilNextTick = 0L
            var step = 0L
            var activeSound: ShortArray? = null
            var soundPos = 0

            audioTrack.play()

            try {
                while (isActive) {
                    val samplesPerStep = ((sampleRate * 60.0) / (currentBpm * currentSub)).toLong().coerceAtLeast(1L)

                    for (i in 0 until chunkSize) {
                        if (samplesUntilNextTick <= 0L) {
                            val beatIdx = ((step / currentSub) % currentBeats).toInt()
                            val isMainBeat = (step % currentSub) == 0L
                            val state = currentStates.getOrElse(beatIdx) { 1 }

                            if (isMainBeat) {
                                val visualBeat = beatIdx
                                scope.launch(Dispatchers.Main) { currentBeat = visualBeat }
                                activeSound = when {
                                    state == 0 -> null
                                    state == 2 && currentAccent -> accentClick
                                    else -> normalClick
                                }
                            } else {
                                activeSound = if (state != 0) subClick else null
                            }

                            soundPos = 0
                            samplesUntilNextTick = samplesPerStep
                            step++
                        }

                        val snd = activeSound
                        if (snd != null && soundPos < snd.size) {
                            outBuffer[i] = snd[soundPos]
                            soundPos++
                        } else {
                            outBuffer[i] = 0
                        }

                        samplesUntilNextTick--
                    }

                    audioTrack.write(outBuffer, 0, chunkSize)
                }
            } finally {
                try {
                    audioTrack.stop()
                    audioTrack.release()
                } catch (_: Exception) {}
            }
        }

        onDispose { job.cancel() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("METRÓNOMO", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                beatStates.forEachIndexed { idx, state ->
                    val active = currentBeat == idx
                    val baseColor = when {
                        state == 0 -> Color.Transparent
                        state == 2 && accentEnabled -> AccentGold
                        else -> AccentCyan
                    }
                    val fillColor = if (active) baseColor else baseColor.copy(alpha = 0.25f)

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(fillColor)
                            .border(
                                width = 2.dp,
                                color = if (state == 0) TextSecondary else baseColor,
                                shape = CircleShape
                            )
                            .clickable {
                                val next = (state + 1) % 3
                                beatStates = beatStates.toMutableList().also { it[idx] = next }
                            }
                    ) {
                        Text(
                            text = if (state == 0) "×" else "${idx + 1}",
                            color = if (active && state != 0) BgDark else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FilterChip(
                selected = accentEnabled,
                onClick = { accentEnabled = !accentEnabled },
                label = { Text(if (accentEnabled) "Acento: ON" else "Acento: OFF", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AccentGold.copy(alpha = 0.2f),
                    selectedLabelColor = AccentGold,
                    containerColor = SurfaceDark,
                    labelColor = TextSecondary
                )
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledIconButton(
                    onClick = { if (bpm > 30) bpm-- },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = SurfaceLight)
                ) { Text("-", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold) }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Text("$bpm", fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                    Text("BPM", fontSize = 13.sp, color = AccentCyan, fontWeight = FontWeight.Bold)
                }

                FilledIconButton(
                    onClick = { if (bpm < 300) bpm++ },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = SurfaceLight)
                ) { Text("+", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            }

            Slider(
                value = bpm.toFloat(),
                onValueChange = { bpm = it.roundToInt() },
                valueRange = 30f..300f,
                colors = SliderDefaults.colors(thumbColor = AccentCyan, activeTrackColor = AccentCyan)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(2, 3, 4, 5, 6, 7).forEach { beats ->
                    FilterChip(
                        selected = beatsPerBar == beats,
                        onClick = { updateBeats(beats) },
                        label = { Text("$beats/4", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCyan,
                            selectedLabelColor = BgDark
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val subs = listOf(1 to "Negras", 2 to "Corcheas", 3 to "Tresillos", 4 to "Semicorch.")
                subs.forEach { (div, label) ->
                    FilterChip(
                        selected = subdivision == div,
                        onClick = { subdivision = div },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCyan,
                            selectedLabelColor = BgDark
                        )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = {
                    val now = SystemClock.elapsedRealtime()
                    val filtered = tapTimes.filter { now - it < 2000L } + now
                    tapTimes = filtered.takeLast(4)
                    if (tapTimes.size >= 2) {
                        val avgDiff = tapTimes.zipWithNext { a, b -> b - a }.average()
                        bpm = (60_000.0 / avgDiff).roundToInt().coerceIn(30, 300)
                    }
                },
                modifier = Modifier.weight(1f).height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceLight, contentColor = TextPrimary),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("TAP TEMPO", fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { isPlaying = !isPlaying },
                modifier = Modifier.weight(1f).height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPlaying) AccentRed else AccentCyan,
                    contentColor = BgDark
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isPlaying) "DETENER" else "INICIAR", fontWeight = FontWeight.Bold)
            }
        }
    }
}

fun generateClickPcm(sampleRate: Int, freq: Double, durationSec: Double, volume: Float): ShortArray {
    val numSamples = (sampleRate * durationSec).toInt()
    val buffer = ShortArray(numSamples)
    for (i in 0 until numSamples) {
        val t = i.toDouble() / sampleRate
        val attack = (i / (sampleRate * 0.0015)).coerceAtMost(1.0)
        val decay = exp(-t / (durationSec * 0.22))
        val wave = sin(2.0 * PI * freq * t) + 0.35 * sin(2.0 * PI * (freq * 2.1) * t)
        val sample = (wave * attack * decay * volume).coerceIn(-1.0, 1.0)
        buffer[i] = (sample * Short.MAX_VALUE).toInt().toShort()
    }
    return buffer
}
