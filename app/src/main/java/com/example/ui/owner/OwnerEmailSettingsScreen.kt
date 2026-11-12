package com.example.ui.owner

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.network.EmailProviderConfig
import com.example.data.network.OwnerService
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
fun OwnerEmailSettingsScreen(
    ownerService: OwnerService
) {
    val coroutineScope = rememberCoroutineScope()
    var config by remember { mutableStateOf(EmailProviderConfig()) }

    var selectedProvider by remember { mutableStateOf("RESEND") }
    var senderName by remember { mutableStateOf("SB-MESSMATE") }
    var senderEmail by remember { mutableStateOf("SB-MESSMATE <onboarding@resend.dev>") }
    var verifiedDomain by remember { mutableStateOf("") }
    var isEnabled by remember { mutableStateOf(true) }

    // Resend
    var resendApiKeyInput by remember { mutableStateOf("") }

    // SMTP
    var smtpHost by remember { mutableStateOf("smtp.gmail.com") }
    var smtpPort by remember { mutableStateOf("465") }
    var smtpUser by remember { mutableStateOf("") }
    var smtpPassInput by remember { mutableStateOf("") }
    var smtpSecure by remember { mutableStateOf(true) }

    // Test Email Dialog / Section
    var testRecipient by remember { mutableStateOf("") }
    var isTestingEmail by remember { mutableStateOf(false) }
    var testResultMsg by remember { mutableStateOf<String?>(null) }
    var testSuccess by remember { mutableStateOf(false) }

    var isSaving by remember { mutableStateOf(false) }
    var saveStatusMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val (_, em) = ownerService.getConfig()
        config = em
        selectedProvider = em.provider
        senderName = em.senderName
        senderEmail = em.senderEmail
        verifiedDomain = em.verifiedDomain
        isEnabled = em.isEnabled
        smtpHost = em.smtpHost
        smtpPort = em.smtpPort.toString()
        smtpUser = em.smtpUser
        smtpSecure = em.smtpSecure
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(1.dp, Color(0xFF1E293B))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "TRANSACTIONAL EMAIL ENGINE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF06B6D4),
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Email Provider Configuration",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Configure live Resend API or Gmail SMTP credentials for real 6-digit OTP delivery.",
                    fontSize = 11.sp,
                    color = Slate400
                )
            }
        }

        // Service Enabled Toggle
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(1.dp, Color(0xFF1E293B))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Email Delivery Service", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                    Text(
                        text = if (isEnabled) "Active: Dispatching transactional OTPs to Gmail" else "Suspended: Emails blocked",
                        fontSize = 11.sp,
                        color = if (isEnabled) Color(0xFF10B981) else Color(0xFFEF4444)
                    )
                }
                Switch(
                    checked = isEnabled,
                    onCheckedChange = { isEnabled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF06B6D4))
                )
            }
        }

        // Provider Selector Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedProvider == "RESEND",
                onClick = { selectedProvider = "RESEND" },
                label = { Text("Resend API (Recommended)") },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFF0284C7),
                    selectedLabelColor = Color.White
                )
            )
            FilterChip(
                selected = selectedProvider == "SMTP",
                onClick = { selectedProvider = "SMTP" },
                label = { Text("Gmail / SMTP") },
                modifier = Modifier.weight(1f),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFF0284C7),
                    selectedLabelColor = Color.White
                )
            )
        }

        // Common Fields
        OutlinedTextField(
            value = senderName,
            onValueChange = { senderName = it },
            label = { Text("Sender Display Name", color = Slate400) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF06B6D4),
                unfocusedBorderColor = Slate800
            )
        )

        OutlinedTextField(
            value = senderEmail,
            onValueChange = { senderEmail = it },
            label = { Text("From Email Address", color = Slate400) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF06B6D4),
                unfocusedBorderColor = Slate800
            )
        )

        // Provider Specific Fields
        if (selectedProvider == "RESEND") {
            // Masked current key display
            if (config.maskedResendApiKey.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF1E293B).copy(alpha = 0.6f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(text = "Currently Stored Key:", fontSize = 10.sp, color = Slate400)
                        Text(text = config.maskedResendApiKey, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color(0xFF38BDF8))
                    }
                }
            }

            OutlinedTextField(
                value = resendApiKeyInput,
                onValueChange = { resendApiKeyInput = it },
                label = { Text("New Resend API Key (re_...)", color = Slate400) },
                placeholder = { Text("Leave blank to keep existing key", color = Slate500) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resend_api_key_input"),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF06B6D4),
                    unfocusedBorderColor = Slate800
                )
            )

            OutlinedTextField(
                value = verifiedDomain,
                onValueChange = { verifiedDomain = it },
                label = { Text("Verified Sending Domain (Optional)", color = Slate400) },
                placeholder = { Text("e.g. yourdomain.com", color = Slate500) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF06B6D4),
                    unfocusedBorderColor = Slate800
                )
            )
        } else {
            // SMTP Fields
            OutlinedTextField(
                value = smtpHost,
                onValueChange = { smtpHost = it },
                label = { Text("SMTP Host", color = Slate400) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF06B6D4),
                    unfocusedBorderColor = Slate800
                )
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = smtpPort,
                    onValueChange = { smtpPort = it },
                    label = { Text("Port", color = Slate400) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF06B6D4),
                        unfocusedBorderColor = Slate800
                    )
                )
                OutlinedTextField(
                    value = smtpUser,
                    onValueChange = { smtpUser = it },
                    label = { Text("SMTP Username / Email", color = Slate400) },
                    modifier = Modifier.weight(2f),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF06B6D4),
                        unfocusedBorderColor = Slate800
                    )
                )
            }

            if (config.maskedSmtpPass.isNotEmpty()) {
                Text(
                    text = "Current Stored Password: ${config.maskedSmtpPass}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = Slate400
                )
            }

            OutlinedTextField(
                value = smtpPassInput,
                onValueChange = { smtpPassInput = it },
                label = { Text("SMTP Password / Gmail 16-Char App Password", color = Slate400) },
                placeholder = { Text("Leave blank to keep existing password", color = Slate500) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smtp_password_input"),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF06B6D4),
                    unfocusedBorderColor = Slate800
                )
            )
        }

        // Save Configuration Button
        Button(
            onClick = {
                coroutineScope.launch {
                    isSaving = true
                    saveStatusMsg = null
                    val emailJson = JSONObject().apply {
                        put("provider", selectedProvider)
                        put("senderName", senderName)
                        put("senderEmail", senderEmail)
                        put("verifiedDomain", verifiedDomain)
                        put("isEnabled", isEnabled)
                        if (resendApiKeyInput.isNotBlank()) put("resendApiKey", resendApiKeyInput)
                        put("smtpHost", smtpHost)
                        put("smtpPort", smtpPort)
                        put("smtpUser", smtpUser)
                        if (smtpPassInput.isNotBlank()) put("smtpPass", smtpPassInput)
                        put("smtpSecure", smtpSecure)
                    }
                    val (ok, msg) = ownerService.saveConfig(emailConfig = emailJson, backendConfig = null)
                    isSaving = false
                    saveStatusMsg = msg
                    // Refresh config
                    val (_, em) = ownerService.getConfig()
                    config = em
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("save_email_config_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
            enabled = !isSaving
        ) {
            if (isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White)
            } else {
                Icon(imageVector = Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Email Provider Credentials", fontWeight = FontWeight.Bold)
            }
        }

        AnimatedVisibility(visible = saveStatusMsg != null) {
            Text(
                text = saveStatusMsg ?: "",
                fontSize = 12.sp,
                color = Color(0xFF10B981),
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = Slate800)
        Spacer(modifier = Modifier.height(4.dp))

        // Real Email Testing Sandbox
        Text(
            text = "LIVE EMAIL DISPATCH TEST",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Slate400,
            letterSpacing = 1.sp
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(1.dp, Color(0xFF1E293B))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Verify that transactional emails are reaching inboxes by dispatching a test email directly through the active provider.",
                    fontSize = 11.sp,
                    color = Slate400
                )

                OutlinedTextField(
                    value = testRecipient,
                    onValueChange = { testRecipient = it },
                    label = { Text("Recipient Test Gmail", color = Slate400) },
                    placeholder = { Text("e.g. yourownemail@gmail.com", color = Slate500) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_email_recipient_input"),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF38BDF8),
                        unfocusedBorderColor = Slate800
                    )
                )

                Button(
                    onClick = {
                        if (testRecipient.isBlank()) {
                            testResultMsg = "Please enter a test email recipient."
                            testSuccess = false
                            return@Button
                        }
                        coroutineScope.launch {
                            isTestingEmail = true
                            testResultMsg = null
                            val (ok, msg) = ownerService.testEmail(testRecipient)
                            isTestingEmail = false
                            testSuccess = ok
                            testResultMsg = msg
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("send_test_email_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                    enabled = !isTestingEmail
                ) {
                    if (isTestingEmail) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White)
                    } else {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Send Test Transactional Email", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                AnimatedVisibility(visible = testResultMsg != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = if (testSuccess) Color(0xFF10B981).copy(alpha = 0.15f) else Color(0xFFEF4444).copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, if (testSuccess) Color(0xFF10B981).copy(alpha = 0.3f) else Color(0xFFEF4444).copy(alpha = 0.3f))
                    ) {
                        Text(
                            text = testResultMsg ?: "",
                            fontSize = 11.sp,
                            color = if (testSuccess) Color(0xFFA7F3D0) else Color(0xFFFCA5A5),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}
