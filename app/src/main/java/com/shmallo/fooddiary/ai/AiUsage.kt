package com.shmallo.fooddiary.ai

import com.shmallo.fooddiary.Graph
import com.shmallo.fooddiary.data.Prefs
import org.json.JSONObject
import java.time.YearMonth
import java.util.Locale

/** USD per 1M tokens. */
data class Price(val input: Double, val cachedInput: Double, val output: Double)

/**
 * Tracks what the OpenAI calls cost, from the exact token counts OpenAI returns with every reply,
 * and enforces her monthly spending limit.
 */
object AiUsage {
    /**
     * List prices (USD / 1M tokens) at the time of writing. OpenAI changes these now and then,
     * so she can override the price in Settings; the token counts are always exact.
     */
    private val builtIn = linkedMapOf(
        "gpt-5-nano" to Price(0.05, 0.005, 0.40),
        "gpt-5-mini" to Price(0.25, 0.025, 2.00),
        "gpt-5" to Price(1.25, 0.125, 10.00),
        "gpt-4.1-nano" to Price(0.10, 0.025, 0.40),
        "gpt-4.1-mini" to Price(0.40, 0.10, 1.60),
        "gpt-4.1" to Price(2.00, 0.50, 8.00),
        "gpt-4o-mini" to Price(0.15, 0.075, 0.60),
        "gpt-4o" to Price(2.50, 1.25, 10.00),
    )

    /** Models offered in Settings, cheapest first. */
    val models: List<String> get() = builtIn.keys.toList()

    /** Built-in price for a model name; dated names like "gpt-5-mini-2025-08-07" match their base. */
    fun builtInPrice(model: String): Price? {
        val m = model.trim().lowercase(Locale.ROOT)
        return builtIn[m] ?: builtIn.entries.filter { m.startsWith(it.key + "-") }.maxByOrNull { it.key.length }?.value
    }

    /** The price used for cost: her override if set, else the built-in one. */
    fun price(p: Prefs): Price? {
        if (p.priceInPerM > 0 || p.priceOutPerM > 0) {
            return Price(p.priceInPerM, p.priceInPerM / 10, p.priceOutPerM)
        }
        return builtInPrice(p.model.ifBlank { Prefs.DEFAULT_MODEL })
    }

    fun currentMonth(): String = YearMonth.now().toString()

    /** This month's spend, treating a stale stored month as zero. */
    fun monthCost(p: Prefs): Double = if (p.usageMonth == currentMonth()) p.monthCostUsd else 0.0
    fun monthCalls(p: Prefs): Int = if (p.usageMonth == currentMonth()) p.monthCalls else 0
    fun monthInTokens(p: Prefs): Long = if (p.usageMonth == currentMonth()) p.monthInTokens else 0
    fun monthOutTokens(p: Prefs): Long = if (p.usageMonth == currentMonth()) p.monthOutTokens else 0
    fun lastMonthCost(p: Prefs): Double = when (p.usageMonth) {
        currentMonth() -> p.lastMonthCostUsd
        YearMonth.now().minusMonths(1).toString() -> p.monthCostUsd
        else -> 0.0
    }

    /** Throws if this month's limit is used up, or if a limit is set but the cost can't be counted. */
    fun checkBudget() {
        val p = Graph.settings.value
        if (p.monthlyLimitUsd > 0 && price(p) == null) {
            throw AiException(
                "Your monthly AI limit can't be checked: there's no price for the model \"${p.model}\". " +
                    "Enter its price per 1M tokens in Settings → AI usage & cost, or pick a model from the list.",
            )
        }
        if (p.monthlyLimitUsd > 0 && monthCost(p) >= p.monthlyLimitUsd) {
            throw AiException(
                "Monthly AI limit of ${usd(p.monthlyLimitUsd)} reached (${usd(monthCost(p))} spent). " +
                    "Raise it in Settings or type the calories yourself.",
            )
        }
    }

    /** Adds one reply's tokens and cost. Returns the cost of this call in USD. */
    fun record(reply: JSONObject, model: String): Double {
        val u = reply.optJSONObject("usage") ?: return 0.0
        val prompt = u.optLong("prompt_tokens")
        val cached = u.optJSONObject("prompt_tokens_details")?.optLong("cached_tokens") ?: 0L
        // reasoning tokens are already included in completion_tokens and billed as output
        val completion = u.optLong("completion_tokens")
        var cost = 0.0
        Graph.settings.update { p ->
            val price = price(p.copy(model = model)) ?: Price(0.0, 0.0, 0.0)
            cost = ((prompt - cached) * price.input + cached * price.cachedInput + completion * price.output) / 1_000_000.0
            val month = currentMonth()
            val base = if (p.usageMonth == month) p else p.copy(
                usageMonth = month,
                lastMonthCostUsd = lastMonthCost(p),
                monthCostUsd = 0.0, monthCalls = 0, monthInTokens = 0, monthOutTokens = 0,
            )
            base.copy(
                monthCostUsd = base.monthCostUsd + cost,
                monthCalls = base.monthCalls + 1,
                monthInTokens = base.monthInTokens + prompt,
                monthOutTokens = base.monthOutTokens + completion,
                totalCostUsd = base.totalCostUsd + cost,
            )
        }
        return cost
    }

    /** $0, $0.0040, $0.25, $0.851, $1.50, $12.30 */
    fun usd(v: Double): String = "$" + when {
        v == 0.0 -> "0"
        v < 0.01 -> String.format(Locale.US, "%.4f", v)
        v < 1 -> String.format(Locale.US, "%.3f", v).let { if (it.endsWith("0")) it.dropLast(1) else it }
        else -> String.format(Locale.US, "%.2f", v)
    }
}
