package com.etrisad.zenith.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeUtils {
    private val dateFormatTL = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    fun getDateFormat(): SimpleDateFormat = dateFormatTL.get()!!

    fun getDayStartTime(
        now: Long = System.currentTimeMillis(),
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, dayStartHour)
            set(Calendar.MINUTE, dayStartMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayDayStart = cal.timeInMillis
        return if (now >= todayDayStart) todayDayStart
        else {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            cal.timeInMillis
        }
    }

    fun getDayStartDateString(
        now: Long = System.currentTimeMillis(),
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): String {
        val dayStart = getDayStartTime(now, dayStartHour, dayStartMinute)
        return getDateFormat().format(Date(dayStart))
    }

    fun isBeforeDayStart(
        now: Long = System.currentTimeMillis(),
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Boolean {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, dayStartHour)
            set(Calendar.MINUTE, dayStartMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return now < cal.timeInMillis
    }

    fun getDayStartForDate(
        dateMillis: Long,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dateMillis
            set(Calendar.HOUR_OF_DAY, dayStartHour)
            set(Calendar.MINUTE, dayStartMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun getOffsetsFromDayStart(
        now: Long = System.currentTimeMillis(),
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long {
        val dayStart = getDayStartTime(now, dayStartHour, dayStartMinute)
        return (now - dayStart).coerceAtLeast(0L)
    }
    fun formatDateRange(
        startMillis: Long,
        endMillis: Long,
        locale: Locale = Locale.CHINA
    ): String {
        val startCal = Calendar.getInstance().apply { timeInMillis = startMillis }
        val endCal = Calendar.getInstance().apply { timeInMillis = endMillis }
        val endYear = endCal.get(Calendar.YEAR)
        val yearPrefix = if (endYear == Calendar.getInstance().get(Calendar.YEAR)) "" else "${endYear}年"
        val sameDay = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
                startCal.get(Calendar.DAY_OF_YEAR) == endCal.get(Calendar.DAY_OF_YEAR)
        if (sameDay) {
            return "${yearPrefix}${endCal.get(Calendar.MONTH) + 1}月${endCal.get(Calendar.DAY_OF_MONTH)}日"
        }
        val sameMonth = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
                startCal.get(Calendar.MONTH) == endCal.get(Calendar.MONTH)
        return if (sameMonth) {
            "${yearPrefix}${startCal.get(Calendar.MONTH) + 1}月${startCal.get(Calendar.DAY_OF_MONTH)}日 - ${endCal.get(Calendar.DAY_OF_MONTH)}日"
        } else {
            "${yearPrefix}${startCal.get(Calendar.MONTH) + 1}月${startCal.get(Calendar.DAY_OF_MONTH)}日 - ${endCal.get(Calendar.MONTH) + 1}月${endCal.get(Calendar.DAY_OF_MONTH)}日"
        }
    }

    /** 周几单字，形如「一」「日」，用于图表横轴。 */
    fun weekdayShort(dateMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
        return arrayOf("日", "一", "二", "三", "四", "五", "六")[cal.get(Calendar.DAY_OF_WEEK) - 1]
    }

    /** 形如「12月1日」。 */
    fun monthDay(dateMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
        return "${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日"
    }

    /** 形如「2026年12月」。 */
    fun yearMonth(dateMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
        return "${cal.get(Calendar.YEAR)}年${cal.get(Calendar.MONTH) + 1}月"
    }

    /** 形如「12月」。 */
    fun monthOnly(dateMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
        return "${cal.get(Calendar.MONTH) + 1}月"
    }

    fun isPastScheduleEnd(startMinutes: Int, endMinutes: Int, currentTotalMinutes: Int): Boolean = when {
        startMinutes == endMinutes -> false
        startMinutes < endMinutes -> currentTotalMinutes >= endMinutes
        else -> currentTotalMinutes >= endMinutes && currentTotalMinutes < startMinutes
    }
}
