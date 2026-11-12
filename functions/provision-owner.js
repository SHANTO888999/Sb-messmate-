/**
 * SB-MESSMATE - Authoritative Owner Identity Provisioning Script
 * 
 * Target Owner UID: tM6sTXf6OBTCgK38lC5bDS28svW2
 * 
 * This script runs in a trusted server environment using the Firebase Admin SDK.
 * It verifies that the intended owner UID exists in Firebase Authentication,
 * inspects their account, and securely assigns the custom claim:
 *   { "owner": true }
 * 
 * Usage:
 *   node provision-owner.js
 */

const admin = require("firebase-admin");
const path = require("path");

const TARGET_OWNER_UID = "tM6sTXf6OBTCgK38lC5bDS28svW2";

// Initialize Firebase Admin SDK
if (!admin.apps.length) {
  try {
    admin.initializeApp();
  } catch (err) {
    console.error("[Initialization Error]:", err.message);
  }
}

async function provisionOwner() {
  console.log("============================================================");
  console.log("SB-MESSMATE — AUTHORITATIVE OWNER PROVISIONING");
  console.log("Target Owner UID:", TARGET_OWNER_UID);
  console.log("============================================================");

  try {
    // 1. Verify that the user exists in Firebase Authentication
    let userRecord;
    try {
      userRecord = await admin.auth().getUser(TARGET_OWNER_UID);
      console.log("[✓] Target Owner user found in Firebase Auth:");
      console.log("    - UID:", userRecord.uid);
      console.log("    - Email:", userRecord.email || "(No email bound)");
      console.log("    - Display Name:", userRecord.displayName || "(None)");
      console.log("    - Disabled:", userRecord.disabled);
      console.log("    - Existing Custom Claims:", JSON.stringify(userRecord.customClaims || {}));
    } catch (userErr) {
      if (userErr.code === "auth/user-not-found") {
        console.error(`[!] User with UID "${TARGET_OWNER_UID}" was not found in the current Firebase project.`);
        console.error("    Ensure that the account has signed up or logged in via Firebase Auth first.");
        console.error("    Do not create a duplicate account with a different UID.");
        return process.exit(1);
      } else {
        throw userErr;
      }
    }

    // 2. Assign custom claim { owner: true }
    const updatedClaims = Object.assign({}, userRecord.customClaims || {}, { owner: true });
    await admin.auth().setCustomUserClaims(TARGET_OWNER_UID, updatedClaims);
    console.log("[✓] Successfully assigned custom claim { owner: true } to UID:", TARGET_OWNER_UID);

    // 3. Verify updated claims
    const verifiedUser = await admin.auth().getUser(TARGET_OWNER_UID);
    console.log("[✓] Verified updated claims:", JSON.stringify(verifiedUser.customClaims));

    // 4. Record provisioning audit in Firestore
    const db = admin.firestore();
    await db.collection("_system_logs").add({
      type: "OWNER_PROVISIONED",
      targetUid: TARGET_OWNER_UID,
      targetEmail: userRecord.email || null,
      claims: updatedClaims,
      timestamp: Date.now(),
      status: "SUCCESS"
    });
    console.log("[✓] Provisioning audit log created in Firestore.");

    console.log("============================================================");
    console.log("PROVISIONING COMPLETED SUCCESSFULLY.");
    console.log("The owner can now log into the Owner Control Panel (/owner/login).");
    console.log("============================================================");
    process.exit(0);
  } catch (error) {
    console.error("[ERROR] Failed to provision owner:", error.message);
    process.exit(1);
  }
}

provisionOwner();
