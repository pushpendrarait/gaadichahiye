package com.gaadichahiye.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gaadichahiye.app.data.FirebaseConfig
import com.gaadichahiye.app.data.GeoMatcher
import com.gaadichahiye.app.data.SystemStatus
import com.gaadichahiye.app.data.UserProfile
import com.gaadichahiye.app.ui.components.GcRefreshIcon
import com.gaadichahiye.app.ui.components.GcShieldIcon
import com.gaadichahiye.app.ui.components.LiveStatusPill
import com.gaadichahiye.app.ui.theme.GcColors

@Composable
fun ProfileStatusScreen(
    user: UserProfile,
    systemStatus: SystemStatus?,
    statusLoading: Boolean,
    statusError: String?,
    onRefreshStatus: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GcColors.SurfaceBg)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GcColors.NavyDeep)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Status & Profile",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            LiveStatusPill(status = systemStatus, loading = statusLoading, onClick = onRefreshStatus)
        }

        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // User profile card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GcColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(GcColors.NavyDeep),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = user.fullName.trim().firstOrNull()?.uppercase() ?: "G",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.fullName, style = MaterialTheme.typography.titleMedium, color = GcColors.NavyDeep)
                            Text("+91 ${user.phone}", style = MaterialTheme.typography.bodyMedium, color = GcColors.TextSecondary)
                        }
                        Surface(
                            color = GcColors.AmberSoft,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = user.role.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = GcColors.AmberDark,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = GcColors.Border.copy(alpha = 0.7f))

                    ProfileRow("City", user.city.ifBlank { "Not set" })
                    if (user.businessName.isNotBlank()) {
                        ProfileRow("Company / Fleet", user.businessName)
                    }
                    ProfileRow("Auth Email", user.email)
                }
            }

            // Live system telemetry card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GcColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Live system/status Telemetry", style = MaterialTheme.typography.titleSmall, color = GcColors.NavyDeep)
                        IconButton(onClick = onRefreshStatus, modifier = Modifier.size(32.dp)) {
                            GcRefreshIcon(GcColors.NavyDeep, Modifier.size(18.dp))
                        }
                    }
                    if (!statusError.isNullOrBlank()) {
                        Text(statusError, style = MaterialTheme.typography.bodySmall, color = GcColors.RedError)
                    }
                    ProfileRow("Service Health", systemStatus?.status ?: "UNKNOWN")
                    ProfileRow("Latency (RTT)", if ((systemStatus?.rttMs ?: 0L) > 0L) "${systemStatus!!.rttMs} ms" else "—")
                    ProfileRow("Total Vehicles", (systemStatus?.totalVehicles ?: 0).toString())
                    ProfileRow("Available Now", (systemStatus?.availableVehicles ?: 0).toString())
                    ProfileRow("Active Cities", (systemStatus?.activeCitiesCount ?: 0).toString())
                    ProfileRow("Total Owners", (systemStatus?.totalOwners ?: 0).toString())
                    ProfileRow(
                        "Last Fleet Ping",
                        if ((systemStatus?.lastPingAtMs ?: 0L) > 0L) GeoMatcher.formatPingAge(systemStatus!!.lastPingAtMs) else "—"
                    )
                    ProfileRow("Firebase Project", FirebaseConfig.PROJECT_ID)
                }
            }

            // Trust / App Info badge
            Surface(
                color = GcColors.EmeraldSoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GcColors.Emerald.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GcShieldIcon(Color(0xFF065F46), Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "No Payments · No Bookings",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF065F46)
                        )
                        Text(
                            text = "GaadiChahiye v${FirebaseConfig.APP_VERSION} · Spark Free Tier REST Client",
                            style = MaterialTheme.typography.bodySmall,
                            color = GcColors.TextSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = GcColors.RedError, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Sign Out", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = GcColors.TextMuted)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = GcColors.TextPrimary, fontWeight = FontWeight.SemiBold)
    }
}
