package com.example.poncheralosperez.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.poncheralosperez.R // Importante para acceder a R.drawable
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(3000) // Espera 3 segundos
        onTimeout()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFE45809)), // Color naranja de fondo (puedes cambiarlo si lo deseas)
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ponchera), // Asegúrate que ponchera.png esté en res/drawable
            contentDescription = "Logo Ponchera Los Pérez", // Descripción para accesibilidad
            modifier = Modifier
                .fillMaxSize() // Hace que la imagen intente llenar todo el espacio del Box
                .padding(32.dp), // Añade un padding alrededor para que no toque los bordes
            // Puedes ajustar este valor de padding (e.g., 16.dp, 48.dp)
            contentScale = ContentScale.Fit // Escala la imagen para que quepa completamente dentro de los límites
            // manteniendo su relación de aspecto. Esencial con fillMaxSize.
        )
    }
}
