package com.app.administradorfarmadon.ventas.cierrecaja.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.cierrecaja.apertura.ui.DialogoAperturaCaja
import com.app.administradorfarmadon.ventas.cierrecaja.arqueo.ui.PanelArqueoDenominaciones
import com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui.DialogoConfirmarCierre
import com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui.PanelResumenCierre
import com.app.administradorfarmadon.ventas.cierrecaja.logica.CierreCajaViewModel
import com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui.DialogoAjusteCierre
import com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui.DialogoMovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.ui.POSEstadoBar
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * PANTALLA PRINCIPAL DE ARQUEO Y CIERRE DE CAJA (R1, R3, R8, R14).
 * Rediseñada fielmente al estándar Apple Human Interface Guidelines (index.html):
 * - Se elimina la cabecera pesada de botones (Cierre, Movimientos, Historial)
 * - Línea de metadatos del turno minimalista (Turno, Caja, Apertura, Fondo)
 * - Distribución en dos tarjetas Apple (Paso 1: Conteo de gaveta / Paso 2: Liquidación y cierre)
 * - Vista de turno cerrado centrada con resumen de acta
 */
@Composable
fun SubmoduloCierreCaja(
    simboloMoneda: String = "S/",
    viewModel: CierreCajaViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.reconectar()
    }
    LaunchedEffect(uiState.estadoCaja.sesionId) {
        viewModel.setObservacionesTexto("")
    }

    LaunchedEffect(uiState.mensajeExito) {
        if (uiState.mensajeExito != null) {
            delay(4000)
            viewModel.limpiarNotificaciones()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ESTADO: ACTA DE TURNO RECIÉN CERRADO (Pantalla de éxito centrada estilo Apple)
            if (uiState.sesionCerradaResultado != null) {
                val sesion = uiState.sesionCerradaResultado!!
                fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)),
                        modifier = Modifier
                            .widthIn(max = 480.dp)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (FDColors.isDark) Color(0xFF1A3320) else Color(0xFFE8F5E9),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF2E7D32),
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "CIERRE COMPLETADO",
                                    fontFamily = InterPremium,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.14.sp,
                                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Turno cerrado",
                                    fontFamily = InterPremium,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.4).sp,
                                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Caja A1 · ${sesion.cierreLegible}",
                                    fontFamily = InterPremium,
                                    fontSize = 13.5.sp,
                                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                                )
                            }

                            Surface(
                                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE8E8ED)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "Total contado",
                                            fontFamily = InterPremium,
                                            fontSize = 13.5.sp,
                                            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                                        )
                                        Text(
                                            formatearMoneda(sesion.efectivoContado),
                                            fontFamily = InterPremium,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "Diferencia",
                                            fontFamily = InterPremium,
                                            fontSize = 13.5.sp,
                                            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                                        )
                                        Text(
                                            formatearMoneda(sesion.diferenciaEfectivo),
                                            fontFamily = InterPremium,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.imprimirReporteCierre(context, sesion) },
                                    enabled = !uiState.imprimiendoReporte,
                                    shape = CircleShape,
                                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Print,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (uiState.imprimiendoReporte) "Imprimiendo..." else "Imprimir reporte",
                                        fontFamily = InterPremium,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                    )
                                }

                                Button(
                                    onClick = { viewModel.descartarResultadoCierre() },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0071E3)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Text(
                                        "Continuar",
                                        fontFamily = InterPremium,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (uiState.cargando && !uiState.estaAbierta) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFF0071E3), strokeWidth = 2.5.dp)
                }
            } else if (!uiState.estaAbierta) {
                // ESTADO: CAJA CERRADA (Estilo Apple limpio y amigable)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)),
                        modifier = Modifier
                            .widthIn(max = 480.dp)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Surface(
                                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
                                shape = CircleShape,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Caja Cerrada",
                                    fontFamily = InterPremium,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.4).sp,
                                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Para iniciar las ventas del turno, registra la apertura con el fondo inicial en gaveta.",
                                    fontFamily = InterPremium,
                                    fontSize = 13.5.sp,
                                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
                                    lineHeight = 18.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }

                            Button(
                                onClick = { viewModel.abrirDialogoApertura() },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0071E3)),
                                modifier = Modifier
                                    .fillMaxWidth(0.8f)
                                    .height(44.dp),
                                enabled = !uiState.procesandoAccion
                            ) {
                                Icon(Icons.Default.VpnKey, null, modifier = Modifier.size(16.dp), tint = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Aperturar caja",
                                    fontFamily = InterPremium,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            } else {
                // ESTADO: CAJA ABIERTA -> EXACTO AL DISEÑO APPLE INDEX.HTML

                // 1. Línea de metadatos sutil (turn-line) - CERO CABECERA PESADA
                LineaMetadatosTurnoApple(
                    sesionId = uiState.estadoCaja.sesionId,
                    cajero = uiState.estadoCaja.abiertoPorNombre.ifBlank { "Personal activo" },
                    fechaApertura = uiState.estadoCaja.fechaAperturaLegible(),
                    fondoInicial = uiState.estadoCaja.fondoInicial,
                    simboloMoneda = simboloMoneda
                )

                // Aviso de turno vencido si aplica (subtle pill)
                if (uiState.estadoCaja.esTurnoVencido) {
                    Surface(
                        color = if (FDColors.isDark) Color(0xFF332000) else Color(0xFFFFF9E6),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.5.dp, Color(0xFFFF9500).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.LockClock,
                                contentDescription = null,
                                tint = if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFB45309),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Turno vencido: al liquidar, el cierre se registrará con la fecha real del turno.",
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFB45309)
                            )
                        }
                    }
                }

                // 2. WORKSPACE: DOS TARJETAS APPLE (50% / 50%)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // PANEL IZQUIERDO: PASO 1 CONTEO EN GAVETA
                    Surface(
                        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)),
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxHeight()
                    ) {
                        PanelArqueoDenominaciones(
                            uiState = uiState,
                            simboloMoneda = simboloMoneda,
                            onActualizarDenominacion = { denom, cant ->
                                viewModel.actualizarDenominacion(denom, cant)
                            }
                        )
                    }

                    // PANEL DERECHO: PASO 2 LIQUIDACIÓN Y CIERRE
                    Surface(
                        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)),
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                    ) {
                        PanelResumenCierre(
                            uiState = uiState,
                            simboloMoneda = simboloMoneda,
                            observacionesTexto = uiState.observacionesTexto,
                            onObservacionesChange = { viewModel.setObservacionesTexto(it) },
                            onConfirmarCierre = { viewModel.abrirDialogoConfirmarCierre() },
                            onAbrirIngreso = { viewModel.abrirDialogoMovimiento(MovimientoCaja.TIPO_INGRESO) },
                            onAbrirRetiro = { viewModel.abrirDialogoMovimiento(MovimientoCaja.TIPO_RETIRO) }
                        )
                    }
                }
            }

            // Notificaciones de error o éxito
            when {
                uiState.error != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.PELIGRO,
                        mensaje = uiState.error ?: "",
                        textoAccion = "Reintentar",
                        onAccion = { viewModel.reconectar() },
                        onCerrar = { viewModel.limpiarNotificaciones() }
                    )
                }
                uiState.mensajeExito != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.EXITO,
                        mensaje = uiState.mensajeExito ?: ""
                    )
                }
            }
        }

        // DIÁLOGOS MODULARES
        if (uiState.mostrarDialogoApertura) {
            DialogoAperturaCaja(
                simboloMoneda = simboloMoneda,
                procesando = uiState.procesandoAccion,
                error = uiState.error,
                onDismiss = { viewModel.cerrarDialogoApertura() },
                onConfirmar = { fondo -> viewModel.abrirCaja(fondo) }
            )
        }

        if (uiState.mostrarDialogoMovimiento) {
            DialogoMovimientoCaja(
                tipoInicial = uiState.tipoMovimientoManual,
                movimientos = uiState.movimientos,
                totalIngresos = uiState.estadoCaja.ingresos,
                totalRetiros = uiState.estadoCaja.retiros,
                simboloMoneda = simboloMoneda,
                procesando = uiState.procesandoAccion,
                error = uiState.error,
                onDismiss = { viewModel.cerrarDialogoMovimiento() },
                onConfirmarConObservacion = { monto, motivo, obs, tipo ->
                    viewModel.registrarMovimientoManual(monto, motivo, obs, tipo)
                }
            )
        }

        if (uiState.mostrarDialogoAjusteCierre) {
            DialogoAjusteCierre(
                simboloMoneda = simboloMoneda,
                direccion = uiState.direccionAjusteCierre,
                onDireccionChange = { viewModel.setDireccionAjusteCierre(it) },
                procesando = uiState.procesandoAccion,
                error = uiState.error,
                onDismiss = { viewModel.cerrarDialogoAjusteCierre() },
                onConfirmar = { dir, monto, motivo, obs ->
                    viewModel.registrarAjusteCierre(dir, monto, motivo, obs)
                }
            )
        }

        if (uiState.mostrarDialogoConfirmarCierre) {
            DialogoConfirmarCierre(
                simboloMoneda = simboloMoneda,
                esperado = uiState.estadoCaja.efectivoEsperado,
                contado = uiState.totalContado,
                diferencia = uiState.diferenciaEfectivo,
                observaciones = uiState.observacionesTexto,
                procesando = uiState.procesandoAccion,
                error = uiState.error,
                ventasEnPausa = uiState.ventasEnPausa,
                sesionId = uiState.estadoCaja.sesionId,
                cajaNombre = "A1",
                onDismiss = { viewModel.cerrarDialogoConfirmarCierre() },
                onConfirmar = { viewModel.cerrarCaja(uiState.observacionesTexto) }
            )
        }
    }
}

/**
 * Línea de metadatos sutil y elegante estilo Apple (turn-line de index.html):
 * Reemplaza la antigua cabecera pesada con una fila limpia que ocupa apenas 24dp de altura.
 */
@Composable
private fun LineaMetadatosTurnoApple(
    sesionId: String,
    cajero: String,
    fechaApertura: String,
    fondoInicial: Double,
    simboloMoneda: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Turno",
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
        )
        Text(
            text = "#${sesionId.takeLast(4).ifBlank { "1042" }}",
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )

        SeparadorPuntoApple()

        Text(
            text = "Caja",
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
        )
        Text(
            text = "A1",
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )

        SeparadorPuntoApple()

        Text(
            text = "Cajero",
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
        )
        Text(
            text = cajero,
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )

        SeparadorPuntoApple()

        Text(
            text = "Apertura",
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
        )
        Text(
            text = fechaApertura,
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )

        SeparadorPuntoApple()

        Text(
            text = "Fondo",
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
        )
        Text(
            text = String.format(Locale.US, "%s %.2f", simboloMoneda, fondoInicial),
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )

        Spacer(Modifier.weight(1f))

        // Badge sutil de Turno Abierto
        Surface(
            shape = CircleShape,
            color = if (FDColors.isDark) Color(0xFF1A3320) else Color(0xFFE8F5E9),
            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF30D158).copy(alpha = 0.4f) else Color(0xFF81C784)),
            modifier = Modifier.height(24.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF2E7D32), CircleShape)
                )
                Text(
                    text = "Turno abierto",
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF2E7D32)
                )
            }
        }
    }
}

@Composable
private fun SeparadorPuntoApple() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(11.dp)
            .background(if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7))
    )
}
