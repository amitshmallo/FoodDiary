package com.shmallo.fooddiary.ui.training

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.data.Training
import com.shmallo.fooddiary.data.TrainingTypes
import com.shmallo.fooddiary.notify.Notifier
import com.shmallo.fooddiary.ui.GradientButton
import com.shmallo.fooddiary.ui.theme.Brand
import com.shmallo.fooddiary.util.Photos
import com.shmallo.fooddiary.util.dayTitle
import com.shmallo.fooddiary.util.timeFmt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private fun LocalDateTime.millis(): Long = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
private fun Long.toLocalDateTime(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TrainingEditScreen(trainingId: Long, epochDay: Long, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = Graph.db.trainings()

    var loaded by rememberSaveable { mutableStateOf(trainingId == 0L) }
    var originalPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    var ts by rememberSaveable {
        val now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
        val start = if (epochDay == 0L) now else LocalDate.ofEpochDay(epochDay).atTime(now.toLocalTime())
        mutableLongStateOf(start.millis())
    }
    var type by rememberSaveable { mutableStateOf("") }
    var duration by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var captureUri by rememberSaveable { mutableStateOf<String?>(null) }

    var original by remember { mutableStateOf<Training?>(null) }
    var busyPhoto by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(trainingId) {
        val t = if (trainingId != 0L) dao.get(trainingId) else null
        original = t
        if (t != null && !loaded) {
            ts = t.timestamp; type = t.type; duration = t.durationMin?.toString() ?: ""
            kcal = t.caloriesBurned?.roundToInt()?.toString() ?: ""; note = t.note
            photo = t.photoPath; originalPhoto = t.photoPath
            loaded = true
        }
    }

    fun setPhoto(new: String?) {
        if (photo != null && photo != originalPhoto) Photos.release(ctx, photo)
        photo = new
    }

    fun importPhoto(uri: Uri) = scope.launch {
        busyPhoto = true
        try {
            setPhoto(Photos.import(ctx, uri))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            error = "Couldn't load photo: ${e.message}"
        } finally {
            busyPhoto = false
            Photos.clearCaptureCache(ctx)
        }
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = captureUri
        if (ok && u != null) importPhoto(Uri.parse(u))
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) importPhoto(uri)
    }
    fun openCamera() {
        val u = Photos.newCaptureUri(ctx)
        captureUri = u.toString()
        takePicture.launch(u)
    }

    fun discard() {
        if (photo != null && photo != originalPhoto) Photos.release(ctx, photo)
        onDone()
    }
    BackHandler { discard() }

    val canSave = loaded && !busyPhoto && type.isNotBlank()
    fun save() = scope.launch {
        val base = original ?: Training(timestamp = ts, type = type)
        val t = base.copy(
            timestamp = ts,
            type = type.trim(),
            durationMin = duration.trim().toIntOrNull(),
            caloriesBurned = kcal.replace(',', '.').trim().toDoubleOrNull(),
            photoPath = photo,
            note = note.trim(),
        )
        if (t.id == 0L) dao.insert(t) else dao.update(t)
        if (originalPhoto != null && originalPhoto != photo) Photos.release(ctx, originalPhoto)
        val app = ctx.applicationContext
        Graph.appScope.launch { Notifier.checkMilestones(app) }
        onDone()
    }

    val dateTime = ts.toLocalDateTime()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = { discard() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text(if (trainingId == 0L) "New training" else "Edit training") },
                actions = {
                    if (trainingId != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete") }
                    TextButton(onClick = { save() }, enabled = canSave) { Text("Save") }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ---- type
            Text("What did you do?", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TrainingTypes.all.forEach { (name, emoji) ->
                    val sel = type.equals(name, ignoreCase = true)
                    FilterChip(
                        selected = sel,
                        onClick = { type = name },
                        label = { Text("$emoji $name") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = Color.White,
                        ),
                    )
                }
            }
            OutlinedTextField(
                value = type, onValueChange = { type = it },
                label = { Text("Workout type") }, placeholder = { Text("or type your own, e.g. Spinning") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { showDate = true }, label = { Text(dateTime.format(dayTitle)) },
                    leadingIcon = { Icon(Icons.Default.CalendarToday, null, Modifier.size(18.dp)) },
                )
                AssistChip(
                    onClick = { showTime = true }, label = { Text(dateTime.format(timeFmt)) },
                    leadingIcon = { Icon(Icons.Default.Schedule, null, Modifier.size(18.dp)) },
                )
            }

            // ---- numbers from her watch
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = kcal, onValueChange = { kcal = it },
                    label = { Text("🔥 Calories burned") }, suffix = { Text("kcal") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.weight(1.2f),
                )
                OutlinedTextField(
                    value = duration, onValueChange = { duration = it.filter(Char::isDigit) },
                    label = { Text("⏱️ Duration") }, suffix = { Text("min") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.weight(1f),
                )
            }
            Text(
                "Use the active calories from your watch. ${if (Graph.settings.value.countWorkouts) "They're added to that day's calorie budget." else "Counting them in your budget is off in Settings."}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // ---- optional photo
            Text("Photo (optional)", style = MaterialTheme.typography.titleMedium)
            val shape = RoundedCornerShape(16.dp)
            if (photo != null) {
                AsyncImage(
                    model = Photos.fileOrNull(ctx, photo), contentDescription = "Training photo", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(shape),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { openCamera() }) { Icon(Icons.Default.PhotoCamera, null); Text(" Retake") }
                    OutlinedButton(onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Default.Image, null); Text(" Replace")
                    }
                    TextButton(onClick = { setPhoto(null) }) { Text("Remove") }
                }
            } else if (busyPhoto) {
                Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { openCamera() }) { Icon(Icons.Default.PhotoCamera, null); Text("  Camera") }
                    OutlinedButton(onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Default.Image, null); Text("  Gallery")
                    }
                }
            }

            OutlinedTextField(
                value = note, onValueChange = { note = it },
                label = { Text("Notes") }, placeholder = { Text("e.g. 5 km easy run, felt great") },
                minLines = 2, modifier = Modifier.fillMaxWidth(),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            GradientButton(
                if (trainingId == 0L) "Save training" else "Save changes", onClick = { save() },
                enabled = canSave, leading = "💪", brush = Brand.ocean, modifier = Modifier.fillMaxWidth(),
            )
            if (type.isBlank()) {
                Text("Pick a workout type to save.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = dateTime.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        ts = d.atTime(dateTime.toLocalTime()).millis()
                    }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
    if (showTime) {
        val state = rememberTimePickerState(dateTime.hour, dateTime.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    ts = dateTime.toLocalDate().atTime(LocalTime.of(state.hour, state.minute)).millis()
                    showTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Cancel") } },
            text = { TimePicker(state) },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this training?") },
            text = { Text("This removes the workout and its photo.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        original?.let { dao.delete(it) }
                        Photos.release(ctx, originalPhoto)
                        if (photo != originalPhoto) Photos.release(ctx, photo)
                        onDone()
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
