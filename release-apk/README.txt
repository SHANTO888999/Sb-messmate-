SB-MessMate v1.0.17 (build 18)
Package: com.sb.messmate
Artifact: release-apk/SB-MessMate-v1.0.17.apk

Release Notes (v1.0.17):
- Fixed deposit persistence reliability: waits for confirmed Firestore server writes with proper rollback and exact error reporting instead of premature success notifications.
- Replaced all bottom Toasts and bottom Snackbars with unified top-of-screen notifications (`TopNotificationHost`) and inline modal banners inside bottom sheets and dialogs.
- Added localized Bengali/ASCII digit parsing and ISO date normalization + date picker dialogs for deposit and expense entry.
- Refined surface hierarchy, hairline card borders, tabular numeric alignment (`tnum`), and `Locale.US` numeric formatting across Ledger, Meals, Expenses, Deposits, and PDF exports.
- Preserved 1-tap Turn All ON / All OFF bulk meal controls, Top 4 Quick Actions, Member Meal & Leave Requests, and English/Bengali language toggle.

Previous Highlights (v1.0.16):
- Admin sidebar Requests hub unifying Member, Meal, and Leave approvals.
- Dedicated Member Meal Request page supporting per-day and per-slot Meal Off (0) and Extra (2+) single submission.
- Historical record preservation for former/left members in past months and ledgers.

Note: Signed with the same keystore as v1.0.16 for seamless updates. Uninstall any earlier build signed with a different key before installing.
