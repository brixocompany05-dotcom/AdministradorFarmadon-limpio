package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.Locale

/**
 * Opción visible del selector de pago.
 *
 * [id] identifica la instancia concreta (cuenta/canal) y [tipoId] el tipo fijo
 * (EFECTIVO, YAPE, PLIN...). Así dos cuentas del mismo tipo no se ocultan
 * entre sí ni comparten una misma línea de pago.
 */
data class OpcionMetodoPagoUi(
    val id: String,
    val tipoId: String,
    val nombre: String,
    val icono: ImageVector,
    val instancia: InstanciaPago?,
    /** Color de marca del tipo fijo (verde efectivo, violeta Yape…); tiñe su tarjeta. */
    val colorMarca: Color = Color.Unspecified
)

/** True si la línea de pago ya usa esta opción concreta (instancia o tipo legado). */
internal fun PagoVenta.usaOpcion(opt: OpcionMetodoPagoUi): Boolean =
    if (instanciaId.isNotBlank()) instanciaId == opt.instancia?.id
    else tipoId == opt.tipoId

/**
 * Panel de cobro con múltiples métodos de pago combinados (Pago Mixto).
 * Permite desglosar el total en varios pagos (ej: mitad en efectivo, mitad en Yape)
 * con balance financiero en tiempo real.
 */
@Composable
fun PanelPagoMixto(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    opcionesDisponibles: List<OpcionMetodoPagoUi>,
    onActualizarLineas: (List<PagoVenta>) -> Unit
) {
    var metodoNuevoId by remember(opcionesDisponibles) {
        mutableStateOf(opcionesDisponibles.firstOrNull()?.id.orEmpty())
    }
    var montoNuevoInput by remember { mutableStateOf("") }
    var errorMonto by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Resumen contable
        val hayErrorPago = uiState.hayExcesoNoEfectivo || !uiState.todosMetodosActivos
        val colorResumen = if (hayErrorPago) FDColors.Error.copy(alpha = 0.08f) else if (uiState.montoFaltante <= 0.009) FDColors.SuccessSubtle else FDColors.WarningSubtle
        val bordeResumen = if (hayErrorPago) FDColors.Error.copy(alpha = 0.45f) else if (uiState.montoFaltante <= 0.009) FDColors.Success.copy(alpha = 0.4f) else FDColors.Warning.copy(alpha = 0.4f)

        Surface(
            color = colorResumen,
            shape = FDShapes.Small,
            border = BorderStroke(1.dp, bordeResumen),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Cubierto", style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FDColors.TextSecondary))
                    Text(
                        "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.sumaPagos)}",
                        style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val tituloDer = if (hayErrorPago) "Revisar" else if (uiState.vuelto > 0.0) "Vuelto" else "Faltante"
                    val colorDer = if (hayErrorPago) FDColors.Error else if (uiState.vuelto > 0.0) FDColors.Success else if (uiState.montoFaltante > 0) FDColors.Warning else FDColors.TextSecondary
                    val montoDer = if (uiState.hayExcesoNoEfectivo) uiState.excesoNoEfectivo else if (uiState.vuelto > 0.0) uiState.vuelto else uiState.montoFaltante
                    Text(
                        tituloDer,
                        style = FDType.Caption.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorDer
                        )
                    )
                    Text(
                        "$simboloMoneda ${String.format(Locale.US, "%.2f", montoDer)}",
                        style = FDType.Numeric.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = colorDer
                        )
                    )
                }
            }
        }

        // Mensaje contable
        if (!uiState.todosMetodosActivos) {
            Text(
                "Un medio agregado ya no está activo en esta sucursal. Quítalo y elige uno activo.",
                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = FDColors.Error
            )
        } else if (uiState.hayExcesoNoEfectivo) {
            Text(
                "Yape / Plin / Tarjeta no pueden pasar el total (exceso $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.excesoNoEfectivo)}). Cobra lo exacto o combina el resto con efectivo.",
                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = FDColors.Error
            )
        } else if (uiState.lineasPago.isEmpty()) {
            Text(
                "Elige un medio y toca + Añadir. Puedes combinar varios hasta cubrir el total.",
                style = FDType.Caption.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary
            )
        } else if (uiState.montoFaltante > 0.009) {
            Text(
                "Faltan $simboloMoneda ${String.format(Locale.US, "%.2f", uiState.montoFaltante)}. Agrega otro medio.",
                style = FDType.Caption.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary
            )
        }

        // 1. Lista de pagos ya agregados
        if (uiState.lineasPago.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                uiState.lineasPago.forEachIndexed { idx, p ->
                    val tipoInfo = TIPOS_PAGO_FIJOS.firstOrNull { it.id == p.tipoId }
                    val iconoLinea = tipoInfo?.icono ?: Icons.Outlined.Payments

                    Surface(
                        color = FDColors.InputBackground,
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = iconoLinea,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = p.nombreMetodo,
                                    style = FDType.Body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (p.numeroOperacion.isNotBlank()) {
                                    Text(
                                        text = "(Op: ${p.numeroOperacion})",
                                        style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", p.monto)}",
                                    style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Black)
                                )
                                IconButton(
                                    onClick = {
                                        val l = uiState.lineasPago.toMutableList().apply { removeAt(idx) }
                                        onActualizarLineas(l)
                                    },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Eliminar línea",
                                        tint = FDColors.TextTertiary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Formulario de Método y Monto (si falta saldo por cubrir)
        if (uiState.montoFaltante > 0.009 || uiState.lineasPago.isEmpty()) {
            LaunchedEffect(opcionesDisponibles) {
                if (opcionesDisponibles.none { it.id == metodoNuevoId }) {
                    metodoNuevoId = opcionesDisponibles.firstOrNull()?.id.orEmpty()
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "PASO 1 · Elige el medio",
                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextTertiary
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    opcionesDisponibles.chunked(2).forEach { fila ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            fila.forEach { opt ->
                                val sel = metodoNuevoId == opt.id
                                val yaAgregado = uiState.lineasPago.any { it.usaOpcion(opt) }
                                Surface(
                                    onClick = {
                                        metodoNuevoId = opt.id
                                        val falta = uiState.montoFaltante
                                        montoNuevoInput = String.format(
                                            Locale.US, "%.2f",
                                            if (falta > 0.009) falta else uiState.total
                                        )
                                    },
                                    color = if (sel) FDColors.Primary else FDColors.InputBackground,
                                    shape = FDShapes.Small,
                                    border = BorderStroke(
                                        1.dp,
                                        if (sel) FDColors.Primary else if (yaAgregado) FDColors.Success.copy(alpha = 0.5f) else FDColors.Border.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = opt.icono,
                                                contentDescription = null,
                                                tint = if (sel) FDColors.PrimaryText else if (yaAgregado) FDColors.Success else FDColors.TextSecondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            if (yaAgregado) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = if (sel) FDColors.PrimaryText else FDColors.Success,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                            Text(
                                                opt.nombre,
                                                style = FDType.Label.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (sel) FDColors.PrimaryText else FDColors.TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (fila.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                Text(
                    "Si repites la misma cuenta, se actualiza su monto; otra cuenta del mismo tipo se agrega aparte.",
                    style = FDType.Caption.copy(fontSize = 10.5.sp),
                    color = FDColors.TextTertiary
                )
                Text(
                    "PASO 2 · Pon el monto y añade",
                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextTertiary
                )

                val optSeleccionada = opcionesDisponibles.firstOrNull { it.id == metodoNuevoId }
                val controllerVioraMixto = LocalVioraKeyboardController.current
                val focusManagerMixto = LocalFocusManager.current
                fun intentarAgregarLinea(): Boolean {
                    val m = MontoFormateador.normalizarMontoEstricto(montoNuevoInput)
                    if (m == null) {
                        errorMonto = "Monto inválido"
                        return false
                    }
                    val metodoActualId = metodoNuevoId.ifBlank { optSeleccionada?.id.orEmpty() }
                    if (m <= 0.0 || metodoActualId.isBlank()) return false
                    val optSel = opcionesDisponibles.firstOrNull { it.id == metodoActualId }
                        ?: return false
                    val nuevaLinea = PagoVenta(
                        tipoId = optSel.tipoId,
                        instanciaId = optSel.instancia?.id ?: "",
                        nombreMetodo = optSel.nombre,
                        monto = m,
                        numeroOperacion = ""
                    )
                    val indexExistente = uiState.lineasPago.indexOfFirst { it.usaOpcion(optSel) }
                    val lineasActualizadas = if (indexExistente >= 0) {
                        uiState.lineasPago.toMutableList().apply {
                            this[indexExistente] = nuevaLinea
                        }
                    } else {
                        uiState.lineasPago + nuevaLinea
                    }
                    onActualizarLineas(lineasActualizadas)
                    montoNuevoInput = ""

                    // Primero invita a otro TIPO de pago (efectivo → Yape);
                    // solo si no queda otro tipo ofrece otra cuenta del mismo tipo.
                    val siguienteOpt = opcionesDisponibles.firstOrNull { opt ->
                        opt.id != metodoActualId &&
                            opt.tipoId != optSel.tipoId &&
                            lineasActualizadas.none { linea -> linea.usaOpcion(opt) }
                    } ?: opcionesDisponibles.firstOrNull { opt ->
                        opt.id != metodoActualId &&
                            lineasActualizadas.none { linea -> linea.usaOpcion(opt) }
                    }
                    if (siguienteOpt != null) {
                        metodoNuevoId = siguienteOpt.id
                    }
                    errorMonto = null
                    return true
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FDTextField(
                        value = montoNuevoInput,
                        onValueChange = {
                            montoNuevoInput = it
                            errorMonto = null
                        },
                        label = "Monto (${optSeleccionada?.nombre ?: "Pago"})",
                        placeholder = String.format(Locale.US, "%.2f", uiState.montoFaltante),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        alListo = {
                            if (montoNuevoInput.isBlank() || intentarAgregarLinea()) {
                                controllerVioraMixto?.cerrar()
                                focusManagerMixto.clearFocus(force = true)
                            }
                        },
                        mostrarLimpiar = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { intentarAgregarLinea() },
                        shape = FDShapes.Small,
                        colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary, contentColor = FDColors.PrimaryText),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text("+ Añadir", style = FDType.Label.copy(fontWeight = FontWeight.Bold, fontSize = 11.5.sp))
                    }
                }
                if (errorMonto != null) {
                    Text(
                        errorMonto.orEmpty(),
                        style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.Error
                    )
                }
            }
        }
    }
}
