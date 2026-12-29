package com.gaadichahiye.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gaadichahiye.app.data.PhoneAuthUtils
import com.gaadichahiye.app.data.UserRole
import com.gaadichahiye.app.data.VehicleMatch
import com.gaadichahiye.app.ui.components.GcProfileIcon
import com.gaadichahiye.app.ui.components.GcSearchIcon
import com.gaadichahiye.app.ui.components.GcTruckIcon
import com.gaadichahiye.app.ui.screens.AuthScreen
import com.gaadichahiye.app.ui.screens.FleetScreen
import com.gaadichahiye.app.ui.screens.ProfileStatusScreen
import com.gaadichahiye.app.ui.screens.SearchScreen
import com.gaadichahiye.app.ui.state.AppViewModel
import com.gaadichahiye.app.ui.theme.GaadiChahiyeTheme
import com.gaadichahiye.app.ui.theme.GcColors

private enum class AppTab(val label: String) {
    SEARCH("Search"),
    FLEET("My Fleet"),
    STATUS("Status")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GaadiChahiyeTheme {
                GaadiChahiyeRoot()
            }
        }
    }
}

@Composable
private fun GaadiChahiyeRoot(vm: AppViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableStateOf(AppTab.SEARCH) }

    val fgPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            vm.postMessage("Location permission granted.")
            if (state.autoShareEnabled) {
                vm.setAutoShareEnabled(true)
            }
        } else {
            vm.postMessage("Location permission denied. You can still select Indian city hubs manually.")
        }
    }

    // CRITICAL: Launch post-login Firestore refreshes inside LaunchedEffect(currentUser?.uid)
    LaunchedEffect(state.currentUser?.uid) {
        val uid = state.currentUser?.uid
        if (uid != null) {
            activeTab = AppTab.SEARCH
            vm.loadPostLoginData(uid)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearMessage()
        }
    }

    if (state.initializing) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = GcColors.NavyDeep)
        }
        return
    }

    val user = state.currentUser
    if (user == null || state.session == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            AuthScreen(
                authLoading = state.authLoading,
                authError = state.authError,
                systemStatus = state.systemStatus,
                statusLoading = state.statusLoading,
                onRefreshStatus = vm::refreshPublicStatus,
                onClearError = vm::clearAuthError,
                onSignIn = vm::signIn,
                onRegister = vm::register
            )
        }
        return
    }

    val tabs = if (user.role == UserRole.ROLE_OWNER) {
        listOf(AppTab.SEARCH, AppTab.FLEET, AppTab.STATUS)
    } else {
        listOf(AppTab.SEARCH, AppTab.STATUS)
    }
    val safeTab = if (activeTab in tabs) activeTab else AppTab.SEARCH

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        containerColor = GcColors.SurfaceBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 4.dp
            ) {
                tabs.forEach { tab ->
                    val selected = safeTab == tab
                    val tint = if (selected) GcColors.NavyDeep else GcColors.TextMuted
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            activeTab = tab
                            if (tab == AppTab.FLEET) {
                                vm.syncJobStatusFlag()
                                vm.refreshOwnerPings(user.uid)
                            }
                        },
                        icon = {
                            when (tab) {
                                AppTab.SEARCH -> GcSearchIcon(tint, Modifier.size(22.dp))
                                AppTab.FLEET -> GcTruckIcon(tint, Modifier.size(22.dp))
                                AppTab.STATUS -> GcProfileIcon(tint, Modifier.size(22.dp))
                            }
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = GcColors.NavyDeep,
                            selectedTextColor = GcColors.NavyDeep,
                            indicatorColor = GcColors.AmberSoft,
                            unselectedIconColor = GcColors.TextMuted,
                            unselectedTextColor = GcColors.TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (safeTab) {
                AppTab.SEARCH -> SearchScreen(
                    filter = state.searchFilter,
                    matches = state.matchedVehicles,
                    loading = state.vehiclesLoading,
                    error = state.vehiclesError,
                    systemStatus = state.systemStatus,
                    imageBitmaps = state.imageBitmaps,
                    onUpdateFilter = vm::updateSearchFilter,
                    onResetFilters = vm::resetFilters,
                    onRefresh = vm::refreshVehicles,
                    onRequestGpsFrom = { callback ->
                        if (com.gaadichahiye.app.location.LocationHelper.hasForegroundLocationPermission(context)) {
                            vm.resolveDeviceGpsPoint(callback)
                        } else {
                            fgPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                            callback(null)
                        }
                    },
                    onRequestLoadImage = vm::requestImageLoad,
                    onCallOwner = { phone -> openDialer(context, phone) },
                    onWhatsAppOwner = { match ->
                        openWhatsApp(
                            context = context,
                            match = match,
                            fromLabel = state.searchFilter.fromPoint?.label,
                            toLabel = state.searchFilter.toPoint?.label
                        )
                    },
                    onOpenRouteMap = { match -> openRouteMap(context, match) }
                )

                AppTab.FLEET -> FleetScreen(
                    vehicles = state.myVehicles,
                    pings = state.ownerPings,
                    imageBitmaps = state.imageBitmaps,
                    autoShareEnabled = state.autoShareEnabled,
                    jobScheduled = state.jobScheduled,
                    lastPingAtMs = state.lastPingAtMs,
                    lastPingSummary = state.lastPingSummary,
                    busy = state.fleetBusy,
                    onToggleAutoShare = { enabled ->
                        if (enabled && !com.gaadichahiye.app.location.LocationHelper.hasForegroundLocationPermission(context)) {
                            fgPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                        vm.setAutoShareEnabled(enabled)
                    },
                    onSendLocationNow = {
                        if (!com.gaadichahiye.app.location.LocationHelper.hasForegroundLocationPermission(context)) {
                            fgPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            vm.sendLocationNow()
                        }
                    },
                    onRequestForegroundPermission = {
                        fgPermLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    onOpenBackgroundSettings = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                    onRequestGpsPoint = { callback ->
                        if (com.gaadichahiye.app.location.LocationHelper.hasForegroundLocationPermission(context)) {
                            vm.resolveDeviceGpsPoint(callback)
                        } else {
                            fgPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                            callback(null)
                        }
                    },
                    onToggleAvailability = vm::toggleVehicleAvailability,
                    onSaveVehicle = vm::saveVehicle,
                    onDeleteVehicle = vm::deleteVehicle,
                    onRequestLoadImage = vm::requestImageLoad
                )

                AppTab.STATUS -> ProfileStatusScreen(
                    user = user,
                    systemStatus = state.systemStatus,
                    statusLoading = state.statusLoading,
                    statusError = state.statusError,
                    onRefreshStatus = vm::refreshPublicStatus,
                    onSignOut = vm::signOut
                )
            }
        }
    }
}

private fun openDialer(context: android.content.Context, phone: String) {
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse(PhoneAuthUtils.dialUri(phone)))
    runCatching { context.startActivity(intent) }
}

private fun openWhatsApp(
    context: android.content.Context,
    match: VehicleMatch,
    fromLabel: String?,
    toLabel: String?
) {
    val url = PhoneAuthUtils.whatsappUri(
        ownerPhone = match.vehicle.ownerPhone,
        vehicleTitle = match.vehicle.title,
        vehicleNumber = match.vehicle.vehicleNumber,
        fromLabel = fromLabel,
        toLabel = toLabel
    )
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching { context.startActivity(intent) }
}

private fun openRouteMap(context: android.content.Context, match: VehicleMatch) {
    val v = match.vehicle
    val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse(PhoneAuthUtils.geoUri(v.currentLat, v.currentLng, v.title)))
    if (runCatching { context.startActivity(geoIntent) }.isFailure) {
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(PhoneAuthUtils.googleMapsUri(v.currentLat, v.currentLng)))
        runCatching { context.startActivity(webIntent) }
    }
}
