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
 * Confirmación crítica de un pedido enviado: cerrar con ajuste.
 * Cancelar la orden ya no pasa por aquí: se cancela directo desde su botón
 * (sin diálogo), porque no toca stock, dinero ni facturas.
 *
 * El diálogo NO se cierra al tocar la acción: se bloquea y muestra
 * "Procesando…". Si el servidor confirma, se cierra limpiamente; si falla,
 * permanece abierto con la causa real y el trabajo no se pierde (R10, R28).
 *
 * @param proveedorNombre Nombre del proveedor para explicar el contexto.
 * @param unidadesPendientes Unidades que dejarán de contarse como "en camino".
 * @param confirmarAjuste true cuando se pidió cerrar con ajuste.
 * @param onConfirmarAjuste Acción síncrona alternativa de cierre con ajuste.
 * @param onCancelarAjuste Cierra el diálogo sin ejecutar nada.
 * @param onConfirmarAjusteAction Acción asíncrona con éxito y error reales.
 */
@Composable
fun DialogosPedidoEnviado(
    proveedorNombre: String,
    unidadesPendientes: Int,
    confirmarAjuste: Boolean,
    onConfirmarAjuste: (() -> Unit)? = null,
    onCancelarAjuste: () -> Unit,
    onConfirmarAjusteAction: (((onExito: () -> Unit, onError: (String) -> Unit) -> Unit))? = null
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

}
