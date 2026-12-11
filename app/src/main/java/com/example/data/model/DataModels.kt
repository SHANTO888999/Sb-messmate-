package com.example.data.model

import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class UserProfile(
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val idDocType: String = "National ID",
    val idDocNumber: String = "",
    val photoUrl: String? = null,
    val currentMessId: String? = null,
    val role: String = "MEMBER", // "ADMIN", "CASHIER", "MEMBER", "MEAL_MANAGER", "MARKET_MANAGER", "ACCOUNTANT"
    val status: String = "ACTIVE", // "ACTIVE", "PENDING", "REJECTED", "SUSPENDED", "LEFT"
    val rejectionReason: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@IgnoreExtraProperties
data class Mess(
    val id: String = "",
    val name: String = "",
    val address: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val ownerEmail: String = "",
    val secretKey: String = "",
    val secretKeyExpiry: Long = 0L,
    val secretKeyEnabled: Boolean = true,
    val memberLimit: Int = 20,
    val status: String = "ACTIVE", // "ACTIVE", "INACTIVE", "SUSPENDED", "CLOSED"
    val openingFundBalance: Double = 0.0,
    val monthStartDay: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val mealCountPerDay: Int = 3,
    val enabledMealSlots: List<String> = listOf("BREAKFAST", "LUNCH", "DINNER"),
    val customMealName: String = "",
    val cycleStartDate: String = "",
    val cycleEndDate: String = "",
    val allowMemberSelfMeal: Boolean = true,
    val lowFundAlertEnabled: Boolean = true,
    val lowFundThreshold: Double = 1000.0,
    val mealCutoffEnabled: Boolean = false,
    val breakfastCutoffHour: Int = 7,
    val lunchCutoffHour: Int = 11,
    val dinnerCutoffHour: Int = 17,
    val customCutoffHour: Int = 15
)

@IgnoreExtraProperties
data class MessInvite(
    val messId: String = "",
    val messName: String = "",
    val ownerUid: String = "",
    val ownerEmail: String? = null,
    val secretKey: String = "",
    val secretKeyEnabled: Boolean = true,
    val memberLimit: Int = 20
)

@IgnoreExtraProperties
data class MessMember(
    val uid: String = "",
    val messId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val idDocType: String = "National ID",
    val idDocNumber: String = "",
    val photoUrl: String? = null,
    val role: String = "MEMBER",
    val status: String = "ACTIVE", // "ACTIVE", "PENDING", "REJECTED", "SUSPENDED", "LEFT"
    val isOffline: Boolean = false,
    val joiningDate: Long = System.currentTimeMillis(),
    val leftAt: Long? = null,
    val rejectionReason: String? = null,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)

enum class MealSlot(val label: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    CUSTOM("Extra Meal")
}

@IgnoreExtraProperties
data class MealEntry(
    val id: String = "",
    val messId: String = "",
    val date: String = "", // YYYY-MM-DD
    val memberUid: String = "",
    val memberName: String = "",
    val breakfast: Double = 0.0,
    val lunch: Double = 0.0,
    val dinner: Double = 0.0,
    val snacks: Double = 0.0,
    val totalMeals: Double = 0.0,
    val updatedBy: String = "",
    val editReason: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)

@IgnoreExtraProperties
data class MarketExpense(
    val id: String = "",
    val messId: String = "",
    val amount: Double = 0.0,
    val description: String = "",
    val date: String = "", // YYYY-MM-DD
    val category: String = "GENERAL", // GENERAL, CHICKEN, EGG, VEGETABLES, FISH, RICE, GROCERY, OTHER
    val recordedBy: String = "",
    val receiptUrl: String? = null,
    val editReason: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)

@IgnoreExtraProperties
data class Deposit(
    val id: String = "",
    val messId: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val amount: Double = 0.0,
    val date: String = "", // YYYY-MM-DD
    val description: String = "",
    val reference: String? = null,
    val recordedBy: String = "",
    val deleted: Boolean = false,
    val deletedAt: Long? = null,
    val deletedBy: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)

@IgnoreExtraProperties
data class Notice(
    val id: String = "",
    val messId: String = "",
    val title: String = "",
    val content: String = "",
    val isPinned: Boolean = false,
    val notifyAdmin: Boolean = false,
    val authorName: String = "",
    val authorUid: String = "",
    val date: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)

@IgnoreExtraProperties
data class AuditLog(
    val id: String = "",
    val messId: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val module: String = "",
    val targetId: String = "",
    val previousValues: String? = null,
    val newValues: String? = null,
    val reason: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)

data class CustomRole(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val permissions: List<String> = emptyList()
)

data class ApprovalRequest(
    val id: String = "",
    val messId: String = "",
    val action: String = "",
    val requestedBy: String = "",
    val requesterName: String = "",
    val targetDescription: String = "",
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val rejectionReason: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@IgnoreExtraProperties
data class BackupRecord(
    val id: String = "",
    val messId: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val totalMembers: Int = 0,
    val totalMeals: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val totalDeposits: Double = 0.0,
    val createdBy: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)

data class MealDayPlan(
    val date: String = "",
    val slots: Map<String, Int> = emptyMap()
)

@IgnoreExtraProperties
data class MealOffRequest(
    val id: String = "",
    val messId: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val slots: List<String> = emptyList(),
    val allSlots: Boolean = true,
    val requestType: String = "OFF", // "OFF", "EXTRA", "MIXED"
    val dayPlansJson: String? = null,
    val reason: String? = null,
    val status: String = "PENDING", // "PENDING", "APPROVED", "REJECTED"
    val reviewedBy: String? = null,
    val reviewedAt: Long? = null,
    val rejectionReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)

@IgnoreExtraProperties
data class LeaveRequest(
    val id: String = "",
    val messId: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val memberEmail: String = "",
    val memberPhone: String = "",
    val netBalance: Double = 0.0,
    val reason: String? = null,
    val status: String = "PENDING", // "PENDING", "APPROVED", "REJECTED"
    val reviewedBy: String? = null,
    val reviewedAt: Long? = null,
    val rejectionReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)

@IgnoreExtraProperties
data class BazarDuty(
    val id: String = "",
    val messId: String = "",
    val date: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val completed: Boolean = false,
    val note: String? = null,
    val updatedBy: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)

@IgnoreExtraProperties
data class CycleAdjustment(
    val id: String = "",
    val messId: String = "",
    val cycleStartDate: String = "",
    val memberUid: String = "",
    val memberName: String = "",
    val amount: Double = 0.0,
    val fromCycleLabel: String? = null,
    val note: String? = null,
    val createdBy: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList()
)
