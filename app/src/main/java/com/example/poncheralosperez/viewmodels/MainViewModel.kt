package com.example.poncheralosperez.viewmodels

// En com.example.poncheralosperez.viewmodels
import androidx.lifecycle.ViewModel
import com.example.poncheralosperez.data.PriceRepository
import com.example.poncheralosperez.data.RimPricing
import kotlinx.coroutines.flow.*
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

data class ClientJob(
    val id: String,
    val billId: String = "", // Nuevo campo
    val clientName: String = "",
    val selectedRim: RimPricing? = null,
    val patioServiceWheels: Int = 0,
    val mountServiceWheels: Int = 0,
    val balanceDiagnosisWheels: Int = 0,
    val grammage: Int = 0,
    val fixedServiceQuantities: Map<String, Int> = emptyMap(),
    val totalUSD: Double = 0.0,
    val addedValueCUP: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)

class MainViewModel : ViewModel() {

    private val _clients = MutableStateFlow<List<ClientJob>>(emptyList())
    val clients: StateFlow<List<ClientJob>> = _clients.asStateFlow()

    private val _historicalClients = MutableStateFlow<List<ClientJob>>(emptyList())

    private val _activeClientId = MutableStateFlow<String?>(null)
    val activeClientId: StateFlow<String?> = _activeClientId.asStateFlow()

    private val _exchangeRate = MutableStateFlow(400.00)
    val exchangeRate: StateFlow<Double> = _exchangeRate.asStateFlow()

    private var clientCounter = 0

    // Función para generar ID único de factura
    private fun generateBillId(): String {
        val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        val currentDate = dateFormat.format(Date())
        clientCounter++
        return "PLP-$currentDate-${String.format("%04d", clientCounter)}"
    }

    fun addClient() {
        val newClientId = UUID.randomUUID().toString()
        val billId = generateBillId()
        val newClient = ClientJob(
            id = newClientId,
            billId = billId, // Asignar el ID de factura
            clientName = "Cliente $clientCounter"
        )

        _historicalClients.update { it + newClient }
        _clients.update { it + newClient }
        _activeClientId.value = newClient.id
    }

    fun removeClient(clientId: String) {
        val currentClients = _clients.value
        val clientIndex = currentClients.indexOfFirst { it.id == clientId }
        if (clientIndex == -1) return

        _clients.update { list -> list.filterNot { client -> client.id == clientId } }

        if (_activeClientId.value == clientId) {
            val updatedClients = _clients.value
            _activeClientId.value = if (updatedClients.isEmpty()) {
                null
            } else {
                val newActiveIndex = (clientIndex - 1).coerceAtLeast(0)
                updatedClients.getOrNull(newActiveIndex)?.id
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

    fun updateServiceQuantity(serviceType: ServiceType, quantity: Int) {
        val clientId = _activeClientId.value ?: return
        val nonNegativeQuantity = quantity.coerceAtLeast(0)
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
        val nonNegativeValue = valueInCUP.coerceAtLeast(0.0)
        updateClient(clientId) { client ->
            client.copy(addedValueCUP = nonNegativeValue)
        }
    }

    fun setExchangeRate(newRate: Double) {
        _exchangeRate.value = newRate.coerceAtLeast(0.0)
    }

    private fun updateClient(clientId: String, action: (ClientJob) -> ClientJob) {
        val updateAction = { client: ClientJob ->
            val updatedClient = action(client)
            updatedClient.copy(totalUSD = calculateTotalUSD(updatedClient))
        }

        _clients.update { currentClients ->
            currentClients.map { if (it.id == clientId) updateAction(it) else it }
        }
        _historicalClients.update { currentHistoricalClients ->
            currentHistoricalClients.map { if (it.id == clientId) updateAction(it) else it }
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

    fun formatCurrency(value: Double): String {
        val formatter = DecimalFormat("#,##0.00")
        return formatter.format(value)
    }

    fun generateBillDetails(client: ClientJob, exchangeRate: Double): String {
        val details = StringBuilder()
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        val billDate = dateFormat.format(Date(client.timestamp))

        val clientName = client.clientName.ifEmpty { "N/A" }
        details.appendLine("Lic: S004082609".center(64))
        details.appendLine("NIT: 69052421243".center(64))
        details.appendLine("-".repeat(64))
        details.appendLine("Factura No: ${client.billId}".center(46)) // ID de factura agregado
        details.appendLine("Cliente: $clientName".center(64))
        details.appendLine("Fecha: $billDate".center(50))
        details.appendLine("-".repeat(64))

        client.selectedRim?.let { rim ->
            details.appendLine("RIN Seleccionado: ${rim.range} (${rim.group.toString()})")
            details.appendLine()
            details.appendLine("Servicios:")
            if (client.patioServiceWheels > 0) {
                val total = client.patioServiceWheels * rim.patioServicePrice
                details.appendLine("- Servicio de Patio: ${client.patioServiceWheels} x $${formatCurrency(rim.patioServicePrice)} = $${formatCurrency(total)}")
            }
            if (client.mountServiceWheels > 0) {
                val total = client.mountServiceWheels * rim.mountPrice
                details.appendLine("- Desmonte/Monte Neumático: ${client.mountServiceWheels} x $${formatCurrency(rim.mountPrice)} = $${formatCurrency(total)}")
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
            details.appendLine("- Valor Agregado: ${formatCurrency(client.addedValueCUP)} CUP")
        }

        details.appendLine("-".repeat(64))
        details.appendLine("Total: $${formatCurrency(client.totalUSD)} USD")
        details.appendLine("Tasa de Cambio: 1 USD = ${formatCurrency(exchangeRate)} CUP")
        details.appendLine("Total: $${formatCurrency(client.totalUSD * exchangeRate)} CUP")
        details.appendLine("-".repeat(64))
        details.appendLine()
        details.appendLine()
        details.appendLine("            Firma:_______________________")

        return details.toString()
    }

    fun generateClientRegistryCsv(): String {
        val csvBuilder = StringBuilder()
        val dateFormat = SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault())
        csvBuilder.appendLine("ID Factura,Cliente,Fecha,RIN,Grupo RIN,Servicio de Patio,Desmonte/Monte,Balanceo,Gramaje,Reparaciones,Valor Agregado CUP,Total USD,Total CUP,Tasa Cambio")

        // Variables para los totales
        var totalPatioService = 0
        var totalMountService = 0
        var totalBalanceService = 0
        var totalGrammage = 0
        var totalAddedValueCUP = 0.0
        var totalUSD = 0.0
        var totalCUP = 0.0

        // Mapa para contar totales de reparaciones por tipo
        val repairTotals = mutableMapOf<String, Int>()

        _historicalClients.value.forEach { client ->
            val dateStr = dateFormat.format(Date(client.timestamp))
            val rimRange = client.selectedRim?.range ?: "N/A"
            val rimGroup = client.selectedRim?.group?.toString() ?: "N/A"

            // CAMBIO PRINCIPAL: Consolidar todas las reparaciones en una sola string
            val fixedServicesStr = if (client.fixedServiceQuantities.any { it.value > 0 }) {
                client.fixedServiceQuantities
                    .filter { it.value > 0 }
                    .map { "${it.key}: ${it.value}" }
                    .joinToString("; ")
            } else {
                "N/A"
            }

            val clientTotalCUP = client.totalUSD * _exchangeRate.value

            // Acumular totales básicos
            totalPatioService += client.patioServiceWheels
            totalMountService += client.mountServiceWheels
            totalBalanceService += client.balanceDiagnosisWheels
            totalGrammage += client.grammage
            totalAddedValueCUP += client.addedValueCUP
            totalUSD += client.totalUSD
            totalCUP += clientTotalCUP

            // Acumular totales de reparaciones
            client.fixedServiceQuantities.forEach { (serviceName, quantity) ->
                if (quantity > 0) {
                    repairTotals[serviceName] = (repairTotals[serviceName] ?: 0) + quantity
                }
            }

            // IMPORTANTE: Mantener exactamente 14 columnas
            csvBuilder.appendLine(
                listOf(
                    escapeCSVField(client.billId),                    // 1
                    escapeCSVField(client.clientName.ifEmpty { "Sin Nombre" }), // 2
                    dateStr,                                          // 3
                    rimRange,                                         // 4
                    rimGroup,                                         // 5
                    client.patioServiceWheels,                        // 6
                    client.mountServiceWheels,                        // 7
                    client.balanceDiagnosisWheels,                    // 8
                    client.grammage,                                  // 9
                    escapeCSVField(fixedServicesStr),                 // 10 - TODAS las reparaciones aquí
                    formatCurrencyForCSV(client.addedValueCUP),       // 11
                    formatCurrencyForCSV(client.totalUSD),            // 12
                    formatCurrencyForCSV(clientTotalCUP),             // 13
                    formatCurrencyForCSV(_exchangeRate.value)         // 14
                ).joinToString(",")
            )
        }

        // Agregar línea de separación
        csvBuilder.appendLine(",,,,,,,,,,,,,")

        // Crear string de totales de reparaciones
        val repairTotalsStr = if (repairTotals.isNotEmpty()) {
            repairTotals.map { "${it.key}: ${it.value}" }.joinToString("; ")
        } else {
            "0"
        }

        // Agregar fila de totales - EXACTAMENTE 14 columnas
        csvBuilder.appendLine(
            listOf(
                "",                                    // 1 - ID Factura
                "TOTALES",                            // 2 - Cliente
                "",                                   // 3 - Fecha
                "",                                   // 4 - RIN
                "",                                   // 5 - Grupo RIN
                totalPatioService,                    // 6 - Total Servicio de Patio
                totalMountService,                    // 7 - Total Desmonte/Monte
                totalBalanceService,                  // 8 - Total Balanceo
                totalGrammage,                        // 9 - Total Gramaje
                escapeCSVField(repairTotalsStr),      // 10 - Total Reparaciones
                formatCurrencyForCSV(totalAddedValueCUP), // 11 - Total Valor Agregado CUP
                formatCurrencyForCSV(totalUSD),       // 12 - Total USD
                formatCurrencyForCSV(totalCUP),       // 13 - Total CUP
                ""                                    // 14 - Tasa Cambio (vacío en totales)
            ).joinToString(",")
        )

        return csvBuilder.toString()
    }

    fun generateBillHtmlRepresentation(client: ClientJob, exchangeRate: Double, ownerSignatureImageDrawableName: String): String {
        val html = StringBuilder()
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        val billDate = dateFormat.format(Date(client.timestamp))
        val clientName = client.clientName.ifEmpty { "N/A" }

        html.appendLine("<!DOCTYPE html><html><head>")
        html.appendLine("<meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
        html.appendLine("<style>")
        html.appendLine("body{font-family:sans-serif;margin:0;padding:10px;background:#fff;}")
        // Eliminamos el border del container y lo ponemos en elementos internos
        html.appendLine(".container{padding:20px;max-width:800px;margin:0 auto;background:#fff;}")
        html.appendLine(".bordered-section{border:2px solid #000;padding:15px;margin:10px 0;}")
        html.appendLine(".header,.footer{text-align:center;}")
        html.appendLine(".header h2{margin:5px 0;font-size:24px;}")
        html.appendLine(".header p{margin:3px 0;}")
        html.appendLine(".section-title{font-weight:bold;margin-top:15px;margin-bottom:8px;font-size:16px;}")
        html.appendLine(".services-table{width:100%;border-collapse:collapse;margin:10px 0;}")
        html.appendLine(".services-table th,.services-table td{border:1px solid #333;padding:8px;text-align:left;}")
        html.appendLine(".services-table th{background-color:#f0f0f0;font-weight:bold;}")
        html.appendLine(".totals-table{width:100%;border-collapse:collapse;margin:15px 0;}")
        html.appendLine(".totals-table td{border:1px solid #333;padding:10px;font-weight:bold;}")
        html.appendLine(".signature-area{margin-top:30px;text-align:center;}")
        html.appendLine(".signature-area img{max-width:200px;max-height:80px;display:block;margin:0 auto 10px auto;}")
        html.appendLine(".signature-line{margin-top:10px;}")
        html.appendLine(".thank-you{text-align:center;margin:20px 0;}")
        html.appendLine(".thank-you .message{font-style:italic;color:#666;margin-bottom:5px;}")
        html.appendLine(".thank-you .comeback{font-weight:bold;color:#000;}")
        html.appendLine("hr{border:1px solid #000;margin:15px 0;}")
        // Responsive design para tablas
        html.appendLine("@media (max-width: 600px) {")
        html.appendLine(".services-table, .totals-table {font-size: 12px;}")
        html.appendLine(".services-table th, .services-table td, .totals-table td {padding: 6px;}")
        html.appendLine("}")
        html.appendLine("</style>")
        html.appendLine("<title>Comprobante</title></head><body>")
        html.appendLine("<div class=\"container\">")

        // Cada sección importante va en un div con borde
        html.appendLine("<div class=\"bordered-section\">")
        // Header
        html.appendLine("<div class=\"header\">")
        html.appendLine("<h2>Ponchera Los Pérez</h2>")
        html.appendLine("<p>Lic: S004082609</p>")
        html.appendLine("<p>NIT: 69052421243</p>")
        html.appendLine("<hr>")
        html.appendLine("<p><strong>Factura No:</strong> ${escapeHtml(client.billId)}</p>")
        html.appendLine("<p><strong>Cliente:</strong> ${escapeHtml(clientName)}</p>")
        html.appendLine("<p><strong>Fecha:</strong> $billDate</p>")
        html.appendLine("</div>")
        html.appendLine("</div>")

        // RIN Selected
        client.selectedRim?.let { rim ->
            html.appendLine("<div class=\"section-title\">RIN Seleccionado:</div>")
            html.appendLine("<p>${escapeHtml(rim.range)} (${escapeHtml(rim.group.toString())})</p>")
        }

        // Services Table (resto del código igual...)
        val hasServices = client.patioServiceWheels > 0 || client.mountServiceWheels > 0 || client.balanceDiagnosisWheels > 0
        val hasGrammage = client.grammage > 0
        val hasFixedServices = client.fixedServiceQuantities.any { it.value > 0 }

        if (hasServices || hasGrammage || hasFixedServices) {
            html.appendLine("<div class=\"section-title\">Servicios Realizados:</div>")
            html.appendLine("<table class=\"services-table\">")
            html.appendLine("<tr><th>Descripción</th><th>Cantidad</th><th>Precio Unitario</th><th>Total</th></tr>")

            // RIN Services
            if (hasServices && client.selectedRim != null) {
                if (client.patioServiceWheels > 0) {
                    val total = client.patioServiceWheels * client.selectedRim.patioServicePrice
                    html.appendLine("<tr><td>Servicio de Patio</td><td>${client.patioServiceWheels}</td><td>$${formatCurrency(client.selectedRim.patioServicePrice)}</td><td>$${formatCurrency(total)}</td></tr>")
                }
                if (client.mountServiceWheels > 0) {
                    val total = client.mountServiceWheels * client.selectedRim.mountPrice
                    html.appendLine("<tr><td>Desmonte/Monte Neumático</td><td>${client.mountServiceWheels}</td><td>$${formatCurrency(client.selectedRim.mountPrice)}</td><td>$${formatCurrency(total)}</td></tr>")
                }
                if (client.balanceDiagnosisWheels > 0) {
                    val total = client.balanceDiagnosisWheels * client.selectedRim.balanceDiagnosisPrice
                    html.appendLine("<tr><td>Balanceo</td><td>${client.balanceDiagnosisWheels}</td><td>$${formatCurrency(client.selectedRim.balanceDiagnosisPrice)}</td><td>$${formatCurrency(total)}</td></tr>")
                }
            }

            // Grammage
            if (hasGrammage) {
                val gramSections = ceil(client.grammage.toDouble() / PriceRepository.GRAMS_PER_SECTION).toInt()
                val totalGrammageCost = gramSections * PriceRepository.PRICE_PER_GRAM_SECTION
                html.appendLine("<tr><td>Gramaje (${client.grammage}g - ${gramSections} secciones)</td><td>${gramSections}</td><td>$${formatCurrency(PriceRepository.PRICE_PER_GRAM_SECTION)}</td><td>$${formatCurrency(totalGrammageCost)}</td></tr>")
            }

            // Fixed Services
            if (hasFixedServices) {
                client.fixedServiceQuantities.forEach { (serviceName, quantity) ->
                    if (quantity > 0) {
                        PriceRepository.fixedServices.find { it.name == serviceName }?.let { service ->
                            val total = quantity * service.price
                            html.appendLine("<tr><td>${escapeHtml(service.name)}</td><td>$quantity</td><td>$${formatCurrency(service.price)}</td><td>$${formatCurrency(total)}</td></tr>")
                        }
                    }
                }
            }

            html.appendLine("</table>")
        }

        // Added Value
        if (client.addedValueCUP > 0) {
            html.appendLine("<div class=\"section-title\">Otros Cargos:</div>")
            html.appendLine("<table class=\"services-table\">")
            html.appendLine("<tr><th>Descripción</th><th colspan=\"3\">Valor</th></tr>")
            html.appendLine("<tr><td>Valor Agregado</td><td colspan=\"3\">${formatCurrency(client.addedValueCUP)} CUP</td></tr>")
            html.appendLine("</table>")
        }

        // Payment Summary en sección con borde
        html.appendLine("<div class=\"bordered-section\">")
        html.appendLine("<div class=\"section-title\">Resumen de Pago:</div>")
        html.appendLine("<table class=\"totals-table\">")
        html.appendLine("<tr><td>Total USD:</td><td>$${formatCurrency(client.totalUSD)}</td></tr>")
        html.appendLine("<tr><td>Tasa de Cambio (1 USD):</td><td>${formatCurrency(exchangeRate)} CUP</td></tr>")
        html.appendLine("<tr><td>Total Equivalente CUP:</td><td>$${formatCurrency(client.totalUSD * exchangeRate)}</td></tr>")
        html.appendLine("</table>")
        html.appendLine("</div>")

        // Thank you message
        html.appendLine("<div class=\"thank-you\">")
        html.appendLine("<p class=\"message\">Gracias por elegirnos y confiar en nuestros servicios</p>")
        html.appendLine("<p class=\"comeback\">¡Vuelva pronto!</p>")
        html.appendLine("</div>")

        // Signatures
        html.appendLine("<div class=\"signature-area\">")
        html.appendLine("<img src=\"file:///android_res/drawable/${ownerSignatureImageDrawableName}.png\" alt=\"Firma Propietario\">")
        html.appendLine("<div class=\"signature-line\">Firma Propietario</div>")
        html.appendLine("</div>")

        html.appendLine("<div class=\"signature-area\" style=\"margin-top: 40px;\">")
        html.appendLine("<div class=\"signature-line\">_______________________</div>")
        html.appendLine("<div class=\"signature-line\">Firma Cliente</div>")
        html.appendLine("</div>")

        html.appendLine("</div></body></html>")

        return html.toString()
    }

    // NUEVA FUNCIÓN para generar el texto compartible del HTML
    fun generateShareableHtmlText(client: ClientJob, exchangeRate: Double): String {
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        val billDate = dateFormat.format(Date(client.timestamp))
        val clientName = client.clientName.ifEmpty { "Sin Nombre" }

        val text = StringBuilder()
        text.appendLine("                  PONCHERA LOS PÉREZ")
        text.appendLine("                  Comprobante de Pago")
        text.appendLine("                 Lic: S004082609")
        text.appendLine("                 NIT: 69052421243")
        text.appendLine("═".repeat(50))
        text.appendLine("Factura No: ${client.billId}") // ID agregado
        text.appendLine("Cliente: $clientName")
        text.appendLine("Fecha: $billDate")
        text.appendLine("═".repeat(50))

        client.selectedRim?.let { rim ->
            text.appendLine("RIN: ${rim.range} (${rim.group})")
            text.appendLine()

            if (client.patioServiceWheels > 0) {
                val total = client.patioServiceWheels * rim.patioServicePrice
                text.appendLine("Servicio de Patio: ${client.patioServiceWheels} x $${formatCurrency(rim.patioServicePrice)} = $${formatCurrency(total)}")
            }
            if (client.mountServiceWheels > 0) {
                val total = client.mountServiceWheels * rim.mountPrice
                text.appendLine("Desmonte/Monte: ${client.mountServiceWheels} x $${formatCurrency(rim.mountPrice)} = $${formatCurrency(total)}")
            }
            if (client.balanceDiagnosisWheels > 0) {
                val total = client.balanceDiagnosisWheels * rim.balanceDiagnosisPrice
                text.appendLine("Balanceo: ${client.balanceDiagnosisWheels} x $${formatCurrency(rim.balanceDiagnosisPrice)} = $${formatCurrency(total)}")
            }
        }

        if (client.grammage > 0) {
            val gramSections = ceil(client.grammage.toDouble() / PriceRepository.GRAMS_PER_SECTION).toInt()
            val totalCost = gramSections * PriceRepository.PRICE_PER_GRAM_SECTION
            text.appendLine("Gramaje: ${client.grammage}g (${gramSections} sec.) = $${formatCurrency(totalCost)}")
        }

        client.fixedServiceQuantities.forEach { (serviceName, quantity) ->
            if (quantity > 0) {
                PriceRepository.fixedServices.find { it.name == serviceName }?.let { service ->
                    val total = quantity * service.price
                    text.appendLine("${service.name}: $quantity x $${formatCurrency(service.price)} = $${formatCurrency(total)}")
                }
            }
        }

        if (client.addedValueCUP > 0) {
            text.appendLine("Valor Agregado: ${formatCurrency(client.addedValueCUP)} CUP")
        }

        text.appendLine("═".repeat(50))
        text.appendLine("TOTAL: $${formatCurrency(client.totalUSD)} USD")
        text.appendLine("Tasa: 1 USD = ${formatCurrency(exchangeRate)} CUP")
        text.appendLine("TOTAL: ${formatCurrency(client.totalUSD * exchangeRate)} CUP")
        text.appendLine("═".repeat(50))
        text.appendLine()
        text.appendLine("   Gracias por elegirnos y confiar en")
        text.appendLine("           nuestros servicios")
        text.appendLine("            ¡Vuelva pronto!")

        return text.toString()
    }

    private fun escapeHtml(text: String): String {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
    }

    private fun formatCurrencyForCSV(value: Double): String {
        return DecimalFormat("#0.00", DecimalFormatSymbols(Locale.US)).format(value)
    }

    private fun escapeCSVField(field: String): String {
        return if (field.contains(";") || field.contains("\"") || field.contains("\n")) {
            "\"${field.replace("\"", "\"\"")}\""
        } else {
            field
        }
    }

    private fun String.center(width: Int, padChar: Char = ' '): String {
        if (this.length >= width) {
            return this
        }
        val padding = width - this.length
        val leftPadding = padding / 2
        val rightPadding = padding - leftPadding
        return padChar.toString().repeat(leftPadding) + this + padChar.toString().repeat(rightPadding)
    }

    // Función para generar un HTML completo para guardar como archivo
    fun generateStandaloneHtmlBill(client: ClientJob, exchangeRate: Double): String {
        return generateBillHtmlRepresentation(client, exchangeRate, "owner_signature")
    }

    // Función para generar un PDF representado como HTML (más completo)
    fun generatePdfReadyHtml(client: ClientJob, exchangeRate: Double): String {
        val html = StringBuilder()
        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        val billDate = dateFormat.format(Date(client.timestamp))
        val clientName = client.clientName.ifEmpty { "N/A" }

        html.appendLine("<!DOCTYPE html><html><head>")
        html.appendLine("<meta charset=\"UTF-8\">")
        html.appendLine("<title>Comprobante_${client.billId}</title>")
        html.appendLine("<style>")
        html.appendLine("@media print { @page { margin: 0.5in; } }")
        html.appendLine("body{font-family:Arial,sans-serif;margin:20px;background:#fff;}")
        html.appendLine(".container{max-width:800px;margin:0 auto;border:2px solid #000;padding:20px;}")
        html.appendLine(".header{text-align:center;margin-bottom:20px;}")
        html.appendLine(".header h1{margin:10px 0;color:#000;}")
        html.appendLine(".header p{margin:5px 0;color:#333;}")
        html.appendLine(".section{margin:15px 0;}")
        html.appendLine(".section-title{font-weight:bold;font-size:16px;margin-bottom:10px;border-bottom:1px solid #ccc;}")
        html.appendLine("table{width:100%;border-collapse:collapse;margin:10px 0;}")
        html.appendLine("th,td{border:1px solid #333;padding:8px;text-align:left;}")
        html.appendLine("th{background-color:#f5f5f5;font-weight:bold;}")
        html.appendLine(".totals{background-color:#f9f9f9;font-weight:bold;}")
        html.appendLine(".signature-section{margin-top:40px;text-align:center;}")
        html.appendLine(".thank-you{text-align:center;margin:30px 0;}")
        html.appendLine(".qr-code{margin:20px auto;text-align:center;}")
        html.appendLine("hr{border:1px solid #000;margin:20px 0;}")
        html.appendLine("</style>")
        html.appendLine("</head><body>")

        html.appendLine("<div class=\"container\">")

        // Header con información del negocio
        html.appendLine("<div class=\"header\">")
        html.appendLine("<h1>Ponchera Los Pérez</h1>")
        html.appendLine("<p><strong>Licencia:</strong> S004082609 | <strong>NIT:</strong> 69052421243</p>")
        html.appendLine("<hr>")
        html.appendLine("<h2>COMPROBANTE DE PAGO</h2>")
        html.appendLine("<p><strong>Factura No:</strong> ${escapeHtml(client.billId)}</p>")
        html.appendLine("<p><strong>Cliente:</strong> ${escapeHtml(clientName)}</p>")
        html.appendLine("<p><strong>Fecha:</strong> $billDate</p>")
        html.appendLine("</div>")

        // Resto del contenido igual que antes...

        // Información de contacto y QR al final
        html.appendLine("<div class=\"qr-code\">")
        html.appendLine("<p><small>Código QR para verificación:</small></p>")
        html.appendLine("<p><small>Factura ID: ${client.billId}</small></p>")
        html.appendLine("</div>")

        html.appendLine("<div class=\"thank-you\">")
        html.appendLine("<p><em>Gracias por elegirnos y confiar en nuestros servicios</em></p>")
        html.appendLine("<p><strong>¡Vuelva pronto!</strong></p>")
        html.appendLine("</div>")

        html.appendLine("</div></body></html>")
        return html.toString()
    }
}

sealed class ServiceType {
    object Patio : ServiceType()
    object Mount : ServiceType()
    object BalanceDiagnosis : ServiceType()
    object Grammage : ServiceType()
    data class Fixed(val name: String) : ServiceType()
}
