package com.app.administradorfarmadon.facturacionelectronica.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonAyudaTutorialPill
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.DialogoTutorialContextual
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel
import com.app.administradorfarmadon.facturacion.configuracion.ui.ContenidoConfiguracionFiscal
import com.app.administradorfarmadon.facturacion.configuracion.ui.PestanaAuditoria
import com.app.administradorfarmadon.facturacion.configuracion.ui.componentes.DialogBloqueoGuardando
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosViewModel
import com.app.administradorfarmadon.facturacionelectronica.ui.componentes.DialogoConfirmarEnvioIndividual
import com.app.administradorfarmadon.facturacionelectronica.ui.componentes.DialogoConfirmarEnvioLote
import com.app.administradorfarmadon.facturacionelectronica.ui.componentes.DialogoResultadoLote
import com.app.administradorfarmadon.facturacionelectronica.ui.componentes.PestanaDocumentos
import com.app.administradorfarmadon.facturacionelectronica.ui.componentes.PestanaResumen
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorSegmentadoApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.FileText
import compose.icons.feathericons.Send

/**
 * Pantalla principal del módulo de Facturación Electrónica SUNAT.
 *
 * Diseñada como espacio de trabajo empresarial 2026+ (Apple HIG + M3E):
 * - Cabecera unificada con identidad del módulo, selector segmentado directo
 *   (`Comprobantes`, `Resumen`, `Emisor`, `Auditoría`) y acción de cola SUNAT.
 * - En tablet horizontal (`>= 840.dp`), la bandeja mantiene vista maestro-detalle
 *   simultánea (38% / 62%) sin perder la barra superior.
 * - Blindaje anti-salida (R18) durante transmisiones o guardado fiscal activo.
 */
@Composable
fun FacturacionElectronicaScreen(
    pestanaInicial: Int = 0,
    onVolver: (() -> Unit)? = null,
    onIrASoporte: (() -> Unit)? = null,
    onOcultarBurbujaSoporte: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: FacturacionDocumentosViewModel = viewModel(),
    configViewModel: FacturacionConfigViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val configState by configViewModel.uiState.collectAsStateWithLifecycle()
    var mostrarGuiaApisunat by remember { mutableStateOf(false) }

    val ocultarBurbuja = (state.pestanaActual == 0 && state.documentoSeleccionado != null) ||
        state.pestanaActual == 2 ||
        state.pestanaActual == 3
    DisposableEffect(ocultarBurbuja) {
        onOcultarBurbujaSoporte(ocultarBurbuja)
        onDispose { onOcultarBurbujaSoporte(false) }
    }

    // Blindaje anti-salida (R18) mientras hay operaciones fiscales en curso.
    val operacionFiscalEnCurso = configState.guardando ||
        state.enviandoLote ||
        state.enviandoDocId != null ||
        state.anulandoDocId != null

    BackHandler(enabled = operacionFiscalEnCurso) {
        // Bloquea retroceso mientras se guarda o transmite ante OSE/SUNAT.
    }

    BackHandler(
        enabled = !operacionFiscalEnCurso &&
            (state.documentoSeleccionado != null || (onVolver == null && state.pestanaActual != 0))
    ) {
        when {
            state.documentoSeleccionado != null -> viewModel.cerrarDetalle()
            state.pestanaActual != 0 -> viewModel.setPestana(0)
        }
    }

    BackHandler(enabled = !operacionFiscalEnCurso && onVolver != null && state.documentoSeleccionado == null) {
        onVolver?.invoke()
    }

    val controllerVioraFact = LocalVioraKeyboardController.current
    val focusManagerFact = LocalFocusManager.current
    BackHandler(enabled = !operacionFiscalEnCurso && controllerVioraFact?.visible == true) {
        controllerVioraFact?.cerrar()
        focusManagerFact.clearFocus(force = true)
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
        val ocultarTopBarPorDetalle = !isWide && state.pestanaActual == 0 && state.documentoSeleccionado != null

        LaunchedEffect(state.mensajeExito) {
            if (state.mensajeExito != null) {
                kotlinx.coroutines.delay(3200L)
                viewModel.limpiarMensajes()
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            if (!ocultarTopBarPorDetalle) {
                CabeceraFacturacionModerna(
                    isWide = isWide,
                    pestanaActual = state.pestanaActual,
                    totalDocumentos = state.totalDocumentos,
                    sucursalNombre = state.sucursalActivaNombre,
                    emisorListo = state.emisor?.estaCompleta == true,
                    totalPendientes = state.totalPendientesEnCola,
                    enviandoLote = state.enviandoLote,
                    progresoLoteActual = state.progresoLoteActual,
                    progresoLoteTotal = state.progresoLoteTotal,
                    operacionEnCurso = operacionFiscalEnCurso,
                    onVolver = onVolver,
                    onSeleccionarPestana = { viewModel.setPestana(it) },
                    onSolicitarEnvioLote = { viewModel.solicitarConfirmacionLote() },
                    onAbrirGuia = { mostrarGuiaApisunat = true }
                )
            }

            // Progreso en vivo del envío masivo
            if (state.enviandoLote && state.progresoLoteTotal > 0) {
                BarraProgresoLoteFiscal(
                    actual = state.progresoLoteActual,
                    total = state.progresoLoteTotal,
                    numero = state.progresoLoteNumero
                )
            }

            if (state.mensajeError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp)
                ) {
                    AvisoApple(
                        icono = FeatherIcons.AlertCircle,
                        colorIcono = EstiloApple.rojo,
                        titulo = state.mensajeError.orEmpty(),
                        accionCerrar = { viewModel.limpiarMensajes() }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (state.pestanaActual) {
                    0 -> PestanaDocumentos(
                        state = state,
                        viewModel = viewModel,
                        isWide = isWide
                    )
                    1 -> PestanaResumen(
                        state = state,
                        onVerDocumentos = { filtro ->
                            viewModel.setPestana(0)
                            viewModel.setFiltroEstado(filtro)
                        },
                        onEnviarPendientes = { viewModel.solicitarConfirmacionLote() }
                    )
                    2 -> ContenidoConfiguracionFiscal(
                        isWide = isWide,
                        viewModel = configViewModel,
                        onIrAAuditoria = { viewModel.setPestana(3) },
                        onIrASoporte = onIrASoporte
                    )
                    3 -> PestanaAuditoria(
                        state = configState,
                        isWide = isWide
                    )
                }
            }
        }

        // Toast flotante compacto con check animado en GPU (auto-cierra en 3.2s)
        AnimatedVisibility(
            visible = state.mensajeExito != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp, start = 24.dp, end = 24.dp)
        ) {
            val escalaCheck by animateFloatAsState(
                targetValue = if (state.mensajeExito != null) 1f else 0.7f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "check_exito_facturacion"
            )
            Surface(
                shape = CircleShape,
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.CheckCircle,
                        contentDescription = null,
                        tint = EstiloApple.verde,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                scaleX = escalaCheck
                                scaleY = escalaCheck
                            }
                    )
                    Text(
                        text = state.mensajeExito.orEmpty(),
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.textoTitulo
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    val context = LocalContext.current

    state.documentoAConfirmarEnvio?.let { docAEnviar ->
        DialogoConfirmarEnvioIndividual(
            doc = docAEnviar,
            enviando = state.enviandoDocId == docAEnviar.id,
            onConfirmar = { viewModel.enviarDocumento(docAEnviar.id, context) },
            onCancelar = { viewModel.cancelarConfirmacionEnvio() }
        )
    }

    if (state.mostrarDialogoConfirmarLote) {
        DialogoConfirmarEnvioLote(
            totalPendientes = state.totalPendientesEnCola,
            enviando = state.enviandoLote,
            onConfirmar = { viewModel.enviarLotePendientes(context) },
            onCancelar = { viewModel.cancelarConfirmacionLote() }
        )
    }

    state.resultadoLoteReciente?.let { reporte ->
        DialogoResultadoLote(
            reporte = reporte,
            onCerrar = { viewModel.cerrarReporteLote() }
        )
    }

    DialogoTutorialContextual(
        visible = mostrarGuiaApisunat,
        tutorialId = "config_apisunat",
        onCerrar = { mostrarGuiaApisunat = false },
        onIrARuta = if (state.pestanaActual != 2) {
            { ruta ->
                if (ruta == "facturacion_emisor") viewModel.setPestana(2)
            }
        } else null
    )
}

@Composable
private fun CabeceraFacturacionModerna(
    isWide: Boolean,
    pestanaActual: Int,
    totalDocumentos: Int,
    sucursalNombre: String,
    emisorListo: Boolean,
    totalPendientes: Int,
    enviandoLote: Boolean,
    progresoLoteActual: Int,
    progresoLoteTotal: Int,
    operacionEnCurso: Boolean,
    onVolver: (() -> Unit)?,
    onSeleccionarPestana: (Int) -> Unit,
    onSolicitarEnvioLote: () -> Unit,
    onAbrirGuia: () -> Unit
) {
    val opcionesTabs = remember(totalDocumentos) {
        listOf(
            0 to if (totalDocumentos > 0) "Comprobantes ($totalDocumentos)" else "Comprobantes",
            1 to "Resumen",
            2 to "Emisor",
            3 to "Auditoría"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 14.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (onVolver != null) {
                    Surface(
                        onClick = onVolver,
                        enabled = !operacionEnCurso,
                        shape = CircleShape,
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.ChevronLeft,
                                contentDescription = "Volver",
                                tint = EstiloApple.textoTitulo,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(EstiloApple.acento, EstiloApple.indigo)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.FileText,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Facturación electrónica",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoTitulo
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = sucursalNombre.ifBlank { "Sede principal" },
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                color = EstiloApple.textoSecundario
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "·",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                color = EstiloApple.textoMuted
                            )
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (emisorListo) EstiloApple.verde else EstiloApple.ambar)
                        )
                        Text(
                            text = if (emisorListo) "Emisor activo" else "Completar emisor",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                color = EstiloApple.textoSecundario
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isWide) {
                SelectorSegmentadoApple(
                    opciones = opcionesTabs,
                    seleccionado = pestanaActual,
                    onSeleccionar = { if (!operacionEnCurso) onSeleccionarPestana(it) },
                    habilitado = !operacionEnCurso,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .widthIn(min = 390.dp, max = 470.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (totalPendientes > 0 || enviandoLote) {
                    val textoBotonLote = if (enviandoLote) {
                        if (progresoLoteTotal > 0) "Enviando $progresoLoteActual/$progresoLoteTotal…" else "Enviando…"
                    } else {
                        "Enviar pendientes ($totalPendientes)"
                    }
                    BotonPastilla(
                        texto = textoBotonLote,
                        onClick = onSolicitarEnvioLote,
                        icono = FeatherIcons.Send,
                        principal = !enviandoLote,
                        cargando = enviandoLote
                    )
                }

                BotonAyudaTutorialPill(
                    texto = "Guía",
                    onClick = onAbrirGuia
                )
            }
        }

        if (!isWide) {
            SelectorSegmentadoApple(
                opciones = opcionesTabs,
                seleccionado = pestanaActual,
                onSeleccionar = { if (!operacionEnCurso) onSeleccionarPestana(it) },
                habilitado = !operacionEnCurso,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun BarraProgresoLoteFiscal(
    actual: Int,
    total: Int,
    numero: String
) {
    val fraccion = (actual.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transmitiendo $actual de $total · $numero",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                        color = EstiloApple.textoTitulo
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${(fraccion * 100).toInt()}%",
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        color = EstiloApple.textoSecundario
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = fraccion.coerceAtLeast(0.03f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(EstiloApple.acento)
                )
            }
        }
    }
}
