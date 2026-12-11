const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const MEMBER_UID = "member_uid_002";
const OUTSIDER_UID = "outsider_uid_003";
const MESS_ID = "MESS_TEST_01";
const SECRET_KEY = "MESS-FREE-2026";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function serverTs(db) {
  return db.app.firebase.firestore.FieldValue.serverTimestamp();
}

function pastTs(db) {
  return db.app.firebase.firestore.Timestamp.fromDate(new Date(Date.now() - 1000));
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

async function seedMessAndInvite(extraMembers = []) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const memberUids = [ADMIN_UID, ...extraMembers];
    await db.collection("messes").doc(MESS_ID).set({
      name: "Uttara Mess",
      address: "Sector 4, Uttara",
      ownerUid: ADMIN_UID,
      ownerName: "Admin User",
      ownerEmail: "admin@gmail.com",
      secretKey: SECRET_KEY,
      secretKeyEnabled: true,
      memberLimit: 20,
      status: "ACTIVE",
      openingFundBalance: 1000,
      monthStartDay: 1,
      memberUids,
      serverCreatedAt: pastTs(db),
      serverUpdatedAt: pastTs(db),
    });
    await db.collection("messInvites").doc(SECRET_KEY).set({
      messId: MESS_ID,
      messName: "Uttara Mess",
      ownerUid: ADMIN_UID,
      ownerEmail: "admin@gmail.com",
      secretKey: SECRET_KEY,
      secretKeyEnabled: true,
      memberLimit: 20,
      serverCreatedAt: pastTs(db),
      serverUpdatedAt: pastTs(db),
    });
  });
}

test("Unauthenticated user: cannot read or write any collection", async () => {
  await seedMessAndInvite();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("messes").doc(MESS_ID).get());
  await assertFails(unauthDb.collection("messInvites").doc(SECRET_KEY).get());
  await assertFails(unauthDb.collection("users").doc(ADMIN_UID).get());
  await assertFails(unauthDb.collection("messes").where("ownerUid", "==", ADMIN_UID).get());
});

test("User profile PII isolation: owner can read/write own profile, cross-user denied", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      fullName: "Admin User",
      email: "admin@gmail.com",
      phone: "+88 01711111111",
      role: "ADMIN",
      status: "ACTIVE",
      currentMessId: MESS_ID,
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Cross-user read & write must fail
  await assertFails(memberDb.collection("users").doc(ADMIN_UID).get());
  await assertFails(
    memberDb.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      fullName: "Hacked",
      email: "hack@gmail.com",
      role: "ADMIN",
      status: "ACTIVE",
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );
  // Ghost field shadow write must fail
  await assertFails(
    memberDb.collection("users").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      fullName: "Member",
      email: "m@gmail.com",
      role: "MEMBER",
      status: "ACTIVE",
      isVerified: true,
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );
});

test("Mess creation and invite lookup: exact key get succeeds, list scraping fails", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).set({
      name: "Uttara Mess",
      address: "Dhaka",
      ownerUid: ADMIN_UID,
      ownerName: "Admin",
      ownerEmail: "admin@gmail.com",
      secretKey: SECRET_KEY,
      secretKeyEnabled: true,
      memberLimit: 20,
      status: "ACTIVE",
      openingFundBalance: 500,
      memberUids: [ADMIN_UID],
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  await assertSucceeds(
    adminDb.collection("messInvites").doc(SECRET_KEY).set({
      messId: MESS_ID,
      messName: "Uttara Mess",
      ownerUid: ADMIN_UID,
      ownerEmail: "admin@gmail.com",
      secretKey: SECRET_KEY,
      secretKeyEnabled: true,
      memberLimit: 20,
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Prospective member can get exact invite by key
  await assertSucceeds(memberDb.collection("messInvites").doc(SECRET_KEY).get());
  // Cannot list all invites or list messes without filter
  await assertFails(memberDb.collection("messInvites").get());
  await assertFails(memberDb.collection("messes").get());
});

test("Join request flow: applicant can create PENDING request, cannot self-approve as ACTIVE ADMIN", async () => {
  await seedMessAndInvite();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  // Self-approval attempt as ACTIVE ADMIN must fail
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      name: "Sneaky Member",
      email: "m@gmail.com",
      role: "ADMIN",
      status: "ACTIVE",
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Valid PENDING request succeeds
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      name: "Legit Member",
      email: "m@gmail.com",
      phone: "+88 01700000000",
      role: "MEMBER",
      status: "PENDING",
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Member cannot self-update status to ACTIVE
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).update({
      status: "ACTIVE",
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Admin can approve member
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).update({
      status: "ACTIVE",
      serverUpdatedAt: serverTs(adminDb),
    })
  );
});

test("Subcollection isolation: approved member reads matching query, outsider is rejected", async () => {
  await seedMessAndInvite([MEMBER_UID]);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("meals").doc("MEAL_1").set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      date: "2026-11-13",
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      breakfast: 1,
      lunch: 1,
      dinner: 1,
      snacks: 0,
      totalMeals: 3,
      updatedBy: "Admin",
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Member query matching memberUids succeeds
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("meals")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );

  // Unfiltered list query fails
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("meals").get()
  );

  // Outsider query fails
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).collection("meals")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );

  // Member cannot write or delete meals directly
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("meals").doc("MEAL_1").delete()
  );
});

test("Audit logs are immutable (update/delete denied)", async () => {
  await seedMessAndInvite([MEMBER_UID]);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("auditLogs").doc("AUD_1").set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      actorUid: ADMIN_UID,
      actorName: "Admin",
      actorRole: "ADMIN",
      action: "CREATE_MESS",
      module: "MESS",
      targetId: MESS_ID,
      serverCreatedAt: serverTs(adminDb),
    })
  );

  await assertFails(
    adminDb.collection("messes").doc(MESS_ID).collection("auditLogs").doc("AUD_1").update({
      action: "TAMPERED",
    })
  );
  await assertFails(
    adminDb.collection("messes").doc(MESS_ID).collection("auditLogs").doc("AUD_1").delete()
  );
});

test("Member self-service meal toggle: active member can opt-in/out of own today lunch/dinner, cross-user or inflated writes denied", async () => {
  await seedMessAndInvite([MEMBER_UID]);
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const docId = `2026-11-14_${MEMBER_UID}`;
  const docRef = memberDb.collection("messes").doc(MESS_ID).collection("meals").doc(docId);

  // Active member probing non-existent meal doc before first toggle succeeds; outsider is denied
  await assertSucceeds(docRef.get());
  await assertFails(outsiderDb.collection("messes").doc(MESS_ID).collection("meals").doc(docId).get());

  // Active member creates own today's meal with Lunch opted in (1) and Dinner out (0)
  await assertSucceeds(
    docRef.set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      date: "2026-11-14",
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      breakfast: 0,
      lunch: 1,
      dinner: 0,
      snacks: 0,
      totalMeals: 1,
      updatedBy: "Legit Member",
      editReason: "Member opted in to today's lunch",
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Active member opts into breakfast + dinner too via update()
  await assertSucceeds(
    docRef.update({
      breakfast: 1,
      lunch: 1,
      dinner: 1,
      totalMeals: 3,
      updatedBy: "Legit Member",
      editReason: "Member opted in to breakfast and dinner",
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Member cannot inflate breakfast above 1
  await assertFails(
    docRef.update({
      breakfast: 2,
      lunch: 1,
      dinner: 1,
      totalMeals: 4,
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Member cannot inflate lunch count above 1 or tamper with totalMeals
  await assertFails(
    docRef.update({
      lunch: 5,
      dinner: 1,
      totalMeals: 6,
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Member cannot create meal for another user (Admin)
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("meals").doc(`2026-11-14_${ADMIN_UID}`).set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      date: "2026-11-14",
      memberUid: ADMIN_UID,
      memberName: "Admin",
      breakfast: 0,
      lunch: 1,
      dinner: 1,
      snacks: 0,
      totalMeals: 2,
      updatedBy: "Legit Member",
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Outsider cannot toggle meals inside this mess
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).collection("meals").doc(`2026-11-14_${OUTSIDER_UID}`).set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, OUTSIDER_UID],
      date: "2026-11-14",
      memberUid: OUTSIDER_UID,
      memberName: "Outsider",
      breakfast: 0,
      lunch: 1,
      dinner: 0,
      snacks: 0,
      totalMeals: 1,
      updatedBy: "Outsider",
      serverCreatedAt: serverTs(outsiderDb),
      serverUpdatedAt: serverTs(outsiderDb),
    })
  );
});

test("Profile edit rules: Admin and Member can update own name & phone without elevating role/status", async () => {
  await seedMessAndInvite([MEMBER_UID]);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      fullName: "Admin User",
      email: "admin@gmail.com",
      phone: "+88 01711111111",
      role: "ADMIN",
      status: "ACTIVE",
      currentMessId: MESS_ID,
      serverCreatedAt: pastTs(db),
      serverUpdatedAt: pastTs(db),
    });
    await db.collection("users").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      fullName: "Member User",
      email: "member@gmail.com",
      phone: "+88 01811111111",
      role: "MEMBER",
      status: "ACTIVE",
      currentMessId: MESS_ID,
      serverCreatedAt: pastTs(db),
      serverUpdatedAt: pastTs(db),
    });
    await db.collection("messes").doc(MESS_ID).collection("members").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      name: "Admin User",
      email: "admin@gmail.com",
      phone: "+88 01711111111",
      role: "ADMIN",
      status: "ACTIVE",
      serverCreatedAt: pastTs(db),
      serverUpdatedAt: pastTs(db),
    });
    await db.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      name: "Member User",
      email: "member@gmail.com",
      phone: "+88 01811111111",
      role: "MEMBER",
      status: "ACTIVE",
      serverCreatedAt: pastTs(db),
      serverUpdatedAt: pastTs(db),
    });
  });

  // Admin updates own user profile, member record name/phone, and mess ownerName
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).update({
      fullName: "Admin Updated",
      phone: "+88 01799999999",
      serverUpdatedAt: serverTs(adminDb),
    })
  );
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("members").doc(ADMIN_UID).update({
      name: "Admin Updated",
      phone: "+88 01799999999",
      serverUpdatedAt: serverTs(adminDb),
    })
  );
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).update({
      ownerName: "Admin Updated",
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Member updates own user profile & member record name/phone
  await assertSucceeds(
    memberDb.collection("users").doc(MEMBER_UID).update({
      fullName: "Member Updated",
      phone: "+88 01899999999",
      serverUpdatedAt: serverTs(memberDb),
    })
  );
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).update({
      name: "Member Updated",
      phone: "+88 01899999999",
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Admin updates mess name and invite messName, plus compact Data URI photoUrl
  const sampleDataUri = "data:image/jpeg;base64," + "A".repeat(2500);
  const memberDataUri = "data:image/jpeg;base64," + "B".repeat(2500);
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).update({
      name: "Renamed Star Mess",
      serverUpdatedAt: serverTs(adminDb),
    })
  );
  await assertSucceeds(
    adminDb.collection("messInvites").doc(SECRET_KEY).update({
      messName: "Renamed Star Mess",
      serverUpdatedAt: serverTs(adminDb),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).update({
      photoUrl: sampleDataUri,
      serverUpdatedAt: serverTs(adminDb),
    })
  );
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc(MEMBER_UID).update({
      photoUrl: memberDataUri,
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Member cannot overwrite Admin's member record, photoUrl, or mess ownerName/name
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc(ADMIN_UID).update({
      name: "Hacked Admin",
      serverUpdatedAt: serverTs(memberDb),
    })
  );
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc(ADMIN_UID).update({
      photoUrl: memberDataUri,
      serverUpdatedAt: serverTs(memberDb),
    })
  );
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).update({
      name: "Hacked Mess Name",
      ownerName: "Hacked Owner",
      serverUpdatedAt: serverTs(memberDb),
    })
  );
});

test("Admin Maintain & Meal System: co-admin operates, ownership transfer works, 4th meal self-toggle succeeds", async () => {
  const ORDINARY_UID = "ordinary_uid_004";
  await seedMessAndInvite([MEMBER_UID, ORDINARY_UID]);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const ordinaryDb = testEnv.authenticatedContext(ORDINARY_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Primary owner updates mess to 4-meal system + custom cycle range + promotes MEMBER_UID to co-admin via adminUids
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).update({
      mealCountPerDay: 4,
      enabledMealSlots: ["BREAKFAST", "LUNCH", "DINNER", "CUSTOM"],
      customMealName: "Sehri",
      cycleStartDate: "2026-11-10",
      cycleEndDate: "2026-12-09",
      adminUids: [MEMBER_UID],
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Non-admin cannot change meal system, cycle dates, or adminUids
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).update({
      mealCountPerDay: 2,
      cycleStartDate: "2026-11-01",
      serverUpdatedAt: serverTs(outsiderDb),
    })
  );

  // Co-admin (MEMBER_UID) can record expense
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("expenses").doc("EXP_CO_1").set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, ORDINARY_UID],
      amount: 320,
      description: "Chicken",
      date: "2026-11-15",
      category: "CHICKEN",
      recordedBy: "Co-Admin",
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Ordinary member toggles 4th meal (snacks: 1) cleanly, cannot inflate snacks > 1
  const mealRef = ordinaryDb.collection("messes").doc(MESS_ID).collection("meals").doc(`2026-11-15_${ORDINARY_UID}`);
  await assertSucceeds(
    mealRef.set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, ORDINARY_UID],
      date: "2026-11-15",
      memberUid: ORDINARY_UID,
      memberName: "Ordinary Member",
      breakfast: 1,
      lunch: 1,
      dinner: 1,
      snacks: 1,
      totalMeals: 4,
      updatedBy: "Ordinary Member",
      serverCreatedAt: serverTs(ordinaryDb),
      serverUpdatedAt: serverTs(ordinaryDb),
    })
  );
  await assertFails(
    mealRef.update({
      snacks: 3,
      totalMeals: 6,
      serverUpdatedAt: serverTs(ordinaryDb),
    })
  );

  // Admin disables allowMemberSelfMeal -> ordinary member meal toggle is denied, while Admin meal write still succeeds
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).update({
      allowMemberSelfMeal: false,
      serverUpdatedAt: serverTs(adminDb),
    })
  );
  await assertFails(
    ordinaryDb.collection("messes").doc(MESS_ID).collection("meals").doc(`2026-11-16_${ORDINARY_UID}`).set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, ORDINARY_UID],
      date: "2026-11-16",
      memberUid: ORDINARY_UID,
      memberName: "Ordinary Member",
      breakfast: 1,
      lunch: 1,
      dinner: 0,
      snacks: 0,
      totalMeals: 2,
      updatedBy: "Ordinary Member",
      serverCreatedAt: serverTs(ordinaryDb),
      serverUpdatedAt: serverTs(ordinaryDb),
    })
  );
  await assertFails(
    mealRef.update({
      snacks: 0,
      totalMeals: 3,
      serverUpdatedAt: serverTs(ordinaryDb),
    })
  );
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("meals").doc(`2026-11-16_${ORDINARY_UID}`).set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, ORDINARY_UID],
      date: "2026-11-16",
      memberUid: ORDINARY_UID,
      memberName: "Ordinary Member",
      breakfast: 1,
      lunch: 1,
      dinner: 0,
      snacks: 0,
      totalMeals: 2,
      updatedBy: "Admin",
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).update({
      allowMemberSelfMeal: true,
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Primary owner transfers ownership to MEMBER_UID and becomes ordinary member
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).update({
      ownerUid: MEMBER_UID,
      ownerName: "New Primary Admin",
      ownerEmail: "member@gmail.com",
      adminUids: [],
      serverUpdatedAt: serverTs(adminDb),
    })
  );
});

test("Deposits soft-delete and Notice authorUid rules validate properly", async () => {
  await seedMessAndInvite([MEMBER_UID]);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  const depRef = adminDb.collection("messes").doc(MESS_ID).collection("deposits").doc("DEP_SOFT_1");
  await assertSucceeds(
    depRef.set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      memberUid: MEMBER_UID,
      memberName: "Member",
      amount: 1000,
      date: "2026-11-16",
      description: "Advance",
      recordedBy: "Admin",
      deleted: false,
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Ordinary member cannot soft-delete deposit
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("deposits").doc("DEP_SOFT_1").update({
      deleted: true,
      deletedAt: 1700000000000,
      deletedBy: MEMBER_UID,
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Admin can soft-delete deposit
  await assertSucceeds(
    depRef.update({
      deleted: true,
      deletedAt: 1700000000000,
      deletedBy: ADMIN_UID,
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Admin publishes notice with authorUid & notifyAdmin
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("notices").doc("NOT_1").set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      title: "Notice Alert",
      content: "Real push notification test",
      isPinned: false,
      notifyAdmin: true,
      authorName: "Admin",
      authorUid: ADMIN_UID,
      date: "2026-11-16",
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Invalid notifyAdmin type must fail
  await assertFails(
    adminDb.collection("messes").doc(MESS_ID).collection("notices").doc("NOT_BAD").set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      title: "Bad Notice",
      content: "Invalid type",
      isPinned: false,
      notifyAdmin: "yes",
      authorName: "Admin",
      authorUid: ADMIN_UID,
      date: "2026-11-16",
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );
});

test("Former/LEFT member metadata keeps leftAt readable by active members while departed user loses mess read access", async () => {
  const DEPARTED_UID = "departed_uid_005";
  await seedMessAndInvite([MEMBER_UID, DEPARTED_UID]);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const activeDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const departedDb = testEnv.authenticatedContext(DEPARTED_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("messes").doc(MESS_ID).collection("members").doc(DEPARTED_UID).set({
      uid: DEPARTED_UID,
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, DEPARTED_UID],
      name: "Former Member",
      email: "former@gmail.com",
      role: "MEMBER",
      status: "ACTIVE",
      joiningDate: 1730419200000,
      serverCreatedAt: pastTs(db),
      serverUpdatedAt: pastTs(db),
    });
  });

  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("members").doc(DEPARTED_UID).update({
      status: "LEFT",
      leftAt: 1731888000000,
      memberUids: [ADMIN_UID, MEMBER_UID],
      serverUpdatedAt: serverTs(adminDb),
    })
  );
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).update({
      memberUids: [ADMIN_UID, MEMBER_UID],
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  const activeSnap = await assertSucceeds(
    activeDb.collection("messes").doc(MESS_ID).collection("members")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );
  const found = activeSnap.docs.find((d) => d.id === DEPARTED_UID);
  if (!found || found.data().status !== "LEFT") {
    throw new Error("Expected active member query to include LEFT historical member");
  }

  await assertFails(departedDb.collection("messes").doc(MESS_ID).get());
  await assertFails(
    departedDb.collection("messes").doc(MESS_ID).collection("members")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );
});

test("MealOffRequest rules: member creates PENDING request, cannot self-approve, admin approves and sets meals OFF", async () => {
  await seedMessAndInvite([MEMBER_UID]);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const reqRef = memberDb.collection("messes").doc(MESS_ID).collection("mealOffRequests").doc("MOR_1");

  // Self-approved request on create must fail
  await assertFails(
    reqRef.set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      startDate: "2026-11-20",
      endDate: "2026-11-21",
      slots: ["LUNCH", "DINNER"],
      allSlots: false,
      status: "APPROVED",
      createdAt: 1732090000000,
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Outsider cannot submit or read requests
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).collection("mealOffRequests").doc("MOR_OUT").set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, OUTSIDER_UID],
      memberUid: OUTSIDER_UID,
      memberName: "Outsider",
      startDate: "2026-11-20",
      endDate: "2026-11-20",
      slots: ["LUNCH"],
      allSlots: false,
      status: "PENDING",
      createdAt: 1732090000000,
      serverCreatedAt: serverTs(outsiderDb),
      serverUpdatedAt: serverTs(outsiderDb),
    })
  );

  // Valid member PENDING request succeeds
  await assertSucceeds(
    reqRef.set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      startDate: "2026-11-20",
      endDate: "2026-11-21",
      slots: ["LUNCH", "DINNER"],
      allSlots: false,
      reason: "Going home",
      status: "PENDING",
      createdAt: 1732090000000,
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Member cannot self-approve own request
  await assertFails(
    reqRef.update({
      status: "APPROVED",
      reviewedBy: "Legit Member",
      reviewedAt: 1732091000000,
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Admin approves request and sets member meal OFF (0.0)
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("mealOffRequests").doc("MOR_1").update({
      status: "APPROVED",
      reviewedBy: "Admin User",
      reviewedAt: 1732092000000,
      serverUpdatedAt: serverTs(adminDb),
    })
  );
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("meals").doc(`2026-11-20_${MEMBER_UID}`).set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      date: "2026-11-20",
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      breakfast: 0,
      lunch: 0,
      dinner: 0,
      snacks: 0,
      totalMeals: 0,
      updatedBy: "Admin User",
      editReason: "Approved Meal Off (2026-11-20..2026-11-21)",
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );
});

test("Mixed/Extra MealRequest rules: member creates EXTRA/MIXED request with dayPlansJson, admin approves extra meals", async () => {
  await seedMessAndInvite([MEMBER_UID]);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  const planJson = JSON.stringify([
    { date: "2026-11-22", slots: { BREAKFAST: 0, LUNCH: 2, DINNER: 1 } },
    { date: "2026-11-23", slots: { BREAKFAST: 0, LUNCH: 0, DINNER: 0 } },
  ]);
  const reqRef = memberDb.collection("messes").doc(MESS_ID).collection("mealOffRequests").doc("MOR_MIXED_1");

  await assertSucceeds(
    reqRef.set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      startDate: "2026-11-22",
      endDate: "2026-11-23",
      slots: ["BREAKFAST", "LUNCH", "DINNER"],
      allSlots: false,
      requestType: "MIXED",
      dayPlansJson: planJson,
      reason: "Guest on 22nd, away on 23rd",
      status: "PENDING",
      createdAt: 1732200000000,
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Invalid requestType fails validation
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("mealOffRequests").doc("MOR_BAD_TYPE").set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      startDate: "2026-11-22",
      endDate: "2026-11-22",
      slots: ["LUNCH"],
      allSlots: false,
      requestType: "INVALID_TYPE",
      status: "PENDING",
      createdAt: 1732200000000,
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("mealOffRequests").doc("MOR_MIXED_1").update({
      status: "APPROVED",
      reviewedBy: "Admin User",
      reviewedAt: 1732201000000,
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("meals").doc(`2026-11-22_${MEMBER_UID}`).set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      date: "2026-11-22",
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      breakfast: 0,
      lunch: 2,
      dinner: 1,
      snacks: 0,
      totalMeals: 3,
      updatedBy: "Admin User",
      editReason: "Approved Meal Request (2026-11-22..2026-11-23)",
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );
});

test("LeaveRequest rules: member creates PENDING leave request, cannot self-approve, admin approves and outsider denied", async () => {
  await seedMessAndInvite([MEMBER_UID]);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  const lrRef = memberDb.collection("messes").doc(MESS_ID).collection("leaveRequests").doc("LR_1");

  // Self-approved create must fail
  await assertFails(
    lrRef.set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      netBalance: 250,
      status: "APPROVED",
      createdAt: 1732200000000,
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Outsider create must fail
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).collection("leaveRequests").doc("LR_OUT").set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, OUTSIDER_UID],
      memberUid: OUTSIDER_UID,
      memberName: "Outsider",
      status: "PENDING",
      createdAt: 1732200000000,
      serverCreatedAt: serverTs(outsiderDb),
      serverUpdatedAt: serverTs(outsiderDb),
    })
  );

  // Member creates valid PENDING leave request
  await assertSucceeds(
    lrRef.set({
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID],
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      memberEmail: "member@gmail.com",
      memberPhone: "01811111111",
      netBalance: 250,
      reason: "Moving out of Dhaka",
      status: "PENDING",
      createdAt: 1732200000000,
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Member cannot self-approve leave request
  await assertFails(
    lrRef.update({
      status: "APPROVED",
      reviewedBy: "Legit Member",
      reviewedAt: 1732201000000,
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Admin approves leave request
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("leaveRequests").doc("LR_1").update({
      status: "APPROVED",
      reviewedBy: "Admin User",
      reviewedAt: 1732202000000,
      serverUpdatedAt: serverTs(adminDb),
    })
  );
});

test("Offline manual member, bazarRoster, cycleAdjustments, and cutoff/lowFund settings rules work cleanly", async () => {
  const OTHER_UID = "ordinary_member_004";
  await seedMessAndInvite([MEMBER_UID, OTHER_UID]);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Admin can add offline manual member with empty email & isOffline: true
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("members").doc("manual_001").set({
      uid: "manual_001",
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, OTHER_UID],
      name: "Offline Karim",
      email: "",
      phone: "01799000000",
      address: "Room 5",
      role: "MEMBER",
      status: "ACTIVE",
      isOffline: true,
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Member cannot add an offline manual member
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("members").doc("manual_bad").set({
      uid: "manual_bad",
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, OTHER_UID],
      name: "Bad Offline",
      email: "",
      role: "MEMBER",
      status: "ACTIVE",
      isOffline: true,
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Admin can update lowFund & mealCutoff fields on mess doc
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).update({
      lowFundAlertEnabled: true,
      lowFundThreshold: 1200,
      mealCutoffEnabled: true,
      breakfastCutoffHour: 7,
      lunchCutoffHour: 11,
      dinnerCutoffHour: 17,
      customCutoffHour: 15,
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Admin creates bazarRoster assignment for MEMBER_UID
  const dutyRef = adminDb.collection("messes").doc(MESS_ID).collection("bazarRoster").doc("2026-12-10");
  await assertSucceeds(
    dutyRef.set({
      id: "2026-12-10",
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, OTHER_UID],
      date: "2026-12-10",
      memberUid: MEMBER_UID,
      memberName: "Legit Member",
      note: "Fresh fish",
      completed: false,
      updatedBy: "Admin User",
      timestamp: 1733790000000,
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );

  // Non-assigned member cannot toggle or reassign duty
  await assertFails(
    otherDb.collection("messes").doc(MESS_ID).collection("bazarRoster").doc("2026-12-10").update({
      completed: true,
      serverUpdatedAt: serverTs(otherDb),
    })
  );

  // Assigned member (MEMBER_UID) can mark own duty completed, cannot reassign memberUid
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("bazarRoster").doc("2026-12-10").update({
      memberUid: OTHER_UID,
      serverUpdatedAt: serverTs(memberDb),
    })
  );
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("bazarRoster").doc("2026-12-10").update({
      completed: true,
      updatedBy: "Legit Member",
      timestamp: 1733800000000,
      serverUpdatedAt: serverTs(memberDb),
    })
  );

  // Admin creates cycleAdjustments, members can query matching memberUids, members/outsiders cannot write
  await assertSucceeds(
    adminDb.collection("messes").doc(MESS_ID).collection("cycleAdjustments").doc("2026-12-01_manual_001").set({
      id: "2026-12-01_manual_001",
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, OTHER_UID],
      cycleStartDate: "2026-12-01",
      memberUid: "manual_001",
      memberName: "Offline Karim",
      amount: 325.5,
      fromCycleLabel: "Nov 2026",
      note: "Carry forward",
      createdBy: "Admin User",
      timestamp: 1733800000000,
      serverCreatedAt: serverTs(adminDb),
      serverUpdatedAt: serverTs(adminDb),
    })
  );
  await assertFails(
    memberDb.collection("messes").doc(MESS_ID).collection("cycleAdjustments").doc("2026-12-01_fake").set({
      id: "2026-12-01_fake",
      messId: MESS_ID,
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID, MEMBER_UID, OTHER_UID],
      cycleStartDate: "2026-12-01",
      memberUid: MEMBER_UID,
      memberName: "Hack",
      amount: 9999,
      serverCreatedAt: serverTs(memberDb),
      serverUpdatedAt: serverTs(memberDb),
    })
  );
  await assertSucceeds(
    memberDb.collection("messes").doc(MESS_ID).collection("cycleAdjustments")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );
  await assertFails(
    outsiderDb.collection("messes").doc(MESS_ID).collection("cycleAdjustments")
      .where("memberUids", "array-contains", MEMBER_UID)
      .get()
  );
});






