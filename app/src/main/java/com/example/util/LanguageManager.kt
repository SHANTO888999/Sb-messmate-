package com.example.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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

    fun translateRole(role: String): String {
        val isBn = currentLanguage == AppLanguage.BENGALI
        return when (role.uppercase()) {
            "ADMIN" -> if (isBn) "অ্যাডমিন" else "Admin"
            "CASHIER" -> if (isBn) "ক্যাশিয়ার" else "Cashier"
            "MEMBER" -> if (isBn) "সদস্য" else "Member"
            "MEAL_MANAGER" -> if (isBn) "মিল ম্যানেজার" else "Meal Manager"
            "MARKET_MANAGER" -> if (isBn) "বাজার ম্যানেজার" else "Market Manager"
            "ACCOUNTANT" -> if (isBn) "অ্যাকাউন্ট্যান্ট" else "Accountant"
            else -> role
        }
    }

    fun translateCategory(cat: String): String {
        val isBn = currentLanguage == AppLanguage.BENGALI
        return when (cat.uppercase()) {
            "ALL" -> if (isBn) "সবগুলো" else "ALL"
            "GENERAL" -> if (isBn) "সাধারণ" else "GENERAL"
            "CHICKEN" -> if (isBn) "মুরগি" else "CHICKEN"
            "EGG" -> if (isBn) "ডিম" else "EGG"
            "VEGETABLES" -> if (isBn) "সবজি" else "VEGETABLES"
            "FISH" -> if (isBn) "মাছ" else "FISH"
            "RICE" -> if (isBn) "চাল" else "RICE"
            "GROCERY" -> if (isBn) "মুদি" else "GROCERY"
            "OTHER" -> if (isBn) "অন্যান্য" else "OTHER"
            else -> cat
        }
    }

    fun translateStatus(status: String): String {
        val isBn = currentLanguage == AppLanguage.BENGALI
        return when (status.uppercase()) {
            "ACTIVE" -> if (isBn) "সক্রিয়" else "Active"
            "PENDING" -> if (isBn) "অপেক্ষমাণ" else "Pending"
            "REJECTED" -> if (isBn) "বাতিল" else "Rejected"
            "SUSPENDED" -> if (isBn) "স্থগিত" else "Suspended"
            "LEFT" -> if (isBn) "প্রস্থান" else "Left"
            else -> status
        }
    }

    companion object {
        private val strings = mapOf(
            // Brand & General
            "app_title" to mapOf(AppLanguage.ENGLISH to "sb-messmate", AppLanguage.BENGALI to "এসবি-মেসমেট"),
            "home" to mapOf(AppLanguage.ENGLISH to "Home", AppLanguage.BENGALI to "হোম"),
            "back" to mapOf(AppLanguage.ENGLISH to "Back", AppLanguage.BENGALI to "পিছনে"),
            "close" to mapOf(AppLanguage.ENGLISH to "Close", AppLanguage.BENGALI to "বন্ধ করুন"),
            "save" to mapOf(AppLanguage.ENGLISH to "Save", AppLanguage.BENGALI to "সংরক্ষণ"),
            "cancel" to mapOf(AppLanguage.ENGLISH to "Cancel", AppLanguage.BENGALI to "বাতিল"),
            "confirm" to mapOf(AppLanguage.ENGLISH to "Confirm", AppLanguage.BENGALI to "নিশ্চিত করুন"),
            "delete" to mapOf(AppLanguage.ENGLISH to "Delete", AppLanguage.BENGALI to "মুছুন"),
            "loading" to mapOf(AppLanguage.ENGLISH to "Loading...", AppLanguage.BENGALI to "লোড হচ্ছে..."),
            "retry" to mapOf(AppLanguage.ENGLISH to "Retry", AppLanguage.BENGALI to "আবার চেষ্টা করুন"),
            "press_back_again_exit" to mapOf(AppLanguage.ENGLISH to "Press back again to exit", AppLanguage.BENGALI to "বের হতে আবার ব্যাক চাপুন"),
            "signed_out" to mapOf(AppLanguage.ENGLISH to "Signed out", AppLanguage.BENGALI to "সাইন আউট সম্পন্ন"),

            // Bottom Navigation
            "nav_deposit" to mapOf(AppLanguage.ENGLISH to "Deposit", AppLanguage.BENGALI to "জমা"),
            "nav_expense" to mapOf(AppLanguage.ENGLISH to "Expense", AppLanguage.BENGALI to "খরচ"),
            "nav_home" to mapOf(AppLanguage.ENGLISH to "Home", AppLanguage.BENGALI to "হোম"),
            "nav_meal" to mapOf(AppLanguage.ENGLISH to "Meal", AppLanguage.BENGALI to "মিল"),
            "nav_notice" to mapOf(AppLanguage.ENGLISH to "Notice", AppLanguage.BENGALI to "নোটিশ"),
            "nav_ledger" to mapOf(AppLanguage.ENGLISH to "Ledger", AppLanguage.BENGALI to "হিসাব"),
            "nav_members" to mapOf(AppLanguage.ENGLISH to "Members", AppLanguage.BENGALI to "সদস্য"),

            // Sidebar Menu & Header
            "edit_profile" to mapOf(AppLanguage.ENGLISH to "Edit Profile", AppLanguage.BENGALI to "প্রোফাইল এডিট"),
            "tab_members" to mapOf(AppLanguage.ENGLISH to "Members", AppLanguage.BENGALI to "সদস্যবৃন্দ"),
            "tab_residents" to mapOf(AppLanguage.ENGLISH to "Residents", AppLanguage.BENGALI to "সদস্যবৃন্দ"),
            "tab_ledger" to mapOf(AppLanguage.ENGLISH to "Ledger", AppLanguage.BENGALI to "লেজার"),
            "tab_meal_system" to mapOf(AppLanguage.ENGLISH to "Mess Management", AppLanguage.BENGALI to "মেস ম্যানেজমেন্ট"),
            "language" to mapOf(AppLanguage.ENGLISH to "Language", AppLanguage.BENGALI to "ভাষা"),
            "tab_settings" to mapOf(AppLanguage.ENGLISH to "Settings", AppLanguage.BENGALI to "সেটিংস"),
            "logout" to mapOf(AppLanguage.ENGLISH to "Logout", AppLanguage.BENGALI to "লগ আউট"),
            "sign_out" to mapOf(AppLanguage.ENGLISH to "Sign Out", AppLanguage.BENGALI to "লগ আউট"),
            "verified" to mapOf(AppLanguage.ENGLISH to "Verified", AppLanguage.BENGALI to "ভেরিফাইড"),

            // Landing & Login Screens
            "create_new_mess" to mapOf(AppLanguage.ENGLISH to "Create New Mess", AppLanguage.BENGALI to "নতুন মেস তৈরি"),
            "join_mess" to mapOf(AppLanguage.ENGLISH to "Join Mess", AppLanguage.BENGALI to "মেসে যুক্ত হোন"),
            "already_have_mess" to mapOf(AppLanguage.ENGLISH to "Already Have a Mess?", AppLanguage.BENGALI to "আগে থেকেই মেস আছে?"),
            "access_existing_mess" to mapOf(AppLanguage.ENGLISH to "Access Existing Mess", AppLanguage.BENGALI to "মেস অ্যাকাউন্টে লগইন"),
            "sign_in" to mapOf(AppLanguage.ENGLISH to "Sign In", AppLanguage.BENGALI to "সাইন ইন"),
            "active_session_detected" to mapOf(AppLanguage.ENGLISH to "Active Session Detected", AppLanguage.BENGALI to "সক্রিয় সেশন পাওয়া গেছে"),
            "open_my_mess_dashboard" to mapOf(AppLanguage.ENGLISH to "Open My Mess Dashboard", AppLanguage.BENGALI to "মেস ড্যাশবোর্ড খুলুন"),
            "restore_mess_for" to mapOf(AppLanguage.ENGLISH to "Restore Mess for", AppLanguage.BENGALI to "মেস পুনরুদ্ধার করুন"),
            "restoring_mess" to mapOf(AppLanguage.ENGLISH to "Restoring Mess...", AppLanguage.BENGALI to "মেস লোড হচ্ছে..."),
            "sign_in_google" to mapOf(AppLanguage.ENGLISH to "Sign-in with Google", AppLanguage.BENGALI to "গুগল দিয়ে সাইন ইন"),
            "sign_up_google" to mapOf(AppLanguage.ENGLISH to "Sign-up with Google", AppLanguage.BENGALI to "গুগল দিয়ে সাইন আপ"),
            "login_gmail_pass" to mapOf(AppLanguage.ENGLISH to "Login with Gmail & Password", AppLanguage.BENGALI to "জিমেইল ও পাসওয়ার্ড দিয়ে লগইন"),
            "continue_gmail_pass" to mapOf(AppLanguage.ENGLISH to "Continue with Gmail & Password", AppLanguage.BENGALI to "জিমেইল ও পাসওয়ার্ড দিয়ে এগিয়ে যান"),
            "gmail_label" to mapOf(AppLanguage.ENGLISH to "Gmail / Email", AppLanguage.BENGALI to "জিমেইল / ইমেইল"),
            "password_label" to mapOf(AppLanguage.ENGLISH to "Password", AppLanguage.BENGALI to "পাসওয়ার্ড"),
            "forgot_password" to mapOf(AppLanguage.ENGLISH to "Forgot Password?", AppLanguage.BENGALI to "পাসওয়ার্ড ভুলে গেছেন?"),
            "or_divider" to mapOf(AppLanguage.ENGLISH to "OR", AppLanguage.BENGALI to "অথবা"),
            "authenticating" to mapOf(AppLanguage.ENGLISH to "Authenticating...", AppLanguage.BENGALI to "যাচাই হচ্ছে..."),
            "connecting_google" to mapOf(AppLanguage.ENGLISH to "Connecting Google...", AppLanguage.BENGALI to "গুগল সংযুক্ত হচ্ছে..."),

            // Onboarding & Join Mess
            "setup_mess" to mapOf(AppLanguage.ENGLISH to "Setup Mess", AppLanguage.BENGALI to "মেস সেটআপ"),
            "step" to mapOf(AppLanguage.ENGLISH to "Step", AppLanguage.BENGALI to "ধাপ"),
            "account_signup" to mapOf(AppLanguage.ENGLISH to "Account Sign-Up", AppLanguage.BENGALI to "অ্যাকাউন্ট সাইন-আপ"),
            "mess_details" to mapOf(AppLanguage.ENGLISH to "Mess Details", AppLanguage.BENGALI to "মেসের তথ্য"),
            "admin_details" to mapOf(AppLanguage.ENGLISH to "Admin Details", AppLanguage.BENGALI to "অ্যাডমিনের তথ্য"),
            "find_mess" to mapOf(AppLanguage.ENGLISH to "Find Mess", AppLanguage.BENGALI to "মেস খুঁজুন"),
            "your_details" to mapOf(AppLanguage.ENGLISH to "Your Details", AppLanguage.BENGALI to "আপনার তথ্য"),
            "mess_created" to mapOf(AppLanguage.ENGLISH to "Mess Created", AppLanguage.BENGALI to "মেস তৈরি সম্পন্ন"),
            "open_admin_dashboard" to mapOf(AppLanguage.ENGLISH to "Open Admin Dashboard", AppLanguage.BENGALI to "অ্যাডমিন ড্যাশবোর্ড খুলুন"),
            "submit_join_request" to mapOf(AppLanguage.ENGLISH to "Submit Join Request", AppLanguage.BENGALI to "যোগদানের অনুরোধ পাঠান"),
            "view_request_status" to mapOf(AppLanguage.ENGLISH to "View Request Status", AppLanguage.BENGALI to "অনুরোধের অবস্থা দেখুন"),
            "proceed_next" to mapOf(AppLanguage.ENGLISH to "Continue", AppLanguage.BENGALI to "পরবর্তী ধাপ"),
            "mess_name_label" to mapOf(AppLanguage.ENGLISH to "Mess Name", AppLanguage.BENGALI to "মেসের নাম"),
            "mess_address_label" to mapOf(AppLanguage.ENGLISH to "Mess Address", AppLanguage.BENGALI to "মেসের ঠিকানা"),
            "member_limit_label" to mapOf(AppLanguage.ENGLISH to "Member Capacity Limit", AppLanguage.BENGALI to "সদস্য আসন সংখ্যা"),
            "opening_fund_label" to mapOf(AppLanguage.ENGLISH to "Opening Fund Balance (৳)", AppLanguage.BENGALI to "শুরুর তহবিল (৳)"),
            "full_name_label" to mapOf(AppLanguage.ENGLISH to "Full Name", AppLanguage.BENGALI to "পূর্ণ নাম"),
            "mobile_label" to mapOf(AppLanguage.ENGLISH to "Mobile Number (11 digits)", AppLanguage.BENGALI to "মোবাইল নম্বর (১১ ডিজিট)"),
            "permanent_address_label" to mapOf(AppLanguage.ENGLISH to "Permanent / Home Address", AppLanguage.BENGALI to "স্থায়ী ঠিকানা"),
            "id_doc_type_label" to mapOf(AppLanguage.ENGLISH to "ID Document Type", AppLanguage.BENGALI to "পরিচয়পত্রের ধরন"),
            "id_doc_number_label" to mapOf(AppLanguage.ENGLISH to "ID Document Number", AppLanguage.BENGALI to "পরিচয়পত্র নম্বর"),
            "mess_or_gmail_label" to mapOf(AppLanguage.ENGLISH to "Mess Name or Admin Gmail", AppLanguage.BENGALI to "মেসের নাম বা অ্যাডমিনের জিমেইল"),
            "mess_secret_key_label" to mapOf(AppLanguage.ENGLISH to "Mess Secret Key (e.g. MESS-XXXX-YYYY)", AppLanguage.BENGALI to "মেস সিক্রেট কি (যেমন: MESS-XXXX-YYYY)"),
            "profile_photo" to mapOf(AppLanguage.ENGLISH to "Profile Photo", AppLanguage.BENGALI to "প্রোফাইল ছবি"),
            "cover_photo" to mapOf(AppLanguage.ENGLISH to "Cover Photo", AppLanguage.BENGALI to "কভার ছবি"),
            "id_photo" to mapOf(AppLanguage.ENGLISH to "ID Photo", AppLanguage.BENGALI to "আইডি ছবি"),

            // Status Screens
            "approval_pending" to mapOf(AppLanguage.ENGLISH to "Approval Pending", AppLanguage.BENGALI to "অনুমোদনের অপেক্ষায়"),
            "waiting_admin_approval" to mapOf(AppLanguage.ENGLISH to "Waiting for Mess Admin approval.", AppLanguage.BENGALI to "মেস অ্যাডমিনের অনুমোদনের জন্য অপেক্ষা করা হচ্ছে।"),
            "refresh_status" to mapOf(AppLanguage.ENGLISH to "Refresh Status", AppLanguage.BENGALI to "অবস্থা রিফ্রেশ করুন"),
            "request_declined" to mapOf(AppLanguage.ENGLISH to "Request Declined", AppLanguage.BENGALI to "অনুরোধ বাতিল হয়েছে"),
            "account_suspended" to mapOf(AppLanguage.ENGLISH to "Account Suspended", AppLanguage.BENGALI to "অ্যাকাউন্ট স্থগিত করা হয়েছে"),
            "connection_failed" to mapOf(AppLanguage.ENGLISH to "Connection Failed", AppLanguage.BENGALI to "সংযোগ ব্যর্থ হয়েছে"),

            // Overview & Member Home Stats
            "tab_overview" to mapOf(AppLanguage.ENGLISH to "Overview", AppLanguage.BENGALI to "সারসংক্ষেপ"),
            "total_active_members" to mapOf(AppLanguage.ENGLISH to "Active Members", AppLanguage.BENGALI to "সক্রিয় সদস্য"),
            "pending_requests" to mapOf(AppLanguage.ENGLISH to "Pending Requests", AppLanguage.BENGALI to "অপেক্ষমাণ অনুরোধ"),
            "todays_meals" to mapOf(AppLanguage.ENGLISH to "Today's Meals", AppLanguage.BENGALI to "মোট মিল"),
            "todays_expenses" to mapOf(AppLanguage.ENGLISH to "Total Market", AppLanguage.BENGALI to "মোট বাজার খরচ"),
            "current_meal_rate" to mapOf(AppLanguage.ENGLISH to "Meal Rate", AppLanguage.BENGALI to "মিল রেট"),
            "total_deposits" to mapOf(AppLanguage.ENGLISH to "Total Deposits", AppLanguage.BENGALI to "মোট জমা"),
            "fund_balance" to mapOf(AppLanguage.ENGLISH to "Fund Balance", AppLanguage.BENGALI to "বর্তমান তহবিল"),
            "outstanding_balances" to mapOf(AppLanguage.ENGLISH to "Due Balances", AppLanguage.BENGALI to "মোট বকেয়া"),
            "advance" to mapOf(AppLanguage.ENGLISH to "Advance", AppLanguage.BENGALI to "অগ্রিম"),
            "due" to mapOf(AppLanguage.ENGLISH to "Due", AppLanguage.BENGALI to "বকেয়া"),
            "protein_breakdown" to mapOf(AppLanguage.ENGLISH to "Protein Breakdown", AppLanguage.BENGALI to "প্রোটিন খরচ"),
            "chicken" to mapOf(AppLanguage.ENGLISH to "Chicken", AppLanguage.BENGALI to "মুরগি"),
            "eggs" to mapOf(AppLanguage.ENGLISH to "Eggs", AppLanguage.BENGALI to "ডিম"),
            "recent_activity" to mapOf(AppLanguage.ENGLISH to "Recent Activity", AppLanguage.BENGALI to "সাম্প্রতিক কার্যক্রম"),
            "join_requests_banner" to mapOf(AppLanguage.ENGLISH to "Join Request(s)", AppLanguage.BENGALI to "টি যোগদানের অনুরোধ"),
            "tap_to_review" to mapOf(AppLanguage.ENGLISH to "Tap to review", AppLanguage.BENGALI to "পর্যালোচনা করতে ট্যাপ করুন"),
            "balance" to mapOf(AppLanguage.ENGLISH to "Balance", AppLanguage.BENGALI to "ব্যালেন্স"),
            "my_meals" to mapOf(AppLanguage.ENGLISH to "My Meals", AppLanguage.BENGALI to "আমার মিল"),
            "meal_cost" to mapOf(AppLanguage.ENGLISH to "Meal Cost", AppLanguage.BENGALI to "মিল খরচ"),
            "mess_summary" to mapOf(AppLanguage.ENGLISH to "Mess Summary", AppLanguage.BENGALI to "মেস সারসংক্ষেপ"),
            "total_meals" to mapOf(AppLanguage.ENGLISH to "Total Meals", AppLanguage.BENGALI to "মোট মিল"),
            "leave_mess" to mapOf(AppLanguage.ENGLISH to "Leave Mess", AppLanguage.BENGALI to "মেস ত্যাগ করুন"),
            "send_request" to mapOf(AppLanguage.ENGLISH to "Send Request", AppLanguage.BENGALI to "অনুরোধ পাঠান"),
            "leave_request_confirm" to mapOf(AppLanguage.ENGLISH to "Send leave request? Balance:", AppLanguage.BENGALI to "মেস ত্যাগের অনুরোধ পাঠাবেন? ব্যালেন্স:"),

            // Meals & Meal System
            "breakfast" to mapOf(AppLanguage.ENGLISH to "Breakfast", AppLanguage.BENGALI to "সকালের নাস্তা"),
            "lunch" to mapOf(AppLanguage.ENGLISH to "Lunch", AppLanguage.BENGALI to "দুপুরের খাবার"),
            "dinner" to mapOf(AppLanguage.ENGLISH to "Dinner", AppLanguage.BENGALI to "রাতের খাবার"),
            "custom_meal_default" to mapOf(AppLanguage.ENGLISH to "Extra Meal", AppLanguage.BENGALI to "অতিরিক্ত মিল"),
            "saving" to mapOf(AppLanguage.ENGLISH to "Saving", AppLanguage.BENGALI to "সেভ হচ্ছে"),
            "full_log" to mapOf(AppLanguage.ENGLISH to "Full Log", AppLanguage.BENGALI to "সম্পূর্ণ লগ"),
            "opted_on" to mapOf(AppLanguage.ENGLISH to "ON", AppLanguage.BENGALI to "চালু"),
            "opted_off" to mapOf(AppLanguage.ENGLISH to "OFF", AppLanguage.BENGALI to "বন্ধ"),
            "opted_count" to mapOf(AppLanguage.ENGLISH to "opted", AppLanguage.BENGALI to "জন চালু"),
            "meals_title" to mapOf(AppLanguage.ENGLISH to "Meals", AppLanguage.BENGALI to "মিল হিসাব"),
            "add_meals" to mapOf(AppLanguage.ENGLISH to "Add Meals", AppLanguage.BENGALI to "মিল যোগ করুন"),
            "yesterday" to mapOf(AppLanguage.ENGLISH to "Yesterday", AppLanguage.BENGALI to "গতকাল"),
            "today" to mapOf(AppLanguage.ENGLISH to "Today", AppLanguage.BENGALI to "আজ"),
            "tomorrow" to mapOf(AppLanguage.ENGLISH to "Tomorrow", AppLanguage.BENGALI to "আগামীকাল"),
            "selected_count" to mapOf(AppLanguage.ENGLISH to "Selected", AppLanguage.BENGALI to "টি নির্ধারিত"),
            "mess_list" to mapOf(AppLanguage.ENGLISH to "Mess List", AppLanguage.BENGALI to "মেসের মিল তালিকা"),
            "history" to mapOf(AppLanguage.ENGLISH to "History", AppLanguage.BENGALI to "মিল ইতিহাস"),
            "no_meals_yet" to mapOf(AppLanguage.ENGLISH to "No meals recorded yet.", AppLanguage.BENGALI to "এখনো কোনো মিল রেকর্ড নেই।"),
            "record_daily_meals" to mapOf(AppLanguage.ENGLISH to "Record Daily Meals", AppLanguage.BENGALI to "দৈনিক মিল এন্ট্রি"),
            "save_record" to mapOf(AppLanguage.ENGLISH to "Save Record", AppLanguage.BENGALI to "সংরক্ষণ করুন"),
            "confirm_meal_delete" to mapOf(AppLanguage.ENGLISH to "Confirm Meal Deletion", AppLanguage.BENGALI to "মিল মুছে ফেলা নিশ্চিত করুন"),
            "delete_record" to mapOf(AppLanguage.ENGLISH to "Delete Record", AppLanguage.BENGALI to "মুছে ফেলুন"),
            "meal_system_title" to mapOf(AppLanguage.ENGLISH to "Mess Management", AppLanguage.BENGALI to "মেস ম্যানেজমেন্ট"),
            "meal_system_subtitle" to mapOf(AppLanguage.ENGLISH to "Meals & cycle dates", AppLanguage.BENGALI to "মিল ও মাসের তারিখ"),
            "meals_per_day" to mapOf(AppLanguage.ENGLISH to "Meals Per Day", AppLanguage.BENGALI to "দৈনিক মিলের সংখ্যা"),
            "two_meals" to mapOf(AppLanguage.ENGLISH to "2 Meals", AppLanguage.BENGALI to "২ বেলা"),
            "three_meals" to mapOf(AppLanguage.ENGLISH to "3 Meals", AppLanguage.BENGALI to "৩ বেলা"),
            "four_meals" to mapOf(AppLanguage.ENGLISH to "4 Meals", AppLanguage.BENGALI to "৪ বেলা"),
            "active_meal_slots" to mapOf(AppLanguage.ENGLISH to "Active Meal Slots", AppLanguage.BENGALI to "চালু মিলের সময়সমূহ"),
            "custom_4th_meal_name" to mapOf(AppLanguage.ENGLISH to "4th Meal Name", AppLanguage.BENGALI to "৪র্থ মিলের নাম"),
            "custom_4th_meal_hint" to mapOf(AppLanguage.ENGLISH to "e.g. Snacks / Sehri / Night Meal", AppLanguage.BENGALI to "যেমন: বিকালের নাস্তা / সেহরি"),
            "save_meal_system" to mapOf(AppLanguage.ENGLISH to "Save Mess Settings", AppLanguage.BENGALI to "মেস সেটিংস সংরক্ষণ করুন"),
            "meal_system_saved" to mapOf(AppLanguage.ENGLISH to "Mess management settings updated!", AppLanguage.BENGALI to "মেস ম্যানেজমেন্ট আপডেট হয়েছে!"),

            // Expenses
            "expenses_title" to mapOf(AppLanguage.ENGLISH to "Expenses", AppLanguage.BENGALI to "বাজার খরচ"),
            "add_expense" to mapOf(AppLanguage.ENGLISH to "Add Expense", AppLanguage.BENGALI to "খরচ যোগ করুন"),
            "chicken_expense" to mapOf(AppLanguage.ENGLISH to "Chicken Expense", AppLanguage.BENGALI to "মুরগির খরচ"),
            "egg_expense" to mapOf(AppLanguage.ENGLISH to "Egg Expense", AppLanguage.BENGALI to "ডিমের খরচ"),
            "no_expenses_category" to mapOf(AppLanguage.ENGLISH to "No expenses recorded in this category.", AppLanguage.BENGALI to "এই ক্যাটাগরিতে কোনো খরচ নেই।"),
            "add_market_expense" to mapOf(AppLanguage.ENGLISH to "Add Market Expense", AppLanguage.BENGALI to "বাজার খরচ যোগ করুন"),
            "amount_bdt" to mapOf(AppLanguage.ENGLISH to "Amount (৳)", AppLanguage.BENGALI to "পরিমাণ (৳)"),
            "category" to mapOf(AppLanguage.ENGLISH to "Category", AppLanguage.BENGALI to "ক্যাটাগরি"),
            "items_description" to mapOf(AppLanguage.ENGLISH to "Items Description", AppLanguage.BENGALI to "বাজারের বিবরণ"),
            "date_iso" to mapOf(AppLanguage.ENGLISH to "Date (YYYY-MM-DD)", AppLanguage.BENGALI to "তারিখ (YYYY-MM-DD)"),
            "save_expense" to mapOf(AppLanguage.ENGLISH to "Save Expense", AppLanguage.BENGALI to "খরচ সংরক্ষণ করুন"),
            "delete_expense_title" to mapOf(AppLanguage.ENGLISH to "Delete Expense Record", AppLanguage.BENGALI to "খরচ মুছে ফেলুন"),
            "deletion_reason" to mapOf(AppLanguage.ENGLISH to "Mandatory Deletion Reason", AppLanguage.BENGALI to "মুছে ফেলার কারণ"),

            // Deposits
            "deposits_title" to mapOf(AppLanguage.ENGLISH to "Deposits", AppLanguage.BENGALI to "টাকা জমা"),
            "add_deposit" to mapOf(AppLanguage.ENGLISH to "Add Deposit", AppLanguage.BENGALI to "জমা যোগ করুন"),
            "my_deposits_filter" to mapOf(AppLanguage.ENGLISH to "My Deposits", AppLanguage.BENGALI to "আমার জমা"),
            "all_mess_deposits" to mapOf(AppLanguage.ENGLISH to "All Mess Deposits", AppLanguage.BENGALI to "সবার জমা"),
            "no_deposits_yet" to mapOf(AppLanguage.ENGLISH to "No deposits recorded yet.", AppLanguage.BENGALI to "এখনো কোনো জমা রেকর্ড নেই।"),
            "record_member_deposit" to mapOf(AppLanguage.ENGLISH to "Record Member Deposit", AppLanguage.BENGALI to "সদস্যের জমা এন্ট্রি"),
            "member_label" to mapOf(AppLanguage.ENGLISH to "Member", AppLanguage.BENGALI to "সদস্য"),
            "deposit_amount" to mapOf(AppLanguage.ENGLISH to "Deposit Amount (৳)", AppLanguage.BENGALI to "জমার পরিমাণ (৳)"),
            "description_note" to mapOf(AppLanguage.ENGLISH to "Description / Note", AppLanguage.BENGALI to "বিবরণ / নোট"),
            "trx_reference" to mapOf(AppLanguage.ENGLISH to "Trx ID / Reference (Optional)", AppLanguage.BENGALI to "ট্রানজেকশন আইডি / রেফারেন্স (ঐচ্ছিক)"),
            "save_deposit" to mapOf(AppLanguage.ENGLISH to "Save Deposit", AppLanguage.BENGALI to "জমা সংরক্ষণ করুন"),
            "deposit_history" to mapOf(AppLanguage.ENGLISH to "Deposit History", AppLanguage.BENGALI to "জমার ইতিহাস"),
            "deposit_count_suffix" to mapOf(AppLanguage.ENGLISH to "deposits", AppLanguage.BENGALI to "টি জমা"),
            "deleted_badge" to mapOf(AppLanguage.ENGLISH to "Deleted", AppLanguage.BENGALI to "বাতিলকৃত"),
            "confirm_delete_deposit" to mapOf(AppLanguage.ENGLISH to "Delete Deposit Entry?", AppLanguage.BENGALI to "জমা এন্ট্রি বাতিল করবেন?"),
            "confirm_delete_deposit_desc" to mapOf(AppLanguage.ENGLISH to "Marked deleted and excluded from totals.", AppLanguage.BENGALI to "মুছে ফেলা হিসেবে দেখানো হবে এবং মোট হিসাবে যোগ হবে না।"),
            "deposit_saved" to mapOf(AppLanguage.ENGLISH to "Deposit saved!", AppLanguage.BENGALI to "জমা সংরক্ষণ হয়েছে!"),
            "selected_day_meals" to mapOf(AppLanguage.ENGLISH to "Day Meals", AppLanguage.BENGALI to "দিনের মিল"),
            "monthly_total_meals" to mapOf(AppLanguage.ENGLISH to "All Days", AppLanguage.BENGALI to "সর্বমোট"),

            // Notices
            "notices_title" to mapOf(AppLanguage.ENGLISH to "Notices", AppLanguage.BENGALI to "নোটিশ বোর্ড"),
            "new_notice" to mapOf(AppLanguage.ENGLISH to "New Notice", AppLanguage.BENGALI to "নতুন নোটিশ"),
            "no_notices_yet" to mapOf(AppLanguage.ENGLISH to "No notices posted yet.", AppLanguage.BENGALI to "এখনো কোনো নোটিশ প্রকাশ হয়নি।"),
            "notice_title" to mapOf(AppLanguage.ENGLISH to "Title", AppLanguage.BENGALI to "শিরোনাম"),
            "notice_message" to mapOf(AppLanguage.ENGLISH to "Message", AppLanguage.BENGALI to "বিস্তারিত বার্তা"),
            "pin_to_top" to mapOf(AppLanguage.ENGLISH to "Pin to top", AppLanguage.BENGALI to "উপরে পিন করুন"),
            "publish" to mapOf(AppLanguage.ENGLISH to "Publish", AppLanguage.BENGALI to "প্রকাশ করুন"),

            // Members & Member Profile Detail Modal
            "mess_capacity" to mapOf(AppLanguage.ENGLISH to "Mess Capacity", AppLanguage.BENGALI to "মেসের আসন সংখ্যা"),
            "slots" to mapOf(AppLanguage.ENGLISH to "Slots", AppLanguage.BENGALI to "টি আসন"),
            "active" to mapOf(AppLanguage.ENGLISH to "Active", AppLanguage.BENGALI to "সক্রিয়"),
            "requests" to mapOf(AppLanguage.ENGLISH to "Requests", AppLanguage.BENGALI to "অনুরোধ"),
            "suspended" to mapOf(AppLanguage.ENGLISH to "Suspended", AppLanguage.BENGALI to "স্থগিত"),
            "join_requests" to mapOf(AppLanguage.ENGLISH to "Join Requests", AppLanguage.BENGALI to "যোগদানের অনুরোধ"),
            "none_pending" to mapOf(AppLanguage.ENGLISH to "None pending", AppLanguage.BENGALI to "কোনো অপেক্ষমাণ অনুরোধ নেই"),
            "no_pending_requests" to mapOf(AppLanguage.ENGLISH to "No pending join requests.", AppLanguage.BENGALI to "কোনো অপেক্ষমাণ যোগদানের অনুরোধ নেই।"),
            "no_active_members" to mapOf(AppLanguage.ENGLISH to "No active members yet.", AppLanguage.BENGALI to "কোনো সক্রিয় সদস্য নেই।"),
            "suspended_accounts" to mapOf(AppLanguage.ENGLISH to "Suspended Accounts", AppLanguage.BENGALI to "স্থগিত সদস্যবৃন্দ"),
            "no_suspended_accounts" to mapOf(AppLanguage.ENGLISH to "No suspended member accounts.", AppLanguage.BENGALI to "কোনো স্থগিত সদস্য নেই।"),
            "approve" to mapOf(AppLanguage.ENGLISH to "Approve", AppLanguage.BENGALI to "অনুমোদন"),
            "reject" to mapOf(AppLanguage.ENGLISH to "Reject", AppLanguage.BENGALI to "বাতিল"),
            "reactivate" to mapOf(AppLanguage.ENGLISH to "Reactivate", AppLanguage.BENGALI to "পুনরায় চালু"),
            "suspend" to mapOf(AppLanguage.ENGLISH to "Suspend", AppLanguage.BENGALI to "স্থগিত করুন"),
            "member_details" to mapOf(AppLanguage.ENGLISH to "Member Details", AppLanguage.BENGALI to "সদস্যের বিস্তারিত তথ্য"),
            "download_photo" to mapOf(AppLanguage.ENGLISH to "Download Photo", AppLanguage.BENGALI to "ছবি ডাউনলোড করুন"),
            "downloading" to mapOf(AppLanguage.ENGLISH to "Saving...", AppLanguage.BENGALI to "সেভ হচ্ছে..."),
            "photo_saved" to mapOf(AppLanguage.ENGLISH to "Photo saved to Downloads", AppLanguage.BENGALI to "ছবি ডাউনলোড ফোল্ডারে সেভ হয়েছে"),
            "no_photo_available" to mapOf(AppLanguage.ENGLISH to "No photo uploaded yet", AppLanguage.BENGALI to "কোনো ছবি আপলোড করা হয়নি"),
            "joined_on" to mapOf(AppLanguage.ENGLISH to "Joined", AppLanguage.BENGALI to "যোগদানের তারিখ"),
            "phone" to mapOf(AppLanguage.ENGLISH to "Phone", AppLanguage.BENGALI to "মোবাইল"),
            "email" to mapOf(AppLanguage.ENGLISH to "Gmail", AppLanguage.BENGALI to "জিমেইল"),
            "address" to mapOf(AppLanguage.ENGLISH to "Address", AppLanguage.BENGALI to "ঠিকানা"),
            "role_label" to mapOf(AppLanguage.ENGLISH to "Role", AppLanguage.BENGALI to "পদবি"),
            "status_label" to mapOf(AppLanguage.ENGLISH to "Status", AppLanguage.BENGALI to "অবস্থা"),

            // Ledger & PDF
            "ledger_mess" to mapOf(AppLanguage.ENGLISH to "Mess", AppLanguage.BENGALI to "মেস"),
            "ledger_personal" to mapOf(AppLanguage.ENGLISH to "Personal", AppLanguage.BENGALI to "ব্যক্তিগত"),
            "summary" to mapOf(AppLanguage.ENGLISH to "Summary", AppLanguage.BENGALI to "সারসংক্ষেপ"),
            "my_summary" to mapOf(AppLanguage.ENGLISH to "My Summary", AppLanguage.BENGALI to "আমার সারসংক্ষেপ"),
            "total_expenses" to mapOf(AppLanguage.ENGLISH to "Total Expenses", AppLanguage.BENGALI to "মোট বাজার খরচ"),
            "opening_fund" to mapOf(AppLanguage.ENGLISH to "Opening Fund", AppLanguage.BENGALI to "শুরুর তহবিল"),
            "member_balances" to mapOf(AppLanguage.ENGLISH to "Member Balances", AppLanguage.BENGALI to "সদস্যদের হিসাব"),
            "download_mess_pdf" to mapOf(AppLanguage.ENGLISH to "Download Mess PDF", AppLanguage.BENGALI to "মেসের পিডিএফ ডাউনলোড"),
            "download_personal_pdf" to mapOf(AppLanguage.ENGLISH to "Download Personal PDF", AppLanguage.BENGALI to "ব্যক্তিগত পিডিএফ ডাউনলোড"),
            "pdf_saved" to mapOf(AppLanguage.ENGLISH to "PDF saved to Downloads", AppLanguage.BENGALI to "পিডিএফ ডাউনলোড ফোল্ডারে সেভ হয়েছে"),
            "generating_pdf" to mapOf(AppLanguage.ENGLISH to "Generating PDF...", AppLanguage.BENGALI to "পিডিএফ তৈরি হচ্ছে..."),

            // Settings & Admin Maintain
            "mess_key" to mapOf(AppLanguage.ENGLISH to "Mess Key", AppLanguage.BENGALI to "মেস কি"),
            "secret_key" to mapOf(AppLanguage.ENGLISH to "Secret Key", AppLanguage.BENGALI to "সিক্রেট কি"),
            "open" to mapOf(AppLanguage.ENGLISH to "Open", AppLanguage.BENGALI to "চালু"),
            "paused" to mapOf(AppLanguage.ENGLISH to "Paused", AppLanguage.BENGALI to "বন্ধ"),
            "rotate" to mapOf(AppLanguage.ENGLISH to "Rotate", AppLanguage.BENGALI to "নতুন কি"),
            "rotate_key_question" to mapOf(AppLanguage.ENGLISH to "Rotate Secret Key?", AppLanguage.BENGALI to "নতুন সিক্রেট কি তৈরি করবেন?"),
            "rotate_key_desc" to mapOf(AppLanguage.ENGLISH to "Old key stops working for new join requests.", AppLanguage.BENGALI to "পুরোনো কি আর নতুন সদস্যদের জন্য কাজ করবে না।"),
            "admin_maintain" to mapOf(AppLanguage.ENGLISH to "Admin Maintain", AppLanguage.BENGALI to "অ্যাডমিন পরিচালনা"),
            "admin_maintain_sub" to mapOf(AppLanguage.ENGLISH to "Roles & ownership", AppLanguage.BENGALI to "পদবি ও দায়িত্ব"),
            "co_admins_count" to mapOf(AppLanguage.ENGLISH to "Admins & Cashier Roles", AppLanguage.BENGALI to "অ্যাডমিন ও ক্যাশিয়ার ভূমিকা"),
            "make_primary_admin" to mapOf(AppLanguage.ENGLISH to "Make Primary Admin", AppLanguage.BENGALI to "প্রধান অ্যাডমিন বানান"),
            "transfer_ownership_title" to mapOf(AppLanguage.ENGLISH to "Transfer Admin Ownership?", AppLanguage.BENGALI to "অ্যাডমিন ক্ষমতা হস্তান্তর করবেন?"),
            "transfer_ownership_desc" to mapOf(AppLanguage.ENGLISH to "will become the primary Mess Admin.", AppLanguage.BENGALI to "প্রধান মেস অ্যাডমিন হবেন।"),
            "primary_owner_tag" to mapOf(AppLanguage.ENGLISH to "Primary Admin", AppLanguage.BENGALI to "প্রধান অ্যাডমিন"),
            "no_other_active_members" to mapOf(AppLanguage.ENGLISH to "No other active members.", AppLanguage.BENGALI to "অন্য কোনো সক্রিয় সদস্য নেই।"),
            "role_updated" to mapOf(AppLanguage.ENGLISH to "Member role updated!", AppLanguage.BENGALI to "সদস্যের পদবি আপডেট হয়েছে!"),
            "ownership_transferred" to mapOf(AppLanguage.ENGLISH to "Admin ownership transferred!", AppLanguage.BENGALI to "অ্যাডমিন দায়িত্ব সফলভাবে হস্তান্তর হয়েছে!"),
            "mess_info" to mapOf(AppLanguage.ENGLISH to "Mess Info", AppLanguage.BENGALI to "মেসের তথ্য"),

            // Profile Edit Screen
            "change_profile_photo" to mapOf(AppLanguage.ENGLISH to "Change Profile Photo", AppLanguage.BENGALI to "প্রোফাইল ছবি পরিবর্তন"),
            "change_cover_photo" to mapOf(AppLanguage.ENGLISH to "Change Cover Photo", AppLanguage.BENGALI to "কভার ছবি পরিবর্তন"),
            "save_profile_changes" to mapOf(AppLanguage.ENGLISH to "Save Profile Changes", AppLanguage.BENGALI to "প্রোফাইল সংরক্ষণ করুন"),
            "saving_changes" to mapOf(AppLanguage.ENGLISH to "Saving Changes...", AppLanguage.BENGALI to "সংরক্ষণ হচ্ছে..."),
            "account_section" to mapOf(AppLanguage.ENGLISH to "Account", AppLanguage.BENGALI to "অ্যাকাউন্ট"),
            "security_section" to mapOf(AppLanguage.ENGLISH to "Security", AppLanguage.BENGALI to "নিরাপত্তা"),
            "change_password" to mapOf(AppLanguage.ENGLISH to "Change Password", AppLanguage.BENGALI to "পাসওয়ার্ড পরিবর্তন"),
            "set_password" to mapOf(AppLanguage.ENGLISH to "Set Password", AppLanguage.BENGALI to "পাসওয়ার্ড সেট করুন"),
            "update_login_password" to mapOf(AppLanguage.ENGLISH to "Update Login Password", AppLanguage.BENGALI to "লগইন পাসওয়ার্ড আপডেট"),
            "set_login_password" to mapOf(AppLanguage.ENGLISH to "Set Login Password", AppLanguage.BENGALI to "লগইন পাসওয়ার্ড সেট"),
            "new_password" to mapOf(AppLanguage.ENGLISH to "New Password", AppLanguage.BENGALI to "নতুন পাসওয়ার্ড"),
            "confirm_password" to mapOf(AppLanguage.ENGLISH to "Confirm Password", AppLanguage.BENGALI to "পাসওয়ার্ড নিশ্চিত করুন"),
            "min_6_chars" to mapOf(AppLanguage.ENGLISH to "Minimum 6 characters", AppLanguage.BENGALI to "কমপক্ষে ৬ অক্ষর"),
            "save_password" to mapOf(AppLanguage.ENGLISH to "Save Password", AppLanguage.BENGALI to "পাসওয়ার্ড সেভ করুন"),
            "edit_cover" to mapOf(AppLanguage.ENGLISH to "Edit Cover", AppLanguage.BENGALI to "কভার পরিবর্তন"),
            "change_cover" to mapOf(AppLanguage.ENGLISH to "Change Cover", AppLanguage.BENGALI to "কভার বদলান"),
            "no_cover_photo" to mapOf(AppLanguage.ENGLISH to "No Cover Photo", AppLanguage.BENGALI to "কভার ছবি নেই"),
            "profile_section" to mapOf(AppLanguage.ENGLISH to "Profile", AppLanguage.BENGALI to "প্রোফাইল"),
            "not_linked" to mapOf(AppLanguage.ENGLISH to "Not linked", AppLanguage.BENGALI to "যুক্ত নয়"),
            "configured" to mapOf(AppLanguage.ENGLISH to "Configured", AppLanguage.BENGALI to "সেট করা আছে"),
            "not_set" to mapOf(AppLanguage.ENGLISH to "Not set", AppLanguage.BENGALI to "সেট করা নেই"),
            "total_label" to mapOf(AppLanguage.ENGLISH to "Total", AppLanguage.BENGALI to "মোট"),
            "select_member" to mapOf(AppLanguage.ENGLISH to "Select Member", AppLanguage.BENGALI to "সদস্য নির্বাচন"),
            "by_label" to mapOf(AppLanguage.ENGLISH to "By", AppLanguage.BENGALI to "এন্ট্রি:"),
            "ref_label" to mapOf(AppLanguage.ENGLISH to "Ref", AppLanguage.BENGALI to "রেফ"),
            "create_mess_short" to mapOf(AppLanguage.ENGLISH to "Create Mess", AppLanguage.BENGALI to "মেস তৈরি"),
            "continue_as" to mapOf(AppLanguage.ENGLISH to "Continue as", AppLanguage.BENGALI to "এগিয়ে যান:"),
            "profile_attached" to mapOf(AppLanguage.ENGLISH to "Profile Attached", AppLanguage.BENGALI to "প্রোফাইল ছবি যুক্ত"),
            "cover_attached" to mapOf(AppLanguage.ENGLISH to "Cover Attached", AppLanguage.BENGALI to "ছবি যুক্ত হয়েছে"),
            "breakfast_short" to mapOf(AppLanguage.ENGLISH to "Brk", AppLanguage.BENGALI to "সকাল"),
            "lunch_short" to mapOf(AppLanguage.ENGLISH to "Lun", AppLanguage.BENGALI to "দুপুর"),
            "dinner_short" to mapOf(AppLanguage.ENGLISH to "Din", AppLanguage.BENGALI to "রাত"),
            "monthly_meal_register" to mapOf(AppLanguage.ENGLISH to "Monthly Log", AppLanguage.BENGALI to "মাসিক হিসাব"),
            "monthly_meal_sheet_title" to mapOf(AppLanguage.ENGLISH to "Monthly Meal Sheet", AppLanguage.BENGALI to "মাসিক মিল তালিকা"),
            "notification_recipients" to mapOf(AppLanguage.ENGLISH to "Send Real-Time Notification To", AppLanguage.BENGALI to "রিয়েল-টাইম নোটিফিকেশন পাঠান"),
            "notify_members_only" to mapOf(AppLanguage.ENGLISH to "Mess Members Only", AppLanguage.BENGALI to "শুধু মেস সদস্যদের ফোনে"),
            "notify_everyone_including_me" to mapOf(AppLanguage.ENGLISH to "Everyone (Include My Phone)", AppLanguage.BENGALI to "সবাইকে (আমার ফোনসহ)"),
            "days_label" to mapOf(AppLanguage.ENGLISH to "days", AppLanguage.BENGALI to "দিন"),
            "mess_period_title" to mapOf(AppLanguage.ENGLISH to "Mess Month Schedule", AppLanguage.BENGALI to "মিল চলার সময়সীমা (মাস ও তারিখ)"),
            "cycle_from_label" to mapOf(AppLanguage.ENGLISH to "From Date", AppLanguage.BENGALI to "শুরুর তারিখ"),
            "cycle_to_label" to mapOf(AppLanguage.ENGLISH to "To Date", AppLanguage.BENGALI to "শেষের তারিখ"),
            "cycle_full_month_btn" to mapOf(AppLanguage.ENGLISH to "1st – End", AppLanguage.BENGALI to "১ – শেষ"),
            "cycle_invalid_range_error" to mapOf(AppLanguage.ENGLISH to "End date must be on or after start date.", AppLanguage.BENGALI to "শেষের তারিখ অবশ্যই শুরুর তারিখের সমান বা পরের হতে হবে।"),
            "select_month_cycle" to mapOf(AppLanguage.ENGLISH to "Select Month / Period", AppLanguage.BENGALI to "মাস / মেয়াদ নির্বাচন করুন"),
            "current_cycle_badge" to mapOf(AppLanguage.ENGLISH to "Current", AppLanguage.BENGALI to "চলতি"),
            "cycle_active_period" to mapOf(AppLanguage.ENGLISH to "Active Cycle", AppLanguage.BENGALI to "চলমান মেয়াদ"),
            "ledger_records_label" to mapOf(AppLanguage.ENGLISH to "records", AppLanguage.BENGALI to "টি এন্ট্রি"),
            "cycle_not_started_yet" to mapOf(AppLanguage.ENGLISH to "This mess cycle has not started yet.", AppLanguage.BENGALI to "এই মেস মেয়াদ এখনো শুরু হয়নি।"),
            "meal_mode_daily" to mapOf(AppLanguage.ENGLISH to "Daily", AppLanguage.BENGALI to "দৈনিক"),
            "meal_mode_history" to mapOf(AppLanguage.ENGLISH to "My History", AppLanguage.BENGALI to "আমার ইতিহাস"),
            "my_meal_history_title" to mapOf(AppLanguage.ENGLISH to "My Meal History", AppLanguage.BENGALI to "আমার মিল ইতিহাস"),
            "meal_history_subtitle" to mapOf(AppLanguage.ENGLISH to "Monthly timeline", AppLanguage.BENGALI to "মাসিক তালিকা"),
            "view_timeline" to mapOf(AppLanguage.ENGLISH to "Timeline", AppLanguage.BENGALI to "টাইমলাইন"),
            "status_recorded" to mapOf(AppLanguage.ENGLISH to "Recorded", AppLanguage.BENGALI to "হিসাবভুক্ত"),
            "status_no_meal" to mapOf(AppLanguage.ENGLISH to "No Meal", AppLanguage.BENGALI to "মিল বন্ধ"),
            "status_pending_today" to mapOf(AppLanguage.ENGLISH to "Today", AppLanguage.BENGALI to "আজ"),
            "market_expenses_list" to mapOf(AppLanguage.ENGLISH to "Market Expenses", AppLanguage.BENGALI to "বাজার খরচের তালিকা"),
            "meal_mode_ledger" to mapOf(AppLanguage.ENGLISH to "Ledger", AppLanguage.BENGALI to "হিসাব"),
            "member_self_meal_title" to mapOf(AppLanguage.ENGLISH to "Member Self Meal Entry", AppLanguage.BENGALI to "সদস্যদের নিজের মিল এন্ট্রি"),
            "member_self_meal_on_desc" to mapOf(AppLanguage.ENGLISH to "Allowed", AppLanguage.BENGALI to "চালু আছে"),
            "member_self_meal_off_desc" to mapOf(AppLanguage.ENGLISH to "Admin only", AppLanguage.BENGALI to "শুধু অ্যাডমিন"),
            "member_self_meal_locked_banner" to mapOf(AppLanguage.ENGLISH to "Admin manages meals", AppLanguage.BENGALI to "শুধু অ্যাডমিন মিল এন্ট্রি করবেন"),
            "view_profile_photo" to mapOf(AppLanguage.ENGLISH to "Profile & Photo", AppLanguage.BENGALI to "প্রোফাইল ও ছবি"),
            "tap_photo_fullscreen" to mapOf(AppLanguage.ENGLISH to "Tap photo", AppLanguage.BENGALI to "ছবি দেখুন"),
            "to_receive" to mapOf(AppLanguage.ENGLISH to "To Receive", AppLanguage.BENGALI to "প্রাপ্য"),
            "to_receive_hint" to mapOf(AppLanguage.ENGLISH to "Get back", AppLanguage.BENGALI to "ফেরত"),
            "due_payable_hint" to mapOf(AppLanguage.ENGLISH to "Payable", AppLanguage.BENGALI to "দিতে হবে"),

            // Meal Requests & Admin Request Hub
            "tab_requests" to mapOf(AppLanguage.ENGLISH to "Requests", AppLanguage.BENGALI to "অনুরোধ"),
            "request_member" to mapOf(AppLanguage.ENGLISH to "Member Request", AppLanguage.BENGALI to "মেম্বার অনুরোধ"),
            "request_meal" to mapOf(AppLanguage.ENGLISH to "Meal Request", AppLanguage.BENGALI to "মিল অনুরোধ"),
            "request_leave" to mapOf(AppLanguage.ENGLISH to "Leave Request", AppLanguage.BENGALI to "বিদায় অনুরোধ"),
            "meal_off_request" to mapOf(AppLanguage.ENGLISH to "Meal Request", AppLanguage.BENGALI to "মিল অনুরোধ"),
            "meal_off_requests" to mapOf(AppLanguage.ENGLISH to "Meal Requests", AppLanguage.BENGALI to "মিল অনুরোধসমূহ"),
            "send_meal_off_request" to mapOf(AppLanguage.ENGLISH to "Submit Meal Request", AppLanguage.BENGALI to "মিল অনুরোধ পাঠান"),
            "request_dates" to mapOf(AppLanguage.ENGLISH to "Off or extra meals per day", AppLanguage.BENGALI to "দিনভিত্তিক মিল বন্ধ বা অতিরিক্ত মিল"),
            "from_date" to mapOf(AppLanguage.ENGLISH to "From Date", AppLanguage.BENGALI to "শুরুর তারিখ"),
            "to_date" to mapOf(AppLanguage.ENGLISH to "To Date", AppLanguage.BENGALI to "শেষের তারিখ"),
            "all_meals" to mapOf(AppLanguage.ENGLISH to "All Meals", AppLanguage.BENGALI to "সব মিল"),
            "specific_meals" to mapOf(AppLanguage.ENGLISH to "Specific Meals", AppLanguage.BENGALI to "নির্দিষ্ট মিল"),
            "reason_optional" to mapOf(AppLanguage.ENGLISH to "Note (Optional)", AppLanguage.BENGALI to "মন্তব্য (ঐচ্ছিক)"),
            "my_meal_off_requests" to mapOf(AppLanguage.ENGLISH to "My Meal Requests", AppLanguage.BENGALI to "আমার মিল অনুরোধ"),
            "pending_meal_off_banner" to mapOf(AppLanguage.ENGLISH to "Meal Request(s)", AppLanguage.BENGALI to "টি মিল অনুরোধ"),
            "pending_leave_banner" to mapOf(AppLanguage.ENGLISH to "Leave Request(s)", AppLanguage.BENGALI to "টি বিদায় অনুরোধ"),
            "meal_off_approved_badge" to mapOf(AppLanguage.ENGLISH to "Approved", AppLanguage.BENGALI to "অনুমোদিত"),
            "meal_off_rejected_badge" to mapOf(AppLanguage.ENGLISH to "Rejected", AppLanguage.BENGALI to "বাতিল"),
            "meal_off_pending_badge" to mapOf(AppLanguage.ENGLISH to "Pending", AppLanguage.BENGALI to "অপেক্ষমাণ"),
            "meal_off_submitted" to mapOf(AppLanguage.ENGLISH to "Meal request sent to Admin!", AppLanguage.BENGALI to "মিল অনুরোধ অ্যাডমিনের কাছে পাঠানো হয়েছে!"),
            "meal_off_locked_notice" to mapOf(AppLanguage.ENGLISH to "Approved Meal Off", AppLanguage.BENGALI to "অনুমোদিত মিল বন্ধ"),
            "reject_reason_hint" to mapOf(AppLanguage.ENGLISH to "Reason (Optional)", AppLanguage.BENGALI to "কারণ (ঐচ্ছিক)"),
            "no_meal_off_requests" to mapOf(AppLanguage.ENGLISH to "No meal requests yet.", AppLanguage.BENGALI to "এখনো কোনো মিল অনুরোধ নেই।"),
            "no_meal_requests_pending" to mapOf(AppLanguage.ENGLISH to "No meal requests.", AppLanguage.BENGALI to "কোনো মিল অনুরোধ নেই।"),
            "no_leave_requests" to mapOf(AppLanguage.ENGLISH to "No leave requests.", AppLanguage.BENGALI to "কোনো বিদায় অনুরোধ নেই।"),
            "leave_request_sent" to mapOf(AppLanguage.ENGLISH to "Leave request sent to Admin!", AppLanguage.BENGALI to "বিদায় অনুরোধ অ্যাডমিনের কাছে পাঠানো হয়েছে!"),
            "leave_pending_badge" to mapOf(AppLanguage.ENGLISH to "Leave Pending", AppLanguage.BENGALI to "বিদায় অনুরোধ অপেক্ষমাণ"),
            "meal_extra_badge" to mapOf(AppLanguage.ENGLISH to "Extra", AppLanguage.BENGALI to "অতিরিক্ত"),
            "meal_off_type_badge" to mapOf(AppLanguage.ENGLISH to "Off", AppLanguage.BENGALI to "বন্ধ"),
            "meal_mixed_badge" to mapOf(AppLanguage.ENGLISH to "Custom", AppLanguage.BENGALI to "মিশ্র"),
            "all_off" to mapOf(AppLanguage.ENGLISH to "All Off (0)", AppLanguage.BENGALI to "সব বন্ধ (০)"),
            "regular_1" to mapOf(AppLanguage.ENGLISH to "Regular (1)", AppLanguage.BENGALI to "স্বাভাবিক (১)"),
            "extra_2" to mapOf(AppLanguage.ENGLISH to "Extra (2)", AppLanguage.BENGALI to "অতিরিক্ত (২)"),
            "select_days_label" to mapOf(AppLanguage.ENGLISH to "Select Days", AppLanguage.BENGALI to "দিন নির্বাচন"),
            "custom_range" to mapOf(AppLanguage.ENGLISH to "Range", AppLanguage.BENGALI to "তারিখ সীমা"),
            "quick_apply" to mapOf(AppLanguage.ENGLISH to "Quick Set", AppLanguage.BENGALI to "দ্রুত সেট"),
            "reviewed_history" to mapOf(AppLanguage.ENGLISH to "Reviewed", AppLanguage.BENGALI to "সম্পন্ন অনুরোধ"),

            // 1-Tap Bulk Meal Controls & Home Quick Actions
            "turn_all_on" to mapOf(AppLanguage.ENGLISH to "Turn All ON", AppLanguage.BENGALI to "সব অন করুন"),
            "turn_all_off" to mapOf(AppLanguage.ENGLISH to "All OFF", AppLanguage.BENGALI to "সব অফ"),
            "all_meals_turned_on" to mapOf(AppLanguage.ENGLISH to "Regular meals turned ON!", AppLanguage.BENGALI to "নিয়মিত মিল চালু হয়েছে!"),
            "all_meals_already_on" to mapOf(AppLanguage.ENGLISH to "All eligible meals are already ON", AppLanguage.BENGALI to "সবার মিল আগেই চালু আছে"),
            "all_meals_turned_off" to mapOf(AppLanguage.ENGLISH to "All meals turned OFF for this day", AppLanguage.BENGALI to "এই দিনের সব মিল বন্ধ করা হয়েছে"),
            "confirm_all_meals_off_title" to mapOf(AppLanguage.ENGLISH to "Turn All Meals OFF?", AppLanguage.BENGALI to "সবার মিল বন্ধ করবেন?"),
            "confirm_all_meals_off_desc" to mapOf(AppLanguage.ENGLISH to "This sets all members' meals to 0 for the selected day.", AppLanguage.BENGALI to "নির্বাচিত দিনের জন্য সকল সদস্যের মিল ০ হয়ে যাবে।"),
            "quick_actions" to mapOf(AppLanguage.ENGLISH to "Quick Actions", AppLanguage.BENGALI to "কুইক অ্যাকশন"),
            "quick_todays_meal" to mapOf(AppLanguage.ENGLISH to "Today's Meal", AppLanguage.BENGALI to "আজকের মিল"),

            // Top Notifications, Validation & Date Picker Labels
            "deposit_deleted" to mapOf(AppLanguage.ENGLISH to "Deposit entry removed.", AppLanguage.BENGALI to "জমা এন্ট্রি বাতিল হয়েছে।"),
            "expense_saved" to mapOf(AppLanguage.ENGLISH to "Market expense saved!", AppLanguage.BENGALI to "বাজার খরচ সংরক্ষণ হয়েছে!"),
            "expense_deleted" to mapOf(AppLanguage.ENGLISH to "Expense removed.", AppLanguage.BENGALI to "খরচ মুছে ফেলা হয়েছে।"),
            "notice_published" to mapOf(AppLanguage.ENGLISH to "Notice published!", AppLanguage.BENGALI to "নোটিশ প্রকাশিত হয়েছে!"),
            "meal_saved" to mapOf(AppLanguage.ENGLISH to "Meal record saved!", AppLanguage.BENGALI to "মিল রেকর্ড সংরক্ষণ হয়েছে!"),
            "meal_deleted" to mapOf(AppLanguage.ENGLISH to "Meal record removed.", AppLanguage.BENGALI to "মিল রেকর্ড মুছে ফেলা হয়েছে।"),
            "member_updated" to mapOf(AppLanguage.ENGLISH to "Member status updated!", AppLanguage.BENGALI to "সদস্যের অবস্থা আপডেট হয়েছে!"),
            "secret_key_rotated" to mapOf(AppLanguage.ENGLISH to "New mess secret key generated!", AppLanguage.BENGALI to "নতুন মেস সিক্রেট কি তৈরি হয়েছে!"),
            "joining_open" to mapOf(AppLanguage.ENGLISH to "Join requests are now open.", AppLanguage.BENGALI to "যোগদানের অনুরোধ চালু করা হয়েছে।"),
            "joining_paused" to mapOf(AppLanguage.ENGLISH to "Join requests paused.", AppLanguage.BENGALI to "যোগদানের অনুরোধ বন্ধ করা হয়েছে।"),
            "copied_to_clipboard" to mapOf(AppLanguage.ENGLISH to "Copied to clipboard", AppLanguage.BENGALI to "ক্লিপবোর্ডে কপি হয়েছে"),
            "error_invalid_amount" to mapOf(AppLanguage.ENGLISH to "Please enter a valid amount greater than 0.", AppLanguage.BENGALI to "অনুগ্রহ করে ০-এর বেশি সঠিক পরিমাণ লিখুন।"),
            "error_enter_description" to mapOf(AppLanguage.ENGLISH to "Please enter an expense description.", AppLanguage.BENGALI to "অনুগ্রহ করে বাজারের বিবরণ লিখুন।"),
            "error_enter_notice" to mapOf(AppLanguage.ENGLISH to "Please enter both a title and message.", AppLanguage.BENGALI to "শিরোনাম ও বিস্তারিত বার্তা উভয়ই লিখুন।"),
            "error_invalid_date" to mapOf(AppLanguage.ENGLISH to "Please pick a valid date (YYYY-MM-DD).", AppLanguage.BENGALI to "সঠিক তারিখ নির্বাচন করুন।"),
            "date_outside_cycle_warning" to mapOf(AppLanguage.ENGLISH to "This date falls outside the current cycle, so it will show under that month's cycle.", AppLanguage.BENGALI to "এই তারিখটি চলতি মেয়াদের বাইরে, তাই এটি ওই মাসের হিসাবে যুক্ত হবে।"),
            "pick_date" to mapOf(AppLanguage.ENGLISH to "Select Date", AppLanguage.BENGALI to "তারিখ নির্বাচন"),
            "saving_dots" to mapOf(AppLanguage.ENGLISH to "Saving...", AppLanguage.BENGALI to "সংরক্ষণ হচ্ছে..."),

            // Manual / Offline Member Management
            "add_member_btn" to mapOf(AppLanguage.ENGLISH to "Add Member", AppLanguage.BENGALI to "সদস্য যোগ"),
            "add_manual_member_title" to mapOf(AppLanguage.ENGLISH to "Add Member", AppLanguage.BENGALI to "নতুন সদস্য যোগ"),
            "edit_member_title" to mapOf(AppLanguage.ENGLISH to "Edit Member", AppLanguage.BENGALI to "তথ্য পরিবর্তন"),
            "edit_btn" to mapOf(AppLanguage.ENGLISH to "Edit", AppLanguage.BENGALI to "এডিট"),
            "offline_member_badge" to mapOf(AppLanguage.ENGLISH to "No App", AppLanguage.BENGALI to "অফলাইন"),
            "no_email_label" to mapOf(AppLanguage.ENGLISH to "No Gmail", AppLanguage.BENGALI to "জিমেইল নেই"),
            "opening_deposit_optional" to mapOf(AppLanguage.ENGLISH to "Opening Deposit (৳, Optional)", AppLanguage.BENGALI to "শুরুর জমা (৳, ঐচ্ছিক)"),
            "member_added_msg" to mapOf(AppLanguage.ENGLISH to "Member added!", AppLanguage.BENGALI to "সদস্য যুক্ত হয়েছে!"),
            "member_updated_msg" to mapOf(AppLanguage.ENGLISH to "Member updated!", AppLanguage.BENGALI to "তথ্য আপডেট হয়েছে!"),
            "error_enter_name" to mapOf(AppLanguage.ENGLISH to "Enter member name.", AppLanguage.BENGALI to "সদস্যের নাম লিখুন।"),

            // Bazar Duty Roster
            "bazar_duty_title" to mapOf(AppLanguage.ENGLISH to "Bazar Duty", AppLanguage.BENGALI to "বাজারের পালা"),
            "bazar_manage" to mapOf(AppLanguage.ENGLISH to "Manage", AppLanguage.BENGALI to "সেট করুন"),
            "bazar_auto_7d" to mapOf(AppLanguage.ENGLISH to "Auto 7 Days", AppLanguage.BENGALI to "৭ দিন অটো"),
            "bazar_done" to mapOf(AppLanguage.ENGLISH to "Done", AppLanguage.BENGALI to "সম্পন্ন"),
            "bazar_pending" to mapOf(AppLanguage.ENGLISH to "Pending", AppLanguage.BENGALI to "বাকি"),
            "bazar_unassigned" to mapOf(AppLanguage.ENGLISH to "Unassigned", AppLanguage.BENGALI to "নির্ধারিত নয়"),
            "bazar_assigned_saved" to mapOf(AppLanguage.ENGLISH to "Bazar duty saved!", AppLanguage.BENGALI to "বাজারের পালা সেভ হয়েছে!"),
            "bazar_auto_assigned" to mapOf(AppLanguage.ENGLISH to "7-day roster updated!", AppLanguage.BENGALI to "৭ দিনের তালিকা তৈরি হয়েছে!"),
            "bazar_assign_date" to mapOf(AppLanguage.ENGLISH to "Date", AppLanguage.BENGALI to "তারিখ"),
            "bazar_note_optional" to mapOf(AppLanguage.ENGLISH to "Note (Optional)", AppLanguage.BENGALI to "নোট (ঐচ্ছিক)"),
            "bazar_remove_duty" to mapOf(AppLanguage.ENGLISH to "Clear", AppLanguage.BENGALI to "মুছুন"),

            // Cook Headcount & Share Text
            "cook_headcount_title" to mapOf(AppLanguage.ENGLISH to "Meal Count", AppLanguage.BENGALI to "মোট মিল সংখ্যা"),
            "share_text" to mapOf(AppLanguage.ENGLISH to "Share", AppLanguage.BENGALI to "শেয়ার"),

            // Meal Cut-off Time
            "meal_cutoff_title" to mapOf(AppLanguage.ENGLISH to "Meal Cut-off Time", AppLanguage.BENGALI to "মিল বন্ধের সময়"),
            "meal_cutoff_on" to mapOf(AppLanguage.ENGLISH to "Locked after cutoff", AppLanguage.BENGALI to "সময়ের পর বন্ধ"),
            "meal_cutoff_off" to mapOf(AppLanguage.ENGLISH to "Open anytime", AppLanguage.BENGALI to "যেকোনো সময় চালু"),
            "cutoff_locked_badge" to mapOf(AppLanguage.ENGLISH to "Closed", AppLanguage.BENGALI to "সময় শেষ"),

            // Low Fund Alert
            "low_fund_alert_title" to mapOf(AppLanguage.ENGLISH to "Low Fund Alert", AppLanguage.BENGALI to "তহবিল সতর্কতা"),
            "low_fund_on" to mapOf(AppLanguage.ENGLISH to "Show alert on Home", AppLanguage.BENGALI to "হোমে সতর্কতা দেখাবে"),
            "low_fund_off" to mapOf(AppLanguage.ENGLISH to "Alert off", AppLanguage.BENGALI to "সতর্কতা বন্ধ"),
            "low_fund_threshold_label" to mapOf(AppLanguage.ENGLISH to "Minimum Fund (৳)", AppLanguage.BENGALI to "সর্বনিম্ন তহবিল (৳)"),
            "low_fund_warning_banner" to mapOf(AppLanguage.ENGLISH to "Low Fund", AppLanguage.BENGALI to "তহবিল কম"),

            // Month Closing & Carry Forward
            "close_month_title" to mapOf(AppLanguage.ENGLISH to "Close Month & Carry Forward", AppLanguage.BENGALI to "মাস ক্লোজ ও ব্যালেন্স ট্রান্সফার"),
            "close_month_btn" to mapOf(AppLanguage.ENGLISH to "Close Month", AppLanguage.BENGALI to "মাস ক্লোজ করুন"),
            "close_month_confirm" to mapOf(AppLanguage.ENGLISH to "Confirm Close", AppLanguage.BENGALI to "নিশ্চিত করুন"),
            "next_cycle_label" to mapOf(AppLanguage.ENGLISH to "Next Cycle", AppLanguage.BENGALI to "পরবর্তী মেয়াদ"),
            "ending_fund_label" to mapOf(AppLanguage.ENGLISH to "Ending Fund", AppLanguage.BENGALI to "শেষ তহবিল"),
            "carried_forward" to mapOf(AppLanguage.ENGLISH to "Carried Forward", AppLanguage.BENGALI to "পূর্বের ব্যালেন্স"),
            "close_month_success" to mapOf(AppLanguage.ENGLISH to "Month closed!", AppLanguage.BENGALI to "মাস ক্লোজ সম্পন্ন!")
        )
    }
}

val LocalLanguage = compositionLocalOf { LanguageState() }

@Composable
fun str(key: String): String {
    return LocalLanguage.current.t(key)
}

@Composable
fun isBengali(): Boolean {
    return LocalLanguage.current.currentLanguage == AppLanguage.BENGALI
}
