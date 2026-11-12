package com.example.ui.owner

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.example.data.network.BackendService
import com.example.data.network.OwnerService
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun OwnerBackendSettingsScreen(
    backendService: BackendService,
    ownerService: OwnerService
) {
    val coroutineScope = rememberCoroutineScope()
    var baseUrlInput by remember { mutableStateOf(BackendService.getRuntimeBaseUrl()) }
    var selectedRegion by remember { mutableStateOf(BackendService.getRuntimeRegion()) }

    var isTestingConnection by remember { mutableStateOf(false) }
    var testResultMsg by remember { mutableStateOf<String?>(null) }
    var testSuccess by remember { mutableStateOf(false) }

    var isTestingOtp by remember { mutableStateOf(false) }
    var otpTestMsg by remember { mutableStateOf<String?>(null) }

    var isSavingSettings by remember { mutableStateOf(false) }
    var saveStatusMsg by remember { mutableStateOf<String?>(null) }

    val regions = listOf("us-central1", "asia-east1", "asia-south1", "europe-west1")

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
                    text = "BACKEND CONFIGURATION CENTER",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF3B82F6),
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Cloud Functions & Gateway",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Manage Cloud Functions region, routing URL, and diagnostic endpoints.",
                    fontSize = 11.sp,
                    color = Slate400
                )
            }
        }

        // Region Selector
        Text(
            text = "CLOUD FUNCTIONS REGION",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Slate400,
            letterSpacing = 1.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            regions.forEach { reg ->
                FilterChip(
                    selected = selectedRegion == reg,
                    onClick = {
                        selectedRegion = reg
                        baseUrlInput = "https://$reg-sb-messmate-523be.cloudfunctions.net"
                    },
                    label = { Text(reg, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF2563EB),
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        // Base URL Input
        OutlinedTextField(
            value = baseUrlInput,
            onValueChange = { baseUrlInput = it },
            label = { Text("Cloud Functions Base URL", color = Slate400) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("backend_base_url_input"),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF3B82F6),
                unfocusedBorderColor = Slate800
            )
        )

        // Save Backend URL & Region Button
        Button(
            onClick = {
                backendService.saveBackendSettings(baseUrlInput.trim(), selectedRegion)
                saveStatusMsg = "Base URL saved. Active URL: ${BackendService.getRuntimeBaseUrl()}"
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("save_backend_settings_button"),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
        ) {
            Icon(imageVector = Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save Backend Base URL", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        AnimatedVisibility(visible = saveStatusMsg != null) {
            Text(
                text = saveStatusMsg ?: "",
                fontSize = 11.sp,
                color = Color(0xFF10B981)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = Slate800)
        Spacer(modifier = Modifier.height(6.dp))

        // Diagnostic Endpoint Tests
        Text(
            text = "ENDPOINT DIAGNOSTICS",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Slate400,
            letterSpacing = 1.sp
        )

        Button(
            onClick = {
                coroutineScope.launch {
                    isTestingConnection = true
                    testResultMsg = null
                    val (ok, msg) = backendService.testBackendConnection()
                    isTestingConnection = false
                    testSuccess = ok
                    testResultMsg = msg
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("test_backend_connection_button"),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f)),
            enabled = !isTestingConnection
        ) {
            if (isTestingConnection) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color(0xFF38BDF8))
            } else {
                Icon(imageVector = Icons.Default.Speed, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test Connection (GET /api/health)", color = Color(0xFFF8FAFC), fontSize = 12.sp)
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

        // Test OTP Endpoint
        Button(
            onClick = {
                coroutineScope.launch {
                    isTestingOtp = true
                    otpTestMsg = null
                    val res = backendService.sendEmailOtp(
                        email = "diagnostic_probe@sb-messmate.test",
                        name = "System Probe",
                        purpose = "DIAGNOSTIC"
                    )
                    isTestingOtp = false
                    otpTestMsg = "${res.message} (Success: ${res.success})"
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("test_otp_endpoint_button"),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
            border = BorderStroke(1.dp, Color(0xFF06B6D4).copy(alpha = 0.4f)),
            enabled = !isTestingOtp
        ) {
            if (isTestingOtp) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color(0xFF06B6D4))
            } else {
                Icon(imageVector = Icons.Default.MarkEmailRead, contentDescription = null, tint = Color(0xFF06B6D4), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test OTP Endpoint (POST /auth/request-otp)", color = Color(0xFFF8FAFC), fontSize = 12.sp)
            }
        }

        AnimatedVisibility(visible = otpTestMsg != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Text(
                    text = otpTestMsg ?: "",
                    fontSize = 11.sp,
                    color = Slate300,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Available Endpoints Directory
        Text(
            text = "REGISTERED SERVER-SIDE ENDPOINTS",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Slate400,
            letterSpacing = 1.sp
        )

        val endpoints = listOf(
            "POST /auth/request-otp" to "Cryptographic 6-digit OTP generation and email dispatch",
            "POST /auth/verify-otp" to "SHA-256 hash comparison & consumption",
            "POST /auth/resend-otp" to "60s rate-limited OTP resend & invalidation",
            "POST /owner/verify-session" to "Authoritative Owner UID & claim check",
            "GET  /owner/service-status" to "Real-time health telemetry",
            "POST /owner/test-email" to "Live transactional email sandbox test",
            "GET  /owner/system-stats" to "Aggregated counts of users, messes, and OTPs"
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            endpoints.forEach { (ep, desc) ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF0F172A),
                    border = BorderStroke(1.dp, Color(0xFF1E293B))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(text = ep, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                        Text(text = desc, fontSize = 10.sp, color = Slate400)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}
