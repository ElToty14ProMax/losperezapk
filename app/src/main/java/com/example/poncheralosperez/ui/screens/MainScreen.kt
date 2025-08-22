package com.example.poncheralosperez.ui.screens

// Imports añadidos para las nuevas funcionalidades
import android.content.Intent
import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.poncheralosperez.data.PriceRepository
import com.example.poncheralosperez.viewmodels.ClientJob
import com.example.poncheralosperez.viewmodels.MainViewModel
import com.example.poncheralosperez.viewmodels.ServiceType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(modifier: Modifier = Modifier, mainViewModel: MainViewModel = viewModel()) {
    val clients by mainViewModel.clients.collectAsState()
    val activeClientId by mainViewModel.activeClientId.collectAsState()
    val exchangeRate by mainViewModel.exchangeRate.collectAsState()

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
        // Top Bar: Add Client Button and Exchange Rate
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Button(
                onClick = { mainViewModel.addClient() },
                colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White),
                modifier = Modifier.height(64.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Añadir Cliente")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Añadir Cliente")
            }

            var rateInput by remember { mutableStateOf(TextFieldValue(exchangeRate.toString())) }
            var isEditing by remember { mutableStateOf(false) }

            val focusManager = LocalFocusManager.current
            OutlinedTextField(
                value = rateInput,
                onValueChange = {
                    rateInput = it
                    isEditing = true

                    val sanitizedText = it.text.replace(',', '.')
                    val newRateValue = sanitizedText.toDoubleOrNull()
                    if (newRateValue != null) {
                        mainViewModel.setExchangeRate(newRateValue)
                    } else if (it.text.isEmpty()) {
                        mainViewModel.setExchangeRate(0.0)
                    }
                },
                label = { Text("Tasa CUP x USD") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                singleLine = true,
                modifier = Modifier
                    .width(150.dp)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            isEditing = true
                            val currentText = rateInput.text
                            if (currentText == "0" || currentText == "0.0") {
                                rateInput = TextFieldValue("", selection = TextRange(0))
                            }
                        } else {
                            isEditing = false
                            if (rateInput.text.isEmpty()) {
                                mainViewModel.setExchangeRate(0.0)
                                rateInput = TextFieldValue("0")
                            } else {
                                val currentValue = rateInput.text.replace(',', '.').toDoubleOrNull() ?: 0.0
                                if (currentValue != exchangeRate) {
                                    rateInput = TextFieldValue(exchangeRate.toString())
                                }
                            }
                        }
                    },
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                colors = textFieldColors
            )
        }

        // Client Tabs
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
                        onClose = { mainViewModel.removeClient(client.id) }
                    )
                }
            }
        }

        // Client Content Area
        val activeClient = clients.find { it.id == activeClientId }
        if (activeClient != null) {
            ClientCard(client = activeClient, viewModel = mainViewModel, exchangeRate = exchangeRate, textFieldColors = textFieldColors)
        } else if (clients.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Añada un cliente para trabajar")
            }
        }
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
    textFieldColors: TextFieldColors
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
                    value = client.selectedRim?.let { "${it.range} (${it.group})" } ?: "Seleccionar RIN",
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
                            text = { Text("${rim.range} (${rim.group})", color = Color.Black) },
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
                    label = "Servicio de Patio (Desmonte  " +
                            "y Monte de Ruedas)",
                    value = client.patioServiceWheels,
                    onValueChange = { viewModel.updateServiceQuantity(client.id, ServiceType.Patio, it) },
                    textFieldColors = textFieldColors
                )
                ServiceNumericInput(
                    label = "Desmonte y Monte de Neumático del RIN",
                    value = client.mountServiceWheels,
                    onValueChange = { viewModel.updateServiceQuantity(client.id, ServiceType.Mount, it) },
                    textFieldColors = textFieldColors
                )
                ServiceNumericInput(
                    label = "Balanceo",
                    value = client.balanceDiagnosisWheels,
                    onValueChange = { viewModel.updateServiceQuantity(client.id, ServiceType.BalanceDiagnosis, it) },
                    textFieldColors = textFieldColors
                )
                ServiceNumericInput(
                    label = "Gramaje Total (gramos)",
                    value = client.grammage,
                    onValueChange = { viewModel.updateServiceQuantity(client.id, ServiceType.Grammage, it) },
                    textFieldColors = textFieldColors
                )

                PriceRepository.fixedServices.forEach { service ->
                    ServiceNumericInput(
                        label = service.name,
                        value = client.fixedServiceQuantities[service.name] ?: 0,
                        onValueChange = { viewModel.updateServiceQuantity(client.id, ServiceType.Fixed(service.name), it) },
                        textFieldColors = textFieldColors
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // --- INICIO DE LA LÓGICA CORREGIDA PARA "VALOR AGREGADO" ---
                var addedValueText by remember { mutableStateOf(client.addedValueCUP.toInt().toString()) }
                var isFocused by remember { mutableStateOf(false) }

                // Sincroniza el texto local con el ViewModel solo cuando no está en foco.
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
                        // Permite solo dígitos y un texto vacío
                        val filteredText = newText.filter { it.isDigit() }
                        // Evita que el usuario escriba "05", lo convierte a "5"
                        addedValueText = if (filteredText.startsWith("0") && filteredText.length > 1) {
                            filteredText.substring(1)
                        } else {
                            filteredText
                        }

                        // Actualiza el ViewModel con el valor numérico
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
                                // Al entrar al campo, si es "0", lo limpia para escribir.
                                if (addedValueText == "0") {
                                    addedValueText = ""
                                }
                            } else {
                                // Al salir del campo, si está vacío, lo pone en "0".
                                if (addedValueText.isEmpty()) {
                                    addedValueText = "0"
                                    viewModel.updateAddedValue(client.id, 0.0)
                                }
                            }
                        },
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    colors = textFieldColors
                )
                // --- FIN DE LA LÓGICA CORREGIDA ---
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
                colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White)
            ) {
                Icon(Icons.Filled.Description, contentDescription = "Icono Detalles de Pago")
                Spacer(Modifier.width(8.dp))
                Text("Mostrar Detalles de Pago")
            }

            // Reemplaza la sección del AlertDialog (desde "if (showDetailsDialog)" hasta el cierre del AlertDialog)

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
                            // Efecto "Marca de Agua" / Sello de la marca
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
                                    text = "Vuelva pronto!",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.Black.copy(alpha = 0.7f)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Botones centrados
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                TextButton(
                                    onClick = {
                                        // Generamos un texto plano para compartir
                                        val header = "               Ponchera Los Pérez\n              Comprobante de Pago\n\n"
                                        val footer = "\n\nGracias por elegirnos y confiar en nuestros servicios\n                   Vuelva pronto!"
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
                    confirmButton = { }, // Vacío porque los botones están en el text
                    containerColor = Color.White
                )

                if (showQrDialog) {
                    val qrBitmap by remember(billDetails) {
                        mutableStateOf(generateQrCodeBitmap(billDetails))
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