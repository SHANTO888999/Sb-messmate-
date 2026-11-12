============================================================
SB-MESSMATE — ADVANCED OWNER CONTROL PANEL & 6-DIGIT GMAIL OTP
============================================================

1. DIRECT APK DOWNLOAD LOCATIONS:
   • /release-apk/SB-MessMate-Release.apk
   • /SB-MessMate-Release.apk
   • /public/SB-MessMate-Release.apk
   • app/build/outputs/apk/debug/app-debug.apk

Package Name: com.sb.messmate
Application Name: SB-MessMate

============================================================
2. SEPARATE OWNER CONTROL PANEL
============================================================
A dedicated, high-security Owner Control Panel has been added
without replacing, modifying, or cluttering the existing
Mess Admin or Member Dashboards.

Access:
- Discreet "System Console" link located at the bottom of the Landing Screen
- Dedicated routes:
  * /owner/login            (Owner Authentication & Token Verification)
  * /owner/dashboard        (Infrastructure Telemetry & Platform Metrics)
  * /owner/firebase-settings (Firebase Public Credential Inspection & Testing)
  * /owner/email-settings    (Resend API & Gmail SMTP Credentials, Test Email)
  * /owner/backend-settings  (Cloud Functions Base URL, Region & Endpoint Probes)
  * /owner/system-monitor    (Sanitized Security Logs & Audit Stream)

============================================================
3. EXISTING OWNER FIREBASE UID VERIFICATION
============================================================
Target Owner UID:
tM6sTXf6OBTCgK38lC5bDS28svW2

Authentication:
- Supports the existing Google Sign-In or Gmail/Password account bound to this UID.
- Server independently validates both the caller UID and the custom claim:
  { "owner": true }
- Non-owners are immediately rejected and redirected away from the Owner Panel.

Server-Side Provisioning Procedure:
In a trusted server-side environment, run:
   cd functions
   node provision-owner.js
This checks that UID tM6sTXf6OBTCgK38lC5bDS28svW2 exists in Firebase Auth
and assigns { "owner": true } without exposing credentials to the client.

============================================================
4. GMAIL OTP 404 ERROR DIAGNOSIS & PERMANENT RESOLUTION
============================================================
Exact Cause of "Failed to dispatch verification code (404)":
- The previous client was hardcoded to a single endpoint URL path before Cloud
  Functions deployment was completed by the owner.
- When calling an undeployed Cloud Function domain or differing region/path,
  the server returned HTTP 404.

Permanent Fix:
1. Multi-Route Fallback: BackendService now automatically falls back between
   direct endpoints (/sendEmailOtp) and API router subpaths (/api/auth/request-otp).
2. Dynamic Region & Base URL: The Owner can now configure and save the active
   Cloud Functions Region (us-central1, asia-east1, asia-south1, etc.) directly
   from the Owner Backend Settings page in the app without editing code!
3. Diagnostic Endpoint Probing: Built-in health check and connection test tools
   show the exact server response code and actionable deployment guidance.

============================================================
5. FIREBASE BACKEND DEPLOYMENT INSTRUCTIONS
============================================================
1. Navigate to the functions folder:
   cd functions
2. Copy the environment configuration:
   cp .env.example .env
3. (Optional) Set your Resend API Key or Gmail SMTP credentials in .env:
   RESEND_API_KEY=re_your_api_key_here
   # OR for Gmail SMTP:
   SMTP_HOST=smtp.gmail.com
   SMTP_PORT=465
   SMTP_SECURE=true
   SMTP_USER=your-email@gmail.com
   SMTP_PASS=your-16-char-app-password
   (Note: Credentials can also be configured dynamically from the Owner Panel!)
4. Deploy to your Firebase project:
   firebase deploy --only functions,firestore:rules
5. Provision the Owner UID:
   node provision-owner.js
