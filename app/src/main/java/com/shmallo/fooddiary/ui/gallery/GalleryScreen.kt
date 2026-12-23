package com.shmallo.fooddiary.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.ui.GameHeader
import com.shmallo.fooddiary.ui.GradientButton
import androidx.compose.ui.unit.sp
import com.shmallo.fooddiary.data.AiState
import com.shmallo.fooddiary.util.Photos
import com.shmallo.fooddiary.util.dayTitle
import com.shmallo.fooddiary.util.kcal

@Composable
fun GalleryScreen(onOpenMeal: (Long) -> Unit, onNewMeal: (camera: Boolean) -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val meals by remember { Graph.db.meals().withPhotos() }.collectAsStateWithLifecycle(emptyList())
    val byDay = remember(meals) { meals.groupBy { it.date } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SmallFloatingActionButton(
                    onClick = { onNewMeal(false) },
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) { Icon(Icons.Default.Edit, "Add meal without photo", tint = MaterialTheme.colorScheme.primary) }
                GradientButton("Snap a meal", onClick = { onNewMeal(true) }, leading = "📸")
            }
        },
    ) { pad ->
      Column(Modifier.padding(pad).fillMaxSize()) {
        GameHeader("Gallery", onSettings, subtitle = if (meals.isEmpty()) null else "📸 ${meals.size} photos")
        if (meals.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("📸", fontSize = 56.sp)
                Text("Your food gallery", style = MaterialTheme.typography.headlineSmall)
                Text("Every meal you snap shows up here with its calories.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            return@Column
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            byDay.forEach { (day, list) ->
                item(span = { GridItemSpan(maxLineSpan) }, key = "h$day") {
                    Text(
                        day.format(dayTitle),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
                    )
                }
                items(list, key = { it.id }) { m ->
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).clickable { onOpenMeal(m.id) },
                    ) {
                        AsyncImage(
                            model = Photos.fileOrNull(ctx, m.photoPath),
                            contentDescription = m.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        // calories & macros printed on every photo
                        Column(
                            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        ) {
                            val label = when {
                                m.calories != null -> "${m.calories.kcal()} kcal"
                                m.aiState == AiState.PENDING -> "estimating…"
                                else -> "? kcal"
                            }
                            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            if (m.calories != null) {
                                Text(
                                    "P${(m.protein ?: 0.0).toInt()} C${(m.carbs ?: 0.0).toInt()} F${(m.fat ?: 0.0).toInt()}",
                                    color = Color.White, style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1, overflow = TextOverflow.Clip, textAlign = TextAlign.Start,
                                )
                            }
                        }
                        if (m.planned) {
                            Text(
                                "Planned",
                                Modifier.align(Alignment.TopEnd).padding(4.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp),
                                color = Color.White, style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }
      }
    }
}
