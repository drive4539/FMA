package com.example.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class DateRangeFilter {
    TODAY, THIS_WEEK, THIS_MONTH, LAST_MONTH, THIS_YEAR, CUSTOM
}

enum class AppDateFormat(val pattern: String, val label: String) {
    DD_MM_YYYY("dd/MM/yyyy", "DD/MM/YYYY"),
    MM_DD_YYYY("MM/dd/yyyy", "MM/DD/YYYY"),
    YYYY_MM_DD("yyyy-MM-dd", "YYYY-MM-DD")
}

object DateTimeUtils {
    val DHAKA_TZ: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    fun formatDate(
        epochMillis: Long,
        dateFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
        timeZoneId: String = "Asia/Dhaka"
    ): String {
        val sdf = SimpleDateFormat(dateFormat.pattern, Locale.ENGLISH)
        sdf.timeZone = TimeZone.getTimeZone(timeZoneId)
        return sdf.format(Date(epochMillis))
    }

    fun formatTime(
        epochMillis: Long,
        use12Hour: Boolean = true,
        timeZoneId: String = "Asia/Dhaka"
    ): String {
        val pattern = if (use12Hour) "hh:mm a" else "HH:mm"
        val sdf = SimpleDateFormat(pattern, Locale.ENGLISH)
        sdf.timeZone = TimeZone.getTimeZone(timeZoneId)
        return sdf.format(Date(epochMillis))
    }

    fun formatDateTime(
        epochMillis: Long,
        dateFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
        use12Hour: Boolean = true,
        timeZoneId: String = "Asia/Dhaka"
    ): String = "${formatDate(epochMillis, dateFormat, timeZoneId)} • ${formatTime(epochMillis, use12Hour, timeZoneId)}"

    fun formatMonthYear(epochMillis: Long, timeZoneId: String = "Asia/Dhaka"): String {
        val sdf = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)
        sdf.timeZone = TimeZone.getTimeZone(timeZoneId)
        return sdf.format(Date(epochMillis))
    }

    fun formatDayMonth(epochMillis: Long, timeZoneId: String = "Asia/Dhaka"): String {
        val sdf = SimpleDateFormat("dd MMM", Locale.ENGLISH)
        sdf.timeZone = TimeZone.getTimeZone(timeZoneId)
        return sdf.format(Date(epochMillis))
    }

    fun resolveRange(
        filter: DateRangeFilter,
        customStart: Long? = null,
        customEnd: Long? = null,
        nowMillis: Long = System.currentTimeMillis(),
        timeZoneId: String = "Asia/Dhaka"
    ): Pair<Long, Long> {
        val tz = TimeZone.getTimeZone(timeZoneId)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        return when (filter) {
            DateRangeFilter.TODAY -> {
                val start = startOfDay(cal.clone() as Calendar)
                val end = endOfDay(cal.clone() as Calendar)
                start to end
            }
            DateRangeFilter.THIS_WEEK -> {
                val c = cal.clone() as Calendar
                c.firstDayOfWeek = Calendar.SATURDAY
                c.set(Calendar.DAY_OF_WEEK, c.firstDayOfWeek)
                val start = startOfDay(c)
                val e = (c.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 6) }
                start to endOfDay(e)
            }
            DateRangeFilter.THIS_MONTH -> {
                val c = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                val start = startOfDay(c)
                val e = (c.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                start to endOfDay(e)
            }
            DateRangeFilter.LAST_MONTH -> {
                val c = (cal.clone() as Calendar).apply {
                    add(Calendar.MONTH, -1)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val start = startOfDay(c)
                val e = (c.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                start to endOfDay(e)
            }
            DateRangeFilter.THIS_YEAR -> {
                val c = (cal.clone() as Calendar).apply {
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val start = startOfDay(c)
                val e = (c.clone() as Calendar).apply {
                    set(Calendar.MONTH, Calendar.DECEMBER)
                    set(Calendar.DAY_OF_MONTH, 31)
                }
                start to endOfDay(e)
            }
            DateRangeFilter.CUSTOM -> {
                val start = customStart ?: startOfDay((cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) })
                val end = customEnd ?: endOfDay(cal.clone() as Calendar)
                minOf(start, end) to maxOf(start, end)
            }
        }
    }

    fun addMonths(epochMillis: Long, months: Int, timeZoneId: String = "Asia/Dhaka"): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply {
            timeInMillis = epochMillis
            add(Calendar.MONTH, months)
        }
        return cal.timeInMillis
    }

    fun addDays(epochMillis: Long, days: Int, timeZoneId: String = "Asia/Dhaka"): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply {
            timeInMillis = epochMillis
            add(Calendar.DAY_OF_YEAR, days)
        }
        return cal.timeInMillis
    }

    fun daysInMonth(epochMillis: Long, timeZoneId: String = "Asia/Dhaka"): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply {
            timeInMillis = epochMillis
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun dayOfMonth(epochMillis: Long, timeZoneId: String = "Asia/Dhaka"): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply {
            timeInMillis = epochMillis
        }
        return cal.get(Calendar.DAY_OF_MONTH)
    }

    fun parseIsoDateOrFallback(dateStr: String?, fallbackMillis: Long = System.currentTimeMillis()): Long {
        if (dateStr.isNullOrBlank()) return fallbackMillis
        val patterns = listOf("yyyy-MM-dd", "dd/MM/yyyy", "dd-MM-yyyy", "MM/dd/yyyy")
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.ENGLISH).apply {
                    timeZone = DHAKA_TZ
                    isLenient = false
                }
                val parsed = sdf.parse(dateStr.trim())
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return fallbackMillis
    }

    fun startOfDayMillis(epochMillis: Long, timeZoneId: String = "Asia/Dhaka"): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply {
            timeInMillis = epochMillis
        }
        return startOfDay(cal)
    }

    fun formatDayGroupHeader(
        dayStartMillis: Long,
        todayLabel: String,
        yesterdayLabel: String,
        timeZoneId: String = "Asia/Dhaka"
    ): String {
        val tz = TimeZone.getTimeZone(timeZoneId)
        val todayStart = startOfDay(Calendar.getInstance(tz))
        val yesterdayCal = Calendar.getInstance(tz).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayStart = startOfDay(yesterdayCal)
        val formattedDate = SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH).apply {
            timeZone = tz
        }.format(Date(dayStartMillis))
        return when (dayStartMillis) {
            todayStart -> "$todayLabel • $formattedDate"
            yesterdayStart -> "$yesterdayLabel • $formattedDate"
            else -> formattedDate
        }
    }

    fun formatHeaderDate(epochMillis: Long = System.currentTimeMillis(), timeZoneId: String = "Asia/Dhaka"): String {
        val sdf = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.ENGLISH)
        sdf.timeZone = TimeZone.getTimeZone(timeZoneId)
        return sdf.format(Date(epochMillis))
    }

    fun currentHourOfDay(timeZoneId: String = "Asia/Dhaka"): Int {
        return Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).get(Calendar.HOUR_OF_DAY)
    }

    private fun startOfDay(cal: Calendar): Long {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun endOfDay(cal: Calendar): Long {
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }
}
