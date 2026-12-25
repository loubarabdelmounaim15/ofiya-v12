package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import java.util.concurrent.atomic.AtomicBoolean
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.SpainData
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.CraftType
import com.example.model.Craftsman
import com.example.model.SpanishCityInfo
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal600
import com.example.ui.theme.Charcoal700
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.Charcoal950
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.Cream100
import com.example.ui.theme.Cream200
import com.example.ui.theme.Cream50
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.StatusError
import com.example.v5.MapClusterHelper
import com.example.v5.MapClusterNode
import com.example.v5.OfiYaV115Features
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import java.util.Locale

private const val OPENFREEMAP_LIBERTY_STYLE = "https://tiles.openfreemap.org/styles/liberty"

@Composable
fun SpainInteractiveMap(
    craftsmen: List<Craftsman>,
    selectedCity: SpanishCityInfo? = null,
    onCitySelected: (SpanishCityInfo) -> Unit = {},
    onCraftsmanClick: (Craftsman) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val currentLanguage = LocalLanguage.current
    val reducedMotion = LocalReducedMotion.current

    var activeCity by remember(selectedCity) { mutableStateOf(selectedCity) }
    var focusedCraftsman by remember { mutableStateOf<Craftsman?>(craftsmen.firstOrNull()) }
    var userLocation by remember { mutableStateOf<Location?>(null) }
    var hasLocationPermission by remember {
        mutableStateOf(hasAnyLocationPermission(context))
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var gpsStatus by remember { mutableStateOf(if (hasLocationPermission) "loading" else "permission_denied") }
    var selectedCluster by remember { mutableStateOf<MapClusterNode?>(null) }

    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var mapStyleRef by remember { mutableStateOf<Style?>(null) }
    var styleLoadError by remember { mutableStateOf(false) }
    var styleReloadToken by remember { mutableIntStateOf(0) }
    var selectedRadiusKm by remember { mutableStateOf<Int?>(null) }
    var mapZoomLevel by remember { mutableDoubleStateOf(5.6) }
    val markerNodeMap = remember { mutableMapOf<Long, MapClusterNode>() }

    val refreshGps: () -> Unit = {
        if (!hasAnyLocationPermission(context)) {
            gpsStatus = "permission_denied"
        } else if (!isLocationProviderEnabled(context)) {
            gpsStatus = "provider_disabled"
        } else {
            gpsStatus = "loading"
            fetchUserGpsLocation(
                context = context,
                onLocationResult = { loc ->
                    userLocation = loc
                    gpsStatus = "ready"
                },
                onUnavailable = {
                    gpsStatus = if (userLocation != null) "ready" else "unavailable"
                }
            )
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        permissionDeniedOnce = !granted
        if (granted) {
            refreshGps()
            val map = mapRef
            val style = mapStyleRef
            if (map != null && style != null) {
                enableLocationPuckIfPermitted(context, map, style)
            }
        } else {
            gpsStatus = "permission_denied"
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            refreshGps()
        } else {
            gpsStatus = "permission_denied"
        }
    }

    val radiusFilteredCraftsmen = remember(craftsmen, userLocation, activeCity, selectedRadiusKm) {
        val centerLat = userLocation?.latitude ?: activeCity?.latitude ?: 40.4168
        val centerLon = userLocation?.longitude ?: activeCity?.longitude ?: -3.7038
        MapClusterHelper.filterByRadius(
            craftsmen = craftsmen,
            centerLat = centerLat,
            centerLon = centerLon,
            maxRadiusKm = selectedRadiusKm
        )
    }

    // Sort craftsmen by distance from user if location is available
    val sortedCraftsmen = remember(radiusFilteredCraftsmen, userLocation) {
        val uLoc = userLocation
        if (uLoc != null) {
            radiusFilteredCraftsmen.sortedBy { c ->
                SpainData.calculateDistanceKm(uLoc.latitude, uLoc.longitude, c.latitude, c.longitude)
            }
        } else {
            radiusFilteredCraftsmen
        }
    }

    val clusteredNodes = remember(sortedCraftsmen, mapZoomLevel) {
        MapClusterHelper.clusterCraftsmen(sortedCraftsmen, mapZoomLevel)
    }

    // Keep focusedCraftsman synced when list loads or filters change
    LaunchedEffect(sortedCraftsmen) {
        val currentId = focusedCraftsman?.id
        focusedCraftsman = if (currentId != null && sortedCraftsmen.any { it.id == currentId }) {
            sortedCraftsmen.first { it.id == currentId }
        } else {
            sortedCraftsmen.firstOrNull()
        }
    }

    // Initialize MapLibre
    remember(context) {
        runCatching {
            MapLibre.getInstance(context)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        var isDestroyed = false
        val currentState = lifecycleOwner.lifecycle.currentState
        if (currentState.isAtLeast(Lifecycle.State.STARTED)) {
            runCatching { mapView.onStart() }
        }
        if (currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            runCatching { mapView.onResume() }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!isDestroyed) runCatching { mapView.onStart() }
                Lifecycle.Event.ON_RESUME -> if (!isDestroyed) runCatching { mapView.onResume() }
                Lifecycle.Event.ON_PAUSE -> if (!isDestroyed) runCatching { mapView.onPause() }
                Lifecycle.Event.ON_STOP -> if (!isDestroyed) runCatching { mapView.onStop() }
                Lifecycle.Event.ON_DESTROY -> {
                    if (!isDestroyed) {
                        isDestroyed = true
                        runCatching { mapView.onDestroy() }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!isDestroyed) {
                isDestroyed = true
                runCatching { mapView.onDestroy() }
            }
        }
    }

    // Reload OpenFreeMap style initially or when user taps Retry
    LaunchedEffect(mapRef, styleReloadToken) {
        val map = mapRef ?: return@LaunchedEffect
        styleLoadError = false
        try {
            map.addOnCameraIdleListener {
                val z = map.cameraPosition.zoom
                if (kotlin.math.abs(z - mapZoomLevel) >= 0.45) {
                    mapZoomLevel = z
                }
            }
            map.setStyle(OPENFREEMAP_LIBERTY_STYLE) { style ->
                mapStyleRef = style
                styleLoadError = false
                if (activeCity == null) {
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(40.4168, -3.7038))
                        .zoom(5.6)
                        .build()
                    mapZoomLevel = 5.6
                }
                if (hasLocationPermission) {
                    enableLocationPuckIfPermitted(context, map, style)
                }
            }
        } catch (_: Exception) {
            styleLoadError = true
        }
    }

    // Dynamically update clustered or individual markers whenever craftsmen or zoom changes
    LaunchedEffect(mapRef, mapStyleRef, clusteredNodes, strings.mapClusterGroupLabel) {
        val map = mapRef ?: return@LaunchedEffect
        if (mapStyleRef == null) return@LaunchedEffect
        runCatching {
            markerNodeMap.clear()
            @Suppress("DEPRECATION")
            map.clear()
            clusteredNodes.forEach { node ->
                val title = if (node.isCluster) {
                    "${node.count} ${strings.mapActiveProsCount}"
                } else {
                    node.primaryCraftsman?.name.orEmpty()
                }
                val snippet = if (node.isCluster) {
                    strings.mapClusterGroupLabel
                } else {
                    val c = node.primaryCraftsman
                    if (c != null) "${c.city} • ${c.pricePerHour.toInt()} €/h" else ""
                }
                val pinPos = if (node.isCluster) {
                    LatLng(node.latitude, node.longitude)
                } else {
                    val proId = node.primaryCraftsman?.id ?: node.id
                    val fuzzed = OfiYaV115Features.fuzzCoordinates(node.latitude, node.longitude, proId)
                    LatLng(fuzzed.latitude, fuzzed.longitude)
                }
                @Suppress("DEPRECATION")
                val marker = map.addMarker(
                    MarkerOptions()
                        .position(pinPos)
                        .title(title)
                        .snippet(snippet)
                )
                markerNodeMap[marker.id] = node
            }
            @Suppress("DEPRECATION")
            map.setOnMarkerClickListener { marker ->
                val node = markerNodeMap[marker.id]
                if (node != null) {
                    if (node.isCluster) {
                        val nextZoom = MapClusterHelper.nextZoomForCluster(node, map.cameraPosition.zoom)
                        selectedCluster = node
                        focusedCraftsman = null
                        map.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(node.latitude, node.longitude),
                                nextZoom
                            ),
                            if (reducedMotion) 0 else 650
                        )
                    } else {
                        selectedCluster = null
                        focusedCraftsman = node.primaryCraftsman
                    }
                } else {
                    val fallback = sortedCraftsmen.firstOrNull {
                        it.name == marker.title &&
                            kotlin.math.abs(it.latitude - marker.position.latitude) < 0.01 &&
                            kotlin.math.abs(it.longitude - marker.position.longitude) < 0.01
                    }
                    if (fallback != null) {
                        selectedCluster = null
                        focusedCraftsman = fallback
                    }
                }
                true
            }
        }
    }

    // Animate camera whenever a city chip is selected or cleared
    LaunchedEffect(mapRef, mapStyleRef, activeCity) {
        val map = mapRef ?: return@LaunchedEffect
        if (mapStyleRef == null) return@LaunchedEffect
        val city = activeCity
        val target = if (city != null) {
            LatLng(city.latitude, city.longitude)
        } else {
            LatLng(40.4168, -3.7038)
        }
        val zoom = if (city != null) 10.5 else 5.6
        val duration = if (reducedMotion) 0 else 750
        runCatching {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(target, zoom), duration)
        }
    }

    // Enable GPS puck when permission flips to granted after style load
    LaunchedEffect(hasLocationPermission, mapRef, mapStyleRef) {
        val map = mapRef
        val style = mapStyleRef
        if (hasLocationPermission && map != null && style != null) {
            enableLocationPuckIfPermitted(context, map, style)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // GPS permission rationale banner if not granted
        if (!hasLocationPermission) {
            Surface(
                color = if (permissionDeniedOnce) MaterialTheme.colorScheme.surfaceVariant else AmberContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = AmberDark,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (permissionDeniedOnce) strings.mapPermissionDeniedHint else strings.gpsPermissionRationale,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = if (permissionDeniedOnce) MaterialTheme.colorScheme.onSurfaceVariant else CharcoalText,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("map_enable_gps_button")
                    ) {
                        Text(
                            text = strings.enableGpsBtn,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        } else if (gpsStatus == "provider_disabled" || gpsStatus == "unavailable") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("map_gps_status_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = AmberDark,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (gpsStatus == "provider_disabled") strings.mapGpsDisabled else strings.mapGpsUnavailable,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (gpsStatus == "provider_disabled") {
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("map_open_location_settings_button")
                        ) {
                            Text(
                                text = strings.mapOpenLocationSettingsBtn,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Quick Spain City Filter Row
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SpainData.SPANISH_CITIES, key = { it.name }) { city ->
                val isCitySelected = activeCity?.name == city.name
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isCitySelected) AmberPrimary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            val nextCity = if (isCitySelected) null else city
                            activeCity = nextCity
                            if (nextCity != null) {
                                onCitySelected(nextCity)
                                val matching = sortedCraftsmen.firstOrNull { it.city.equals(nextCity.name, ignoreCase = true) }
                                if (matching != null) {
                                    focusedCraftsman = matching
                                }
                            }
                        }
                        .testTag("map_city_chip_${city.name}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = city.name,
                            tint = if (isCitySelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = city.name,
                            fontSize = 13.sp,
                            fontWeight = if (isCitySelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isCitySelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Interactive Radius Filter Row (All Spain / 10 / 25 / 50 / 100 km)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(bottom = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MapClusterHelper.RADIUS_OPTIONS_KM, key = { it ?: -1 }) { radiusOpt ->
                val isSelected = selectedRadiusKm == radiusOpt
                val label = if (radiusOpt == null) strings.mapRadiusAllLabel else "$radiusOpt ${strings.kmAway}"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) Charcoal900 else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { selectedRadiusKm = radiusOpt }
                        .testTag("map_radius_chip_${radiusOpt ?: "all"}")
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // MapLibre Map Container with OpenFreeMap / OSM-based style
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AndroidView(
                factory = {
                    mapView.apply {
                        addOnDidFailLoadingMapListener {
                            styleLoadError = true
                        }
                        getMapAsync { map ->
                            mapRef = map
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top Map Overlay Badge
            val pulseAlpha = if (reducedMotion) {
                1f
            } else {
                val pulseTransition = rememberInfiniteTransition(label = "map_badge_pulse")
                val animatedAlpha by pulseTransition.animateFloat(
                    initialValue = 0.4f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(900),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "map_dot_alpha"
                )
                animatedAlpha
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp),
                shape = RoundedCornerShape(12.dp),
                color = Charcoal900.copy(alpha = 0.9f),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = strings.mapTitle,
                            tint = AmberPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .alpha(pulseAlpha)
                                .background(AmberPrimary, CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = strings.mapCoverageBadge,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                        val accuracyText = MapClusterHelper.formatAccuracyLabel(userLocation?.accuracy)
                        val subtitleLine = when {
                            gpsStatus == "loading" -> strings.mapGpsSearching
                            accuracyText != null -> "${sortedCraftsmen.size} ${strings.mapActiveProsCount} • GPS $accuracyText"
                            else -> "${sortedCraftsmen.size} ${strings.mapActiveProsCount}"
                        }
                        Text(
                            text = subtitleLine,
                            fontSize = 11.sp,
                            color = Cream200,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Re-centre GPS Button
            if (hasLocationPermission) {
                FloatingActionButton(
                    onClick = {
                        if (!isLocationProviderEnabled(context)) {
                            gpsStatus = "provider_disabled"
                        } else {
                            gpsStatus = "loading"
                            fetchUserGpsLocation(
                                context = context,
                                onLocationResult = { loc ->
                                    userLocation = loc
                                    gpsStatus = "ready"
                                    runCatching {
                                        mapRef?.animateCamera(
                                            CameraUpdateFactory.newLatLngZoom(
                                                LatLng(loc.latitude, loc.longitude),
                                                11.0
                                            ),
                                            if (reducedMotion) 0 else 900
                                        )
                                    }
                                },
                                onUnavailable = {
                                    gpsStatus = if (userLocation != null) "ready" else "unavailable"
                                }
                            )
                        }
                    },
                    containerColor = Charcoal900,
                    contentColor = AmberPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .size(48.dp)
                        .testTag("map_recenter_gps_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = strings.recenterMap,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Style Load / Offline Error Banner with Retry
            if (styleLoadError) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                        .border(1.dp, StatusError.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.mapLoadingError,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { styleReloadToken++ },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("map_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.retryBtn,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Empty area notice when no craftsmen match
            if (sortedCraftsmen.isEmpty() && !styleLoadError) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Charcoal900.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                ) {
                    Text(
                        text = strings.emptyMapCraftsmen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Cream200,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            // Bottom Selected Cluster Summary or Craftsman Preview Card
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .fillMaxWidth()
            ) {
                val activeCluster = selectedCluster
                if (activeCluster != null && focusedCraftsman == null) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AmberPrimary.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                            .testTag("map_cluster_summary_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${activeCluster.count} ${strings.mapActiveProsCount}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            activeCluster.craftsmen.take(3).forEach { pro ->
                                Text(
                                    text = "• ${pro.name} — ${pro.city} (${pro.pricePerHour.toInt()} €/h)",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedCluster = null
                                            focusedCraftsman = pro
                                        }
                                        .padding(vertical = 2.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { selectedCluster = null },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(strings.close, fontSize = 12.sp, maxLines = 1)
                                }
                                Button(
                                    onClick = {
                                        runCatching {
                                            mapRef?.let { map ->
                                                val z = MapClusterHelper.nextZoomForCluster(activeCluster, map.cameraPosition.zoom)
                                                map.animateCamera(
                                                    CameraUpdateFactory.newLatLngZoom(
                                                        LatLng(activeCluster.latitude, activeCluster.longitude),
                                                        z
                                                    ),
                                                    if (reducedMotion) 0 else 650
                                                )
                                            }
                                        }
                                        selectedCluster = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(strings.mapClusterZoomInBtn, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = focusedCraftsman != null,
                    enter = if (reducedMotion) fadeIn(tween(0)) else slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = if (reducedMotion) fadeOut(tween(0)) else slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val craftsman = focusedCraftsman
                    if (craftsman != null) {
                        val uLoc = userLocation
                        val distanceKm = if (uLoc != null) {
                            SpainData.calculateDistanceKm(uLoc.latitude, uLoc.longitude, craftsman.latitude, craftsman.longitude)
                        } else null

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AmberPrimary.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AnimatedCraftIcon(
                                        craftType = CraftType.fromId(craftsman.craft),
                                        size = 54.dp,
                                        isSelected = true
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = craftsman.name,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (craftsman.verified) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Default.Verified,
                                                    contentDescription = strings.verifiedBadge,
                                                    tint = AmberPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${craftsman.city} (${craftsman.postalCode}) • ${craftsman.pricePerHour.toInt()} €/h" +
                                                if (distanceKm != null) " • ${String.format(Locale.forLanguageTag(currentLanguage.code), "%.1f", distanceKm)} km ${strings.distanceAwayLabel}" else "",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = AmberPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(
                                                text = "${craftsman.rating} (${craftsman.reviewCount} ${strings.ratingReviews})",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            openGoogleMapsLocation(context, craftsman.latitude, craftsman.longitude, craftsman.name)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("map_open_google_maps_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = AmberPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = strings.openInGoogleMaps,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Button(
                                        onClick = { onCraftsmanClick(craftsman) },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("map_view_profile_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AmberPrimary,
                                            contentColor = Charcoal950
                                        )
                                    ) {
                                        Text(
                                            text = strings.viewProfile,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun hasAnyLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

@SuppressLint("MissingPermission")
private fun enableLocationPuckIfPermitted(context: Context, map: MapLibreMap, style: Style) {
    if (!hasAnyLocationPermission(context)) return
    runCatching {
        val locationComponent = map.locationComponent
        locationComponent.activateLocationComponent(
            LocationComponentActivationOptions.builder(context, style).build()
        )
        locationComponent.isLocationComponentEnabled = true
        locationComponent.cameraMode = CameraMode.NONE
        locationComponent.renderMode = RenderMode.COMPASS
    }
}

@SuppressLint("MissingPermission")
private fun fetchLastKnownFromLocationManager(context: Context): Location? {
    return runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val gps = runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
        val net = runCatching { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
        when {
            gps != null && net != null -> if (gps.time >= net.time) gps else net
            gps != null -> gps
            else -> net
        }
    }.getOrNull()
}

private fun isLocationProviderEnabled(context: Context): Boolean {
    return runCatching {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        val gpsOn = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val netOn = runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
        gpsOn || netOn
    }.getOrDefault(false)
}

@SuppressLint("MissingPermission")
private fun fetchUserGpsLocation(
    context: Context,
    onLocationResult: (Location) -> Unit,
    onUnavailable: () -> Unit = {}
) {
    if (!hasAnyLocationPermission(context)) {
        onUnavailable()
        return
    }
    val delivered = AtomicBoolean(false)
    val handler = Handler(Looper.getMainLooper())
    val timeoutRunnable = Runnable {
        if (delivered.compareAndSet(false, true)) {
            val lmLoc = fetchLastKnownFromLocationManager(context)
            if (lmLoc != null) onLocationResult(lmLoc) else onUnavailable()
        }
    }
    val deliverLocation: (Location) -> Unit = { loc ->
        if (delivered.compareAndSet(false, true)) {
            handler.removeCallbacks(timeoutRunnable)
            onLocationResult(loc)
        }
    }
    val fallbackToManager: () -> Unit = {
        if (delivered.compareAndSet(false, true)) {
            handler.removeCallbacks(timeoutRunnable)
            val lmLoc = fetchLastKnownFromLocationManager(context)
            if (lmLoc != null) onLocationResult(lmLoc) else onUnavailable()
        }
    }
    handler.postDelayed(timeoutRunnable, 4000L)
    runCatching {
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        fusedLocationClient.lastLocation
            .addOnSuccessListener { location ->
                if (location != null) {
                    deliverLocation(location)
                } else {
                    fusedLocationClient
                        .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                        .addOnSuccessListener { fresh ->
                            if (fresh != null) deliverLocation(fresh) else fallbackToManager()
                        }
                        .addOnFailureListener { fallbackToManager() }
                }
            }
            .addOnFailureListener { fallbackToManager() }
    }.onFailure {
        fallbackToManager()
    }
}

fun openGoogleMapsLocation(context: Context, lat: Double, lon: Double, label: String) {
    val encodedLabel = Uri.encode(label)
    try {
        val uri = Uri.parse("geo:$lat,$lon?q=$lat,$lon($encodedLabel)")
        val mapIntent = Intent(Intent.ACTION_VIEW, uri)
        mapIntent.setPackage("com.google.android.apps.maps")
        if (mapIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(mapIntent)
        } else {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lon")
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    } catch (_: Exception) {
        runCatching {
            val fallbackUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lon")
            context.startActivity(Intent(Intent.ACTION_VIEW, fallbackUri))
        }
    }
}
