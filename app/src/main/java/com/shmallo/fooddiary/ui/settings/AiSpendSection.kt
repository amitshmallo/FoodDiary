package com.shmallo.fooddiary.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.ai.AiUsage
import com.shmallo.fooddiary.ai.AiUsage.usd
import com.shmallo.fooddiary.data.Prefs
import com.shmallo.fooddiary.ui.GameCard
import com.shmallo.fooddiary.ui.GradientBar
import com.shmallo.fooddiary.ui.subtle
import com.shmallo.fooddiary.ui.theme.Brand
import com.shmallo.fooddiary.ui.theme.LocalStatusColors
import java.text.NumberFormat

private fun fmt(v: Double): String = if (v == 0.0) "" else v.toBigDecimal().stripTrailingZeros().toPlainString()
private fun String.money(): Double? = replace(',', '.').trim().let { if (it.isEmpty()) 0.0 else it.toDoubleOrNull() }?.takeIf { it >= 0 }

/** "AI usage & cost": what this month's estimates cost, the price used, and her monthly limit. */
@Composable
fun AiSpendSection(p: Prefs) {
    val settings = Graph.settings
    val spent = AiUsage.monthCost(p)
    val calls = AiUsage.monthCalls(p)
    val limit = p.monthlyLimitUsd
    val avg = if (calls > 0 && spent > 0) spent / calls else null
    val price = AiUsage.price(p)
    val custom = p.priceInPerM > 0 || p.priceOutPerM > 0
    val n = NumberFormat.getIntegerInstance()

    GameCard(Modifier.fillMaxWidth()) {
        Text("This month", style = MaterialTheme.typography.labelLarge, color = subtle())
        Row(verticalAlignment = Alignment.Bottom) {
            Text(usd(spent), style = MaterialTheme.typography.headlineMedium)
            if (limit > 0) Text("  of ${usd(limit)} limit", style = MaterialTheme.typography.titleSmall, color = subtle())
        }
        if (limit > 0) {
            val frac = (spent / limit).toFloat()
            Spacer(Modifier.height(6.dp))
            GradientBar(
                frac, height = 10.dp,
                brush = when {
                    frac >= 1f -> SolidColor(LocalStatusColors.current.bad)
                    frac >= 0.8f -> SolidColor(LocalStatusColors.current.warning)
                    else -> Brand.fresh
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "$calls AI estimate${if (calls == 1) "" else "s"} · ${n.format(AiUsage.monthInTokens(p))} tokens in · ${n.format(AiUsage.monthOutTokens(p))} out",
            style = MaterialTheme.typography.bodySmall,
        )
        avg?.let {
            Text(
                "About ${usd(it)} per meal" + if (limit > 0 && limit > spent) " · room for ~${((limit - spent) / it).toInt()} more this month" else "",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            "Last month ${usd(AiUsage.lastMonthCost(p))} · all time ${usd(p.totalCostUsd)}",
            style = MaterialTheme.typography.bodySmall, color = subtle(),
        )
        if (limit > 0 && spent >= limit) {
            Spacer(Modifier.height(4.dp))
            Text(
                "⛔ Limit reached: AI estimates are paused until next month. You can still type calories yourself.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
            )
        }
    }

    if (limit <= 0) {
        Text(
            "⚠️ No monthly limit is set, so AI estimates have no spending cap. Enter an amount below, e.g. $2.",
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(LocalStatusColors.current.warning.copy(alpha = 0.18f)).padding(12.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    } else if (price == null) {
        Text(
            "⛔ AI is paused: a limit is set but there's no price for \"${p.model}\". Enter its prices below or pick a model from the list.",
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.errorContainer).padding(12.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }

    // ---- monthly limit
    var limitText by remember(p.monthlyLimitUsd) { mutableStateOf(fmt(p.monthlyLimitUsd)) }
    OutlinedTextField(
        value = limitText,
        onValueChange = { t ->
            limitText = t
            t.money()?.let { v -> settings.update { it.copy(monthlyLimitUsd = v) } }
        },
        label = { Text("Monthly spending limit") },
        prefix = { Text("$") },
        placeholder = { Text("e.g. 2") },
        supportingText = { Text("AI stops estimating once this month's cost reaches it. Empty = no limit.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    // ---- price used for the cost
    var editPrices by remember { mutableStateOf(custom) }
    Text(
        if (price != null) {
            "Price for ${p.model.ifBlank { Prefs.DEFAULT_MODEL }}: ${usd(price.input)} per 1M input tokens, ${usd(price.output)} per 1M output tokens" +
                if (custom) " (your prices)" else " (OpenAI list price, may change)"
        } else {
            "⚠️ No built-in price for \"${p.model}\". Enter its price below to track cost."
        },
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        "Costs are counted from the exact tokens OpenAI reports for each call. Your OpenAI billing page is the final word.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (!editPrices && price != null) {
        TextButton(onClick = { editPrices = true }) { Text("Prices changed? Edit them") }
    }
    if (editPrices || price == null) {
        var inText by remember(p.priceInPerM) { mutableStateOf(fmt(p.priceInPerM)) }
        var outText by remember(p.priceOutPerM) { mutableStateOf(fmt(p.priceOutPerM)) }
        val def = AiUsage.builtInPrice(p.model.ifBlank { Prefs.DEFAULT_MODEL })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = inText,
                onValueChange = { t -> inText = t; t.money()?.let { v -> settings.update { it.copy(priceInPerM = v) } } },
                label = { Text("Input / 1M") }, prefix = { Text("$") },
                placeholder = { Text(def?.let { fmt(it.input) } ?: "") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true, modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = outText,
                onValueChange = { t -> outText = t; t.money()?.let { v -> settings.update { it.copy(priceOutPerM = v) } } },
                label = { Text("Output / 1M") }, prefix = { Text("$") },
                placeholder = { Text(def?.let { fmt(it.output) } ?: "") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true, modifier = Modifier.weight(1f),
            )
        }
        if (custom) {
            TextButton(onClick = {
                settings.update { it.copy(priceInPerM = 0.0, priceOutPerM = 0.0) }
                editPrices = false
            }) { Text("Use built-in prices") }
        }
    }
}
