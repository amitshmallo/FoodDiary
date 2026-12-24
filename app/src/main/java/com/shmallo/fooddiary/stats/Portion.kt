package com.shmallo.fooddiary.stats

import com.shmallo.fooddiary.data.Meal
import com.shmallo.fooddiary.data.MenuItem
import java.util.Locale

/**
 * Nutrition for a known amount of food. Used to rescale when the weight changes:
 * 200 g of hummus = 330 kcal, so 150 g = 248 kcal.
 */
data class Portion(
    val name: String,
    val description: String,
    val grams: Double?,
    val kcal: Double,
    val protein: Double?,
    val carbs: Double?,
    val fat: Double?,
    /** where it came from, for the suggestion chip */
    val fromMenu: Boolean = false,
) {
    /** Same food, scaled to [toGrams]. Unchanged if either weight is unknown. */
    fun scaledTo(toGrams: Double?): Portion {
        if (grams == null || grams <= 0 || toGrams == null || toGrams <= 0) return this
        val f = toGrams / grams
        return copy(grams = toGrams, kcal = kcal * f, protein = protein?.times(f), carbs = carbs?.times(f), fat = fat?.times(f))
    }

    /**
     * This plus [other] as one meal ("eggs on toast" + "hot chocolate"): calories and macros add up,
     * and the weight only if both are known (otherwise it's unknown, so nothing rescales wrongly).
     */
    operator fun plus(other: Portion): Portion {
        fun sum(a: Double?, b: Double?) = if (a == null && b == null) null else (a ?: 0.0) + (b ?: 0.0)
        fun join(a: String, b: String, sep: String) = listOf(a.trim(), b.trim()).filter { it.isNotEmpty() }.joinToString(sep)
        return Portion(
            name = join(name, other.name, " + "),
            description = join(description, other.description.ifBlank { other.name }, "\n+ "),
            grams = if (grams != null && other.grams != null) grams + other.grams else null,
            kcal = kcal + other.kcal,
            protein = sum(protein, other.protein), carbs = sum(carbs, other.carbs), fat = sum(fat, other.fat),
        )
    }

    val kcalPer100g: Double? get() = grams?.takeIf { it > 0 }?.let { kcal * 100 / it }

    companion object {
        fun of(m: Meal): Portion? = m.calories?.let {
            Portion(m.name ?: m.description, m.description, m.weightGrams, it, m.protein, m.carbs, m.fat)
        }

        fun of(i: MenuItem): Portion = Portion(i.name, i.description, i.weightGrams, i.calories, i.protein, i.carbs, i.fat, fromMenu = true)

        private fun norm(s: String) = s.lowercase(Locale.getDefault()).trim()

        /**
         * Meals she had before that look like what she's typing: menu items first, then past meals
         * (newest first) that have calories and a weight, so they can be scaled.
         */
        fun suggestions(query: String, menu: List<MenuItem>, history: List<Meal>, max: Int = 3): List<Portion> {
            val q = norm(query)
            if (q.length < 3) return emptyList()
            fun matches(name: String): Boolean {
                val n = norm(name)
                return n.length >= 3 && (n.contains(q) || q.contains(n))
            }
            val fromMenu = menu.filter { matches(it.name) }.map(::of)
            val fromHistory = history.asReversed().asSequence()
                .filter { !it.planned && it.calories != null && (it.weightGrams ?: 0.0) > 0 }
                .filter { matches(it.name ?: "") }
                .mapNotNull(::of)
                .toList()
            return (fromMenu + fromHistory).distinctBy { norm(it.name) }.take(max)
        }
    }
}
