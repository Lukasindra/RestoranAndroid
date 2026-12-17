package id.ac.restoran

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Semua batas tanggal bersifat inklusif, sesuai filter tanggal WIB pada API. */
enum class StatsPeriod(val label: String) {
    DAILY("Harian"), WEEKLY("Mingguan"), MONTHLY("Bulanan"), YEARLY("Tahunan"), CUSTOM("Rentang waktu")
}

data class DateRange(val start: LocalDate, val end: LocalDate) {
    init { require(!end.isBefore(start)) { "Tanggal akhir tidak boleh sebelum tanggal awal." } }
}

fun periodRange(period: StatsPeriod, anchor: LocalDate): DateRange = when (period) {
    StatsPeriod.DAILY, StatsPeriod.CUSTOM -> DateRange(anchor, anchor)
    StatsPeriod.WEEKLY -> DateRange(anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
        anchor.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)))
    StatsPeriod.MONTHLY -> DateRange(anchor.withDayOfMonth(1), anchor.withDayOfMonth(anchor.lengthOfMonth()))
    StatsPeriod.YEARLY -> DateRange(anchor.withDayOfYear(1), anchor.withDayOfYear(anchor.lengthOfYear()))
}
