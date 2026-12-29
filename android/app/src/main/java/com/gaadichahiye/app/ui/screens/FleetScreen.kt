package com.gaadichahiye.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gaadichahiye.app.data.BodyType
import com.gaadichahiye.app.data.DestinationPoint
import com.gaadichahiye.app.data.FirebaseConfig
import com.gaadichahiye.app.data.GeoMatcher
import com.gaadichahiye.app.data.GeoPoint
import com.gaadichahiye.app.data.IndianHubs
import com.gaadichahiye.app.data.LocationPing
import com.gaadichahiye.app.data.LocationSource
import com.gaadichahiye.app.data.PhoneAuthUtils
import com.gaadichahiye.app.data.Vehicle
import com.gaadichahiye.app.data.VehicleDraft
import com.gaadichahiye.app.data.VehicleType
import com.gaadichahiye.app.location.LocationHelper
import com.gaadichahiye.app.ui.components.GcAddIcon
import com.gaadichahiye.app.ui.components.GcClockIcon
import com.gaadichahiye.app.ui.components.GcCloseIcon
import com.gaadichahiye.app.ui.components.GcDeleteIcon
import com.gaadichahiye.app.ui.components.GcEditIcon
import com.gaadichahiye.app.ui.components.GcGpsIcon
import com.gaadichahiye.app.ui.components.GcPhotoIcon
import com.gaadichahiye.app.ui.components.GcPinIcon
import com.gaadichahiye.app.ui.components.LocationAutocompleteField
import com.gaadichahiye.app.ui.components.VehiclePhotoOrVector
import com.gaadichahiye.app.ui.theme.GcColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FleetScreen(
    vehicles: List<Vehicle>,
    pings: List<LocationPing>,
    imageBitmaps: Map<String, Bitmap>,
    autoShareEnabled: Boolean,
    jobScheduled: Boolean,
    lastPingAtMs: Long,
    lastPingSummary: String,
    busy: Boolean,
    onToggleAutoShare: (Boolean) -> Unit,
    onSendLocationNow: () -> Unit,
    onRequestForegroundPermission: () -> Unit,
    onOpenBackgroundSettings: () -> Unit,
    onRequestGpsPoint: ((GeoPoint?) -> Unit) -> Unit,
    onToggleAvailability: (Vehicle, Boolean) -> Unit,
    onSaveVehicle: (VehicleDraft, List<Uri>, Set<String>, (Boolean) -> Unit) -> Unit,
    onDeleteVehicle: (Vehicle) -> Unit,
    onRequestLoadImage: (String) -> Unit
) {
    val context = LocalContext.current
    val hasFgPerm = LocationHelper.hasForegroundLocationPermission(context)
    val hasBgPerm = LocationHelper.hasBackgroundLocationPermission(context)

    var showEditor by remember { mutableStateOf(false) }
    var editingVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var deleteCandidate by remember { mutableStateOf<Vehicle?>(null) }

    Scaffold(
        containerColor = GcColors.SurfaceBg,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingVehicle = null
                    showEditor = true
                },
                containerColor = GcColors.Amber,
                contentColor = Color.White
            ) {
                GcAddIcon(Color.White, Modifier.size(24.dp))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GcColors.NavyDeep)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "My Fleet & Live Sync",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${vehicles.size} vehicle${if (vehicles.size == 1) "" else "s"} · ${vehicles.count { it.isAvailable }} available",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.80f)
                    )
                }
                if (busy) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 15-min background location sync card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, GcColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-share location every 15 min",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = GcColors.NavyDeep
                                    )
                                    Text(
                                        text = "Android JobScheduler #1501 · ${if (jobScheduled) "Scheduled" else "Idle"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (jobScheduled) GcColors.Emerald else GcColors.TextMuted
                                    )
                                }
                                Switch(
                                    checked = autoShareEnabled,
                                    onCheckedChange = onToggleAutoShare,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = GcColors.Emerald
                                    )
                                )
                            }

                            if (!hasFgPerm) {
                                Surface(
                                    color = GcColors.AmberSoft,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Location permission needed for GPS pings.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GcColors.AmberDark,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = onRequestForegroundPermission) {
                                            Text("Grant", color = GcColors.NavyDeep, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasBgPerm && autoShareEnabled) {
                                Surface(
                                    color = GcColors.NavySoft,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Allow 'All the time' location for reliable 15-min background pings.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GcColors.NavyDeep,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = onOpenBackgroundSettings) {
                                            Text("Settings", color = GcColors.AmberDark, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            Surface(
                                color = GcColors.SurfaceBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GcClockIcon(GcColors.NavyMid, Modifier.size(16.dp))
                                    Column {
                                        Text(
                                            text = "Last ping: ${if (lastPingAtMs > 0L) GeoMatcher.formatPingAge(lastPingAtMs) else "Not sent yet"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = GcColors.NavyDeep
                                        )
                                        if (lastPingSummary.isNotBlank()) {
                                            Text(
                                                text = lastPingSummary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = GcColors.TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = onSendLocationNow,
                                enabled = !busy,
                                colors = ButtonDefaults.buttonColors(containerColor = GcColors.NavyDeep, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                GcGpsIcon(Color.White, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Send Location Now (All Available)")
                            }
                        }
                    }
                }

                // Fleet list header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Your Vehicles", style = MaterialTheme.typography.titleMedium, color = GcColors.NavyDeep)
                        TextButton(
                            onClick = {
                                editingVehicle = null
                                showEditor = true
                            }
                        ) {
                            Text("+ Add Vehicle", color = GcColors.AmberDark, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (vehicles.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GcColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("No vehicles in your fleet yet", style = MaterialTheme.typography.titleSmall, color = GcColors.NavyDeep)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Tap + Add Vehicle to list your truck, tempo, or pickup with photos and destination routes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GcColors.TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(vehicles, key = { it.vehicleId }) { v ->
                        OwnerVehicleCard(
                            vehicle = v,
                            bitmap = v.photoIds.firstOrNull()?.let { imageBitmaps[it] },
                            onRequestLoadImage = onRequestLoadImage,
                            onToggleAvailable = { onToggleAvailability(v, it) },
                            onEdit = {
                                editingVehicle = v
                                showEditor = true
                            },
                            onDelete = { deleteCandidate = v }
                        )
                    }
                }

                // Recent location pings
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("Recent Location Pings", style = MaterialTheme.typography.titleMedium, color = GcColors.NavyDeep)
                }

                if (pings.isEmpty()) {
                    item {
                        Text(
                            text = "No recent location pings recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = GcColors.TextMuted,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                } else {
                    items(pings.take(15), key = { it.pingId }) { ping ->
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GcColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GcPinIcon(GcColors.Emerald, Modifier.size(16.dp))
                                    Column {
                                        Text(
                                            text = listOf(ping.area, ping.city).filter { it.isNotBlank() }.distinct().joinToString(", ")
                                                .ifBlank { "%.4f, %.4f".format(ping.lat, ping.lng) },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = GcColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${ping.source.label} · ${"%.4f".format(ping.lat)}, ${"%.4f".format(ping.lng)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GcColors.TextMuted
                                        )
                                    }
                                }
                                Text(
                                    text = GeoMatcher.formatPingAge(ping.createdAtMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GcColors.NavyMid
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ModalBottomSheet(
            onDismissRequest = { if (!busy) showEditor = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White
        ) {
            VehicleEditorSheet(
                existing = editingVehicle,
                busy = busy,
                onRequestGpsPoint = onRequestGpsPoint,
                onSave = { draft, newUris, removedIds ->
                    onSaveVehicle(draft, newUris, removedIds) { ok ->
                        if (ok) showEditor = false
                    }
                },
                onCancel = { showEditor = false }
            )
        }
    }

    if (deleteCandidate != null) {
        val target = deleteCandidate!!
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Vehicle?") },
            text = { Text("Remove ${target.title} (${target.vehicleNumber}) and its uploaded photos from Firestore?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVehicle(target)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GcColors.RedError)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun OwnerVehicleCard(
    vehicle: Vehicle,
    bitmap: Bitmap?,
    onRequestLoadImage: (String) -> Unit,
    onToggleAvailable: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GcColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                VehiclePhotoOrVector(
                    vehicleType = vehicle.vehicleType,
                    isAvailable = vehicle.isAvailable,
                    imageId = vehicle.photoIds.firstOrNull(),
                    bitmap = bitmap,
                    onRequestLoad = onRequestLoadImage,
                    modifier = Modifier.size(72.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(vehicle.title, style = MaterialTheme.typography.titleSmall, color = GcColors.NavyDeep, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${vehicle.vehicleNumber} · ₹${vehicle.pricePerKm.toInt()}/km · ${vehicle.capacityKg.toInt()} kg", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${vehicle.displayLocation} · ${vehicle.photoIds.size}/4 photos",
                        style = MaterialTheme.typography.labelSmall,
                        color = GcColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Ping: ${GeoMatcher.formatPingAge(vehicle.locationUpdatedAtMs)} (${vehicle.locationSource.label})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (GeoMatcher.isLivePing(vehicle.locationUpdatedAtMs)) GcColors.Emerald else GcColors.TextMuted
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = GcColors.Border.copy(alpha = 0.6f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Switch(
                        checked = vehicle.isAvailable,
                        onCheckedChange = onToggleAvailable,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = GcColors.Emerald
                        )
                    )
                    Text(
                        if (vehicle.isAvailable) "Available" else "Unavailable",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (vehicle.isAvailable) GcColors.Emerald else GcColors.TextMuted
                    )
                }
                Row {
                    IconButton(onClick = onEdit) {
                        GcEditIcon(GcColors.NavyDeep, Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete) {
                        GcDeleteIcon(GcColors.RedError, Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleEditorSheet(
    existing: Vehicle?,
    busy: Boolean,
    onRequestGpsPoint: ((GeoPoint?) -> Unit) -> Unit,
    onSave: (VehicleDraft, List<Uri>, Set<String>) -> Unit,
    onCancel: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var number by remember { mutableStateOf(existing?.vehicleNumber.orEmpty()) }
    var vehicleType by remember { mutableStateOf(existing?.vehicleType ?: VehicleType.MINI_TRUCK) }
    var bodyType by remember { mutableStateOf(existing?.bodyType ?: BodyType.OPEN) }
    var capacityText by remember { mutableStateOf(existing?.capacityKg?.toInt()?.toString() ?: "1000") }
    var priceText by remember { mutableStateOf(existing?.pricePerKm?.toInt()?.toString() ?: "20") }
    var isAvailable by remember { mutableStateOf(existing?.isAvailable ?: true) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var currentPoint by remember {
        mutableStateOf(
            if (existing != null) {
                GeoPoint(
                    lat = existing.currentLat,
                    lng = existing.currentLng,
                    label = existing.displayLocation,
                    city = existing.currentCity,
                    area = existing.currentArea
                )
            } else {
                IndianHubs.MAJOR_CITIES.first().toGeoPoint()
            }
        )
    }
    var locSource by remember { mutableStateOf(existing?.locationSource ?: LocationSource.MANUAL) }
    var destinations by remember { mutableStateOf(existing?.desiredDestinations.orEmpty()) }
    var destPickerPoint by remember { mutableStateOf<GeoPoint?>(null) }

    var remainingExistingPhotos by remember { mutableStateOf(existing?.photoIds.orEmpty()) }
    var removedPhotoIds by remember { mutableStateOf(emptySet<String>()) }
    var newPhotoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var formError by remember { mutableStateOf<String?>(null) }

    val totalPhotoCount = remainingExistingPhotos.size + newPhotoUris.size
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(FirebaseConfig.MAX_PHOTOS_PER_VEHICLE)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val allowed = (FirebaseConfig.MAX_PHOTOS_PER_VEHICLE - remainingExistingPhotos.size).coerceAtLeast(0)
            newPhotoUris = (newPhotoUris + uris).distinct().take(allowed)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (existing == null) "Add Commercial Vehicle" else "Edit Vehicle",
            style = MaterialTheme.typography.headlineSmall,
            color = GcColors.NavyDeep
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(100); formError = null },
            label = { Text("Vehicle Title (e.g. Tata Ace Gold)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = number,
            onValueChange = { number = it.take(20); formError = null },
            label = { Text("Registration Plate (e.g. MH-01-CV-4410)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Vehicle Type", style = MaterialTheme.typography.labelMedium, color = GcColors.NavyDeep)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VehicleType.entries.forEach { vt ->
                FilterChip(
                    selected = vehicleType == vt,
                    onClick = { vehicleType = vt },
                    label = { Text(vt.shortLabel) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GcColors.NavyDeep,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Text("Body Type", style = MaterialTheme.typography.labelMedium, color = GcColors.NavyDeep)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BodyType.entries.forEach { bt ->
                FilterChip(
                    selected = bodyType == bt,
                    onClick = { bodyType = bt },
                    label = { Text(bt.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GcColors.Amber,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = capacityText,
                onValueChange = { capacityText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                label = { Text("Capacity (kg)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(7) },
                label = { Text("Rate (₹/km)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Available for discovery", style = MaterialTheme.typography.bodyLarge, color = GcColors.TextPrimary)
            Switch(
                checked = isAvailable,
                onCheckedChange = { isAvailable = it },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = GcColors.Emerald)
            )
        }

        LocationAutocompleteField(
            label = "Current Vehicle Location",
            placeholder = "Search hub, city, or tap GPS",
            selectedPoint = currentPoint,
            onPointSelected = { pt ->
                if (pt != null) {
                    currentPoint = pt
                    locSource = LocationSource.MANUAL
                }
            },
            showGpsButton = true,
            onGpsClick = {
                onRequestGpsPoint { pt ->
                    if (pt != null) {
                        currentPoint = pt
                        locSource = LocationSource.GPS
                    }
                }
            }
        )
        Text(
            text = "Coords: ${"%.4f".format(currentPoint.lat)}, ${"%.4f".format(currentPoint.lng)} · ${locSource.label}",
            style = MaterialTheme.typography.labelSmall,
            color = GcColors.TextMuted
        )

        HorizontalDivider(color = GcColors.Border.copy(alpha = 0.7f))

        // Desired destinations builder (max 10)
        Text(
            text = "Desired Destinations (${destinations.size}/${FirebaseConfig.MAX_DESTINATIONS}) — empty means open route",
            style = MaterialTheme.typography.labelMedium,
            color = GcColors.NavyDeep
        )
        LocationAutocompleteField(
            label = "Add Destination Hub / City",
            placeholder = "Pick city to add",
            selectedPoint = destPickerPoint,
            onPointSelected = { pt ->
                if (pt != null) {
                    if (destinations.size >= FirebaseConfig.MAX_DESTINATIONS) {
                        formError = "Maximum 10 desired destinations allowed."
                    } else {
                        val dest = DestinationPoint(
                            label = pt.area.ifBlank { pt.city }.ifBlank { pt.label },
                            city = pt.city.ifBlank { pt.label },
                            lat = pt.lat,
                            lng = pt.lng
                        )
                        if (destinations.none { it.label.equals(dest.label, true) && it.city.equals(dest.city, true) }) {
                            destinations = destinations + dest
                        }
                    }
                    destPickerPoint = null
                }
            }
        )
        if (destinations.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                destinations.forEachIndexed { idx, d ->
                    Surface(
                        color = GcColors.NavySoft,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.clickable {
                            destinations = destinations.filterIndexed { i, _ -> i != idx }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(d.label.ifBlank { d.city }, style = MaterialTheme.typography.labelSmall, color = GcColors.NavyDeep)
                            GcCloseIcon(GcColors.NavyDeep, Modifier.size(10.dp))
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = GcColors.Border.copy(alpha = 0.7f))

        // Multi-photo picker (max 4, JPEG <= 320 KB base64)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Photos ($totalPhotoCount/${FirebaseConfig.MAX_PHOTOS_PER_VEHICLE})", style = MaterialTheme.typography.labelMedium, color = GcColors.NavyDeep)
                Text("Auto-compressed JPEG ≤ 320 KB", style = MaterialTheme.typography.labelSmall, color = GcColors.TextMuted)
            }
            OutlinedButton(
                onClick = {
                    if (totalPhotoCount >= FirebaseConfig.MAX_PHOTOS_PER_VEHICLE) {
                        formError = "Maximum 4 photos allowed per vehicle."
                    } else {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }
            ) {
                GcPhotoIcon(GcColors.NavyDeep, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pick Photos")
            }
        }

        if (totalPhotoCount > 0) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                remainingExistingPhotos.forEach { photoId ->
                    Surface(
                        color = GcColors.EmeraldSoft,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            remainingExistingPhotos = remainingExistingPhotos - photoId
                            removedPhotoIds = removedPhotoIds + photoId
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Saved #${photoId.substringAfterLast("__")}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF065F46))
                            GcCloseIcon(Color(0xFF065F46), Modifier.size(10.dp))
                        }
                    }
                }
                newPhotoUris.forEachIndexed { idx, uri ->
                    Surface(
                        color = GcColors.AmberSoft,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            newPhotoUris = newPhotoUris.filterNot { it == uri }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("New #${idx + 1}", style = MaterialTheme.typography.labelSmall, color = GcColors.AmberDark)
                            GcCloseIcon(GcColors.AmberDark, Modifier.size(10.dp))
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it.take(400) },
            label = { Text("Loading Notes (Optional)") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        if (!formError.isNullOrBlank()) {
            Surface(color = GcColors.RedSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text(formError!!, color = GcColors.RedError, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                enabled = !busy,
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Cancel") }
            Button(
                onClick = {
                    val normPlate = PhoneAuthUtils.normalizeVehicleNumber(number)
                    val cap = capacityText.toDoubleOrNull()
                    val price = priceText.toDoubleOrNull()
                    when {
                        title.trim().length < 2 -> formError = "Vehicle title must be at least 2 characters."
                        normPlate.length < 4 -> formError = "Enter a valid vehicle registration number."
                        cap == null || cap <= 0.0 -> formError = "Capacity must be greater than 0 kg."
                        price == null || price <= 0.0 -> formError = "Price per km must be greater than 0."
                        else -> onSave(
                            VehicleDraft(
                                vehicleId = existing?.vehicleId,
                                title = title.trim(),
                                vehicleNumber = normPlate,
                                vehicleType = vehicleType,
                                bodyType = bodyType,
                                capacityKg = cap,
                                pricePerKm = price,
                                isAvailable = isAvailable,
                                currentPoint = currentPoint,
                                locationSource = locSource,
                                desiredDestinations = destinations,
                                notes = notes.trim(),
                                existingPhotoIds = remainingExistingPhotos
                            ),
                            newPhotoUris,
                            removedPhotoIds
                        )
                    }
                },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = GcColors.NavyDeep, contentColor = Color.White),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text(if (existing == null) "Save Vehicle" else "Update")
                }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}
