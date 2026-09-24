package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.*

/** Aviso de éxito/error con la causa real (solo pinta). */
@Composable
fun BannerAviso(mensaje: String, esError: Boolean) {
    val color = if (esError) FDColors.Error else FDColors.Success
    Surface(
        color = color.copy(alpha = 0.08f),
        shape = FDShapes.Small,
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            mensaje, modifier = Modifier.padding(10.dp),
            style = FDType.Caption, color = FDColors.TextPrimary
        )
    }
}

/** Confirmación para no soltar por accidente (solo pinta). */
@Composable
fun DialogoLiberar(nombre: String, onVolver: () -> Unit, onConfirmar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onVolver,
        title = { Text("¿Dejas de usar $nombre en esta caja?") },
        text = { Text("Esta caja dejará de imprimir. La impresora quedará libre para otra caja.") },
        confirmButton = { Button(onClick = onConfirmar) { Text("Dejar de usar") } },
        dismissButton = { OutlinedButton(onClick = onVolver) { Text("Volver") } }
    )
}
