package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CitySummary
import com.example.domain.model.DefaultLocations
import com.example.domain.model.HumanSummaryGenerator
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.WeatherCodeMapper
import com.example.domain.model.WeatherLocation
import com.example.ui.SearchUiState
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.WeatherGlyph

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
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "Cidades",
            style = MaterialTheme.typography.displayMedium,
            color = palette.textPrimary,
            modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)
        )

        // Manual search input (works without GPS permission)
        OutlinedTextField(
            value = searchState.query,
            onValueChange = onSearchQueryChange,
            placeholder = {
                Text(
                    text = "Buscar cidade ou bairro…",
                    color = palette.textMuted
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search_city),
                    tint = palette.textSecondary
                )
            },
            trailingIcon = {
                if (searchState.isSearching) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else if (searchState.query.isNotEmpty()) {
                    IconButton(
                        onClick = onClearSearch,
                        modifier = Modifier.testTag("clear_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = palette.textSecondary
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0x360C1726),
                unfocusedContainerColor = Color(0x280C1726),
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                cursorColor = palette.accent
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("city_search_input")
        )

        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search results
            if (searchState.query.trim().length >= 2) {
                if (searchState.errorMessage != null) {
                    item(key = "search_msg") {
                        LiquidGlassCard(palette = palette, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = searchState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
                itemsIndexed(
                    searchState.results,
                    key = { index, city -> "search_${city.id}_$index" }
                ) { _, city ->
                    LiquidGlassCard(
                        palette = palette,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        onClick = {
                            focusManager.clearFocus()
                            onSelectLocation(city)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_result_${city.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = city.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = city.shortSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Adicionar cidade",
                                tint = palette.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // On-demand coarse GPS location card with transparent privacy rationale
            item(key = "gps_card") {
                LiquidGlassCard(palette = palette, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MyLocation,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Usar minha localização",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Detecta seu bairro ou cidade na hora, sem monitorar depois.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onUseDeviceLocation,
                            enabled = !isLocating,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = Color(0xFF0A1420)
                            ),
                            modifier = Modifier.testTag("use_gps_location_button")
                        ) {
                            if (isLocating) {
                                CircularProgressIndicator(
                                    color = Color(0xFF0A1420),
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text("Atualizar", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // Saved cities
            item(key = "saved_header") {
                Text(
                    text = "Cidades salvas",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textSecondary,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                )
            }

            itemsIndexed(
                savedCities,
                key = { index, summary -> "saved_${summary.location.id}_$index" }
            ) { _, summary ->
                val isSelected = summary.location.id == activeLocationId
                LiquidGlassCard(
                    palette = palette,
                    emphasis = if (isSelected) 1.25f else 0.95f,
                    contentPadding = PaddingValues(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
                    onClick = { onSelectLocation(summary.location) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saved_city_${summary.location.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (summary.location.isFromGps) Icons.Rounded.MyLocation
                                    else Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = if (isSelected) palette.accent else palette.textMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = summary.location.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.accent.copy(alpha = 0.22f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "ATIVA",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accent
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            val subtitleParts = buildList {
                                if (summary.location.region.isNotBlank()) add(summary.location.region)
                                summary.weatherCode?.let { add(WeatherCodeMapper.toLabel(it, summary.isDay)) }
                            }
                            Text(
                                text = subtitleParts.joinToString(" · ").ifBlank { summary.location.country },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            AnimatedVisibility(visible = (summary.rainProbabilityNext6h ?: 0) >= 30) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WaterDrop,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "${summary.rainProbabilityNext6h}% chuva nas próximas 6h",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (summary.weatherCode != null) {
                                WeatherGlyph(
                                    weatherCode = summary.weatherCode,
                                    isDay = summary.isDay,
                                    tint = palette.textPrimary,
                                    size = 24.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = summary.temperatureC?.let {
                                    HumanSummaryGenerator.formatTemperature(it, tempUnit)
                                } ?: "--",
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.textPrimary
                            )
                            if (savedCities.size > 1) {
                                IconButton(
                                    onClick = { onRemoveLocation(summary.location.id) },
                                    modifier = Modifier.testTag("delete_city_${summary.location.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_city),
                                        tint = palette.textMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                        }
                    }
                }
            }

            // Quick suggestions for effortless exploration
            item(key = "suggestions_header") {
                Text(
                    text = "Sugestões",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textSecondary,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                )
            }

            item(key = "suggestions_row") {
                val savedIds = savedCities.map { it.location.id }.toSet()
                val suggestions = DefaultLocations.SuggestedCities.filter { it.id !in savedIds }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(
                        suggestions,
                        key = { index, city -> "suggest_${city.id}_$index" }
                    ) { _, city ->
                        LiquidGlassCard(
                            palette = palette,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            onClick = { onSelectLocation(city) },
                            modifier = Modifier.testTag("suggest_city_${city.id}")
                        ) {
                            Text(
                                text = "${city.name}, ${city.region}",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
