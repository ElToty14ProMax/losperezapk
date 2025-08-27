package com.example.poncheralosperez.data.model

import com.example.poncheralosperez.data.RimPricing
import java.util.UUID

// En com.example.poncheralosperez.data.model
data class ClientJob(
    val id: String = UUID.randomUUID().toString(),
    val billId: String = "", // Nuevo campo para el identificador de factura
    var clientName: String = "",
    var selectedRim: RimPricing? = null,
    var patioServiceWheels: Int = 0,
    var mountServiceWheels: Int = 0,
    var balanceDiagnosisWheels: Int = 0,
    var grammage: Int = 0,
    var addedValueCUP: Double = 0.0,
    var totalUSD: Double = 0.0,
    var totalCUP: Double = 0.0,
    var exchangeRateAtCalculation: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)
