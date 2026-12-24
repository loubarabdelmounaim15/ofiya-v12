package com.example.v5

import com.example.data.SpainData
import com.example.model.Craftsman
import kotlin.math.floor

data class MapClusterNode(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val craftsmen: List<Craftsman>,
    val isCluster: Boolean
) {
    val count: Int get() = craftsmen.size
    val primaryCraftsman: Craftsman? get() = craftsmen.firstOrNull()
}

/**
 * Pure-JVM geographic clustering and radius filtering helper for SpainInteractiveMap.
 */
object MapClusterHelper {

    val RADIUS_OPTIONS_KM: List<Int?> = listOf(null, 10, 25, 50, 100)

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        return SpainData.calculateDistanceKm(lat1, lon1, lat2, lon2)
    }

    fun filterByRadius(
        craftsmen: List<Craftsman>,
        centerLat: Double,
        centerLon: Double,
        maxRadiusKm: Int?
    ): List<Craftsman> {
        if (maxRadiusKm == null || maxRadiusKm <= 0) return craftsmen
        return craftsmen.filter { c ->
            SpainData.calculateDistanceKm(centerLat, centerLon, c.latitude, c.longitude) <= maxRadiusKm.toDouble()
        }
    }

    fun filterByRadius(
        craftsmen: List<Craftsman>,
        centerLat: Double,
        centerLon: Double,
        radiusKm: Double
    ): List<Craftsman> = filterByRadius(craftsmen, centerLat, centerLon, radiusKm.toInt())

    fun isValidCoordinate(lat: Double, lon: Double): Boolean {
        return lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0
    }

    fun formatAccuracyLabel(accuracyMeters: Float?): String? {
        val acc = accuracyMeters ?: return null
        if (!acc.isFinite() || acc <= 0f) return null
        return if (acc < 1000f) {
            "±${acc.toInt().coerceAtLeast(1)} m"
        } else {
            String.format(java.util.Locale.US, "±%.1f km", acc / 1000f)
        }
    }

    fun nextZoomForCluster(node: MapClusterNode, currentZoom: Double): Double {
        if (!node.isCluster || node.craftsmen.size <= 1) {
            return (currentZoom + 2.0).coerceAtMost(14.0)
        }
        val lats = node.craftsmen.map { it.latitude }
        val lons = node.craftsmen.map { it.longitude }
        val spread = maxOf(
            (lats.maxOrNull() ?: 0.0) - (lats.minOrNull() ?: 0.0),
            (lons.maxOrNull() ?: 0.0) - (lons.minOrNull() ?: 0.0)
        )
        return when {
            spread > 1.0 -> (currentZoom + 1.8).coerceIn(7.0, 9.5)
            spread > 0.4 -> (currentZoom + 2.2).coerceIn(8.5, 11.0)
            spread > 0.1 -> (currentZoom + 2.6).coerceIn(9.8, 12.5)
            else -> maxOf(currentZoom + 2.5, 12.2).coerceAtMost(15.0)
        }
    }

    fun clusterCraftsmen(
        craftsmen: List<Craftsman>,
        zoomLevel: Double
    ): List<MapClusterNode> {
        val valid = craftsmen.filter { isValidCoordinate(it.latitude, it.longitude) }
        if (valid.isEmpty()) return emptyList()
        if (zoomLevel >= 9.6) {
            return valid.map { c ->
                MapClusterNode(
                    id = "pin_${c.id}",
                    latitude = c.latitude,
                    longitude = c.longitude,
                    craftsmen = listOf(c),
                    isCluster = false
                )
            }
        }
        val cellDeg = when {
            zoomLevel < 6.0 -> 1.2
            zoomLevel < 7.5 -> 0.5
            zoomLevel < 8.6 -> 0.22
            else -> 0.09
        }
        val buckets = linkedMapOf<Pair<Int, Int>, MutableList<Craftsman>>()
        valid.forEach { c ->
            val gx = floor(c.latitude / cellDeg).toInt()
            val gy = floor(c.longitude / cellDeg).toInt()
            buckets.getOrPut(gx to gy) { mutableListOf() }.add(c)
        }
        return buckets.entries.map { (cell, group) ->
            if (group.size == 1) {
                val c = group.first()
                MapClusterNode(
                    id = "pin_${c.id}",
                    latitude = c.latitude,
                    longitude = c.longitude,
                    craftsmen = group,
                    isCluster = false
                )
            } else {
                val avgLat = group.map { it.latitude }.average()
                val avgLon = group.map { it.longitude }.average()
                MapClusterNode(
                    id = "cluster_${cell.first}_${cell.second}",
                    latitude = avgLat,
                    longitude = avgLon,
                    craftsmen = group,
                    isCluster = true
                )
            }
        }
    }
}
