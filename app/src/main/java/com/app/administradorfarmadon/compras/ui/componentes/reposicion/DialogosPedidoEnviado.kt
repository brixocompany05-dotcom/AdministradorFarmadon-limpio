package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa

/**
 * Confirmaciones críticas de un pedido enviado: cerrar con ajuste,
 * cancelar orden y descartar un faltante. Solo confirman; la decisión
 * y sus consecuencias se ejecutan en el ViewModel.
 *
 * Fase 2: Los diálogos NO se cierran de inmediato.
 * Se deshabilitan y muestran "PROCESANDO...". Si el servidor confirma éxito,
 * se cierran limpiamente. Si falla, permanecen abiertos y muestran el
 * mensaje real de error.
 */
@Composable
fun DialogosPedidoEnviado(
    proveedorNombre: String,
    unidadesPendientes: Int,
    confirmarAjuste: Boolean,
    confirmarCancelacion: Boolean,
    productoParaDescartar: ItemPedidoCompra?,
    s: MedidaAdaptativa,
    onConfirmarAjuste: (() -> Unit)? = null,
    onCancelarAjuste: () -> Unit,
    onConfirmarCancelacion: (() -> Unit)? = null,
    onCancelarCancelacion: () -> Unit,
    onConfirmarDescartar: ((String) -> Unit)? = null,
    onCancelarDescartar: () -> Unit,
    onConfirmarAjusteAction: (((onExito: () -> Unit, onError: (String) -> Unit) -> Unit))? = null,
    onConfirmarCancelacionAction: (((onExito: () -> Unit, onError: (String) -> Unit) -> Unit))? = null,
    onConfirmarDescartarAction: (((productoId: String, onExito: () -> Unit, onError: (String) -> Unit) -> Unit))? = null
) {
    if (confirmarAjuste) {
        var procesandoAjuste by remember(confirmarAjuste) { mutableStateOf(false) }
        var errorAjuste by remember(confirmarAjuste) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!procesandoAjuste) onCancelarAjuste() },
            containerColor = FDColors.SurfaceElevated,
            title = {
                Text(
                    "¿Cerrar con ajuste?",
                    style = FDType.Heading3.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Las $unidadesPendientes unidades que faltan NO llegarán nunca. La orden queda cerrada y sus faltantes dejan de contar como \"en camino\". Lo ya recibido NO se toca.",
                        style = FDType.Body.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary
                    )
                    if (errorAjuste != null) {
                        Text(
                            text = errorAjuste!!,
                            style = FDType.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.Error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onConfirmarAjusteAction != null) {
                            procesandoAjuste = true
                            errorAjuste = null
                            onConfirmarAjusteAction(
                                {
                                    procesandoAjuste = false
                                    onCancelarAjuste()
                                },
                                { msg ->
                                    procesandoAjuste = false
                                    errorAjuste = msg
                                }
                            )
                        } else {
                            onConfirmarAjuste?.invoke()
                        }
                    },
                    enabled = !procesandoAjuste,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FDColors.Primary,
                        contentColor = FDColors.PrimaryText
                    ),
                    shape = RoundedCornerShape(s.radiusInput * 0.75f)
                ) {
                    Text(
                        if (procesandoAjuste) "PROCESANDO..." else "SÍ, CERRAR CON AJUSTE",
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onCancelarAjuste,
                    enabled = !procesandoAjuste,
                    shape = RoundedCornerShape(s.radiusInput * 0.75f)
                ) {
                    Text(
                        "NO, MEJOR NO",
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        )
    }

    if (confirmarCancelacion) {
        var procesandoCancelacion by remember(confirmarCancelacion) { mutableStateOf(false) }
        var errorCancelacion by remember(confirmarCancelacion) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!procesandoCancelacion) onCancelarCancelacion() },
            containerColor = FDColors.SurfaceElevated,
            title = {
                Text(
                    "¿Cancelar esta orden?",
                    style = FDType.Heading3.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Se cancela la orden completa de $proveedorNombre. Todavía no se recibió mercadería en ella y deja de contar como \"en camino\".",
                        style = FDType.Body.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary
                    )
                    if (errorCancelacion != null) {
                        Text(
                            text = errorCancelacion!!,
                            style = FDType.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.Error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onConfirmarCancelacionAction != null) {
                            procesandoCancelacion = true
                            errorCancelacion = null
                            onConfirmarCancelacionAction(
                                {
                                    procesandoCancelacion = false
                                    onCancelarCancelacion()
                                },
                                { msg ->
                                    procesandoCancelacion = false
                                    errorCancelacion = msg
                                }
                            )
                        } else {
                            onConfirmarCancelacion?.invoke()
                        }
                    },
                    enabled = !procesandoCancelacion,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FDColors.Primary,
                        contentColor = FDColors.PrimaryText
                    ),
                    shape = RoundedCornerShape(s.radiusInput * 0.75f)
                ) {
                    Text(
                        if (procesandoCancelacion) "PROCESANDO..." else "SÍ, CANCELAR ORDEN",
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onCancelarCancelacion,
                    enabled = !procesandoCancelacion,
                    shape = RoundedCornerShape(s.radiusInput * 0.75f)
                ) {
                    Text(
                        "NO, MEJOR NO",
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        )
    }

    productoParaDescartar?.let { prod ->
        // Nada recibido: se quita entero ("ya no lo quiero"). Con entregas a
        // medias: solo se entierra el faltante y lo recibido no se toca.
        val esRetiroTotal = prod.cantidadRecibida == 0
        var procesandoDescarte by remember(productoParaDescartar) { mutableStateOf(false) }
        var errorDescarte by remember(productoParaDescartar) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!procesandoDescarte) onCancelarDescartar() },
            containerColor = FDColors.SurfaceElevated,
            title = {
                Text(
                    if (esRetiroTotal) "¿Quitar producto de la orden?" else "¿Descartar el faltante?",
                    style = FDType.Heading3.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (esRetiroTotal) {
                            "'${prod.productoNombre}': se quita entero de la orden porque nada se había recibido de él. Si era lo único pendiente, la orden se cancela sola."
                        } else {
                            "'${prod.productoNombre}': las ${prod.saldoPendiente} unidades que faltan se marcan como quebradas en el proveedor y dejan de esperarse. La orden se recalcula sola y lo ya recibido no se toca."
                        },
                        style = FDType.Body.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary
                    )
                    if (errorDescarte != null) {
                        Text(
                            text = errorDescarte!!,
                            style = FDType.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.Error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onConfirmarDescartarAction != null) {
                            procesandoDescarte = true
                            errorDescarte = null
                            onConfirmarDescartarAction(
                                prod.productoId,
                                {
                                    procesandoDescarte = false
                                    onCancelarDescartar()
                                },
                                { msg ->
                                    procesandoDescarte = false
                                    errorDescarte = msg
                                }
                            )
                        } else {
                            onConfirmarDescartar?.invoke(prod.productoId)
                        }
                    },
                    enabled = !procesandoDescarte,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FDColors.Primary,
                        contentColor = FDColors.PrimaryText
                    ),
                    shape = RoundedCornerShape(s.radiusInput * 0.75f)
                ) {
                    Text(
                        if (procesandoDescarte) "PROCESANDO..." else (if (esRetiroTotal) "SÍ, QUITAR" else "SÍ, DESCARTAR FALTANTE"),
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onCancelarDescartar,
                    enabled = !procesandoDescarte,
                    shape = RoundedCornerShape(s.radiusInput * 0.75f)
                ) {
                    Text(
                        "NO, MEJOR NO",
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        )
    }
}
