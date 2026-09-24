package com.app.administradorfarmadon.ventas.cierrecaja.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.ventas.cierrecaja.apertura.ui.DialogoAperturaCaja
import com.app.administradorfarmadon.ventas.cierrecaja.arqueo.ui.PanelArqueoDenominaciones
import com.app.administradorfarmadon.ventas.cierrecaja.arqueo.ui.PanelVentasMetodo
import com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui.DialogoConfirmarCierre
import com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui.PanelResumenCierre
import com.app.administradorfarmadon.ventas.cierrecaja.logica.CierreCajaViewModel
import com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui.DialogoAjusteCierre
import com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui.DialogoMovimientoCaja
import com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui.PanelMovimientosTurno
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.ui.POSEstadoBar
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Secciones navegables del Master-Detail de Cierre de Caja.
 */
private enum class SeccionCierreCaja(
    val titulo: String,
    val descripcion: String,
    val icono: ImageVector
) {
    CONTEO_FISICO(
        "Conteo Físico de Arqueo",
        "Billetes y monedas en gaveta",
        Icons.Default.Payments
    ),
    VENTAS_METODO(
        "Ventas por Método",
        "Efectivo, Yape, Plin, Tarjetas",
        Icons.Default.PointOfSale
    ),
    MOVIMIENTOS(
        "Movimientos del Turno",
        "Ingresos y retiros manuales",
        Icons.AutoMirrored.Filled.CompareArrows
    ),
    RESUMEN_CIERRE(
        "Resumen y Cierre Definitivo",
        "Liquidación final y cierre de turno",
        Icons.Default.Lock
    ),
    HISTORIAL(
        "Historial de Turnos",
        "Turnos previos liquidados",
        Icons.Default.History
    )
}

/**
 * PANTALLA PRINCIPAL DE CONTROL Y CIERRE DE CAJA (R1, R3, R8, R14).
 * Modularizada bajo subdominios limpios:
 * - apertura/ (registro inicial y fondo de caja)
 * - arqueo/ (conteo de billetes/monedas y desglose de cobros)
 * - movimientos/ (ingresos/retiros y ajustes de cierre supervisados)
 * - cierre/ (resumen de liquidación, acta y confirmación atómica)
 * - historial/ (consulta de turnos previos liquidados)
 */
@Composable
fun SubmoduloCierreCaja(
    simboloMoneda: String = "S/",
    viewModel: CierreCajaViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var modoConteoBilletes by remember { mutableStateOf(true) }
    var seccionSeleccionada by remember { mutableStateOf(SeccionCierreCaja.CONTEO_FISICO) }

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
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Acta del turno recién cerrado (Fase 11): vive dentro del módulo, no en un popup.
        uiState.sesionCerradaResultado?.let { sesion ->
            fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)
            Surface(
                color = FDColors.Surface,
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = FDColors.Success,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            "Turno Cerrado Exitosamente",
                            style = FDType.Heading2.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                            color = FDColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { viewModel.imprimirReporteCierre(context, sesion) },
                            enabled = !uiState.imprimiendoReporte,
                            shape = FDShapes.Small,
                            modifier = Modifier.height(38.dp)
                        ) {
                            Icon(
                                Icons.Default.Print,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = FDColors.Primary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (uiState.imprimiendoReporte) "IMPRIMIENDO..." else "IMPRIMIR REPORTE",
                                style = FDType.Label.copy(fontWeight = FontWeight.Bold, fontSize = 11.5.sp),
                                color = FDColors.Primary
                            )
                        }
                        Button(
                            onClick = { viewModel.descartarResultadoCierre() },
                            shape = FDShapes.Small,
                            colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Text("Continuar", style = FDType.Label.copy(fontWeight = FontWeight.Bold, fontSize = 11.5.sp))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Cajero: ${sesion.cerradoPorNombre}",
                            style = FDType.Caption.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary
                        )
                        Text(
                            "Cierre: ${sesion.cierreLegible}",
                            style = FDType.Caption.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Esperado: ${formatearMoneda(sesion.efectivoEsperado)} · Contado: ${formatearMoneda(sesion.efectivoContado)}",
                            style = FDType.Caption.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary
                        )
                        Text(
                            "Diferencia: ${formatearMoneda(sesion.diferenciaEfectivo)}",
                            style = FDType.Numeric.copy(fontWeight = FontWeight.Black, fontSize = 13.sp)
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        if (uiState.cargando && !uiState.estaAbierta) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 3.dp)
            }
        } else if (!uiState.estaAbierta) {
            // ESTADO: CAJA CERRADA
            Column(
                modifier = Modifier
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    color = FDColors.Surface,
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Surface(
                                color = FDColors.ErrorSubtle,
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = FDColors.Error,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "Caja Cerrada",
                                    style = FDType.Heading2.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    "Para iniciar las ventas del día, registra la apertura con el fondo inicial en gaveta.",
                                    style = FDType.Body.copy(
                                        fontSize = 12.5.sp,
                                        color = FDColors.TextSecondary
                                    )
                                )
                            }
                        }

                        FDBotonPrimario(
                            texto = "REALIZAR APERTURA DE CAJA",
                            onClick = { viewModel.abrirDialogoApertura() },
                            icono = Icons.Default.VpnKey,
                            habilitado = !uiState.procesandoAccion
                        )
                    }
                }
            }
        } else {
            // ESTADO: CAJA ABIERTA (MASTER-DETAIL 30% / 70%)
            val esTurnoVencido = uiState.estadoCaja.esTurnoVencido

            if (esTurnoVencido) {
                Surface(
                    color = FDColors.Surface,
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = FDColors.ErrorSubtle,
                            shape = CircleShape,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.LockClock,
                                    contentDescription = null,
                                    tint = FDColors.Error,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                "CIERRE DE TURNO VENCIDO",
                                style = FDType.Heading2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                "Al confirmar, el arqueo se asienta con la fecha real de apertura del turno.",
                                style = FDType.Body.copy(fontSize = 12.5.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // PANEL IZQUIERDO (30%): MENÚ NAVEGABLE
                Surface(
                    color = FDColors.Surface,
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, FDColors.Border),
                    modifier = Modifier
                        .weight(0.30f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.PointOfSale,
                                contentDescription = null,
                                tint = FDColors.Primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Control de Caja",
                                style = FDType.Heading3.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = FDColors.TextPrimary
                            )
                        }

                        Text(
                            text = "Selecciona una sección para auditar o cerrar el turno:",
                            style = FDType.Caption.copy(fontSize = 11.5.sp),
                            color = FDColors.TextSecondary
                        )

                        HorizontalDivider(
                            color = FDColors.Border.copy(alpha = 0.5f),
                            thickness = 0.5.dp
                        )

                        SeccionCierreCaja.entries.forEach { seccion ->
                            val seleccionada = seccionSeleccionada == seccion
                            Surface(
                                onClick = { seccionSeleccionada = seccion },
                                enabled = !uiState.procesandoAccion,
                                color = if (seleccionada) FDColors.Primary.copy(alpha = 0.12f) else FDColors.InputBackground,
                                shape = FDShapes.Medium,
                                border = BorderStroke(
                                    if (seleccionada) 1.5.dp else 1.dp,
                                    if (seleccionada) FDColors.Primary else FDColors.Border.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        seccion.icono,
                                        contentDescription = null,
                                        tint = if (seleccionada) FDColors.Primary else FDColors.TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = seccion.titulo,
                                            style = FDType.Body.copy(
                                                fontWeight = if (seleccionada) FontWeight.Bold else FontWeight.SemiBold,
                                                fontSize = 12.5.sp
                                            ),
                                            color = if (seleccionada) FDColors.Primary else FDColors.TextPrimary
                                        )
                                        Text(
                                            text = seccion.descripcion,
                                            style = FDType.Caption.copy(fontSize = 10.5.sp),
                                            color = FDColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (seleccionada) {
                                        Icon(
                                            Icons.Default.ChevronRight,
                                            contentDescription = null,
                                            tint = FDColors.Primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        Surface(
                            color = FDColors.InputBackground.copy(alpha = 0.5f),
                            shape = FDShapes.Small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "INFORMACIÓN DEL TURNO",
                                    style = FDType.Label.copy(
                                        fontSize = 10.sp,
                                        color = FDColors.TextTertiary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    "Cajero: ${uiState.estadoCaja.abiertoPorNombre.ifBlank { "Personal activo" }}",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "Apertura: ${uiState.estadoCaja.fechaAperturaLegible()}",
                                    style = FDType.Caption.copy(fontSize = 11.sp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                seccionSeleccionada = SeccionCierreCaja.RESUMEN_CIERRE
                                viewModel.abrirDialogoConfirmarCierre()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            shape = FDShapes.Small,
                            colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary),
                            enabled = !uiState.procesandoAccion
                        ) {
                            Icon(Icons.Default.Lock, null, modifier = Modifier.size(16.dp), tint = FDColors.PrimaryText)
                            Spacer(Modifier.width(6.dp))
                            Text("CERRAR TURNO DE CAJA", style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = FDColors.PrimaryText))
                        }
                    }
                }

                // PANEL DERECHO (70%): CONTENIDO DEDICADO
                Surface(
                    color = FDColors.Surface,
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, FDColors.Border),
                    modifier = Modifier
                        .weight(0.70f)
                        .fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        when (seccionSeleccionada) {
                            SeccionCierreCaja.CONTEO_FISICO -> PanelArqueoDenominaciones(
                                uiState = uiState,
                                modoConteoBilletes = modoConteoBilletes,
                                simboloMoneda = simboloMoneda,
                                onCambiarModo = { modoConteoBilletes = it },
                                onActualizarDenominacion = { d, c -> viewModel.actualizarDenominacion(d, c) }
                            )

                            SeccionCierreCaja.VENTAS_METODO -> PanelVentasMetodo(
                                uiState = uiState,
                                simboloMoneda = simboloMoneda
                            )

                            SeccionCierreCaja.MOVIMIENTOS -> PanelMovimientosTurno(
                                uiState = uiState,
                                simboloMoneda = simboloMoneda,
                                onAbrirIngreso = { viewModel.abrirDialogoMovimiento(MovimientoCaja.TIPO_INGRESO) },
                                onAbrirRetiro = { viewModel.abrirDialogoMovimiento(MovimientoCaja.TIPO_RETIRO) },
                                onAbrirAjuste = { viewModel.abrirDialogoAjusteCierre() }
                            )

                            SeccionCierreCaja.RESUMEN_CIERRE -> PanelResumenCierre(
                                uiState = uiState,
                                simboloMoneda = simboloMoneda,
                                observacionesTexto = uiState.observacionesTexto,
                                onObservacionesChange = { viewModel.setObservacionesTexto(it) },
                                onConfirmarCierre = { viewModel.abrirDialogoConfirmarCierre() }
                            )

                            SeccionCierreCaja.HISTORIAL -> com.app.administradorfarmadon.ventas.compartido.ui.TablaHistorialCajaSesiones(
                                sesiones = uiState.historialSesiones,
                                simboloMoneda = simboloMoneda,
                                soloMisTurnos = true,
                                imprimiendoReporte = uiState.imprimiendoReporte,
                                onReimprimirCierre = { sesionAImprimir ->
                                    viewModel.imprimirReporteCierre(context, sesionAImprimir)
                                }
                            )
                        }
                    }
                }
            }
            }
        }

        // Franja de Estado única (Fase 11): un solo lugar para saber qué pasó.
        when {
            uiState.error != null -> {
                POSEstadoBar(
                    tipo = TipoEstadoFarmadon.PELIGRO,
                    mensaje = uiState.error ?: "",
                    textoAccion = "REINTENTAR",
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
            tipo = uiState.tipoMovimientoManual,
            simboloMoneda = simboloMoneda,
            procesando = uiState.procesandoAccion,
            error = uiState.error,
            onDismiss = { viewModel.cerrarDialogoMovimiento() },
            onConfirmarConObservacion = { monto, motivo, obs -> viewModel.registrarMovimientoManual(monto, motivo, obs) }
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
            onConfirmar = { dir, monto, motivo, obs -> viewModel.registrarAjusteCierre(dir, monto, motivo, obs) }
        )
    }

    if (uiState.mostrarDialogoConfirmarCierre) {
        DialogoConfirmarCierre(
            simboloMoneda = simboloMoneda,
            esperado = uiState.estadoCaja.efectivoEsperado,
            contado = uiState.totalContado,
            diferencia = uiState.diferenciaEfectivo,
            esCierreCiego = uiState.esCierreCiego,
            observaciones = uiState.observacionesTexto,
            procesando = uiState.procesandoAccion,
            error = uiState.error,
            ventasEnPausa = uiState.ventasEnPausa,
            onDismiss = { viewModel.cerrarDialogoConfirmarCierre() },
            onConfirmar = { viewModel.cerrarCaja(uiState.observacionesTexto) }
        )
    }

    }
}
