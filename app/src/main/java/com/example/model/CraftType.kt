package com.example.model

enum class CraftType(
    val id: String,
    val iconName: String,
    val defaultPricePerHour: Double
) {
    PLUMBER("plumber", "fontaneria", 35.0),
    ELECTRICIAN("electrician", "electricidad", 38.0),
    CARPENTER("carpenter", "carpinteria", 32.0),
    PAINTER("painter", "pintura", 25.0),
    MASON("mason", "albanileria", 30.0),
    TILER("tiler", "alicatado", 28.0),
    LOCKSMITH("locksmith", "cerrajeria", 45.0),
    HVAC("hvac", "climatizacion", 40.0),
    GARDENER("gardener", "jardineria", 24.0),
    CLEANER("cleaner", "limpieza", 18.0),
    APPLIANCES("appliances", "electrodomesticos", 35.0),
    MOVING("moving", "mudanzas", 42.0);

    companion object {
        fun fromId(id: String): CraftType {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PLUMBER
        }
    }
}
