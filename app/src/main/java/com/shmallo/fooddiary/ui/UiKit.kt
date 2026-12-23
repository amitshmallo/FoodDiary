package com.shmallo.fooddiary.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.stats.Badge
import com.shmallo.fooddiary.stats.Level
import com.shmallo.fooddiary.stats.Quest
import com.shmallo.fooddiary.stats.Xp
import com.shmallo.fooddiary.ui.theme.Brand
import java.text.NumberFormat
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// ------------------------------------------------------------------ surfaces

/** The app's card: rounded, softly lifted; with [brush] it becomes a glowing gradient hero card. */
@Composable
fun GameCard(
    modifier: Modifier = Modifier,
    brush: Brush? = null,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val glow = Brand.Violet.copy(alpha = if (brush != null) 0.45f else 0.12f)
    val m = modifier
        .shadow(if (brush != null) 14.dp else 3.dp, shape, ambientColor = glow, spotColor = glow)
        .clip(shape)
        .background(brush ?: SolidColor(MaterialTheme.colorScheme.surfaceContainer))
        .then(if (border != null) Modifier.border(border, shape) else Modifier)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(padding)
    CompositionLocalProvider(LocalContentColor provides if (brush != null) Color.White else MaterialTheme.colorScheme.onSurface) {
        Column(m, content = content)
    }
}

/** Secondary text color that works on both plain and gradient cards. */
@Composable
fun subtle(): Color = LocalContentColor.current.copy(alpha = 0.7f)

@Composable
fun Pill(text: String, brush: Brush, modifier: Modifier = Modifier, textColor: Color = Color.White, style: TextStyle = MaterialTheme.typography.labelMedium) {
    Text(
        text,
        modifier.clip(CircleShape).background(brush).padding(horizontal = 10.dp, vertical = 4.dp),
        color = textColor, style = style, maxLines = 1,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** Primary call-to-action with the brand gradient. */
@Composable
fun GradientButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, brush: Brush = Brand.hero, enabled: Boolean = true, leading: String? = null) {
    Box(
        modifier
            .height(56.dp)
            .shadow(if (enabled) 8.dp else 0.dp, CircleShape, spotColor = Brand.Violet.copy(alpha = 0.5f))
            .clip(CircleShape)
            .background(if (enabled) brush else SolidColor(MaterialTheme.colorScheme.surfaceVariant))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            (leading?.let { "$it  " } ?: "") + text,
            color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

// ------------------------------------------------------------------ progress

/** Animated rounded progress bar. [marker] draws a tick (e.g. the target). */
@Composable
fun GradientBar(
    progress: Float,
    modifier: Modifier = Modifier,
    brush: Brush = Brand.xp,
    height: Dp = 10.dp,
    track: Color = LocalContentColor.current.copy(alpha = 0.12f),
    marker: Float? = null,
    markerColor: Color = LocalContentColor.current.copy(alpha = 0.6f),
) {
    val anim by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing), label = "bar")
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        if (anim > 0.001f) drawRoundRect(brush, size = Size(max(size.height, size.width * anim), size.height), cornerRadius = r)
        marker?.let {
            val x = size.width * it.coerceIn(0f, 1f)
            drawLine(markerColor, Offset(x, -2.dp.toPx()), Offset(x, size.height + 2.dp.toPx()), strokeWidth = 2.dp.toPx())
        }
    }
}

data class RingSpec(val progress: Float, val from: Color, val to: Color)

/** Concentric animated activity rings, outermost first. */
@Composable
fun ActivityRings(rings: List<RingSpec>, modifier: Modifier = Modifier, stroke: Dp = 13.dp, gap: Dp = 4.dp, track: Color = Color.White.copy(alpha = 0.18f)) {
    val anims = rings.map { r ->
        animateFloatAsState(r.progress.coerceIn(0f, 1f), tween(1100, easing = FastOutSlowInEasing), label = "ring").value
    }
    Canvas(modifier) {
        val s = stroke.toPx()
        val g = gap.toPx()
        rings.forEachIndexed { i, r ->
            val inset = s / 2 + i * (s + g)
            val arc = Size(size.width - inset * 2, size.height - inset * 2)
            val tl = Offset(inset, inset)
            drawArc(track, 0f, 360f, false, tl, arc, style = Stroke(s))
            val p = anims[i]
            if (p > 0.001f) {
                rotate(-90f) {
                    val brush = Brush.sweepGradient(0f to r.from, max(p, 0.01f) to r.to, 1f to r.to, center = center)
                    drawArc(brush, 0f, 360f * min(p, 0.999f), false, tl, arc, style = Stroke(s, cap = StrokeCap.Round))
                }
            }
        }
    }
}

/** Animated number (counts up/down to [value]). */
@Composable
fun CountUpText(value: Int, style: TextStyle, modifier: Modifier = Modifier, prefix: String = "", suffix: String = "", color: Color = Color.Unspecified) {
    val anim by animateIntAsState(value, tween(900, easing = FastOutSlowInEasing), label = "count")
    Text(prefix + NumberFormat.getIntegerInstance().format(anim) + suffix, modifier, style = style, color = color, maxLines = 1)
}

// ------------------------------------------------------------------ identity: level, streak

@Composable
fun LevelAvatar(level: Level, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size)) {
        Box(
            Modifier.fillMaxSize().shadow(6.dp, CircleShape, spotColor = Brand.Violet).clip(CircleShape).background(Brand.hero)
                .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(level.emoji, fontSize = (size.value * 0.46f).sp) }
        Box(
            Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp).size(size * 0.46f).clip(CircleShape).background(Brand.gold)
                .border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(level.number.toString(), color = Color(0xFF4A2A00), fontWeight = FontWeight.Black, fontSize = (size.value * 0.22f).sp)
        }
    }
}

@Composable
fun StreakChip(streak: Int, modifier: Modifier = Modifier) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val s by pulse.animateFloat(1f, if (streak > 0) 1.08f else 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "s")
    Row(
        modifier.scale(s).clip(CircleShape)
            .background(if (streak > 0) Brand.fire else SolidColor(MaterialTheme.colorScheme.surfaceVariant))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (streak > 0) "🔥" else "🪵", fontSize = 16.sp)
        Spacer(Modifier.width(4.dp))
        Text(
            streak.toString(), fontWeight = FontWeight.Black,
            color = if (streak > 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** Top of every tab: level avatar + XP bar (tap → Trophies), streak flame, settings. */
@Composable
fun GameHeader(title: String, onTrophies: () -> Unit, onSettings: () -> Unit) {
    val g by Graph.game.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        LevelAvatar(g.level, 46.dp, Modifier.clickable(onClick = onTrophies))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).clickable(onClick = onTrophies)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
            Text(
                "Lv ${g.level.number} · ${g.level.title}",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            GradientBar(g.level.fraction, Modifier.width(150.dp), height = 6.dp)
        }
        StreakChip(g.streak)
        IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Settings") }
    }
}

// ------------------------------------------------------------------ quests & badges

@Composable
fun QuestRow(q: Quest) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val pop by animateFloatAsState(if (q.done) 1f else 0.9f, spring(Spring.DampingRatioHighBouncy), label = "pop")
        Box(
            Modifier.size(42.dp).scale(pop).clip(CircleShape)
                .background(if (q.done) Brand.fresh else SolidColor(MaterialTheme.colorScheme.surfaceVariant)),
            contentAlignment = Alignment.Center,
        ) { Text(if (q.done) "✓" else q.emoji, fontSize = if (q.done) 20.sp else 18.sp, color = Color.White, fontWeight = FontWeight.Black) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(q.title, style = MaterialTheme.typography.titleSmall)
            Text(q.detail, style = MaterialTheme.typography.bodySmall, color = subtle())
            Spacer(Modifier.height(4.dp))
            GradientBar(q.progress, height = 6.dp, brush = if (q.done) Brand.fresh else Brand.hero)
        }
        Spacer(Modifier.width(10.dp))
        Pill(
            "+${Xp.QUEST} XP",
            if (q.done) Brand.gold else SolidColor(MaterialTheme.colorScheme.surfaceVariant),
            textColor = if (q.done) Color(0xFF4A2A00) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun Medallion(b: Badge, modifier: Modifier = Modifier) {
    Column(modifier.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val ringColor = MaterialTheme.colorScheme.primary
        val track = MaterialTheme.colorScheme.surfaceVariant
        Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
            if (!b.unlocked) {
                Canvas(Modifier.fillMaxSize()) {
                    val s = 5.dp.toPx()
                    drawArc(track, 0f, 360f, false, Offset(s / 2, s / 2), Size(size.width - s, size.height - s), style = Stroke(s))
                    if (b.fraction > 0f) {
                        drawArc(ringColor, -90f, 360f * b.fraction, false, Offset(s / 2, s / 2), Size(size.width - s, size.height - s), style = Stroke(s, cap = StrokeCap.Round))
                    }
                }
            }
            Box(
                Modifier.size(if (b.unlocked) 74.dp else 60.dp)
                    .then(if (b.unlocked) Modifier.shadow(8.dp, CircleShape, spotColor = Brand.Amber) else Modifier)
                    .clip(CircleShape)
                    .background(if (b.unlocked) Brand.gold else SolidColor(MaterialTheme.colorScheme.surfaceVariant))
                    .then(if (b.unlocked) Modifier.border(3.dp, Color.White.copy(alpha = 0.85f), CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(b.emoji, fontSize = if (b.unlocked) 32.sp else 26.sp, modifier = Modifier.alpha(if (b.unlocked) 1f else 0.35f))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(b.title, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            if (b.unlocked) b.detail else progressText(b),
            style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, color = subtle(), maxLines = 2,
        )
    }
}

private fun progressText(b: Badge): String = when {
    b.id == "goalhalf" || b.id == "goaldone" ->
        "${(b.current * 100).toInt()}% of the way · ${b.detail}"
    b.id.startsWith("fat") || b.id.startsWith("scale") ->
        "${"%.1f".format(max(0.0, b.current))} / ${"%.1f".format(b.target)} kg"
    else -> "${b.current.toInt()} / ${b.target.toInt()} · ${b.detail}"
}

// ------------------------------------------------------------------ celebration

private data class Particle(
    val x: Float, val y0: Float, val vx: Float, val vy: Float,
    val spin: Float, val wobble: Float, val w: Float, val h: Float, val color: Color,
)

private val confettiColors = listOf(Brand.Violet, Brand.Pink, Brand.Coral, Brand.Amber, Brand.Gold, Brand.Mint, Brand.Sky)

@Composable
fun Confetti(modifier: Modifier = Modifier, key: Any = Unit) {
    val particles = remember(key) {
        List(150) {
            Particle(
                x = Random.nextFloat(), y0 = Random.nextFloat(), vx = Random.nextFloat() - 0.5f,
                vy = 0.12f + Random.nextFloat() * 0.25f, spin = Random.nextFloat() * 2 - 1,
                wobble = 2 + Random.nextFloat() * 4, w = 14f + Random.nextFloat() * 14f, h = 8f + Random.nextFloat() * 10f,
                color = confettiColors.random(),
            )
        }
    }
    var t by remember(key) { mutableFloatStateOf(0f) }
    LaunchedEffect(key) {
        val start = withFrameMillis { it }
        while (t < 5f) t = (withFrameMillis { it } - start) / 1000f
    }
    Canvas(modifier) {
        val fade = (1f - (t - 3.8f)).coerceIn(0f, 1f)
        particles.forEach { p ->
            val x = p.x * size.width + p.vx * t * size.width * 0.25f + sin(t * p.wobble) * 18f
            val y = (-0.1f - p.y0 * 0.6f) * size.height + (p.vy * t + 0.18f * t * t) * size.height
            rotate(p.spin * t * 540f, Offset(x, y)) {
                drawRect(p.color, Offset(x - p.w / 2, y - p.h / 2), Size(p.w, p.h), alpha = fade)
            }
        }
    }
}

data class Celebration(val level: Level?, val badges: List<Badge>)

@Composable
fun CelebrationDialog(c: Celebration, onDismiss: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(c) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        shown = true
    }
    val pop by animateFloatAsState(if (shown) 1f else 0.3f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "pop")
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
            GameCard(Modifier.padding(28.dp).fillMaxWidth().scale(pop), brush = Brand.hero, padding = 24.dp) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val lvl = c.level
                    if (lvl != null) {
                        Text(lvl.emoji, fontSize = 64.sp)
                        Text("LEVEL UP!", style = MaterialTheme.typography.displaySmall)
                        Text("Level ${lvl.number} · ${lvl.title}", style = MaterialTheme.typography.titleLarge)
                    } else {
                        Text(c.badges.firstOrNull()?.emoji ?: "🏆", fontSize = 64.sp)
                        Text(
                            if (c.badges.size == 1) "Badge unlocked!" else "${c.badges.size} badges unlocked!",
                            style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                        )
                    }
                    c.badges.take(6).forEach { b ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.16f)).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(b.emoji, fontSize = 26.sp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(b.title, style = MaterialTheme.typography.titleSmall)
                                Text(b.detail, style = MaterialTheme.typography.bodySmall, color = subtle())
                            }
                        }
                    }
                    if (c.badges.size > 6) Text("+${c.badges.size - 6} more in Trophies", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Brand.Violet),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text("Awesome! 🙌", style = MaterialTheme.typography.titleMedium) }
                }
            }
            Confetti(Modifier.fillMaxSize(), key = c)
        }
    }
}
