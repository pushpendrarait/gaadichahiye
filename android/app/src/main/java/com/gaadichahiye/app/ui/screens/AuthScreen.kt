package com.gaadichahiye.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gaadichahiye.app.data.FirebaseConfig
import com.gaadichahiye.app.data.PhoneAuthUtils
import com.gaadichahiye.app.data.SystemStatus
import com.gaadichahiye.app.data.UserRole
import com.gaadichahiye.app.ui.components.GcShieldIcon
import com.gaadichahiye.app.ui.components.GcTruckIcon
import com.gaadichahiye.app.ui.components.LiveStatusPill
import com.gaadichahiye.app.ui.theme.GcColors

@Composable
fun AuthScreen(
    authLoading: Boolean,
    authError: String?,
    systemStatus: SystemStatus?,
    statusLoading: Boolean,
    onRefreshStatus: () -> Unit,
    onClearError: () -> Unit,
    onSignIn: (phone: String, pin: String) -> Unit,
    onRegister: (phone: String, pin: String, fullName: String, role: UserRole, city: String, businessName: String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Sign In, 1 = Owner, 2 = Customer
    var phone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Mumbai") }
    var businessName by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val activeError = localError ?: authError

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GcColors.SurfaceBg)
            .verticalScroll(rememberScrollState())
    ) {
        // Deep Navy Logistics Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(GcColors.NavyDeep, GcColors.NavyMid))
                )
                .padding(horizontal = 20.dp, vertical = 28.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = GcColors.Amber,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                GcTruckIcon(Color.White, modifier = Modifier.size(26.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "GaadiChahiye",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Commercial Vehicle Discovery",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.80f)
                            )
                        }
                    }
                    LiveStatusPill(
                        status = systemStatus,
                        loading = statusLoading,
                        onClick = onRefreshStatus
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Live public system/status count bar (no auth token required!)
                Surface(
                    color = Color.White.copy(alpha = 0.11f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusMetric("Available", systemStatus?.availableVehicles?.toString() ?: "—")
                        StatusMetric("Total Fleet", systemStatus?.totalVehicles?.toString() ?: "—")
                        StatusMetric("Active Cities", systemStatus?.activeCitiesCount?.toString() ?: "—")
                        StatusMetric("RTT", if ((systemStatus?.rttMs ?: 0L) > 0) "${systemStatus!!.rttMs}ms" else "—")
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(16.dp)) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, GcColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = Color.White,
                        contentColor = GcColors.NavyDeep,
                        indicator = { tabPositions ->
                            SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = GcColors.Amber,
                                height = 3.dp
                            )
                        }
                    ) {
                        listOf("Sign In", "Owner", "Customer").forEachIndexed { idx, label ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = {
                                    selectedTab = idx
                                    localError = null
                                    onClearError()
                                },
                                text = {
                                    Text(
                                        text = if (idx == 0) label else "Reg $label",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selectedTab == idx) GcColors.NavyDeep else GcColors.TextMuted,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = when (selectedTab) {
                                0 -> "Sign in with your 10-digit mobile & PIN"
                                1 -> "Register as a Fleet / Vehicle Owner"
                                else -> "Register as a Customer / Shipper"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = GcColors.NavyDeep
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = {
                                phone = it.take(15)
                                localError = null
                                onClearError()
                            },
                            label = { Text("Mobile Number (10 digits)") },
                            placeholder = { Text("9820011001") },
                            prefix = { Text("+91 ", fontWeight = FontWeight.SemiBold) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            colors = authTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = pin,
                            onValueChange = {
                                pin = it.take(32)
                                localError = null
                                onClearError()
                            },
                            label = { Text("PIN / Password (min 6 chars)") },
                            singleLine = true,
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                Text(
                                    text = if (showPin) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GcColors.NavyMid,
                                    modifier = Modifier
                                        .clickable { showPin = !showPin }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            },
                            colors = authTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (selectedTab != 0) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it.take(100)
                                    localError = null
                                },
                                label = { Text("Full Name") },
                                singleLine = true,
                                colors = authTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it.take(60) },
                                label = { Text("Base City") },
                                singleLine = true,
                                colors = authTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (selectedTab == 1) {
                                OutlinedTextField(
                                    value = businessName,
                                    onValueChange = { businessName = it.take(100) },
                                    label = { Text("Fleet / Transport Name (Optional)") },
                                    singleLine = true,
                                    colors = authTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        if (!activeError.isNullOrBlank()) {
                            Surface(
                                color = GcColors.RedSoft,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = activeError,
                                    color = GcColors.RedError,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val normalized = PhoneAuthUtils.normalizeIndianPhone(phone)
                                val pinErr = PhoneAuthUtils.validatePin(pin)
                                when {
                                    normalized == null -> localError = "Enter a valid 10-digit Indian mobile number starting with 6-9."
                                    pinErr != null -> localError = pinErr
                                    selectedTab != 0 && fullName.trim().length < 2 -> localError = "Enter your full name (at least 2 characters)."
                                    selectedTab == 0 -> onSignIn(normalized, pin)
                                    selectedTab == 1 -> onRegister(normalized, pin, fullName.trim(), UserRole.ROLE_OWNER, city.trim(), businessName.trim())
                                    else -> onRegister(normalized, pin, fullName.trim(), UserRole.ROLE_CUSTOMER, city.trim(), "")
                                }
                            },
                            enabled = !authLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = GcColors.NavyDeep, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            if (authLoading) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Please wait...")
                            } else {
                                Text(
                                    text = when (selectedTab) {
                                        0 -> "Sign In"
                                        1 -> "Create Owner Account"
                                        else -> "Create Customer Account"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }

                        if (selectedTab == 0) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Quick-fill Demo Accounts (PIN: ${FirebaseConfig.DEMO_PIN})",
                                style = MaterialTheme.typography.labelMedium,
                                color = GcColors.TextMuted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DemoChip(
                                    title = "Owner Demo",
                                    phone = FirebaseConfig.DEMO_OWNER_PHONE,
                                    modifier = Modifier.weight(1f),
                                    accent = GcColors.Amber
                                ) {
                                    phone = FirebaseConfig.DEMO_OWNER_PHONE
                                    pin = FirebaseConfig.DEMO_PIN
                                    localError = null
                                    onClearError()
                                }
                                DemoChip(
                                    title = "Customer Demo",
                                    phone = FirebaseConfig.DEMO_CUSTOMER_PHONE,
                                    modifier = Modifier.weight(1f),
                                    accent = GcColors.Emerald
                                ) {
                                    phone = FirebaseConfig.DEMO_CUSTOMER_PHONE
                                    pin = FirebaseConfig.DEMO_PIN
                                    localError = null
                                    onClearError()
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Zero-payment / direct contact trust banner
            Surface(
                color = GcColors.NavySoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GcColors.NavyDeep.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GcShieldIcon(GcColors.NavyDeep, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "No Payments · No Bookings · No SMS OTP",
                            style = MaterialTheme.typography.labelLarge,
                            color = GcColors.NavyDeep
                        )
                        Text(
                            text = "Direct Call & WhatsApp discovery between customers and commercial fleet owners.",
                            style = MaterialTheme.typography.bodySmall,
                            color = GcColors.TextSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun StatusMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f)
        )
    }
}

@Composable
private fun DemoChip(
    title: String,
    phone: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = accent.copy(alpha = 0.10f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = accent)
            Text(text = phone, style = MaterialTheme.typography.bodySmall, color = GcColors.TextPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = GcColors.NavyDeep,
    unfocusedBorderColor = GcColors.Border,
    focusedLabelColor = GcColors.NavyDeep,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White
)
