package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.CitySummary
import com.example.domain.model.DefaultLocations
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WeatherCategory
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherLocation
import com.example.ui.SearchUiState
import com.example.ui.components.AtmospherePalettes
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.WeatherGlyph
import com.example.ui.theme.EditorialFont
import com.example.ui.theme.InterFont

@Composable
fun CitiesScreen(
    searchState: SearchUiState,
    savedCities: List<CitySummary>,
    activeLocationId: String?,
    tempUnit: TemperatureUnit,
    isLocating: Boolean,
    palette: AtmosphericPalette,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectLocation: (WeatherLocation) -> Unit,
    onRemoveLocation: (String) -> Unit,
    onUseDeviceLocation: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    cachedSnapshots: Map<String, com.example.domain.model.WeatherSnapshot> = emptyMap()
) {
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val trimmedQuery = searchState.query.trim()
    val isSearchActive = trimmedQuery.length >= 2
    val savedIds = remember(savedCities) { savedCities.map { it.location.id }.toSet() }

    LaunchedEffect(isSearchActive, trimmedQuery, searchState.results.size, searchState.errorMessage) {
        if (isSearchActive) {
            listState.scrollToItem(0)
        }
    }

    val backdropBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color(0xF00D141D),
                Color(0xF4121B26),
                Color(0xF60E151E)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp)
        ) {
            // Top signature editorial "Lugares" header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("cities_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = Color(0xFFFAF7F2),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = "Lugares",
                        style = TextStyle(
                            fontFamily = EditorialFont,
                            fontWeight = FontWeight.Normal,
                            fontSize = 34.sp,
                            letterSpacing = (-0.4).sp,
                            color = Color(0xFFFAF7F2)
                        ),
                        maxLines = 1
                    )
                }

                if (onOpenSettings != null) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("cities_settings_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFAF7F2).copy(alpha = 0.14f))
                                .border(0.6.dp, Color(0xFFFAF7F2).copy(alpha = 0.22f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.cd_settings),
                                tint = Color(0xFFFAF7F2),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Sleek iOS-style translucent search bar
            AppleSearchBar(
                query = searchState.query,
                isSearching = searchState.isSearching,
                onQueryChange = onSearchQueryChange,
                onClear = onClearSearch,
                onSearchDone = { focusManager.clearFocus() }
            )

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .imePadding(),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isSearchActive) {
                    item(key = "search_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "RESULTADOS",
                                style = TextStyle(
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.8.sp,
                                    color = Color(0xFFFAF7F2).copy(alpha = 0.58f)
                                )
                            )
                            if (searchState.isSearching) {
                                CircularProgressIndicator(
                                    color = Color(0xFFFAF7F2).copy(alpha = 0.72f),
                                    strokeWidth = 1.6.dp,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }

                    if (searchState.isSearching && searchState.results.isEmpty()) {
                        item(key = "search_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFFAF7F2).copy(alpha = 0.08f))
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    text = "Buscando \"$trimmedQuery\"…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFFAF7F2).copy(alpha = 0.78f)
                                )
                            }
                        }
                    } else if (searchState.errorMessage != null && searchState.results.isEmpty()) {
                        item(key = "search_msg") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFFAF7F2).copy(alpha = 0.08f))
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    text = searchState.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFFAF7F2).copy(alpha = 0.78f)
                                )
                            }
                        }
                    }

                    itemsIndexed(
                        searchState.results,
                        key = { index, city -> "search_${city.id}_$index" }
                    ) { _, city ->
                        val isSaved = city.id in savedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFFAF7F2).copy(alpha = 0.10f))
                                .border(0.6.dp, Color(0xFFFAF7F2).copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(color = Color(0xFFFAF7F2).copy(alpha = 0.18f))
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    focusManager.clearFocus()
                                    onSelectLocation(city)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("search_result_${city.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = city.name,
                                    style = TextStyle(
                                        fontFamily = EditorialFont,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 18.sp,
                                        color = Color(0xFFFAF7F2)
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = city.shortSubtitle,
                                    style = TextStyle(
                                        fontFamily = InterFont,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 13.sp,
                                        color = Color(0xFFFAF7F2).copy(alpha = 0.72f)
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSaved) palette.accent.copy(alpha = 0.24f)
                                        else Color(0xFFFAF7F2).copy(alpha = 0.14f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = if (isSaved) "Cidade já salva" else "Adicionar cidade",
                                    tint = if (isSaved) palette.accent else Color(0xFFFAF7F2),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                } else {
                    // Stacked living-sky city cards
                    itemsIndexed(
                        savedCities,
                        key = { index, summary -> "saved_${summary.location.id}_$index" }
                    ) { _, summary ->
                        LivingSkyCityCard(
                            summary = summary,
                            isSelected = summary.location.id == activeLocationId,
                            canDelete = savedCities.size > 1,
                            tempUnit = tempUnit,
                            onSelect = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectLocation(summary.location)
                            },
                            onDelete = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRemoveLocation(summary.location.id)
                            }
                        )
                    }

                    if (cachedSnapshots.size >= 2) {
                        item(key = "regional_comparison") {
                            val activeSnap = activeLocationId?.let { cachedSnapshots[it] }
                                ?: cachedSnapshots.values.first()
                            val items = remember(activeSnap, cachedSnapshots) {
                                com.example.domain.forecast.RegionalWeatherComparator.compare(
                                    active = activeSnap,
                                    allCached = cachedSnapshots.values
                                )
                            }
                            com.example.ui.components.RegionalComparisonCard(
                                items = items,
                                tempUnit = tempUnit,
                                palette = palette
                            )
                        }
                    }

                // On-demand GPS refresh row (subtle rounded card at bottom of stack)
                item(key = "gps_card") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFFAF7F2).copy(alpha = 0.08f))
                            .border(0.6.dp, Color(0xFFFAF7F2).copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                            .clickable(
                                enabled = !isLocating,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = Color(0xFFFAF7F2).copy(alpha = 0.18f))
                            ) { onUseDeviceLocation() }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("use_gps_location_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.accent.copy(alpha = 0.24f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLocating) {
                                CircularProgressIndicator(
                                    color = Color(0xFFFAF7F2),
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.MyLocation,
                                    contentDescription = null,
                                    tint = Color(0xFFFAF7F2),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Atualizar minha localização",
                                style = TextStyle(
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = Color(0xFFFAF7F2)
                                )
                            )
                            Text(
                                text = "Detecta seu bairro ou cidade na hora, sem monitorar depois.",
                                style = TextStyle(
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 12.sp,
                                    color = Color(0xFFFAF7F2).copy(alpha = 0.66f)
                                )
                            )
                        }
                    }
                }

                // Quick suggestions
                val suggestions = DefaultLocations.SuggestedCities.filter { it.id !in savedIds }
                if (suggestions.isNotEmpty()) {
                    item(key = "suggestions_header") {
                        Text(
                            text = "EXPLORAR",
                            style = TextStyle(
                                fontFamily = InterFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                letterSpacing = 0.8.sp,
                                color = Color(0xFFFAF7F2).copy(alpha = 0.56f)
                            ),
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                        )
                    }

                    item(key = "suggestions_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(
                                suggestions,
                                key = { index, city -> "suggest_${city.id}_$index" }
                            ) { _, city ->
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFAF7F2).copy(alpha = 0.10f))
                                        .border(0.6.dp, Color(0xFFFAF7F2).copy(alpha = 0.18f), CircleShape)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(color = Color(0xFFFAF7F2).copy(alpha = 0.18f))
                                        ) { onSelectLocation(city) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                        .testTag("suggest_city_${city.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${city.name}, ${city.region}",
                                        style = TextStyle(
                                            fontFamily = InterFont,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = Color(0xFFFAF7F2)
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                }

                item(key = "nav_spacer") {
                    Spacer(modifier = Modifier.navigationBarsPadding())
                }
            }
        }
    }
}

@Composable
private fun AppleSearchBar(
    query: String,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearchDone: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFFAF7F2).copy(alpha = 0.11f))
            .border(0.6.dp, Color(0xFFFAF7F2).copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = stringResource(R.string.cd_search_city),
            tint = Color(0xFFFAF7F2).copy(alpha = 0.58f),
            modifier = Modifier.size(19.dp)
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Buscar cidade ou bairro…",
                    style = TextStyle(
                        fontFamily = InterFont,
                        fontWeight = FontWeight.Normal,
                        fontSize = 16.sp,
                        color = Color(0xFFFAF7F2).copy(alpha = 0.54f)
                    ),
                    maxLines = 1
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 16.sp,
                    color = Color(0xFFFAF7F2)
                ),
                cursorBrush = SolidColor(Color(0xFFFAF7F2)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchDone() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("city_search_input")
            )
        }
        if (isSearching) {
            CircularProgressIndicator(
                color = Color(0xFFFAF7F2),
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp)
            )
        } else if (query.isNotEmpty()) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.testTag("clear_search_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFAF7F2).copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_clear_search),
                        tint = Color(0xFFFAF7F2),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LivingSkyCityCard(
    summary: CitySummary,
    isSelected: Boolean,
    canDelete: Boolean,
    tempUnit: TemperatureUnit,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val category = summary.weatherCode?.let { WeatherCodeMapper.toCategory(it) } ?: WeatherCategory.CLEAR
    val cardPalette = remember(category, summary.isDay, summary.temperatureC) {
        AtmospherePalettes.resolve(
            category = category,
            isDay = summary.isDay,
            temperatureC = summary.temperatureC ?: 22.0
        )
    }
    val shape = RoundedCornerShape(22.dp)
    val textShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.22f),
            offset = Offset(0f, 1.5f),
            blurRadius = 6f
        )
    }

    val cardBgBrush = remember(cardPalette) {
        Brush.linearGradient(
            colors = listOf(cardPalette.skyTop, cardPalette.skyMiddle, cardPalette.skyBottom)
        )
    }
    val cardScrimBrush = remember {
        Brush.horizontalGradient(
            listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 110.dp)
            .clip(shape)
            .background(cardBgBrush)
            .border(
                width = if (isSelected) 1.dp else 0.6.dp,
                color = if (isSelected) Color(0xFFFAF7F2).copy(alpha = 0.52f) else Color(0xFFFAF7F2).copy(alpha = 0.18f),
                shape = shape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color(0xFFFAF7F2).copy(alpha = 0.18f)),
                onClick = onSelect
            )
            .testTag("saved_city_${summary.location.id}")
    ) {
        // Cached ambient sky glow matching the city's weather
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val isSunny = category == WeatherCategory.CLEAR || category == WeatherCategory.PARTLY_CLOUDY
                    val sunBrush = if (isSunny && summary.isDay) {
                        Brush.radialGradient(
                            colors = listOf(Color(0x55F3D8A8), Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.15f),
                            radius = size.height * 1.1f
                        )
                    } else null
                    val streakColor = Color(0xFFFAF7F2).copy(alpha = 0.14f)
                    onDrawBehind {
                        if (sunBrush != null) {
                            drawCircle(
                                brush = sunBrush,
                                center = Offset(size.width * 0.88f, size.height * 0.15f),
                                radius = size.height * 1.1f
                            )
                        } else if (!summary.isDay) {
                            drawCircle(Color(0xFFFAF7F2).copy(alpha = 0.42f), 2.2f, Offset(size.width * 0.62f, size.height * 0.22f))
                            drawCircle(Color(0xFFFAF7F2).copy(alpha = 0.30f), 1.6f, Offset(size.width * 0.72f, size.height * 0.42f))
                            drawCircle(Color(0xFFFAF7F2).copy(alpha = 0.38f), 2f, Offset(size.width * 0.54f, size.height * 0.64f))
                            drawCircle(Color(0xFFFAF7F2).copy(alpha = 0.26f), 1.5f, Offset(size.width * 0.84f, size.height * 0.75f))
                        } else if (category == WeatherCategory.RAIN || category == WeatherCategory.HEAVY_RAIN || category == WeatherCategory.THUNDERSTORM || category == WeatherCategory.DRIZZLE) {
                            for (i in 0..9) {
                                val x = size.width * (0.48f + i * 0.055f)
                                val y = size.height * ((i * 23) % 70) / 100f
                                drawLine(streakColor, Offset(x, y), Offset(x - 10f, y + 36f), strokeWidth = 1.6f)
                            }
                        } else {
                            drawCircle(
                                color = Color(0xFFFAF7F2).copy(alpha = 0.10f),
                                radius = size.height * 0.85f,
                                center = Offset(size.width * 0.75f, size.height * 0.95f)
                            )
                            drawCircle(
                                color = Color(0xFFFAF7F2).copy(alpha = 0.08f),
                                radius = size.height * 0.65f,
                                center = Offset(size.width * 0.90f, size.height * 0.55f)
                            )
                        }
                    }
                }
        )

        // Scrim for guaranteed legibility on bright skies
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(cardScrimBrush)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 110.dp)
                .padding(start = 18.dp, end = if (canDelete) 6.dp else 18.dp, top = 14.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: City title + region/GPS + bottom weather condition
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 82.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = summary.location.name,
                            style = TextStyle(
                                fontFamily = EditorialFont,
                                fontWeight = FontWeight.Normal,
                                fontSize = 22.sp,
                                letterSpacing = (-0.2).sp,
                                color = Color(0xFFFAF7F2),
                                shadow = textShadow
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (summary.location.isFromGps) {
                            Icon(
                                imageVector = Icons.Rounded.NearMe,
                                contentDescription = null,
                                tint = Color(0xFFFAF7F2),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    val baseSubtitle = when {
                        summary.location.isFromGps -> "Minha localização"
                        summary.location.region.isNotBlank() -> summary.location.region
                        else -> summary.location.country
                    }
                    val localTime = remember(summary.location.timezone) {
                        HumanSummaryGenerator.formatLocalTimeForZone(summary.location.timezone)
                    }
                    val subtitle = if (localTime != null) "$baseSubtitle · $localTime" else baseSubtitle
                    Text(
                        text = subtitle,
                        style = TextStyle(
                            fontFamily = InterFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum",
                            color = Color(0xFFFAF7F2).copy(alpha = 0.84f),
                            shadow = textShadow
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = summary.weatherCode?.let {
                            WeatherCodeMapper.toLabel(it, summary.isDay)
                        } ?: "Atualizando…",
                        style = TextStyle(
                            fontFamily = InterFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = Color(0xFFFAF7F2).copy(alpha = 0.90f),
                            shadow = textShadow
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AnimatedVisibility(visible = (summary.rainProbabilityNext6h ?: 0) >= 30) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WaterDrop,
                                contentDescription = null,
                                tint = cardPalette.accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${summary.rainProbabilityNext6h}%",
                                style = TextStyle(
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    fontFeatureSettings = "tnum",
                                    color = cardPalette.accent
                                )
                            )
                        }
                    }
                }
            }

            // Right: Big thin temp + icon / delete control
            Column(
                modifier = Modifier.heightIn(min = 82.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = summary.temperatureC?.let {
                        HumanSummaryGenerator.formatTemperature(it, tempUnit)
                    } ?: "--",
                    style = TextStyle(
                        fontFamily = InterFont,
                        fontWeight = FontWeight.Light,
                        fontSize = 46.sp,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-2).sp,
                        color = Color(0xFFFAF7F2),
                        shadow = textShadow
                    ),
                    modifier = Modifier.padding(end = if (canDelete) 10.dp else 0.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (summary.tempMaxC != null && summary.tempMinC != null) {
                        Text(
                            text = "↑${HumanSummaryGenerator.formatTemperature(summary.tempMaxC, tempUnit)} ↓${HumanSummaryGenerator.formatTemperature(summary.tempMinC, tempUnit)}",
                            style = TextStyle(
                                fontFamily = InterFont,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum",
                                color = Color(0xFFFAF7F2).copy(alpha = 0.86f),
                                shadow = textShadow
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (summary.weatherCode != null) {
                        WeatherGlyph(
                            weatherCode = summary.weatherCode,
                            isDay = summary.isDay,
                            tint = Color(0xFFFAF7F2),
                            size = 20.dp
                        )
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_city_${summary.location.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_city),
                                tint = Color(0xFFFAF7F2).copy(alpha = 0.72f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
