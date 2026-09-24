package com.app.administradorfarmadon.facturacionelectronica.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel
import com.app.administradorfarmadon.facturacion.configuracion.ui.ContenidoConfiguracionFiscal
import com.app.administradorfarmadon.facturacion.configuracion.ui.DialogBloqueoGuardando
import com.app.administradorfarmadon.facturacion.configuracion.ui.PestanaAuditoria
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosViewModel
import com.app.administradorfarmadon.facturacion.envio.worker.FacturacionEnvioWorker
import com.app.administradorfarmadon.facturacionelectronica.ui.componentes.*

@Composable
fun FacturacionElectronicaScreen(
    pestanaInicial: Int = 0,
    onVolver: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: FacturacionDocumentosViewModel = viewModel(),
    configViewModel: FacturacionConfigViewModel = viewModel()
) {
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density * 0.90f,
            fontScale = currentDensity.fontScale * 0.90f
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        val state by viewModel.uiState.collectAsStateWithLifecycle()
    val configState by configViewModel.uiState.collectAsStateWithLifecycle()

    // ── BLINDAJE ANTI-SALIDA: PROHIBIDO RETROCEDER MIENTRAS SE GUARDA EN FIREBASE / APISUNAT ──
    BackHandler(enabled = configState.guardando) {
        // Bloquear tecla/gesto de retroceso de Android
    }

    DialogBloqueoGuardando(visible = configState.guardando)

    LaunchedEffect(pestanaInicial) {
        if (pestanaInicial in 0..3) {
            viewModel.setPestana(pestanaInicial)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(FDColors.Background)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        val isWide = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = FDSpacing.xxl, vertical = FDSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            // ── 1. CABECERA ENTERPRISE ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
            ) {
                if (onVolver != null) {
                    IconButton(
                        onClick = onVolver,
                        enabled = !configState.guardando,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(FDShapes.Medium)
                            .background(FDColors.Surface)
                            .border(1.dp, FDColors.Border, FDShapes.Medium)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = if (!configState.guardando) FDColors.TextPrimary else FDColors.TextTertiary
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FACTURACIÓN ELECTRÓNICA SUNAT",
                        style = FDType.Label.copy(
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = InterPremium
                        ),
                        color = FDColors.TextTertiary
                    )
                    Text(
                        text = "Bandeja Fiscal de Comprobantes Oficiales",
                        style = FDType.Heading1.copy(fontFamily = InterPremium),
                        color = FDColors.TextPrimary
                    )
                }

                // Botón superior de envío masivo de pendientes con confirmación (F5-B)
                if (state.totalPendientesEnCola > 0) {
                    FDBotonPrimario(
                        texto = if (state.enviandoLote) "Enviando..." else "Enviar pendientes (${state.totalPendientesEnCola})",
                        onClick = { viewModel.solicitarConfirmacionLote() },
                        cargando = state.enviandoLote,
                        icono = Icons.Default.CloudUpload,
                        modifier = Modifier.height(42.dp)
                    )
                }

                // Indicador de estado del emisor fiscal
                val emisorListo = state.emisor?.estaCompleta == true
                Surface(
                    color = if (emisorListo) FDColors.Success.copy(alpha = 0.1f) else FDColors.Warning.copy(alpha = 0.1f),
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, if (emisorListo) FDColors.Success else FDColors.Warning)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = FDSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.xs)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (emisorListo) FDColors.Success else FDColors.Warning)
                        )
                        Text(
                            text = if (emisorListo) "EMISOR ACTIVO" else "EMISOR PENDIENTE",
                            style = FDType.Label.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                            color = if (emisorListo) FDColors.Success else FDColors.Warning
                        )
                    }
                }
            }

            // Notificación de estado o mensaje de error/éxito
            if (state.mensajeError != null) {
                Surface(
                    color = FDColors.Error.copy(alpha = 0.1f),
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, FDColors.Error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(FDSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
                    ) {
                        Icon(Icons.Default.ErrorOutline, null, tint = FDColors.Error)
                        Text(state.mensajeError ?: "", style = FDType.BodySmall, color = FDColors.Error, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.limpiarMensajes() }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, null, tint = FDColors.Error)
                        }
                    }
                }
            } else if (state.mensajeExito != null) {
                Surface(
                    color = FDColors.Success.copy(alpha = 0.1f),
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, FDColors.Success),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(FDSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
                    ) {
                        Icon(Icons.Default.CheckCircle, null, tint = FDColors.Success)
                        Text(state.mensajeExito ?: "", style = FDType.BodySmall, color = FDColors.Success, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.limpiarMensajes() }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, null, tint = FDColors.Success)
                        }
                    }
                }
            }

            // ── 2. PESTAÑAS ENTERPRISE (Underline Tabs) ──
            val labelAuditoria = if (configState.historial.isNotEmpty()) {
                "Auditoría (${configState.historial.size})"
            } else {
                "Auditoría"
            }
            val pestanas = listOf(
                "Documentos (${state.totalDocumentos})",
                "Resumen",
                "Emisor Fiscal",
                labelAuditoria
            )

            TabRow(
                selectedTabIndex = state.pestanaActual,
                containerColor = Color.Transparent,
                contentColor = FDColors.Primary,
                divider = { HorizontalDivider(color = FDColors.Border) }
            ) {
                pestanas.forEachIndexed { index, titulo ->
                    Tab(
                        selected = state.pestanaActual == index,
                        onClick = { viewModel.setPestana(index) },
                        text = {
                            Text(
                                text = titulo,
                                style = FDType.Body.copy(
                                    fontWeight = if (state.pestanaActual == index) FontWeight.Bold else FontWeight.Medium,
                                    fontFamily = InterPremium
                                ),
                                color = if (state.pestanaActual == index) FDColors.Primary else FDColors.TextSecondary
                            )
                        }
                    )
                }
            }

            // ── 3. CONTENIDO SEGÚN PESTAÑA (OCUPA TODO EL ALTO DISPONIBLE HASTA EL BOTTOM BAR) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (state.pestanaActual) {
                    0 -> PestanaDocumentos(state = state, viewModel = viewModel, isWide = isWide)
                    1 -> PestanaResumen(state = state)
                    2 -> PestanaEmisor(
                        isWide = isWide,
                        configViewModel = configViewModel,
                        onIrAAuditoria = { viewModel.setPestana(3) }
                    )
                    3 -> PestanaAuditoria(
                        state = configState,
                        isWide = isWide
                    )
                }
            }
        }

        // ── DIÁLOGOS ENTERPRISE (F5-B / F5-C) ──
        val context = LocalContext.current

        // Diálogo de confirmación individual (F5-B)
        state.documentoAConfirmarEnvio?.let { docAEnviar ->
            DialogoConfirmarEnvioIndividual(
                doc = docAEnviar,
                enviando = state.enviandoDocId == docAEnviar.id,
                onConfirmar = {
                    viewModel.enviarDocumento(docAEnviar.id) {
                        val farmaciaId = SessionManager.clienteIdGarantizado
                        FacturacionEnvioWorker.encolarReintento(context, farmaciaId)
                    }
                },
                onCancelar = { viewModel.cancelarConfirmacionEnvio() }
            )
        }

        // Diálogo de confirmación masivo de lote (F5-B)
        if (state.mostrarDialogoConfirmarLote) {
            DialogoConfirmarEnvioLote(
                totalPendientes = state.totalPendientesEnCola,
                enviando = state.enviandoLote,
                onConfirmar = {
                    viewModel.enviarLotePendientes {
                        val farmaciaId = SessionManager.clienteIdGarantizado
                        FacturacionEnvioWorker.encolarReintento(context, farmaciaId)
                    }
                },
                onCancelar = { viewModel.cancelarConfirmacionLote() }
            )
        }

        // Diálogo con resultado individual de lote procesado (F5-C)
        state.resultadoLoteReciente?.let { reporte ->
            DialogoResultadoLote(
                reporte = reporte,
                onCerrar = { viewModel.cerrarReporteLote() }
            )
        }
    }
}
}

// ─────────────────────────────────────────────
// PESTAÑA 3: EMISOR FISCAL (CONFIGURACIÓN INTEGRADA COMPLETA)
// ─────────────────────────────────────────────

@Composable
private fun PestanaEmisor(
    isWide: Boolean,
    configViewModel: FacturacionConfigViewModel,
    onIrAAuditoria: () -> Unit
) {
    ContenidoConfiguracionFiscal(
        isWide = isWide,
        viewModel = configViewModel,
        onIrAAuditoria = onIrAAuditoria
    )
}
