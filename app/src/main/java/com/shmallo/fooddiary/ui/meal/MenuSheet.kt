package com.shmallo.fooddiary.ui.meal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shmallo.fooddiary.data.MenuItem
import com.shmallo.fooddiary.ui.MacroChips
import com.shmallo.fooddiary.ui.theme.Brand
import kotlin.math.roundToInt

/** Her saved meals. Tap one to fill in the meal; the trash icon removes it from the menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuSheet(items: List<MenuItem>, onPick: (MenuItem) -> Unit, onDelete: (MenuItem) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<MenuItem?>(null) }
    val shown = remember(items, query) {
        val q = query.trim()
        if (q.isEmpty()) items else items.filter { it.name.contains(q, ignoreCase = true) || it.description.contains(q, ignoreCase = true) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("📋 My menu", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            if (items.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("⭐", fontSize = 44.sp)
                    Text("Your menu is empty", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Open a meal you eat often and tap \"Save to menu\". Next time, add it here in one tap.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                if (items.size > 5) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, placeholder = { Text("Search your menu") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                }
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
private fun MenuRow(item: MenuItem, onPick: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPick)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Text("🍽️", fontSize = 24.sp, modifier = Modifier.clip(RoundedCornerShape(14.dp)))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (item.weightGrams?.let { "${it.roundToInt()} g · " } ?: "") + "${item.calories.roundToInt()} kcal",
                style = MaterialTheme.typography.labelLarge, color = Brand.Coral,
            )
            MacroChips(item.protein, item.carbs, item.fat)
        }
        IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Remove from menu", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
