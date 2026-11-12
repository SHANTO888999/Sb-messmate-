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
import com.example.data.network.FirebasePublicConfig
import com.example.data.network.OwnerService
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun OwnerFirebaseSettingsScreen(
    ownerService: OwnerService
) {
    val coroutineScope = rememberCoroutineScope()
    var config by remember { mutableStateOf(FirebasePublicConfig()) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val (fb, _) = ownerService.getConfig()
        config = fb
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
                    text = "FIREBASE CONFIGURATION CENTER",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF59E0B),
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Public Application Credentials",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Inspect and validate Firebase client tokens and backend services.",
                    fontSize = 11.sp,
                    color = Slate400
                )
            }
        }

        // Test Connection & Status Banner
        AnimatedVisibility(visible = testResult != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = if (isSuccess) Color(0xFF10B981).copy(alpha = 0.15f) else Color(0xFFEF4444).copy(alpha = 0.15f),
                border = BorderStroke(1.dp, if (isSuccess) Color(0xFF10B981).copy(alpha = 0.4f) else Color(0xFFEF4444).copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = if (isSuccess) Color(0xFF10B981) else Color(0xFFEF4444),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = testResult ?: "",
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
            }
        }

        // Configuration Fields
        ConfigReadOnlyField(label = "Firebase Project ID", value = config.projectId)
        ConfigReadOnlyField(label = "Web & Mobile API Key", value = config.apiKey)
        ConfigReadOnlyField(label = "Auth Domain", value = config.authDomain)
        ConfigReadOnlyField(label = "Cloud Storage Bucket", value = config.storageBucket)
        ConfigReadOnlyField(label = "Messaging Sender ID", value = config.messagingSenderId)
        ConfigReadOnlyField(label = "Android Mobile SDK App ID", value = config.appId)
        ConfigReadOnlyField(label = "Default Functions Cloud Region", value = config.functionsRegion)

        Spacer(modifier = Modifier.height(8.dp))

        // Action Buttons
        Button(
            onClick = {
                coroutineScope.launch {
                    isTesting = true
                    testResult = null
                    // Validate connection to Firebase Auth & Firestore
                    try {
                        val status = ownerService.getServiceStatus()
                        val authOk = status["firebaseAuth"]?.status == "Connected"
                        val dbOk = status["cloudFirestore"]?.status == "Connected"
                        isSuccess = authOk && dbOk
                        testResult = if (isSuccess) {
                            "Connection Verified: Firebase Auth and Cloud Firestore are active."
                        } else {
                            "Warning: Some services reported status issues."
                        }
                    } catch (e: Exception) {
                        isSuccess = false
                        testResult = "Validation failed: ${e.localizedMessage}"
                    }
                    isTesting = false
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("test_firebase_connection_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
            enabled = !isTesting
        ) {
            if (isTesting) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White)
            } else {
                Icon(imageVector = Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test Firebase Connectivity", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun ConfigReadOnlyField(label: String, value: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0F172A),
        border = BorderStroke(1.dp, Color(0xFF1E293B))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = label, fontSize = 11.sp, color = Slate400, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = Color(0xFFF1F5F9),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
