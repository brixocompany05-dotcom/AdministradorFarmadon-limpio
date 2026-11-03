package com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.ui.FDMotivoDropdown
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Diálogo premium de Movimientos de Caja (Ingresos y Egresos) estilo Apple iPadOS.
 * Diseñado bajo arquitectura modular y mantenible (Reglas R23 y R25):
 * - Encabezado y cinta superior de KPIs (Ingresos, Egresos, Efecto Neto)
 * - Columna Izquierda: Formulario ágil con selector segmentado, atajos de monto y selector de motivo
 * - Columna Derecha: Historial en vivo del turno con filtros rápidos (Todos, Ingresos, Egresos)
 */
@Composable
fun DialogoMovimientoCaja(
    tipoInicial: String = MovimientoCaja.TIPO_INGRESO,
    movimientos: List<MovimientoCaja> = emptyList(),
    totalIngresos: Double = 0.0,
    totalRetiros: Double = 0.0,
    simboloMoneda: String = "S/",
    procesando: Boolean = false,
    error: String? = null,
    onDismiss: () -> Unit,
    onConfirmarConObservacion: (monto: Double, motivo: String, observacion: String, tipo: String) -> Unit
) {
    var tipoActual by remember(tipoInicial) {
        mutableStateOf(if (tipoInicial == MovimientoCaja.TIPO_RETIRO) MovimientoCaja.TIPO_RETIRO else MovimientoCaja.TIPO_INGRESO)
    }

    val motivosDisponibles = remember(tipoActual) {
        if (tipoActual == MovimientoCaja.TIPO_INGRESO) CatalogoMotivosCaja.MOTIVOS_INGRESO else CatalogoMotivosCaja.MOTIVOS_EGRESO
    }

    var montoTexto by remember { mutableStateOf("") }
    var motivoTexto by remember(tipoActual) { mutableStateOf(motivosDisponibles.firstOrNull() ?: "") }
    var observacionTexto by remember { mutableStateOf("") }
    var filtroHistorial by remember { mutableStateOf("TODOS") }

    val montoParsed = MontoFormateador.normalizarMontoEstricto(montoTexto)
    val montoValido = montoParsed != null && montoParsed > 0.0
    val pideObservacion = motivoTexto.trim().startsWith("Otro", ignoreCase = true)
    val observacionOk = !pideObservacion || observacionTexto.trim().length >= 4
    val listoParaGuardar = !procesando && montoValido && motivoTexto.isNotBlank() && observacionOk
    val neto = totalIngresos - totalRetiros

    // Filtrar movimientos según el selector en memoria (cero llamadas extra a Firebase)
    val movimientosFiltrados = remember(movimientos, filtroHistorial) {
        when (filtroHistorial) {
            "INGRESOS" -> movimientos.filter { it.tipo == MovimientoCaja.TIPO_INGRESO || (it.tipo == MovimientoCaja.TIPO_AJUSTE_CIERRE && it.direccion == MovimientoCaja.AJUSTE_SUMA) }
            "EGRESOS" -> movimientos.filter { it.tipo == MovimientoCaja.TIPO_RETIRO || (it.tipo == MovimientoCaja.TIPO_AJUSTE_CIERRE && it.direccion == MovimientoCaja.AJUSTE_RESTA) }
            else -> movimientos.filter { it.tipo == MovimientoCaja.TIPO_INGRESO || it.tipo == MovimientoCaja.TIPO_RETIRO || it.tipo == MovimientoCaja.TIPO_AJUSTE_CIERRE }
        }
    }

    Dialog(
        onDismissRequest = { if (!procesando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)),
            shadowElevation = 0.dp,
            modifier = Modifier
                .widthIn(max = 940.dp)
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Encabezado Apple
                EncabezadoDialogoMovimiento(onDismiss = onDismiss)

                HorizontalDivider(
                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED),
                    thickness = 0.5.dp
                )

                // 2. Cinta superior de KPIs
                CintaKpisMovimiento(
                    totalIngresos = totalIngresos,
                    totalRetiros = totalRetiros,
                    neto = neto,
                    simboloMoneda = simboloMoneda
                )

                HorizontalDivider(
                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED),
                    thickness = 0.5.dp
                )

                // 3. Dos columnas principales (Formulario 44% vs Historial 56%)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    ColumnaFormularioNuevoMovimiento(
                        tipoActual = tipoActual,
                        onTipoChange = { nuevoTipo ->
                            tipoActual = nuevoTipo
                            motivoTexto = if (nuevoTipo == MovimientoCaja.TIPO_INGRESO) {
                                CatalogoMotivosCaja.MOTIVOS_INGRESO.firstOrNull() ?: ""
                            } else {
                                CatalogoMotivosCaja.MOTIVOS_EGRESO.firstOrNull() ?: ""
                            }
                        },
                        montoTexto = montoTexto,
                        onMontoChange = { montoTexto = it },
                        motivoTexto = motivoTexto,
                        onMotivoChange = { motivoTexto = it },
                        motivosDisponibles = motivosDisponibles,
                        observacionTexto = observacionTexto,
                        onObservacionChange = { observacionTexto = it },
                        pideObservacion = pideObservacion,
                        simboloMoneda = simboloMoneda,
                        error = error,
                        procesando = procesando,
                        listoParaGuardar = listoParaGuardar,
                        onConfirmar = {
                            val monto = MontoFormateador.normalizarMontoEstricto(montoTexto) ?: 0.0
                            onConfirmarConObservacion(monto, motivoTexto, observacionTexto.trim(), tipoActual)
                        },
                        modifier = Modifier.weight(0.44f)
                    )

                    // Divisor vertical fino
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(0.5.dp)
                            .background(if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED))
                    )

                    ColumnaHistorialMovimientosTurno(
                        movimientosFiltrados = movimientosFiltrados,
                        filtroHistorial = filtroHistorial,
                        onFiltroChange = { filtroHistorial = it },
                        simboloMoneda = simboloMoneda,
                        modifier = Modifier.weight(0.56f)
                    )
                }
            }
        }
    }
}

/**
 * Encabezado superior del diálogo estilo Apple
 */
@Composable
private fun EncabezadoDialogoMovimiento(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "Movimientos de Caja (Ingresos y Egresos)",
                fontFamily = InterPremium,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.4).sp,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
            )
            Text(
                text = "Registra aportes o retiros de efectivo y supervisa en vivo el impacto en gaveta.",
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
            )
        }

        Surface(
            onClick = onDismiss,
            shape = CircleShape,
            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cerrar",
                    tint = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF6E6E73),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Cinta superior de métricas (Ingresos, Egresos, Efecto Neto)
 */
@Composable
private fun CintaKpisMovimiento(
    totalIngresos: Double,
    totalRetiros: Double,
    neto: Double,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    fun formatMoneda(m: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, m)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (FDColors.isDark) Color(0xFF141416) else Color(0xFFF5F5F7))
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TarjetaKpiMovimiento(
            label = "Ingresos del turno",
            valor = "+${formatMoneda(totalIngresos)}",
            valorColor = if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF34C759),
            modifier = Modifier.weight(1f)
        )
        TarjetaKpiMovimiento(
            label = "Egresos / Retiros",
            valor = "−${formatMoneda(totalRetiros)}",
            valorColor = if (FDColors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30),
            modifier = Modifier.weight(1f)
        )
        TarjetaKpiMovimiento(
            label = "Efecto neto en gaveta",
            valor = (if (neto >= 0) "+" else "−") + formatMoneda(abs(neto)),
            valorColor = Color(0xFF0071E3),
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Columna izquierda: Formulario de captura ágil de movimientos
 */
@Composable
private fun ColumnaFormularioNuevoMovimiento(
    tipoActual: String,
    onTipoChange: (String) -> Unit,
    montoTexto: String,
    onMontoChange: (String) -> Unit,
    motivoTexto: String,
    onMotivoChange: (String) -> Unit,
    motivosDisponibles: List<String>,
    observacionTexto: String,
    onObservacionChange: (String) -> Unit,
    pideObservacion: Boolean,
    simboloMoneda: String,
    error: String?,
    procesando: Boolean,
    listoParaGuardar: Boolean,
    onConfirmar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val esIngreso = tipoActual == MovimientoCaja.TIPO_INGRESO

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(if (FDColors.isDark) Color(0xFF222224) else Color(0xFFFAFAFC))
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "NUEVO MOVIMIENTO",
            fontFamily = InterPremium,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.12.sp,
            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
        )

        // Conmutador Segmentado Apple (Ingreso vs Egreso)
        Surface(
            shape = CircleShape,
            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SegmentoTipoBoton(
                    texto = "+ Ingreso a caja",
                    activo = esIngreso,
                    activoColor = if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF2E7D32),
                    onClick = { onTipoChange(MovimientoCaja.TIPO_INGRESO) },
                    modifier = Modifier.weight(1f)
                )
                SegmentoTipoBoton(
                    texto = "− Egreso / Retiro",
                    activo = !esIngreso,
                    activoColor = if (FDColors.isDark) Color(0xFFFF453A) else Color(0xFFC62828),
                    onClick = { onTipoChange(MovimientoCaja.TIPO_RETIRO) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Campo Monto
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Monto",
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                border = BorderStroke(1.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = simboloMoneda,
                        fontFamily = InterPremium,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                    )

                    BasicTextField(
                        value = montoTexto,
                        onValueChange = onMontoChange,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        textStyle = TextStyle(
                            fontFamily = InterPremium,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                        ),
                        cursorBrush = SolidColor(Color(0xFF0071E3)),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Atajos rápidos de monto de un solo toque
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(10.0, 20.0, 50.0, 100.0).forEach { valorAtajo ->
                    Surface(
                        onClick = { onMontoChange(String.format(Locale.US, "%.2f", valorAtajo)) },
                        shape = CircleShape,
                        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$simboloMoneda ${valorAtajo.toInt()}",
                                fontFamily = InterPremium,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                            )
                        }
                    }
                }
            }
        }

        // Selector de Motivo
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Motivo",
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
            )

            FDMotivoDropdown(
                label = "",
                motivos = motivosDisponibles,
                seleccionado = motivoTexto,
                onSeleccionar = onMotivoChange,
                enabled = !procesando,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Campo Detalle / Justificación
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (pideObservacion) "Detalle obligatorio" else "Detalle o justificación (opcional)",
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (pideObservacion) Color(0xFFFF9500) else (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F))
            )

            OutlinedTextField(
                value = observacionTexto,
                onValueChange = onObservacionChange,
                placeholder = {
                    Text(
                        text = if (esIngreso) "Ej.: Sencillo traído de administración" else "Ej.: Pago de agua y bolsas para mostrador",
                        fontFamily = InterPremium,
                        fontSize = 13.sp,
                        color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                    )
                },
                maxLines = 2,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                    unfocusedContainerColor = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                    focusedBorderColor = Color(0xFF0071E3),
                    unfocusedBorderColor = if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7),
                    focusedTextColor = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                    unfocusedTextColor = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Error si existe
        if (error != null) {
            Text(
                text = error,
                fontFamily = InterPremium,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFFFF3B30)
            )
        }

        Spacer(Modifier.weight(1f))

        // Botón de Acción Guardar
        Button(
            onClick = onConfirmar,
            enabled = listoParaGuardar,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (esIngreso) Color(0xFF34C759) else Color(0xFFFF3B30),
                disabledContainerColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
                contentColor = Color.White,
                disabledContentColor = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        ) {
            if (procesando) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Guardando...",
                    fontFamily = InterPremium,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Icon(
                    imageVector = if (esIngreso) Icons.Default.Add else Icons.Default.Remove,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (esIngreso) "+ Guardar Ingreso" else "− Guardar Retiro",
                    fontFamily = InterPremium,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Columna derecha: Historial en vivo del turno con filtros de categoría
 */
@Composable
private fun ColumnaHistorialMovimientosTurno(
    movimientosFiltrados: List<MovimientoCaja>,
    filtroHistorial: String,
    onFiltroChange: (String) -> Unit,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabecera del Historial con Filtros
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "HISTORIAL DEL TURNO",
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.12.sp,
                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                )
                Text(
                    text = "(${movimientosFiltrados.size})",
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                )
            }

            // Filtros rápidos
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FiltroTabApple(
                    texto = "Todos",
                    activo = filtroHistorial == "TODOS",
                    onClick = { onFiltroChange("TODOS") }
                )
                FiltroTabApple(
                    texto = "Ingresos",
                    activo = filtroHistorial == "INGRESOS",
                    onClick = { onFiltroChange("INGRESOS") }
                )
                FiltroTabApple(
                    texto = "Egresos",
                    activo = filtroHistorial == "EGRESOS",
                    onClick = { onFiltroChange("EGRESOS") }
                )
            }
        }

        // Lista de Movimientos o Estado Vacío
        if (movimientosFiltrados.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Sin movimientos en esta categoría",
                        fontFamily = InterPremium,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                    )
                    Text(
                        text = "Los aportes y retiros registrados aparecerán aquí en tiempo real.",
                        fontFamily = InterPremium,
                        fontSize = 12.sp,
                        color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(movimientosFiltrados) { mov ->
                    TarjetaItemMovimientoApple(
                        movimiento = mov,
                        simboloMoneda = simboloMoneda
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta de métrica individual para la cinta superior estilo Apple
 */
@Composable
private fun TarjetaKpiMovimiento(
    label: String,
    valor: String,
    valorColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label.uppercase(Locale.getDefault()),
                fontFamily = InterPremium,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.08.sp,
                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
            )
            Text(
                text = valor,
                fontFamily = InterPremium,
                fontSize = 17.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                color = valorColor
            )
        }
    }
}

/**
 * Segmento del conmutador de tipo de movimiento Apple (pill)
 */
@Composable
private fun SegmentoTipoBoton(
    texto: String,
    activo: Boolean,
    activoColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (activo) (if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White) else Color.Transparent,
        border = if (activo) BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7)) else null,
        modifier = modifier.fillMaxHeight()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = texto,
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                color = if (activo) activoColor else (if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73))
            )
        }
    }
}

/**
 * Botón de filtro de categoría para el historial
 */
@Composable
private fun FiltroTabApple(
    texto: String,
    activo: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (activo) (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)) else (if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7)),
        modifier = Modifier.height(26.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = texto,
                fontFamily = InterPremium,
                fontSize = 11.5.sp,
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                color = if (activo) (if (FDColors.isDark) Color(0xFF1D1D1F) else Color.White) else (if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73))
            )
        }
    }
}

/**
 * Tarjeta individual de movimiento en la lista del historial estilo Apple
 */
@Composable
private fun TarjetaItemMovimientoApple(
    movimiento: MovimientoCaja,
    simboloMoneda: String
) {
    val esIngreso = movimiento.tipo == MovimientoCaja.TIPO_INGRESO ||
            (movimiento.tipo == MovimientoCaja.TIPO_AJUSTE_CIERRE && movimiento.direccion == MovimientoCaja.AJUSTE_SUMA)

    val horaFormateada = remember(movimiento.fechaMs) {
        if (movimiento.fechaMs > 0) {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(movimiento.fechaMs))
        } else ""
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE8E8ED)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Icono circular + Metadatos
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (esIngreso) (if (FDColors.isDark) Color(0xFF1A3320) else Color(0xFFE8F5E9)) else (if (FDColors.isDark) Color(0xFF330B0B) else Color(0xFFFEEBEE)),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (esIngreso) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                            contentDescription = null,
                            tint = if (esIngreso) (if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF34C759)) else (if (FDColors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = movimiento.motivo,
                        fontFamily = InterPremium,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                    )

                    val detalle = if (movimiento.observacion.isNotBlank()) {
                        "${movimiento.usuarioNombre.ifBlank { "Personal" }} · \"${movimiento.observacion}\""
                    } else {
                        "${movimiento.cajaId.ifBlank { "Caja A1" }} · ${movimiento.usuarioNombre.ifBlank { "Personal" }}"
                    }

                    Text(
                        text = detalle,
                        fontFamily = InterPremium,
                        fontSize = 11.5.sp,
                        color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                    )
                }
            }

            // Monto + Hora
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = (if (esIngreso) "+" else "−") + String.format(Locale.US, "%s %.2f", simboloMoneda, movimiento.monto),
                    fontFamily = InterPremium,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (esIngreso) (if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF34C759)) else (if (FDColors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30))
                )

                if (horaFormateada.isNotBlank()) {
                    Text(
                        text = horaFormateada,
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                    )
                }
            }
        }
    }
}
