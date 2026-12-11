package com.example

import com.example.data.model.MealEntry
import com.example.data.model.MealOffRequest
import com.example.data.model.MessMember
import com.example.util.MessDateHelper
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

/**
 * Local unit tests for MessDateHelper and core arithmetic.
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun resolveMembersForDate_preservesLeftMemberWhoHadNotLeftOnHistoricalDate() {
    val pastDay = "2026-10-10"
    val joinMillis = MessDateHelper.parseIsoCalendar("2026-10-01")!!.timeInMillis
    val leftLaterMillis = MessDateHelper.parseIsoCalendar("2026-10-20")!!.timeInMillis

    val active = MessMember(uid = "u_active", name = "Arafat", status = "ACTIVE", joiningDate = joinMillis)
    val leftLater = MessMember(
      uid = "u_left_later",
      name = "Tariq",
      status = "LEFT",
      joiningDate = joinMillis,
      leftAt = leftLaterMillis
    )
    val joinedAfter = MessMember(
      uid = "u_joined_after",
      name = "Future",
      status = "LEFT",
      joiningDate = MessDateHelper.parseIsoCalendar("2026-10-25")!!.timeInMillis,
      leftAt = MessDateHelper.parseIsoCalendar("2026-10-28")!!.timeInMillis
    )

    val resolved = MessDateHelper.resolveMembersForDate(
      members = listOf(active, leftLater, joinedAfter),
      dateMeals = emptyList(),
      dateIso = pastDay
    )

    assertEquals(listOf("u_active", "u_left_later"), resolved.map { it.uid })
  }

  @Test
  fun resolveMembersForDate_preservesDeletedMemberFromMealHistory() {
    val pastDay = "2026-10-10"
    val entry = MealEntry(
      id = "${pastDay}_u_deleted",
      messId = "m1",
      date = pastDay,
      memberUid = "u_deleted",
      memberName = "Kamal",
      lunch = 1.0,
      totalMeals = 1.0
    )

    val resolved = MessDateHelper.resolveMembersForDate(
      members = emptyList(),
      dateMeals = listOf(entry),
      dateIso = pastDay
    )

    assertEquals(1, resolved.size)
    assertEquals("Kamal", resolved.first().name)
    assertEquals("LEFT", resolved.first().status)
  }

  @Test
  fun mealOffAndReminderHelpers_alignOperationalDayAndMissingMembersAccurately() {
    assertEquals(
      listOf("2026-11-20", "2026-11-21", "2026-11-22"),
      MessDateHelper.enumerateDatesInRange("2026-11-20", "2026-11-22")
    )

    val approvedAll = MealOffRequest(
      id = "r1",
      memberUid = "u2",
      startDate = "2026-11-20",
      endDate = "2026-11-21",
      allSlots = true,
      status = "APPROVED"
    )
    val rejectedReq = MealOffRequest(
      id = "r2",
      memberUid = "u3",
      startDate = "2026-11-20",
      endDate = "2026-11-20",
      allSlots = true,
      status = "REJECTED"
    )
    assertTrue(MessDateHelper.isSlotApprovedOff(listOf(approvedAll, rejectedReq), "u2", "2026-11-20", "LUNCH"))
    assertFalse(MessDateHelper.isSlotApprovedOff(listOf(approvedAll, rejectedReq), "u3", "2026-11-20", "LUNCH"))

    val members = listOf(
      MessMember(uid = "u1", name = "Admin", status = "ACTIVE"),
      MessMember(uid = "u2", name = "Karim", status = "ACTIVE"),
      MessMember(uid = "u3", name = "Rahim", status = "ACTIVE")
    )
    val meals = listOf(
      MealEntry(id = "2026-11-20_u1", messId = "m1", date = "2026-11-20", memberUid = "u1", lunch = 1.0, totalMeals = 1.0)
    )
    val missing = MessDateHelper.findMissingMealMembers(
      members = members,
      meals = meals,
      mealOffRequests = listOf(approvedAll, rejectedReq),
      enabledSlots = listOf("BREAKFAST", "LUNCH", "DINNER"),
      messDateIso = "2026-11-20"
    )
    // u1 has meal entry, u2 has full approved meal off, only u3 is missing!
    assertEquals(listOf("u3"), missing.map { it.uid })

    fun tsAt(dayOfMonth: Int, hour: Int, minute: Int): Long = Calendar.getInstance().apply {
      set(2026, Calendar.NOVEMBER, dayOfMonth, hour, minute, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    assertNull(MessDateHelper.mealReminderSlotHour(tsAt(20, 21, 55)))
    assertEquals(22, MessDateHelper.mealReminderSlotHour(tsAt(20, 22, 5)))
    assertEquals(23, MessDateHelper.mealReminderSlotHour(tsAt(20, 23, 30)))
    assertEquals(0, MessDateHelper.mealReminderSlotHour(tsAt(21, 0, 15)))
    assertEquals("2026-11-20", MessDateHelper.currentMessDateIso(tsAt(20, 22, 5)))
    assertEquals("2026-11-20", MessDateHelper.currentMessDateIso(tsAt(21, 0, 15)))
  }

  @Test
  fun mealDayPlanSerialization_distinguishesOffVsExtraPerDayAndSlot() {
    val plans = listOf(
      com.example.data.model.MealDayPlan(
        date = "2026-11-22",
        slots = mapOf("BREAKFAST" to 0, "LUNCH" to 2, "DINNER" to 1)
      ),
      com.example.data.model.MealDayPlan(
        date = "2026-11-23",
        slots = mapOf("BREAKFAST" to 0, "LUNCH" to 0, "DINNER" to 0)
      )
    )
    val json = MessDateHelper.serializeDayPlans(plans)
    val req = MealOffRequest(
      id = "mor_mix",
      memberUid = "u2",
      startDate = "2026-11-22",
      endDate = "2026-11-23",
      slots = listOf("BREAKFAST", "LUNCH", "DINNER"),
      allSlots = false,
      requestType = "MIXED",
      dayPlansJson = json,
      status = "APPROVED"
    )

    val parsed = MessDateHelper.parseDayPlans(req, listOf("BREAKFAST", "LUNCH", "DINNER"))
    assertEquals(2, parsed.size)
    assertEquals(0, parsed[0].slots["BREAKFAST"])
    assertEquals(2, parsed[0].slots["LUNCH"])
    assertEquals(1, parsed[0].slots["DINNER"])
    assertEquals(0, parsed[1].slots["LUNCH"])

    // Only slots explicitly set to 0 are locked OFF; Extra (2) and Regular (1) are not locked OFF!
    assertTrue(MessDateHelper.isSlotApprovedOff(listOf(req), "u2", "2026-11-22", "BREAKFAST"))
    assertFalse(MessDateHelper.isSlotApprovedOff(listOf(req), "u2", "2026-11-22", "LUNCH"))
    assertFalse(MessDateHelper.isSlotApprovedOff(listOf(req), "u2", "2026-11-22", "DINNER"))
    assertTrue(MessDateHelper.isSlotApprovedOff(listOf(req), "u2", "2026-11-23", "LUNCH"))
  }

  @Test
  fun localizedDigitsAndIsoDateNormalization_parseBengaliAndFormattedInputs() {
    assertEquals("1500.50", MessDateHelper.normalizeDigits("১৫০০.৫০"))
    assertEquals(1500.50, MessDateHelper.parseLocalizedDouble("  ১,৫০০.৫০ ") ?: 0.0, 0.001)
    assertEquals(12, MessDateHelper.parseLocalizedInt("১২"))
    assertNull(MessDateHelper.parseLocalizedDouble("abc"))

    assertEquals("2026-12-09", MessDateHelper.normalizeIsoDate("২০২৬-১২-০৯"))
    assertEquals("2026-12-09", MessDateHelper.normalizeIsoDate("2026/12/9"))
    assertNull(MessDateHelper.normalizeIsoDate("2026-02-31"))
    assertFalse(MessDateHelper.isValidIsoDate("2026-13-01"))
    assertTrue(MessDateHelper.isValidIsoDate("২০২৬-১২-০৯"))

    val dec1Noon = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 1, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val yesterday = MessDateHelper.dateOffsetIso(-1, dec1Noon)
    assertEquals("2026-11-30", yesterday)
  }

  @Test
  fun mealCutoff_nextCycleDates_bazarRotation_carryForward_andShareText_workAccurately() {
    val messWithCutoff = com.example.data.model.Mess(
      id = "m1",
      name = "Star Mess",
      mealCutoffEnabled = true,
      breakfastCutoffHour = 7,
      lunchCutoffHour = 11,
      dinnerCutoffHour = 17,
      customCutoffHour = 15
    )

    fun tsAt(day: Int, hour: Int): Long = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, day, hour, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    // Before 11 AM -> Lunch open; at 11 AM -> Lunch locked; at 1 AM (same mess day after rollover at 5 AM) -> effective hour 25 -> locked!
    assertFalse(MessDateHelper.isSlotPastCutoff(messWithCutoff, "LUNCH", "2026-12-10", tsAt(10, 10)))
    assertTrue(MessDateHelper.isSlotPastCutoff(messWithCutoff, "LUNCH", "2026-12-10", tsAt(10, 11)))
    assertTrue(MessDateHelper.isSlotPastCutoff(messWithCutoff, "DINNER", "2026-12-10", tsAt(11, 1)))
    assertFalse(MessDateHelper.isSlotPastCutoff(messWithCutoff, "DINNER", "2026-12-11", tsAt(10, 20)))
    assertFalse(MessDateHelper.isSlotPastCutoff(messWithCutoff.copy(mealCutoffEnabled = false), "LUNCH", "2026-12-10", tsAt(10, 12)))

    // Next cycle rollover: full month & custom span
    val novCycle = com.example.util.MessBillingCycle("2026-11-01", "2026-11-30", "November 2026", true)
    assertEquals("2026-12-01" to "2026-12-31", MessDateHelper.nextCycleDates(novCycle))

    val customCycle = com.example.util.MessBillingCycle("2026-11-10", "2026-12-09", "Custom", true)
    assertEquals("2026-12-10" to "2027-01-08", MessDateHelper.nextCycleDates(customCycle))

    // Bazar 7-day round-robin picks up right after last existing assignment
    val m1 = MessMember(uid = "u1", name = "Arafat", status = "ACTIVE", joiningDate = 100L)
    val m2 = MessMember(uid = "u2", name = "Babu", status = "ACTIVE", joiningDate = 200L, isOffline = true)
    val m3 = MessMember(uid = "u3", name = "Choton", status = "ACTIVE", joiningDate = 300L)
    val prevDuty = com.example.data.model.BazarDuty(id = "2026-12-09", date = "2026-12-09", memberUid = "u1", memberName = "Arafat")
    val plan = MessDateHelper.bazarRotationPlan(listOf(m1, m2, m3), "2026-12-10", days = 4, existingRoster = listOf(prevDuty))
    assertEquals(listOf("2026-12-10" to "u2", "2026-12-11" to "u3", "2026-12-12" to "u1", "2026-12-13" to "u2"), plan.map { it.first to it.second.uid })

    // Cycle adjustments bring carried-forward members into resolveMembersForCycle
    val adj = com.example.data.model.CycleAdjustment(
      id = "2026-12-01_u_cf",
      messId = "m1",
      cycleStartDate = "2026-12-01",
      memberUid = "u_cf",
      memberName = "Carry Member",
      amount = 240.0
    )
    val decCycle = com.example.util.MessBillingCycle("2026-12-01", "2026-12-31", "December 2026", true)
    val resolved = MessDateHelper.resolveMembersForCycle(
      members = listOf(m1),
      cycle = decCycle,
      cycleMeals = emptyList(),
      cycleDeposits = emptyList(),
      cycleAdjustments = listOf(adj)
    )
    assertTrue(resolved.any { it.uid == "u_cf" && it.name == "Carry Member" })

    // Text formatters produce clean readable strings
    val cookTxt = MessDateHelper.formatCookHeadcountShareText(
      messName = "Star Mess",
      dateIso = "2026-12-10",
      enabledSlots = listOf("BREAKFAST", "LUNCH", "DINNER"),
      customMealName = "",
      slotCounts = mapOf("BREAKFAST" to 4.0, "LUNCH" to 6.0, "DINNER" to 5.0),
      totalMeals = 15.0,
      isBengali = false
    )
    assertTrue(cookTxt.contains("Star Mess"))
    assertTrue(cookTxt.contains("Total Meals: 15"))

    val personalTxt = MessDateHelper.formatPersonalSummaryShareText(
      messName = "Star Mess",
      periodLabel = "December 2026",
      memberName = "Babu",
      memberMeals = 10.0,
      mealRate = 55.0,
      mealCost = 550.0,
      memberDeposits = 500.0,
      carryForward = 200.0,
      netBalance = 150.0,
      isBengali = false
    )
    assertTrue(personalTxt.contains("Carried Forward: +৳200.00"))
    assertTrue(personalTxt.contains("Advance (To Receive): ৳150.00"))
  }
}
