package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AssignmentReturn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.SelectorVencimientoPadre
import com.app.administradorfarmadon.inventario.compartido.ui.StepperCantidadDecimal
import com.app.administradorfarmadon.inventario.compartido.ui.formatearCantidadDecimal
import com.app.administradorfarmadon.inventario.compartido.ui.minimoStepperDecimal

@Composable
/**
 * Pantalla para canjear o devolver mercadería al proveedor.
 *
 * Opera cantidades exactas con decimales (2.5 devuelve 2.5) y pide el motivo
 * real: la cantidad empieza en el mínimo y el motivo sin elegir, para que la
 * persona decida consciente (la pestaña Canje es solo la vista inicial).
 * Antes de registrar pide confirmación con un resumen (cantidad, lote,
 * guía y motivo); "Volver" cancela sin tocar nada y conserva el formulario.
 *
 * @param product Producto dueño del lote.
 * @param lote Lote que se devuelve o canjea.
 * @param onVolver Vuelve al paso anterior.
 * @param onDismissDrawer Cierra el panel lateral.
 * @param onRegistrarDevolucion Registra la devolución con su guía y motivo.
 * @param onRegistrarCanje Registra el canje con lote de reposición y motivo.
 */
internal fun ContenidoDevolucionInline(
    product: MoldeProductos,
    lote: LoteProducto,
    onVolver: () -> Unit,
    onDismissDrawer: () -> Unit,
    onRegistrarDevolucion: (LoteProducto, Double, String, String, String, String, (Result<Unit>) -> Unit) -> Unit,
    onRegistrarCanje: (LoteProducto, Double, String, String, String, String, (Result<Unit>) -> Unit) -> Unit
) {
    val totalDisponible = lote.cantidad
    val unidad = product.empaque.ifBlank { product.unidadBase }.ifBlank { "Unidad" }

    // Decisión consciente: la pestaña Canje es solo la vista inicial; la
    // cantidad empieza en el mínimo (nunca "todo") y el motivo sin elegir.
    var esCanje by remember { mutableStateOf(true) }
    var cantidadStr by remember { mutableStateOf(formatearCantidadDecimal(minimoStepperDecimal(totalDisponible))) }
    var motivo by remember(esCanje) { mutableStateOf(motivoInicialInline()) }
    var guiaCanje by remember { mutableStateOf("") }
    var guiaRetiro by remember { mutableStateOf("") }
    var nuevoLote by remember { mutableStateOf("") }
    var nuevoVenc by remember { mutableStateOf("") }
    var mismoLoteReposicion by remember { mutableStateOf(false) }
    var isProcesando by remember { mutableStateOf(false) }
    var mensajeError by remember { mutableStateOf<String?>(null) }
    var pideConfirmacion by remember { mutableStateOf(false) }

    val cantNum = cantidadStr.replace(",", ".").toDoubleOrNull() ?: 0.0
    val nuevoLoteInvalido = nuevoLote.isNotBlank() && nuevoLote.equals(lote.numero, true)
    val esValido = if (esCanje) {
        cantNum > 0 && cantNum <= totalDisponible && motivo.isNotBlank() && guiaCanje.isNotBlank() &&
            (mismoLoteReposicion || (nuevoLote.isNotBlank() && !nuevoLoteInvalido && esFechaVencimientoValida(nuevoVenc)))
    } else {
        cantNum > 0 && cantNum <= totalDisponible && motivo.isNotBlank() && guiaRetiro.isNotBlank()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        InlineHeader(
            titulo = "Devolución · ${lote.numero}",
            icono = Icons.AutoMirrored.Outlined.AssignmentReturn,
            colorIcono = FDColors.Primary,
            onVolver = { if (!isProcesando) onVolver() },
            onClose = { if (!isProcesando) onDismissDrawer() }
        )

        // Pestañas fijas: Canje / Nota de crédito (siempre visibles, fuera del scroll)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            TabInline(
                texto = "Canje",
                seleccionado = esCanje,
                onClick = { esCanje = true; motivo = motivoInicialInline(); mensajeError = null },
                modifier = Modifier.weight(1f)
            )
            TabInline(
                texto = "Devolución",
                seleccionado = !esCanje,
                onClick = { esCanje = false; motivo = motivoInicialInline(); mensajeError = null },
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (mensajeError != null) InlineError(mensajeError!!)

            // Contexto real del lote con el que se está trabajando
            Text(
                "Lote ${lote.numero} · Disponible: ${formatearCantidadDecimal(totalDisponible)} $unidad",
                style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                color = FDColors.Primary
            )

            // Formulario directo, sin tarjetas decorativas
            StepperCantidadDecimal(
                cantidad = cantNum,
                onCantidadChange = { cantidadStr = formatearCantidadDecimal(it); mensajeError = null },
                minimo = minimoStepperDecimal(totalDisponible),
                maximo = totalDisponible,
                unidad = unidad
            )
            Text(
                "Puedes canjear o devolver desde 1 hasta lo disponible del lote (${formatearCantidadDecimal(totalDisponible)} $unidad). Nunca más del saldo.",
                style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
            )

            if (esCanje) {
                Text(
                    "¿La reposición llega en este mismo lote o en un lote nuevo?",
                    style = FDType.Label.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary, fontWeight = FontWeight.Bold)
                )
                EnterpriseSegmentedControl(
                    options = listOf("Lote nuevo", "Mismo lote"),
                    selectedIndex = if (mismoLoteReposicion) 1 else 0,
                    onSelect = { mismoLoteReposicion = it == 1; mensajeError = null },
                    enabled = !isProcesando
                )
                if (mismoLoteReposicion) {
                    Text(
                        "Las unidades de reposición se suman a este mismo lote: el saldo queda igual, pero el canje queda registrado con su guía y su motivo.",
                        style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
                    )
                } else {
                    Text("Lote de reposición (el que entrega el proveedor)", style = FDType.Label.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary, fontWeight = FontWeight.Bold))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        EnterpriseInputField(
                            value = nuevoLote,
                            onValueChange = { nuevoLote = it.uppercase(); mensajeError = null },
                            enabled = !isProcesando,
                            label = "N° LOTE DE REPOSICIÓN *",
                            placeholder = "Lote que entrega el proveedor",
                            isError = nuevoLoteInvalido,
                            errorMessage = if (nuevoLoteInvalido) "No puede ser el mismo lote que se devuelve" else null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SelectorVencimientoPadre(
                            vencimiento = nuevoVenc,
                            onVencimientoChange = { nuevoVenc = it; mensajeError = null },
                            label = "Vencimiento",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        "Debe ser un lote distinto del que devuelves. El lote nuevo recibe exactamente la cantidad canjeada.",
                        style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
                    )
                }
                EnterpriseInputField(
                    value = guiaCanje,
                    onValueChange = { guiaCanje = it.uppercase(); mensajeError = null },
                    enabled = !isProcesando,
                    label = "GUÍA DE CANJE *",
                    placeholder = "Comprobante de entrega"
                )
                Text(
                    "Documento físico que prueba la entrega y recepción del canje. Queda guardado para auditoría.",
                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
                )
            } else {
                EnterpriseInputField(
                    value = guiaRetiro,
                    onValueChange = { guiaRetiro = it.uppercase(); mensajeError = null },
                    enabled = !isProcesando,
                    label = "GUÍA DE RETIRO *",
                    placeholder = "Comprobante de retiro físico",
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "La guía de retiro prueba que el proveedor se llevó la mercadería física.",
                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
                )
                Text(
                    "Aquí se registra la salida física. La nota de crédito se registra en Cuentas.",
                    style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = FDColors.Primary)
                )
            }

            Text("Motivo *", style = FDType.Label.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp))
            EnterpriseReasonList(reasons = motivosPorModalidad(esCanje), selectedReason = motivo, onSelectReason = { motivo = it; mensajeError = null }, enabled = !isProcesando)
            Text(
                "Explica por qué sale esta mercadería; queda registrado en el historial del lote y en el reclamo.",
                style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
            )
        }

        // Botón principal fijo (fuera del scroll); el volver ya está en la flecha de la cabecera.
        // No registra directo: abre la pregunta "¿seguro?" con el resumen.
        Button(
            onClick = {
                if (isProcesando) return@Button
                mensajeError = null
                pideConfirmacion = true
            },
            enabled = esValido && !isProcesando,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary, contentColor = FDColors.PrimaryText),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp).height(48.dp)
        ) {
            if (isProcesando) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FDColors.PrimaryText)
                Spacer(Modifier.width(8.dp))
                Text("PROCESANDO", style = FDType.Label.copy(fontSize = 11.sp))
            } else {
                Text(if (esCanje) "PROCESAR CANJE" else "REGISTRAR DEVOLUCIÓN", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
            }
        }
    }

    if (pideConfirmacion) {
        DialogoConfirmarDevolucionCanje(
            esCanje = esCanje,
            resumen = mensajeConfirmacionDevolucionCanje(
                esCanje = esCanje,
                cantidadTexto = formatearCantidadDecimal(cantNum),
                unidad = unidad,
                loteOrigen = lote.numero,
                guia = if (esCanje) guiaCanje else guiaRetiro,
                motivo = motivo,
                loteReposicion = if (mismoLoteReposicion) lote.numero else nuevoLote,
                mismoLoteReposicion = mismoLoteReposicion
            ),
            isProcesando = isProcesando,
            onVolver = { if (!isProcesando) pideConfirmacion = false },
            onConfirmar = {
                if (isProcesando) return@DialogoConfirmarDevolucionCanje
                isProcesando = true
                mensajeError = null
                if (esCanje) {
                    onRegistrarCanje(
                        lote,
                        cantNum,
                        if (mismoLoteReposicion) lote.numero else nuevoLote,
                        if (mismoLoteReposicion) lote.vencimiento else nuevoVenc,
                        guiaCanje,
                        motivo
                    ) { result ->
                        isProcesando = false
                        if (result.isSuccess) {
                            pideConfirmacion = false
                            onDismissDrawer()
                        } else {
                            pideConfirmacion = false
                            mensajeError = TraductorErroresHumanos.traducir(result.exceptionOrNull(), "registrar el canje").texto()
                        }
                    }
                } else {
                    onRegistrarDevolucion(lote, cantNum, guiaRetiro, "", motivo, "NOTA_CREDITO_DINERO") { result ->
                        isProcesando = false
                        if (result.isSuccess) {
                            pideConfirmacion = false
                            onDismissDrawer()
                        } else {
                            pideConfirmacion = false
                            mensajeError = TraductorErroresHumanos.traducir(result.exceptionOrNull(), "registrar la devolución").texto()
                        }
                    }
                }
            }
        )
    }
}

/**
 * Arma el resumen de confirmación con cantidad, lote, guía y motivo.
 *
 * Describe lo que está por pasar en lenguaje de persona, sin anunciar
 * éxito: el registro ocurre recién cuando la persona confirma en el diálogo.
 *
 * @param esCanje Verdadero para canje, falso para devolución.
 * @param cantidadTexto Cantidad exacta ya formateada con decimales.
 * @param unidad Presentación del producto (caja, frasco, unidad).
 * @param loteOrigen Lote del que sale la mercadería.
 * @param guia Guía de canje o de retiro, según la modalidad.
 * @param motivo Motivo elegido por la persona.
 * @param loteReposicion Lote que entrega el proveedor (solo canje).
 * @param mismoLoteReposicion Verdadero si la reposición vuelve al mismo lote.
 * @return Resumen completo listo para la pregunta "¿seguro?".
 */
internal fun mensajeConfirmacionDevolucionCanje(
    esCanje: Boolean,
    cantidadTexto: String,
    unidad: String,
    loteOrigen: String,
    guia: String,
    motivo: String,
    loteReposicion: String = "",
    mismoLoteReposicion: Boolean = false
): String {
    val cantidad = "$cantidadTexto $unidad del lote $loteOrigen"
    return if (esCanje) {
        val reposicion = if (mismoLoteReposicion) {
            "La reposición se suma a este mismo lote."
        } else {
            "Reposición en el lote $loteReposicion."
        }
        "Canjeas $cantidad. $reposicion Guía $guia. Motivo: $motivo."
    } else {
        "Devuelves $cantidad al proveedor. Guía de retiro $guia. Motivo: $motivo. " +
            "La nota de crédito se registra en Cuentas."
    }
}

/**
 * Título corto de la pregunta "¿seguro?" según la modalidad.
 *
 * Tono tranquilo: confirma la acción sin alarmar ni presionar.
 *
 * @param esCanje Verdadero para canje, falso para devolución.
 * @return Título listo para el diálogo.
 */
internal fun tituloConfirmacionDevolucionCanje(esCanje: Boolean): String =
    if (esCanje) "¿Confirmas el canje?" else "¿Confirmas la devolución?"

/**
 * Texto del botón que confirma el canje o la devolución.
 *
 * @param esCanje Verdadero para canje, falso para devolución.
 * @return Texto listo para el botón de confirmación.
 */
internal fun textoBotonConfirmarDevolucionCanje(esCanje: Boolean): String =
    if (esCanje) "Sí, procesar canje" else "Sí, registrar devolución"

/**
 * Pregunta "¿seguro?" con el resumen antes de canjear o devolver.
 *
 * Muestra cantidad, lote, guía y motivo para que la persona revise antes
 * de registrar. El botón de confirmar se bloquea mientras se guarda (anti
 * doble toque) y muestra el avance; "Volver" cierra sin hacer nada cuando
 * no hay guardado y conserva el formulario tal como estaba.
 *
 * @param esCanje Verdadero para canje, falso para devolución.
 * @param resumen Resumen armado por [mensajeConfirmacionDevolucionCanje].
 * @param isProcesando Verdadero mientras se guarda en el servidor.
 * @param onVolver Cierra la pregunta sin registrar (cancelación consciente).
 * @param onConfirmar Ejecuta el registro (se ignora si ya está guardando).
 */
@Composable
private fun DialogoConfirmarDevolucionCanje(
    esCanje: Boolean,
    resumen: String,
    isProcesando: Boolean,
    onVolver: () -> Unit,
    onConfirmar: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isProcesando) onVolver() },
        title = { Text(tituloConfirmacionDevolucionCanje(esCanje)) },
        text = { Text(resumen) },
        confirmButton = {
            Button(
                onClick = { if (!isProcesando) onConfirmar() },
                enabled = !isProcesando,
                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary, contentColor = FDColors.PrimaryText)
            ) {
                if (isProcesando) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FDColors.PrimaryText)
                    Spacer(Modifier.width(8.dp))
                    Text("PROCESANDO")
                } else {
                    Text(textoBotonConfirmarDevolucionCanje(esCanje))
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
