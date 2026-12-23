package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RecipeEntity
import com.example.domain.UnitConverter
import com.example.util.BasketFormatters
import kotlinx.coroutines.delay
import java.util.Locale

private data class CookingTimer(
    val id: Long,
    val label: String,
    val remainingSec: Int,
    val running: Boolean = true
)

@Composable
fun CookingModeScreen(
    recipe: RecipeEntity,
    servings: Int,
    onExit: () -> Unit,
    onMarkCooked: () -> Unit
) {
    BackHandler { onExit() }

    val context = LocalContext.current
    val steps = remember(recipe) { recipe.parsedSteps() }
    val ingredients = remember(recipe) { recipe.parsedIngredients() }
    val scale = servings.toDouble() / recipe.servings.coerceAtLeast(1).toDouble()

    var currentStep by remember { mutableIntStateOf(0) }
    var useFahrenheit by remember { mutableStateOf(false) }
    val timers = remember { mutableStateListOf<CookingTimer>() }

    // Keep screen awake during active cooking
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Text-to-Speech read-aloud
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.UK
                ttsReady = true
            }
        }
        instance
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    fun speakStep(idx: Int) {
        if (ttsReady && idx in steps.indices) {
            tts.speak("Step ${idx + 1}. ${steps[idx]}", TextToSpeech.QUEUE_FLUSH, null, "step_$idx")
        }
    }

    // Voice command handler
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val phrase = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.lowercase().orEmpty()
            when {
                "next" in phrase && currentStep < steps.lastIndex -> {
                    currentStep++
                    speakStep(currentStep)
                }
                "back" in phrase || "previous" in phrase -> {
                    currentStep = (currentStep - 1).coerceAtLeast(0)
                    speakStep(currentStep)
                }
                "repeat" in phrase -> speakStep(currentStep)
                "timer" in phrase -> {
                    val mins = Regex("(\\d+)").find(phrase)?.groupValues?.get(1)?.toIntOrNull() ?: 10
                    timers.add(CookingTimer(System.currentTimeMillis(), "${mins}m Timer", mins * 60))
                }
            }
        }
    }

    // Active timer countdown loop
    LaunchedEffect(timers.size) {
        while (true) {
            delay(1000)
            for (i in timers.indices) {
                val t = timers[i]
                if (t.running && t.remainingSec > 0) {
                    timers[i] = t.copy(remainingSec = t.remainingSec - 1)
                }
            }
        }
    }

    val rawStep = steps.getOrNull(currentStep).orEmpty()
    val displayStep = remember(rawStep, useFahrenheit) {
        if (!useFahrenheit) rawStep else {
            Regex("(\\d{2,3})°C").replace(rawStep) { m ->
                val c = m.groupValues[1].toIntOrNull() ?: return@replace m.value
                "${BasketFormatters.celsiusToFahrenheit(c)}°F"
            }
        }
    }

    val bg = Color(0xFF0E2018)
    val fg = Color(0xFFFAF6F0)
    val cardBg = Color(0xFF173025)
    val accent = Color(0xFF8EC0A9)

    Surface(color = bg, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(recipe.title, style = MaterialTheme.typography.titleMedium, color = accent, maxLines = 1)
                    Text("Step ${currentStep + 1} of ${steps.size} • $servings servings", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.7f))
                }
                IconButton(onClick = { useFahrenheit = !useFahrenheit }) {
                    Icon(Icons.Rounded.Thermostat, contentDescription = "Toggle °C/°F", tint = fg)
                }
                IconButton(onClick = onExit, modifier = Modifier.testTag("cooking_close_btn")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Exit cooking mode", tint = fg)
                }
            }

            LinearProgressIndicator(
                progress = { (currentStep + 1).toFloat() / steps.size.coerceAtLeast(1).toFloat() },
                color = accent,
                trackColor = cardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .padding(vertical = 8.dp)
            )

            // Active timers strip
            if (timers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    timers.forEachIndexed { idx, t ->
                        val min = t.remainingSec / 60
                        val sec = t.remainingSec % 60
                        Surface(color = cardBg, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    if (t.remainingSec == 0) "${t.label} — DONE!" else "${t.label}: ${String.format(Locale.UK, "%02d:%02d", min, sec)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (t.remainingSec == 0) Color(0xFFFFB4A2) else accent
                                )
                                Row {
                                    IconButton(onClick = { timers[idx] = t.copy(running = !t.running) }) {
                                        Icon(if (t.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Pause or resume", tint = fg)
                                    }
                                    IconButton(onClick = { timers.removeAt(idx) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss timer", tint = fg.copy(alpha = 0.7f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Main step body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Surface(color = cardBg, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        displayStep,
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, lineHeight = 34.sp),
                        color = fg,
                        modifier = Modifier.padding(24.dp)
                    )
                }

                // Quick timers & voice row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { speakStep(currentStep) },
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = cardBg, contentColor = fg),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Read")
                    }
                    FilledTonalButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.UK)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say 'next step', 'repeat', or 'timer 10'")
                            }
                            try {
                                voiceLauncher.launch(intent)
                            } catch (_: Exception) {
                            }
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = cardBg, contentColor = fg),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Voice")
                    }
                    FilledTonalButton(
                        onClick = { timers.add(CookingTimer(System.currentTimeMillis(), "Timer ${timers.size + 1}", 5 * 60)) },
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = cardBg, contentColor = fg),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("+5m")
                    }
                }

                // Relevant ingredient reference
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Scaled Ingredients ($servings servings)", style = MaterialTheme.typography.titleSmall, color = accent)
                    ingredients.forEach { ing ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ing.name.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.85f))
                            Text(UnitConverter.formatQty(ing.quantity * scale, ing.unit), style = MaterialTheme.typography.bodyMedium, color = accent)
                        }
                    }
                }

                if (recipe.foodSafetyNote.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF422819), RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        Text("UK Food Safety: ${recipe.foodSafetyNote}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFDBD0))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Step navigation
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { currentStep = (currentStep - 1).coerceAtLeast(0) },
                    enabled = currentStep > 0,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = fg),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Back")
                }
                if (currentStep < steps.lastIndex) {
                    Button(
                        onClick = { currentStep++ },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = bg),
                        modifier = Modifier
                            .weight(1.5f)
                            .height(54.dp)
                            .testTag("cooking_next_step_btn")
                    ) {
                        Text("Next Step")
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                    }
                } else {
                    Button(
                        onClick = onMarkCooked,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = bg),
                        modifier = Modifier
                            .weight(1.5f)
                            .height(54.dp)
                            .testTag("cooking_finish_btn")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Cooked & Deduct")
                    }
                }
            }
        }
    }
}
