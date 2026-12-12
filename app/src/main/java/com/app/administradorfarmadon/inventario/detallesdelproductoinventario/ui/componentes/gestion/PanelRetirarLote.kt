package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.ClienteAfectadoLote
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PreviewRetiroLote
import com.app.administradorfarmadon.inventario.compartido.modelo.RetiroLoteSede
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BannerAlertaAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EscenarioAccionLote6436
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaResumenAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MotivoAccionCardItem
import com.app.administradorfarmadon.inventario.compartido.ui.apple.OverlayExitoAccionLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorSegmentadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TipoAnimacionAccionLote
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.AlertOctagon
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.Check
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Clock
import compose.icons.feathericons.MapPin
import compose.icons.feathericons.Shield
import compose.icons.feathericons.Slash
import compose.icons.feathericons.Truck
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MOTIVOS_RETIRO_CARDS = listOf(
    MotivoAccionCardItem("Alerta sanitaria", "Alerta sanitaria", FeatherIcons.Shield),
    MotivoAccionCardItem("Lote defectuoso", "Lote defectuoso", FeatherIcons.AlertTriangle),
    MotivoAccionCardItem("Vencimiento próximo", "Vencimiento próximo", FeatherIcons.Clock),
    MotivoAccionCardItem("Retiro del fabricante", "Retiro del fabricante", FeatherIcons.AlertOctagon)
)

private val FUENTES_RETIRO_LOTE = listOf(
    "LABORATORIO" to "Laboratorio",
    "DIGEMID" to "DIGEMID",
    "PROVEEDOR" to "Proveedor",
    "CALIDAD_INTERNA" to "Calidad"
)

private val MOTIVOS_LIBERACION_CARDS = listOf(
    MotivoAccionCardItem("El laboratorio levantó el retiro", "El laboratorio levantó el retiro", FeatherIcons.CheckCircle),
    MotivoAccionCardItem("Error de identificación del lote", "Error de identificación", FeatherIcons.AlertCircle),
    MotivoAccionCardItem("Orden sanitaria actualizada", "Orden actualizada", FeatherIcons.Shield),
    MotivoAccionCardItem("Verificación de calidad favorable", "Calidad favorable", FeatherIcons.CheckCircle)
)

private const val MAX_CLIENTES_VISIBLES = 5

/**
 * Panel Apple HIG + M3E (64% / 36%) para marcar o liberar un retiro sanitario de lote.
 *
 * El overlay de confirmación vive por encima del contenido para que la escucha en
 * vivo de Firestore no corte la animación al cambiar `retiroLoteActivo`.
 */
@Composable
internal fun PanelRetirarLote(
    producto: MoldeProductos,
    lote: LoteProducto,
    isPrivileged: Boolean,
    preview: PreviewRetiroLote?,
    cargandoPreview: Boolean,
    errorPreview: String?,
    procesando: Boolean,
    error: String?,
    mostrarAlcanceMultisede: Boolean = false,
    exito: Boolean = false,
    exitoLiberacion: Boolean = false,
    onVolver: () -> Unit,
    onAnimacionExitoTerminada: () -> Unit = onVolver,
    onReintentarPreview: () -> Unit,
    onConfirmar: (motivo: String, fuente: String) -> Unit,
    onLiberar: (motivo: String) -> Unit,
    onIrADevolucionOBaja: () -> Unit = {}
) {
    val yaRetirado = lote.retiroLoteActivo || preview?.yaRetirado == true
    val overlayVisible = exito || exitoLiberacion
    val subtitulo = remember(producto.nombre, lote.numero, lote.vencimiento) {
        buildString {
            append(producto.nombre)
            append(" · Lote ")
            append(lote.numero.ifBlank { "sin número" })
        }
    }

    var ultimoMotivoConfirmado by remember(lote.claveIdentidad) { mutableStateOf("") }
    var ultimaFuenteConfirmada by remember(lote.claveIdentidad) { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            CabeceraAccionLoteApple(
                titulo = if (yaRetirado) "Lote retirado" else "Retirar lote",
                subtitulo = subtitulo,
                procesando = procesando || overlayVisible,
                tutorialId = "lote_retirar_lote",
                onVolver = onVolver
            )

            if (yaRetirado) {
                ContenidoLiberarRetiro(
                    producto = producto,
                    lote = lote,
                    preview = preview,
                    isPrivileged = isPrivileged,
                    procesando = procesando,
                    overlayVisible = overlayVisible,
                    error = error,
                    mostrarAlcanceMultisede = mostrarAlcanceMultisede,
                    onLiberar = { motivo ->
                        ultimoMotivoConfirmado = motivo
                        onLiberar(motivo)
                    },
                    onIrADevolucionOBaja = onIrADevolucionOBaja,
                    modifier = Modifier.weight(1f)
                )
            } else {
                ContenidoMarcarRetiro(
                    producto = producto,
                    lote = lote,
                    preview = preview,
                    cargandoPreview = cargandoPreview,
                    errorPreview = errorPreview,
                    isPrivileged = isPrivileged,
                    procesando = procesando,
                    overlayVisible = overlayVisible,
                    error = error,
                    mostrarAlcanceMultisede = mostrarAlcanceMultisede,
                    onReintentarPreview = onReintentarPreview,
                    onConfirmar = { motivo, fuente ->
                        ultimoMotivoConfirmado = motivo
                        ultimaFuenteConfirmada = etiquetaFuente(fuente)
                        onConfirmar(motivo, fuente)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val tipoAnimacion = if (exitoLiberacion) {
            TipoAnimacionAccionLote.RESOLVER_LIBERAR
        } else {
            TipoAnimacionAccionLote.RETIRAR_LOTE
        }
        val detalleAnimacion = when {
            exitoLiberacion && ultimoMotivoConfirmado.isNotBlank() -> ultimoMotivoConfirmado
            exito && ultimoMotivoConfirmado.isNotBlank() && ultimaFuenteConfirmada.isNotBlank() ->
                "$ultimoMotivoConfirmado · Orden de $ultimaFuenteConfirmada"
            else -> tipoAnimacion.subtituloDefault
        }

        OverlayExitoAccionLote(
            visible = overlayVisible,
            tipo = tipoAnimacion,
            detalle = detalleAnimacion,
            modifier = Modifier.matchParentSize(),
            onAnimacionTerminada = onAnimacionExitoTerminada
        )
    }
}

@Composable
private fun ContenidoMarcarRetiro(
    producto: MoldeProductos,
    lote: LoteProducto,
    preview: PreviewRetiroLote?,
    cargandoPreview: Boolean,
    errorPreview: String?,
    isPrivileged: Boolean,
    procesando: Boolean,
    overlayVisible: Boolean,
    error: String?,
    mostrarAlcanceMultisede: Boolean,
    onReintentarPreview: () -> Unit,
    onConfirmar: (motivo: String, fuente: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var fuenteSeleccionada by remember(lote.claveIdentidad) { mutableStateOf("") }
    var motivoSeleccionado by remember(lote.claveIdentidad) { mutableStateOf("") }

    val sedesVisibles = if (mostrarAlcanceMultisede) preview?.sedes.orEmpty() else emptyList()
    val totalFisicoLocal = (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
    val totalAfectado = sedesVisibles.sumOf { it.cantidad }.takeIf { it > 0.001 } ?: totalFisicoLocal
    val fuenteLabel = etiquetaFuente(fuenteSeleccionada)
    val puedeConfirmar = isPrivileged &&
        !procesando &&
        !overlayVisible &&
        (!mostrarAlcanceMultisede || (!cargandoPreview && errorPreview == null)) &&
        fuenteSeleccionada.isNotBlank() &&
        motivoSeleccionado.isNotBlank()

    EscenarioAccionLote6436(
        modifier = modifier,
        panelIzquierdo = { modCol ->
            Column(
                modifier = modCol,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TarjetaDecisionRetiro(
                    fuenteSeleccionada = fuenteSeleccionada,
                    onSeleccionarFuente = { fuenteSeleccionada = it },
                    motivoSeleccionado = motivoSeleccionado,
                    onSeleccionarMotivo = { motivoSeleccionado = it },
                    habilitado = !procesando && !overlayVisible
                )

                TarjetaAlcanceYTrazabilidad(
                    producto = producto,
                    lote = lote,
                    preview = preview,
                    cargandoPreview = cargandoPreview,
                    errorPreview = errorPreview,
                    mostrarAlcanceMultisede = mostrarAlcanceMultisede,
                    sedes = sedesVisibles,
                    totalFisicoLocal = totalFisicoLocal,
                    procesando = procesando,
                    onReintentarPreview = onReintentarPreview
                )
            }
        },
        panelDerecho = { modCol ->
            Box(
                modifier = modCol,
                contentAlignment = Alignment.TopCenter
            ) {
                TarjetaAccionLoteApple(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                ) {
                    EncabezadoEstadoPunto(
                        titulo = "Confirmación de bloqueo",
                        etiquetaEstado = "Bloqueo inmediato",
                        colorPunto = EstiloApple.rojo
                    )

                    Column(modifier = Modifier.fillMaxWidth()) {
                        FilaResumenAccionLote(
                            etiqueta = "Alcance",
                            valor = when {
                                mostrarAlcanceMultisede && sedesVisibles.size > 1 ->
                                    "Toda la farmacia (${sedesVisibles.size} sedes)"
                                mostrarAlcanceMultisede -> "Toda la farmacia"
                                else -> "Esta sede"
                            }
                        )
                        DivisorFino()
                        FilaResumenAccionLote(
                            etiqueta = "Fuente",
                            valor = fuenteLabel,
                            colorValor = if (fuenteSeleccionada.isBlank()) {
                                EstiloApple.textoMuted
                            } else {
                                EstiloApple.textoTitulo
                            }
                        )
                        DivisorFino()
                        FilaResumenAccionLote(
                            etiqueta = "Motivo",
                            valor = motivoSeleccionado.ifBlank { "Sin elegir" },
                            colorValor = if (motivoSeleccionado.isBlank()) {
                                EstiloApple.textoMuted
                            } else {
                                EstiloApple.textoTitulo
                            }
                        )
                        DivisorFino()
                        FilaResumenAccionLote(
                            etiqueta = "Unidades afectadas",
                            valor = FormatoCantidadInventario.formatear(totalAfectado, producto)
                        )
                    }

                    Text(
                        text = "Inmoviliza este lote en caja, traslados y stock disponible sin borrar existencias ni historial.",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = EstiloApple.textoSecundario
                    )

                    if (!isPrivileged) {
                        BannerAlertaAccionLote(
                            icono = FeatherIcons.AlertCircle,
                            texto = "Solo un dueño, administrador o supervisor puede retirar lotes.",
                            color = EstiloApple.ambar
                        )
                    }

                    if (error != null) {
                        BannerAlertaAccionLote(
                            icono = FeatherIcons.AlertCircle,
                            texto = error,
                            color = EstiloApple.rojo
                        )
                    }

                    BotonPastilla(
                        texto = when {
                            procesando -> "Retirando…"
                            mostrarAlcanceMultisede && sedesVisibles.size > 1 ->
                                "Retirar en ${sedesVisibles.size} sedes"
                            else -> "Retirar lote"
                        },
                        icono = FeatherIcons.Slash,
                        onClick = { onConfirmar(motivoSeleccionado, fuenteSeleccionada) },
                        colorFondo = EstiloApple.rojo,
                        habilitado = puedeConfirmar,
                        cargando = procesando,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick()
                    )
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaDecisionRetiro(
    fuenteSeleccionada: String,
    onSeleccionarFuente: (String) -> Unit,
    motivoSeleccionado: String,
    onSeleccionarMotivo: (String) -> Unit,
    habilitado: Boolean
) {
    TarjetaAccionLoteApple {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "¿Quién ordena el retiro?",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.textoTitulo
                )
                Text(
                    text = "Fuente oficial",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.textoMuted
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FUENTES_RETIRO_LOTE.forEach { (clave, etiqueta) ->
                    val seleccionada = clave == fuenteSeleccionada
                    Surface(
                        color = if (seleccionada) EstiloApple.rojo.copy(alpha = 0.12f) else EstiloApple.fondoPista,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            0.5.dp,
                            if (seleccionada) EstiloApple.rojo else EstiloApple.bordeTarjeta
                        ),
                        modifier = Modifier.clickable(enabled = habilitado) { onSeleccionarFuente(clave) }
                    ) {
                        Text(
                            text = etiqueta,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.sp,
                                fontWeight = if (seleccionada) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (seleccionada) EstiloApple.rojo else EstiloApple.textoSecundario,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        DivisorFino()

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "¿Por qué se retira el lote?",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.textoTitulo
                )
                Text(
                    text = "Motivo principal",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.textoMuted
                )
            }

            CuadriculaOpcionesLimpias(
                opciones = MOTIVOS_RETIRO_CARDS,
                seleccionadoId = motivoSeleccionado,
                colorSeleccion = EstiloApple.rojo,
                habilitado = habilitado,
                onSeleccionar = { onSeleccionarMotivo(it.id) }
            )
        }
    }
}

@Composable
private fun TarjetaAlcanceYTrazabilidad(
    producto: MoldeProductos,
    lote: LoteProducto,
    preview: PreviewRetiroLote?,
    cargandoPreview: Boolean,
    errorPreview: String?,
    mostrarAlcanceMultisede: Boolean,
    sedes: List<RetiroLoteSede>,
    totalFisicoLocal: Double,
    procesando: Boolean,
    onReintentarPreview: () -> Unit
) {
    val afectados = preview?.clientesAfectados.orEmpty()
    val formatoFecha = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    TarjetaAccionLoteApple {
        EncabezadoEstadoPunto(
            titulo = if (mostrarAlcanceMultisede) "Sedes con este lote" else "Sede afectada",
            etiquetaEstado = if (mostrarAlcanceMultisede && sedes.size > 1) {
                "${sedes.size} sedes"
            } else {
                "Bloqueo en POS"
            },
            colorPunto = EstiloApple.rojo
        )

        when {
            !mostrarAlcanceMultisede -> {
                FilaSedeLimpia(
                    nombreSede = "Esta sede",
                    detalle = "${producto.nombre} · Lote ${lote.numero.ifBlank { "sin número" }}",
                    cantidad = FormatoCantidadInventario.formatear(totalFisicoLocal, producto)
                )
            }
            cargandoPreview -> {
                PulsoCargaSutil(texto = "Consultando sedes con este lote…")
            }
            errorPreview != null -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorPreview,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = EstiloApple.rojo,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    BotonPastilla(
                        texto = "Reintentar",
                        onClick = onReintentarPreview,
                        habilitado = !procesando
                    )
                }
            }
            sedes.isEmpty() -> {
                FilaSedeLimpia(
                    nombreSede = "Sede actual",
                    detalle = "${producto.nombre} · Lote ${lote.numero.ifBlank { "sin número" }}",
                    cantidad = FormatoCantidadInventario.formatear(totalFisicoLocal, producto)
                )
            }
            else -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    sedes.forEachIndexed { indice, sede ->
                        if (indice > 0) DivisorFino()
                        FilaSedeLimpia(
                            nombreSede = sede.sedeNombre.ifBlank { sede.sedeId },
                            detalle = "${producto.nombre} · Lote ${lote.numero.ifBlank { "sin número" }}",
                            cantidad = FormatoCantidadInventario.formatear(sede.cantidad, producto)
                        )
                    }
                }
            }
        }

        DivisorFino()

        val textoClientes = when {
            preview == null && cargandoPreview -> "En espera"
            preview?.clientesAfectadosCargando == true -> "Buscando…"
            preview != null && !preview.clientesAfectadosLegible -> "Sin lectura"
            afectados.size == 1 -> "1 comprobante"
            afectados.isNotEmpty() -> "${afectados.size} comprobantes"
            else -> "Sin ventas recientes"
        }
        val colorPuntoClientes = when {
            preview?.clientesAfectadosCargando == true -> EstiloApple.textoMuted
            afectados.isNotEmpty() -> EstiloApple.ambar
            preview != null && !preview.clientesAfectadosLegible -> EstiloApple.textoMuted
            else -> EstiloApple.verde
        }

        EncabezadoEstadoPunto(
            titulo = "Ya vendido de este lote",
            etiquetaEstado = textoClientes,
            colorPunto = colorPuntoClientes
        )

        when {
            preview?.clientesAfectadosCargando == true || (preview == null && cargandoPreview) -> {
                PulsoCargaSutil(
                    texto = "Revisando comprobantes recientes en segundo plano (no bloquea el retiro)…"
                )
            }
            preview != null && !preview.clientesAfectadosLegible -> {
                Text(
                    text = "No se pudo consultar el historial de ventas recientes de este lote.",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = EstiloApple.textoSecundario
                )
            }
            afectados.isEmpty() -> {
                Text(
                    text = "Ningún cliente recibió unidades de este lote en las ventas recientes.",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = EstiloApple.textoSecundario
                )
            }
            else -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val visibles = afectados.take(MAX_CLIENTES_VISIBLES)
                    visibles.forEachIndexed { indice, afectado ->
                        if (indice > 0) DivisorFino()
                        FilaClienteAfectadoLimpia(
                            afectado = afectado,
                            producto = producto,
                            formatoFecha = formatoFecha
                        )
                    }
                    if (afectados.size > MAX_CLIENTES_VISIBLES) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "y ${afectados.size - MAX_CLIENTES_VISIBLES} comprobantes más en el historial.",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.textoSecundario
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContenidoLiberarRetiro(
    producto: MoldeProductos,
    lote: LoteProducto,
    preview: PreviewRetiroLote?,
    isPrivileged: Boolean,
    procesando: Boolean,
    overlayVisible: Boolean,
    error: String?,
    mostrarAlcanceMultisede: Boolean,
    onLiberar: (motivo: String) -> Unit,
    onIrADevolucionOBaja: () -> Unit,
    modifier: Modifier = Modifier
) {
    var motivoSeleccionado by remember(lote.claveIdentidad) { mutableStateOf("") }
    val retiroServidor = preview?.retiroExistente
    val motivoRetiro = lote.retiroLoteMotivo.ifBlank { retiroServidor?.motivo.orEmpty() }
    val fuenteRetiro = retiroServidor?.fuente.orEmpty()
    val autorRetiro = lote.retiroLotePor.ifBlank { retiroServidor?.creadoPor.orEmpty() }
    val fechaMsRetiro = lote.retiroLoteEnMs.takeIf { it > 0L } ?: (retiroServidor?.creadoEnMs ?: 0L)
    val fechaTexto = remember(fechaMsRetiro) {
        if (fechaMsRetiro > 0L) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(fechaMsRetiro))
        } else {
            ""
        }
    }
    val unidadesInmovilizadas = (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
    val sedesAfectadas = if (mostrarAlcanceMultisede) {
        preview?.sedes.orEmpty().ifEmpty { retiroServidor?.sedes.orEmpty() }
    } else {
        emptyList()
    }

    EscenarioAccionLote6436(
        modifier = modifier,
        panelIzquierdo = { modCol ->
            Column(
                modifier = modCol,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TarjetaAccionLoteApple {
                    EncabezadoEstadoPunto(
                        titulo = "Motivo para reactivar el lote",
                        etiquetaEstado = "Bloqueado en POS",
                        colorPunto = EstiloApple.rojo
                    )

                    if (isPrivileged) {
                        CuadriculaOpcionesLimpias(
                            opciones = MOTIVOS_LIBERACION_CARDS,
                            seleccionadoId = motivoSeleccionado,
                            colorSeleccion = EstiloApple.verde,
                            habilitado = !procesando && !overlayVisible,
                            onSeleccionar = { motivoSeleccionado = it.id }
                        )
                    } else {
                        BannerAlertaAccionLote(
                            icono = FeatherIcons.AlertCircle,
                            texto = "Solo un dueño, administrador o supervisor puede reactivar un lote retirado.",
                            color = EstiloApple.ambar
                        )
                    }
                }

                if (sedesAfectadas.isNotEmpty() || preview?.clientesAfectados?.isNotEmpty() == true) {
                    val formatoFecha = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
                    TarjetaAccionLoteApple {
                        if (sedesAfectadas.isNotEmpty()) {
                            EncabezadoEstadoPunto(
                                titulo = "Sedes donde está bloqueado",
                                etiquetaEstado = "${sedesAfectadas.size} sedes",
                                colorPunto = EstiloApple.rojo
                            )
                            Column(modifier = Modifier.fillMaxWidth()) {
                                sedesAfectadas.forEachIndexed { indice, sede ->
                                    if (indice > 0) DivisorFino()
                                    FilaSedeLimpia(
                                        nombreSede = sede.sedeNombre.ifBlank { sede.sedeId },
                                        detalle = "${producto.nombre} · Lote ${lote.numero}",
                                        cantidad = FormatoCantidadInventario.formatear(sede.cantidad, producto)
                                    )
                                }
                            }
                        }
                        val afectados = preview?.clientesAfectados.orEmpty()
                        if (afectados.isNotEmpty()) {
                            if (sedesAfectadas.isNotEmpty()) DivisorFino()
                            EncabezadoEstadoPunto(
                                titulo = "Ya vendido de este lote",
                                etiquetaEstado = if (afectados.size == 1) "1 comprobante" else "${afectados.size} comprobantes",
                                colorPunto = EstiloApple.ambar
                            )
                            Column(modifier = Modifier.fillMaxWidth()) {
                                afectados.take(MAX_CLIENTES_VISIBLES).forEachIndexed { indice, afectado ->
                                    if (indice > 0) DivisorFino()
                                    FilaClienteAfectadoLimpia(
                                        afectado = afectado,
                                        producto = producto,
                                        formatoFecha = formatoFecha
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        panelDerecho = { modCol ->
            Box(
                modifier = modCol,
                contentAlignment = Alignment.TopCenter
            ) {
                TarjetaAccionLoteApple(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                ) {
                    EncabezadoEstadoPunto(
                        titulo = "Estado del retiro",
                        etiquetaEstado = "Retiro activo",
                        colorPunto = EstiloApple.rojo
                    )

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (motivoRetiro.isNotBlank()) {
                            FilaResumenAccionLote(
                                etiqueta = "Motivo del retiro",
                                valor = motivoRetiro
                            )
                            DivisorFino()
                        }
                        if (fuenteRetiro.isNotBlank()) {
                            FilaResumenAccionLote(
                                etiqueta = "Fuente",
                                valor = etiquetaFuente(fuenteRetiro)
                            )
                            DivisorFino()
                        }
                        if (autorRetiro.isNotBlank() || fechaTexto.isNotBlank()) {
                            FilaResumenAccionLote(
                                etiqueta = "Registrado",
                                valor = listOf(autorRetiro, fechaTexto)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                            )
                            DivisorFino()
                        }
                        FilaResumenAccionLote(
                            etiqueta = "Unidades bloqueadas",
                            valor = FormatoCantidadInventario.formatear(unidadesInmovilizadas, producto)
                        )
                        DivisorFino()
                        FilaResumenAccionLote(
                            etiqueta = "Motivo liberación",
                            valor = motivoSeleccionado.ifBlank { "Sin elegir" },
                            colorValor = if (motivoSeleccionado.isBlank()) {
                                EstiloApple.textoMuted
                            } else {
                                EstiloApple.textoTitulo
                            }
                        )
                    }

                    Text(
                        text = "Mientras siga retirado no se puede vender ni trasladar entre sedes.",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = EstiloApple.textoSecundario
                    )

                    if (error != null) {
                        BannerAlertaAccionLote(
                            icono = FeatherIcons.AlertCircle,
                            texto = error,
                            color = EstiloApple.rojo
                        )
                    }

                    if (isPrivileged) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BotonPastilla(
                                texto = if (procesando) "Liberando…" else "Liberar retiro",
                                icono = FeatherIcons.CheckCircle,
                                colorFondo = EstiloApple.verde,
                                onClick = { onLiberar(motivoSeleccionado) },
                                habilitado = !procesando && !overlayVisible && motivoSeleccionado.isNotBlank(),
                                cargando = procesando,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bounceClick()
                            )

                            if (unidadesInmovilizadas > 0.001) {
                                BotonPastilla(
                                    texto = "Devolver al proveedor o dar de baja",
                                    icono = FeatherIcons.Truck,
                                    onClick = onIrADevolucionOBaja,
                                    habilitado = !procesando && !overlayVisible,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bounceClick()
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun EncabezadoEstadoPunto(
    titulo: String,
    etiquetaEstado: String,
    colorPunto: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = titulo,
            style = EstiloApple.tituloSeccion.copy(
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = EstiloApple.textoTitulo,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colorPunto)
            )
            Text(
                text = etiquetaEstado,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = EstiloApple.textoSecundario,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CuadriculaOpcionesLimpias(
    opciones: List<MotivoAccionCardItem>,
    seleccionadoId: String,
    colorSeleccion: Color,
    habilitado: Boolean,
    onSeleccionar: (MotivoAccionCardItem) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        opciones.chunked(1).forEach { fila ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                fila.forEach { item ->
                    FilaOpcionLimpia(
                        item = item,
                        seleccionado = item.id == seleccionadoId,
                        colorSeleccion = colorSeleccion,
                        habilitado = habilitado,
                        onClick = { onSeleccionar(item) },
                        modifier = Modifier.weight(1f)
                    )
                }

            }
        }
    }
}

@Composable
private fun FilaOpcionLimpia(
    item: MotivoAccionCardItem,
    seleccionado: Boolean,
    colorSeleccion: Color,
    habilitado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fondo by animateColorAsState(
        targetValue = if (seleccionado) {
            colorSeleccion.copy(alpha = 0.08f)
        } else {
            EstiloApple.fondoPista.copy(alpha = 0.45f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "fondoOpcionRetiro"
    )
    val borde by animateColorAsState(
        targetValue = if (seleccionado) colorSeleccion else EstiloApple.bordeTarjeta,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "bordeOpcionRetiro"
    )

    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(fondo)
            .border(
                width = if (seleccionado) 1.2.dp else 0.5.dp,
                color = borde,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(enabled = habilitado) { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = item.icono,
            contentDescription = null,
            tint = if (seleccionado) colorSeleccion else EstiloApple.textoSecundario,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = item.titulo,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.5.sp,
                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = EstiloApple.textoTitulo,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (seleccionado) colorSeleccion else Color.Transparent)
                .border(
                    width = if (seleccionado) 0.dp else 1.2.dp,
                    color = if (seleccionado) Color.Transparent else EstiloApple.bordeTarjeta,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (seleccionado) {
                Icon(
                    imageVector = FeatherIcons.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun FilaSedeLimpia(
    nombreSede: String,
    detalle: String,
    cantidad: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(EstiloApple.fondoPista),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.MapPin,
                contentDescription = null,
                tint = EstiloApple.textoSecundario,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = nombreSede,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = EstiloApple.textoSecundario,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = cantidad,
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = EstiloApple.textoTitulo
        )
    }
}

@Composable
private fun FilaClienteAfectadoLimpia(
    afectado: ClienteAfectadoLote,
    producto: MoldeProductos,
    formatoFecha: SimpleDateFormat
) {
    val subtitulo = remember(afectado) {
        listOfNotNull(
            afectado.comprobante.takeIf { it.isNotBlank() },
            afectado.fechaMs.takeIf { it > 0L }?.let { formatoFecha.format(Date(it)) },
            afectado.sedeNombre.takeIf { it.isNotBlank() },
            afectado.documento.takeIf { it.isNotBlank() }
        ).joinToString(" · ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = afectado.nombre,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitulo.isNotBlank()) {
                Text(
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = FormatoCantidadInventario.formatear(afectado.cantidadFisica, producto),
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = EstiloApple.textoTitulo
        )
    }
}

@Composable
private fun PulsoCargaSutil(texto: String) {
    val transicion = rememberInfiniteTransition(label = "pulsoRetiro")
    val alphaAnim by transicion.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alphaPulsoRetiro"
    )
    Text(
        text = texto,
        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
        color = EstiloApple.textoSecundario,
        modifier = Modifier.graphicsLayer { alpha = alphaAnim }
    )
}

@Composable
private fun DivisorFino() {
    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
}

private fun etiquetaFuente(fuente: String): String =
    FUENTES_RETIRO_LOTE.firstOrNull { it.first == fuente }?.second ?: "Sin elegir"
