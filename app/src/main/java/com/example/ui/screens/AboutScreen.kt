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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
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
                text = "Sobre o ATMOS",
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
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AtmosLogoMark(
                            size = 54.dp,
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
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Previsão do tempo clara, gratuita e sem anúncios.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            item(key = "terms") {
                ExpandableInfoCard(
                    icon = Icons.Rounded.Description,
                    title = "Contrato de Uso",
                    subtitle = "Regras simples para uso do aplicativo",
                    isExpanded = expandedSection == "terms",
                    palette = palette,
                    reducedMotion = reducedMotion,
                    testTag = "terms_card",
                    onToggle = {
                        expandedSection = if (expandedSection == "terms") null else "terms"
                    },
                    body = listOf(
                        "O ATMOS oferece previsões meteorológicas e avisos preventivos para apoio no dia a dia, de forma gratuita e sem anúncios.",
                        "As previsões são baseadas em modelos públicos e podem variar em relação às condições reais do momento.",
                        "Os avisos preventivos do aplicativo são informativos e não substituem comunicados oficiais da Defesa Civil ou do INMET. Em situações de risco, siga sempre as orientações das autoridades locais.",
                        "O serviço é fornecido no estado em que se encontra e pode ser atualizado continuamente para melhorar precisão e desempenho."
                    )
                )
            }

            item(key = "privacy") {
                ExpandableInfoCard(
                    icon = Icons.Rounded.PrivacyTip,
                    title = "Aviso de Privacidade",
                    subtitle = "Como cuidamos das suas informações",
                    isExpanded = expandedSection == "privacy",
                    palette = palette,
                    reducedMotion = reducedMotion,
                    testTag = "privacy_card",
                    onToggle = {
                        expandedSection = if (expandedSection == "privacy") null else "privacy"
                    },
                    body = listOf(
                        "Não exibimos anúncios, não vendemos dados e não criamos perfil de uso.",
                        "A localização do celular só é consultada quando você toca em atualizar localização, e nunca fica sendo monitorada em segundo plano. Você também pode usar o aplicativo normalmente buscando cidades de forma manual.",
                        "As cidades salvas, suas preferências e as últimas previsões ficam guardadas apenas no seu próprio aparelho para funcionar mesmo sem internet.",
                        "Quando você ativa notificações, os alertas são exibidos diretamente pelo aparelho usando os limites que você escolheu."
                    )
                )
            }

            item(key = "licenses") {
                ExpandableInfoCard(
                    icon = Icons.Rounded.Code,
                    title = "Licenças de Código Aberto",
                    subtitle = "Fontes de dados e bibliotecas utilizadas",
                    isExpanded = expandedSection == "licenses",
                    palette = palette,
                    reducedMotion = reducedMotion,
                    testTag = "licenses_card",
                    onToggle = {
                        expandedSection = if (expandedSection == "licenses") null else "licenses"
                    },
                    body = listOf(
                        "Dados meteorológicos: Open-Meteo (licença CC BY 4.0).",
                        "Avisos oficiais: INMET (Brasil) e National Weather Service (EUA), quando disponíveis para a região consultada.",
                        "Nome de bairro por coordenadas: serviço de localização do Android e BigDataCloud (consulta pontual apenas quando solicitada).",
                        "Tecnologias de código aberto: Jetpack Compose, Material 3, AndroidX Room, DataStore, Kotlin Coroutines, Retrofit, OkHttp e Moshi (licença Apache 2.0).",
                        "Tipografia: Plus Jakarta Sans e JetBrains Mono (licença SIL Open Font License)."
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
                            text = "Remove previsões guardadas para baixar informações novas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onClearCache,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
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
                            .background(Color.White.copy(alpha = 0.12f))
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
