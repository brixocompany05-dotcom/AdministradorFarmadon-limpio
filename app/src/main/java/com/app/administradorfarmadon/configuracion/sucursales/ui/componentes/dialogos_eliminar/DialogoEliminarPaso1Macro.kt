package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.dialogos_eliminar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.sucursales.logica.ColaboradorItem
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoHojaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaOpcionApple

/**
 * Paso 1 de la eliminación: qué se hace con el personal de la sede, con el
 * aspecto de iOS.
 *
 * Dos opciones claras en tarjetas grises, cada una con su consecuencia
 * escrita. No hay botón de "cancelar" en recuadro: la salida es "Cancelar"
 * como texto abajo.
 *
 * @param nombreSucursal Nombre de la sede a eliminar.
 * @param colaboradores Personal fijo asignado a la sede.
 * @param onSeleccionarOpcionMacro Aviso al elegir la opción ("REUBICAR" / "ELIMINAR_TODOS").
 * @param onDismiss Aviso al cerrar el diálogo.
 */
@Composable
fun DialogoEliminarPaso1Macro(
    nombreSucursal: String,
    colaboradores: List<ColaboradorItem>,
    onSeleccionarOpcionMacro: (String) -> Unit,
    onDismiss: () -> Unit
) {
    DialogoHojaApple(onDismissRequest = onDismiss) {
        Text(
            text = "Paso 1 de 2",
            style = EstiloApple.tituloGrupo,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "¿Qué deseas hacer con el personal?",
            style = EstiloApple.cuerpo.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "La sede \"$nombreSucursal\" tiene ${colaboradores.size} " +
                "colaborador${if (colaboradores.size > 1) "es" else ""} " +
                "asignado${if (colaboradores.size > 1) "s" else ""}. Selecciona cómo proceder:",
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FilaOpcionApple(
                icono = Icons.Default.People,
                colorIcono = EstiloApple.acento,
                titulo = "Reubicar al personal",
                subtitulo = "Transferir los colaboradores a otra sucursal para que sigan trabajando",
                onClick = { onSeleccionarOpcionMacro("REUBICAR") }
            )

            FilaOpcionApple(
                icono = Icons.Default.PersonOff,
                colorIcono = EstiloApple.rojo,
                titulo = "Dar de baja y eliminar accesos",
                subtitulo = "Eliminar sus cuentas de usuario; ya no podrán ingresar a la app",
                onClick = { onSeleccionarOpcionMacro("ELIMINAR_TODOS") }
            )
        }
    }
}
