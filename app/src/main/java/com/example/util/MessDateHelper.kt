package com.example.util

import com.example.data.model.BazarDuty
import com.example.data.model.CycleAdjustment
import com.example.data.model.Deposit
import com.example.data.model.MarketExpense
import com.example.data.model.MealDayPlan
import com.example.data.model.MealEntry
import com.example.data.model.MealOffRequest
import com.example.data.model.Mess
import com.example.data.model.MessMember
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.Buffer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class MessDayItem(
    val isoDate: String,
    val dayOfWeekShort: String,
    val dayOfMonth: String,
    val isToday: Boolean,
    val monthShort: String = ""
)

data class MessBillingCycle(
    val startDate: String,
    val endDate: String,
    val label: String,
    val isCurrent: Boolean = false
)

/**
 * Computes Mess operational dates using a 5:00 AM daily rollover boundary:
 * times from 00:00 to 04:59 belong to the previous calendar day, and the new
 * Mess date starts cleanly at 05:00 AM each morning.
 */
object MessDateHelper {
    const val ROLLOVER_HOUR = 5

    fun currentMessCalendar(nowMillis: Long = System.currentTimeMillis()): Calendar {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.HOUR_OF_DAY, -ROLLOVER_HOUR)
        }
    }

    fun currentMessDateIso(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = currentMessCalendar(nowMillis)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun millisUntilNextFiveAm(nowMillis: Long = System.currentTimeMillis()): Long {
        val next = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            if (get(Calendar.HOUR_OF_DAY) >= ROLLOVER_HOUR) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            set(Calendar.HOUR_OF_DAY, ROLLOVER_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
        }
        return (next.timeInMillis - nowMillis).coerceAtLeast(1_000L)
    }

    fun normalizeDigits(raw: String): String {
        if (raw.isEmpty()) return raw
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '\u09E6'..'\u09EF' -> sb.append(('0'.code + (ch.code - '\u09E6'.code)).toChar())
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseLocalizedDouble(raw: String): Double? {
        val cleaned = normalizeDigits(raw)
            .replace("৳", "")
            .replace("BDT", "", ignoreCase = true)
            .replace(",", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        return if (parsed.isFinite()) parsed else null
    }

    fun parseLocalizedInt(raw: String): Int? {
        val cleaned = normalizeDigits(raw)
            .replace(",", "")
            .replace(" ", "")
            .trim()
        return cleaned.toIntOrNull()
    }

    fun normalizeIsoDate(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = normalizeDigits(raw).trim().replace('/', '-')
        if (Regex("""^\d{4}-\d{2}-\d{2}$""").matches(trimmed)) {
            return if (parseIsoCalendar(trimmed) != null) trimmed else null
        }
        val patterns = listOf("yyyy-M-d", "dd-MM-yyyy", "d-M-yyyy", "yyyy-MM-dd")
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val parsed = fmt.parse(trimmed)
                if (parsed != null) {
                    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(parsed)
                }
            } catch (_: Exception) {
                // Try next format
            }
        }
        return null
    }

    fun isValidIsoDate(isoDate: String?): Boolean {
        if (isoDate.isNullOrBlank()) return false
        val trimmed = normalizeDigits(isoDate).trim()
        if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(trimmed)) return false
        return parseIsoCalendar(trimmed) != null
    }

    fun parseIsoCalendar(isoDate: String): Calendar? {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
            }
            val parsed = fmt.parse(normalizeDigits(isoDate).trim()) ?: return null
            Calendar.getInstance().apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun formatIso(cal: Calendar): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun dateOffsetIso(offsetDays: Int, nowMillis: Long = System.currentTimeMillis()): String {
        val cal = currentMessCalendar(nowMillis).apply {
            add(Calendar.DAY_OF_YEAR, offsetDays)
        }
        return formatIso(cal)
    }

    fun defaultMonthRange(nowMillis: Long = System.currentTimeMillis()): Pair<String, String> {
        val messToday = currentMessCalendar(nowMillis)
        val startCal = (messToday.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val endCal = (messToday.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        }
        return formatIso(startCal) to formatIso(endCal)
    }

    fun activeCycleRange(
        mess: Mess?,
        nowMillis: Long = System.currentTimeMillis(),
        isBengali: Boolean = false
    ): MessBillingCycle {
        val customStart = mess?.cycleStartDate?.trim().orEmpty()
        val customEnd = mess?.cycleEndDate?.trim().orEmpty()
        val (startDate, endDate) = if (
            isValidIsoDate(customStart) &&
            isValidIsoDate(customEnd) &&
            customEnd >= customStart
        ) {
            customStart to customEnd
        } else {
            defaultMonthRange(nowMillis)
        }
        return MessBillingCycle(
            startDate = startDate,
            endDate = endDate,
            label = formatCycleLabel(startDate, endDate, isBengali),
            isCurrent = true
        )
    }

    fun isFullCalendarMonth(startDate: String, endDate: String): Boolean {
        val sCal = parseIsoCalendar(startDate) ?: return false
        val eCal = parseIsoCalendar(endDate) ?: return false
        return sCal.get(Calendar.YEAR) == eCal.get(Calendar.YEAR) &&
            sCal.get(Calendar.MONTH) == eCal.get(Calendar.MONTH) &&
            sCal.get(Calendar.DAY_OF_MONTH) == 1 &&
            eCal.get(Calendar.DAY_OF_MONTH) == eCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun formatCycleLabel(
        startDate: String,
        endDate: String,
        isBengali: Boolean = false
    ): String {
        val sCal = parseIsoCalendar(startDate)
        val eCal = parseIsoCalendar(endDate)
        if (sCal == null || eCal == null) return "$startDate – $endDate"
        val locale = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
        if (isFullCalendarMonth(startDate, endDate)) {
            return SimpleDateFormat("MMMM yyyy", locale).format(sCal.time)
        }
        val sameYear = sCal.get(Calendar.YEAR) == eCal.get(Calendar.YEAR)
        val startFmt = SimpleDateFormat(if (sameYear) "dd MMM" else "dd MMM yyyy", locale)
        val endFmt = SimpleDateFormat("dd MMM yyyy", locale)
        return "${startFmt.format(sCal.time)} – ${endFmt.format(eCal.time)}"
    }

    fun formatShortDate(isoDate: String, isBengali: Boolean = false): String {
        val cal = parseIsoCalendar(isoDate) ?: return isoDate
        val locale = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
        return SimpleDateFormat("dd MMM yyyy", locale).format(cal.time)
    }

    fun daysInRangeCount(startDate: String, endDate: String): Int {
        val sCal = parseIsoCalendar(startDate) ?: return 0
        val eCal = parseIsoCalendar(endDate) ?: return 0
        if (eCal.timeInMillis < sCal.timeInMillis) return 0
        val diffDays = ((eCal.timeInMillis - sCal.timeInMillis) / 86_400_000L).toInt()
        return (diffDays + 1).coerceAtLeast(1)
    }

    fun isDateInCycle(isoDate: String?, cycle: MessBillingCycle): Boolean {
        if (isoDate.isNullOrBlank()) return false
        val day = isoDate.trim().take(10)
        return day >= cycle.startDate && day <= cycle.endDate
    }

    fun availableLedgerCycles(
        mess: Mess?,
        meals: List<MealEntry>,
        expenses: List<MarketExpense>,
        deposits: List<Deposit>,
        nowMillis: Long = System.currentTimeMillis(),
        isBengali: Boolean = false
    ): List<MessBillingCycle> {
        val current = activeCycleRange(mess, nowMillis, isBengali)
        val curStartCal = parseIsoCalendar(current.startDate) ?: return listOf(current)
        val curEndCal = parseIsoCalendar(current.endDate) ?: return listOf(current)
        val fullMonth = isFullCalendarMonth(current.startDate, current.endDate)

        val earliestDataDate = buildList {
            meals.forEach { if (isValidIsoDate(it.date)) add(it.date.trim()) }
            expenses.forEach { if (isValidIsoDate(it.date)) add(it.date.trim()) }
            deposits.forEach { if (isValidIsoDate(it.date)) add(it.date.trim()) }
        }.minOrNull()

        val result = mutableListOf(current)
        var nextCycleStartCal = curStartCal
        val targetMinHistory = 6
        val maxCycles = 24

        for (step in 1 until maxCycles) {
            val prevStart = (curStartCal.clone() as Calendar).apply {
                add(Calendar.MONTH, -step)
                if (fullMonth) {
                    set(Calendar.DAY_OF_MONTH, 1)
                }
            }
            val prevEnd = if (fullMonth) {
                (prevStart.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
            } else {
                val shiftedEnd = (curEndCal.clone() as Calendar).apply {
                    add(Calendar.MONTH, -step)
                }
                val dayBeforeNext = (nextCycleStartCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -1)
                }
                if (shiftedEnd.timeInMillis > dayBeforeNext.timeInMillis) dayBeforeNext else shiftedEnd
            }

            if (prevEnd.timeInMillis < prevStart.timeInMillis) break

            val pStartIso = formatIso(prevStart)
            val pEndIso = formatIso(prevEnd)
            result.add(
                MessBillingCycle(
                    startDate = pStartIso,
                    endDate = pEndIso,
                    label = formatCycleLabel(pStartIso, pEndIso, isBengali),
                    isCurrent = false
                )
            )
            nextCycleStartCal = prevStart

            val coveredEarliest = earliestDataDate == null || pStartIso <= earliestDataDate
            if (result.size >= targetMinHistory && coveredEarliest) {
                break
            }
        }
        return result
    }

    fun lastSevenMessDays(
        nowMillis: Long = System.currentTimeMillis(),
        isBengali: Boolean = false
    ): List<MessDayItem> {
        val messToday = currentMessCalendar(nowMillis)
        val locale = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dowFmt = SimpleDateFormat("EEE", locale)
        val domFmt = SimpleDateFormat("d", Locale.US)
        val monFmt = SimpleDateFormat("MMM", locale)

        return (-6..0).map { offset ->
            val cal = (messToday.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val date = cal.time
            MessDayItem(
                isoDate = isoFmt.format(date),
                dayOfWeekShort = dowFmt.format(date),
                dayOfMonth = domFmt.format(date),
                isToday = offset == 0,
                monthShort = monFmt.format(date)
            )
        }
    }

    fun monthDatesUpToToday(
        nowMillis: Long = System.currentTimeMillis(),
        isBengali: Boolean = false
    ): List<MessDayItem> {
        val messToday = currentMessCalendar(nowMillis)
        val maxDay = messToday.get(Calendar.DAY_OF_MONTH)
        val locale = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dowFmt = SimpleDateFormat("EEE", locale)
        val domFmt = SimpleDateFormat("dd", Locale.US)
        val monFmt = SimpleDateFormat("MMM", locale)

        return (1..maxDay).map { day ->
            val cal = (messToday.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, day)
            }
            val date = cal.time
            MessDayItem(
                isoDate = isoFmt.format(date),
                dayOfWeekShort = dowFmt.format(date),
                dayOfMonth = domFmt.format(date),
                isToday = day == maxDay,
                monthShort = monFmt.format(date)
            )
        }
    }

    fun cycleDatesUpToToday(
        cycle: MessBillingCycle,
        nowMillis: Long = System.currentTimeMillis(),
        isBengali: Boolean = false
    ): List<MessDayItem> {
        val todayIso = currentMessDateIso(nowMillis)
        val startCal = parseIsoCalendar(cycle.startDate)
            ?: return monthDatesUpToToday(nowMillis, isBengali)
        val effectiveEndIso = if (cycle.endDate < todayIso) cycle.endDate else todayIso
        if (effectiveEndIso < cycle.startDate) return emptyList()
        val endCal = parseIsoCalendar(effectiveEndIso)
            ?: return monthDatesUpToToday(nowMillis, isBengali)

        val locale = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
        val dowFmt = SimpleDateFormat("EEE", locale)
        val domFmt = SimpleDateFormat("dd", Locale.US)
        val monFmt = SimpleDateFormat("MMM", locale)

        val items = mutableListOf<MessDayItem>()
        val cursor = startCal.clone() as Calendar
        var guard = 0
        while (cursor.timeInMillis <= endCal.timeInMillis && guard < 62) {
            val iso = formatIso(cursor)
            items.add(
                MessDayItem(
                    isoDate = iso,
                    dayOfWeekShort = dowFmt.format(cursor.time),
                    dayOfMonth = domFmt.format(cursor.time),
                    isToday = iso == todayIso,
                    monthShort = monFmt.format(cursor.time)
                )
            )
            cursor.add(Calendar.DAY_OF_YEAR, 1)
            guard++
        }
        return items
    }

    fun formatMonthYear(
        nowMillis: Long = System.currentTimeMillis(),
        isBengali: Boolean = false
    ): String {
        val messToday = currentMessCalendar(nowMillis)
        val locale = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
        return SimpleDateFormat("MMMM yyyy", locale).format(messToday.time)
    }

    fun formatReadableDate(isoDate: String, isBengali: Boolean = false): String {
        return try {
            val parsed: Date? = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)
            val locale = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
            if (parsed != null) SimpleDateFormat("EEE, dd MMM yyyy", locale).format(parsed) else isoDate
        } catch (_: Exception) {
            isoDate
        }
    }

    /**
     * Resolves every member who belongs in [cycle], including members who have since left
     * or been suspended if they had meals/deposits during that cycle or were active during
     * its date range, plus synthesized records when only meal/deposit entries remain.
     */
    fun resolveMembersForCycle(
        members: List<MessMember>,
        cycle: MessBillingCycle,
        cycleMeals: List<MealEntry>,
        cycleDeposits: List<Deposit>,
        includeActiveMembersWhenEmpty: Boolean = true,
        cycleAdjustments: List<CycleAdjustment> = emptyList()
    ): List<MessMember> {
        val mealActivityUids = cycleMeals
            .filter { it.totalMeals > 0.0 && it.memberUid.isNotBlank() }
            .map { it.memberUid }
            .toSet()
        val depositActivityUids = cycleDeposits
            .filter { !it.deleted && it.memberUid.isNotBlank() }
            .map { it.memberUid }
            .toSet()
        val adjustmentUids = cycleAdjustments
            .filter { it.cycleStartDate == cycle.startDate && it.amount != 0.0 && it.memberUid.isNotBlank() }
            .map { it.memberUid }
            .toSet()
        val activityUids = mealActivityUids + depositActivityUids + adjustmentUids

        val cycleStartMillis = parseIsoCalendar(cycle.startDate)?.apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }?.timeInMillis ?: 0L

        val cycleEndMillis = parseIsoCalendar(cycle.endDate)?.apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }?.timeInMillis ?: Long.MAX_VALUE

        val memberByUid = linkedMapOf<String, MessMember>()
        members.forEach { m ->
            if (m.uid.isNotBlank() && !memberByUid.containsKey(m.uid)) {
                memberByUid[m.uid] = m
            }
        }

        val resolved = mutableListOf<MessMember>()
        val seenUids = hashSetOf<String>()

        memberByUid.values.forEach { m ->
            val hasActivity = m.uid in activityUids
            val wasMemberInPastCycle = !cycle.isCurrent && (
                (m.status == "ACTIVE" && includeActiveMembersWhenEmpty && m.joiningDate <= cycleEndMillis) ||
                    ((m.status == "LEFT" || m.status == "SUSPENDED") &&
                        m.leftAt != null &&
                        m.joiningDate <= cycleEndMillis &&
                        m.leftAt >= cycleStartMillis)
                )
            val include = hasActivity ||
                (cycle.isCurrent && m.status == "ACTIVE") ||
                wasMemberInPastCycle

            if (include && seenUids.add(m.uid)) {
                resolved.add(m)
            }
        }

        activityUids.forEach { uid ->
            if (seenUids.add(uid)) {
                val fallbackName = cycleMeals.lastOrNull { it.memberUid == uid && it.memberName.isNotBlank() }?.memberName
                    ?: cycleDeposits.lastOrNull { it.memberUid == uid && it.memberName.isNotBlank() }?.memberName
                    ?: cycleAdjustments.lastOrNull { it.memberUid == uid && it.memberName.isNotBlank() }?.memberName
                    ?: "Former Member"
                val fallbackMessId = cycleMeals.firstOrNull { it.memberUid == uid && it.messId.isNotBlank() }?.messId
                    ?: cycleDeposits.firstOrNull { it.memberUid == uid && it.messId.isNotBlank() }?.messId
                    ?: cycleAdjustments.firstOrNull { it.memberUid == uid && it.messId.isNotBlank() }?.messId
                    ?: ""
                resolved.add(
                    MessMember(
                        uid = uid,
                        messId = fallbackMessId,
                        name = fallbackName,
                        role = "MEMBER",
                        status = "LEFT",
                        joiningDate = 0L
                    )
                )
            }
        }

        return resolved.sortedWith(
            compareBy<MessMember> { if (it.status == "ACTIVE") 0 else 1 }
        )
    }

    /**
     * Resolves members visible on a specific daily meal date: all currently ACTIVE members
     * plus any former/left/suspended members who recorded meals (> 0) on that date or were
     * still members on [dateIso].
     */
    fun resolveMembersForDate(
        members: List<MessMember>,
        dateMeals: List<MealEntry>,
        dateIso: String? = null
    ): List<MessMember> {
        val mealUidsWithMeals = dateMeals
            .filter { it.totalMeals > 0.0 && it.memberUid.isNotBlank() }
            .map { it.memberUid }
            .toSet()

        val dayStartMillis = dateIso?.let { parseIsoCalendar(it) }?.apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }?.timeInMillis

        val dayEndMillis = dateIso?.let { parseIsoCalendar(it) }?.apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }?.timeInMillis

        val resolved = mutableListOf<MessMember>()
        val seenUids = hashSetOf<String>()

        members.forEach { m ->
            val wasMemberOnDay = dayStartMillis != null && dayEndMillis != null &&
                (m.status == "LEFT" || m.status == "SUSPENDED") &&
                m.leftAt != null &&
                m.joiningDate <= dayEndMillis &&
                m.leftAt >= dayStartMillis
            if (m.uid.isNotBlank() && (m.status == "ACTIVE" || m.uid in mealUidsWithMeals || wasMemberOnDay)) {
                if (seenUids.add(m.uid)) {
                    resolved.add(m)
                }
            }
        }

        mealUidsWithMeals.forEach { uid ->
            if (seenUids.add(uid)) {
                val entry = dateMeals.lastOrNull { it.memberUid == uid }
                resolved.add(
                    MessMember(
                        uid = uid,
                        messId = entry?.messId.orEmpty(),
                        name = entry?.memberName?.takeIf { it.isNotBlank() } ?: "Former Member",
                        role = "MEMBER",
                        status = "LEFT",
                        joiningDate = 0L
                    )
                )
            }
        }

        return resolved.sortedWith(
            compareBy<MessMember> { if (it.status == "ACTIVE") 0 else 1 }
        )
    }

    fun enumerateDatesInRange(
        startDate: String,
        endDate: String,
        maxDays: Int = 31
    ): List<String> {
        val startCal = parseIsoCalendar(startDate) ?: return emptyList()
        val endCal = parseIsoCalendar(endDate) ?: return emptyList()
        if (endCal.timeInMillis < startCal.timeInMillis) return emptyList()
        val dates = mutableListOf<String>()
        val cursor = startCal.clone() as Calendar
        var guard = 0
        while (cursor.timeInMillis <= endCal.timeInMillis && guard < maxDays) {
            dates.add(formatIso(cursor))
            cursor.add(Calendar.DAY_OF_YEAR, 1)
            guard++
        }
        return dates
    }

    fun isAdminOrMealManager(role: String?, uid: String?, mess: Mess?): Boolean {
        if (uid.isNullOrBlank()) return false
        if (mess != null && (mess.ownerUid == uid || uid in mess.adminUids)) return true
        return role?.uppercase() in setOf("ADMIN", "MEAL_MANAGER")
    }

    fun serializeDayPlans(plans: List<MealDayPlan>): String {
        val buffer = Buffer()
        JsonWriter.of(buffer).use { writer ->
            writer.beginArray()
            plans.sortedBy { it.date }.forEach { plan ->
                if (isValidIsoDate(plan.date) && plan.slots.isNotEmpty()) {
                    writer.beginObject()
                    writer.name("date").value(plan.date)
                    writer.name("slots")
                    writer.beginObject()
                    plan.slots.forEach { (k, v) ->
                        writer.name(k.uppercase(Locale.US)).value(v.coerceIn(0, 50).toLong())
                    }
                    writer.endObject()
                    writer.endObject()
                }
            }
            writer.endArray()
        }
        return buffer.readUtf8()
    }

    fun parseDayPlans(
        req: MealOffRequest,
        fallbackSlots: List<String> = listOf("BREAKFAST", "LUNCH", "DINNER", "CUSTOM")
    ): List<MealDayPlan> {
        val rawJson = req.dayPlansJson?.trim()
        if (!rawJson.isNullOrBlank()) {
            try {
                val parsed = mutableListOf<MealDayPlan>()
                JsonReader.of(Buffer().writeUtf8(rawJson)).use { reader ->
                    reader.isLenient = true
                    if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                                reader.skipValue()
                                continue
                            }
                            var date = ""
                            val map = linkedMapOf<String, Int>()
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "date" -> {
                                        date = if (reader.peek() == JsonReader.Token.STRING) {
                                            reader.nextString().trim()
                                        } else {
                                            reader.skipValue()
                                            ""
                                        }
                                    }
                                    "slots" -> {
                                        if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                                            reader.beginObject()
                                            while (reader.hasNext()) {
                                                val key = reader.nextName().uppercase(Locale.US)
                                                val qty = if (reader.peek() == JsonReader.Token.NUMBER) {
                                                    reader.nextDouble().toInt().coerceIn(0, 50)
                                                } else {
                                                    reader.skipValue()
                                                    0
                                                }
                                                map[key] = qty
                                            }
                                            reader.endObject()
                                        } else {
                                            reader.skipValue()
                                        }
                                    }
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                            if (isValidIsoDate(date) && map.isNotEmpty()) {
                                parsed.add(MealDayPlan(date = date, slots = map))
                            }
                        }
                        reader.endArray()
                    }
                }
                if (parsed.isNotEmpty()) return parsed.sortedBy { it.date }
            } catch (_: Exception) {
                // Fall through to range-based fallback
            }
        }

        val dates = enumerateDatesInRange(req.startDate, req.endDate, maxDays = 31)
        val targetSlots = if (req.allSlots) {
            fallbackSlots.map { it.uppercase(Locale.US) }.distinct()
        } else {
            req.slots.map { it.uppercase(Locale.US) }.distinct()
        }
        val slotMap = targetSlots.associateWith { 0 }
        return dates.map { d -> MealDayPlan(date = d, slots = slotMap) }
    }

    fun isSlotApprovedOff(
        requests: List<MealOffRequest>,
        memberUid: String,
        dateIso: String,
        slotKey: String
    ): Boolean {
        if (memberUid.isBlank() || dateIso.isBlank()) return false
        val normalizedSlot = slotKey.uppercase()
        return requests.any { req ->
            if (req.memberUid != memberUid || req.status != "APPROVED") return@any false
            if (!req.dayPlansJson.isNullOrBlank()) {
                val plan = parseDayPlans(req).firstOrNull { it.date == dateIso }
                plan?.slots?.get(normalizedSlot) == 0
            } else {
                req.startDate.isNotBlank() &&
                    req.endDate.isNotBlank() &&
                    req.startDate <= dateIso &&
                    dateIso <= req.endDate &&
                    (req.allSlots || req.slots.any { it.equals(normalizedSlot, ignoreCase = true) })
            }
        }
    }

    fun findMissingMealMembers(
        members: List<MessMember>,
        meals: List<MealEntry>,
        mealOffRequests: List<MealOffRequest>,
        enabledSlots: List<String>,
        messDateIso: String
    ): List<MessMember> {
        val activeMembers = members.filter { it.status == "ACTIVE" && it.uid.isNotBlank() }
        val normalizedSlots = enabledSlots.ifEmpty { listOf("BREAKFAST", "LUNCH", "DINNER") }
            .map { it.uppercase() }
        return activeMembers.filter { member ->
            val hasMealEntry = meals.any { it.date == messDateIso && it.memberUid == member.uid }
            val coveredByApprovedOff = normalizedSlots.all { slotKey ->
                isSlotApprovedOff(mealOffRequests, member.uid, messDateIso, slotKey)
            }
            !hasMealEntry && !coveredByApprovedOff
        }
    }

    /**
     * Returns 22 (10:00 PM), 23 (11:00 PM), or 0 (12:00 AM .. 04:59 AM on the same operational mess day),
     * or null before 10:00 PM.
     */
    fun mealReminderSlotHour(nowMillis: Long = System.currentTimeMillis()): Int? {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when (cal.get(Calendar.HOUR_OF_DAY)) {
            22 -> 22
            23 -> 23
            in 0 until ROLLOVER_HOUR -> 0
            else -> null
        }
    }

    /**
     * Returns upcoming (slotHour -> triggerTimeMillis) targets for the given operational [messDateIso]:
     *  - 22 -> messDateIso 22:00
     *  - 23 -> messDateIso 23:00
     *  -  0 -> (messDateIso + 1 day) 00:00
     */
    fun reminderScheduleTargetsMillis(
        messDateIso: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Pair<Int, Long>> {
        val baseCal = parseIsoCalendar(messDateIso) ?: return emptyList()
        fun buildTarget(addDays: Int, hourOfDay: Int): Long {
            return (baseCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, addDays)
                set(Calendar.HOUR_OF_DAY, hourOfDay)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        return listOf(
            22 to buildTarget(0, 22),
            23 to buildTarget(0, 23),
            0 to buildTarget(1, 0)
        ).filter { (_, triggerAt) -> triggerAt > nowMillis }
    }

    fun cutoffHourForSlot(mess: Mess?, slotKey: String): Int {
        return when (slotKey.uppercase(Locale.US)) {
            "BREAKFAST" -> (mess?.breakfastCutoffHour ?: 7).coerceIn(0, 23)
            "LUNCH" -> (mess?.lunchCutoffHour ?: 11).coerceIn(0, 23)
            "DINNER" -> (mess?.dinnerCutoffHour ?: 17).coerceIn(0, 23)
            "CUSTOM" -> (mess?.customCutoffHour ?: 15).coerceIn(0, 23)
            else -> 23
        }
    }

    fun formatCutoffHourLabel(hour24: Int, isBengali: Boolean = false): String {
        val h = hour24.coerceIn(0, 23)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, 0)
        }
        val locale = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
        return SimpleDateFormat("h a", locale).format(cal.time)
    }

    fun isSlotPastCutoff(
        mess: Mess?,
        slotKey: String,
        dateIso: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (mess?.mealCutoffEnabled != true) return false
        val todayIso = currentMessDateIso(nowMillis)
        if (dateIso < todayIso) return true
        if (dateIso > todayIso) return false
        val calHour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        val effectiveHour = if (calHour < ROLLOVER_HOUR) calHour + 24 else calHour
        return effectiveHour >= cutoffHourForSlot(mess, slotKey)
    }

    fun nextCycleDates(current: MessBillingCycle): Pair<String, String> {
        val sCal = parseIsoCalendar(current.startDate)
        val eCal = parseIsoCalendar(current.endDate)
        if (sCal != null && eCal != null) {
            if (isFullCalendarMonth(current.startDate, current.endDate)) {
                val nextStart = (sCal.clone() as Calendar).apply {
                    add(Calendar.MONTH, 1)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val nextEnd = (nextStart.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                return formatIso(nextStart) to formatIso(nextEnd)
            }
            val nextStart = (eCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            val spanDays = daysInRangeCount(current.startDate, current.endDate).coerceAtLeast(1)
            val nextEnd = (nextStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, spanDays - 1)
            }
            return formatIso(nextStart) to formatIso(nextEnd)
        }
        return defaultMonthRange()
    }

    fun bazarRotationPlan(
        members: List<MessMember>,
        startDate: String,
        days: Int = 7,
        existingRoster: List<BazarDuty> = emptyList()
    ): List<Pair<String, MessMember>> {
        val activeMembers = members
            .filter { it.status == "ACTIVE" && it.uid.isNotBlank() }
            .sortedWith(compareBy<MessMember> { it.joiningDate }.thenBy { it.name.lowercase(Locale.US) })
        if (activeMembers.isEmpty()) return emptyList()
        val baseCal = parseIsoCalendar(startDate) ?: return emptyList()

        val lastBeforeStart = existingRoster
            .filter { it.date < startDate && it.memberUid.isNotBlank() }
            .maxByOrNull { it.date }
        val startIdx = if (lastBeforeStart != null) {
            val foundIdx = activeMembers.indexOfFirst { it.uid == lastBeforeStart.memberUid }
            if (foundIdx >= 0) (foundIdx + 1) % activeMembers.size else 0
        } else {
            0
        }

        val count = days.coerceIn(1, 31)
        return (0 until count).map { offset ->
            val dayCal = (baseCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            val iso = formatIso(dayCal)
            val member = activeMembers[(startIdx + offset) % activeMembers.size]
            iso to member
        }
    }

    fun formatCookHeadcountShareText(
        messName: String,
        dateIso: String,
        enabledSlots: List<String>,
        customMealName: String,
        slotCounts: Map<String, Double>,
        totalMeals: Double,
        isBengali: Boolean
    ): String {
        val sb = StringBuilder()
        val header = if (isBengali) "দৈনিক মিল হিসাব" else "Daily Meal Count"
        sb.append(messName.ifBlank { "SB-MessMate" }).append(" • ").append(header).append('\n')
        sb.append(formatShortDate(dateIso, isBengali)).append(" (").append(dateIso).append(")").append('\n')
        enabledSlots.forEach { slot ->
            val label = when (slot.uppercase(Locale.US)) {
                "BREAKFAST" -> if (isBengali) "সকাল" else "Breakfast"
                "LUNCH" -> if (isBengali) "দুপুর" else "Lunch"
                "DINNER" -> if (isBengali) "রাত" else "Dinner"
                else -> customMealName.ifBlank { if (isBengali) "অতিরিক্ত" else "Extra" }
            }
            val qty = slotCounts[slot.uppercase(Locale.US)] ?: 0.0
            val formatted = if (qty % 1.0 == 0.0) qty.toInt().toString() else "%.1f".format(Locale.US, qty)
            sb.append("• ").append(label).append(": ").append(formatted).append('\n')
        }
        val totalStr = if (totalMeals % 1.0 == 0.0) totalMeals.toInt().toString() else "%.1f".format(Locale.US, totalMeals)
        sb.append(if (isBengali) "মোট মিল: $totalStr" else "Total Meals: $totalStr")
        return sb.toString().trim()
    }

    fun formatMessSummaryShareText(
        messName: String,
        periodLabel: String,
        totalMeals: Double,
        totalExpenses: Double,
        mealRate: Double,
        totalDeposits: Double,
        openingFund: Double,
        fundBalance: Double,
        memberLines: List<String>,
        isBengali: Boolean
    ): String {
        val sb = StringBuilder()
        sb.append(messName.ifBlank { "SB-MessMate" })
        if (periodLabel.isNotBlank()) sb.append(" • ").append(periodLabel)
        sb.append('\n')
        val mStr = if (totalMeals % 1.0 == 0.0) totalMeals.toInt().toString() else "%.1f".format(Locale.US, totalMeals)
        if (isBengali) {
            sb.append("মোট মিল: $mStr\n")
            sb.append("মোট খরচ: ৳${"%.2f".format(Locale.US, totalExpenses)}\n")
            sb.append("মিল রেট: ৳${"%.2f".format(Locale.US, mealRate)}\n")
            sb.append("মোট জমা: ৳${"%.2f".format(Locale.US, totalDeposits)}\n")
            if (openingFund != 0.0) sb.append("পূর্বের তহবিল: ৳${"%.2f".format(Locale.US, openingFund)}\n")
            sb.append("বর্তমান তহবিল: ৳${"%.2f".format(Locale.US, fundBalance)}\n")
            if (memberLines.isNotEmpty()) {
                sb.append("\nসদস্যদের হিসাব:\n")
                memberLines.forEach { sb.append(it).append('\n') }
            }
        } else {
            sb.append("Total Meals: $mStr\n")
            sb.append("Total Expenses: ৳${"%.2f".format(Locale.US, totalExpenses)}\n")
            sb.append("Meal Rate: ৳${"%.2f".format(Locale.US, mealRate)}\n")
            sb.append("Total Deposits: ৳${"%.2f".format(Locale.US, totalDeposits)}\n")
            if (openingFund != 0.0) sb.append("Opening Fund: ৳${"%.2f".format(Locale.US, openingFund)}\n")
            sb.append("Fund Balance: ৳${"%.2f".format(Locale.US, fundBalance)}\n")
            if (memberLines.isNotEmpty()) {
                sb.append("\nMember Balances:\n")
                memberLines.forEach { sb.append(it).append('\n') }
            }
        }
        return sb.toString().trim()
    }

    fun formatPersonalSummaryShareText(
        messName: String,
        periodLabel: String,
        memberName: String,
        memberMeals: Double,
        mealRate: Double,
        mealCost: Double,
        memberDeposits: Double,
        carryForward: Double,
        netBalance: Double,
        isBengali: Boolean
    ): String {
        val mStr = if (memberMeals % 1.0 == 0.0) memberMeals.toInt().toString() else "%.1f".format(Locale.US, memberMeals)
        val sb = StringBuilder()
        sb.append(messName.ifBlank { "SB-MessMate" }).append(" • ").append(memberName)
        if (periodLabel.isNotBlank()) sb.append(" (").append(periodLabel).append(")")
        sb.append('\n')
        if (isBengali) {
            sb.append("মিল: $mStr • রেট: ৳${"%.2f".format(Locale.US, mealRate)}\n")
            sb.append("মিল খরচ: ৳${"%.2f".format(Locale.US, mealCost)}\n")
            sb.append("জমা: ৳${"%.2f".format(Locale.US, memberDeposits)}\n")
            if (carryForward != 0.0) {
                val cSign = if (carryForward >= 0) "+" else "-"
                sb.append("পূর্বের ব্যালেন্স: $cSign৳${"%.2f".format(Locale.US, kotlin.math.abs(carryForward))}\n")
            }
            val label = if (netBalance >= 0) "প্রাপ্য (অগ্রিম)" else "বকেয়া"
            sb.append("$label: ৳${"%.2f".format(Locale.US, kotlin.math.abs(netBalance))}")
        } else {
            sb.append("Meals: $mStr • Rate: ৳${"%.2f".format(Locale.US, mealRate)}\n")
            sb.append("Meal Cost: ৳${"%.2f".format(Locale.US, mealCost)}\n")
            sb.append("Deposits: ৳${"%.2f".format(Locale.US, memberDeposits)}\n")
            if (carryForward != 0.0) {
                val cSign = if (carryForward >= 0) "+" else "-"
                sb.append("Carried Forward: $cSign৳${"%.2f".format(Locale.US, kotlin.math.abs(carryForward))}\n")
            }
            val label = if (netBalance >= 0) "Advance (To Receive)" else "Due"
            sb.append("$label: ৳${"%.2f".format(Locale.US, kotlin.math.abs(netBalance))}")
        }
        return sb.toString().trim()
    }
}
