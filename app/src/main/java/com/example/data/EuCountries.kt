package com.example.data

import androidx.annotation.Keep

@Keep
data class EuCountryInfo(
    val code: String,
    val nameEs: String,
    val nameEn: String,
    val nameFr: String,
    val currency: String,
    val dialCode: String,
    val taxIdLabel: String,
    val taxSystemSummaryEs: String,
    val taxSystemSummaryEn: String,
    val taxSystemSummaryFr: String,
    val defaultVatRatePercent: Int,
    val latitude: Double,
    val longitude: Double
) {
    fun localizedName(langCode: String): String = when (langCode) {
        "fr" -> nameFr
        "en" -> nameEn
        else -> nameEs
    }

    fun localizedGuidance(langCode: String): String = when (langCode) {
        "fr" -> taxSystemSummaryFr
        "en" -> taxSystemSummaryEn
        else -> taxSystemSummaryEs
    }
}

/**
 * European market directory & regional regulatory guidance matching OfiYa V5.1.0.
 */
object EuCountries {
    val ALL: List<EuCountryInfo> = listOf(
        EuCountryInfo(
            code = "ES",
            nameEs = "España",
            nameEn = "Spain",
            nameFr = "Espagne",
            currency = "EUR",
            dialCode = "+34",
            taxIdLabel = "DNI / NIE / CIF",
            taxSystemSummaryEs = "Alta en RETA (Autónomo), Hacienda modelo 036/037, IVA trimestral (303) y factura con retención IRPF cuando proceda. Seguro de RC recomendado.",
            taxSystemSummaryEn = "Register as Autónomo (RETA), tax office form 036/037, quarterly VAT (303), and invoice with IRPF withholding where applicable. Liability insurance recommended.",
            taxSystemSummaryFr = "Inscription Autónomo (RETA), formulaire fiscal 036/037, TVA trimestrielle (303) et facturation avec retenue IRPF si applicable. Assurance RC recommandée.",
            defaultVatRatePercent = 21,
            latitude = 40.4168,
            longitude = -3.7038
        ),
        EuCountryInfo(
            code = "FR",
            nameEs = "Francia",
            nameEn = "France",
            nameFr = "France",
            currency = "EUR",
            dialCode = "+33",
            taxIdLabel = "SIRET / SIREN",
            taxSystemSummaryEs = "Régimen Micro-Entrepreneur o Artisan (CMA), SIRET obligatorio en facturas, TVA aplicable según umbral y assurance décennale para obras.",
            taxSystemSummaryEn = "Micro-Entrepreneur or Artisan (CMA) status, SIRET required on invoices, VAT above threshold, and décennale insurance for construction work.",
            taxSystemSummaryFr = "Statut Micro-Entrepreneur ou Artisan (CMA), SIRET obligatoire sur les factures, franchise en base de TVA selon seuil et assurance décennale pour le bâtiment.",
            defaultVatRatePercent = 20,
            latitude = 48.8566,
            longitude = 2.3522
        ),
        EuCountryInfo(
            code = "PT",
            nameEs = "Portugal",
            nameEn = "Portugal",
            nameFr = "Portugal",
            currency = "EUR",
            dialCode = "+351",
            taxIdLabel = "NIF / NIPC",
            taxSystemSummaryEs = "Registro de atividade en Autoridade Tributária, recibos verdes electrónicos (AT), IVA 23% (reducido 6% rehabilitación).",
            taxSystemSummaryEn = "Register activity with Autoridade Tributária, issue electronic recibos verdes, 23% VAT (6% reduced for eligible renovations).",
            taxSystemSummaryFr = "Déclaration d'activité auprès de l'Autoridade Tributária, recibos verdes électroniques, TVA 23% (6% réduite pour rénovation éligible).",
            defaultVatRatePercent = 23,
            latitude = 38.7223,
            longitude = -9.1393
        ),
        EuCountryInfo(
            code = "IT",
            nameEs = "Italia",
            nameEn = "Italy",
            nameFr = "Italie",
            currency = "EUR",
            dialCode = "+39",
            taxIdLabel = "Partita IVA / CF",
            taxSystemSummaryEs = "Apertura de Partita IVA (Regime Forfettario posible), facturación electrónica SDI e inscripción en Camera di Commercio para oficios.",
            taxSystemSummaryEn = "Open Partita IVA (Regime Forfettario eligible), SDI electronic invoicing, and Chamber of Commerce registration for trades.",
            taxSystemSummaryFr = "Ouverture de Partita IVA (Régime Forfettario possible), facturation électronique SDI et inscription à la Chambre de Commerce.",
            defaultVatRatePercent = 22,
            latitude = 41.9028,
            longitude = 12.4964
        ),
        EuCountryInfo(
            code = "DE",
            nameEs = "Alemania",
            nameEn = "Germany",
            nameFr = "Allemagne",
            currency = "EUR",
            dialCode = "+49",
            taxIdLabel = "Steuernummer / USt-IdNr",
            taxSystemSummaryEs = "Gewerbeanmeldung municipal, registro en Handwerkskammer (HWK) para oficios regulados, USt 19% (opción Kleinunternehmer).",
            taxSystemSummaryEn = "Municipal Gewerbeanmeldung, Handwerkskammer (HWK) registration for regulated trades, 19% VAT (Kleinunternehmer option).",
            taxSystemSummaryFr = "Gewerbeanmeldung municipale, inscription à la Handwerkskammer (HWK) pour métiers réglementés, TVA 19% (option Kleinunternehmer).",
            defaultVatRatePercent = 19,
            latitude = 52.5200,
            longitude = 13.4050
        ),
        EuCountryInfo(
            code = "BE",
            nameEs = "Bélgica",
            nameEn = "Belgium",
            nameFr = "Belgique",
            currency = "EUR",
            dialCode = "+32",
            taxIdLabel = "Numéro d'entreprise (BCE)",
            taxSystemSummaryEs = "Registro en BCE/KBO vía guichet d'entreprises, afiliación a caja social, TVA 21% (6% vivienda >10 años).",
            taxSystemSummaryEn = "Register with BCE/KBO via business counter, join social insurance fund, 21% VAT (6% for qualifying homes >10 years).",
            taxSystemSummaryFr = "Inscription à la BCE/KBO via guichet d'entreprises, caisse d'assurances sociales, TVA 21% (6% rénovation >10 ans).",
            defaultVatRatePercent = 21,
            latitude = 50.8503,
            longitude = 4.3517
        ),
        EuCountryInfo(
            code = "NL",
            nameEs = "Países Bajos",
            nameEn = "Netherlands",
            nameFr = "Pays-Bas",
            currency = "EUR",
            dialCode = "+31",
            taxIdLabel = "KvK / BTW-id",
            taxSystemSummaryEs = "Registro ZZP en Cámara de Comercio (KvK), obtención de BTW-id, IVA trimestral 21% (9% en ciertos trabajos de pintura/aislamiento).",
            taxSystemSummaryEn = "ZZP registration at Chamber of Commerce (KvK), BTW-id issuance, quarterly 21% VAT (9% for eligible painting/insulation).",
            taxSystemSummaryFr = "Inscription ZZP à la Chambre de Commerce (KvK), numéro BTW-id, TVA trimestrielle 21% (9% pour peinture/isolation éligibles).",
            defaultVatRatePercent = 21,
            latitude = 52.3676,
            longitude = 4.9041
        )
    )

    fun byCode(code: String): EuCountryInfo =
        ALL.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: ALL.first()
}
