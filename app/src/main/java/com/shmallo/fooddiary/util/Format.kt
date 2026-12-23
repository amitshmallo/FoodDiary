package com.shmallo.fooddiary.util

import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.roundToInt

private val intFormat: NumberFormat = NumberFormat.getIntegerInstance()

fun Double.kcal(): String = intFormat.format(roundToInt())
fun Int.kcal(): String = intFormat.format(this)
fun Double.grams(): String = "${roundToInt()}g"
fun Double.kg(): String = String.format(Locale.getDefault(), "%.2f", this)

fun LocalDate.startMillis(): Long = atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun firstDayOfWeek(): java.time.DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek
fun LocalDate.startOfWeek(): LocalDate = with(TemporalAdjusters.previousOrSame(firstDayOfWeek()))

val dayTitle: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
val shortDay: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
val monthTitle: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun Double.kg1(): String = String.format(Locale.getDefault(), "%.1f", this)

/** Signed one-decimal kg change with an arrow, e.g. "▼ 0.4" / "▲ 0.2" / "± 0.0". */
fun Double.kgDelta(): String = when {
    this < -0.05 -> "▼ ${(-this).kg1()}"
    this > 0.05 -> "▲ ${this.kg1()}"
    else -> "± 0.0"
}
