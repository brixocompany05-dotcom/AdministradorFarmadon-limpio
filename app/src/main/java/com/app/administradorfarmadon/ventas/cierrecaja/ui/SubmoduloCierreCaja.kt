package com.app.administradorfarmadon.ventas.cierrecaja.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.cierrecaja.apertura.ui.AperturaTurnoConAviso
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
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.Edit2
import compose.icons.feathericons.Trash2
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
    esVisible: Boolean = true,
    viewModel: CierreCajaViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.reconectar()
    }
    // Al volver a esta pestaña, cualquier escucha caída por un error
    // transitorio se levanta de nuevo: ningún dato visible queda viejo.
    LaunchedEffect(esVisible) {
        if (esVisible) viewModel.reconectar()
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
                            val filtroResultado = com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui.FiltrosAnimacionCierre.clasificarResultado(
                                diferenciaEfectivo = sesion.diferenciaEfectivo,
                                huboError = false
                            )
                            com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui.AnimacionCierreCaja.Resultado(
                                filtro = filtroResultado
                            )

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = when (filtroResultado) {
                                        com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui.FiltroResultadoCierre.EXITO_FALTANTE -> "CIERRE COMPLETADO · CON FALTANTE"
                                        com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui.FiltroResultadoCierre.EXITO_SOBRANTE -> "CIERRE COMPLETADO · CON SOBRANTE"
                                        else -> "CIERRE COMPLETADO"
                                    },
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

                            val cuadraCierre = kotlin.math.abs(sesion.diferenciaEfectivo) < 0.01
                            val faltaCierre = sesion.diferenciaEfectivo < -0.01
                            val colorDifCierre = when {
                                cuadraCierre -> Color(0xFF34C759)
                                faltaCierre -> Color(0xFFFF9500)
                                else -> Color(0xFF0071E3)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            "CONTADO",
                                            fontFamily = InterPremium,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                                        )
                                        Text(
                                            formatearMoneda(sesion.efectivoContado),
                                            fontFamily = InterPremium,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                        )
                                    }
                                }
                                Surface(
                                    color = colorDifCierre.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            when {
                                                cuadraCierre -> "¡CUADRÓ!"
                                                faltaCierre -> "FALTÓ"
                                                else -> "SOBRÓ"
                                            },
                                            fontFamily = InterPremium,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colorDifCierre
                                        )
                                        Text(
                                            formatearMoneda(kotlin.math.abs(sesion.diferenciaEfectivo)),
                                            fontFamily = InterPremium,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colorDifCierre,
                                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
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
                    CargaApple(color = Color(0xFF0071E3), strokeWidth = 2.5.dp)
                }
            } else if (!uiState.estaAbierta) {
                // ESTADO: CAJA CERRADA (Tarjeta Única Directa - Cero paneles encimados R18, R25, R29)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AperturaTurnoConAviso(
                        simboloMoneda = simboloMoneda,
                        procesando = uiState.procesandoAccion,
                        error = uiState.error,
                        onConfirmar = { fondo -> viewModel.abrirCaja(fondo) }
                    )
                }
            } else {
                // ESTADO: CAJA ABIERTA -> 2 PASOS LIMPIOS COMO UN JUEGO (sin cabecera redundante)
                var pasoCierre by remember(uiState.estadoCaja.sesionId) { mutableIntStateOf(1) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pasoCierre == 2) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { pasoCierre = 1 },
                                shape = CircleShape,
                                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = FeatherIcons.ArrowLeft,
                                        contentDescription = "Paso anterior",
                                        modifier = Modifier.size(16.dp),
                                        tint = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                    )
                                }
                            }
                            Text(
                                text = "Paso anterior",
                                fontFamily = InterPremium,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA))
                        ) {
                            Text(
                                text = "Paso $pasoCierre de 2",
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                        BotonGuiaDirecta(tutorialId = "caja_movimientos_cierre")
                    }
                }

                if (pasoCierre == 1) {
                    // PASO 1: MOVIMIENTOS DEL TURNO (INGRESOS / EGRESOS) ANTES DE CONTAR
                    val movsManuales = remember(uiState.movimientos) {
                        uiState.movimientos.filter {
                            it.tipo == MovimientoCaja.TIPO_INGRESO ||
                                it.tipo == MovimientoCaja.TIPO_RETIRO
                        }.sortedByDescending { it.fechaMs }
                    }
                    val fmtHora = remember { java.text.SimpleDateFormat("hh:mm a", Locale.getDefault()) }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)),
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxWidth()
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "¿Hubo ingresos o salidas de efectivo?",
                                        fontFamily = InterPremium,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                                    )
                                    if (uiState.estadoCaja.esTurnoVencido) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color(0xFFFF9500).copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "Turno por cerrar",
                                                fontFamily = InterPremium,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFD97706),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                // Historia rápida del turno: cuándo inició, con cuánto y cómo van las ventas
                                val totalDigital = (uiState.estadoCaja.totalVentas - uiState.estadoCaja.ventasEfectivo).coerceAtLeast(0.0)
                                val horaInicioStr = if (uiState.estadoCaja.aperturaMs > 0L) {
                                    fmtHora.format(java.util.Date(uiState.estadoCaja.aperturaMs))
                                } else {
                                    "—"
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (FDColors.isDark) Color(0xFF2C2C2E).copy(alpha = 0.7f) else Color(0xFFF5F5F7),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "INICIO",
                                                fontFamily = InterPremium,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                                            )
                                            Text(
                                                text = horaInicioStr + if (uiState.estadoCaja.abiertoPorNombre.isNotBlank()) " · ${uiState.estadoCaja.abiertoPorNombre}" else "",
                                                fontFamily = InterPremium,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                        }
                                        Column(modifier = Modifier.weight(0.8f)) {
                                            Text(
                                                text = "FONDO INICIAL",
                                                fontFamily = InterPremium,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                                            )
                                            Text(
                                                text = "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.estadoCaja.fondoInicial)}",
                                                fontFamily = InterPremium,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "VENTAS EFECTIVO (${uiState.estadoCaja.cantidadVentas})",
                                                fontFamily = InterPremium,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                                            )
                                            Text(
                                                text = "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.estadoCaja.ventasEfectivo)}",
                                                fontFamily = InterPremium,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF1F9D4C),
                                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                            )
                                        }
                                        if (totalDigital > 0.0) {
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "DIGITAL / TARJ.",
                                                    fontFamily = InterPremium,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                                                )
                                                Text(
                                                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", totalDigital)}",
                                                    fontFamily = InterPremium,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        onClick = { viewModel.abrirDialogoMovimiento(MovimientoCaja.TIPO_INGRESO) },
                                        enabled = !uiState.procesandoAccion,
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (FDColors.isDark) Color(0xFF1A3320) else Color(0xFFE8F5E9),
                                        border = BorderStroke(0.8.dp, Color(0xFF34C759).copy(alpha = 0.4f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                Icons.Default.ArrowDownward,
                                                contentDescription = null,
                                                tint = if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF248A3D),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Anotar ingreso",
                                                fontFamily = InterPremium,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF248A3D)
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { viewModel.abrirDialogoMovimiento(MovimientoCaja.TIPO_RETIRO) },
                                        enabled = !uiState.procesandoAccion,
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (FDColors.isDark) Color(0xFF332000) else Color(0xFFFFF4E5),
                                        border = BorderStroke(0.8.dp, Color(0xFFFF9500).copy(alpha = 0.4f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                Icons.Default.ArrowUpward,
                                                contentDescription = null,
                                                tint = if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFC25E00),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Anotar egreso",
                                                fontFamily = InterPremium,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFC25E00)
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    if (movsManuales.isEmpty()) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Si no hubo ingresos ni egresos extras, pasa directo a contar.",
                                                fontFamily = InterPremium,
                                                fontSize = 13.5.sp,
                                                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                            )
                                        }
                                    } else {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            Text(
                                                text = "MOVIMIENTOS DEL TURNO (${movsManuales.size})",
                                                fontFamily = InterPremium,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.6.sp,
                                                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
                                                modifier = Modifier.padding(bottom = 6.dp)
                                            )
                                            androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.fillMaxSize()) {
                                                items(movsManuales.size, key = { idx -> movsManuales[idx].id.ifBlank { "$idx" } }) { idx ->
                                                    val mov = movsManuales[idx]
                                                    val esIng = mov.tipo == MovimientoCaja.TIPO_INGRESO
                                                    val esAbonoFiado = mov.metodoNombre ==
                                                        com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato.NOMBRE_VISIBLE
                                                    val colorMov = if (esIng) {
                                                        if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF248A3D)
                                                    } else {
                                                        if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFD97706)
                                                    }
                                                    val horaStr = if (mov.fechaMs > 0L) fmtHora.format(java.util.Date(mov.fechaMs)) else ""
                                                    val confirmBorrar = remember(mov.id) { mutableStateOf(false) }
                                                    val estaEliminando = uiState.movimientoEliminandoId == mov.id

                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .graphicsLayer { alpha = if (estaEliminando) 0.65f else 1f }
                                                            .padding(vertical = 9.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(30.dp)
                                                                    .background(colorMov.copy(alpha = 0.14f), CircleShape),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (esIng) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                                                    contentDescription = null,
                                                                    tint = colorMov,
                                                                    modifier = Modifier.size(15.dp)
                                                                )
                                                            }
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = mov.motivo.ifBlank { if (esIng) "Ingreso" else "Egreso" },
                                                                    fontFamily = InterPremium,
                                                                    fontSize = 13.5.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                                                    maxLines = 1,
                                                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                                )
                                                                val sub = listOfNotNull(
                                                                    horaStr.takeIf { it.isNotBlank() },
                                                                    mov.observacion.takeIf { it.isNotBlank() }
                                                                ).joinToString(" · ")
                                                                if (sub.isNotBlank()) {
                                                                    Text(
                                                                        text = sub,
                                                                        fontFamily = InterPremium,
                                                                        fontSize = 11.5.sp,
                                                                        color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
                                                                        maxLines = 1,
                                                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            }
                                                        }

                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Text(
                                                                text = "${if (esIng) "+" else "−"} $simboloMoneda ${String.format(Locale.US, "%.2f", kotlin.math.abs(mov.monto))}",
                                                                fontFamily = InterPremium,
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = colorMov,
                                                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                                            )
                                                            if (estaEliminando) {
                                                                Surface(
                                                                    shape = CircleShape,
                                                                    color = Color(0xFFFF3B30).copy(alpha = 0.14f)
                                                                ) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                                    ) {
                                                                        CircularProgressIndicator(
                                                                            modifier = Modifier.size(12.dp),
                                                                            strokeWidth = 1.8.dp,
                                                                            color = Color(0xFFFF3B30)
                                                                        )
                                                                        Text(
                                                                            text = "Borrando...",
                                                                            fontFamily = InterPremium,
                                                                            fontSize = 11.sp,
                                                                            fontWeight = FontWeight.SemiBold,
                                                                            color = Color(0xFFFF3B30)
                                                                        )
                                                                    }
                                                                }
                                                            } else {
                                                                Surface(
                                                                    onClick = { if (!esAbonoFiado) viewModel.abrirEditarMovimiento(mov) },
                                                                    enabled = !uiState.procesandoAccion && !esAbonoFiado,
                                                                    shape = CircleShape,
                                                                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                                                                    modifier = Modifier.size(30.dp)
                                                                ) {
                                                                    Box(contentAlignment = Alignment.Center) {
                                                                        Icon(
                                                                            imageVector = FeatherIcons.Edit2,
                                                                            contentDescription = "Editar",
                                                                            tint = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                                                            modifier = Modifier.size(13.dp)
                                                                        )
                                                                    }
                                                                }
                                                                if (confirmBorrar.value) {
                                                                    Surface(
                                                                        onClick = {
                                                                            if (!esAbonoFiado) {
                                                                                confirmBorrar.value = false
                                                                                viewModel.eliminarMovimientoManual(mov)
                                                                            }
                                                                        },
                                                                        enabled = !uiState.procesandoAccion && !esAbonoFiado,
                                                                        shape = CircleShape,
                                                                        color = Color(0xFFFF3B30)
                                                                    ) {
                                                                        Text(
                                                                            text = "Borrar",
                                                                            fontFamily = InterPremium,
                                                                            fontSize = 11.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = Color.White,
                                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                                        )
                                                                    }
                                                                } else {
                                                                    Surface(
                                                                        onClick = { if (!esAbonoFiado) confirmBorrar.value = true },
                                                                        enabled = !uiState.procesandoAccion && !esAbonoFiado,
                                                                        shape = CircleShape,
                                                                        color = Color(0xFFFF3B30).copy(alpha = 0.12f),
                                                                        modifier = Modifier.size(30.dp)
                                                                    ) {
                                                                        Box(contentAlignment = Alignment.Center) {
                                                                            Icon(
                                                                                imageVector = compose.icons.FeatherIcons.Trash2,
                                                                                contentDescription = "Borrar",
                                                                                tint = Color(0xFFFF3B30),
                                                                                modifier = Modifier.size(13.dp)
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    if (idx < movsManuales.lastIndex) {
                                                        HorizontalDivider(
                                                            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED),
                                                            thickness = 0.5.dp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED),
                                    thickness = 0.5.dp
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "ESPERADO EN CAJA",
                                            fontFamily = InterPremium,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                                        )
                                        val esperadoPaso1 = uiState.estadoCaja.efectivoEsperado
                                        val esperadoNegativo = esperadoPaso1 < -0.009
                                        Text(
                                            text = if (esperadoNegativo) {
                                                "− $simboloMoneda ${String.format(Locale.US, "%.2f", kotlin.math.abs(esperadoPaso1))}"
                                            } else {
                                                "$simboloMoneda ${String.format(Locale.US, "%.2f", esperadoPaso1)}"
                                            },
                                            fontFamily = InterPremium,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                esperadoNegativo -> Color(0xFFD97706)
                                                FDColors.isDark -> Color(0xFFF8FAFC)
                                                else -> Color(0xFF1D1D1F)
                                            },
                                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                        )
                                    }
                                    Button(
                                        onClick = { pasoCierre = 2 },
                                        enabled = !uiState.procesandoAccion,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF0071E3),
                                            contentColor = Color.White,
                                            disabledContainerColor = Color(0xFF0071E3).copy(alpha = 0.45f),
                                            disabledContentColor = Color.White.copy(alpha = 0.85f)
                                        ),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        if (uiState.procesandoAccion) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (uiState.movimientoEliminandoId != null) "Borrando..." else "Procesando...",
                                                fontFamily = InterPremium,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            Text("Ir a contar caja", fontFamily = InterPremium, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(6.dp))
                                            Icon(FeatherIcons.ArrowRight, null, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // PASO 2: CONTEO CERO SCROLL + NOTA + LIMPIAR + CERRAR DIRECTO
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)),
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                        ) {
                            PanelArqueoDenominaciones(
                                uiState = uiState,
                                simboloMoneda = simboloMoneda,
                                onActualizarDenominacion = { denom, cant ->
                                    viewModel.actualizarDenominacion(denom, cant)
                                }
                            )
                        }

                        // Barra viva de meta + Nota rápida + Limpiar + Cerrar turno
                        val esperadoReal = uiState.estadoCaja.efectivoEsperado
                        val esperadoNegativo = esperadoReal < -0.009
                        val esperado = esperadoReal.coerceAtLeast(0.0)
                        val contado = uiState.totalContado
                        val diff = uiState.diferenciaEfectivo
                        val cuadrada = !esperadoNegativo && kotlin.math.abs(diff) < 0.01
                        val progreso = if (esperado > 0.0) (contado / esperado).toFloat().coerceIn(0f, 1f) else if (contado >= 0.0) 1f else 0f
                        val colorBarra = when {
                            esperadoNegativo -> Color(0xFFFF9500)
                            cuadrada -> Color(0xFF34C759)
                            diff < 0.0 -> Color(0xFFFF9500)
                            else -> Color(0xFF007AFF)
                        }
                        val estadoTxt = when {
                            esperadoNegativo -> "Salidas > efectivo (−$simboloMoneda ${String.format(Locale.US, "%.2f", kotlin.math.abs(esperadoReal))})"
                            cuadrada -> "¡Caja cuadrada!"
                            diff < 0.0 -> "Faltan $simboloMoneda ${String.format(Locale.US, "%.2f", kotlin.math.abs(diff))}"
                            else -> "Sobran $simboloMoneda ${String.format(Locale.US, "%.2f", diff)}"
                        }
                        val esperadoTxt = if (esperadoNegativo) {
                            "−$simboloMoneda ${String.format(Locale.US, "%.2f", kotlin.math.abs(esperadoReal))}"
                        } else {
                            "$simboloMoneda ${String.format(Locale.US, "%.2f", esperado)}"
                        }

                        Surface(
                            color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.8.dp, colorBarra.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Contado: $simboloMoneda ${String.format(Locale.US, "%.2f", contado)}  ·  Esperado: $esperadoTxt",
                                            fontFamily = InterPremium,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = colorBarra.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = estadoTxt,
                                                fontFamily = InterPremium,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colorBarra,
                                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .background(
                                                if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
                                                CircleShape
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(progreso)
                                                .fillMaxHeight()
                                                .background(colorBarra, CircleShape)
                                        )
                                    }
                                }

                                if (contado > 0.0) {
                                    Surface(
                                        onClick = { viewModel.limpiarConteo() },
                                        enabled = !uiState.procesandoAccion,
                                        shape = CircleShape,
                                        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
                                    ) {
                                        Text(
                                            text = "Limpiar",
                                            fontFamily = InterPremium,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = { viewModel.abrirDialogoConfirmarCierre() },
                                    enabled = !uiState.procesandoAccion,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF0071E3),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    if (uiState.procesandoAccion) {
                                        CargaApple(size = 16.dp, strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Icon(Icons.Default.Lock, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Cerrar turno", fontFamily = InterPremium, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Notificaciones de error o éxito (ocultar error de fondo si un diálogo ya lo muestra)
            val hayDialogoAbierto = uiState.mostrarDialogoApertura ||
                uiState.mostrarDialogoMovimiento ||
                uiState.mostrarDialogoAjusteCierre ||
                uiState.mostrarDialogoConfirmarCierre
            when {
                uiState.error != null && !hayDialogoAbierto -> {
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
            val movEdit = uiState.movimientoEditando
            val efectivoDispParaEgreso = if (movEdit?.tipo == MovimientoCaja.TIPO_RETIRO) {
                (uiState.estadoCaja.efectivoEsperado + kotlin.math.abs(movEdit.monto)).coerceAtLeast(0.0)
            } else {
                uiState.estadoCaja.efectivoEsperado.coerceAtLeast(0.0)
            }
            DialogoMovimientoCaja(
                tipoInicial = uiState.tipoMovimientoManual,
                montoInicial = uiState.montoSugeridoMovimiento,
                motivoInicial = uiState.movimientoEditando?.motivo.orEmpty(),
                observacionInicial = uiState.movimientoEditando?.observacion.orEmpty(),
                movimientoEditandoId = uiState.movimientoEditando?.id,
                movimientos = uiState.movimientos,
                totalIngresos = uiState.estadoCaja.ingresos,
                totalRetiros = uiState.estadoCaja.retiros,
                efectivoDisponible = efectivoDispParaEgreso,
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
                procesando = uiState.procesandoAccion,
                totalContado = uiState.totalContado,
                efectivoEsperado = uiState.estadoCaja.efectivoEsperado,
                cantidadVentas = uiState.estadoCaja.cantidadVentas,
                totalVentas = uiState.estadoCaja.totalVentas,
                conteoDenominaciones = uiState.conteoDenominaciones,
                errorCierre = uiState.error,
                simboloMoneda = simboloMoneda,
                onDeclararEgresoFaltante = { monto ->
                    viewModel.cerrarDialogoConfirmarCierre()
                    viewModel.abrirDialogoMovimiento(MovimientoCaja.TIPO_RETIRO, monto)
                },
                onConfirmar = { viewModel.cerrarCaja(uiState.observacionesTexto) },
                onCerrar = { viewModel.cerrarDialogoConfirmarCierre() }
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
    esVencido: Boolean,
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

        // Estado único del turno: vencido en ámbar, abierto en verde
        Surface(
            shape = CircleShape,
            color = if (esVencido) {
                if (FDColors.isDark) Color(0xFF332000) else Color(0xFFFFF9E6)
            } else if (FDColors.isDark) Color(0xFF1A3320) else Color(0xFFE8F5E9),
            border = BorderStroke(
                0.5.dp,
                if (esVencido) Color(0xFFFF9500).copy(alpha = 0.4f)
                else if (FDColors.isDark) Color(0xFF30D158).copy(alpha = 0.4f) else Color(0xFF81C784)
            ),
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
                        .background(
                            if (esVencido) {
                                if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFB45309)
                            } else if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF2E7D32),
                            CircleShape
                        )
                )
                Text(
                    text = if (esVencido) "Vencido · se concilia hoy" else "Turno abierto",
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (esVencido) {
                        if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFB45309)
                    } else if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF2E7D32)
                )
            }
        }

        BotonGuiaDirecta(tutorialId = "caja_movimientos_cierre")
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


/**
 * Submódulo independiente de **Historial de Cierres** (pestaña propia en la Isla Dinámica POS),
 * totalmente separado de Abrir/Cerrar turno para no mezclar tareas.
 */
@Composable
fun SubmoduloHistorialCaja(
    simboloMoneda: String = "S/",
    esVisible: Boolean = true,
    viewModel: CierreCajaViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // Al volver a esta pestaña se levanta cualquier escucha caída.
    LaunchedEffect(esVisible) {
        if (esVisible) viewModel.reconectar()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (FDColors.isDark) Color(0xFF0B0E14) else Color(0xFFF5F5F7))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Surface(
            color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.padding(20.dp)) {
                com.app.administradorfarmadon.ventas.cierrecaja.historial.ui.PanelHistorialSesiones(
                    historial = uiState.historialSesiones,
                    simboloMoneda = simboloMoneda,
                    // En POS el historial es siempre personal del usuario en turno;
                    // la auditoría por cajero se consulta en Analítica y Reportes → Cajas.
                    esEncargado = false,
                    detalleTurno = uiState.detalleTurnoHistorial,
                    onSeleccionarSesion = { sesion -> viewModel.cargarDetalleTurnoHistorial(sesion.id) },
                    onImprimir = { sesion -> viewModel.imprimirReporteCierre(context, sesion) },
                    imprimiendoReporte = uiState.imprimiendoReporte
                )
            }
        }
    }
}
