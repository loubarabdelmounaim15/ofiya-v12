package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.data.SpainData
import com.example.localization.LocalStrings
import com.example.model.CraftType
import com.example.model.Craftsman
import com.example.model.SpanishCityInfo
import com.example.ui.theme.*
import com.google.android.gms.location.LocationServices
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import java.util.Locale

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
    var focusedCraftsman by remember { mutableStateOf<Craftsman?>(craftsmen.firstOrNull()) }
    var userLocation by remember { mutableStateOf<Location?>(null) }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
        if (granted) {
            fetchUserGpsLocation(context) { loc ->
                userLocation = loc
            }
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            fetchUserGpsLocation(context) { loc ->
                userLocation = loc
            }
        }
    }

    // Sort craftsmen by distance from user if location is available
    val sortedCraftsmen = remember(craftsmen, userLocation) {
        val uLoc = userLocation
        if (uLoc != null) {
            craftsmen.sortedBy { c ->
                SpainData.calculateDistanceKm(uLoc.latitude, uLoc.longitude, c.latitude, c.longitude)
            }
        } else {
            craftsmen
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
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { mapView.onDestroy() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Cream50)
    ) {
        // GPS permission rationale banner if not granted
        if (!hasLocationPermission) {
            Surface(
                color = AmberContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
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
                        text = strings.gpsPermissionRationale,
                        fontSize = 11.sp,
                        color = CharcoalText,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(text = strings.enableGpsBtn, fontSize = 11.sp, color = Color.White)
                    }
                }
            }
        }

        // Quick Spain City Filter Row
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(Cream100)
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SpainData.SPANISH_CITIES) { city ->
                val isCitySelected = selectedCity?.name == city.name
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isCitySelected) AmberPrimary else Cream200,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onCitySelected(city)
                            val matching = sortedCraftsmen.firstOrNull { it.city.equals(city.name, ignoreCase = true) }
                            if (matching != null) {
                                focusedCraftsman = matching
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = city.name,
                            tint = if (isCitySelected) Color.White else Charcoal800,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = city.name,
                            fontSize = 13.sp,
                            fontWeight = if (isCitySelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isCitySelected) Color.White else CharcoalText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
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
                factory = { ctx ->
                    mapView.apply {
                        getMapAsync { map ->
                            // Use free OpenFreeMap Liberty vector style (no Google Maps, no API key needed)
                            map.setStyle("https://tiles.openfreemap.org/styles/liberty") { style ->
                                // Center on Madrid by default
                                map.cameraPosition = CameraPosition.Builder()
                                    .target(LatLng(40.4168, -3.7038))
                                    .zoom(6.0)
                                    .build()

                                // Add markers for craftsmen
                                sortedCraftsmen.forEach { craftsman ->
                                    map.addMarker(
                                        MarkerOptions()
                                            .position(LatLng(craftsman.latitude, craftsman.longitude))
                                            .title(craftsman.name)
                                            .snippet("${craftsman.craft} • ${craftsman.city}")
                                    )
                                }

                                map.setOnMarkerClickListener { marker ->
                                    val match = sortedCraftsmen.firstOrNull {
                                        kotlin.math.abs(it.latitude - marker.position.latitude) < 0.01 &&
                                            kotlin.math.abs(it.longitude - marker.position.longitude) < 0.01
                                    }
                                    if (match != null) {
                                        focusedCraftsman = match
                                    }
                                    true
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top Map Overlay Badge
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
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = strings.mapTitle,
                        tint = AmberPrimary,
                        modifier = Modifier.size(18.dp)
                    )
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
                        Text(
                            text = "${sortedCraftsmen.size} ${strings.mapActiveProsCount}",
                            fontSize = 11.sp,
                            color = Cream200,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Re-centre GPS Button
            if (hasLocationPermission) {
                FloatingActionButton(
                    onClick = {
                        fetchUserGpsLocation(context) { loc ->
                            userLocation = loc
                            mapView.getMapAsync { map ->
                                map.animateCamera(
                                    CameraUpdateFactory.newLatLngZoom(
                                        LatLng(loc.latitude, loc.longitude),
                                        11.0
                                    ),
                                    1000
                                )
                            }
                        }
                    },
                    containerColor = Charcoal900,
                    contentColor = AmberPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = strings.recenterMap,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Bottom Selected Craftsman Preview Card
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .fillMaxWidth()
            ) {
                AnimatedVisibility(
                    visible = focusedCraftsman != null,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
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
                            colors = CardDefaults.cardColors(containerColor = Cream50),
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
                                                color = CharcoalText,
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
                                                if (distanceKm != null) " • ${String.format(Locale.getDefault(), "%.1f", distanceKm)} km ${strings.distanceAwayLabel}" else "",
                                            fontSize = 13.sp,
                                            color = Charcoal600,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = "Rating",
                                                tint = AmberPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(
                                                text = "${craftsman.rating} (${craftsman.reviewCount} ${strings.ratingReviews})",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = CharcoalText,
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
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Charcoal700)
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
                                            color = CharcoalText,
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
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AmberPrimary,
                                            contentColor = Color.White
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

private fun fetchUserGpsLocation(context: Context, onLocationResult: (Location) -> Unit) {
    runCatching {
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                onLocationResult(location)
            }
        }
    }
}

fun openGoogleMapsLocation(context: Context, lat: Double, lon: Double, label: String) {
    try {
        val uri = Uri.parse("geo:$lat,$lon?q=$lat,$lon($label)")
        val mapIntent = Intent(Intent.ACTION_VIEW, uri)
        mapIntent.setPackage("com.google.android.apps.maps")
        if (mapIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(mapIntent)
        } else {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lon")
            val webIntent = Intent(Intent.ACTION_VIEW, webUri)
            context.startActivity(webIntent)
        }
    } catch (e: Exception) {
        val fallbackUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lon")
        context.startActivity(Intent(Intent.ACTION_VIEW, fallbackUri))
    }
}
