package com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/** El expediente observado está cargando: espera con salida, no callejón. */
@Composable
fun PrecargandoExpediente(onVolver: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                color = TokensFarmadon.colores.textoPrincipal,
                strokeWidth = 2.5.dp,
                size = 32.dp
            )
            Text(
                "Cargando expediente observado...",
                style = TokensFarmadon.tipografia.cuerpoPequeno,
                color = TokensFarmadon.colores.textoTerciario
            )
            TextButton(onClick = onVolver) {
                Text(
                    "VOLVER",
                    style = TokensFarmadon.tipografia.etiqueta.copy(fontWeight = FontWeight.Bold),
                    color = TokensFarmadon.colores.textoSecundario
                )
            }
        }
    }
}
