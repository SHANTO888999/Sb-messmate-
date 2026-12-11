package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.SessionCache
import com.example.data.model.Mess
import com.example.data.model.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalTopNotification
import com.example.ui.components.PhoneInputField
import com.example.ui.components.countryCodesList
import com.example.ui.theme.*
import com.example.util.LocalLanguage
import com.example.util.PhotoStorageHelper
import com.example.util.str
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private enum class FullscreenPhotoType {
    COVER,
    PROFILE
}

private fun parseStoredPhone(rawPhone: String): Triple<String, String, String> {
    val trimmed = rawPhone.trim()
    if (trimmed.isBlank()) return Triple("+88", "🇧🇩", "")
    val sortedCodes = countryCodesList.sortedByDescending { it.code.length }
    val matched = sortedCodes.firstOrNull { trimmed.startsWith(it.code) }
    return if (matched != null) {
        val localDigits = trimmed.removePrefix(matched.code).trim().filter { it.isDigit() }.take(11)
        Triple(matched.code, matched.flag, localDigits)
    } else {
        Triple("+88", "🇧🇩", trimmed.filter { it.isDigit() }.take(11))
    }
}

@Composable
fun AdminProfileScreen(
    mess: Mess?,
    currentProfile: UserProfile?,
    adminName: String,
    adminEmail: String,
    adminPhone: String,
    photoUrl: String?,
    onUpdateProfilePhoto: (String) -> Unit,
    onSaveProfileDetails: (
        fullName: String,
        phone: String,
        messName: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, onSuccess, _ -> onSuccess() }
) {
    val langState = LocalLanguage.current
    ProfileEditScreen(
        mess = mess,
        currentProfile = currentProfile,
        userName = adminName,
        userEmail = adminEmail,
        userPhone = adminPhone,
        photoUrl = photoUrl,
        isAdmin = true,
        roleLabel = langState.translateRole("ADMIN"),
        onUpdateProfilePhoto = onUpdateProfilePhoto,
        onSaveProfileDetails = onSaveProfileDetails
    )
}

@Composable
fun ProfileEditScreen(
    mess: Mess?,
    currentProfile: UserProfile?,
    userName: String,
    userEmail: String,
    userPhone: String,
    photoUrl: String?,
    isAdmin: Boolean,
    roleLabel: String,
    onUpdateProfilePhoto: (String) -> Unit,
    onSaveProfileDetails: (
        fullName: String,
        phone: String,
        messName: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, onSuccess, _ -> onSuccess() },
    onOpenMealOffRequest: (() -> Unit)? = null,
    mealOffRequestCount: Int = 0
) {
    val context = LocalContext.current
    val topNotification = LocalTopNotification.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val sessionCache = remember(context) { SessionCache(context) }

    val authUser = Firebase.auth.currentUser
    val uid = currentProfile?.uid?.takeIf { it.isNotBlank() }
        ?: authUser?.uid
        ?: (if (isAdmin) mess?.ownerUid else null)
        ?: ""

    var coverPhotoUrl by remember(uid) { mutableStateOf(sessionCache.loadCoverPhotoUrl(uid)) }
    var savedPasswordNote by remember(uid) { mutableStateOf(sessionCache.loadPasswordNote(uid)) }
    var revealPassword by remember { mutableStateOf(false) }

    val initialPhoneParsed = remember(uid, userPhone) { parseStoredPhone(userPhone) }
    var nameInput by remember(uid) { mutableStateOf(userName) }
    var messNameInput by remember(uid) { mutableStateOf(mess?.name.orEmpty()) }
    var selectedCountryCode by remember(uid) { mutableStateOf(initialPhoneParsed.first) }
    var selectedCountryFlag by remember(uid) { mutableStateOf(initialPhoneParsed.second) }
    var phoneDigitsInput by remember(uid) { mutableStateOf(initialPhoneParsed.third) }
    var hasLocalEdits by remember(uid) { mutableStateOf(false) }
    var isSavingProfile by remember { mutableStateOf(false) }
    var profileSaveError by remember { mutableStateOf<String?>(null) }
    var profileSaveSuccess by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(userName, userPhone, mess?.name) {
        if (!hasLocalEdits) {
            nameInput = userName
            if (!mess?.name.isNullOrBlank()) {
                messNameInput = mess?.name.orEmpty()
            }
            val parsed = parseStoredPhone(userPhone)
            selectedCountryCode = parsed.first
            selectedCountryFlag = parsed.second
            phoneDigitsInput = parsed.third
        }
    }

    var viewerPhotoType by remember { mutableStateOf<FullscreenPhotoType?>(null) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var showDialogPassword by remember { mutableStateOf(false) }
    var isUpdatingPassword by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    val hasEmailProvider = remember(authUser) {
        authUser?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } == true
    }

    val profilePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            val persisted = PhotoStorageHelper.persistProfileAvatarDataUri(context, it, uid)
            onUpdateProfilePhoto(persisted)
            topNotification.showSuccess("Profile photo updated!")
        }
    }

    val coverPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            val persisted = PhotoStorageHelper.persistPickedImage(
                context,
                it,
                "cover_${uid.ifBlank { "user" }}_${System.currentTimeMillis()}.jpg"
            )
            coverPhotoUrl = persisted
            sessionCache.saveCoverPhotoUrl(uid, persisted)
            topNotification.showSuccess("Cover photo updated!")
        }
    }

    val displayName = nameInput.ifBlank { userName }.ifBlank { if (isAdmin) "Mess Admin" else "Mess Resident" }
    val initials = remember(displayName) {
        displayName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { if (isAdmin) "AD" else "MB" }
    }

    // Full-screen photo viewer dialog
    viewerPhotoType?.let { type ->
        val isCover = type == FullscreenPhotoType.COVER
        val targetImage = if (isCover) coverPhotoUrl else photoUrl
        Dialog(
            onDismissRequest = { viewerPhotoType = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f))
                    .testTag("admin_photo_lightbox_dialog")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCover) str("cover_photo") else str("profile_photo"),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                if (isCover) {
                                    coverPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                } else {
                                    profilePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = CyanGlow.copy(alpha = 0.22f),
                                contentColor = CyanGlowLight
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isCover) str("change_cover") else str("change_profile_photo"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = { viewerPhotoType = null },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("admin_photo_lightbox_close")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = str("close"), tint = Color.White)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 84.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (!targetImage.isNullOrBlank()) {
                        AsyncImage(
                            model = PhotoStorageHelper.resolveImageModel(targetImage),
                            contentDescription = if (isCover) str("cover_photo") else str("profile_photo"),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                        )
                    } else {
                        Surface(
                            shape = if (isCover) RoundedCornerShape(20.dp) else CircleShape,
                            color = Color(0xFF0E2239),
                            border = BorderStroke(2.dp, CyanGlow.copy(alpha = 0.5f)),
                            modifier = if (isCover) Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                            else Modifier.size(220.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0B253A), Color(0xFF082F49), Color(0xFF064E3B))
                                    )
                                )
                            ) {
                                if (isCover) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.Landscape, contentDescription = null, tint = CyanGlowLight, modifier = Modifier.size(56.dp))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(str("no_cover_photo"), color = TextSecondary, fontSize = 14.sp)
                                    }
                                } else {
                                    Text(
                                        text = initials,
                                        color = CyanGlowLight,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 68.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Set / Update Password Dialog
    if (showPasswordDialog) {
        AlertDialog(
            onDismissRequest = { if (!isUpdatingPassword) showPasswordDialog = false },
            containerColor = Slate900,
            titleContentColor = TextPrimary,
            title = {
                Text(
                    text = if (hasEmailProvider || !savedPasswordNote.isNullOrBlank()) str("update_login_password") else str("set_login_password"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newPasswordInput,
                        onValueChange = {
                            newPasswordInput = it
                            passwordError = null
                        },
                        label = { Text(str("new_password")) },
                        placeholder = { Text(str("min_6_chars")) },
                        singleLine = true,
                        visualTransformation = if (showDialogPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showDialogPassword = !showDialogPassword }) {
                                Icon(
                                    imageVector = if (showDialogPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle visibility",
                                    tint = TextSecondary
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPasswordInput,
                        onValueChange = {
                            confirmPasswordInput = it
                            passwordError = null
                        },
                        label = { Text(str("confirm_password")) },
                        singleLine = true,
                        visualTransformation = if (showDialogPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!passwordError.isNullOrBlank()) {
                        Text(text = passwordError!!, color = RoseGlow, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isUpdatingPassword,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                    onClick = {
                        if (newPasswordInput.length < 6) {
                            passwordError = "Password must be at least 6 characters"
                            return@Button
                        }
                        if (newPasswordInput != confirmPasswordInput) {
                            passwordError = "Passwords do not match"
                            return@Button
                        }
                        val user = Firebase.auth.currentUser
                        if (user == null) {
                            passwordError = "Active session required"
                            return@Button
                        }
                        coroutineScope.launch {
                            isUpdatingPassword = true
                            try {
                                val linkedEmail = user.email ?: userEmail
                                if (hasEmailProvider) {
                                    user.updatePassword(newPasswordInput).await()
                                } else {
                                    val cred = EmailAuthProvider.getCredential(linkedEmail, newPasswordInput)
                                    user.linkWithCredential(cred).await()
                                }
                                sessionCache.savePasswordNote(uid, newPasswordInput)
                                savedPasswordNote = newPasswordInput
                                showPasswordDialog = false
                                newPasswordInput = ""
                                confirmPasswordInput = ""
                                topNotification.showSuccess("Password saved to your account!")
                            } catch (_: FirebaseAuthRecentLoginRequiredException) {
                                passwordError = "For security, please sign out and sign in again before changing your password."
                            } catch (e: Exception) {
                                passwordError = e.localizedMessage ?: "Failed to update password"
                            } finally {
                                isUpdatingPassword = false
                            }
                        }
                    }
                ) {
                    Text(if (isUpdatingPassword) str("saving") else str("save_password"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isUpdatingPassword,
                    onClick = { showPasswordDialog = false }
                ) {
                    Text(str("cancel"), color = TextSecondary)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_profile_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Cover Photo + Overlapping Avatar Hero
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Cover Photo Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(172.dp)
                            .clickable { viewerPhotoType = FullscreenPhotoType.COVER }
                            .testTag("admin_cover_photo_box")
                    ) {
                        if (!coverPhotoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = PhotoStorageHelper.resolveImageModel(coverPhotoUrl),
                                contentDescription = "Cover Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(0xFF071B30),
                                                Color(0xFF0C3547),
                                                Color(0xFF064E3B)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = CyanGlowLight.copy(alpha = 0.7f),
                                        modifier = Modifier.size(32.dp)
                                    )
                                    if (!mess?.name.isNullOrBlank()) {
                                        Text(
                                            text = mess!!.name,
                                            color = Color.White.copy(alpha = 0.75f),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Slate950.copy(alpha = 0.85f))
                                    )
                                )
                        )

                        // Edit Cover Button (bottom right of cover)
                        Surface(
                            onClick = {
                                coverPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Slate950.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .heightIn(min = 40.dp)
                                .testTag("admin_edit_cover_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = CyanGlowLight, modifier = Modifier.size(15.dp))
                                Text(str("edit_cover"), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(48.dp))
                }

                // Overlapping Profile Avatar
                Box(
                    modifier = Modifier
                        .padding(start = 18.dp, top = 122.dp)
                        .size(96.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(94.dp)
                            .clip(CircleShape)
                            .background(Slate950)
                            .padding(3.5.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, Brush.linearGradient(listOf(CyanGlow, EmeraldGlow)), CircleShape)
                            .background(Slate850)
                            .clickable { viewerPhotoType = FullscreenPhotoType.PROFILE }
                            .testTag("admin_profile_photo_box"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = PhotoStorageHelper.resolveImageModel(photoUrl),
                                contentDescription = "Profile Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Text(
                                text = initials,
                                color = CyanGlowLight,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 28.sp
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            profilePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = CircleShape,
                        color = CyanGlow,
                        border = BorderStroke(2.5.dp, Slate950),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(34.dp)
                            .testTag("admin_edit_profile_photo_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = "Update Profile Photo",
                                tint = Color.Black,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            // Headline Identity right beneath Avatar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = if (isAdmin) Icons.Default.Verified else Icons.Default.AccountCircle,
                        contentDescription = roleLabel,
                        tint = if (isAdmin) CyanGlow else EmeraldGlowLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = roleLabel,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // 2. Editable Profile Details (Name, Phone Number + Mess Name for Admin)
        item {
            Text(
                text = str("profile_section"),
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
        }

        item {
            GlassCard(
                borderColor = EmeraldGlow.copy(alpha = 0.42f),
                backgroundColor = Slate850,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = {
                            nameInput = it
                            hasLocalEdits = true
                            profileSaveError = null
                            profileSaveSuccess = null
                        },
                        label = { Text(str("full_name_label")) },
                        placeholder = { Text(str("full_name_label")) },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null, tint = CyanGlow)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanGlow,
                            unfocusedBorderColor = Slate600
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_edit_name_input")
                    )

                    if (isAdmin) {
                        OutlinedTextField(
                            value = messNameInput,
                            onValueChange = {
                                messNameInput = it
                                hasLocalEdits = true
                                profileSaveError = null
                                profileSaveSuccess = null
                            },
                            label = { Text(str("mess_name_label")) },
                            placeholder = { Text(str("mess_name_label")) },
                            leadingIcon = {
                                Icon(Icons.Default.HomeWork, contentDescription = null, tint = EmeraldGlowLight)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldGlow,
                                unfocusedBorderColor = Slate600
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_edit_mess_name_input")
                        )
                    }

                    PhoneInputField(
                        phone = phoneDigitsInput,
                        onPhoneChange = {
                            phoneDigitsInput = it
                            hasLocalEdits = true
                            profileSaveError = null
                            profileSaveSuccess = null
                        },
                        selectedCode = selectedCountryCode,
                        selectedFlag = selectedCountryFlag,
                        onCountryCodeChange = { code, flag ->
                            selectedCountryCode = code
                            selectedCountryFlag = flag
                            hasLocalEdits = true
                            profileSaveError = null
                            profileSaveSuccess = null
                        },
                        label = str("phone"),
                        placeholder = "017XXXXXXXX",
                        imeAction = ImeAction.Done,
                        onImeAction = { focusManager.clearFocus() },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "profile_edit_phone_input"
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!profileSaveError.isNullOrBlank()) {
                    Text(
                        text = profileSaveError!!,
                        color = RoseGlow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("profile_edit_error_text")
                    )
                }

                if (!profileSaveSuccess.isNullOrBlank()) {
                    Text(
                        text = profileSaveSuccess!!,
                        color = EmeraldGlowLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("profile_edit_success_text")
                    )
                }

                Button(
                    onClick = {
                        focusManager.clearFocus()
                        val cleanName = nameInput.trim()
                        val cleanMessName = messNameInput.trim()
                        val cleanDigits = phoneDigitsInput.filter { it.isDigit() }
                        if (cleanName.isBlank()) {
                            profileSaveError = "Please enter your name"
                            return@Button
                        }
                        if (isAdmin && cleanMessName.isBlank()) {
                            profileSaveError = "Please enter your mess name"
                            return@Button
                        }
                        if (cleanDigits.isNotEmpty() && cleanDigits.length < 7) {
                            profileSaveError = "Please enter a valid mobile number"
                            return@Button
                        }
                        val formattedPhone = if (cleanDigits.isBlank()) "" else "$selectedCountryCode $cleanDigits"
                        isSavingProfile = true
                        profileSaveError = null
                        profileSaveSuccess = null
                        onSaveProfileDetails(
                            cleanName,
                            formattedPhone,
                            if (isAdmin) cleanMessName else null,
                            {
                                isSavingProfile = false
                                hasLocalEdits = false
                                profileSaveSuccess = "Profile updated successfully!"
                                topNotification.showSuccess("Profile updated!")
                            },
                            { err ->
                                isSavingProfile = false
                                profileSaveError = err
                                topNotification.showError(err)
                            }
                        )
                    },
                    enabled = !isSavingProfile,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldGlow,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_edit_save_button")
                ) {
                    if (isSavingProfile) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.Black,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(str("saving_changes"), fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(str("save_profile_changes"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Unchangeable Account Gmail Identity Card (Mess Name is editable by Admin above)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = str("account_section"),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp)
                )

                GlassCard(
                    borderColor = CyanGlow.copy(alpha = 0.35f),
                    backgroundColor = Slate850,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (!isAdmin) {
                            LockedIdentityRow(
                                icon = Icons.Default.HomeWork,
                                iconTint = EmeraldGlowLight,
                                label = str("mess_name_label"),
                                value = mess?.name?.ifBlank { "SB-MessMate" } ?: "SB-MessMate",
                                showLock = false,
                                testTag = "admin_profile_locked_mess_name"
                            )
                            HorizontalDivider(color = Slate700.copy(alpha = 0.7f))
                        }

                        LockedIdentityRow(
                            icon = Icons.Default.Email,
                            iconTint = CyanGlowLight,
                            label = str("email"),
                            value = userEmail.ifBlank { authUser?.email ?: str("not_linked") },
                            showLock = true,
                            testTag = "admin_profile_locked_gmail"
                        )
                    }
                }
            }
        }

        if (!isAdmin && onOpenMealOffRequest != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassCard(
                        borderColor = AmberGlow.copy(alpha = 0.45f),
                        backgroundColor = Slate850,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = str("meal_off_request"),
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (mealOffRequestCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = AmberGlow.copy(alpha = 0.18f),
                                        border = BorderStroke(1.dp, AmberGlow.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = mealOffRequestCount.toString(),
                                            color = AmberGlow,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = onOpenMealOffRequest,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberGlow.copy(alpha = 0.2f),
                                    contentColor = AmberGlow
                                ),
                                border = BorderStroke(1.dp, AmberGlow.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_meal_off_request_button")
                            ) {
                                Icon(Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = str("send_meal_off_request"),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Password Status & Controls
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = str("security_section"),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp)
                )

                GlassCard(
                    borderColor = PurpleGlow.copy(alpha = 0.4f),
                    backgroundColor = Slate850,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PurpleGlow.copy(alpha = 0.16f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Password, contentDescription = null, tint = PurpleGlowLight, modifier = Modifier.size(20.dp))
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = str("password_label"),
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val displayedPass = when {
                                    !savedPasswordNote.isNullOrBlank() && revealPassword -> savedPasswordNote!!
                                    !savedPasswordNote.isNullOrBlank() -> "•".repeat(savedPasswordNote!!.length.coerceIn(6, 14))
                                    hasEmailProvider -> str("configured")
                                    else -> str("not_set")
                                }
                                Text(
                                    text = displayedPass,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    modifier = Modifier.testTag("admin_profile_password_value")
                                )
                            }

                            if (!savedPasswordNote.isNullOrBlank()) {
                                IconButton(
                                    onClick = { revealPassword = !revealPassword },
                                    modifier = Modifier.testTag("admin_profile_toggle_password_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (revealPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (revealPassword) "Hide password" else "Show password",
                                        tint = CyanGlowLight
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                passwordError = null
                                showPasswordDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanGlow.copy(alpha = 0.18f),
                                contentColor = CyanGlowLight
                            ),
                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_profile_manage_password_button")
                        ) {
                            Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hasEmailProvider || !savedPasswordNote.isNullOrBlank()) str("change_password") else str("set_password"),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedIdentityRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    showLock: Boolean = true,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = iconTint.copy(alpha = 0.14f),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(19.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Text(
                text = value,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showLock) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Locked",
                tint = TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
