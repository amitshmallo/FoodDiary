package com.shmallo.fooddiary.ui.meal

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.ai.OpenAiClient
import com.shmallo.fooddiary.data.AiState
import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.MenuItem
import com.shmallo.fooddiary.stats.Portion
import com.shmallo.fooddiary.notify.Jobs
import com.shmallo.fooddiary.notify.Notifier
import com.shmallo.fooddiary.ui.GradientButton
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

private fun String.num(): Double? = replace(',', '.').trim().toDoubleOrNull()
private fun Double?.field(): String = this?.roundToInt()?.toString() ?: ""
private fun LocalDateTime.millis(): Long = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
private fun Long.toLocalDateTime(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealEditScreen(
    mealId: Long,
    epochDay: Long,
    autoCamera: Boolean = false,
    /** if set: a new meal prefilled from this one ("Duplicate") */
    copyFromId: Long = 0,
    onDuplicate: (Long) -> Unit = {},
    onDone: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = Graph.db.meals()
    val prefs = Graph.settings.value

    // Form state survives rotation and the camera app taking over.
    var loaded by rememberSaveable { mutableStateOf(mealId == 0L) }
    var originalPhoto by rememberSaveable { mutableStateOf<String?>(null) }
    var ts by rememberSaveable {
        val now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
        val start = if (epochDay == 0L) now else LocalDate.ofEpochDay(epochDay).atTime(now.toLocalTime())
        mutableLongStateOf(start.millis())
    }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var description by rememberSaveable { mutableStateOf("") }
    var weight by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var protein by rememberSaveable { mutableStateOf("") }
    var carbs by rememberSaveable { mutableStateOf("") }
    var fat by rememberSaveable { mutableStateOf("") }
    var planned by rememberSaveable { mutableStateOf(ts > System.currentTimeMillis()) }
    var aiNote by rememberSaveable { mutableStateOf<String?>(null) }
    var captureUri by rememberSaveable { mutableStateOf<String?>(null) }
    var copied by rememberSaveable { mutableStateOf(copyFromId == 0L) }

    // The nutrition "as given" (from the saved meal, AI, menu, a duplicate or her own typing) and the
    // weight it belongs to. Changing the weight rescales from this, so typing never compounds rounding.
    var baseW by rememberSaveable { mutableStateOf<Double?>(null) }
    var baseK by rememberSaveable { mutableStateOf<Double?>(null) }
    var baseP by rememberSaveable { mutableStateOf<Double?>(null) }
    var baseC by rememberSaveable { mutableStateOf<Double?>(null) }
    var baseF by rememberSaveable { mutableStateOf<Double?>(null) }
    fun setBase(w: Double?, k: Double?, p: Double?, c: Double?, f: Double?) {
        baseW = w?.takeIf { it > 0 }; baseK = k; baseP = p; baseC = c; baseF = f
    }
    /** She typed a nutrient herself: those numbers now belong to the current weight. */
    fun rebase() = setBase(weight.num(), kcal.num(), protein.num(), carbs.num(), fat.num())
    fun showPortion(x: Portion) {
        kcal = x.kcal.field(); protein = x.protein.field(); carbs = x.carbs.field(); fat = x.fat.field()
    }
    fun basePortion(): Portion? = baseK?.let { Portion(name, description, baseW, it, baseP, baseC, baseF) }
    fun onWeightChange(text: String) {
        weight = text
        val w = text.num() ?: return
        val b = basePortion() ?: return
        if (b.grams != null && w > 0) showPortion(b.scaledTo(w))
    }
    /** Fill in a known food (menu item or past meal), scaled to her weight if she already typed one. */
    fun applyPortion(x: Portion) {
        if (name.isBlank()) name = x.name
        if (description.isBlank()) description = x.description
        setBase(x.grams, x.kcal, x.protein, x.carbs, x.fat)
        val w = weight.num()
        if (w != null && w > 0 && x.grams != null) {
            showPortion(x.scaledTo(w))
        } else {
            weight = x.grams.field()
            showPortion(x)
        }
        aiNote = null
    }
    /** The meal so far, as one portion (null until it has calories). */
    fun currentPortion(): Portion? = kcal.num()?.let {
        Portion(name, description, weight.num(), it, protein.num(), carbs.num(), fat.num())
    }
    /** Something else she had with it ("+ hot chocolate"): add its calories and macros on top. */
    fun addPortion(x: Portion) {
        val cur = currentPortion() ?: return applyPortion(x)
        val sum = cur + x
        name = sum.name; description = sum.description; weight = sum.grams.field()
        showPortion(sum)
        setBase(sum.grams, sum.kcal, sum.protein, sum.carbs, sum.fat)
        aiNote = null
    }

    val menu by remember { Graph.db.menu().allFlow() }.collectAsStateWithLifecycle(emptyList())
    var showMenu by rememberSaveable { mutableStateOf(false) }
    var menuAdds by rememberSaveable { mutableStateOf(false) } // menu opened to add on top of the meal
    var menuMsg by remember { mutableStateOf<String?>(null) }
    var showExtra by remember { mutableStateOf(false) }
    fun openMenu() { menuAdds = kcal.num() != null; showMenu = true }
    val scroll = rememberScrollState()

    var original by remember { mutableStateOf<Meal?>(null) }
    var analyzing by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var busyPhoto by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(mealId) {
        val m = if (mealId != 0L) dao.get(mealId) else null
        original = m
        if (m != null && !loaded) {
            ts = m.timestamp; photo = m.photoPath; originalPhoto = m.photoPath
            description = m.description; weight = m.weightGrams.field(); name = m.name ?: ""
            kcal = m.calories.field(); protein = m.protein.field(); carbs = m.carbs.field(); fat = m.fat.field()
            planned = m.planned; aiNote = m.aiNote
            if (m.aiState == AiState.ERROR) aiError = m.aiNote
            setBase(m.weightGrams, m.calories, m.protein, m.carbs, m.fat)
            loaded = true
        }
    }

    // "Duplicate": same food, nutrition and a copy of the photo; the time is now (or the chosen day)
    LaunchedEffect(copyFromId) {
        if (copied) return@LaunchedEffect
        val src = dao.get(copyFromId)
        if (src != null) {
            description = src.description; weight = src.weightGrams.field(); name = src.name ?: ""
            kcal = src.calories.field(); protein = src.protein.field(); carbs = src.carbs.field(); fat = src.fat.field()
            aiNote = src.aiNote
            setBase(src.weightGrams, src.calories, src.protein, src.carbs, src.fat)
            photo = src.photoPath // the same picture, shared (deleting one meal keeps it for the other)
        }
        copied = true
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
            aiError = "Couldn't load photo: ${e.message}"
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

    // "Snap a meal" opens the camera right away (once, even across rotation)
    var autoCameraDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (autoCamera && !autoCameraDone && mealId == 0L) {
            autoCameraDone = true
            openCamera()
        }
    }

    fun discard() {
        if (photo != null && photo != originalPhoto) Photos.release(ctx, photo)
        onDone()
    }
    BackHandler { discard() }

    fun analyzeNow() = scope.launch {
        analyzing = true
        aiError = null
        try {
            val p = Graph.settings.value
            val n = OpenAiClient.analyze(p.apiKey, p.model, Photos.fileOrNull(ctx, photo), description, weight.num())
            if (name.isBlank()) name = n.name
            kcal = n.calories.field(); protein = n.protein.field(); carbs = n.carbs.field(); fat = n.fat.field()
            setBase(weight.num(), n.calories, n.protein, n.carbs, n.fat)
            aiNote = n.note
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            aiError = e.message ?: "AI request failed"
        } finally {
            analyzing = false
        }
    }

    fun save() = scope.launch {
        val p = Graph.settings.value
        val base = original ?: Meal(timestamp = ts)
        var m = base.copy(
            timestamp = ts,
            description = description.trim(),
            weightGrams = weight.num(),
            photoPath = photo,
            name = name.trim().ifBlank { null },
            calories = kcal.num(), protein = protein.num(), carbs = carbs.num(), fat = fat.num(),
            planned = planned,
            aiNote = aiNote,
        )
        val needsAi = m.calories == null && p.apiKey.isNotBlank() && (m.photoPath != null || m.description.isNotBlank())
        m = m.copy(
            aiState = when {
                needsAi -> AiState.PENDING
                m.calories != null && aiNote != null -> AiState.DONE
                m.calories != null -> AiState.NONE
                else -> m.aiState.takeIf { it != AiState.PENDING } ?: AiState.NONE
            },
        )
        val id = if (m.id == 0L) dao.insert(m) else m.id.also { dao.update(m) }
        if (originalPhoto != null && originalPhoto != photo) Photos.release(ctx, originalPhoto)
        if (needsAi) Jobs.analyze(ctx, id)
        val app = ctx.applicationContext
        Graph.appScope.launch { Notifier.checkMilestones(app) }
        onDone()
    }

    fun saveToMenu() = scope.launch {
        val k = kcal.num() ?: return@launch
        val title = name.trim().ifBlank { description.trim().take(40) }
        if (title.isBlank()) return@launch
        val item = MenuItem(
            name = title, description = description.trim(), weightGrams = weight.num(),
            calories = k, protein = protein.num(), carbs = carbs.num(), fat = fat.num(),
        )
        val menuDao = Graph.db.menu()
        val existing = menuDao.byName(title)
        // the menu shows the same photo file as the meal (shared, not copied)
        val menuPhoto = photo ?: existing?.photoPath
        if (existing != null) {
            menuDao.update(item.copy(id = existing.id, createdAt = existing.createdAt, photoPath = menuPhoto))
            if (existing.photoPath != menuPhoto) Photos.release(ctx, existing.photoPath)
        } else {
            menuDao.insert(item.copy(photoPath = menuPhoto))
        }
        menuMsg = if (existing != null) "⭐ Updated \"$title\" in your menu" else "⭐ Saved \"$title\" to your menu"
    }

    val dateTime = ts.toLocalDateTime()
    val isNew = mealId == 0L

    if (showMenu) {
        MenuScreen(
            items = menu,
            adding = menuAdds,
            onPick = { item ->
                val x = Portion.of(item)
                if (photo == null && item.photoPath != null) photo = item.photoPath // same picture as the menu
                if (menuAdds) {
                    addPortion(x); menuMsg = "➕ Added \"${item.name}\" to this meal"
                } else {
                    applyPortion(x); menuMsg = "📋 \"${item.name}\" from your menu: change anything you like"
                }
                showMenu = false
            },
            onDelete = { item -> scope.launch { Graph.db.menu().delete(item); Photos.release(ctx, item.photoPath) } },
            onBack = { showMenu = false },
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = { discard() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                title = { Text(if (copyFromId != 0L) "Duplicate meal" else if (mealId == 0L) "New meal" else "Edit meal") },
                actions = {
                    if (mealId != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete") }
                    TextButton(onClick = { save() }, enabled = loaded && !busyPhoto) { Text("Save") }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isNew) {
                FilledTonalButton(onClick = { openMenu() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("📋  From my menu" + if (menu.isNotEmpty()) " (${menu.size})" else "", style = MaterialTheme.typography.titleSmall)
                }
            }

            // ---- photo
            val shape = RoundedCornerShape(16.dp)
            if (photo != null) {
                AsyncImage(
                    model = Photos.fileOrNull(ctx, photo),
                    contentDescription = "Meal photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(shape),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { openCamera() }) { Icon(Icons.Default.PhotoCamera, null); Text(" Retake") }
                    OutlinedButton(onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Default.Image, null); Text(" Replace")
                    }
                    TextButton(onClick = { setPhoto(null) }) { Text("Remove") }
                }
            } else {
                Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                    if (busyPhoto) {
                        CircularProgressIndicator()
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = { openCamera() }, modifier = Modifier.height(64.dp)) {
                                Icon(Icons.Default.PhotoCamera, null); Text("  Take photo")
                            }
                            FilledTonalButton(
                                onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.height(64.dp),
                            ) { Icon(Icons.Default.Image, null); Text("  Gallery") }
                        }
                    }
                }
            }

            // ---- her description
            OutlinedTextField(
                value = description, onValueChange = { description = it },
                label = { Text("What did you eat?") },
                placeholder = { Text("e.g. 2 slices whole-wheat toast, half an avocado, 1 fried egg") },
                minLines = 3, modifier = Modifier.fillMaxWidth(),
            )
            // ---- "you had this before": known foods matching what she's typing
            val history = Graph.game.collectAsStateWithLifecycle().value.meals
            val query = description.ifBlank { name }
            val showSuggestions = isNew && kcal.isBlank()
            val suggestions = remember(query, menu, history, showSuggestions) {
                if (showSuggestions) Portion.suggestions(query, menu, history) else emptyList()
            }
            if (suggestions.isNotEmpty()) {
                Text("Had this before? Tap to fill in:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                suggestions.forEach { x ->
                    AssistChip(
                        onClick = { applyPortion(x) },
                        label = {
                            Text(
                                (if (x.fromMenu) "⭐ " else "🕘 ") + x.name +
                                    (x.grams?.let { " · ${it.roundToInt()} g" } ?: "") + " · ${x.kcal.roundToInt()} kcal",
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
            OutlinedTextField(
                value = weight, onValueChange = { onWeightChange(it) },
                label = { Text("Weight eaten (grams)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            val bw = baseW
            val bk = baseK
            if (bw != null && bk != null) {
                Text(
                    "⚖️ Nutrition follows the weight: ${bk.roundToInt()} kcal per ${bw.roundToInt()} g (${(bk * 100 / bw).roundToInt()} kcal / 100 g)",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AssistChip(
                    onClick = { showDate = true }, label = { Text(dateTime.format(dayTitle)) },
                    leadingIcon = { Icon(Icons.Default.CalendarToday, null, Modifier.size(18.dp)) },
                )
                AssistChip(
                    onClick = { showTime = true }, label = { Text(dateTime.format(timeFmt)) },
                    leadingIcon = { Icon(Icons.Default.Schedule, null, Modifier.size(18.dp)) },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Planned meal", style = MaterialTheme.typography.bodyLarge)
                    Text("Not eaten yet, not counted in totals", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = planned, onCheckedChange = { planned = it })
            }

            HorizontalDivider()

            // ---- nutrition
            Text("Nutrition", style = MaterialTheme.typography.titleMedium)
            if (prefs.apiKey.isBlank()) {
                Text("Add your OpenAI API key in Settings to get automatic estimates. You can always type numbers yourself.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                if (analyzing) {
                    Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
                        Text("  ✨ AI is looking at your food…", style = MaterialTheme.typography.titleSmall)
                    }
                } else {
                    GradientButton(
                        "Estimate with AI", onClick = { analyzeNow() }, leading = "✨",
                        enabled = photo != null || description.isNotBlank(), modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (prefs.monthlyLimitUsd <= 0) {
                    Text(
                        "⚠️ No monthly AI spending limit set. Add one in Settings → AI usage & cost.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    )
                }
                Text("Or just save: if calories are empty, AI fills them in the background.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            aiError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            aiNote?.let { Text("AI: $it", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic) }

            OutlinedTextField(name, { name = it }, label = { Text("Dish name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            NumberField("Calories (kcal)", kcal, Modifier.fillMaxWidth()) { kcal = it; rebase() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Protein g", protein, Modifier.weight(1f)) { protein = it; rebase() }
                NumberField("Carbs g", carbs, Modifier.weight(1f)) { carbs = it; rebase() }
                NumberField("Fat g", fat, Modifier.weight(1f)) { fat = it; rebase() }
            }

            // ---- "ate something else with it?": add from the menu or describe it, on top of what's here
            if (kcal.num() != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("➕ Ate something else with it?", style = MaterialTheme.typography.titleSmall)
                        Text("Add it on top: the calories and macros add up.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { menuAdds = true; showMenu = true }, enabled = menu.isNotEmpty(),
                                modifier = Modifier.weight(1f)) { Text("📋 From menu") }
                            OutlinedButton(onClick = { showExtra = true }, modifier = Modifier.weight(1f)) { Text("✏️ Describe it") }
                        }
                    }
                }
            }

            // ---- duplicate / save to menu
            val canMenu = kcal.num() != null && (name.isNotBlank() || description.isNotBlank())
            if (!isNew || canMenu) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!isNew) {
                        OutlinedButton(onClick = { onDuplicate(mealId) }, modifier = Modifier.weight(1f).height(52.dp)) { Text("📋 Duplicate") }
                    }
                    if (canMenu) {
                        OutlinedButton(onClick = { saveToMenu() }, modifier = Modifier.weight(1f).height(52.dp)) { Text("⭐ Save to menu") }
                    }
                }
            }
            menuMsg?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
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
                        planned = ts > System.currentTimeMillis()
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
                    planned = ts > System.currentTimeMillis()
                    showTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Cancel") } },
            text = { TimePicker(state) },
        )
    }
    if (showExtra) {
        AddExtraDialog(
            hasAi = prefs.apiKey.isNotBlank(),
            onAdd = { x -> addPortion(x); menuMsg = "➕ Added \"${x.name}\" to this meal"; showExtra = false },
            onDismiss = { showExtra = false },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this meal?") },
            text = { Text("This removes the entry and its photo.") },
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

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier,
    )
}


/**
 * "+ hot chocolate": she describes the extra thing and either lets the AI estimate just that,
 * or types its calories herself. The result is added on top of the meal.
 */
@Composable
private fun AddExtraDialog(hasAi: Boolean, onAdd: (Portion) -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var what by rememberSaveable { mutableStateOf("") }
    var grams by rememberSaveable { mutableStateOf("") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun estimate() = scope.launch {
        busy = true; error = null
        try {
            val p = Graph.settings.value
            val g = grams.num()
            val n = OpenAiClient.analyze(p.apiKey, p.model, null, what.trim(), g)
            onAdd(Portion(n.name.ifBlank { what.trim() }, what.trim(), g, n.calories, n.protein, n.carbs, n.fat))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            error = e.message ?: "AI request failed"
        } finally {
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("➕ Add to this meal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = what, onValueChange = { what = it }, label = { Text("What else did you have?") },
                    placeholder = { Text("e.g. hot chocolate, 1 mug") }, modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("Grams (optional)", grams, Modifier.weight(1f)) { grams = it }
                    NumberField("kcal (if you know)", kcal, Modifier.weight(1f)) { kcal = it }
                }
                if (busy) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("  ✨ Estimating…", style = MaterialTheme.typography.bodyMedium)
                    }
                } else if (hasAi && kcal.isBlank()) {
                    Text("Leave kcal empty and AI estimates it.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (!hasAi && kcal.isBlank()) {
                    Text("Type its calories (AI needs an API key in Settings).", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            val typed = kcal.num()
            if (typed != null) {
                TextButton(onClick = { onAdd(Portion(what.trim(), what.trim(), grams.num(), typed, null, null, null)) },
                    enabled = what.isNotBlank()) { Text("Add") }
            } else {
                TextButton(onClick = { estimate() }, enabled = hasAi && what.isNotBlank() && !busy) { Text("✨ Estimate & add") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") } },
    )
}
