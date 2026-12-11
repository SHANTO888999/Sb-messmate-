package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.Deposit
import com.example.data.model.MarketExpense
import com.example.data.model.MealEntry
import com.example.data.model.MealSlot
import com.example.data.model.Notice
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.UUID

class MessRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun createMess_authenticatedOwner_persistsMessInviteUserMemberAndAudit() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "owner-$uniqueSuffix@test.com"
        val ownerUid = signInTestUser(ownerEmail)
        val repo = MessRepository(firestore, auth)

        try {
            val result = withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.createMess(
                    messName = "Alpha Mess $uniqueSuffix",
                    messAddress = "Dhaka 1207",
                    adminName = "Admin Alpha",
                    adminPhone = "01700000001",
                    adminEmail = ownerEmail,
                    memberLimit = 15,
                    openingFund = 2500.0
                )
            }

            assertTrue("Expected createMess to succeed, got ${result.exceptionOrNull()}", result.isSuccess)
            val createdMess = result.getOrThrow()
            assertEquals(ownerUid, createdMess.ownerUid)
            assertTrue(createdMess.secretKey.startsWith("MESS-"))

            val messSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(createdMess.id).get().await()
            }
            assertTrue("Mess document must exist", messSnap.exists())
            assertEquals("Alpha Mess $uniqueSuffix", messSnap.getString("name"))

            val inviteSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messInvites").document(createdMess.secretKey).get().await()
            }
            assertTrue("Invite document must exist", inviteSnap.exists())

            val profileSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(ownerUid).get().await()
            }
            assertTrue("User profile must exist", profileSnap.exists())
            assertEquals(createdMess.id, profileSnap.getString("currentMessId"))

            val memberSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(createdMess.id)
                    .collection("members").document(ownerUid).get().await()
            }
            assertTrue("Owner member doc must exist", memberSnap.exists())
            assertEquals("ACTIVE", memberSnap.getString("status"))
        } finally {
            repo.stopMessListeners()
        }
    }

    @Test
    fun joinRequest_validSecretKey_createsPendingMember_andAdminApprovalUnlocksReads() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "admin-$uniqueSuffix@test.com"
        val memberEmail = "member-$uniqueSuffix@test.com"

        val ownerUid = signInTestUser(ownerEmail)
        val ownerRepo = MessRepository(firestore, auth)
        val mess = try {
            val res = withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.createMess(
                    messName = "Green Mess $uniqueSuffix",
                    messAddress = "Mirpur 10",
                    adminName = "Owner Green",
                    adminPhone = "01711111111",
                    adminEmail = ownerEmail
                )
            }
            assertTrue(res.isSuccess)
            val m = res.getOrThrow()

            // Owner records initial meal, expense, deposit, and notice
            withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.addMealEntry(
                    MealEntry(
                        id = "meal_${UUID.randomUUID().toString().take(8)}",
                        messId = m.id,
                        date = "2026-11-13",
                        memberUid = ownerUid,
                        memberName = "Owner Green",
                        breakfast = 1.0,
                        lunch = 1.0,
                        dinner = 1.0,
                        updatedBy = "Owner Green"
                    )
                )
                ownerRepo.addExpense(
                    MarketExpense(
                        id = "exp_${UUID.randomUUID().toString().take(8)}",
                        messId = m.id,
                        amount = 500.0,
                        description = "Rice and Chicken",
                        date = "2026-11-13",
                        category = "CHICKEN",
                        recordedBy = "Owner Green"
                    )
                )
                ownerRepo.addDeposit(
                    Deposit(
                        id = "dep_${UUID.randomUUID().toString().take(8)}",
                        messId = m.id,
                        memberUid = ownerUid,
                        memberName = "Owner Green",
                        amount = 1500.0,
                        date = "2026-11-13",
                        recordedBy = "Owner Green"
                    )
                )
                ownerRepo.addNotice(
                    Notice(
                        id = "not_${UUID.randomUUID().toString().take(8)}",
                        messId = m.id,
                        title = "Welcome",
                        content = "Lunch at 2 PM",
                        isPinned = true,
                        authorName = "Owner Green",
                        date = "2026-11-13"
                    )
                )
            }
            m
        } finally {
            ownerRepo.stopMessListeners()
        }

        // Second user signs in and submits join request using secret key
        val memberUid = signInTestUser(memberEmail)
        val memberRepo = MessRepository(firestore, auth)
        try {
            val joinRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo.submitJoinRequest(
                    identifier = mess.name,
                    secretKey = mess.secretKey,
                    name = "Bob Member",
                    email = memberEmail,
                    phone = "01822222222",
                    address = "Dhanmondi",
                    idType = "NID",
                    idNumber = "1234567890"
                )
            }
            assertTrue("Expected join request to succeed, got ${joinRes.exceptionOrNull()}", joinRes.isSuccess)

            // Before admin approval, Bob cannot read meals (only approved memberUids can read meals)
            val preApprovalMeals = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id)
                    .collection("meals")
                    .whereArrayContains("memberUids", memberUid)
                    .get()
                    .await()
            }
            assertTrue("Pending member should see 0 meals before approval", preApprovalMeals.isEmpty)

            // Bob cannot read Owner's user profile (cross-user PII isolation)
            try {
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    firestore.collection("users").document(ownerUid).get().await()
                }
                fail("Expected PERMISSION_DENIED when reading another user's profile")
            } catch (e: FirebaseFirestoreException) {
                assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
            }
        } finally {
            memberRepo.stopMessListeners()
        }

        // Admin signs back in, syncs, and approves Bob
        signInTestUser(ownerEmail)
        val adminApproveRepo = MessRepository(firestore, auth)
        try {
            val syncAdmin = withTimeout(DEFAULT_TIMEOUT_MS) { adminApproveRepo.syncAuthenticatedUser(ownerUid) }
            assertTrue(syncAdmin.isSuccess)
            withTimeout(FLOW_TIMEOUT_MS) {
                adminApproveRepo.members.first { list -> list.any { it.uid == memberUid && it.status == "PENDING" } }
            }
            withTimeout(DEFAULT_TIMEOUT_MS) {
                adminApproveRepo.updateMemberStatus(memberUid, "ACTIVE")
            }
        } finally {
            adminApproveRepo.stopMessListeners()
        }

        // Approved member signs in, syncs, and receives meals via real-time listener
        signInTestUser(memberEmail)
        val approvedMemberRepo = MessRepository(firestore, auth)
        try {
            val syncMember = withTimeout(DEFAULT_TIMEOUT_MS) { approvedMemberRepo.syncAuthenticatedUser(memberUid) }
            assertTrue("Expected sync to succeed for approved member", syncMember.isSuccess)
            assertEquals("ACTIVE", syncMember.getOrNull()?.status)

            val visibleMeals = withTimeout(FLOW_TIMEOUT_MS) {
                approvedMemberRepo.meals.first { it.isNotEmpty() }
            }
            assertTrue("Approved member should see mess meals", visibleMeals.isNotEmpty())

            // Approved member still cannot list or read owner's backups subcollection
            try {
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    firestore.collection("messes").document(mess.id)
                        .collection("backups")
                        .get()
                        .await()
                }
                fail("Expected PERMISSION_DENIED when member reads backups without ownership")
            } catch (e: FirebaseFirestoreException) {
                assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
            }
        } finally {
            approvedMemberRepo.stopMessListeners()
        }
    }

    @Test
    fun joinRequest_invalidSecretKey_failsGracefully() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        signInTestUser("stranger-$uniqueSuffix@test.com")
        val repo = MessRepository(firestore, auth)
        try {
            val joinRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.submitJoinRequest(
                    identifier = "NonExistent Mess",
                    secretKey = "MESS-XXXX-9999",
                    name = "Stranger",
                    email = "stranger-$uniqueSuffix@test.com",
                    phone = "01900000000",
                    address = "Nowhere",
                    idType = "NID",
                    idNumber = "00000"
                )
            }
            assertTrue("Join request with unknown key must fail", joinRes.isFailure)
        } finally {
            repo.stopMessListeners()
        }
    }

    @Test
    fun unauthenticatedUser_cannotReadOrWriteProtectedCollections() = runBlocking {
        // Seed one mess as authenticated owner
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "seed-$uniqueSuffix@test.com"
        val ownerUid = signInTestUser(ownerEmail)
        val ownerRepo = MessRepository(firestore, auth)
        val messId = try {
            val res = withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.createMess(
                    messName = "Seed Mess $uniqueSuffix",
                    messAddress = "Sylhet",
                    adminName = "Seed Owner",
                    adminPhone = "01733333333",
                    adminEmail = ownerEmail
                )
            }
            res.getOrThrow().id
        } finally {
            ownerRepo.stopMessListeners()
        }

        // Explicitly sign out to simulate unauthenticated caller
        auth.signOut()

        // Repository createMess fails cleanly before Firestore write
        val unauthRepo = MessRepository(firestore, auth)
        try {
            val unauthCreate = withTimeout(DEFAULT_TIMEOUT_MS) {
                unauthRepo.createMess(
                    messName = "Unauth Mess",
                    messAddress = "Addr",
                    adminName = "Anon",
                    adminPhone = "01744444444",
                    adminEmail = "anon@test.com"
                )
            }
            assertTrue("Unauthenticated createMess must fail", unauthCreate.isFailure)
        } finally {
            unauthRepo.stopMessListeners()
        }

        // Direct Firestore read on /users/{ownerUid} must throw PERMISSION_DENIED
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(ownerUid).get().await()
            }
            fail("Expected PERMISSION_DENIED for unauthenticated user read")
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            assertNotNull("Expected FirebaseFirestoreException, got $e", fsEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx!!.code)
        }

        // Direct Firestore read on /messes/{messId} must throw PERMISSION_DENIED
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(messId).get().await()
            }
            fail("Expected PERMISSION_DENIED for unauthenticated mess read")
        } catch (e: Exception) {
            val fsEx = e.unwrapFirestoreException()
            assertNotNull("Expected FirebaseFirestoreException, got $e", fsEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx!!.code)
        }
    }

    @Test
    fun syncAuthenticatedUser_recoversMessViaOwnerUid_whenCurrentMessIdCleared() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "recover-$uniqueSuffix@test.com"
        val ownerUid = signInTestUser(ownerEmail)
        val repo = MessRepository(firestore, auth)

        try {
            val created = withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.createMess(
                    messName = "Recover Mess $uniqueSuffix",
                    messAddress = "Uttara",
                    adminName = "Recover Admin",
                    adminPhone = "01755555555",
                    adminEmail = ownerEmail
                )
            }
            assertTrue(created.isSuccess)
            val mess = created.getOrThrow()

            // Simulate cleared currentMessId on /users/{ownerUid} and missing owner member doc
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(ownerUid).update(
                    mapOf(
                        "currentMessId" to null,
                        "serverUpdatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                ).await()
                firestore.collection("messes").document(mess.id)
                    .collection("members").document(ownerUid).delete().await()
            }
            repo.clearSession()

            val recovered = withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.syncAuthenticatedUser(ownerUid)
            }
            assertTrue("Expected recovery via ownerUid to succeed, got ${recovered.exceptionOrNull()}", recovered.isSuccess)
            val recoveredProfile = recovered.getOrNull()
            assertNotNull("Recovered profile must not be null", recoveredProfile)
            assertEquals(mess.id, recoveredProfile?.currentMessId)
            assertEquals("ADMIN", recoveredProfile?.role)
            assertEquals("ACTIVE", recoveredProfile?.status)
            assertEquals(mess.id, repo.currentMess.value?.id)
        } finally {
            repo.stopMessListeners()
        }
    }

    @Test
    fun toggleTodayMeal_approvedMember_syncsLunchAndDinnerOptInOutToFirestore() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "meal-admin-$uniqueSuffix@test.com"
        val memberEmail = "meal-member-$uniqueSuffix@test.com"

        val ownerUid = signInTestUser(ownerEmail)
        val ownerRepo = MessRepository(firestore, auth)
        val mess = try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.createMess(
                    messName = "Meal Toggle Mess $uniqueSuffix",
                    messAddress = "Banani",
                    adminName = "Admin Toggle",
                    adminPhone = "01766666666",
                    adminEmail = ownerEmail
                ).getOrThrow()
            }
        } finally {
            ownerRepo.stopMessListeners()
        }

        val memberUid = signInTestUser(memberEmail)
        val memberRepo = MessRepository(firestore, auth)
        try {
            val joinRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo.submitJoinRequest(
                    identifier = mess.name,
                    secretKey = mess.secretKey,
                    name = "Toggle Resident",
                    email = memberEmail,
                    phone = "01877777777",
                    address = "Gulshan",
                    idType = "NID",
                    idNumber = "99887766"
                )
            }
            assertTrue(joinRes.isSuccess)
        } finally {
            memberRepo.stopMessListeners()
        }

        // Admin approves resident
        signInTestUser(ownerEmail)
        val approveRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { approveRepo.syncAuthenticatedUser(ownerUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                approveRepo.members.first { list -> list.any { it.uid == memberUid && it.status == "PENDING" } }
            }
            withTimeout(DEFAULT_TIMEOUT_MS) { approveRepo.updateMemberStatus(memberUid, "ACTIVE") }
        } finally {
            approveRepo.stopMessListeners()
        }

        // Resident signs in, syncs mess, and toggles Lunch ON -> Dinner ON -> Lunch OFF
        signInTestUser(memberEmail)
        val activeMemberRepo = MessRepository(firestore, auth)
        try {
            val syncRes = withTimeout(DEFAULT_TIMEOUT_MS) { activeMemberRepo.syncAuthenticatedUser(memberUid) }
            assertTrue(syncRes.isSuccess)

            val today = "2026-11-14"
            val docId = "${today}_${memberUid}"

            val lunchOn = withTimeout(DEFAULT_TIMEOUT_MS) {
                activeMemberRepo.toggleTodayMeal(isLunch = true, optedIn = true, dateOverride = today)
            }
            assertTrue("Expected lunch opt-in to succeed, got ${lunchOn.exceptionOrNull()}", lunchOn.isSuccess)
            assertEquals(1.0, lunchOn.getOrThrow().lunch, 0.001)
            assertEquals(0.0, lunchOn.getOrThrow().dinner, 0.001)

            val dinnerOn = withTimeout(DEFAULT_TIMEOUT_MS) {
                activeMemberRepo.toggleTodayMeal(isLunch = false, optedIn = true, dateOverride = today)
            }
            assertTrue("Expected dinner opt-in update to succeed, got ${dinnerOn.exceptionOrNull()}", dinnerOn.isSuccess)
            assertEquals(1.0, dinnerOn.getOrThrow().lunch, 0.001)
            assertEquals(1.0, dinnerOn.getOrThrow().dinner, 0.001)
            assertEquals(2.0, dinnerOn.getOrThrow().totalMeals, 0.001)

            val lunchOff = withTimeout(DEFAULT_TIMEOUT_MS) {
                activeMemberRepo.toggleTodayMeal(isLunch = true, optedIn = false, dateOverride = today)
            }
            assertTrue("Expected lunch opt-out update to succeed, got ${lunchOff.exceptionOrNull()}", lunchOff.isSuccess)
            assertEquals(0.0, lunchOff.getOrThrow().lunch, 0.001)
            assertEquals(1.0, lunchOff.getOrThrow().dinner, 0.001)

            val persisted = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id)
                    .collection("meals").document(docId).get().await()
            }
            assertTrue("Persisted today meal doc must exist", persisted.exists())
            assertEquals(0.0, persisted.getDouble("lunch") ?: -1.0, 0.001)
            assertEquals(1.0, persisted.getDouble("dinner") ?: -1.0, 0.001)
            assertEquals(1.0, persisted.getDouble("totalMeals") ?: -1.0, 0.001)
        } finally {
            activeMemberRepo.stopMessListeners()
        }
    }

    @Test
    fun updateProfileDetails_ownerAndMember_updatesUserMemberAndMessDocuments() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "profile-admin-$uniqueSuffix@test.com"
        val ownerUid = signInTestUser(ownerEmail)
        val ownerRepo = MessRepository(firestore, auth)

        try {
            val messRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.createMess(
                    messName = "Profile Mess $uniqueSuffix",
                    messAddress = "Banani",
                    adminName = "Initial Admin",
                    adminPhone = "+88 01700000001",
                    adminEmail = ownerEmail
                )
            }
            assertTrue(messRes.isSuccess)
            val mess = messRes.getOrThrow()

            val updateRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.updateProfileDetails("Updated Admin Name", "+88 01788888888", "Renamed Profile Mess")
            }
            assertTrue("Expected owner updateProfileDetails to succeed, got ${updateRes.exceptionOrNull()}", updateRes.isSuccess)

            val userSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(ownerUid).get().await()
            }
            assertEquals("Updated Admin Name", userSnap.getString("fullName"))
            assertEquals("+88 01788888888", userSnap.getString("phone"))

            val memberSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id)
                    .collection("members").document(ownerUid).get().await()
            }
            assertEquals("Updated Admin Name", memberSnap.getString("name"))
            assertEquals("+88 01788888888", memberSnap.getString("phone"))

            val messSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).get().await()
            }
            assertEquals("Updated Admin Name", messSnap.getString("ownerName"))
            assertEquals("Renamed Profile Mess", messSnap.getString("name"))

            val inviteSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messInvites").document(mess.secretKey).get().await()
            }
            assertEquals("Renamed Profile Mess", inviteSnap.getString("messName"))
        } finally {
            ownerRepo.stopMessListeners()
        }
    }

    @Test
    fun toggleDailyMeal_memberBreakfastLunchDinnerAndPhotoIsolation_syncsCorrectly() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "bld-admin-$uniqueSuffix@test.com"
        val memberEmail = "bld-member-$uniqueSuffix@test.com"

        val ownerUid = signInTestUser(ownerEmail)
        val ownerRepo = MessRepository(firestore, auth)
        val adminPhoto = "data:image/jpeg;base64," + "A".repeat(1600)
        val mess = try {
            val m = withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.createMess(
                    messName = "BLD Mess $uniqueSuffix",
                    messAddress = "Dhanmondi",
                    adminName = "BLD Admin",
                    adminPhone = "01712345678",
                    adminEmail = ownerEmail,
                    photoUrl = adminPhoto
                ).getOrThrow()
            }
            m
        } finally {
            ownerRepo.stopMessListeners()
        }

        val memberUid = signInTestUser(memberEmail)
        val memberRepo = MessRepository(firestore, auth)
        try {
            val joinRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo.submitJoinRequest(
                    identifier = mess.name,
                    secretKey = mess.secretKey,
                    name = "BLD Member",
                    email = memberEmail,
                    phone = "01812345678",
                    address = "Mirpur",
                    idType = "NID",
                    idNumber = "11223344"
                )
            }
            assertTrue(joinRes.isSuccess)
        } finally {
            memberRepo.stopMessListeners()
        }

        // Approve member
        signInTestUser(ownerEmail)
        val approveRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { approveRepo.syncAuthenticatedUser(ownerUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                approveRepo.members.first { list -> list.any { it.uid == memberUid && it.status == "PENDING" } }
            }
            withTimeout(DEFAULT_TIMEOUT_MS) { approveRepo.updateMemberStatus(memberUid, "ACTIVE") }
        } finally {
            approveRepo.stopMessListeners()
        }

        // Member updates own photo & toggles Breakfast, Lunch, Dinner
        signInTestUser(memberEmail)
        val activeMemberRepo = MessRepository(firestore, auth)
        val memberPhoto = "data:image/jpeg;base64," + "M".repeat(1800)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { activeMemberRepo.syncAuthenticatedUser(memberUid) }
            withTimeout(DEFAULT_TIMEOUT_MS) { activeMemberRepo.updateProfilePhoto(memberPhoto) }

            val date = "2026-11-15"
            val bRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                activeMemberRepo.toggleDailyMeal(MealSlot.BREAKFAST, true, date)
            }
            assertTrue(bRes.isSuccess)
            val lRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                activeMemberRepo.toggleDailyMeal(MealSlot.LUNCH, true, date)
            }
            assertTrue(lRes.isSuccess)
            val dRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                activeMemberRepo.toggleDailyMeal(MealSlot.DINNER, true, date)
            }
            assertTrue(dRes.isSuccess)
            assertEquals(1.0, dRes.getOrThrow().breakfast, 0.001)
            assertEquals(1.0, dRes.getOrThrow().lunch, 0.001)
            assertEquals(1.0, dRes.getOrThrow().dinner, 0.001)
            assertEquals(3.0, dRes.getOrThrow().totalMeals, 0.001)

            val memberDoc = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).collection("members").document(memberUid).get().await()
            }
            assertEquals(memberPhoto, memberDoc.getString("photoUrl"))
        } finally {
            activeMemberRepo.stopMessListeners()
        }

        // Re-verify Admin photo remained completely untouched
        signInTestUser(ownerEmail)
        val adminVerifyRepo = MessRepository(firestore, auth)
        try {
            val adminSync = withTimeout(DEFAULT_TIMEOUT_MS) { adminVerifyRepo.syncAuthenticatedUser(ownerUid) }
            assertTrue(adminSync.isSuccess)
            assertEquals(adminPhoto, adminSync.getOrNull()?.photoUrl)
        } finally {
            adminVerifyRepo.stopMessListeners()
        }
    }

    @Test
    fun mealSystem_andAdminMaintain_updateCoAdminCashierAndTransferOwnership() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "maint-admin-$uniqueSuffix@test.com"
        val memberEmail = "maint-member-$uniqueSuffix@test.com"

        val ownerUid = signInTestUser(ownerEmail)
        val ownerRepo = MessRepository(firestore, auth)
        val mess = try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.createMess(
                    messName = "Maintain Mess $uniqueSuffix",
                    messAddress = "Banani",
                    adminName = "Primary Owner",
                    adminPhone = "01711000001",
                    adminEmail = ownerEmail
                ).getOrThrow()
            }
        } finally {
            ownerRepo.stopMessListeners()
        }

        val memberUid = signInTestUser(memberEmail)
        val memberRepo = MessRepository(firestore, auth)
        try {
            val joinRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo.submitJoinRequest(
                    identifier = mess.name,
                    secretKey = mess.secretKey,
                    name = "Successor Member",
                    email = memberEmail,
                    phone = "01811000002",
                    address = "Mirpur",
                    idType = "NID",
                    idNumber = "55667788"
                )
            }
            assertTrue(joinRes.isSuccess)
        } finally {
            memberRepo.stopMessListeners()
        }

        // Primary Owner approves, saves 4-meal system, assigns CASHIER then ADMIN, and transfers ownership
        signInTestUser(ownerEmail)
        val maintRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { maintRepo.syncAuthenticatedUser(ownerUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                maintRepo.members.first { list -> list.any { it.uid == memberUid && it.status == "PENDING" } }
            }
            withTimeout(DEFAULT_TIMEOUT_MS) { maintRepo.updateMemberStatus(memberUid, "ACTIVE") }

            val mealSysRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                maintRepo.updateMealSystem(4, listOf("BREAKFAST", "LUNCH", "DINNER", "CUSTOM"), "Snacks")
            }
            assertTrue("Expected updateMealSystem to succeed, got ${mealSysRes.exceptionOrNull()}", mealSysRes.isSuccess)

            val cashierRes = withTimeout(DEFAULT_TIMEOUT_MS) { maintRepo.assignMemberRole(memberUid, "CASHIER") }
            assertTrue("Expected assign CASHIER to succeed, got ${cashierRes.exceptionOrNull()}", cashierRes.isSuccess)

            val coAdminRes = withTimeout(DEFAULT_TIMEOUT_MS) { maintRepo.assignMemberRole(memberUid, "ADMIN") }
            assertTrue("Expected assign ADMIN to succeed, got ${coAdminRes.exceptionOrNull()}", coAdminRes.isSuccess)

            val transferRes = withTimeout(DEFAULT_TIMEOUT_MS) { maintRepo.transferAdminOwnership(memberUid) }
            assertTrue("Expected ownership transfer to succeed, got ${transferRes.exceptionOrNull()}", transferRes.isSuccess)

            val messSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).get().await()
            }
            assertEquals(memberUid, messSnap.getString("ownerUid"))
            assertEquals(4L, messSnap.getLong("mealCountPerDay"))
            assertEquals("Snacks", messSnap.getString("customMealName"))

            val oldOwnerMember = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).collection("members").document(ownerUid).get().await()
            }
            assertEquals("MEMBER", oldOwnerMember.getString("role"))

            val newOwnerMember = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).collection("members").document(memberUid).get().await()
            }
            assertEquals("ADMIN", newOwnerMember.getString("role"))
        } finally {
            maintRepo.stopMessListeners()
        }
    }

    @Test
    fun softDeleteDeposit_andNoticeAuthorUid_excludeDeletedFromTotals() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "softdel-$uniqueSuffix@test.com"
        val ownerUid = signInTestUser(ownerEmail)
        val repo = MessRepository(firestore, auth)

        try {
            val mess = withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.createMess(
                    messName = "SoftDel Mess $uniqueSuffix",
                    messAddress = "Mirpur",
                    adminName = "Owner",
                    adminPhone = "01711000099",
                    adminEmail = ownerEmail
                ).getOrThrow()
            }

            withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.addDeposit(
                    Deposit(
                        messId = mess.id,
                        memberUid = ownerUid,
                        memberName = "Owner",
                        amount = 1000.0,
                        date = "2026-11-16",
                        recordedBy = "Owner"
                    )
                )
            }

            withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.addDeposit(
                    Deposit(
                        messId = mess.id,
                        memberUid = ownerUid,
                        memberName = "Owner",
                        amount = 500.0,
                        date = "2026-11-16",
                        recordedBy = "Owner"
                    )
                )
            }

            val loadedDeposits = withTimeout(FLOW_TIMEOUT_MS) {
                repo.deposits.first { it.size >= 2 }
            }
            val dep2Id = loadedDeposits.first { it.amount == 500.0 }.id

            val softDeleteRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.softDeleteDeposit(dep2Id)
            }
            assertTrue("Expected softDeleteDeposit to succeed, got ${softDeleteRes.exceptionOrNull()}", softDeleteRes.isSuccess)

            val afterSoftDelete = withTimeout(FLOW_TIMEOUT_MS) {
                repo.deposits.first { list -> list.any { it.id == dep2Id && it.deleted } }
            }
            assertEquals(2, afterSoftDelete.size)
            assertEquals(1000.0, repo.calculateTotalDeposits(), 0.001)
            assertEquals(1000.0, repo.calculateMemberDeposits(ownerUid), 0.001)

            withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.addNotice(
                    Notice(
                        messId = mess.id,
                        title = "Bazar Update",
                        content = "Market starts at 8 AM",
                        isPinned = true,
                        authorName = "Owner",
                        authorUid = ownerUid,
                        date = "2026-11-16"
                    )
                )
            }

            val noticeSnap = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id)
                    .collection("notices")
                    .whereArrayContains("memberUids", ownerUid)
                    .get()
                    .await()
            }
            assertTrue(noticeSnap.documents.any { it.getString("authorUid") == ownerUid })
        } finally {
            repo.stopMessListeners()
        }
    }

    @Test
    fun allowMemberSelfMealToggle_andLeftMemberHistoryVisibility_enforcedEndToEnd() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "selfmeal-owner-$uniqueSuffix@test.com"
        val memberEmail = "selfmeal-member-$uniqueSuffix@test.com"
        val activeOtherEmail = "selfmeal-active-$uniqueSuffix@test.com"

        val ownerUid = signInTestUser(ownerEmail)
        val ownerRepo = MessRepository(firestore, auth)
        val mess = try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.createMess(
                    messName = "SelfMeal Mess $uniqueSuffix",
                    messAddress = "Banani",
                    adminName = "Owner",
                    adminPhone = "01711000010",
                    adminEmail = ownerEmail
                ).getOrThrow()
            }
        } finally {
            ownerRepo.stopMessListeners()
        }

        // Two members join
        val memberUid = signInTestUser(memberEmail)
        val memberJoinRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                memberJoinRepo.submitJoinRequest(
                    identifier = mess.name,
                    secretKey = mess.secretKey,
                    name = "Tariq",
                    email = memberEmail,
                    phone = "01811000011",
                    address = "Room 3",
                    idType = "NID",
                    idNumber = "111222"
                ).getOrThrow()
            }
        } finally {
            memberJoinRepo.stopMessListeners()
        }

        val activeOtherUid = signInTestUser(activeOtherEmail)
        val otherJoinRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                otherJoinRepo.submitJoinRequest(
                    identifier = mess.name,
                    secretKey = mess.secretKey,
                    name = "Karim",
                    email = activeOtherEmail,
                    phone = "01911000012",
                    address = "Room 4",
                    idType = "NID",
                    idNumber = "333444"
                ).getOrThrow()
            }
        } finally {
            otherJoinRepo.stopMessListeners()
        }

        // Owner approves both and disables allowMemberSelfMeal
        signInTestUser(ownerEmail)
        val adminRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { adminRepo.syncAuthenticatedUser(ownerUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                adminRepo.members.first { list -> list.any { it.uid == memberUid } && list.any { it.uid == activeOtherUid } }
            }
            withTimeout(DEFAULT_TIMEOUT_MS) { adminRepo.updateMemberStatus(memberUid, "ACTIVE") }
            withTimeout(DEFAULT_TIMEOUT_MS) { adminRepo.updateMemberStatus(activeOtherUid, "ACTIVE") }

            val disableRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.updateMealSystem(
                    mealCountPerDay = 3,
                    enabledMealSlots = listOf("BREAKFAST", "LUNCH", "DINNER"),
                    customMealName = "",
                    allowMemberSelfMeal = false
                )
            }
            assertTrue(disableRes.isSuccess)
        } finally {
            adminRepo.stopMessListeners()
        }

        // Ordinary member is blocked from self-toggling daily meal
        signInTestUser(memberEmail)
        val blockedRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { blockedRepo.syncAuthenticatedUser(memberUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                blockedRepo.currentMess.first { it != null && !it.allowMemberSelfMeal }
            }
            val blockedToggle = withTimeout(DEFAULT_TIMEOUT_MS) {
                blockedRepo.toggleDailyMeal(MealSlot.LUNCH, true, "2026-11-18")
            }
            assertTrue("Expected member self-toggle to be blocked when allowMemberSelfMeal=false", blockedToggle.isFailure)
        } finally {
            blockedRepo.stopMessListeners()
        }

        // Owner re-enables self-meal, records meal for Tariq, then removes Tariq (LEFT)
        signInTestUser(ownerEmail)
        val adminRepo2 = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { adminRepo2.syncAuthenticatedUser(ownerUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                adminRepo2.members.first { list -> list.any { it.uid == memberUid && it.status == "ACTIVE" } }
            }
            withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo2.addMealEntry(
                    MealEntry(
                        messId = mess.id,
                        date = "2026-10-15",
                        memberUid = memberUid,
                        memberName = "Tariq",
                        lunch = 1.0,
                        dinner = 1.0,
                        totalMeals = 2.0,
                        updatedBy = "Owner"
                    )
                )
            }
            withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo2.removeMember(memberUid, "Moved out")
            }
        } finally {
            adminRepo2.stopMessListeners()
        }

        // Remaining active member (Karim) still receives LEFT member Tariq and Tariq's October meal
        signInTestUser(activeOtherEmail)
        val activeRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { activeRepo.syncAuthenticatedUser(activeOtherUid) }
            val syncedMembers = withTimeout(FLOW_TIMEOUT_MS) {
                activeRepo.members.first { list -> list.any { it.uid == memberUid && it.status == "LEFT" } }
            }
            val syncedLeft = syncedMembers.first { it.uid == memberUid }
            assertEquals("LEFT", syncedLeft.status)
            assertTrue((syncedLeft.leftAt ?: 0L) > 0L)

            val syncedMeals = withTimeout(FLOW_TIMEOUT_MS) {
                activeRepo.meals.first { list -> list.any { it.memberUid == memberUid && it.date == "2026-10-15" } }
            }
            assertEquals(2.0, syncedMeals.first { it.memberUid == memberUid }.totalMeals, 0.001)
        } finally {
            activeRepo.stopMessListeners()
        }
    }

    @Test
    fun mealOffRequest_memberSubmitsAndAdminAccepts_keepsApprovedDatesAtZeroAndBlocksMemberToggle() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "mor-owner-$uniqueSuffix@test.com"
        val memberEmail = "mor-member-$uniqueSuffix@test.com"

        val ownerUid = signInTestUser(ownerEmail)
        val ownerRepo = MessRepository(firestore, auth)
        val mess = try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.createMess(
                    messName = "MealOff Mess $uniqueSuffix",
                    messAddress = "Dhaka",
                    adminName = "Owner",
                    adminPhone = "01711000020",
                    adminEmail = ownerEmail
                ).getOrThrow()
            }
        } finally {
            ownerRepo.stopMessListeners()
        }

        val memberUid = signInTestUser(memberEmail)
        val joinRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                joinRepo.submitJoinRequest(
                    identifier = mess.name,
                    secretKey = mess.secretKey,
                    name = "Sohel",
                    email = memberEmail,
                    phone = "01811000021",
                    address = "Room 5",
                    idType = "NID",
                    idNumber = "778899"
                ).getOrThrow()
            }
        } finally {
            joinRepo.stopMessListeners()
        }

        // Approve member
        signInTestUser(ownerEmail)
        val adminRepo1 = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { adminRepo1.syncAuthenticatedUser(ownerUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                adminRepo1.members.first { list -> list.any { it.uid == memberUid && it.status == "PENDING" } }
            }
            withTimeout(DEFAULT_TIMEOUT_MS) { adminRepo1.updateMemberStatus(memberUid, "ACTIVE") }
        } finally {
            adminRepo1.stopMessListeners()
        }

        // Member turns ON Lunch & Dinner on 2026-11-20, then submits Meal Off Request for 2026-11-20..2026-11-21
        signInTestUser(memberEmail)
        val memberRepo = MessRepository(firestore, auth)
        val createdRequestId = try {
            withTimeout(DEFAULT_TIMEOUT_MS) { memberRepo.syncAuthenticatedUser(memberUid) }
            withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo.toggleDailyMeal(MealSlot.LUNCH, true, "2026-11-20").getOrThrow()
                memberRepo.toggleDailyMeal(MealSlot.DINNER, true, "2026-11-20").getOrThrow()
            }
            val submitRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo.submitMealOffRequest(
                    startDate = "2026-11-20",
                    endDate = "2026-11-21",
                    slots = listOf("LUNCH", "DINNER"),
                    allSlots = false,
                    reason = "Travel"
                )
            }
            assertTrue("Expected meal off request submission to succeed, got ${submitRes.exceptionOrNull()}", submitRes.isSuccess)
            submitRes.getOrThrow().id
        } finally {
            memberRepo.stopMessListeners()
        }

        // Admin approves the request -> meals on both days become 0.0 for approved slots
        signInTestUser(ownerEmail)
        val adminRepo2 = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { adminRepo2.syncAuthenticatedUser(ownerUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                adminRepo2.mealOffRequests.first { list -> list.any { it.id == createdRequestId && it.status == "PENDING" } }
            }
            val approveRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo2.reviewMealOffRequest(createdRequestId, approved = true)
            }
            assertTrue("Expected Admin reviewMealOffRequest(true) to succeed, got ${approveRes.exceptionOrNull()}", approveRes.isSuccess)

            val day1Meal = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).collection("meals")
                    .document("2026-11-20_$memberUid").get().await()
            }
            assertEquals(0.0, day1Meal.getDouble("lunch") ?: -1.0, 0.001)
            assertEquals(0.0, day1Meal.getDouble("dinner") ?: -1.0, 0.001)
            assertEquals(0.0, day1Meal.getDouble("totalMeals") ?: -1.0, 0.001)

            val day2Meal = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).collection("meals")
                    .document("2026-11-21_$memberUid").get().await()
            }
            assertTrue(day2Meal.exists())
            assertEquals(0.0, day2Meal.getDouble("lunch") ?: -1.0, 0.001)
            assertEquals(0.0, day2Meal.getDouble("dinner") ?: -1.0, 0.001)
        } finally {
            adminRepo2.stopMessListeners()
        }

        // Member cannot toggle LUNCH back ON while approved off
        signInTestUser(memberEmail)
        val memberRepo2 = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { memberRepo2.syncAuthenticatedUser(memberUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                memberRepo2.mealOffRequests.first { list -> list.any { it.id == createdRequestId && it.status == "APPROVED" } }
            }
            val blocked = withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo2.toggleDailyMeal(MealSlot.LUNCH, true, "2026-11-20")
            }
            assertTrue("Expected approved meal off slot to block member self-toggle", blocked.isFailure)
        } finally {
            memberRepo2.stopMessListeners()
        }
    }

    @Test
    fun mealRequest_mixedOffAndExtra_andLeaveRequestApproval_workEndToEnd() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "mix-owner-$uniqueSuffix@test.com"
        val memberEmail = "mix-member-$uniqueSuffix@test.com"

        val ownerUid = signInTestUser(ownerEmail)
        val ownerRepo = MessRepository(firestore, auth)
        val mess = try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.createMess(
                    messName = "Mixed Req Mess $uniqueSuffix",
                    messAddress = "Dhaka",
                    adminName = "Owner",
                    adminPhone = "01711000030",
                    adminEmail = ownerEmail
                ).getOrThrow()
            }
        } finally {
            ownerRepo.stopMessListeners()
        }

        val memberUid = signInTestUser(memberEmail)
        val joinRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                joinRepo.submitJoinRequest(
                    identifier = mess.name,
                    secretKey = mess.secretKey,
                    name = "Tariq",
                    email = memberEmail,
                    phone = "01811000031",
                    address = "Room 7",
                    idType = "NID",
                    idNumber = "665544"
                ).getOrThrow()
            }
        } finally {
            joinRepo.stopMessListeners()
        }

        signInTestUser(ownerEmail)
        val adminApproveRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { adminApproveRepo.syncAuthenticatedUser(ownerUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                adminApproveRepo.members.first { list -> list.any { it.uid == memberUid && it.status == "PENDING" } }
            }
            withTimeout(DEFAULT_TIMEOUT_MS) { adminApproveRepo.updateMemberStatus(memberUid, "ACTIVE") }
        } finally {
            adminApproveRepo.stopMessListeners()
        }

        // Member submits one-shot Meal Request with mixed OFF (Breakfast=0) & EXTRA (Lunch=2) + Leave Request
        signInTestUser(memberEmail)
        val memberRepo = MessRepository(firestore, auth)
        val createdMealReqId: String
        val createdLeaveReqId: String
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { memberRepo.syncAuthenticatedUser(memberUid) }
            val mealReqRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo.submitMealRequest(
                    dayPlans = listOf(
                        com.example.data.model.MealDayPlan(
                            date = "2026-11-22",
                            slots = mapOf("BREAKFAST" to 0, "LUNCH" to 2, "DINNER" to 1)
                        ),
                        com.example.data.model.MealDayPlan(
                            date = "2026-11-23",
                            slots = mapOf("BREAKFAST" to 0, "LUNCH" to 0, "DINNER" to 0)
                        )
                    ),
                    reason = "Guest lunch + away next day"
                )
            }
            assertTrue("Expected submitMealRequest to succeed, got ${mealReqRes.exceptionOrNull()}", mealReqRes.isSuccess)
            val createdReq = mealReqRes.getOrThrow()
            assertEquals("MIXED", createdReq.requestType)
            createdMealReqId = createdReq.id

            val leaveReqRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo.submitLeaveRequest(reason = "Shifting flat", netBalance = 120.0)
            }
            assertTrue("Expected submitLeaveRequest to succeed, got ${leaveReqRes.exceptionOrNull()}", leaveReqRes.isSuccess)
            createdLeaveReqId = leaveReqRes.getOrThrow().id
        } finally {
            memberRepo.stopMessListeners()
        }

        // Admin approves Meal Request (writes Breakfast=0, Lunch=2, Dinner=1 on 2026-11-22; all 0 on 2026-11-23)
        // and approves Leave Request (transitions member status to LEFT)
        signInTestUser(ownerEmail)
        val adminReviewRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { adminReviewRepo.syncAuthenticatedUser(ownerUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                adminReviewRepo.mealOffRequests.first { list -> list.any { it.id == createdMealReqId && it.status == "PENDING" } }
                adminReviewRepo.leaveRequests.first { list -> list.any { it.id == createdLeaveReqId && it.status == "PENDING" } }
            }

            val approveMeal = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminReviewRepo.reviewMealOffRequest(createdMealReqId, approved = true)
            }
            assertTrue("Expected meal review approve to succeed", approveMeal.isSuccess)

            val day22 = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).collection("meals")
                    .document("2026-11-22_$memberUid").get().await()
            }
            assertEquals(0.0, day22.getDouble("breakfast") ?: -1.0, 0.001)
            assertEquals(2.0, day22.getDouble("lunch") ?: -1.0, 0.001)
            assertEquals(1.0, day22.getDouble("dinner") ?: -1.0, 0.001)
            assertEquals(3.0, day22.getDouble("totalMeals") ?: -1.0, 0.001)

            val day23 = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).collection("meals")
                    .document("2026-11-23_$memberUid").get().await()
            }
            assertEquals(0.0, day23.getDouble("totalMeals") ?: -1.0, 0.001)

            val approveLeave = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminReviewRepo.reviewLeaveRequest(createdLeaveReqId, approved = true)
            }
            assertTrue("Expected leave review approve to succeed", approveLeave.isSuccess)

            val updatedMemberDoc = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).collection("members")
                    .document(memberUid).get().await()
            }
            assertEquals("LEFT", updatedMemberDoc.getString("status"))
        } finally {
            adminReviewRepo.stopMessListeners()
        }
    }

    @Test
    fun offlineMember_bazarRoster_cutoffLock_andCloseCycleCarryForward_workEndToEnd() = runBlocking {
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val ownerEmail = "f245-owner-$uniqueSuffix@test.com"
        val memberEmail = "f245-member-$uniqueSuffix@test.com"

        val ownerUid = signInTestUser(ownerEmail)
        val ownerRepo = MessRepository(firestore, auth)
        val mess = try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                ownerRepo.createMess(
                    messName = "Feature Mess $uniqueSuffix",
                    messAddress = "Banani",
                    adminName = "Owner",
                    adminPhone = "01711000040",
                    adminEmail = ownerEmail,
                    openingFund = 200.0
                ).getOrThrow()
            }
        } finally {
            ownerRepo.stopMessListeners()
        }

        // Join active member
        val memberUid = signInTestUser(memberEmail)
        val joinRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                joinRepo.submitJoinRequest(
                    identifier = mess.name,
                    secretKey = mess.secretKey,
                    name = "Tariq",
                    email = memberEmail,
                    phone = "01811000041",
                    address = "Room 9",
                    idType = "NID",
                    idNumber = "887766"
                ).getOrThrow()
            }
        } finally {
            joinRepo.stopMessListeners()
        }

        signInTestUser(ownerEmail)
        val adminRepo = MessRepository(firestore, auth)
        val offlineUid: String
        val savedDutyId: String
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { adminRepo.syncAuthenticatedUser(ownerUid) }
            withTimeout(FLOW_TIMEOUT_MS) {
                adminRepo.members.first { list -> list.any { it.uid == memberUid && it.status == "PENDING" } }
            }
            withTimeout(DEFAULT_TIMEOUT_MS) { adminRepo.updateMemberStatus(memberUid, "ACTIVE") }

            // Admin creates offline member without Gmail/code + opening deposit
            val offlineRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.addManualMember(
                    name = "Offline Monir",
                    phone = "01799887766",
                    address = "Room 12",
                    openingDeposit = 1000.0
                )
            }
            assertTrue("Expected addManualMember to succeed, got ${offlineRes.exceptionOrNull()}", offlineRes.isSuccess)
            val createdOffline = offlineRes.getOrThrow()
            assertTrue(createdOffline.isOffline)
            assertEquals("", createdOffline.email)
            offlineUid = createdOffline.uid

            // Update manual member info
            val editRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.updateManualMember(
                    memberUid = offlineUid,
                    name = "Monir Bhai",
                    phone = "01799887767",
                    address = "Room 12B"
                )
            }
            assertTrue("Expected updateManualMember to succeed, got ${editRes.exceptionOrNull()}", editRes.isSuccess)

            // Run 3-day auto-rotation, then assign today specifically to memberUid
            val today = com.example.util.MessDateHelper.currentMessDateIso()
            val autoRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.autoAssignBazarRoster(today, 3)
            }
            assertTrue("Expected autoAssignBazarRoster to succeed", autoRes.isSuccess)
            assertEquals(3, autoRes.getOrThrow())

            val saveDutyRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.saveBazarDuty(today, memberUid, "Buy fish")
            }
            assertTrue("Expected saveBazarDuty to succeed, got ${saveDutyRes.exceptionOrNull()}", saveDutyRes.isSuccess)
            savedDutyId = saveDutyRes.getOrThrow().id

            // Enable cutoff & configure low fund alert -> verify member blocked on yesterday
            val settingsRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.updateMealSystem(
                    mealCountPerDay = 3,
                    enabledMealSlots = listOf("BREAKFAST", "LUNCH", "DINNER"),
                    customMealName = "",
                    cycleStartDate = "2026-11-01",
                    cycleEndDate = "2026-11-30",
                    allowMemberSelfMeal = true,
                    lowFundAlertEnabled = true,
                    lowFundThreshold = 500.0,
                    mealCutoffEnabled = true,
                    breakfastCutoffHour = 7,
                    lunchCutoffHour = 11,
                    dinnerCutoffHour = 17
                )
            }
            assertTrue("Expected extended updateMealSystem to succeed", settingsRes.isSuccess)

            // Record expense & meal for Monir in Nov cycle, then close month into Dec
            withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.addMealEntry(
                    MealEntry(
                        messId = mess.id,
                        date = "2026-11-15",
                        memberUid = offlineUid,
                        memberName = "Monir Bhai",
                        lunch = 2.0,
                        totalMeals = 2.0,
                        updatedBy = "Owner"
                    )
                )
                adminRepo.addExpense(
                    MarketExpense(
                        messId = mess.id,
                        amount = 300.0,
                        description = "Rice",
                        date = "2026-11-15",
                        category = "GENERAL",
                        recordedBy = "Owner"
                    )
                )
            }

            // Wait for opening deposit & meal/expense listeners to sync before close
            withTimeout(FLOW_TIMEOUT_MS) {
                adminRepo.deposits.first { list -> list.any { it.memberUid == offlineUid } }
                adminRepo.meals.first { list -> list.any { it.memberUid == offlineUid } }
                adminRepo.expenses.first { list -> list.any { it.description == "Rice" } }
            }

            val closeRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.closeCycleAndCarryForward("2026-12-01", "2026-12-31")
            }
            assertTrue("Expected closeCycleAndCarryForward to succeed, got ${closeRes.exceptionOrNull()}", closeRes.isSuccess)
            assertTrue(closeRes.getOrThrow() >= 1)

            val updatedMess = withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("messes").document(mess.id).get().await()
            }
            assertEquals("2026-12-01", updatedMess.getString("cycleStartDate"))
            assertEquals("2026-12-31", updatedMess.getString("cycleEndDate"))
        } finally {
            adminRepo.stopMessListeners()
        }

        // Assigned member can toggle own Bazar Duty completed, while past-cutoff meal toggle is denied
        signInTestUser(memberEmail)
        val memberRepo = MessRepository(firestore, auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) { memberRepo.syncAuthenticatedUser(memberUid) }
            val today = com.example.util.MessDateHelper.currentMessDateIso()
            withTimeout(FLOW_TIMEOUT_MS) {
                memberRepo.bazarRoster.first { list -> list.any { it.date == today && it.memberUid == memberUid } }
            }
            val toggleDoneRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo.toggleBazarCompleted(savedDutyId, true)
            }
            assertTrue("Expected assigned member toggleBazarCompleted to succeed, got ${toggleDoneRes.exceptionOrNull()}", toggleDoneRes.isSuccess)

            val pastLocked = withTimeout(DEFAULT_TIMEOUT_MS) {
                memberRepo.toggleDailyMeal(MealSlot.LUNCH, true, "2026-11-01")
            }
            assertTrue("Expected past date toggle when mealCutoffEnabled=true to fail", pastLocked.isFailure)
        } finally {
            memberRepo.stopMessListeners()
        }
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 6000L
        const val FLOW_TIMEOUT_MS = 4000L
    }
}
