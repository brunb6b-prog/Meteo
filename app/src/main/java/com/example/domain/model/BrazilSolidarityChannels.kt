package com.example.domain.model

/**
 * Verified official Brazilian emergency protection and humanitarian support channels.
 * Never includes unverified Pix keys, personal accounts, or mock disaster campaigns.
 */
data class SolidarityChannel(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String
)

object BrazilSolidarityChannels {
    const val DEFESA_CIVIL_SMS_CODE = "40199"

    val nationalChannels: List<SolidarityChannel> = listOf(
        SolidarityChannel(
            id = "defesa_civil_nacional",
            title = "Defesa Civil Nacional",
            subtitle = "Orientações oficiais, proteção civil e canais de apoio em todo o Brasil.",
            url = "https://www.gov.br/mdr/pt-br/assuntos/protecao-e-defesa-civil"
        ),
        SolidarityChannel(
            id = "cruz_vermelha_br",
            title = "Cruz Vermelha Brasileira",
            subtitle = "Campanhas humanitárias oficiais para enchentes e emergências climáticas.",
            url = "https://cruzvermelha.org.br/"
        )
    )
}
