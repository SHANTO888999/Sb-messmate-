package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

data class CountryCodeOption(
    val country: String,
    val flag: String,
    val code: String
)

val countryCodesList = listOf(
    CountryCodeOption("Bangladesh", "🇧🇩", "+88"),
    CountryCodeOption("Bangladesh (+880)", "🇧🇩", "+880"),
    CountryCodeOption("India", "🇮🇳", "+91"),
    CountryCodeOption("Pakistan", "🇵🇰", "+92"),
    CountryCodeOption("Saudi Arabia", "🇸🇦", "+966"),
    CountryCodeOption("UAE", "🇦🇪", "+971"),
    CountryCodeOption("Malaysia", "🇲🇾", "+60"),
    CountryCodeOption("United Kingdom", "🇬🇧", "+44"),
    CountryCodeOption("United States", "🇺🇸", "+1"),
    CountryCodeOption("Qatar", "🇶🇦", "+974"),
    CountryCodeOption("Oman", "🇴🇲", "+968"),
    CountryCodeOption("Kuwait", "🇰🇼", "+965"),
    CountryCodeOption("Singapore", "🇸🇬", "+65")
)

@Composable
fun PhoneInputField(
    phone: String,
    onPhoneChange: (String) -> Unit,
    selectedCode: String = "+88",
    selectedFlag: String = "🇧🇩",
    onCountryCodeChange: (code: String, flag: String) -> Unit = { _, _ -> },
    label: String = "Mobile Number (11 digits)",
    placeholder: String = "017XXXXXXXX",
    isError: Boolean = false,
    errorMessage: String? = "Enter a valid 11-digit mobile number",
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: () -> Unit = {},
    modifier: Modifier = Modifier,
    testTag: String = "input_phone"
) {
    var expandedMenu by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Country code selector box (Small dropdown button on left)
            Box {
                Surface(
                    onClick = { expandedMenu = true },
                    shape = RoundedCornerShape(12.dp),
                    color = Slate800,
                    border = BorderStroke(1.dp, if (isError) RoseGlow else Slate600),
                    modifier = Modifier.height(56.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "$selectedFlag $selectedCode",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select country code",
                            tint = CyanGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = expandedMenu,
                    onDismissRequest = { expandedMenu = false },
                    modifier = Modifier.background(Slate800)
                ) {
                    countryCodesList.forEach { item ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.flag, fontSize = 16.sp)
                                    Text(item.country, color = TextPrimary, fontSize = 13.sp)
                                    Text(" (${item.code})", color = TextSecondary, fontSize = 12.sp)
                                }
                            },
                            onClick = {
                                onCountryCodeChange(item.code, item.flag)
                                expandedMenu = false
                            }
                        )
                    }
                }
            }

            // Mobile number input field (Right)
            OutlinedTextField(
                value = phone,
                onValueChange = { input ->
                    val digits = input.filter { it.isDigit() }
                    if (digits.length <= 11) {
                        onPhoneChange(digits)
                    }
                },
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Phone,
                        contentDescription = null,
                        tint = if (isError) RoseGlow else CyanGlow
                    )
                },
                isError = isError,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = imeAction
                ),
                keyboardActions = KeyboardActions(
                    onNext = { onImeAction() },
                    onDone = { onImeAction() }
                ),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag(testTag),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (isError) RoseGlow else CyanGlow,
                    unfocusedBorderColor = if (isError) RoseGlow else Slate600
                ),
                shape = RoundedCornerShape(12.dp)
            )
        }

        if (isError && !errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                color = RoseGlow,
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}
