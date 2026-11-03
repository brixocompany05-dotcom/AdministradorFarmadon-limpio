package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Confirmaciones críticas de un pedido enviado: cerrar con ajuste y cancelar
 * la orden. Solo confirman; la decisión y sus consecuencias se ejecutan en el
 * ViewModel.
 *
 * Los diálogos NO se cierran al tocar la acción: se bloquean y muestran
 * "Procesando…". Si el servidor confirma, se cierran limpiamente; si falla,
 * permanecen abiertos con la causa real y el trabajo no se pierde (R10, R28).
 *
 * @param proveedorNombre Nombre del proveedor para explicar qué se cancela.
 * @param unidadesPendientes Unidades que dejarán de contarse como "en camino".
 * @param confirmarAjuste true cuando se pidió cerrar con ajuste.
 * @param confirmarCancelacion true cuando se pidió cancelar la orden.
 * @param onConfirmarAjuste Acción síncrona alternativa de cierre con ajuste.
 * @param onCancelarAjuste Cierra el diálogo sin ejecutar nada.
 * @param onConfirmarCancelacion Acción síncrona alternativa de cancelación.
 * @param onCancelarCancelacion Cierra el diálogo sin ejecutar nada.
 * @param onConfirmarAjusteAction Acción asíncrona con éxito y error reales.
 * @param onConfirmarCancelacionAction Acción asíncrona con éxito y error reales.
 */
@Composable
fun DialogosPedidoEnviado(
    proveedorNombre: String,
    unidadesPendientes: Int,
    confirmarAjuste: Boolean,
    confirmarCancelacion: Boolean,
    onConfirmarAjuste: (() -> Unit)? = null,
    onCancelarAjuste: () -> Unit,
    onConfirmarCancelacion: (() -> Unit)? = null,
    onCancelarCancelacion: () -> Unit,
    onConfirmarAjusteAction: (((onExito: () -> Unit, onError: (String) -> Unit) -> Unit))? = null,
    onConfirmarCancelacionAction: (((onExito: () -> Unit, onError: (String) -> Unit) -> Unit))? = null
) {
    if (confirmarAjuste) {
        var procesandoAjuste by remember(confirmarAjuste) { mutableStateOf(false) }
        var errorAjuste by remember(confirmarAjuste) { mutableStateOf<String?>(null) }

        AlertaApple(
            titulo = "¿Cerrar con ajuste?",
            mensaje = "Las $unidadesPendientes unidades pendientes ya no se recibirán. " +
                "La orden queda cerrada y sus faltantes dejan de contar como \"en camino\". " +
                "Lo ya recibido no se modifica.",
            textoPrimario = if (procesandoAjuste) {
                "Procesando…"
            } else {
                "Sí, cerrar con ajuste"
            },
            onPrimario = {
                if (!procesandoAjuste) {
                    if (onConfirmarAjusteAction != null) {
                        procesandoAjuste = true
                        errorAjuste = null
                        onConfirmarAjusteAction(
                            {
                                procesandoAjuste = false
                                onCancelarAjuste()
                            },
                            { mensaje ->
                                procesandoAjuste = false
                                errorAjuste = mensaje
                            }
                        )
                    } else {
                        onConfirmarAjuste?.invoke()
                    }
                }
            },
            icono = Icons.Default.Warning,
            colorIcono = EstiloApple.ambar,
            textoSecundario = "No, mejor no",
            onSecundario = onCancelarAjuste,
            destructiva = true,
            error = errorAjuste,
            habilitada = !procesandoAjuste
        )
    }

    if (confirmarCancelacion) {
        var procesandoCancelacion by remember(confirmarCancelacion) { mutableStateOf(false) }
        var errorCancelacion by remember(confirmarCancelacion) { mutableStateOf<String?>(null) }

        AlertaApple(
            titulo = "¿Cancelar esta orden?",
            mensaje = "Se cancela la orden completa de $proveedorNombre. " +
                "Todavía no se recibió mercadería en ella y deja de contar como \"en camino\".",
            textoPrimario = if (procesandoCancelacion) {
                "Procesando…"
            } else {
                "Sí, cancelar orden"
            },
            onPrimario = {
                if (!procesandoCancelacion) {
                    if (onConfirmarCancelacionAction != null) {
                        procesandoCancelacion = true
                        errorCancelacion = null
                        onConfirmarCancelacionAction(
                            {
                                procesandoCancelacion = false
                                onCancelarCancelacion()
                            },
                            { mensaje ->
                                procesandoCancelacion = false
                                errorCancelacion = mensaje
                            }
                        )
                    } else {
                        onConfirmarCancelacion?.invoke()
                    }
                }
            },
            icono = Icons.Default.Warning,
            colorIcono = EstiloApple.rojo,
            textoSecundario = "No, mejor no",
            onSecundario = onCancelarCancelacion,
            destructiva = true,
            error = errorCancelacion,
            habilitada = !procesandoCancelacion
        )
    }
}
