package com.example.ui.owner

enum class OwnerScreenRoute(val path: String, val title: String) {
    LOGIN("/owner/login", "Owner Login"),
    DASHBOARD("/owner/dashboard", "System Dashboard"),
    FIREBASE_SETTINGS("/owner/firebase-settings", "Firebase Config"),
    EMAIL_SETTINGS("/owner/email-settings", "Email Provider"),
    BACKEND_SETTINGS("/owner/backend-settings", "Backend Settings"),
    SYSTEM_MONITOR("/owner/system-monitor", "System Monitor")
}
