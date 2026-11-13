package com.example.data.model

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
    val role: String = "MEMBER", // "ADMIN", "MEMBER", "MEAL_MANAGER", "MARKET_MANAGER", "ACCOUNTANT"
    val status: String = "ACTIVE", // "ACTIVE", "PENDING", "REJECTED", "SUSPENDED"
    val rejectionReason: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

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
    val createdAt: Long = System.currentTimeMillis()
)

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
    val joiningDate: Long = System.currentTimeMillis(),
    val rejectionReason: String? = null
)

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
    val timestamp: Long = System.currentTimeMillis()
)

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
    val timestamp: Long = System.currentTimeMillis()
)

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
    val timestamp: Long = System.currentTimeMillis()
)

data class Notice(
    val id: String = "",
    val messId: String = "",
    val title: String = "",
    val content: String = "",
    val isPinned: Boolean = false,
    val authorName: String = "",
    val date: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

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
    val timestamp: Long = System.currentTimeMillis()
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

data class BackupRecord(
    val id: String = "",
    val messId: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val totalMembers: Int = 0,
    val totalMeals: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val totalDeposits: Double = 0.0,
    val createdBy: String = ""
)
