package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EncabezadoPopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaPopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosUiState
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosViewModel
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pestaña principal de la bandeja fiscal electrónica.
 *
 * Composición en tres zonas, como en Mail o Archivos de iPadOS:
 * 1. Banda superior con el buscador y los filtros por estado (ancho completo).
 * 2. Los dos paneles de abajo, **a la misma altura**: la lista de comprobantes
 *    a la izquierda y el detalle del comprobante a la derecha.
 *
 * En tablet compacta la lista ocupa el ancho completo y, al abrir un
 * comprobante, su detalle ocupa la pantalla con una forma clara de volver.
 *
 * @param state Estado reactivo de la bandeja con documentos y filtros activos.
 * @param viewModel ViewModel de facturación para interactuar con selecciones y filtros.
 * @param isWide Booleano que determina si se renderiza en diseño de dos columnas (escritorio/tablet) o una columna.
 */
@Composable
fun PestanaDocumentos(
    state: FacturacionDocumentosUiState,
    viewModel: FacturacionDocumentosViewModel,
    isWide: Boolean
) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // ── 1. BANDA SUPERIOR: BUSCADOR + FILTRO DE ESTADO (una sola fila) ──
        // El filtro es un botón que abre un menú: así no hay una fila de
        // píldoras que compita visualmente con las pestañas de arriba.
        val estados = listOf(
            "TODOS" to ("Todos" to state.totalDocumentos),
            "PENDIENTE" to ("En cola" to state.totalSoloPendientes),
            FacturacionDocumento.ESTADO_ENVIADO to ("En trámite" to state.totalEnviados),
            "ATENCION" to ("Requieren atención" to state.totalRequierenAtencion),
            FacturacionDocumento.ESTADO_ACEPTADO to ("Aceptadas" to state.totalAceptados),
            FacturacionDocumento.ESTADO_ANULADO to ("Anuladas" to state.totalAnulados)
        )
        val filtroActual = estados.firstOrNull { it.first == state.filtroEstado }?.second
        var mostrarFiltros by remember { mutableStateOf(false) }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BuscadorApple(
                texto = state.busquedaTexto,
                onTextoCambiado = { viewModel.setBusquedaTexto(it) },
                marcador = "Buscar por número, cliente o serie…",
                modifier = Modifier.weight(1f)
            )

            Box {
                BotonPastilla(
                    texto = if (filtroActual != null) {
                        "${filtroActual.first} (${filtroActual.second})"
                    } else {
                        "Todos"
                    },
                    onClick = { mostrarFiltros = !mostrarFiltros },
                    icono = Icons.Default.FilterList,
                    destacado = state.filtroEstado != "TODOS"
                )

                PopoverApple(
                    abierto = mostrarFiltros,
                    onCerrar = { mostrarFiltros = false },
                    ancho = 250.dp,
                    desplazamientoY = 42.dp,
                    alineacion = Alignment.TopEnd
                ) {
                    EncabezadoPopoverApple(
                        titulo = "Estado ante SUNAT",
                        descripcion = "Elige el estado que quieres ver"
                    )
                    estados.forEach { (est, datos) ->
                        FilaPopoverApple(
                            texto = "${datos.first} (${datos.second})",
                            seleccionado = state.filtroEstado == est,
                            onClick = {
                                viewModel.setFiltroEstado(est)
                                mostrarFiltros = false
                            }
                        )
                    }
                }
            }
        }

        // ── 2. LOS DOS PANELES, A LA MISMA ALTURA ──
        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Panel izquierdo: lista de comprobantes
                Column(
                    modifier = Modifier
                        .weight(0.40f)
                        .fillMaxHeight()
                ) {
                    ListaDocumentos(
                        state = state,
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
                    )
                }

                // Panel derecho: detalle del comprobante (misma altura que la lista)
                Surface(
                    modifier = Modifier
                        .weight(0.60f)
                        .fillMaxHeight()
                        .padding(start = 8.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border)
                ) {
                    PanelDetalleDocumento(
                        doc = state.documentoSeleccionado,
                        state = state,
                        onEnviar = { docAEnviar ->
                            viewModel.solicitarConfirmacionEnvio(docAEnviar)
                        },
                        onCerrar = { viewModel.cerrarDetalle() }
                    )
                }
            }
        } else {
            // Compacta: la lista; al abrir un comprobante, su detalle a pantalla completa.
            val hayDetalle = state.documentoSeleccionado != null
            if (hayDetalle) {
                PanelDetalleDocumento(
                    doc = state.documentoSeleccionado,
                    state = state,
                    onEnviar = { docAEnviar ->
                        viewModel.solicitarConfirmacionEnvio(docAEnviar)
                    },
                    onCerrar = { viewModel.cerrarDetalle() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)
                )
            } else {
                ListaDocumentos(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp)
                )
            }
        }
    }
}

/**
 * Lista de comprobantes con sus estados de carga, vacío y pie de paginación.
 *
 * @param state Estado reactivo de la bandeja.
 * @param viewModel ViewModel de facturación.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun ListaDocumentos(
    state: FacturacionDocumentosUiState,
    viewModel: FacturacionDocumentosViewModel,
    modifier: Modifier = Modifier
) {
    val listaFiltrada = state.documentosFiltrados

    if (state.cargando && state.documentos.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = EstiloApple.acento,
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 3.dp
                )
                Text(
                    text = "Sincronizando la bandeja fiscal con el servidor…",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = FDColors.TextSecondary
                )
            }
        }
    } else if (listaFiltrada.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
        ) {
            EstadoVacioApple(
                icono = Icons.AutoMirrored.Filled.ReceiptLong,
                titulo = if (state.documentos.isEmpty()) {
                    "Todavía no hay comprobantes fiscales"
                } else {
                    "Ningún comprobante con esos filtros"
                },
                detalle = if (state.documentos.isEmpty()) {
                    "Cada venta registrada en el mostrador aparecerá aquí automáticamente, con su número, su cliente y su estado ante SUNAT."
                } else {
                    "Prueba con otra búsqueda o quita el filtro de estado para ver todos los comprobantes."
                }
            )
        }
    } else {
        LazyColumn(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            items(listaFiltrada) { doc ->
                TarjetaDocumentoItem(
                    doc = doc,
                    seleccionado = doc.id == state.documentoSeleccionado?.id,
                    onClick = { viewModel.seleccionarDocumento(doc) }
                )
            }

            item { PieCargaMas(state = state, onCargarMas = { viewModel.cargarMas() }) }
        }
    }
}

/**
 * Pie de la lista: cuenta de comprobantes cargados y acción de "cargar más".
 *
 * @param state Estado de la bandeja.
 * @param onCargarMas Aviso para pedir los siguientes comprobantes.
 */
@Composable
private fun PieCargaMas(
    state: FacturacionDocumentosUiState,
    onCargarMas: () -> Unit
) {
    if (state.documentos.size >= state.totalDocumentos || state.finDeLista) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Mostrando ${state.documentos.size} de ${state.totalDocumentos} comprobantes",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            color = FDColors.TextSecondary
        )
        BotonPastilla(
            texto = if (state.cargandoMas) "Cargando…" else "Cargar más (+50)",
            onClick = onCargarMas,
            cargando = state.cargandoMas
        )
    }
}

/**
 * Tarjeta de presentación de un comprobante fiscal en la lista de la bandeja.
 *
 * Muestra el número legal, tipo, receptor, fecha y monto formateado con el
 * símbolo congelado en el documento (Freno F3), junto a su insignia de estado
 * ante SUNAT.
 *
 * @param doc Documento fiscal a renderizar.
 * @param seleccionado Indica si el documento está activo en el panel de detalle.
 * @param onClick Acción al presionar el ítem.
 */
@Composable
fun TarjetaDocumentoItem(
    doc: FacturacionDocumento,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (seleccionado) EstiloApple.acento.copy(alpha = 0.07f) else EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(
            if (seleccionado) 1.5.dp else 0.5.dp,
            if (seleccionado) EstiloApple.acento else FDColors.Border
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Icono por tipo
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(EstiloApple.fondoPista),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (doc.tipo) {
                        "FACTURA" -> Icons.Default.Receipt
                        "NOTA_CREDITO" -> Icons.Default.RemoveCircleOutline
                        "COMUNICACION_BAJA" -> Icons.Default.Cancel
                        else -> Icons.Default.Description
                    },
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(19.dp)
                )
            }

            // Datos principales
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" },
                    style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = doc.clienteNombre.ifBlank { "Cliente ocasional" } +
                        (doc.clienteNumeroDoc.ifBlank { "" }.let { if (it.isBlank()) "" else " · $it" }),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val fechaFormateada = if (doc.fechaMs > 0L) {
                    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(doc.fechaMs))
                } else ""
                if (fechaFormateada.isNotBlank()) {
                    Text(
                        text = fechaFormateada,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary
                    )
                }
            }

            // Monto y Estado (Freno F3: símbolo propio del documento fiscal congelado)
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val simDoc = doc.monedaSimbolo.ifBlank { "S/" }
                Text(
                    text = "$simDoc ${MonedaHelper.formatearNumero(doc.total)}",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1
                )

                BadgeEstadoDoc(estado = doc.estadoEnvio, numeroQuemado = doc.numeroQuemado)
            }
        }
    }
}

/**
 * Insignia visual semántica que refleja el estado de transmisión fiscal de un comprobante.
 *
 * Discrimina entre estados rechazado (o número quemado), aceptado, en trámite, anulado o en cola.
 *
 * @param estado Estado de envío registrado en el documento.
 * @param numeroQuemado Booleano que indica si el número correlativo fue quemado por rechazo formal.
 */
@Composable
fun BadgeEstadoDoc(estado: String, numeroQuemado: Boolean = false) {
    val (color, label) = when {
        numeroQuemado || estado == FacturacionDocumento.ESTADO_RECHAZADO -> EstiloApple.rojo to "Rechazado"
        estado == FacturacionDocumento.ESTADO_ACEPTADO -> EstiloApple.verde to "Aceptado"
        estado == FacturacionDocumento.ESTADO_ENVIADO -> EstiloApple.acento to "En trámite"
        estado == FacturacionDocumento.ESTADO_ANULADO -> FDColors.TextTertiary to "Anulado"
        else -> EstiloApple.ambar to "En cola"
    }

    InsigniaCapsula(
        texto = label,
        color = color
    )
}
