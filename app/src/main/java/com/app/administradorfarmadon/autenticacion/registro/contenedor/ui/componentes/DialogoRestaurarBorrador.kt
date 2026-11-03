package com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/** Borrador guardado: seguir donde quedó o empezar de cero. Una sola vez. */
@Composable
fun DialogoRestaurarBorrador(
    visible: Boolean,
    onContinuar: () -> Unit,
    onEmpezarDeCero: () -> Unit,
    onCerrar: () -> Unit
) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = onCerrar,
        containerColor = TokensFarmadon.colores.superficieElevada,
        shape = TokensFarmadon.formas.grande,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.RestorePage, null, tint = TokensFarmadon.colores.textoPrincipal)
                Text("Registro Pendiente", style = TokensFarmadon.tipografia.titulo3, color = TokensFarmadon.colores.textoPrincipal)
            }
        },
        text = {
            Text(
                "Detectamos que tienes un registro iniciado. ¿Deseas continuar desde donde lo dejaste o empezar de cero?",
                style = TokensFarmadon.tipografia.cuerpo,
                color = TokensFarmadon.colores.textoSecundario
            )
        },
        confirmButton = {
            Button(
                onClick = onContinuar,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TokensFarmadon.colores.botonPrimarioFondo,
                    contentColor = TokensFarmadon.colores.botonPrimarioTexto
                ),
                shape = TokensFarmadon.formas.mediana
            ) {
                Text("CONTINUAR", style = TokensFarmadon.tipografia.etiqueta)
            }
        },
        dismissButton = {
            TextButton(onClick = onEmpezarDeCero) {
                Text("EMPEZAR DE CERO", style = TokensFarmadon.tipografia.etiqueta, color = TokensFarmadon.colores.estadoPeligro)
            }
        }
    )
}
