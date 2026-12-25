package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SpainData
import com.example.data.TradeCatalog
import com.example.localization.AppLanguage
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.CraftType
import com.example.model.Craftsman
import com.example.model.SpanishCityInfo
import com.example.ui.components.AnimatedCraftIcon
import com.example.ui.components.CraftsmanCardSkeletonList
import com.example.ui.components.EmptyIllustrationKind
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.components.OfiYaEmptyStateCard
import com.example.ui.components.OfiYaStatusDotPill
import com.example.ui.components.SpainInteractiveMap
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.Charcoal950
import com.example.ui.theme.Cream200
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.v5.OfiYaV115Features
import kotlin.math.roundToInt

enum class CraftsmanSortOption(val id: String) {
    RECOMMENDED("recommended"),
    TOP_RATED("top_rated"),
    LOWEST_PRICE("lowest_price"),
    NEAREST("nearest")
}

fun computeCraftsmanRelevanceScore(
    craftsman: Craftsman,
    query: String,
    matchedBaseCrafts: Set<String> = emptySet(),
    referenceCity: SpanishCityInfo? = null
): Double {
    var score = 0.0
    if (craftsman.verified) score += 100.0
    if (craftsman.availability == "available") score += 50.0
    score += craftsman.rating * 10.0
    score += craftsman.reviewCount.coerceAtMost(50) * 0.2

    val q = query.trim().lowercase()
    if (q.isNotEmpty()) {
        if (craftsman.craft.equals(q, ignoreCase = true) ||
            matchedBaseCrafts.contains(craftsman.craft.lowercase())
        ) {
            score += 120.0
        }
        if (craftsman.name.lowercase().contains(q)) {
            score += 45.0
        }
        if (craftsman.city.lowercase().contains(q) ||
            craftsman.province.lowercase().contains(q) ||
            craftsman.postalCode.contains(q)
        ) {
            score += 35.0
        }
        if (referenceCity != null) {
            val distKm = SpainData.calculateDistanceKm(
                referenceCity.latitude,
                referenceCity.longitude,
                craftsman.latitude,
                craftsman.longitude
            )
            score += 15.0 / (1.0 + distKm / 50.0)
        }
    }
    return score
}

fun sortCraftsmen(
    craftsmen: List<Craftsman>,
    sortOption: CraftsmanSortOption,
    referenceCity: SpanishCityInfo,
    query: String = "",
    matchedBaseCrafts: Set<String> = emptySet()
): List<Craftsman> = when (sortOption) {
    CraftsmanSortOption.RECOMMENDED -> {
        if (query.isBlank()) {
            craftsmen.sortedWith(
                compareByDescending<Craftsman> { it.verified }
                    .thenByDescending { it.availability == "available" }
                    .thenByDescending { it.rating }
                    .thenByDescending { it.reviewCount }
            )
        } else {
            craftsmen.sortedWith(
                compareByDescending<Craftsman> {
                    computeCraftsmanRelevanceScore(it, query, matchedBaseCrafts, referenceCity)
                }.thenByDescending { it.verified }
                    .thenByDescending { it.rating }
            )
        }
    }
    CraftsmanSortOption.TOP_RATED -> craftsmen.sortedWith(
        compareByDescending<Craftsman> { it.rating }.thenByDescending { it.reviewCount }
    )
    CraftsmanSortOption.LOWEST_PRICE -> craftsmen.sortedWith(
        compareBy<Craftsman> { it.pricePerHour }.thenByDescending { it.rating }
    )
    CraftsmanSortOption.NEAREST -> craftsmen.sortedBy { c ->
        SpainData.calculateDistanceKm(referenceCity.latitude, referenceCity.longitude, c.latitude, c.longitude)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClientHomeScreen(
    craftsmen: List<Craftsman>,
    userCity: String = "Madrid",
    isGuest: Boolean = false,
    unreadNotificationCount: Int = 0,
    unreadMessageCount: Int = 0,
    isLoading: Boolean = false,
    hasError: Boolean = false,
    isShowingCachedData: Boolean = false,
    isUsingSeedFallback: Boolean = false,
    onRefresh: () -> Unit = {},
    onLanguageChange: (AppLanguage) -> Unit = {},
    onSignInClick: () -> Unit = {},
    onCraftsmanClick: (Craftsman) -> Unit,
    onBookServiceClick: (Craftsman) -> Unit,
    onOpenNotifications: () -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onOpenFavourites: () -> Unit = {},
    onOpenTradesDirectory: () -> Unit = {},
    onOpenCustomerHub: () -> Unit = {},
    favouriteIds: Set<String> = emptySet(),
    onToggleFavourite: (String) -> Unit = {},
    pendingTradeSearch: String? = null,
    onPendingTradeSearchConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val currentLanguage = LocalLanguage.current
    val reducedMotion = LocalReducedMotion.current
    var showGuestLangMenu by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCraft by remember { mutableStateOf<CraftType?>(null) }
    var selectedCity by remember { mutableStateOf<SpanishCityInfo?>(null) }
    var isMapView by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(pendingTradeSearch) {
        if (!pendingTradeSearch.isNullOrBlank()) {
            searchQuery = pendingTradeSearch
            selectedCraft = null
            isMapView = false
            onPendingTradeSearchConsumed()
        }
    }

    // Advanced Filters & Sort
    var showFiltersPanel by remember { mutableStateOf(false) }
    var minRating by remember { mutableDoubleStateOf(0.0) }
    var maxDistanceKm by remember { mutableStateOf<Int?>(null) }
    var availableOnly by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(CraftsmanSortOption.RECOMMENDED) }
    var problemDescription by remember { mutableStateOf("") }
    var compareIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var showCompareDialog by remember { mutableStateOf(false) }
    val problemSuggestion = remember(problemDescription) {
        OfiYaV115Features.suggestTradesForProblem(problemDescription)
    }

    val referenceCity = selectedCity
        ?: SpainData.SPANISH_CITIES.firstOrNull { it.name.equals(userCity, ignoreCase = true) }
        ?: SpainData.SPANISH_CITIES.first()

    val activeCraftsmen = remember(craftsmen) {
        craftsmen.filter { it.isProAccessAllowed() }
    }

    val filteredCraftsmen = remember(
        activeCraftsmen,
        selectedCraft,
        selectedCity,
        minRating,
        availableOnly,
        referenceCity,
        maxDistanceKm,
        searchQuery,
        sortOption,
        strings
    ) {
        val matchedBaseCrafts = if (searchQuery.isBlank()) {
            emptySet()
        } else {
            TradeCatalog.search(searchQuery, currentLanguage.code)
                .map { it.baseCraftType.id.lowercase() }
                .toSet()
        }
        val expandedSynonyms = rememberOrComputeSynonyms(searchQuery)
        val filtered = activeCraftsmen.filter { c ->
            val matchesCraft = selectedCraft == null || c.craft.equals(selectedCraft?.id, ignoreCase = true)
            val matchesCity = selectedCity == null || c.city.equals(selectedCity?.name, ignoreCase = true)
            val matchesRating = c.rating >= minRating
            val matchesAvailability = !availableOnly || c.availability == "available"
            val distanceKm = SpainData.calculateDistanceKm(
                referenceCity.latitude,
                referenceCity.longitude,
                c.latitude,
                c.longitude
            )
            val matchesDistance = maxDistanceKm == null || distanceKm <= (maxDistanceKm ?: Int.MAX_VALUE)

            val localizedCraftName = getCraftLocalizedName(CraftType.fromId(c.craft), strings)
            val matchesQuery = searchQuery.isBlank() ||
                c.name.contains(searchQuery, ignoreCase = true) ||
                c.craft.contains(searchQuery, ignoreCase = true) ||
                localizedCraftName.contains(searchQuery, ignoreCase = true) ||
                matchedBaseCrafts.contains(c.craft.lowercase()) ||
                expandedSynonyms.contains(c.craft.lowercase()) ||
                expandedSynonyms.any { term -> c.bio.contains(term, ignoreCase = true) } ||
                c.city.contains(searchQuery, ignoreCase = true) ||
                c.province.contains(searchQuery, ignoreCase = true) ||
                c.postalCode.contains(searchQuery)

            matchesCraft && matchesCity && matchesRating && matchesAvailability && matchesDistance && matchesQuery
        }
        sortCraftsmen(filtered, sortOption, referenceCity, searchQuery, matchedBaseCrafts)
    }

    val hasActiveExtraFilters = minRating > 0.0 || maxDistanceKm != null || availableOnly

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // App Header Bar with Harfi Charcoal/Amber Style
        Surface(
            color = Charcoal900,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        OfiYaBrandLogo(
                            size = 40.dp,
                            borderWidth = 1.5.dp,
                            modifier = Modifier.testTag("home_header_logo")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.appName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = strings.slogan,
                                fontSize = 10.sp,
                                color = AmberContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isGuest) {
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Charcoal800,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { showGuestLangMenu = true }
                                        .testTag("home_guest_language_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Language,
                                            contentDescription = strings.headerLanguageChipDesc,
                                            tint = AmberLight,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = currentLanguage.code.uppercase(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showGuestLangMenu,
                                    onDismissRequest = { showGuestLangMenu = false }
                                ) {
                                    AppLanguage.entries.forEach { lang ->
                                        DropdownMenuItem(
                                            text = { Text("${lang.flag} ${lang.displayName}") },
                                            onClick = {
                                                onLanguageChange(lang)
                                                showGuestLangMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }

                        IconButton(
                            onClick = onOpenMessages,
                            modifier = Modifier.testTag("home_messages_button")
                        ) {
                            Box {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = strings.conversationsTitle,
                                    tint = Cream200,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (unreadMessageCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(AmberPrimary, CircleShape)
                                            .align(Alignment.TopEnd)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onOpenFavourites,
                            modifier = Modifier.testTag("home_favourites_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = strings.favouritesTitle,
                                tint = if (favouriteIds.isNotEmpty()) Color(0xFFEF4444) else Cream200,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("home_notifications_button")
                        ) {
                            Box {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = strings.notificationsTitle,
                                    tint = AmberLight,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (unreadNotificationCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(Color(0xFFEF4444), CircleShape)
                                            .align(Alignment.TopEnd)
                                    )
                                }
                            }
                        }

                        // Map / List Toggle Button (>= 48dp touch height)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isMapView) AmberPrimary else Charcoal800,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { isMapView = !isMapView }
                                .testTag("home_map_toggle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isMapView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.Map,
                                    contentDescription = if (isMapView) strings.listLabel else strings.mapLabel,
                                    tint = if (isMapView) Charcoal950 else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isMapView) strings.listLabel else strings.mapLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isMapView) Charcoal950 else Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Search Bar & Filter Trigger
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_search_input"),
                        placeholder = {
                            Text(
                                text = strings.searchPlaceholder,
                                fontSize = 12.sp,
                                color = Color(0xFFA8A29E),
                                maxLines = 1
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = strings.searchPlaceholder,
                                tint = AmberPrimary
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = strings.resetFilter,
                                        tint = Color.White
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Charcoal800,
                            unfocusedContainerColor = Charcoal800,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedIndicatorColor = AmberPrimary,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (showFiltersPanel || hasActiveExtraFilters) AmberPrimary else Charcoal800,
                        modifier = Modifier
                            .size(52.dp)
                            .clickable { showFiltersPanel = !showFiltersPanel }
                            .testTag("home_filters_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = strings.filtersBtn,
                                tint = if (showFiltersPanel || hasActiveExtraFilters) Charcoal950 else AmberLight,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // Collapsible Filters Panel (Rating, Distance km, Availability)
        AnimatedVisibility(
            visible = showFiltersPanel,
            enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(tween(240)) + fadeIn(tween(200)),
            exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(tween(200)) + fadeOut(tween(180))
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.filtersBtn,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (hasActiveExtraFilters) {
                            Text(
                                text = strings.resetFilter,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberDark,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        minRating = 0.0
                                        maxDistanceKm = null
                                        availableOnly = false
                                    }
                            )
                        }
                    }

                    // Min Rating Filter
                    Text(text = strings.minRatingFilter, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(0.0 to strings.anyOption, 4.5 to "4.5+ ★", 4.8 to "4.8+ ★").forEach { (valRating, label) ->
                            FilterChip(
                                selected = minRating == valRating,
                                onClick = { minRating = valRating },
                                label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    // Max Distance Filter (km)
                    Text(
                        text = "${strings.maxDistanceFilter} (${referenceCity.name})",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(null to strings.anyOption, 5 to "5 km", 10 to "10 km", 25 to "25 km", 50 to "50 km").forEach { (dist, label) ->
                            FilterChip(
                                selected = maxDistanceKm == dist,
                                onClick = { maxDistanceKm = dist },
                                label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    // Availability Today Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.availableTodayOnly,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = availableOnly,
                            onCheckedChange = { availableOnly = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AmberPrimary)
                        )
                    }
                }
            }
        }

        if (isMapView) {
            SpainInteractiveMap(
                craftsmen = filteredCraftsmen,
                selectedCity = selectedCity,
                onCitySelected = { city ->
                    selectedCity = if (selectedCity?.name == city.name) null else city
                },
                onCraftsmanClick = onCraftsmanClick,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            PullToRefreshBox(
                isRefreshing = isLoading && activeCraftsmen.isNotEmpty(),
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                // Craft Categories with Animated Icons
                item {
                    Column(modifier = Modifier.padding(top = 16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.popularCategories,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (selectedCraft != null) {
                                Text(
                                    text = strings.resetFilter,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AmberDark,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { selectedCraft = null }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(CraftType.entries.toTypedArray()) { craft ->
                                val isSelected = selectedCraft == craft
                                val labelColor by animateColorAsState(
                                    targetValue = if (isSelected) AmberPrimary else MaterialTheme.colorScheme.onBackground,
                                    animationSpec = tween(200),
                                    label = "craft_label_color"
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .widthIn(min = 72.dp, max = 92.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            selectedCraft = if (selectedCraft == craft) null else craft
                                        }
                                        .padding(4.dp)
                                        .testTag("craft_chip_${craft.id}")
                                ) {
                                    AnimatedCraftIcon(
                                        craftType = craft,
                                        size = 56.dp,
                                        isSelected = isSelected
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = getCraftLocalizedName(craft, strings),
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = labelColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // V1.4.0 Quick Entry Row: 300 Trades Directory + Customer Tools Hub
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenTradesDirectory,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_open_trades_directory_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = AmberDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.viewAllTradesBtn,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenCustomerHub,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_open_customer_hub_button")
                        ) {
                            Text(
                                text = strings.customerToolsTitle,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Spanish City Filter Chips
                item {
                    Column(modifier = Modifier.padding(top = 16.dp)) {
                        Text(
                            text = strings.filterByCity,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedCity == null,
                                    onClick = { selectedCity = null },
                                    label = { Text(strings.allCities, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberPrimary,
                                        selectedLabelColor = Charcoal950
                                    )
                                )
                            }
                            items(SpainData.SPANISH_CITIES) { city ->
                                FilterChip(
                                    selected = selectedCity?.name == city.name,
                                    onClick = {
                                        selectedCity = if (selectedCity?.name == city.name) null else city
                                    },
                                    label = { Text(city.name, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberPrimary,
                                        selectedLabelColor = Charcoal950,
                                        selectedLeadingIconColor = Charcoal950
                                    )
                                )
                            }
                        }
                    }
                }

                if (isUsingSeedFallback || isShowingCachedData) {
                    item(key = "offline_cached_banner", contentType = "banner") {
                        Surface(
                            color = AmberContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag(if (isUsingSeedFallback) "offline_seed_banner" else "offline_cached_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isUsingSeedFallback) strings.offlineSeedDemoBanner else strings.offlineCachedBanner,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AmberDark,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(
                                        text = strings.retryBtn,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Local Problem-to-Trade Assistant (offline ES/CA, NO Gemini / API key)
                item(key = "local_problem_assistant") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("home_problem_assistant_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = strings.problemAssistantTitle,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedTextField(
                                value = problemDescription,
                                onValueChange = { problemDescription = it.take(180) },
                                placeholder = { Text(strings.problemAssistantHint, fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_problem_assistant_input")
                            )
                            val warningText = when (problemSuggestion.safetyWarning) {
                                OfiYaV115Features.SafetyWarning.GAS -> strings.safetyWarningGas
                                OfiYaV115Features.SafetyWarning.ELECTRIC -> strings.safetyWarningElectric
                                OfiYaV115Features.SafetyWarning.STRUCTURAL -> strings.safetyWarningStructural
                                OfiYaV115Features.SafetyWarning.NONE -> null
                            }
                            if (warningText != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = StatusError.copy(alpha = 0.12f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, StatusError.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("home_problem_safety_warning")
                                ) {
                                    Text(
                                        text = warningText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusError,
                                        lineHeight = 15.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            if (problemSuggestion.tradeIds.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    problemSuggestion.tradeIds.forEach { tid ->
                                        val craft = CraftType.fromId(tid)
                                        FilterChip(
                                            selected = selectedCraft == craft,
                                            onClick = {
                                                selectedCraft = craft
                                                searchQuery = ""
                                            },
                                            label = {
                                                Text(
                                                    text = getCraftLocalizedName(craft, strings),
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = AmberPrimary,
                                                selectedLabelColor = Charcoal950
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Craftsmen Section Header
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.nearbyCraftsmen,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${filteredCraftsmen.size} ${strings.availableCountSuffix}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                            IconButton(onClick = onRefresh) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = strings.refreshLabel,
                                    tint = AmberDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Sort Chips Row
                item {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            Text(
                                text = strings.sortByLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        val sortItems = listOf(
                            CraftsmanSortOption.RECOMMENDED to strings.sortRecommended,
                            CraftsmanSortOption.TOP_RATED to strings.sortTopRated,
                            CraftsmanSortOption.LOWEST_PRICE to strings.sortLowestPrice,
                            CraftsmanSortOption.NEAREST to strings.sortNearest
                        )
                        items(sortItems, key = { it.first.id }) { (option, label) ->
                            FilterChip(
                                selected = sortOption == option,
                                onClick = { sortOption = option },
                                label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Charcoal900,
                                    selectedLabelColor = AmberLight
                                ),
                                modifier = Modifier.testTag("sort_chip_${option.id}")
                            )
                        }
                    }
                    Text(
                        text = strings.rankingExplanationLabel,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag("home_ranking_explanation")
                    )
                    if (compareIds.size >= 2) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = { showCompareDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("home_open_compare_btn")
                            ) {
                                Text(
                                    text = "${strings.compareProsBtn} (${compareIds.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberPrimary
                                )
                            }
                        }
                    }
                }

                if (isLoading && activeCraftsmen.isEmpty()) {
                    item {
                        CraftsmanCardSkeletonList(count = 3)
                    }
                } else if (hasError && activeCraftsmen.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = strings.errorGenericLoad,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = onRefresh,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AmberPrimary,
                                        contentColor = Charcoal950
                                    )
                                ) {
                                    Text(strings.retryBtn, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else if (activeCraftsmen.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
                            OfiYaEmptyStateCard(
                                kind = EmptyIllustrationKind.OFFLINE,
                                message = strings.emptyCraftsmenCatalog,
                                actionLabel = strings.refreshLabel,
                                onActionClick = onRefresh
                            )
                        }
                    }
                } else {
                    // Craftsmen Cards List
                    items(filteredCraftsmen, key = { it.id }, contentType = { "craftsman" }) { craftsman ->
                        val distanceKm = SpainData.calculateDistanceKm(
                            referenceCity.latitude,
                            referenceCity.longitude,
                            craftsman.latitude,
                            craftsman.longitude
                        ).roundToInt()

                        val isCompared = craftsman.id in compareIds
                        val itemModifier = if (reducedMotion) {
                            Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        } else {
                            Modifier
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    fadeOutSpec = tween(160),
                                    placementSpec = tween(220)
                                )
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        }
                        Column(modifier = itemModifier) {
                            CraftsmanItemCard(
                                craftsman = craftsman,
                                distanceKm = distanceKm,
                                isFavourite = favouriteIds.contains(craftsman.id),
                                onToggleFavourite = { onToggleFavourite(craftsman.id) },
                                onClick = { onCraftsmanClick(craftsman) },
                                onBookClick = { onBookServiceClick(craftsman) }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                FilterChip(
                                    selected = isCompared,
                                    onClick = {
                                        compareIds = OfiYaV115Features.toggleCompareSelection(compareIds, craftsman.id)
                                    },
                                    label = {
                                        Text(
                                            text = if (isCompared) "✓ ${strings.compareProsBtn}" else strings.compareProsBtn,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Charcoal900,
                                        selectedLabelColor = AmberLight
                                    ),
                                    modifier = Modifier.testTag("compare_chip_${craftsman.id}")
                                )
                            }
                        }
                    }

                    if (filteredCraftsmen.isEmpty()) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                                OfiYaEmptyStateCard(
                                    kind = EmptyIllustrationKind.SEARCH,
                                    message = strings.emptySearchResults,
                                    actionLabel = strings.seeAllCraftsmenBtn,
                                    onActionClick = {
                                        searchQuery = ""
                                        selectedCraft = null
                                        selectedCity = null
                                        minRating = 0.0
                                        maxDistanceKm = null
                                        availableOnly = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showCompareDialog) {
        val selectedPros = activeCraftsmen.filter { it.id in compareIds }
        AlertDialog(
            onDismissRequest = { showCompareDialog = false },
            title = { Text(strings.compareProsBtn, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.rankingExplanationLabel,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    selectedPros.forEach { pro ->
                        val distKm = SpainData.calculateDistanceKm(
                            referenceCity.latitude,
                            referenceCity.longitude,
                            pro.latitude,
                            pro.longitude
                        ).roundToInt()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${pro.name}${if (pro.verified) " · ✓" else ""}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${pro.rating} ★ (${pro.reviewCount}) · ${pro.pricePerHour.toInt()} €/h · $distKm km",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCompareDialog = false }) {
                    Text(strings.close, color = AmberPrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun CraftsmanItemCard(
    craftsman: Craftsman,
    distanceKm: Int = 0,
    isFavourite: Boolean = false,
    onToggleFavourite: () -> Unit = {},
    onClick: () -> Unit,
    onBookClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .testTag("craftsman_card_${craftsman.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedCraftIcon(
                    craftType = CraftType.fromId(craftsman.craft),
                    size = 52.dp,
                    isSelected = true
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = craftsman.name,
                            fontSize = 15.sp,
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
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Text(
                        text = "${getCraftLocalizedName(CraftType.fromId(craftsman.craft), strings)} • ${craftsman.city} (${craftsman.postalCode})",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${craftsman.rating}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "(${craftsman.reviewCount} ${strings.ratingReviews}) • $distanceKm ${strings.kmAway}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (craftsman.availability == "available") {
                        Spacer(modifier = Modifier.height(4.dp))
                        OfiYaStatusDotPill(
                            label = strings.statusAvailable,
                            dotColor = StatusSuccess,
                            containerColor = StatusSuccessBg.copy(alpha = 0.72f),
                            contentColor = StatusSuccess
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Price Pill & Favourite (48dp IconButton touch target)
                Column(horizontalAlignment = Alignment.End) {
                    IconButton(onClick = onToggleFavourite) {
                        Icon(
                            imageVector = if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = strings.favouritesTitle,
                            tint = if (isFavourite) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AmberSoftBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.35f))
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${craftsman.pricePerHour.toInt()} €",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = AmberDark,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = strings.perHour,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = craftsman.bio,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 17.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onClick,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = strings.viewProfile,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onBookClick,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberPrimary,
                        contentColor = Charcoal950
                    )
                ) {
                    Text(
                        text = strings.requestQuote,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

fun getCraftLocalizedName(craft: CraftType, strings: com.example.localization.TranslationStrings): String {
    return when (craft) {
        CraftType.PLUMBER -> strings.craftPlumber
        CraftType.ELECTRICIAN -> strings.craftElectrician
        CraftType.CARPENTER -> strings.craftCarpenter
        CraftType.PAINTER -> strings.craftPainter
        CraftType.MASON -> strings.craftMason
        CraftType.TILER -> strings.craftTiler
        CraftType.LOCKSMITH -> strings.craftLocksmith
        CraftType.HVAC -> strings.craftHvac
        CraftType.GARDENER -> strings.craftGardener
        CraftType.CLEANER -> strings.craftCleaner
        CraftType.APPLIANCES -> strings.craftAppliances
        CraftType.MOVING -> strings.craftMoving
    }
}

private fun rememberOrComputeSynonyms(query: String): Set<String> =
    if (query.isBlank()) emptySet() else OfiYaV115Features.expandSearchSynonyms(query)
