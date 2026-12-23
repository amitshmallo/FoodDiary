package com.shmallo.fooddiary.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shmallo.fooddiary.BuildConfig
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.ai.AiUsage
import com.shmallo.fooddiary.ai.OpenAiClient
import com.shmallo.fooddiary.data.Prefs
import com.shmallo.fooddiary.backup.Backup
import com.shmallo.fooddiary.notify.Notifier
import com.shmallo.fooddiary.stats.KCAL_PER_KG
import com.shmallo.fooddiary.stats.MIN_HEALTHY_KCAL
import com.shmallo.fooddiary.util.dayTitle
import com.shmallo.fooddiary.util.kcal
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = Graph.settings
    val p by settings.flow.collectAsStateWithLifecycle()

    var showKey by remember { mutableStateOf(false) }
    var keyStatus by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    var showCalc by remember { mutableStateOf(false) }
    var showStart by remember { mutableStateOf(false) }
    var backupMsg by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            backupMsg = runCatching { "Saved backup with ${Backup.export(ctx, uri)} meals, plus weights and trainings." }.getOrElse { "Backup failed: ${it.message}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingImport = uri }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---------------- AI
            Section("AI (OpenAI)")
            Text(
                "Needs an OpenAI API key, which is separate from a ChatGPT subscription. Create one at " +
                    "platform.openai.com → API keys and add a little credit (each photo costs about a cent or less). " +
                    "The key is stored only on this phone.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://platform.openai.com/api-keys")))
            }) { Text("Open platform.openai.com/api-keys") }
            OutlinedTextField(
                value = p.apiKey,
                onValueChange = { v -> settings.update { it.copy(apiKey = v.trim()) }; keyStatus = null },
                label = { Text("API key (sk-…)") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Show key")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            ModelPicker(p.model) { m -> settings.update { it.copy(model = m) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        testing = true
                        scope.launch {
                            keyStatus = OpenAiClient.testKey(p.apiKey)?.let { "❌ $it" } ?: "✅ Key works!"
                            testing = false
                        }
                    },
                    enabled = p.apiKey.isNotBlank() && !testing,
                ) { Text(if (testing) "Testing…" else "Test key") }
                keyStatus?.let { Text("  $it", style = MaterialTheme.typography.bodySmall) }
            }

            Spacer(Modifier.height(4.dp))
            Section("AI usage & cost")
            AiSpendSection(p)

            HorizontalDivider()

            // ---------------- Goals
            Section("Goals")
            IntField("Maintenance calories per day (TDEE)", p.tdee) { v -> settings.update { it.copy(tdee = v) } }
            TextButton(onClick = { showCalc = true }) { Text("Not sure? Calculate it") }
            IntField("Daily deficit goal (kcal under maintenance)", p.goalDeficit) { v -> settings.update { it.copy(goalDeficit = v) } }
            Text(
                "Daily target: ${p.target.kcal()} kcal · about ${(p.goalDeficit * 7.0 / KCAL_PER_KG * 1000).roundToInt()} g of fat per week",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Progress uses ${KCAL_PER_KG.kcal()} kcal = 1 kg of body fat. Days under ${MIN_HEALTHY_KCAL.kcal()} kcal never count as goal days. " +
                    "Set your goal weight on the Weight tab.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Eat back workout calories")
                    Text(
                        if (p.countWorkouts) "Calories burned in a training are added to that day's budget. Set maintenance to your non-exercise level."
                        else "Workouts are logged but don't change your daily budget.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = p.countWorkouts, onCheckedChange = { v -> settings.update { it.copy(countWorkouts = v) } })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Count progress from", Modifier.weight(1f))
                AssistChip(onClick = { showStart = true }, label = { Text(p.startDate.format(dayTitle)) })
            }

            HorizontalDivider()

            // ---------------- Notifications
            Section("Notifications")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Evening reminder")
                    Text("At 20:30, if today isn't logged yet", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = p.reminders, onCheckedChange = { v -> settings.update { it.copy(reminders = v) } })
            }
            Text(
                "You'll also get a morning summary of yesterday, plus celebrations for every ½ kg of fat burned and goal streaks.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = {
                Notifier.show(ctx, 9999, "🎉 Test notification", "Notifications work. Go get that goal!")
            }) { Text("Send test notification") }

            HorizontalDivider()

            // ---------------- Backup
            Section("Backup")
            Text(
                "Your diary lives only on this phone. App updates keep it, but make a backup now and then " +
                    "(e.g. save it to Google Drive) in case the phone is lost or replaced.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { exportLauncher.launch("food-diary-backup-${LocalDate.now()}.zip") }) { Text("Export backup") }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }) { Text("Restore") }
            }
            backupMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

            HorizontalDivider()
            Text("Food Diary ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (showCalc) TdeeDialog(onDismiss = { showCalc = false }) { v -> settings.update { it.copy(tdee = v) }; showCalc = false }

    if (showStart) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = p.startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showStart = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        // re-arm milestone notifications for the new period
                        settings.update { it.copy(startEpochDay = d.toEpochDay(), halfKgNotified = 0, streakNotified = 0) }
                    }
                    showStart = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showStart = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }

    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Restore backup?") },
            text = { Text("This REPLACES everything currently in the app with the backup's contents.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch {
                        backupMsg = runCatching { "Restored ${Backup.import(ctx, uri)} meals." }.getOrElse { "Restore failed: ${it.message}" }
                    }
                }) { Text("Replace", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } },
        )
    }
}

/** Dropdown of the models with a known price. A saved model that isn't in the list stays selected and shown. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelPicker(current: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selected = current.trim().ifBlank { Prefs.DEFAULT_MODEL }
    val options = AiUsage.models.let { if (selected in it) it else listOf(selected) + it }
    fun label(m: String): String = when {
        m == Prefs.DEFAULT_MODEL -> "$m (recommended)"
        AiUsage.builtInPrice(m) == null -> "$m (no built-in price)"
        else -> m
    }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = label(selected),
            onValueChange = {},
            readOnly = true,
            label = { Text("Model") },
            supportingText = { Text("Cheapest first. gpt-5-mini is accurate enough for food photos.") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { m ->
                DropdownMenuItem(
                    text = { Text(label(m)) },
                    onClick = { onPick(m); open = false },
                )
            }
        }
    }
}

@Composable
private fun Section(title: String) = Text(title, style = MaterialTheme.typography.titleMedium)

/** Keeps its own text so she can clear the field while typing; saves valid numbers. */
@Composable
private fun IntField(label: String, value: Int, onValue: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { t -> text = t.filter { it.isDigit() }.take(5); text.toIntOrNull()?.let(onValue) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Mifflin-St Jeor BMR × activity factor. */
@Composable
private fun TdeeDialog(onDismiss: () -> Unit, onUse: (Int) -> Unit) {
    var female by remember { mutableStateOf(true) }
    var age by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var activity by remember { mutableStateOf(1) }
    val levels = listOf(
        1.2 to "Mostly sitting",
        1.375 to "Light (1–3 workouts/wk)",
        1.55 to "Moderate (3–5/wk)",
        1.725 to "Very active (6–7/wk)",
    )
    val a = age.toDoubleOrNull()
    val h = height.toDoubleOrNull()
    val w = weight.replace(',', '.').toDoubleOrNull()
    val result = if (a != null && h != null && w != null) {
        ((10 * w + 6.25 * h - 5 * a + if (female) -161 else 5) * levels[activity].first).roundToInt()
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Estimate maintenance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(female, { female = true }, label = { Text("Female") })
                    FilterChip(!female, { female = false }, label = { Text("Male") })
                }
                OutlinedTextField(age, { age = it }, label = { Text("Age") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(height, { height = it }, label = { Text("Height (cm)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(weight, { weight = it }, label = { Text("Weight (kg)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                levels.forEachIndexed { i, (_, label) ->
                    FilterChip(activity == i, { activity = i }, label = { Text(label) })
                }
                Text(result?.let { "≈ ${it.kcal()} kcal/day" } ?: "Fill in all fields", style = MaterialTheme.typography.titleMedium)
            }
        },
        confirmButton = { TextButton(onClick = { result?.let(onUse) }, enabled = result != null) { Text("Use this") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
