package com.app.administradorfarmadon.facturacionelectronica.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel
import com.app.administradorfarmadon.facturacion.configuracion.ui.ContenidoConfiguracionFiscal
import com.app.administradorfarmadon.facturacion.configuracion.ui.PestanaAuditoria
import com.app.administradorfarmadon.facturacion.configuracion.ui.componentes.DialogBloqueoGuardando
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosViewModel
import com.app.administradorfarmadon.facturacionelectronica.ui.componentes.*
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BarraFichaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl

/**
 * Pantalla principal del módulo de Facturación Electrónica SUNAT.
 *
 * Presenta la bandeja de comprobantes, el resumen estadístico oficial, la
 * configuración del emisor y la auditoría de cambios, con el lenguaje visual
 * de iOS: cabecera con título grande, pestañas segmentadas y tarjetas blancas
 * sobre fondo gris agrupado.
 *
 * Incorpora blindaje anti-salida (R18) durante operaciones fiscales activas.
 */
@Composable
fun FacturacionElectronicaScreen(
    pestanaInicial: Int = 0,
    onVolver: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: FacturacionDocumentosViewModel = viewModel(),
    configViewModel: FacturacionConfigViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val configState by configViewModel.uiState.collectAsStateWithLifecycle()

    // ── BLINDAJE ANTI-SALIDA (R18): PROHIBIDO RETROCEDER MIENTRAS HAY OPERACIONES FISCALES EN CURSO ──
    val operacionFiscalEnCurso = configState.guardando || state.enviandoLote || state.enviandoDocId != null

    BackHandler(enabled = operacionFiscalEnCurso) {
        // Bloquear tecla/gesto de retroceso de Android mientras se guarda o transmite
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
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        val isWide = maxWidth >= 840.dp

        Column(modifier = Modifier.fillMaxSize()) {

            // ── 1. CABECERA iOS ──
            BarraFichaApple(
                titulo = "Facturación electrónica",
                subtitulo = "Comprobantes oficiales SUNAT de tu farmacia",
                onVolver = { onVolver?.invoke() },
                // Facturación es una sección de primer nivel: no hay "volver a
                // Inventario" que tenga sentido. La navegación la da el menú lateral.
                mostrarVolver = false,
                bloqueado = operacionFiscalEnCurso,
                estado = {
                    // Estado del emisor fiscal: vive en la fila del título,
                    // al lado del nombre de la pantalla.
                    val emisorListo = state.emisor?.estaCompleta == true
                    Row(
                        modifier = Modifier
                            .background(
                                if (emisorListo) EstiloApple.verde.copy(alpha = 0.12f)
                                else EstiloApple.ambar.copy(alpha = 0.12f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (emisorListo) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = if (emisorListo) EstiloApple.verde else EstiloApple.ambar,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (emisorListo) "EMISOR ACTIVO" else "EMISOR PENDIENTE",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (emisorListo) EstiloApple.verde else EstiloApple.ambar
                            )
                        )
                    }
                }
            )

            // ── 2. BARRA DE PESTAÑAS Y ACCIÓN (una sola fila de herramientas) ──
            val segmentos = listOf(
                SegmentoApple(clave = "0", etiqueta = "Documentos", conteo = state.totalDocumentos),
                SegmentoApple(clave = "1", etiqueta = "Resumen"),
                SegmentoApple(clave = "2", etiqueta = "Emisor fiscal"),
                SegmentoApple(
                    clave = "3",
                    etiqueta = "Auditoría",
                    conteo = configState.historial.size.takeIf { it > 0 }
                )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SegmentoAppleControl(
                    segmentos = segmentos,
                    seleccionado = state.pestanaActual.toString(),
                    onSeleccion = { clave -> viewModel.setPestana(clave.toIntOrNull() ?: 0) },
                    compacta = true
                )

                Spacer(modifier = Modifier.weight(1f))

                if (state.totalPendientesEnCola > 0) {
                    BotonPastilla(
                        texto = if (state.enviandoLote) "Enviando…" else "Enviar pendientes (${state.totalPendientesEnCola})",
                        onClick = { viewModel.solicitarConfirmacionLote() },
                        icono = Icons.Default.CloudUpload,
                        principal = !state.enviandoLote,
                        cargando = state.enviandoLote
                    )
                }
            }

            LineaFina()

            // ── 3. AVISOS DE ESTADO (iOS): solo ocupa sitio cuando hay algo que decir ──
            if (state.mensajeError != null || state.mensajeExito != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.mensajeError != null) {
                        AvisoApple(
                            icono = Icons.Default.ErrorOutline,
                            colorIcono = EstiloApple.rojo,
                            titulo = state.mensajeError ?: "",
                            accionCerrar = { viewModel.limpiarMensajes() }
                        )
                    } else if (state.mensajeExito != null) {
                        AvisoApple(
                            icono = Icons.Default.CheckCircle,
                            colorIcono = EstiloApple.verde,
                            titulo = state.mensajeExito ?: "",
                            accionCerrar = { viewModel.limpiarMensajes() }
                        )
                    }
                }
            }

            // ── 4. CONTENIDO SEGÚN PESTAÑA ──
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
    }

    // ── DIÁLOGOS DE FACTURACIÓN ──
    val context = LocalContext.current

    // Diálogo de confirmación individual (F5-B)
    state.documentoAConfirmarEnvio?.let { docAEnviar ->
        DialogoConfirmarEnvioIndividual(
            doc = docAEnviar,
            enviando = state.enviandoDocId == docAEnviar.id,
            onConfirmar = {
                viewModel.enviarDocumento(docAEnviar.id, context)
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
                viewModel.enviarLotePendientes(context)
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
