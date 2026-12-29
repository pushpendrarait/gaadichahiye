package com.gaadichahiye.app.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gaadichahiye.app.data.GeoMatcher
import com.gaadichahiye.app.data.GeoPoint
import com.gaadichahiye.app.data.MatchType
import com.gaadichahiye.app.data.SearchFilter
import com.gaadichahiye.app.data.SortOption
import com.gaadichahiye.app.data.SystemStatus
import com.gaadichahiye.app.data.VehicleMatch
import com.gaadichahiye.app.data.VehicleType
import com.gaadichahiye.app.ui.components.GcClockIcon
import com.gaadichahiye.app.ui.components.GcFilterIcon
import com.gaadichahiye.app.ui.components.GcListIcon
import com.gaadichahiye.app.ui.components.GcMapIcon
import com.gaadichahiye.app.ui.components.GcMessageIcon
import com.gaadichahiye.app.ui.components.GcPhoneIcon
import com.gaadichahiye.app.ui.components.GcPinIcon
import com.gaadichahiye.app.ui.components.GcRefreshIcon
import com.gaadichahiye.app.ui.components.GcRouteIcon
import com.gaadichahiye.app.ui.components.LiveStatusPill
import com.gaadichahiye.app.ui.components.LocationAutocompleteField
import com.gaadichahiye.app.ui.components.OsmLeafletMapView
import com.gaadichahiye.app.ui.components.RadiusSelector
import com.gaadichahiye.app.ui.components.VehiclePhotoOrVector
import com.gaadichahiye.app.ui.theme.GcColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    filter: SearchFilter,
    matches: List<VehicleMatch>,
    loading: Boolean,
    error: String?,
    systemStatus: SystemStatus?,
    imageBitmaps: Map<String, Bitmap>,
    onUpdateFilter: ((SearchFilter) -> SearchFilter) -> Unit,
    onResetFilters: () -> Unit,
    onRefresh: () -> Unit,
    onRequestGpsFrom: ((GeoPoint?) -> Unit) -> Unit,
    onRequestLoadImage: (String) -> Unit,
    onCallOwner: (String) -> Unit,
    onWhatsAppOwner: (VehicleMatch) -> Unit,
    onOpenRouteMap: (VehicleMatch) -> Unit
) {
    var showMap by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var selectedMatch by remember { mutableStateOf<VehicleMatch?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GcColors.SurfaceBg)
    ) {
        // Compact navy top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GcColors.NavyDeep)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Find Commercial Vehicles",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${matches.size} available · Direct call & WhatsApp",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LiveStatusPill(status = systemStatus, loading = false)
                IconButton(onClick = onRefresh) {
                    GcRefreshIcon(Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Scrollable Search & Filter header + List OR Map
        if (showMap) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                SearchToggleRow(
                    count = matches.size,
                    showMap = true,
                    showFilters = showFilters,
                    onToggleMap = { showMap = it },
                    onToggleFilters = { showFilters = !showFilters },
                    onReset = onResetFilters
                )
                Spacer(Modifier.height(8.dp))
                OsmLeafletMapView(
                    fromPoint = filter.fromPoint,
                    fromRadiusKm = filter.fromRadiusKm,
                    toPoint = filter.toPoint,
                    toRadiusKm = filter.toRadiusKm,
                    matches = matches,
                    onVehicleTap = { id ->
                        selectedMatch = matches.firstOrNull { it.vehicle.vehicleId == id }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                            LocationAutocompleteField(
                                label = "From Pickup Location",
                                placeholder = "Search city, MIDC hub, or tap GPS",
                                selectedPoint = filter.fromPoint,
                                onPointSelected = { pt -> onUpdateFilter { it.copy(fromPoint = pt) } },
                                showGpsButton = true,
                                onGpsClick = {
                                    onRequestGpsFrom { pt ->
                                        if (pt != null) onUpdateFilter { it.copy(fromPoint = pt) }
                                    }
                                }
                            )

                            RadiusSelector(
                                label = "From Radius (default 5 km)",
                                selectedRadiusKm = filter.fromRadiusKm,
                                onRadiusChange = { r -> onUpdateFilter { it.copy(fromRadiusKm = r) } }
                            )

                            HorizontalDivider(color = GcColors.Border.copy(alpha = 0.65f))

                            LocationAutocompleteField(
                                label = "To Destination (Optional)",
                                placeholder = "Where should cargo go?",
                                selectedPoint = filter.toPoint,
                                onPointSelected = { pt -> onUpdateFilter { it.copy(toPoint = pt) } }
                            )

                            if (filter.toPoint != null) {
                                RadiusSelector(
                                    label = "To Radius (default 5 km)",
                                    selectedRadiusKm = filter.toRadiusKm,
                                    onRadiusChange = { r -> onUpdateFilter { it.copy(toRadiusKm = r) } }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Include open-route vehicles",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GcColors.TextPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                Switch(
                                    checked = filter.includeOpenRoute,
                                    onCheckedChange = { checked -> onUpdateFilter { it.copy(includeOpenRoute = checked) } },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = GcColors.Emerald
                                    )
                                )
                            }

                            SearchToggleRow(
                                count = matches.size,
                                showMap = false,
                                showFilters = showFilters,
                                onToggleMap = { showMap = it },
                                onToggleFilters = { showFilters = !showFilters },
                                onReset = onResetFilters
                            )

                            if (showFilters) {
                                ExtraFiltersPanel(filter = filter, onUpdateFilter = onUpdateFilter)
                            }
                        }
                    }
                }

                if (loading && matches.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = GcColors.NavyDeep)
                                Spacer(Modifier.height(8.dp))
                                Text("Loading live fleet...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                } else if (!error.isNullOrBlank() && matches.isEmpty()) {
                    item {
                        Surface(
                            color = GcColors.RedSoft,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(error, color = GcColors.RedError, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = onRefresh,
                                    colors = ButtonDefaults.buttonColors(containerColor = GcColors.NavyDeep)
                                ) { Text("Retry") }
                            }
                        }
                    }
                } else if (matches.isEmpty()) {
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
                                Text(
                                    text = "No matching vehicles within this radius",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GcColors.NavyDeep
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Try expanding From/To radius to 10 km or 25 km, enabling open-route vehicles, or clearing filters.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GcColors.TextSecondary
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onUpdateFilter { it.copy(fromRadiusKm = 25.0, toRadiusKm = 25.0) } }) {
                                        Text("Try 25 km")
                                    }
                                    Button(
                                        onClick = onResetFilters,
                                        colors = ButtonDefaults.buttonColors(containerColor = GcColors.Amber)
                                    ) { Text("Reset Filters") }
                                }
                            }
                        }
                    }
                } else {
                    items(matches, key = { it.vehicle.vehicleId }) { match ->
                        val coverId = match.vehicle.photoIds.firstOrNull()
                        VehicleCard(
                            match = match,
                            coverBitmap = coverId?.let { imageBitmaps[it] },
                            onRequestLoadImage = onRequestLoadImage,
                            onCardClick = { selectedMatch = match },
                            onCallClick = { onCallOwner(match.vehicle.ownerPhone) },
                            onWhatsAppClick = { onWhatsAppOwner(match) }
                        )
                    }
                }
            }
        }
    }

    if (selectedMatch != null) {
        val currentMatch = selectedMatch!!
        ModalBottomSheet(
            onDismissRequest = { selectedMatch = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White
        ) {
            VehicleDetailSheet(
                match = currentMatch,
                imageBitmaps = imageBitmaps,
                onRequestLoadImage = onRequestLoadImage,
                onCallOwner = { onCallOwner(currentMatch.vehicle.ownerPhone) },
                onWhatsAppOwner = { onWhatsAppOwner(currentMatch) },
                onOpenRouteMap = { onOpenRouteMap(currentMatch) }
            )
        }
    }
}

@Composable
private fun SearchToggleRow(
    count: Int,
    showMap: Boolean,
    showFilters: Boolean,
    onToggleMap: (Boolean) -> Unit,
    onToggleFilters: () -> Unit,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = showFilters,
                onClick = onToggleFilters,
                label = { Text("Filters") },
                leadingIcon = { GcFilterIcon(if (showFilters) Color.White else GcColors.NavyDeep, Modifier.size(15.dp)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GcColors.NavyDeep,
                    selectedLabelColor = Color.White
                )
            )
            TextButton(onClick = onReset) {
                Text("Reset ($count)", style = MaterialTheme.typography.labelMedium, color = GcColors.AmberDark)
            }
        }

        Surface(
            color = GcColors.NavySoft,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, GcColors.Border)
        ) {
            Row(modifier = Modifier.padding(2.dp)) {
                ToggleViewTab("List", selected = !showMap, isMap = false) { onToggleMap(false) }
                ToggleViewTab("Map", selected = showMap, isMap = true) { onToggleMap(true) }
            }
        }
    }
}

@Composable
private fun ToggleViewTab(label: String, selected: Boolean, isMap: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) GcColors.NavyDeep else Color.Transparent,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val tint = if (selected) Color.White else GcColors.NavyDeep
            if (isMap) GcMapIcon(tint, Modifier.size(14.dp)) else GcListIcon(tint, Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}

@Composable
private fun ExtraFiltersPanel(
    filter: SearchFilter,
    onUpdateFilter: ((SearchFilter) -> SearchFilter) -> Unit
) {
    var minCapText by remember(filter.minCapacityKg) { mutableStateOf(filter.minCapacityKg?.toInt()?.toString().orEmpty()) }
    var maxPriceText by remember(filter.maxPricePerKm) { mutableStateOf(filter.maxPricePerKm?.toInt()?.toString().orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GcColors.SurfaceBg)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Vehicle Type", style = MaterialTheme.typography.labelMedium, color = GcColors.NavyDeep)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = filter.vehicleTypeFilter == null,
                onClick = { onUpdateFilter { it.copy(vehicleTypeFilter = null) } },
                label = { Text("All") }
            )
            VehicleType.entries.forEach { vt ->
                FilterChip(
                    selected = filter.vehicleTypeFilter == vt,
                    onClick = { onUpdateFilter { it.copy(vehicleTypeFilter = if (it.vehicleTypeFilter == vt) null else vt) } },
                    label = { Text(vt.shortLabel) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GcColors.Amber,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = minCapText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() }.take(6)
                    minCapText = cleaned
                    onUpdateFilter { it.copy(minCapacityKg = cleaned.toDoubleOrNull()) }
                },
                label = { Text("Min Cap (kg)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = maxPriceText,
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() }.take(5)
                    maxPriceText = cleaned
                    onUpdateFilter { it.copy(maxPricePerKm = cleaned.toDoubleOrNull()) }
                },
                label = { Text("Max ₹/km") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        Text("Sort By", style = MaterialTheme.typography.labelMedium, color = GcColors.NavyDeep)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SortOption.entries.forEach { opt ->
                FilterChip(
                    selected = filter.sortOption == opt,
                    onClick = { onUpdateFilter { it.copy(sortOption = opt) } },
                    label = { Text(opt.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GcColors.NavyDeep,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }
}

@Composable
private fun VehicleCard(
    match: VehicleMatch,
    coverBitmap: Bitmap?,
    onRequestLoadImage: (String) -> Unit,
    onCardClick: () -> Unit,
    onCallClick: () -> Unit,
    onWhatsAppClick: () -> Unit
) {
    val v = match.vehicle
    val isLive = GeoMatcher.isLivePing(v.locationUpdatedAtMs)
    val badgeLabel = when (match.matchType) {
        MatchType.ROUTE_MATCH -> "Route Match"
        MatchType.OPEN_ROUTE -> "Open Route"
        MatchType.PICKUP_MATCH -> v.vehicleType.shortLabel
    }
    val badgeBg = when (match.matchType) {
        MatchType.ROUTE_MATCH -> GcColors.EmeraldSoft
        MatchType.OPEN_ROUTE -> GcColors.AmberSoft
        MatchType.PICKUP_MATCH -> GcColors.NavySoft
    }
    val badgeFg = when (match.matchType) {
        MatchType.ROUTE_MATCH -> Color(0xFF065F46)
        MatchType.OPEN_ROUTE -> GcColors.AmberDark
        MatchType.PICKUP_MATCH -> GcColors.NavyDeep
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GcColors.Border),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VehiclePhotoOrVector(
                    vehicleType = v.vehicleType,
                    isAvailable = v.isAvailable,
                    imageId = v.photoIds.firstOrNull(),
                    bitmap = coverBitmap,
                    onRequestLoad = onRequestLoadImage,
                    modifier = Modifier.size(92.dp)
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = v.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = GcColors.NavyDeep,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = "${v.vehicleNumber} · ${v.bodyType.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = GcColors.TextMuted
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "₹${v.pricePerKm.toInt()}/km",
                            style = MaterialTheme.typography.titleSmall,
                            color = GcColors.AmberDark,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${v.capacityKg.toInt()} kg",
                            style = MaterialTheme.typography.labelMedium,
                            color = GcColors.NavyDeep
                        )
                        if (match.fromDistanceKm != null) {
                            Text(
                                text = "${GeoMatcher.formatDistance(match.fromDistanceKm)} away",
                                style = MaterialTheme.typography.labelSmall,
                                color = GcColors.Emerald
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        GcPinIcon(GcColors.TextMuted, Modifier.size(13.dp))
                        Text(
                            text = v.displayLocation,
                            style = MaterialTheme.typography.bodySmall,
                            color = GcColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isLive) GcColors.Emerald else GcColors.TextMuted)
                        )
                        Text(
                            text = "${GeoMatcher.formatPingAge(v.locationUpdatedAtMs)} · ${v.locationSource.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLive) Color(0xFF065F46) else GcColors.TextMuted
                        )
                    }
                }
            }

            if (v.desiredDestinations.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("To:", style = MaterialTheme.typography.labelSmall, color = GcColors.TextMuted)
                    v.desiredDestinations.take(5).forEach { dest ->
                        Surface(
                            color = GcColors.NavySoft,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = dest.label.ifBlank { dest.city },
                                style = MaterialTheme.typography.labelSmall,
                                color = GcColors.NavyDeep,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Open route — willing to travel to any destination",
                    style = MaterialTheme.typography.labelSmall,
                    color = GcColors.AmberDark
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onCallClick,
                    colors = ButtonDefaults.buttonColors(containerColor = GcColors.NavyDeep, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    GcPhoneIcon(Color.White, Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Call", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onWhatsAppClick,
                    colors = ButtonDefaults.buttonColors(containerColor = GcColors.WhatsApp, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    GcMessageIcon(Color.White, Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun VehicleDetailSheet(
    match: VehicleMatch,
    imageBitmaps: Map<String, Bitmap>,
    onRequestLoadImage: (String) -> Unit,
    onCallOwner: () -> Unit,
    onWhatsAppOwner: () -> Unit,
    onOpenRouteMap: () -> Unit
) {
    val v = match.vehicle
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = v.title, style = MaterialTheme.typography.headlineSmall, color = GcColors.NavyDeep)
        Text(
            text = "${v.vehicleNumber} · ${v.vehicleType.label} · ${v.bodyType.label}",
            style = MaterialTheme.typography.bodyMedium,
            color = GcColors.TextSecondary
        )

        if (v.photoIds.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(v.photoIds) { id ->
                    VehiclePhotoOrVector(
                        vehicleType = v.vehicleType,
                        isAvailable = v.isAvailable,
                        imageId = id,
                        bitmap = imageBitmaps[id],
                        onRequestLoad = onRequestLoadImage,
                        modifier = Modifier
                            .width(240.dp)
                            .height(160.dp)
                    )
                }
            }
        } else {
            VehiclePhotoOrVector(
                vehicleType = v.vehicleType,
                isAvailable = v.isAvailable,
                imageId = null,
                bitmap = null,
                onRequestLoad = onRequestLoadImage,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            )
        }

        // Key metrics row
        Surface(
            color = GcColors.SurfaceBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, GcColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DetailStat("Rate", "₹${v.pricePerKm.toInt()}/km", GcColors.AmberDark)
                DetailStat("Capacity", "${v.capacityKg.toInt()} kg", GcColors.NavyDeep)
                DetailStat(
                    "Pickup",
                    match.fromDistanceKm?.let { GeoMatcher.formatDistance(it) } ?: "—",
                    GcColors.Emerald
                )
                DetailStat(
                    "Dest",
                    match.toDistanceKm?.let { GeoMatcher.formatDistance(it) } ?: if (v.desiredDestinations.isEmpty()) "Open" else "—",
                    GcColors.NavyMid
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GcPinIcon(GcColors.NavyDeep, Modifier.size(16.dp))
            Text(v.displayLocation, style = MaterialTheme.typography.bodyLarge, color = GcColors.TextPrimary)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GcClockIcon(GcColors.Emerald, Modifier.size(16.dp))
            Text(
                "Updated ${GeoMatcher.formatPingAge(v.locationUpdatedAtMs)} · ${v.locationSource.label}",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (v.desiredDestinations.isNotEmpty()) {
            Text("Preferred Destinations", style = MaterialTheme.typography.titleSmall, color = GcColors.NavyDeep)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                v.desiredDestinations.forEach { d ->
                    Surface(color = GcColors.NavySoft, shape = RoundedCornerShape(999.dp)) {
                        Text(
                            text = d.label.ifBlank { d.city },
                            style = MaterialTheme.typography.labelMedium,
                            color = GcColors.NavyDeep,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        if (v.notes.isNotBlank()) {
            Text("Owner Notes", style = MaterialTheme.typography.titleSmall, color = GcColors.NavyDeep)
            Text(v.notes, style = MaterialTheme.typography.bodyMedium, color = GcColors.TextSecondary)
        }

        HorizontalDivider(color = GcColors.Border)

        // Owner contact card
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(v.ownerName.ifBlank { "Fleet Owner" }, style = MaterialTheme.typography.titleSmall, color = GcColors.NavyDeep)
                Text("+91 ${v.ownerPhone}", style = MaterialTheme.typography.bodyMedium, color = GcColors.TextSecondary)
            }
            Text("Direct contact · Zero fee", style = MaterialTheme.typography.labelSmall, color = GcColors.Emerald)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onCallOwner,
                colors = ButtonDefaults.buttonColors(containerColor = GcColors.NavyDeep, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                GcPhoneIcon(Color.White, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Call")
            }
            Button(
                onClick = onWhatsAppOwner,
                colors = ButtonDefaults.buttonColors(containerColor = GcColors.WhatsApp, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                GcMessageIcon(Color.White, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("WhatsApp")
            }
            OutlinedButton(
                onClick = onOpenRouteMap,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GcColors.NavyDeep),
                modifier = Modifier.height(48.dp)
            ) {
                GcRouteIcon(GcColors.NavyDeep, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Map", color = GcColors.NavyDeep)
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun DetailStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.ExtraBold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = GcColors.TextMuted)
    }
}
