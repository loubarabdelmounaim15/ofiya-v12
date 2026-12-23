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

    fun clusterCraftsmen(
        craftsmen: List<Craftsman>,
        zoomLevel: Double
    ): List<MapClusterNode> {
        if (craftsmen.isEmpty()) return emptyList()
        if (zoomLevel >= 9.2) {
            return craftsmen.map { c ->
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
            zoomLevel < 6.2 -> 1.1
            zoomLevel < 7.8 -> 0.45
            else -> 0.18
        }
        val buckets = linkedMapOf<Pair<Int, Int>, MutableList<Craftsman>>()
        craftsmen.forEach { c ->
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
