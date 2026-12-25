package com.example.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/**
 * Public U.S. National Weather Service GeoJSON active alerts response.
 */
@JsonClass(generateAdapter = true)
data class NwsAlertsResponse(
    val features: List<NwsAlertFeature>? = null
)

@JsonClass(generateAdapter = true)
data class NwsAlertFeature(
    val id: String? = null,
    val properties: NwsAlertProperties? = null
)

@JsonClass(generateAdapter = true)
data class NwsAlertProperties(
    val event: String? = null,
    val headline: String? = null,
    val description: String? = null,
    val instruction: String? = null,
    val severity: String? = null,
    val areaDesc: String? = null,
    val senderName: String? = null,
    val effective: String? = null,
    val expires: String? = null,
    val web: String? = null
)

/**
 * Public Brazilian INMET active weather warnings response (apiprevmet3.inmet.gov.br/avisos/ativos).
 */
@JsonClass(generateAdapter = true)
data class InmetAlertsResponse(
    val hoje: List<InmetWarningDto>? = null,
    val futuro: List<InmetWarningDto>? = null
)

@JsonClass(generateAdapter = true)
data class InmetWarningDto(
    val id: Int? = null,
    val descricao: String? = null,
    val severidade: String? = null,
    @Json(name = "data_inicio") val dataInicio: String? = null,
    @Json(name = "data_fim") val dataFim: String? = null,
    val estados: String? = null,
    val municipios: String? = null,
    val riscos: List<String>? = null,
    val instrucoes: List<String>? = null,
    val link: String? = null
)
