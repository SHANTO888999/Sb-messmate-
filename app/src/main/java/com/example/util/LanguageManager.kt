package com.example.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
    ENGLISH("en", "English", "English"),
    BENGALI("bn", "Bengali", "বাংলা")
}

class LanguageState {
    var currentLanguage by mutableStateOf(AppLanguage.ENGLISH)
        private set

    fun setLanguage(lang: AppLanguage) {
        currentLanguage = lang
    }

    fun toggle() {
        currentLanguage = if (currentLanguage == AppLanguage.ENGLISH) AppLanguage.BENGALI else AppLanguage.ENGLISH
    }

    fun t(key: String): String {
        return strings[key]?.get(currentLanguage) ?: key
    }

    companion object {
        private val strings = mapOf(
            "app_title" to mapOf(
                AppLanguage.ENGLISH to "sb-messmate",
                AppLanguage.BENGALI to "এসবি-মেসমেট"
            ),
            "tagline" to mapOf(
                AppLanguage.ENGLISH to "Smart Mess Management & Community Platform",
                AppLanguage.BENGALI to "স্মার্ট মেস ম্যানেজমেন্ট ও কমিউনিটি প্ল্যাটফর্ম"
            ),
            "landing_subtitle" to mapOf(
                AppLanguage.ENGLISH to "Complete automated meal, market expense, and member ledger tracking with zero hassle.",
                AppLanguage.BENGALI to "মিল হিসাব, বাজার খরচ এবং সদস্য লেজার নির্ভুল ও স্বয়ংক্রিয়ভাবে পরিচালনার আধুনিক সমাধান।"
            ),
            "create_new_mess" to mapOf(
                AppLanguage.ENGLISH to "Create New Mess",
                AppLanguage.BENGALI to "নতুন মেস তৈরি করুন"
            ),
            "create_mess_desc" to mapOf(
                AppLanguage.ENGLISH to "Start as Manager / Owner, invite members & manage operations seamlessly.",
                AppLanguage.BENGALI to "ম্যানেজার বা মেস মালিক হিসেবে শুরু করুন, সদস্যদের যুক্ত করুন ও পরিচালনা করুন।"
            ),
            "join_mess" to mapOf(
                AppLanguage.ENGLISH to "Join Existing Mess",
                AppLanguage.BENGALI to "মেসে যুক্ত হোন"
            ),
            "join_mess_desc" to mapOf(
                AppLanguage.ENGLISH to "Use your Mess Secret Key or search by Manager's Gmail to send a join request.",
                AppLanguage.BENGALI to "মেস সিক্রেট কি দিয়ে বা ম্যানেজারের জিমেইল দিয়ে যুক্ত হওয়ার অনুরোধ পাঠান।"
            ),
            "sign_in_google" to mapOf(
                AppLanguage.ENGLISH to "Sign in with Google",
                AppLanguage.BENGALI to "গুগল দিয়ে সাইন ইন করুন"
            ),
            "sign_out" to mapOf(
                AppLanguage.ENGLISH to "Sign Out",
                AppLanguage.BENGALI to "সাইন আউট"
            ),
            "admin_dashboard" to mapOf(
                AppLanguage.ENGLISH to "Admin Dashboard",
                AppLanguage.BENGALI to "অ্যাডমিন ড্যাশবোর্ড"
            ),
            "member_dashboard" to mapOf(
                AppLanguage.ENGLISH to "Member Dashboard",
                AppLanguage.BENGALI to "সদস্য ড্যাশবোর্ড"
            ),
            "total_active_members" to mapOf(
                AppLanguage.ENGLISH to "Active Members",
                AppLanguage.BENGALI to "সক্রিয় সদস্য"
            ),
            "pending_requests" to mapOf(
                AppLanguage.ENGLISH to "Pending Requests",
                AppLanguage.BENGALI to "অপেক্ষমাণ অনুরোধ"
            ),
            "todays_meals" to mapOf(
                AppLanguage.ENGLISH to "Today's Meals",
                AppLanguage.BENGALI to "আজকের মোট মিল"
            ),
            "todays_expenses" to mapOf(
                AppLanguage.ENGLISH to "Today's Market",
                AppLanguage.BENGALI to "আজকের বাজার"
            ),
            "current_meal_rate" to mapOf(
                AppLanguage.ENGLISH to "Meal Rate",
                AppLanguage.BENGALI to "মিল রেট"
            ),
            "total_deposits" to mapOf(
                AppLanguage.ENGLISH to "Total Deposits",
                AppLanguage.BENGALI to "মোট জমা"
            ),
            "fund_balance" to mapOf(
                AppLanguage.ENGLISH to "Fund Balance",
                AppLanguage.BENGALI to "বর্তমান তহবিল"
            ),
            "outstanding_balances" to mapOf(
                AppLanguage.ENGLISH to "Outstanding",
                AppLanguage.BENGALI to "মোট বকেয়া"
            ),
            "tab_overview" to mapOf(
                AppLanguage.ENGLISH to "Overview",
                AppLanguage.BENGALI to "সারসংক্ষেপ"
            ),
            "tab_meals" to mapOf(
                AppLanguage.ENGLISH to "Meals",
                AppLanguage.BENGALI to "মিল হিসাব"
            ),
            "tab_expenses" to mapOf(
                AppLanguage.ENGLISH to "Expenses",
                AppLanguage.BENGALI to "বাজার খরচ"
            ),
            "tab_deposits" to mapOf(
                AppLanguage.ENGLISH to "Deposits",
                AppLanguage.BENGALI to "টাকা জমা"
            ),
            "tab_ledger" to mapOf(
                AppLanguage.ENGLISH to "Ledger",
                AppLanguage.BENGALI to "লেজার হিসাব"
            ),
            "tab_members" to mapOf(
                AppLanguage.ENGLISH to "Members",
                AppLanguage.BENGALI to "সদস্যবৃন্দ"
            ),
            "tab_notices" to mapOf(
                AppLanguage.ENGLISH to "Notices",
                AppLanguage.BENGALI to "নোটিশ বোর্ড"
            ),
            "tab_roles" to mapOf(
                AppLanguage.ENGLISH to "Roles",
                AppLanguage.BENGALI to "রোল ও পারমিশন"
            ),
            "tab_approvals" to mapOf(
                AppLanguage.ENGLISH to "Approvals",
                AppLanguage.BENGALI to "অনুমোদন কেন্দ্র"
            ),
            "tab_settings" to mapOf(
                AppLanguage.ENGLISH to "Settings",
                AppLanguage.BENGALI to "সেটিংস ও ব্যাকআপ"
            ),
            "tab_audit" to mapOf(
                AppLanguage.ENGLISH to "Audit Logs",
                AppLanguage.BENGALI to "অডিট লগ"
            ),
            "secret_key" to mapOf(
                AppLanguage.ENGLISH to "Secret Key",
                AppLanguage.BENGALI to "সিক্রেট কি"
            ),
            "regenerate_key" to mapOf(
                AppLanguage.ENGLISH to "Regenerate Key",
                AppLanguage.BENGALI to "নতুন কি তৈরি করুন"
            ),
            "chicken_expenses" to mapOf(
                AppLanguage.ENGLISH to "Chicken Expense",
                AppLanguage.BENGALI to "মুরগির মাংসের খরচ"
            ),
            "egg_expenses" to mapOf(
                AppLanguage.ENGLISH to "Egg Expense",
                AppLanguage.BENGALI to "ডিমের খরচ"
            ),
            "add_meal" to mapOf(
                AppLanguage.ENGLISH to "Add Daily Meals",
                AppLanguage.BENGALI to "দৈনিক মিল এন্ট্রি"
            ),
            "add_expense" to mapOf(
                AppLanguage.ENGLISH to "Add Market Expense",
                AppLanguage.BENGALI to "বাজার খরচ যোগ করুন"
            ),
            "add_deposit" to mapOf(
                AppLanguage.ENGLISH to "Add Deposit",
                AppLanguage.BENGALI to "জমা গ্রহণ করুন"
            ),
            "create_notice" to mapOf(
                AppLanguage.ENGLISH to "Publish Notice",
                AppLanguage.BENGALI to "নোটিশ প্রকাশ করুন"
            ),
            "save" to mapOf(
                AppLanguage.ENGLISH to "Save",
                AppLanguage.BENGALI to "সংরক্ষণ করুন"
            ),
            "cancel" to mapOf(
                AppLanguage.ENGLISH to "Cancel",
                AppLanguage.BENGALI to "বাতিল"
            ),
            "approve" to mapOf(
                AppLanguage.ENGLISH to "Approve",
                AppLanguage.BENGALI to "অনুমোদন করুন"
            ),
            "reject" to mapOf(
                AppLanguage.ENGLISH to "Reject",
                AppLanguage.BENGALI to "বাতিল করুন"
            ),
            "pending_status" to mapOf(
                AppLanguage.ENGLISH to "Pending Approval",
                AppLanguage.BENGALI to "অনুমোদনের অপেক্ষায়"
            ),
            "rejected_status" to mapOf(
                AppLanguage.ENGLISH to "Membership Rejected",
                AppLanguage.BENGALI to "অনুরোধ বাতিল হয়েছে"
            ),
            "suspended_status" to mapOf(
                AppLanguage.ENGLISH to "Account Suspended",
                AppLanguage.BENGALI to "অ্যাকাউন্ট স্থগিত করা হয়েছে"
            ),
            "my_personal_ledger" to mapOf(
                AppLanguage.ENGLISH to "My Personal Ledger",
                AppLanguage.BENGALI to "আমার ব্যক্তিগত লেজার"
            ),
            "mess_ledger" to mapOf(
                AppLanguage.ENGLISH to "Mess Public Financial Ledger",
                AppLanguage.BENGALI to "মেসের সামগ্রিক আর্থিক লেজার"
            ),
            "my_deposits" to mapOf(
                AppLanguage.ENGLISH to "My Total Deposits",
                AppLanguage.BENGALI to "আমার মোট জমা"
            ),
            "my_meal_cost" to mapOf(
                AppLanguage.ENGLISH to "My Meal Cost",
                AppLanguage.BENGALI to "আমার মোট মিল খরচ"
            ),
            "my_net_balance" to mapOf(
                AppLanguage.ENGLISH to "My Net Balance",
                AppLanguage.BENGALI to "আমার অবশিষ্ট ব্যালেন্স"
            ),
            "advance_balance" to mapOf(
                AppLanguage.ENGLISH to "Advance Balance",
                AppLanguage.BENGALI to "অগ্রিম জমা"
            ),
            "due_amount" to mapOf(
                AppLanguage.ENGLISH to "Due Amount",
                AppLanguage.BENGALI to "বকেয়া পরিমাণ"
            ),
            "backup_now" to mapOf(
                AppLanguage.ENGLISH to "Create Backup",
                AppLanguage.BENGALI to "তাত্ক্ষণিক ব্যাকআপ নিন"
            ),
            "export_report" to mapOf(
                AppLanguage.ENGLISH to "Export Statement",
                AppLanguage.BENGALI to "হিসাব বিবরণী এক্সপোর্ট"
            )
        )
    }
}

val LocalLanguage = compositionLocalOf { LanguageState() }

@Composable
fun str(key: String): String {
    return LocalLanguage.current.t(key)
}
