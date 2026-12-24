package com.shmallo.fooddiary.ui.meal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.shmallo.fooddiary.data.MenuItem
import com.shmallo.fooddiary.ui.MacroChips
import com.shmallo.fooddiary.ui.theme.Brand
import com.shmallo.fooddiary.util.Photos
import kotlin.math.roundToInt

/**
 * Her saved meals, full screen, with search. Tap one to put it in the meal (or, when the meal
 * already has food, to add it on top). The trash icon removes it from the menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(
    items: List<MenuItem>,
    /** the meal already has food: picking adds to it instead of filling it in */
    adding: Boolean,
    onPick: (MenuItem) -> Unit,
    onDelete: (MenuItem) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var query by rememberSaveable { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<MenuItem?>(null) }
    val shown = remember(items, query) {
        val q = query.trim()
        if (q.isEmpty()) items else items.filter { it.name.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text(if (adding) "Add from my menu" else "📋 My menu") },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Search your menu") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, "Clear search") }
                },
                singleLine = true, shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth(),
            )
            if (adding) {
                Text(
                    "Tap a meal to add it on top of what's already in this meal.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            when {
                items.isEmpty() -> Empty("⭐", "Your menu is empty",
                    "Open a meal you eat often and tap \"Save to menu\". Next time, add it here in one tap.")
                shown.isEmpty() -> Empty("🔍", "Nothing matches \"${query.trim()}\"", "Try another word.")
                else -> LazyColumn(
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(shown, key = { it.id }) { item -> MenuRow(item, { onPick(item) }, { toDelete = item }) }
                }
            }
        }
    }

    toDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Remove from menu?") },
            text = { Text("\"${item.name}\" is removed from your menu. Meals you already logged stay.") },
            confirmButton = {
                TextButton(onClick = { onDelete(item); toDelete = null }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Empty(emoji: String, title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 44.sp)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MenuRow(item: MenuItem, onPick: () -> Unit, onDelete: () -> Unit) {
    val ctx = LocalContext.current
    Card(
        onClick = onPick, shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            val thumb = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp))
            val file = Photos.fileOrNull(ctx, item.photoPath)
            if (file != null) {
                AsyncImage(model = file, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = thumb)
            } else {
                Box(thumb.background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                    Text("🍽️", fontSize = 30.sp)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.description.isNotBlank() && item.description != item.name) {
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    (item.weightGrams?.let { "${it.roundToInt()} g · " } ?: "") + "${item.calories.roundToInt()} kcal",
                    style = MaterialTheme.typography.labelLarge, color = Brand.Coral,
                )
                MacroChips(item.protein, item.carbs, item.fat)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Remove from menu", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
