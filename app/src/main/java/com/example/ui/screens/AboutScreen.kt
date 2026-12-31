package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.AtmosLogoMark
import com.example.ui.components.AtmosphericPalette
import com.example.ui.components.LiquidGlassCard

@Composable
fun AboutScreen(
    palette: AtmosphericPalette,
    reducedMotion: Boolean,
    isCheckingUpdate: Boolean = false,
    availableUpdateVersion: String? = null,
    onCheckForUpdate: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onBack: () -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var expandedSection by remember { mutableStateOf<String?>("privacy") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp)
            .padding(horizontal = 18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("about_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Sobre",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "brand_hero") {
                LiquidGlassCard(
                    palette = palette,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AtmosLogoMark(
                            size = 52.dp,
                            primaryColor = palette.textPrimary,
                            secondaryColor = palette.accent
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "ATMOS",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 3.sp
                            ),
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Versão ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent
                        )
                        if (availableUpdateVersion != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Nova versão $availableUpdateVersion disponível",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = if (availableUpdateVersion != null) onOpenUpdateDialog else onCheckForUpdate,
                            enabled = !isCheckingUpdate,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (availableUpdateVersion != null) palette.accent
                                else palette.textPrimary.copy(alpha = 0.14f),
                                contentColor = if (availableUpdateVersion != null) palette.onAccent
                                else palette.textPrimary,
                                disabledContainerColor = palette.textPrimary.copy(alpha = 0.08f),
                                disabledContentColor = palette.textPrimary.copy(alpha = 0.65f)
                            ),
                            border = if (availableUpdateVersion == null) {
                                androidx.compose.foundation.BorderStroke(
                                    0.8.dp,
                                    palette.textPrimary.copy(alpha = 0.24f)
                                )
                            } else null,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("check_update_button")
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    color = palette.accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Verificando…", maxLines = 1, softWrap = false)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (availableUpdateVersion != null) "Ver atualização $availableUpdateVersion"
                                    else "Procurar atualização",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            item(key = "terms") {
                ExpandableInfoCard(
                    icon = Icons.Rounded.Description,
                    title = "Termos de uso",
                    subtitle = "Orientações gerais de uso",
                    isExpanded = expandedSection == "terms",
                    palette = palette,
                    reducedMotion = reducedMotion,
                    testTag = "terms_card",
                    onToggle = {
                        expandedSection = if (expandedSection == "terms") null else "terms"
                    },
                    body = listOf(
                        "O ATMOS oferece previsão do tempo e avisos preventivos para apoiar sua rotina diária.",
                        "As leituras podem variar conforme mudanças rápidas no tempo local.",
                        "Os avisos preventivos servem como orientação rápida e não substituem comunicados oficiais das autoridades em situações de emergência."
                    )
                )
            }

            item(key = "privacy") {
                ExpandableInfoCard(
                    icon = Icons.Rounded.PrivacyTip,
                    title = "Privacidade",
                    subtitle = "Como cuidamos das suas informações",
                    isExpanded = expandedSection == "privacy",
                    palette = palette,
                    reducedMotion = reducedMotion,
                    testTag = "privacy_card",
                    onToggle = {
                        expandedSection = if (expandedSection == "privacy") null else "privacy"
                    },
                    body = listOf(
                        "A localização só é consultada quando você toca para atualizar sua posição, nunca em segundo plano.",
                        "Suas cidades salvas e preferências ficam guardadas no seu próprio aparelho.",
                        "As notificações só são enviadas se você ativar essa opção nos ajustes."
                    )
                )
            }

            item(key = "sources") {
                ExpandableInfoCard(
                    icon = Icons.Rounded.Public,
                    title = "Fontes de dados",
                    subtitle = "De onde vêm as previsões e alertas",
                    isExpanded = expandedSection == "sources",
                    palette = palette,
                    reducedMotion = reducedMotion,
                    testTag = "sources_card",
                    onToggle = {
                        expandedSection = if (expandedSection == "sources") null else "sources"
                    },
                    body = listOf(
                        "Previsão do tempo, chuva a cada 15 minutos, vento, UV e qualidade do ar vêm de bases meteorológicas abertas com modelos internacionais (ECMWF e GFS).",
                        "O radar de chuva animado combina imagens de precipitação em tempo real (RainViewer) sobre mapas limpos (Esri).",
                        "Alertas oficiais e ocorrências naturais próximas consultam o INMET (Brasil), NWS (EUA) e NASA EONET.",
                        "A busca de cidades usa Photon e diretórios públicos, enquanto fase da lua, contagens do sol, hora local e som ambiente são calculados direto no aparelho."
                    )
                )
            }

            item(key = "clear_data") {
                LiquidGlassCard(
                    palette = palette,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Armazenamento no aparelho",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Remove previsões guardadas para carregar dados novos.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onClearCache,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.cardBgAlt,
                                contentColor = palette.textPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("about_clear_cache_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Limpar dados salvos",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandableInfoCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isExpanded: Boolean,
    palette: AtmosphericPalette,
    reducedMotion: Boolean,
    testTag: String,
    onToggle: () -> Unit,
    body: List<String>
) {
    val chevronRot by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 360f),
        label = "aboutChevron"
    )
    LiquidGlassCard(
        palette = palette,
        reducedMotion = reducedMotion,
        onClick = onToggle,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.84f, stiffness = 320f))
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = chevronRot }
                )
            }
            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.divider)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    body.forEachIndexed { idx, paragraph ->
                        if (idx > 0) Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = paragraph,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}
