package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosUiState
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosViewModel
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import compose.icons.FeatherIcons
import compose.icons.feathericons.FileText
import compose.icons.feathericons.RefreshCw
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Bandeja de comprobantes electrónicos SUNAT bajo estándar empresarial 2026+ (Apple HIG + M3E).
 *
 * En tablet horizontal (`isWide = true`), presenta vista maestro-detalle continua:
 * - Izquierda (38%): buscador, filtros con punto de estado y lista Inset Grouped de una sola capa.
 * - Derecha (62%): inspector ejecutivo en vivo con desglose contable, acciones y vista previa 80mm.
 *
 * En pantallas compactas alterna entre lista e inspector con retroceso limpio.
 */
@Composable
fun PestanaDocumentos(
    state: FacturacionDocumentosUiState,
    viewModel: FacturacionDocumentosViewModel,
    isWide: Boolean
) {
    val context = LocalContext.current

    // Al volver a primer plano tras una pausa real, refresca bandeja y venta vinculada.
    val lifecycleOwnerFacturacion = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwnerFacturacion) {
        var estuvoEnPausa = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> estuvoEnPausa = true
                Lifecycle.Event.ON_RESUME -> if (estuvoEnPausa) {
                    estuvoEnPausa = false
                    viewModel.refrescarBandeja()
                }
                else -> Unit
            }
        }
        lifecycleOwnerFacturacion.lifecycle.addObserver(observer)
        onDispose { lifecycleOwnerFacturacion.lifecycle.removeObserver(observer) }
    }

    val ejecutarEnvio: (FacturacionDocumento) -> Unit = { docAEnviar ->
        viewModel.solicitarConfirmacionEnvio(docAEnviar)
    }
    val ejecutarAnulacion: (FacturacionDocumento, String, Boolean, (Boolean, String) -> Unit) -> Unit =
        { docAAnular, motivo, emitirNC, onResultado ->
            viewModel.anularComprobanteFiscal(
                doc = docAAnular,
                motivo = motivo,
                emitirNotaCredito = emitirNC,
                context = context,
                onResultado = onResultado
            )
        }

    if (isWide) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(EstiloApple.fondoAgrupado)
                .padding(horizontal = 24.dp)
                .padding(top = 6.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PanelBandejaMaestra(
                state = state,
                viewModel = viewModel,
                modifier = Modifier
                    .weight(0.38f)
                    .fillMaxHeight()
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .weight(0.62f)
                    .fillMaxHeight()
            ) {
                PanelDetalleDocumento(
                    doc = state.documentoSeleccionado,
                    state = state,
                    isWide = true,
                    onEnviar = ejecutarEnvio,
                    onAnularComprobante = ejecutarAnulacion,
                    onCerrar = { viewModel.cerrarDetalle() },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    } else if (state.documentoSeleccionado != null) {
        PanelDetalleDocumento(
            doc = state.documentoSeleccionado,
            state = state,
            isWide = false,
            onEnviar = ejecutarEnvio,
            onAnularComprobante = ejecutarAnulacion,
            onCerrar = { viewModel.cerrarDetalle() },
            modifier = Modifier
                .fillMaxSize()
                .background(EstiloApple.fondoAgrupado)
        )
    } else {
        PanelBandejaMaestra(
            state = state,
            viewModel = viewModel,
            modifier = Modifier
                .fillMaxSize()
                .background(EstiloApple.fondoAgrupado)
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 16.dp)
        )
    }
}

@Composable
private fun PanelBandejaMaestra(
    state: FacturacionDocumentosUiState,
    viewModel: FacturacionDocumentosViewModel,
    modifier: Modifier = Modifier
) {
    val listaFiltrada = state.documentosFiltrados
    val totalDocs = state.totalDocumentos

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Buscador + sincronización rápida
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BuscadorApple(
                texto = state.busquedaTexto,
                onTextoCambiado = { viewModel.setBusquedaTexto(it) },
                marcador = "Buscar comprobante, cliente o RUC…",
                forma = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
            )

            BotonSincronizarBandeja(
                sincronizando = state.sincronizando,
                onClick = { viewModel.refrescarBandeja() }
            )
        }

        // Filtros de estado compactos y neutrales (punto mínimo 7.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PillFiltroFiscal(
                etiqueta = "Todos",
                conteo = totalDocs,
                colorPunto = null,
                seleccionado = state.filtroEstado == "TODOS",
                onClick = { viewModel.setFiltroEstado("TODOS") }
            )
            if (state.totalSoloPendientes > 0 || state.filtroEstado == "PENDIENTE") {
                PillFiltroFiscal(
                    etiqueta = "En cola",
                    conteo = state.totalSoloPendientes,
                    colorPunto = EstiloApple.ambar,
                    seleccionado = state.filtroEstado == "PENDIENTE",
                    onClick = { viewModel.setFiltroEstado("PENDIENTE") }
                )
            }
            if (state.totalEnviados > 0 || state.filtroEstado == FacturacionDocumento.ESTADO_ENVIADO) {
                PillFiltroFiscal(
                    etiqueta = "En trámite",
                    conteo = state.totalEnviados,
                    colorPunto = EstiloApple.acento,
                    seleccionado = state.filtroEstado == FacturacionDocumento.ESTADO_ENVIADO,
                    onClick = { viewModel.setFiltroEstado(FacturacionDocumento.ESTADO_ENVIADO) }
                )
            }
            if (state.totalRequierenAtencion > 0 || state.filtroEstado == "ATENCION") {
                PillFiltroFiscal(
                    etiqueta = "Atención",
                    conteo = state.totalRequierenAtencion,
                    colorPunto = EstiloApple.rojo,
                    seleccionado = state.filtroEstado == "ATENCION",
                    onClick = { viewModel.setFiltroEstado("ATENCION") }
                )
            }
            if (state.totalAceptados > 0 || state.filtroEstado == FacturacionDocumento.ESTADO_ACEPTADO) {
                PillFiltroFiscal(
                    etiqueta = "Aceptados",
                    conteo = state.totalAceptados,
                    colorPunto = EstiloApple.verde,
                    seleccionado = state.filtroEstado == FacturacionDocumento.ESTADO_ACEPTADO,
                    onClick = { viewModel.setFiltroEstado(FacturacionDocumento.ESTADO_ACEPTADO) }
                )
            }
            if (state.totalAnulados > 0 || state.filtroEstado == FacturacionDocumento.ESTADO_ANULADO) {
                PillFiltroFiscal(
                    etiqueta = "Anulados",
                    conteo = state.totalAnulados,
                    colorPunto = EstiloApple.grafito,
                    seleccionado = state.filtroEstado == FacturacionDocumento.ESTADO_ANULADO,
                    onClick = { viewModel.setFiltroEstado(FacturacionDocumento.ESTADO_ANULADO) }
                )
            }
        }

        // Lista Inset Grouped en una sola superficie plana (0.5.dp)
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (state.cargando && state.documentos.isEmpty()) {
                EsqueletoDocumentos(
                    filas = 6,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                )
            } else if (listaFiltrada.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EstadoVacioApple(
                            icono = FeatherIcons.FileText,
                            titulo = if (state.documentos.isEmpty()) {
                                "Todavía no hay comprobantes"
                            } else {
                                "Sin coincidencias en este filtro"
                            },
                            detalle = if (state.documentos.isEmpty()) {
                                "Cada venta emitida en mostrador aparecerá aquí con su correlativo y estado SUNAT."
                            } else {
                                "Prueba con otro término o regresa a \"Todos\"."
                            }
                        )
                        if (state.documentos.isNotEmpty()) {
                            BotonPastilla(
                                texto = "Mostrar todos",
                                onClick = {
                                    viewModel.setBusquedaTexto("")
                                    viewModel.setFiltroEstado("TODOS")
                                },
                                destacado = true
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    flingBehavior = recuerdoFlingAppleSuave(),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    itemsIndexed(
                        items = listaFiltrada,
                        key = { _, doc -> doc.id.ifBlank { "${doc.serie}-${doc.correlativo}-${doc.fechaMs}" } },
                        contentType = { _, _ -> "comprobante_fila" }
                    ) { index, doc ->
                        if (index > 0) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = EstiloApple.separador.copy(alpha = 0.45f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        FilaComprobanteBandeja(
                            doc = doc,
                            seleccionado = doc.id == state.documentoSeleccionado?.id,
                            onClick = { viewModel.seleccionarDocumento(doc) }
                        )
                    }

                    item(key = "pie_carga_mas") {
                        PieCargaMas(
                            state = state,
                            onCargarMas = { viewModel.cargarMas() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BotonSincronizarBandeja(
    sincronizando: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (!sincronizando) onClick() },
        shape = CircleShape,
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (sincronizando) {
                CargaApple(
                    size = 15.dp,
                    strokeWidth = 2.dp,
                    color = EstiloApple.acento
                )
            } else {
                Icon(
                    imageVector = FeatherIcons.RefreshCw,
                    contentDescription = "Sincronizar bandeja",
                    tint = EstiloApple.textoTitulo,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun PillFiltroFiscal(
    etiqueta: String,
    conteo: Int,
    colorPunto: Color?,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    val fondo = if (seleccionado) EstiloApple.textoTitulo else EstiloApple.fondoTarjeta
    val colorTexto = if (seleccionado) EstiloApple.fondoTarjeta else EstiloApple.textoSecundario

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = fondo,
        border = if (seleccionado) null else BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.height(32.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (colorPunto != null && !seleccionado) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(colorPunto)
                )
            }
            Text(
                text = etiqueta,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium,
                    color = colorTexto
                ),
                maxLines = 1
            )
            Text(
                text = conteo.toString(),
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = if (seleccionado) EstiloApple.fondoTarjeta.copy(alpha = 0.78f) else EstiloApple.textoMuted
                )
            )
        }
    }
}

@Composable
private fun PieCargaMas(
    state: FacturacionDocumentosUiState,
    onCargarMas: () -> Unit
) {
    if (state.documentos.size >= state.totalDocumentos || state.finDeLista) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        BotonPastilla(
            texto = if (state.cargandoMas) "Cargando…" else "Cargar más (+50)",
            onClick = onCargarMas,
            destacado = true,
            cargando = state.cargandoMas,
            habilitado = !state.cargandoMas
        )
    }
}

@Composable
private fun FilaComprobanteBandeja(
    doc: FacturacionDocumento,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    val simboloDoc = doc.monedaSimbolo.ifBlank { "S/" }
    val fechaStr = remember(doc.fechaMs) {
        if (doc.fechaMs > 0L) {
            SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.US).format(Date(doc.fechaMs))
        } else "Fecha pendiente"
    }

    val tipoSigla = remember(doc.tipo) {
        when (doc.tipo.uppercase(Locale.US)) {
            "BOLETA" -> "B"
            "FACTURA" -> "F"
            "NOTA_CREDITO" -> "NC"
            "COMUNICACION_BAJA", "BAJA" -> "CB"
            else -> doc.tipo.take(2).uppercase(Locale.US)
        }
    }

    val fondoFila = if (seleccionado) {
        EstiloApple.acento.copy(alpha = if (FDColors.isDark) 0.16f else 0.08f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(fondoFila)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Indicador sutil lateral de selección + insignia neutra de tipo
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (seleccionado) EstiloApple.acento else EstiloApple.fondoPista),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tipoSigla,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (seleccionado) Color.White else EstiloApple.textoSecundario
                )
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = EstiloApple.textoTitulo
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = doc.clienteNombre.ifBlank { "Consumidor Final" },
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.5.sp,
                    color = EstiloApple.textoSecundario
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = fechaStr,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum",
                    color = EstiloApple.textoMuted
                ),
                maxLines = 1
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "$simboloDoc ${MonedaHelper.formatearNumero(doc.total)}",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = EstiloApple.textoTitulo
                ),
                maxLines = 1
            )

            IndicadorEstadoDocMinimo(
                estado = doc.estadoEnvio,
                quemado = doc.numeroQuemado,
                reemplazado = doc.reemplazadoPorDocId.isNotBlank()
            )
        }
    }
}

@Composable
private fun IndicadorEstadoDocMinimo(
    estado: String,
    quemado: Boolean,
    reemplazado: Boolean
) {
    val (colorPunto, etiqueta) = when {
        reemplazado -> EstiloApple.grafito to "Reemplazado"
        quemado || estado == FacturacionDocumento.ESTADO_RECHAZADO ->
            EstiloApple.rojo to if (quemado) "Rechazado" else "Atención"
        estado == FacturacionDocumento.ESTADO_ACEPTADO -> EstiloApple.verde to "Aceptado"
        estado == FacturacionDocumento.ESTADO_ENVIADO -> EstiloApple.acento to "En trámite"
        estado == FacturacionDocumento.ESTADO_ANULADO -> EstiloApple.grafito to "Anulado"
        else -> EstiloApple.ambar to "En cola"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(colorPunto)
        )
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = EstiloApple.textoSecundario
            ),
            maxLines = 1
        )
    }
}
