package com.example.poncheralosperez.data.model

sealed class ServiceType {
    data object Patio : ServiceType()
    data object Mount : ServiceType()
    data object BalanceDiagnosis : ServiceType()
    data object Grammage : ServiceType()
    data class Fixed(val serviceName: String) : ServiceType()
}
