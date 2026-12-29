package com.gaadichahiye.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gaadichahiye.app.data.GeoPoint
import com.gaadichahiye.app.data.IndianHubs
import com.gaadichahiye.app.data.NominatimClient
import com.gaadichahiye.app.data.SystemStatus
import com.gaadichahiye.app.data.VehicleType
import com.gaadichahiye.app.ui.theme.GcColors
import kotlinx.coroutines.delay

@Composable
fun LiveStatusPill(
    status: SystemStatus?,
    loading: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val isUp = status?.isUp == true
    val bgColor = when {
        loading -> Color.White.copy(alpha = 0.16f)
        isUp -> GcColors.EmeraldSoft
        else -> GcColors.AmberSoft
    }
    val dotColor = when {
        loading -> Color.White
        isUp -> GcColors.Emerald
        else -> GcColors.Amber
    }
    val textColor = when {
        loading -> Color.White
        isUp -> Color(0xFF065F46)
        else -> GcColors.AmberDark
    }
    val label = when {
        loading -> "Checking..."
        isUp -> "LIVE · ${status!!.availableVehicles} ready"
        status != null -> "Status: ${status.status}"
        else -> "Offline"
    }
    Surface(
        modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun VehicleVectorArtwork(
    vehicleType: VehicleType,
    isAvailable: Boolean,
    modifier: Modifier = Modifier
) {
    val bgBrush = Brush.linearGradient(
        colors = if (isAvailable) {
            listOf(GcColors.NavyDeep, GcColors.NavyMid)
        } else {
            listOf(Color(0xFF475569), Color(0xFF64748B))
        }
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgBrush),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val w = size.width
            val h = size.height
            val bodyW = when (vehicleType) {
                VehicleType.THREE_WHEELER -> 0.36f
                VehicleType.MINI_TRUCK, VehicleType.PICKUP -> 0.44f
                VehicleType.TEMPO -> 0.50f
                VehicleType.LCV_14FT -> 0.56f
                VehicleType.TRUCK_19FT, VehicleType.CONTAINER_20FT, VehicleType.FLATBED -> 0.62f
            }
            val startX = (1f - (bodyW + 0.24f)) / 2f
            // Road line
            drawLine(
                Color.White.copy(alpha = 0.22f),
                Offset(0f, h * 0.80f),
                Offset(w, h * 0.80f),
                strokeWidth = 3f
            )
            // Cargo area
            if (vehicleType == VehicleType.FLATBED) {
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(w * startX, h * 0.56f),
                    size = Size(w * bodyW, h * 0.14f),
                    cornerRadius = CornerRadius(4f)
                )
                drawRoundRect(
                    color = GcColors.Amber,
                    topLeft = Offset(w * (startX + 0.04f), h * 0.40f),
                    size = Size(w * (bodyW - 0.10f), h * 0.15f),
                    cornerRadius = CornerRadius(4f)
                )
            } else {
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(w * startX, h * 0.30f),
                    size = Size(w * bodyW, h * 0.40f),
                    cornerRadius = CornerRadius(6f)
                )
                drawRect(
                    color = GcColors.Amber,
                    topLeft = Offset(w * startX, h * 0.46f),
                    size = Size(w * bodyW, h * 0.09f)
                )
            }
            // Cab
            val cabX = startX + bodyW + 0.02f
            val cabPath = Path().apply {
                moveTo(w * cabX, h * 0.38f)
                lineTo(w * (cabX + 0.14f), h * 0.38f)
                lineTo(w * (cabX + 0.22f), h * 0.53f)
                lineTo(w * (cabX + 0.22f), h * 0.70f)
                lineTo(w * cabX, h * 0.70f)
                close()
            }
            drawPath(cabPath, Color.White)
            val windowPath = Path().apply {
                moveTo(w * (cabX + 0.03f), h * 0.42f)
                lineTo(w * (cabX + 0.12f), h * 0.42f)
                lineTo(w * (cabX + 0.18f), h * 0.53f)
                lineTo(w * (cabX + 0.03f), h * 0.53f)
                close()
            }
            drawPath(windowPath, GcColors.NavyDeep)
            // Wheels
            val rearX = startX + bodyW * 0.28f
            val frontX = cabX + 0.13f
            drawCircle(Color(0xFF0B1D30), radius = h * 0.12f, center = Offset(w * rearX, h * 0.72f))
            drawCircle(GcColors.Amber, radius = h * 0.05f, center = Offset(w * rearX, h * 0.72f))
            drawCircle(Color(0xFF0B1D30), radius = h * 0.12f, center = Offset(w * frontX, h * 0.72f))
            drawCircle(GcColors.Amber, radius = h * 0.05f, center = Offset(w * frontX, h * 0.72f))
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
            color = Color.Black.copy(alpha = 0.45f),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = vehicleType.shortLabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun VehiclePhotoOrVector(
    vehicleType: VehicleType,
    isAvailable: Boolean,
    imageId: String?,
    bitmap: Bitmap?,
    onRequestLoad: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(imageId) {
        if (!imageId.isNullOrBlank() && bitmap == null) {
            onRequestLoad(imageId)
        }
    }
    if (bitmap != null && !bitmap.isRecycled) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = vehicleType.label,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(12.dp))
        )
    } else {
        VehicleVectorArtwork(
            vehicleType = vehicleType,
            isAvailable = isAvailable,
            modifier = modifier
        )
    }
}

@Composable
fun RadiusSelector(
    label: String,
    selectedRadiusKm: Double,
    onRadiusChange: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val presets = listOf(5.0, 10.0, 25.0)
    var showCustom by remember(selectedRadiusKm) {
        mutableStateOf(selectedRadiusKm !in presets)
    }
    var customText by remember(selectedRadiusKm) {
        mutableStateOf(if (selectedRadiusKm % 1.0 == 0.0) selectedRadiusKm.toInt().toString() else selectedRadiusKm.toString())
    }

    Column(modifier = modifier) {
        Text(
            text = "$label: ${if (selectedRadiusKm % 1.0 == 0.0) selectedRadiusKm.toInt() else selectedRadiusKm} km",
            style = MaterialTheme.typography.labelMedium,
            color = GcColors.TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { km ->
                val isSelected = !showCustom && selectedRadiusKm == km
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        showCustom = false
                        customText = km.toInt().toString()
                        onRadiusChange(km)
                    },
                    label = { Text("${km.toInt()} km") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GcColors.NavyDeep,
                        selectedLabelColor = Color.White
                    )
                )
            }
            FilterChip(
                selected = showCustom,
                onClick = { showCustom = true },
                label = { Text("Custom") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GcColors.Amber,
                    selectedLabelColor = Color.White
                )
            )
        }
        if (showCustom) {
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = customText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() }.take(3)
                    customText = filtered
                    val parsed = filtered.toDoubleOrNull()
                    if (parsed != null && parsed in 1.0..500.0) {
                        onRadiusChange(parsed)
                    }
                },
                label = { Text("Custom radius (1–500 km)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(0.62f),
                supportingText = {
                    val v = customText.toDoubleOrNull()
                    if (customText.isNotEmpty() && (v == null || v !in 1.0..500.0)) {
                        Text("Enter 1 to 500", color = GcColors.RedError)
                    }
                }
            )
        }
    }
}

@Composable
fun LocationAutocompleteField(
    label: String,
    placeholder: String,
    selectedPoint: GeoPoint?,
    onPointSelected: (GeoPoint?) -> Unit,
    modifier: Modifier = Modifier,
    showGpsButton: Boolean = false,
    onGpsClick: (() -> Unit)? = null
) {
    var queryText by remember { mutableStateOf(selectedPoint?.label.orEmpty()) }
    var expanded by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<GeoPoint>>(IndianHubs.MAJOR_CITIES.take(6).map { it.toGeoPoint() }) }
    var fallbackNote by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedPoint) {
        if (selectedPoint != null && selectedPoint.label != queryText) {
            queryText = selectedPoint.label
        } else if (selectedPoint == null && queryText.isNotEmpty() && !expanded) {
            queryText = ""
        }
    }

    LaunchedEffect(queryText, expanded) {
        if (!expanded) return@LaunchedEffect
        val trimmed = queryText.trim()
        // Immediate offline hubs suggestions
        suggestions = IndianHubs.search(trimmed, limit = 6).map { it.toGeoPoint() }
        fallbackNote = null
        if (trimmed.length >= 3) {
            delay(500L)
            searching = true
            val res = NominatimClient.searchPlaces(trimmed)
            suggestions = res.results
            fallbackNote = if (res.usedFallback) res.note else null
            searching = false
        }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = queryText,
                onValueChange = {
                    queryText = it
                    expanded = true
                    if (it.isBlank()) onPointSelected(null)
                },
                label = { Text(label) },
                placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                leadingIcon = {
                    GcPinIcon(
                        tint = if (selectedPoint != null) GcColors.Emerald else GcColors.NavyMid,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = GcColors.NavyDeep
                            )
                        }
                        if (queryText.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    queryText = ""
                                    expanded = false
                                    fallbackNote = null
                                    onPointSelected(null)
                                }
                            ) {
                                GcCloseIcon(GcColors.TextMuted, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GcColors.NavyDeep,
                    unfocusedBorderColor = GcColors.Border,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                ),
                modifier = Modifier.weight(1f)
            )
            if (showGpsButton && onGpsClick != null) {
                Surface(
                    color = GcColors.NavyDeep,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .size(52.dp)
                        .clickable(onClick = {
                            expanded = false
                            onGpsClick()
                        })
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        GcGpsIcon(tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }

        if (expanded) {
            Spacer(Modifier.height(4.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, GcColors.Border)
            ) {
                Column {
                    if (!fallbackNote.isNullOrBlank()) {
                        Text(
                            text = fallbackNote!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = GcColors.AmberDark,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(GcColors.AmberSoft)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    suggestions.take(6).forEachIndexed { idx, point ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    queryText = point.label
                                    expanded = false
                                    fallbackNote = null
                                    onPointSelected(point)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GcPinIcon(tint = GcColors.Amber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = point.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GcColors.TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${"%.3f".format(point.lat)}, ${"%.3f".format(point.lng)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = GcColors.TextMuted
                                )
                            }
                        }
                        if (idx < suggestions.lastIndex && idx < 5) {
                            HorizontalDivider(color = GcColors.Border.copy(alpha = 0.6f))
                        }
                    }
                    if (suggestions.isEmpty() && !searching) {
                        Text(
                            text = "No matching locations found.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}
