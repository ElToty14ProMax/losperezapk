package com.example.poncheralosperez.ui.screens

// Imports añadidos para las nuevas funcionalidades
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.example.poncheralosperez.R
import androidx.compose.foundation.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.poncheralosperez.data.PriceRepository
import com.example.poncheralosperez.ui.screens.getImageAsBase64
import com.example.poncheralosperez.viewmodels.ClientJob
import com.example.poncheralosperez.viewmodels.MainViewModel
import com.example.poncheralosperez.viewmodels.ServiceType
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(modifier: Modifier = Modifier, mainViewModel: MainViewModel = viewModel()) {
    val clients by mainViewModel.clients.collectAsState()
    val activeClientId by mainViewModel.activeClientId.collectAsState()
    val exchangeRate by mainViewModel.exchangeRate.collectAsState()

    var showDeleteConfirmationDialog by remember { mutableStateOf(false) }
    var clientPendingDeletionId by remember { mutableStateOf<String?>(null) }

    var showHtmlSignatureBillDialog by remember { mutableStateOf(false) }
    var htmlBillContent by remember { mutableStateOf("") }
    var clientForHtmlSignatureBill by remember { mutableStateOf<ClientJob?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        uri?.let {
            scope.launch {
                try {
                    val csvData = mainViewModel.generateClientRegistryCsv()
                    writeCsvToFile(context, it, csvData)
                } catch (e: Exception) {
                    // Manejar error
                }
            }
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.Black,
        unfocusedTextColor = Color.Black,
        cursorColor = Color.Black,
        focusedBorderColor = Color.Black,
        unfocusedBorderColor = Color.Black,
        focusedLabelColor = Color.Black,
        unfocusedLabelColor = Color.Black
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { mainViewModel.addClient() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                    modifier = Modifier.height(64.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Añadir Cliente")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Añadir Cliente")
                }

                IconButton(
                    onClick = {
                        val timestamp = System.currentTimeMillis()
                        createDocumentLauncher.launch("Resumen_$timestamp.csv")
                    },
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        Icons.Filled.FileDownload,
                        contentDescription = "Exportar CSV",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            var rateInput by remember { mutableStateOf(TextFieldValue(exchangeRate.toString())) }

            val focusManager = LocalFocusManager.current
            OutlinedTextField(
                value = rateInput,
                onValueChange = {
                    rateInput = it
                    val sanitizedText = it.text.replace(',', '.')
                    val newRateValue = sanitizedText.toDoubleOrNull()
                    if (newRateValue != null) {
                        mainViewModel.setExchangeRate(newRateValue)
                    } else if (it.text.isEmpty()) {
                        mainViewModel.setExchangeRate(0.0)
                    }
                },
                label = { Text("CUPxUSD") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.width(110.dp)
                    .onFocusChanged { focusState ->
                        if (!focusState.isFocused && rateInput.text.isEmpty()) {
                            mainViewModel.setExchangeRate(0.0)
                            rateInput = TextFieldValue("0")
                        }
                    },
                colors = textFieldColors
            )
        }

        if (clients.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(clients, key = { it.id }) { client ->
                    TabButton(
                        text = client.clientName.ifEmpty { "Cliente ${clients.indexOf(client) + 1}" },
                        isSelected = client.id == activeClientId,
                        onClick = { mainViewModel.setActiveClient(client.id) },
                        onClose = {
                            clientPendingDeletionId = client.id
                            showDeleteConfirmationDialog = true
                        }
                    )
                }
            }
        }

        val activeClient = clients.find { it.id == activeClientId }
        if (activeClient != null) {
            ClientCard(
                client = activeClient,
                viewModel = mainViewModel,
                exchangeRate = exchangeRate,
                textFieldColors = textFieldColors,
                onShowHtmlBill = { clientJob: ClientJob ->
                    clientForHtmlSignatureBill = clientJob
                    htmlBillContent = mainViewModel.generateBillHtmlRepresentation(clientJob, exchangeRate, "owner_signature")
                    showHtmlSignatureBillDialog = true
                }
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Añada un cliente para trabajar")
            }
        }
    }

    if (showDeleteConfirmationDialog) {
        AlertDialog(
            onDismissRequest = {
                showDeleteConfirmationDialog = false
                clientPendingDeletionId = null
            },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Estás seguro de que deseas eliminar a este cliente?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        clientPendingDeletionId?.let { mainViewModel.removeClient(it) }
                        showDeleteConfirmationDialog = false
                        clientPendingDeletionId = null
                    }
                ) {
                    Text("Eliminar", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmationDialog = false
                        clientPendingDeletionId = null
                    }
                ) {
                    Text("Cancelar", color = Color.Black)
                }
            },
            containerColor = Color.White
        )
    }

    if (showHtmlSignatureBillDialog && clientForHtmlSignatureBill != null) {
        HtmlBillDialog(
            htmlContent = htmlBillContent,
            client = clientForHtmlSignatureBill!!,
            viewModel = mainViewModel,
            exchangeRate = exchangeRate,
            onDismiss = { showHtmlSignatureBillDialog = false }
        )
    }
}

@Composable
fun HtmlBillDialog(
    htmlContent: String,
    client: ClientJob,
    viewModel: MainViewModel,
    exchangeRate: Double,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Launcher para guardar HTML
    val saveHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri: Uri? ->
        uri?.let {
            scope.launch {
                try {
                    // Obtener la imagen como Base64 (ajusta el recurso según sea necesario)
                    val imageBase64 = getImageAsBase64(context, R.drawable.owner_signature) // Asegúrate de que el nombre sea correcto
                    // Estructurar el HTML
                    val htmlToSave = """
                        <html>
                        <head>
                            <title>Comprobante</title>
                        </head>
                        <body>
                            <img src="data:image/png;base64,$imageBase64" />
                            $htmlContent
                        </body>
                        </html>
                    """
                    saveHtmlToFile(context, it, htmlToSave)
                } catch (e: Exception) {
                    // Manejar error
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxHeight(0.9f).fillMaxWidth(0.95f),
        title = {
            Text(
                text = "Comprobante con Firma",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                AndroidView(
                    factory = { context ->
                        WebView(context).apply {
                            settings.apply {
                                allowFileAccess = true
                                javaScriptEnabled = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                setSupportZoom(true)
                                scrollBarStyle = android.view.View.SCROLLBARS_OUTSIDE_OVERLAY
                            }
                        }
                    },
                    update = { webView ->
                        webView.loadDataWithBaseURL("file:///android_res/drawable/", htmlContent, "text/html", "UTF-8", null)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Button(
                            onClick = {
                                val shareableText = viewModel.generateShareableHtmlText(client, exchangeRate)
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, shareableText)
                                    type = "text/plain"
                                }
                                val shareIntent = Intent.createChooser(sendIntent, "Compartir Comprobante")
                                context.startActivity(shareIntent)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Enviar")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Enviar")
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = {
                                val fileName = "Comprobante_${client.billId}.html"
                                saveHtmlLauncher.launch(fileName)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Guardar")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guardar")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth(0.5f)
                        ) {
                            Text("Cerrar")
                        }
                    }
                }
            }
        },
        confirmButton = { },
        containerColor = Color.White
    )
}

// Función auxiliar para convertir imagen a Base64
fun getImageAsBase64(context: Context, resourceId: Int): String {
    val bitmap = BitmapFactory.decodeResource(context.resources, resourceId)
    val byteArrayOutputStream = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream)
    val byteArray = byteArrayOutputStream.toByteArray()
    return android.util.Base64.encodeToString(byteArray, android.util.Base64.DEFAULT)
}

// Función auxiliar para guardar HTML
private fun saveHtmlToFile(context: Context, uri: Uri, htmlContent: String) {
    try {
        context.contentResolver.openOutputStream(uri)?.use { outputStream ->
            OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                writer.write(htmlContent)
            }
        }
    } catch (e: Exception) {
        throw e
    }
}

@Composable
fun TabButton(text: String, isSelected: Boolean, onClick: () -> Unit, onClose: () -> Unit) {
    val unselectedContainerColor = Color(0xFF943E02)
    val unselectedContentColor = Color.White

    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) Color.White else unselectedContainerColor,
            contentColor = if (isSelected) Color.Black else unselectedContentColor
        ),
        elevation = if (isSelected) ButtonDefaults.buttonElevation(defaultElevation = 4.dp) else ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        border = if (isSelected) ButtonDefaults.outlinedButtonBorder else null
    ) {
        Text(text)
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = onClose, modifier = Modifier.size(20.dp)) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Cerrar Cliente",
                tint = if (isSelected) Color.Black else unselectedContentColor
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientCard(
    client: ClientJob,
    viewModel: MainViewModel,
    exchangeRate: Double,
    textFieldColors: TextFieldColors,
    onShowHtmlBill: (ClientJob) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    var showDetailsDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = client.clientName,
                    onValueChange = { viewModel.updateClientName(client.id, it) },
                    label = { Text("Nombre del Cliente") },
                    modifier = Modifier.weight(1f),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    colors = textFieldColors
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }
            ) {
                OutlinedTextField(
                    value = client.selectedRim?.let { "${it.range} (${it.group.toString()})" } ?: "Seleccionar RIN",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Tipo de RIN") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    colors = textFieldColors
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.background(Color.White)
                ) {
                    PriceRepository.rimPrices.forEach { rim ->
                        DropdownMenuItem(
                            text = { Text("${rim.range} (${rim.group.toString()})", color = Color.Black) },
                            onClick = {
                                viewModel.selectRim(client.id, rim)
                                expanded = false
                            }
                        )
                    }
                }
            }

            if (client.selectedRim != null) {
                Spacer(modifier = Modifier.height(16.dp))
                ServiceNumericInput(
                    label = "Servicio de Patio (Desmonte  y Monte de Ruedas)",
                    value = client.patioServiceWheels,
                    onValueChange = { viewModel.updateServiceQuantity(ServiceType.Patio, it) },
                    textFieldColors = textFieldColors
                )
                ServiceNumericInput(
                    label = "Desmonte y Monte de Neumático del RIN",
                    value = client.mountServiceWheels,
                    onValueChange = { viewModel.updateServiceQuantity(ServiceType.Mount, it) },
                    textFieldColors = textFieldColors
                )
                ServiceNumericInput(
                    label = "Balanceo",
                    value = client.balanceDiagnosisWheels,
                    onValueChange = { viewModel.updateServiceQuantity(ServiceType.BalanceDiagnosis, it) },
                    textFieldColors = textFieldColors
                )
                ServiceNumericInput(
                    label = "Gramaje Total (gramos)",
                    value = client.grammage,
                    onValueChange = { viewModel.updateServiceQuantity(ServiceType.Grammage, it) },
                    textFieldColors = textFieldColors
                )

                PriceRepository.fixedServices.forEach { service ->
                    ServiceNumericInput(
                        label = service.name,
                        value = client.fixedServiceQuantities[service.name] ?: 0,
                        onValueChange = { viewModel.updateServiceQuantity(ServiceType.Fixed(service.name), it) },
                        textFieldColors = textFieldColors
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Added Value Input
                var addedValueText by remember(client.id) { mutableStateOf(client.addedValueCUP.toInt().toString()) }
                var isFocused by remember { mutableStateOf(false) }

                LaunchedEffect(client.addedValueCUP) {
                    if (!isFocused) {
                        val valueAsInt = client.addedValueCUP.toInt()
                        addedValueText = if (client.addedValueCUP == valueAsInt.toDouble()) {
                            valueAsInt.toString()
                        } else {
                            client.addedValueCUP.toString()
                        }
                    }
                }

                OutlinedTextField(
                    value = addedValueText,
                    onValueChange = { newText ->
                        val filteredText = newText.filter { it.isDigit() }
                        addedValueText = if (filteredText.startsWith("0") && filteredText.length > 1) {
                            filteredText.substring(1)
                        } else {
                            filteredText
                        }

                        val numericValue = addedValueText.toDoubleOrNull() ?: 0.0
                        viewModel.updateAddedValue(client.id, numericValue)
                    },
                    label = { Text("Valor Agregado (CUP)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focusState ->
                            isFocused = focusState.isFocused
                            if (isFocused) {
                                if (addedValueText == "0") {
                                    addedValueText = ""
                                }
                            } else {
                                if (addedValueText.isEmpty()) {
                                    addedValueText = "0"
                                    viewModel.updateAddedValue(client.id, 0.0)
                                }
                            }
                        },
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    colors = textFieldColors
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            val totalCUP = client.totalUSD * exchangeRate

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Total: ${viewModel.formatCurrency(client.totalUSD)} USD",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Start
                )
                Text(
                    text = "Total: ${viewModel.formatCurrency(totalCUP)} CUP",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Start
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { showDetailsDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray, contentColor = Color.White)
            ) {
                Icon(Icons.Filled.Description, contentDescription = "Icono Detalles de Pago")
                Spacer(Modifier.width(8.dp))
                Text("Comprobante de Pago")
            }

            Spacer(modifier = Modifier.height(8.dp))

            /*Button(
                onClick = { onShowHtmlBill(client) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White)
            ) {
                Icon(Icons.Filled.Share, contentDescription = "Icono Detalles con Firma")
                Spacer(Modifier.width(8.dp))
                Text("Mostrar Comprobante con Firma")
            }*/

            if (showDetailsDialog) {
                val billDetails = viewModel.generateBillDetails(client, exchangeRate)
                val context = LocalContext.current
                var showQrDialog by remember { mutableStateOf(false) }

                AlertDialog(
                    onDismissRequest = { showDetailsDialog = false },
                    title = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Ponchera Los Pérez",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.Black
                            )
                            Text(
                                text = "Comprobante de Pago",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.DarkGray
                            )
                        }
                    },
                    text = {
                        Column {
                            Divider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = Color.Gray
                            )
                            Box(
                                modifier = Modifier
                                    .heightIn(max = 350.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(billDetails, color = Color.Black)
                            }
                            Divider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = Color.Gray
                            )

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Gracias por elegirnos y confiar en nuestros servicios",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = "¡Vuelva pronto!",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.Black.copy(alpha = 0.7f)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                TextButton(
                                    onClick = {
                                        val header = "                   Ponchera Los Pérez\n                 Comprobante de Pago\n\n"
                                        val footer = "\n\nGracias por elegirnos y confiar en nuestros servicios\n                      ¡Vuelva pronto!"
                                        val textToShare = header + billDetails + footer

                                        val sendIntent: Intent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, textToShare)
                                            type = "text/plain"
                                        }
                                        val shareIntent = Intent.createChooser(sendIntent, "Compartir Factura Vía...")
                                        context.startActivity(shareIntent)
                                    }
                                ) {
                                    Text("Compartir", color = Color.Black)
                                }

                                TextButton(onClick = { showQrDialog = true }) {
                                    Text("Ver QR", color = Color.Black)
                                }

                                TextButton(onClick = { showDetailsDialog = false }) {
                                    Text("Cerrar", color = Color.Black)
                                }
                            }
                        }
                    },
                    confirmButton = { },
                    containerColor = Color.White
                )

                if (showQrDialog) {
                    val completeBillDetails = buildString {
                        append("                  Ponchera Los Perez\n")
                        append("                 Comprobante de Pago\n\n")
                        append(billDetails)
                        append("\n\nGracias por elegirnos y confiar en nuestros servicios\n")
                        append("                        ¡Vuelva pronto!")
                    }

                    val qrBitmap by remember(completeBillDetails) {
                        mutableStateOf(generateQrCodeBitmap(completeBillDetails))
                    }

                    AlertDialog(
                        onDismissRequest = { showQrDialog = false },
                        title = { Text("Escanear Código QR", color = Color.Black) },
                        text = {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                qrBitmap?.let {
                                    Image(
                                        bitmap = it.asImageBitmap(),
                                        contentDescription = "Código QR de la factura",
                                        modifier = Modifier.size(256.dp)
                                    )
                                } ?: Text("No se pudo generar el código QR.", color = Color.Red)
                            }
                        },
                        confirmButton = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                TextButton(onClick = { showQrDialog = false }) {
                                    Text("Cerrar", color = Color.Black)
                                }
                            }
                        },
                        containerColor = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun ServiceNumericInput(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    textFieldColors: TextFieldColors
) {
    var textFieldValue by remember(value) {
        mutableStateOf(TextFieldValue(value.toString(), selection = TextRange(value.toString().length)))
    }
    val focusManager = LocalFocusManager.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, modifier = Modifier.weight(1f))
        OutlinedTextField(
            value = textFieldValue,
            onValueChange = { currentTextFieldValue ->
                val newText = currentTextFieldValue.text
                if (newText.isEmpty()) {
                    textFieldValue = currentTextFieldValue
                    onValueChange(0)
                } else if (newText.toIntOrNull() != null) {
                    textFieldValue = currentTextFieldValue
                    onValueChange(newText.toInt())
                }
            },
            modifier = Modifier
                .width(100.dp)
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        if (textFieldValue.text == "0") {
                            textFieldValue = TextFieldValue("", selection = TextRange(0))
                        }
                    } else {
                        if (textFieldValue.text.isEmpty()) {
                            textFieldValue = TextFieldValue("0")
                        }
                        if (textFieldValue.text != value.toString()){
                            textFieldValue = TextFieldValue(value.toString(), selection = TextRange(value.toString().length))
                        }
                    }
                },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            colors = textFieldColors
        )
    }
}

fun generateQrCodeBitmap(text: String): Bitmap? {
    if (text.isBlank()) return null

    try {
        val writer = QRCodeWriter()
        val bitMatrix = writer.encode(text, BarcodeFormat.QR_CODE, 512, 512)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(x, y, if (bitMatrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        return bitmap
    } catch (e: Exception) {
        e.printStackTrace()
        return null
    }
}

private fun writeCsvToFile(context: Context, uri: Uri, csvData: String) {
    try {
        context.contentResolver.openOutputStream(uri)?.use { outputStream ->
            OutputStreamWriter(outputStream,Charsets.UTF_8).use { writer ->
                writer.write(csvData)
            }
        }
    } catch (e: Exception) {
        throw e
    }
}