package com.example.poncheralosperez.data

// Enum para categorizar los grupos de rines
enum class RimGroup {
    URBANO,
    CARGA,
    ALL_TERRAIN,
    ESPECIAL,
    MOTO
}

// Data class para almacenar los precios asociados a un tipo de rin específico
data class RimPricing(
    val group: RimGroup,
    val range: String, // e.g., "R12-R15"
    val mountPrice: Double,
    val patioServicePrice: Double,
    val balanceDiagnosisPrice: Double
)

// Data class para los servicios con precio fijo
data class FixedService(
    val name: String,
    val price: Double
)

// Objeto que actúa como nuestra base de datos estática de precios
object PriceRepository {

    val rimPrices = listOf(
        // Rines Urbanos
        RimPricing(RimGroup.URBANO, "R12-R15", 0.30, 0.25, 0.50),
        RimPricing(RimGroup.URBANO, "R16-R18", 0.60, 0.50, 0.80),
        RimPricing(RimGroup.URBANO, "R19-R20", 1.00, 0.90, 1.25),
        // Rines de Carga
        RimPricing(RimGroup.CARGA, "R12C-R15C", 0.50, 0.30, 0.75),
        RimPricing(RimGroup.CARGA, "R16C-R18C", 1.00, 0.70, 1.00),
        // Rines All Terrain A/T
        RimPricing(RimGroup.ALL_TERRAIN, "R17A/T-R18A/T", 1.00, 0.50, 1.20),
        RimPricing(RimGroup.ALL_TERRAIN, "R19A/T-R20A/T", 1.50, 1.00, 1.50),
        // Rines Especiales
        RimPricing(RimGroup.ESPECIAL, "R21-R24", 2.00, 1.50, 2.50),
        // Rines Motos
        RimPricing(RimGroup.MOTO, "RINES DE MOTO", 1.20, 1.0, 0.0),

        )

    val fixedServices = listOf(
        FixedService("Remasado", 0.50),
        FixedService("Parche Steelman", 2.00),
        FixedService("Parche Radial", 1.00),
        FixedService("Parche reforzado 100mm", 3.00),
        FixedService("Parche reforzado 115mm", 5.00),
        FixedService("Parche reforzado TrakTor", 7.00),
        FixedService("Parche reforzado Cuadrado", 8.00),
        FixedService("Válvula Estándar", 1.10),
        FixedService("Válvula para sensores", 4.00),
        FixedService("Sustitución de Sensores", 1.50)
    )

    // Constantes para cálculos especiales
    const val GRAMS_PER_SECTION = 5.0
    const val PRICE_PER_GRAM_SECTION = 0.25
}