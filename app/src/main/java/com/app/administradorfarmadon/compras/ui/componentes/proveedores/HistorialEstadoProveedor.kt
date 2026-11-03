package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.ProveedorContrato
import com.app.administradorfarmadon.inventario.compartido.modelo.EntradaHistorialEstadoProveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Historial de estados de un proveedor: cada baja y cada reactivación con su
 * responsable, su momento y la decisión que se tomó sobre los productos (F4, R3).
 *
 * Solo lectura, al pie de la ficha: responde de un vistazo "¿quién archivó a este
 * proveedor y cuándo?" sin tocar nada. El dato ya vive en la ficha
 * (`historialEstado`); esta sección solo lo muestra, en orden del más reciente al
 * más antiguo. Cuando no hay registros dice la verdad con calma: los proveedores
 * archivados antes de que existiera el historial no tienen entradas.
 *
 * @param entradas Entradas del historial del proveedor seleccionado.
 * @param nombresProveedoresPorId Nombres por id para mostrar el destino real de
 *        una transferencia (el destino pudo archivarse después: se consulta por id).
 * @param modifier Modificador externo opcional.
 */
@Composable
internal fun SeccionHistorialEstadoProveedor(
    entradas: List<EntradaHistorialEstadoProveedor>,
    nombresProveedoresPorId: Map<String, String>,
    modifier: Modifier = Modifier
) {
    if (entradas.isEmpty()) {
        Text(
            text = "Todavía no hay cambios de estado registrados.",
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary
        )
        return
    }

    val ordenadas = remember(entradas) { entradas.sortedByDescending { it.fechaMs } }
    val formatoFecha = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ordenadas.forEach { entrada ->
            FilaEntradaHistorialEstado(
                entrada = entrada,
                nombresProveedoresPorId = nombresProveedoresPorId,
                formatoFecha = formatoFecha
            )
        }
    }
}

/**
 * Una entrada del historial: punto de color según la acción, quién la hizo, cuándo
 * y la decisión sobre los productos. Texto limpio de solo lectura, sin botones.
 *
 * @param entrada Entrada a mostrar.
 * @param nombresProveedoresPorId Nombres por id para el destino de una transferencia.
 * @param formatoFecha Formato de fecha compartido por todas las filas.
 */
@Composable
private fun FilaEntradaHistorialEstado(
    entrada: EntradaHistorialEstadoProveedor,
    nombresProveedoresPorId: Map<String, String>,
    formatoFecha: SimpleDateFormat
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(colorAccionHistorialEstado(entrada.accion))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = etiquetaAccionHistorialEstado(entrada.accion),
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = textoFechaHistorialEstado(entrada.fechaMs, formatoFecha),
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }
            if (entrada.usuarioEmail.isNotBlank()) {
                Text(
                    text = "Por ${entrada.usuarioEmail}",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }
            detalleProductosHistorialEstado(
                modo = entrada.modo,
                destinoNombre = nombresProveedoresPorId[entrada.destinoId].orEmpty()
            )?.let { detalle ->
                Text(
                    text = detalle,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}

/**
 * Etiqueta humana de la acción registrada. Una acción desconocida se muestra tal
 * cual llegó: nunca se disfraza ni se oculta (R3).
 *
 * @param accion Acción cruda del registro.
 * @return Texto para la persona.
 */
internal fun etiquetaAccionHistorialEstado(accion: String): String = when (accion.trim()) {
    ProveedorContrato.ACCION_ARCHIVADO -> "Archivado"
    ProveedorContrato.ACCION_REACTIVADO -> "Reactivado"
    else -> accion.trim()
}

/**
 * Detalle de lo que se decidió sobre los productos en una baja (F4: el rastro de
 * la decisión). Null cuando la entrada no lleva decisión (una reactivación o un
 * registro anterior a esta información).
 *
 * @param modo Decisión cruda del registro (CONSERVAR, TRANSFERIR, DESVINCULAR).
 * @param destinoNombre Nombre del proveedor que recibió los productos (vacío si
 *        se desconoce: se dice "otro proveedor" en vez de inventar un nombre).
 * @return Línea de detalle o null si no hay nada que detallar.
 */
internal fun detalleProductosHistorialEstado(modo: String, destinoNombre: String): String? =
    when (modo.trim()) {
        "" -> null
        ProveedorContrato.ModoBaja.CONSERVAR.name -> "Productos: conservados con el proveedor"
        ProveedorContrato.ModoBaja.TRANSFERIR.name ->
            "Productos: transferidos a ${destinoNombre.ifBlank { "otro proveedor" }}"
        ProveedorContrato.ModoBaja.DESVINCULAR.name -> "Productos: desvinculados (quedaron sin proveedor)"
        else -> "Productos: ${modo.trim()}"
    }

/**
 * Momento de la entrada en texto legible. Un registro sin fecha se dice tal cual:
 * jamás se rellena con la fecha de hoy ni con un cero que parezca real (R3, F11).
 *
 * @param fechaMs Momento en milisegundos (0 = sin registro).
 * @param formatoFecha Formato acordado para la ficha.
 * @return Fecha formateada o el aviso honesto de que no hay fecha.
 */
internal fun textoFechaHistorialEstado(fechaMs: Long, formatoFecha: SimpleDateFormat): String =
    if (fechaMs > 0L) formatoFecha.format(Date(fechaMs)) else "sin fecha registrada"

/**
 * Color del punto según la acción: ámbar para una baja, verde para una reactivación
 * y neutro para cualquier otra acción registrada.
 *
 * @param accion Acción cruda del registro.
 * @return Color del punto.
 */
@Composable
private fun colorAccionHistorialEstado(accion: String): androidx.compose.ui.graphics.Color =
    when (accion.trim()) {
        ProveedorContrato.ACCION_ARCHIVADO -> EstiloApple.ambar
        ProveedorContrato.ACCION_REACTIVADO -> EstiloApple.verde
        else -> EstiloApple.grafito
    }
