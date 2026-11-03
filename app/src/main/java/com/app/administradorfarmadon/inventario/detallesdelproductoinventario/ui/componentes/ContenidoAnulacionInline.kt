package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.formatearCantidadDecimal

/**
 * Suma lo disponible más lo retenido del lote para saber cuánto se elimina.
 *
 * @param lote Lote que se quiere anular.
 * @return Cantidad total exacta (puede traer decimales).
 */
internal fun cantidadTotalAnulacion(lote: LoteProducto): Double =
    lote.cantidad + lote.cantidadBloqueada

/**
 * Muestra la cantidad exacta con sus decimales, sin recortar nada.
 *
 * Dueña única (R25): el formateo vive en el compartido; aquí solo se nombra
 * para la anulación, sin copiar la cuenta.
 *
 * @param cantidad Cantidad total a mostrar.
 * @return Texto exacto listo para la persona.
 */
internal fun formatearCantidadAnulacion(cantidad: Double): String =
    formatearCantidadDecimal(cantidad)

/**
 * Arma el aviso de confirmación con la cantidad y el lote afectados.
 *
 * @param numeroLote Número del lote que se elimina.
 * @param cantidadTexto Cantidad exacta ya formateada.
 * @param empaque Presentación del producto (caja, frasco, unidad).
 * @return Aviso completo en lenguaje de persona.
 */
internal fun mensajeConfirmacionAnulacion(
    numeroLote: String,
    cantidadTexto: String,
    empaque: String
): String = "Se eliminarán $cantidadTexto $empaque del lote $numeroLote. No se puede deshacer."

/**
 * Título corto del aviso cuando el lote nació de una factura formal.
 *
 * @return Título sin repetir el detalle del mensaje.
 */
internal fun tituloLoteConFactura(): String = "Lote con factura"

/**
 * Explica dónde se corrige un lote que nació de una factura formal.
 *
 * @return Mensaje único, sin repetir el título.
 */
internal fun mensajeLoteConFactura(): String =
    "La corrección debe realizarse desde Cuentas por Pagar."

/**
 * Tarjeta que avisa que el lote nació de una factura formal.
 *
 * Muestra el título y el mensaje una sola vez cada uno, sin repetir frases.
 */
@Composable
private fun AvisoFacturaFormal() {
    Surface(
        color = FDColors.Warning.copy(alpha = 0.15f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                tituloLoteConFactura(),
                style = FDType.BodySmall.copy(color = FDColors.Warning, fontWeight = FontWeight.Bold)
            )
            Text(
                mensajeLoteConFactura(),
                style = FDType.Caption.copy(color = FDColors.TextSecondary)
            )
        }
    }
}

/**
 * Tarjeta roja que advierte cuánto se elimina y que no se puede deshacer.
 *
 * @param cantidadTexto Cantidad exacta ya formateada con decimales.
 * @param empaque Presentación del producto (caja, frasco, unidad).
 * @param numeroLote Número del lote que se elimina.
 * @param nroFactura Número de factura del ingreso, o vacío si no tiene.
 */
@Composable
private fun TarjetaAdvertenciaAnulacion(
    cantidadTexto: String,
    empaque: String,
    numeroLote: String,
    nroFactura: String
) {
    Surface(
        color = FDColors.ErrorSubtle,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Se eliminarán $cantidadTexto $empaque de este ingreso. No se puede deshacer.",
                style = FDType.Caption.copy(color = FDColors.Error, fontWeight = FontWeight.Bold)
            )
            Text(
                "Lote: $numeroLote · Factura: ${nroFactura.ifBlank { "S/C" }}",
                style = FDType.Caption.copy(color = FDColors.TextSecondary)
            )
        }
    }
}

/**
 * Pregunta "¿seguro?" con la cantidad y el lote antes de anular.
 *
 * El botón de confirmar se bloquea mientras se guarda (anti doble toque) y
 * muestra el avance; "Volver" cierra sin hacer nada cuando no hay guardado.
 *
 * @param numeroLote Número del lote que se elimina.
 * @param cantidadTexto Cantidad exacta ya formateada con decimales.
 * @param empaque Presentación del producto (caja, frasco, unidad).
 * @param isProcesando Verdadero mientras se guarda en el servidor.
 * @param onVolver Cierra la pregunta sin anular.
 * @param onConfirmar Ejecuta la anulación (se ignora si ya está guardando).
 */
@Composable
private fun DialogoConfirmarAnulacion(
    numeroLote: String,
    cantidadTexto: String,
    empaque: String,
    isProcesando: Boolean,
    onVolver: () -> Unit,
    onConfirmar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isProcesando) onVolver() },
        title = { Text("¿Seguro que lo anulas?") },
        text = { Text(mensajeConfirmacionAnulacion(numeroLote, cantidadTexto, empaque)) },
        confirmButton = {
            Button(
                onClick = { if (!isProcesando) onConfirmar() },
                enabled = !isProcesando,
                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Error, contentColor = Color.White)
            ) {
                if (isProcesando) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("ANULANDO")
                } else {
                    Text("Sí, anular")
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onVolver, enabled = !isProcesando) {
                Text("Volver")
            }
        }
    )
}

/**
 * Botón principal que pide la confirmación antes de anular.
 *
 * No anula directo: abre la pregunta "¿seguro?". Se bloquea solo mientras
 * se está guardando (anti doble toque).
 *
 * @param habilitado Verdadero cuando hay motivo y no se está guardando.
 * @param onPedirConfirmacion Abre la pregunta "¿seguro?".
 */
@Composable
private fun BotonPedirConfirmacionAnulacion(
    habilitado: Boolean,
    onPedirConfirmacion: () -> Unit
) {
    Button(
        onClick = onPedirConfirmacion,
        enabled = habilitado,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = FDColors.Error, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp).height(48.dp)
    ) {
        Text("ANULAR REGISTRO", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White))
    }
}

/**
 * Pantalla para anular un lote dentro del panel lateral.
 *
 * Pide el motivo, advierte la cantidad exacta, confirma con "¿seguro?" y
 * recién ahí anula. Si falla, muestra el error y deja reintentar.
 *
 * @param product Producto dueño del lote.
 * @param lote Lote que se quiere anular.
 * @param onVolver Vuelve al paso anterior del panel.
 * @param onDismissDrawer Cierra el panel lateral.
 * @param onAnularLote Ejecuta la anulación (lote, motivo, respuesta).
 */
@Composable
internal fun ContenidoAnulacionInline(
    product: MoldeProductos,
    lote: LoteProducto,
    onVolver: () -> Unit,
    onDismissDrawer: () -> Unit,
    onAnularLote: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit
) {
    var motivo by remember { mutableStateOf(motivoInicialInline()) }
    var isProcesando by remember { mutableStateOf(false) }
    var mensajeError by remember { mutableStateOf<String?>(null) }
    var pideConfirmacion by remember { mutableStateOf(false) }
    val cantidadTexto = formatearCantidadAnulacion(cantidadTotalAnulacion(lote))

    Column(modifier = Modifier.fillMaxSize()) {
        InlineHeader(
            titulo = "Anular · ${lote.numero}",
            icono = Icons.Outlined.Warning,
            colorIcono = FDColors.Error,
            onVolver = { if (!isProcesando) onVolver() },
            onClose = { if (!isProcesando) onDismissDrawer() }
        )

        val esFacturaFormal = com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser.esFacturaFormal(lote.nroFactura)

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (mensajeError != null) InlineError(mensajeError!!)

            if (esFacturaFormal) {
                AvisoFacturaFormal()
            } else {
                TarjetaAdvertenciaAnulacion(
                    cantidadTexto = cantidadTexto,
                    empaque = product.empaque,
                    numeroLote = lote.numero,
                    nroFactura = lote.nroFactura
                )

                EnterpriseInputField(
                    value = motivo,
                    onValueChange = { motivo = it; mensajeError = null },
                    enabled = !isProcesando,
                    label = "¿Por qué lo anulas? *",
                    placeholder = "Escribe el motivo real de la anulación",
                    minLines = 3,
                    singleLine = false
                )
                Text(
                    "Borra el lote del inventario y deja el movimiento en el Kardex.",
                    style = FDType.Caption.copy(color = FDColors.TextSecondary, fontSize = 11.sp)
                )
            }
        }

        // Botón principal fijo (fuera del scroll); el volver ya está en la flecha de la cabecera
        if (esFacturaFormal) {
            OutlinedButton(
                onClick = onVolver,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp).height(48.dp)
            ) {
                Text("VOLVER", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
            }
        } else {
            BotonPedirConfirmacionAnulacion(
                habilitado = motivo.isNotBlank() && !isProcesando,
                onPedirConfirmacion = {
                    if (isProcesando) return@BotonPedirConfirmacionAnulacion
                    mensajeError = null
                    pideConfirmacion = true
                }
            )
        }
    }

    if (pideConfirmacion) {
        DialogoConfirmarAnulacion(
            numeroLote = lote.numero,
            cantidadTexto = cantidadTexto,
            empaque = product.empaque,
            isProcesando = isProcesando,
            onVolver = { if (!isProcesando) pideConfirmacion = false },
            onConfirmar = {
                if (isProcesando) return@DialogoConfirmarAnulacion
                isProcesando = true
                mensajeError = null
                onAnularLote(lote, motivo) { result ->
                    isProcesando = false
                    if (result.isSuccess) {
                        pideConfirmacion = false
                        onDismissDrawer()
                    } else {
                        pideConfirmacion = false
                        mensajeError = TraductorErroresHumanos.traducir(result.exceptionOrNull(), "anular el ingreso").texto()
                    }
                }
            }
        )
    }
}

/**
 * Motivo inicial de los formularios de lote (cuarentena, devolución, anulación).
 *
 * Siempre vacío: nada pre-marcado. La persona elige o escribe el motivo real
 * de forma consciente antes de confirmar.
 *
 * @return Cadena vacía como punto de partida obligatorio.
 */
internal fun motivoInicialInline(): String = ""
