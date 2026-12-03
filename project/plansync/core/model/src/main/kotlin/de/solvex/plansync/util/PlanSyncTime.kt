package de.solvex.plansync.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object PlanSyncTime {
    val appZone: ZoneId = ZoneId.systemDefault()
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun fromEpochSeconds(epochSeconds: Long): LocalDateTime {
        return LocalDateTime.ofInstant(Instant.ofEpochSecond(epochSeconds), appZone)
    }

    fun toEpochSeconds(dateTime: LocalDateTime): Long {
        return dateTime.atZone(appZone).toEpochSecond()
    }

    fun dayStartEpoch(date: LocalDate): Long {
        return toEpochSeconds(date.atStartOfDay())
    }

    fun formatTime(time: LocalTime): String {
        return time.format(timeFormatter)
    }

    fun parseTimeInput(value: String): LocalTime? {
        val normalized = when {
            value.matches(Regex("^\\d{1,2}:\\d{2}$")) -> value
            value.matches(Regex("^\\d{3,4}$")) -> value.padStart(4, '0').let { "${it.take(2)}:${it.drop(2)}" }
            else -> value
        }
        return runCatching { LocalTime.parse(normalized, DateTimeFormatter.ofPattern("H:mm")) }.getOrNull()
    }
}
