package com.example.data

import com.example.model.SpanishCityInfo
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geographic reference data and validation helpers for Spain.
 * All marketplace craftsmen, requests, reviews, messages, notifications, and tickets
 * are loaded dynamically from Supabase.
 */
object SpainData {

    val SPANISH_CITIES = listOf(
        SpanishCityInfo("Madrid", "Madrid", "28001", 40.4168, -3.7038),
        SpanishCityInfo("Barcelona", "Barcelona", "08001", 41.3879, 2.1699),
        SpanishCityInfo("Valencia", "Valencia", "46001", 39.4699, -0.3763),
        SpanishCityInfo("Sevilla", "Sevilla", "41001", 37.3891, -5.9845),
        SpanishCityInfo("Zaragoza", "Zaragoza", "50001", 41.6488, -0.8891),
        SpanishCityInfo("Málaga", "Málaga", "29001", 36.7213, -4.4214),
        SpanishCityInfo("Murcia", "Murcia", "30001", 37.9922, -1.1307),
        SpanishCityInfo("Palma", "Illes Balears", "07001", 39.5696, 2.6502),
        SpanishCityInfo("Bilbao", "Bizkaia", "48001", 43.2630, -2.9350),
        SpanishCityInfo("Alicante", "Alicante", "03001", 38.3452, -0.4810),
        SpanishCityInfo("Córdoba", "Córdoba", "14001", 37.8882, -4.7794),
        SpanishCityInfo("Valladolid", "Valladolid", "47001", 41.6523, -4.7245),
        SpanishCityInfo("Vigo", "Pontevedra", "36201", 42.2406, -8.7207),
        SpanishCityInfo("Gijón", "Asturias", "33201", 43.5322, -5.6611),
        SpanishCityInfo("A Coruña", "A Coruña", "15001", 43.3623, -8.4115),
        SpanishCityInfo("Granada", "Granada", "18001", 37.1773, -3.5986),
        SpanishCityInfo("Elche", "Alicante", "03201", 38.2699, -0.7126),
        SpanishCityInfo("Oviedo", "Asturias", "33001", 43.3614, -5.8593),
        SpanishCityInfo("Badalona", "Barcelona", "08911", 41.4500, 2.2474),
        SpanishCityInfo("Cartagena", "Murcia", "30201", 37.6257, -0.9966),
        SpanishCityInfo("Terrassa", "Barcelona", "08221", 41.5632, 2.0089),
        SpanishCityInfo("Jerez", "Cádiz", "11401", 36.6850, -6.1261),
        SpanishCityInfo("Sabadell", "Barcelona", "08201", 41.5463, 2.1086),
        SpanishCityInfo("Móstoles", "Madrid", "28931", 40.3223, -3.8650),
        SpanishCityInfo("Santa Cruz de Tenerife", "S.C. Tenerife", "38001", 28.4636, -16.2518),
        SpanishCityInfo("Pamplona", "Navarra", "31001", 42.8125, -1.6458),
        SpanishCityInfo("Almería", "Almería", "04001", 36.8340, -2.4637),
        SpanishCityInfo("Alcalá de Henares", "Madrid", "28801", 40.4819, -3.3635),
        SpanishCityInfo("Fuenlabrada", "Madrid", "28941", 40.2842, -3.7942),
        SpanishCityInfo("Leganés", "Madrid", "28911", 40.3282, -3.7635),
        SpanishCityInfo("Donostia", "Gipuzkoa", "20001", 43.3183, -1.9812),
        SpanishCityInfo("Burgos", "Burgos", "09001", 42.3439, -3.6969),
        SpanishCityInfo("Santander", "Cantabria", "39001", 43.4623, -3.8099),
        SpanishCityInfo("Castellón", "Castellón", "12001", 39.9864, -0.0513),
        SpanishCityInfo("Getafe", "Madrid", "28901", 40.3083, -3.7327),
        SpanishCityInfo("Alcorcón", "Madrid", "28921", 40.3458, -3.8249),
        SpanishCityInfo("Logroño", "La Rioja", "26001", 42.4627, -2.4450),
        SpanishCityInfo("Badajoz", "Badajoz", "06001", 38.8794, -6.9707),
        SpanishCityInfo("Salamanca", "Salamanca", "37001", 40.9701, -5.6635),
        SpanishCityInfo("Huelva", "Huelva", "21001", 37.2614, -6.9447),
        SpanishCityInfo("Marbella", "Málaga", "29601", 36.5101, -4.8824),
        SpanishCityInfo("Lleida", "Lleida", "25001", 41.6176, 0.6200),
        SpanishCityInfo("Tarragona", "Tarragona", "43001", 41.1189, 1.2445),
        SpanishCityInfo("León", "León", "24001", 42.5987, -5.5671),
        SpanishCityInfo("Cádiz", "Cádiz", "11001", 36.5271, -6.2886),
        SpanishCityInfo("Jaén", "Jaén", "23001", 37.7796, -3.7849),
        SpanishCityInfo("Ourense", "Ourense", "32001", 42.3358, -7.8639),
        SpanishCityInfo("Girona", "Girona", "17001", 41.9794, 2.8214)
    )

    fun isValidSpanishPostalCode(postalCode: String): Boolean {
        val trimmed = postalCode.trim()
        if (trimmed.length != 5 || !trimmed.all { it.isDigit() }) return false
        val prefix = trimmed.substring(0, 2).toIntOrNull() ?: return false
        return prefix in 1..52
    }

    fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    fun findCityOrMadrid(cityName: String): SpanishCityInfo {
        return SPANISH_CITIES.firstOrNull { it.name.equals(cityName.trim(), ignoreCase = true) }
            ?: SPANISH_CITIES.first()
    }
}
