package com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet

@Composable
fun DialogoConfirmarVaciarCarrito(
    cantidadItems: Int,
    onDismiss: () -> Unit,
    onConfirmar: () -> Unit
) {
    POSSideSheet(
        visible = true,
        onClose = onDismiss,
        titulo = "¿Vaciar Carrito?",
        subtitulo = "Se eliminarán los $cantidadItems productos agregados.",
        contenido = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = FDColors.Error,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    "Esta acción no se puede deshacer.",
                    style = FDType.Body,
                    color = FDColors.TextSecondary
                )
            }
        },
        acciones = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(40.dp),
                shape = FDShapes.Small
            ) {
                Text("Cancelar", color = FDColors.TextSecondary)
            }
            Button(
                onClick = onConfirmar,
                modifier = Modifier.weight(1.3f).height(40.dp),
                shape = FDShapes.Small,
                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Error)
            ) {
                Text("VACIAR TODO", style = FDType.Label.copy(fontWeight = FontWeight.Black))
            }
        }
    )
}
