package com.example.poncheralosperez.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope // Asegúrate de que este import sea necesario o si es un remanente
import com.example.poncheralosperez.data.PriceRepository
import com.example.poncheralosperez.data.RimPricing // Cambiado de RimData si tu data class se llama RimPricing
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch // Asegúrate de que este import sea necesario o si es un remanente
import java.util.UUID
import kotlin.math.ceil
import java.text.DecimalFormat // Import para formateo de números
import java.text.SimpleDateFormat // Import para formateo de fecha y hora
import java.util.Date // Import para la fecha y hora actual
import java.util.Locale // Import para el Locale

// Representa el estado completo de un trabajo/cliente.
data class ClientJob(
    val id: String,
    val clientName: String = "",
    val selectedRim: RimPricing? = null,
    val patioServiceWheels: Int = 0,
    val mountServiceWheels: Int = 0,
    val balanceDiagnosisWheels: Int = 0,
    val grammage: Int = 0,
    val fixedServiceQuantities: Map<String, Int> = emptyMap(),
    val totalUSD: Double = 0.0,
    val addedValueCUP: Double = 0.0 // valor agregado
)

class MainViewModel : ViewModel() {

    private val _clients = MutableStateFlow<List<ClientJob>>(emptyList())
    val clients: StateFlow<List<ClientJob>> = _clients.asStateFlow()

    private val _activeClientId = MutableStateFlow<String?>(null)
    val activeClientId: StateFlow<String?> = _activeClientId.asStateFlow()

    private val _exchangeRate = MutableStateFlow(400.0)
    val exchangeRate: StateFlow<Double> = _exchangeRate.asStateFlow()

    fun addClient() {
        val newClientId = UUID.randomUUID().toString()
        // Asegurarse de que el nombre del cliente nuevo sea único o siga tu lógica
        val clientNumber = _clients.value.size + 1
        val newClient = ClientJob(id = newClientId, clientName = "Cliente $clientNumber")
        _clients.update { it + newClient }
        _activeClientId.value = newClient.id
    }

    // Función para formatear moneda con coma de miles y dos decimales
    fun formatCurrency(value: Double): String {
        val formatter = DecimalFormat("#,##0.00")
        return formatter.format(value)
    }

    fun removeClient(clientId: String) {
        val currentClients = _clients.value
        val clientIndex = currentClients.indexOfFirst { it.id == clientId }
        if (clientIndex == -1) return

        _clients.update { list -> list.filterNot { client -> client.id == clientId } }

        if (_activeClientId.value == clientId) {
            val updatedClients = _clients.value // Obtener la lista actualizada
            if (updatedClients.isEmpty()) {
                _activeClientId.value = null
            } else {
                val newActiveIndex = if (clientIndex > 0 && clientIndex <= updatedClients.size) {
                    clientIndex - 1
                } else {
                    0 // Si se eliminó el primero o el índice está fuera de rango, seleccionar el primero
                }.coerceIn(0, updatedClients.size -1) // Asegurar que el índice esté dentro de los límites
                _activeClientId.value = updatedClients.getOrNull(newActiveIndex)?.id
            }
        }
    }

    fun setActiveClient(clientId: String) {
        _activeClientId.value = clientId
    }

    fun updateClientName(clientId: String, name: String) {
        updateClient(clientId) { it.copy(clientName = name) }
    }

    fun selectRim(clientId: String, rim: RimPricing) {
        updateClient(clientId) { it.copy(selectedRim = rim) }
    }

    fun updateServiceQuantity(clientId: String, serviceType: ServiceType, quantity: Int) {
        val nonNegativeQuantity = if (quantity < 0) 0 else quantity
        updateClient(clientId) { client ->
            when (serviceType) {
                is ServiceType.Patio -> client.copy(patioServiceWheels = nonNegativeQuantity)
                is ServiceType.Mount -> client.copy(mountServiceWheels = nonNegativeQuantity)
                is ServiceType.BalanceDiagnosis -> client.copy(balanceDiagnosisWheels = nonNegativeQuantity)
                is ServiceType.Grammage -> client.copy(grammage = nonNegativeQuantity)
                is ServiceType.Fixed -> {
                    val newQuantities = client.fixedServiceQuantities.toMutableMap()
                    newQuantities[serviceType.name] = nonNegativeQuantity
                    client.copy(fixedServiceQuantities = newQuantities)
                }
            }
        }
    }

    fun updateAddedValue(clientId: String, valueInCUP: Double) {
        val nonNegativeValue = if (valueInCUP < 0) 0.0 else valueInCUP
        updateClient(clientId) { client ->
            client.copy(addedValueCUP = nonNegativeValue)
        }
    }
    fun setExchangeRate(newRate: Double) {
        _exchangeRate.value = if (newRate < 0) 0.0 else newRate
        // Considerar recalcular los totales de CUP en la UI o aquí si es necesario
    }

    private fun updateClient(clientId: String, action: (ClientJob) -> ClientJob) {
        _clients.update { currentClients ->
            currentClients.map { client ->
                if (client.id == clientId) {
                    val updatedClient = action(client)
                    updatedClient.copy(totalUSD = calculateTotalUSD(updatedClient))
                } else {
                    client
                }
            }
        }
    }

    private fun calculateTotalUSD(client: ClientJob): Double {
        var currentTotal = 0.0

        client.selectedRim?.let { rim ->
            currentTotal += client.patioServiceWheels * rim.patioServicePrice
            currentTotal += client.mountServiceWheels * rim.mountPrice
            currentTotal += client.balanceDiagnosisWheels * rim.balanceDiagnosisPrice
        }

        if (client.grammage > 0) {
            val gramSections = ceil(client.grammage.toDouble() / PriceRepository.GRAMS_PER_SECTION).toInt()
            currentTotal += gramSections * PriceRepository.PRICE_PER_GRAM_SECTION
        }

        client.fixedServiceQuantities.forEach { (serviceName, quantity) ->
            PriceRepository.fixedServices.find { it.name == serviceName }?.let { service ->
                currentTotal += quantity * service.price
            }
        }

        if (client.addedValueCUP > 0 && _exchangeRate.value > 0) {
            val addedValueInUSD = client.addedValueCUP / _exchangeRate.value
            currentTotal += addedValueInUSD
        }
        return currentTotal
    }

    // En MainViewModel.kt

    fun generateBillDetails(client: ClientJob, exchangeRate: Double): String {
        val details = StringBuilder()
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        val currentDate = dateFormat.format(Date())

        // Centrar cliente y fecha
        val clientName = client.clientName.ifEmpty { "N/A" }
        val clientLine = "Cliente: $clientName"
        val dateLine = "Fecha: $currentDate"

        // Calcular espacios para centrar (asumiendo ancho de 64 caracteres)
        val lineWidth = 50
        val lineWidthh = 64
        val clientSpaces = (lineWidthh - clientLine.length) / 2
        val dateSpaces = (lineWidth - dateLine.length) / 2

        details.appendLine(" ".repeat(clientSpaces.coerceAtLeast(0)) + clientLine)
        details.appendLine(" ".repeat(dateSpaces.coerceAtLeast(0)) + dateLine)
        details.appendLine("----------------------------------------------------------------")

        client.selectedRim?.let { rim ->
            details.appendLine("RIN Seleccionado: ${rim.range} (${rim.group})")
            details.appendLine() // Espacio
            details.appendLine("Servicios:")
            if (client.patioServiceWheels > 0) {
                val total = client.patioServiceWheels * rim.patioServicePrice
                details.appendLine("- Servicio de Patio(Desmonte y Monte de Ruedas): ${client.patioServiceWheels} x $${formatCurrency(rim.patioServicePrice)} = $${formatCurrency(total)}")
            }
            if (client.mountServiceWheels > 0) {
                val total = client.mountServiceWheels * rim.mountPrice
                details.appendLine("- Desmonte y Monte de Neumático del RIN: ${client.mountServiceWheels} x $${formatCurrency(rim.mountPrice)} = $${formatCurrency(total)}")
            }
            if (client.balanceDiagnosisWheels > 0) {
                val total = client.balanceDiagnosisWheels * rim.balanceDiagnosisPrice
                details.appendLine("- Balanceo: ${client.balanceDiagnosisWheels} x $${formatCurrency(rim.balanceDiagnosisPrice)} = $${formatCurrency(total)}")
            }
        }

        if (client.grammage > 0) {
            val gramSections = ceil(client.grammage.toDouble() / PriceRepository.GRAMS_PER_SECTION).toInt()
            val totalGrammageCost = gramSections * PriceRepository.PRICE_PER_GRAM_SECTION
            details.appendLine()
            details.appendLine("Gramaje: ${client.grammage}g (${gramSections} secciones) x $${formatCurrency(PriceRepository.PRICE_PER_GRAM_SECTION)} = $${formatCurrency(totalGrammageCost)}")

        }

        if (client.fixedServiceQuantities.any { it.value > 0 }) {
            details.appendLine()
            details.appendLine("Reparaciones:")
            client.fixedServiceQuantities.forEach { (serviceName, quantity) ->
                if (quantity > 0) {
                    PriceRepository.fixedServices.find { it.name == serviceName }?.let { service ->
                        val total = quantity * service.price
                        details.appendLine("- ${service.name}: $quantity x $${formatCurrency(service.price)} = $${formatCurrency(total)}")
                    }
                }
            }
        }

        if (client.addedValueCUP > 0) {
            details.appendLine()
            details.appendLine("Otros Cargos:")
            details.appendLine("- Valor Agregado: $${formatCurrency(client.addedValueCUP)} CUP")
        }

        details.appendLine("----------------------------------------------------------------")
        details.appendLine("Total: $${formatCurrency(client.totalUSD)} USD")
        details.appendLine("Tasa de Cambio: 1 USD = ${formatCurrency(exchangeRate)} CUP") // Tasa también formateada
        details.appendLine("Total: $${formatCurrency(client.totalUSD * exchangeRate)} CUP")
        details.appendLine("----------------------------------------------------------------")
        details.appendLine("")
        details.appendLine("")
        details.appendLine("")
        details.appendLine("            Firma:_______________________")

        return details.toString()
    }
}

sealed class ServiceType {
    object Patio : ServiceType()
    object Mount : ServiceType()
    object BalanceDiagnosis : ServiceType()
    object Grammage : ServiceType()
    data class Fixed(val name: String) : ServiceType()
}
