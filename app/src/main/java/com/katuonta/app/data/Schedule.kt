package com.katuonta.app.data

import kotlinx.serialization.Serializable
import java.util.Calendar
import java.util.TimeZone

/** One weekday's hours on a 24h clock; [closeHour] may be 24 for midnight. */
@Serializable
data class DayHours(val open: Boolean = true, val openHour: Int = 8, val closeHour: Int = 22) {
    /** Midnight to midnight. */
    val is24Hours: Boolean get() = open && openHour == 0 && closeHour == 24

    val label: String get() = when {
        !open -> "Closed"
        is24Hours -> "Open 24 hours"
        else -> "${BookingHours.hourLabel(openHour)} – ${BookingHours.hourLabel(closeHour)}"
    }

    companion object {
        val ALL_DAY = DayHours(true, 0, 24)
    }
}

/** A one-off closed day (holiday, maintenance) with an optional note for students. */
@Serializable
data class Closure(val date: String, val note: String = "")

/** Weekly operating hours, Monday first, plus special closed dates. */
@Serializable
data class WeeklySchedule(
    val days: List<DayHours> = List(7) { DayHours() },
    val closures: List<Closure> = emptyList()
) {
    /** The day's hours if the place is open on [date] ("yyyy-MM-dd"), otherwise null. */
    fun hoursOn(date: String): DayHours? {
        if (closures.any { it.date == date }) return null
        val index = weekdayIndex(date) ?: return null
        return days.getOrNull(index)?.takeIf { it.open && it.closeHour > it.openHour }
    }

    fun closureOn(date: String): Closure? = closures.find { it.date == date }

    /** Every start hour a booking may use on [date]; empty when closed. */
    fun bookableStarts(date: String): IntRange = hoursOn(date)?.let { it.openHour until it.closeHour } ?: IntRange.EMPTY

    /**
     * Days with the same hours grouped together for display: "Daily", "Mon–Fri", "Sat–Sun", "Mon, Wed"…
     * paired with that group's hours label.
     */
    fun grouped(): List<Pair<String, String>> {
        val short = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        if (days.distinctBy { it.label }.size == 1) return listOf("Daily" to days.first().label)
        val runs = mutableListOf<IntRange>()
        days.indices.forEach { i ->
            val last = runs.lastOrNull()
            if (last != null && last.last == i - 1 && days[i].label == days[i - 1].label) runs[runs.lastIndex] = last.first..i
            else runs += i..i
        }
        // Merge separate runs that share a label (e.g. Mon and Wed) into one line.
        return runs.groupBy { days[it.first].label }.map { (label, ranges) ->
            ranges.joinToString(", ") { r -> if (r.first == r.last) short[r.first] else "${short[r.first]}–${short[r.last]}" } to label
        }
    }

    /** Text version for older screens and data that still read [OpeningHours]. */
    fun toLegacy(): OpeningHours = OpeningHours(
        days[0].label, days[1].label, days[2].label, days[3].label, days[4].label, days[5].label, days[6].label
    )

    /** First problem with the hours, or null when they're valid. */
    fun problem(): String? {
        if (days.size != 7) return "Set hours for all seven days."
        days.forEachIndexed { i, d ->
            if (d.open && (d.openHour !in 0..23 || d.closeHour !in 1..24 || d.closeHour <= d.openHour)) {
                return "${DAY_NAMES[i]}: closing time must be after opening time."
            }
        }
        if (days.none { it.open }) return "Open at least one day a week."
        closures.forEach { if (BookingDates.parse(it.date) == null) return "A closure date is not valid." }
        return null
    }

    companion object {
        val DAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

        /** 0 = Monday … 6 = Sunday for a "yyyy-MM-dd" date. */
        fun weekdayIndex(date: String): Int? {
            val millis = BookingDates.parse(date) ?: return null
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = millis }
            return (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        }

        /** Reads the old free-text hours ("8:00 AM – 10:00 PM", "Closed"); unreadable days fall back to 8 AM – 8 PM. */
        fun fromLegacy(hours: OpeningHours): WeeklySchedule = WeeklySchedule(
            listOf(hours.monday, hours.tuesday, hours.wednesday, hours.thursday, hours.friday, hours.saturday, hours.sunday).map(::parseDay)
        )

        private val TIME = Regex("""(\d{1,2})(?::(\d{2}))?\s*([AaPp])\.?[Mm]""")

        private fun parseDay(text: String): DayHours {
            if (text.contains("closed", ignoreCase = true)) return DayHours(open = false)
            if (text.contains("24 hours", ignoreCase = true)) return DayHours.ALL_DAY
            val times = TIME.findAll(text).map { m ->
                val h = m.groupValues[1].toInt() % 12
                if (m.groupValues[3].equals("p", true)) h + 12 else h
            }.toList()
            if (times.size < 2) return DayHours(openHour = BookingHours.OPEN, closeHour = BookingHours.CLOSE)
            val close = if (times[1] == 0) 24 else times[1]
            return if (close > times[0]) DayHours(true, times[0], close) else DayHours(openHour = BookingHours.OPEN, closeHour = BookingHours.CLOSE)
        }
    }
}

/** The place's schedule; places saved before schedules existed are read from their text hours. */
val StudyPlace.weekly: WeeklySchedule get() = schedule ?: WeeklySchedule.fromLegacy(openingHours)

/** "Open now · until 10 PM", "Closed · opens 8 AM", "Closed today". */
fun StudyPlace.openStatus(nowMillis: Long = System.currentTimeMillis()): Pair<Boolean, String> {
    val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val today = BookingDates.format(BookingDates.todayUtcMillis(now))
    val hour = now.get(Calendar.HOUR_OF_DAY)
    val hours = weekly.hoursOn(today)
    return when {
        hours == null -> false to (weekly.closureOn(today)?.note?.takeIf { it.isNotBlank() }?.let { "Closed today · $it" } ?: "Closed today")
        hours.is24Hours -> true to "Open 24 hours"
        hour < hours.openHour -> false to "Closed · opens ${BookingHours.hourLabel(hours.openHour)}"
        hour >= hours.closeHour -> false to "Closed for today"
        else -> true to "Open now · until ${BookingHours.hourLabel(hours.closeHour)}"
    }
}
