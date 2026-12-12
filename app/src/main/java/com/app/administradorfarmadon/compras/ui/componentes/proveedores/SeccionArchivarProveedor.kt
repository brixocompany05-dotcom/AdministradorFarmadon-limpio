package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.OutlinedCajaTextoAutoAjustable
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ReglaDocumentoApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale

/** Opción elegida sobre los productos al archivar. */
private const val OPCION_CONSERVAR = "CONSERVAR"
private const val OPCION_REASIGNAR = "REASIGNAR"
private const val OPCION_DESVINCULAR = "DESVINCULAR"

/**
 * Modal Sheet de confirmación para archivar un proveedor bajo el estándar **Apple iPadOS / macOS**.
 *
 * Se presenta centrado en pantalla sobre velo traslúcido (~520dp de ancho), manteniendo
 * la ficha intacta en el fondo (sin desplazarla ni deformarla con cajas amarillas).
 *
 * Cumple con los pilares Apple:
 * - Superficie Inset Grouped blanca y limpia.
 * - Tarjeta agrupada para las opciones de productos con radios elegantes y checkmark visual.
 * - Avisos informativos discretos (no alarmistas ni colores sobre colores).
 * - Fila de acciones con espacio de respeto entre botones.
 */
@Composable
fun DialogoArchivarProveedorApple(
    proveedor: Proveedor,
    otrosProveedoresActivos: List<Proveedor>,
    productosVinculados: List<PharmProduct>,
    pedidosAbiertos: List<PedidoCompra>,
    facturasPendientesCount: Int,
    deudaPendiente: Double,
    /** Saldo a favor vivo: lo que el proveedor nos debe (no es deuda). */
    saldoAFavor: Double = 0.0,
    simboloMoneda: String,
    estaEliminando: Boolean,
    onDarDeBaja: (Proveedor, Proveedor?, Boolean, (Boolean, String) -> Unit) -> Unit,
    onCerrar: () -> Unit
) {
    Dialog(
        onDismissRequest = { if (!estaEliminando) onCerrar() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !estaEliminando,
            dismissOnClickOutside = !estaEliminando
        )
    ) {
        AplicarBloqueoTecladoVentana()
        ContenedorVentanaConTecladoViora(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 530.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                shadowElevation = 24.dp,
                border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque)
            ) {
                ContenidoArchivarProveedorApple(
                    proveedor = proveedor,
                    otrosProveedoresActivos = otrosProveedoresActivos,
                    productosVinculados = productosVinculados,
                    pedidosAbiertos = pedidosAbiertos,
                    facturasPendientesCount = facturasPendientesCount,
                    deudaPendiente = deudaPendiente,
                    saldoAFavor = saldoAFavor,
                    simboloMoneda = simboloMoneda,
                    estaEliminando = estaEliminando,
                    onDarDeBaja = onDarDeBaja,
                    onCerrar = onCerrar
                )
            }
        }
    }
}

/**
 * Contenido principal del flujo de archivado Apple Pro.
 */
@Composable
internal fun ContenidoArchivarProveedorApple(
    proveedor: Proveedor,
    otrosProveedoresActivos: List<Proveedor>,
    productosVinculados: List<PharmProduct>,
    pedidosAbiertos: List<PedidoCompra>,
    facturasPendientesCount: Int,
    deudaPendiente: Double,
    saldoAFavor: Double = 0.0,
    simboloMoneda: String,
    estaEliminando: Boolean,
    onDarDeBaja: (Proveedor, Proveedor?, Boolean, (Boolean, String) -> Unit) -> Unit,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var opcionProductos by remember(proveedor.id) { mutableStateOf("") }
    var proveedorDestinoId by remember(proveedor.id) { mutableStateOf<String?>(null) }
    var busquedaDestino by remember(proveedor.id) { mutableStateOf("") }
    var menuDestinoAbierto by remember(proveedor.id) { mutableStateOf(false) }
    var errorBaja by remember(proveedor.id) { mutableStateOf<String?>(null) }
    var exitoBaja by remember(proveedor.id) { mutableStateOf<String?>(null) }
    var enviandoLocal by remember(proveedor.id) { mutableStateOf(false) }

    val enCurso = enviandoLocal || estaEliminando
    val provDestino = otrosProveedoresActivos.find { it.id == proveedorDestinoId }
    val hayProductos = productosVinculados.isNotEmpty()
    val faltaDecidir = hayProductos && opcionProductos.isBlank()
    val faltaDestino = opcionProductos == OPCION_REASIGNAR && provDestino == null
    val puedeConfirmar = !enCurso && !faltaDecidir && !faltaDestino

    Column(modifier = modifier.fillMaxWidth()) {
        when {
            enCurso -> {
                VistaProgresoApple(
                    opcionProductos = opcionProductos,
                    provDestino = provDestino,
                    productosCount = productosVinculados.size
                )
            }

            exitoBaja != null -> {
                VistaExitoApple(
                    mensaje = exitoBaja.orEmpty(),
                    onEntendido = onCerrar
                )
            }

            else -> {
                // Cabecera Apple Pro
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 16.dp)
                ) {
                    Text(
                        text = "Archivar a ${proveedor.nombre}",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Este proveedor dejará de figurar en la reposición activa. Sus compras, facturas y saldos permanecerán en el archivo histórico.",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = FDColors.TextSecondary
                    )
                }

                ReglaDocumentoApple(sangria = 0.dp)

                // Cuerpo con scroll
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Aviso discreto de saldo a favor, pedidos en camino o facturas pendientes
                    AvisosBajaDiscretosApple(
                        proveedor = proveedor,
                        pedidosAbiertos = pedidosAbiertos,
                        facturasPendientesCount = facturasPendientesCount,
                        deudaPendiente = deudaPendiente,
                        saldoAFavor = saldoAFavor,
                        simboloMoneda = simboloMoneda
                    )

                    // Opciones de gestión de productos vinculados
                    if (hayProductos) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Destino de los ${productosVinculados.size} producto${if (productosVinculados.size != 1) "s" else ""} vinculado${if (productosVinculados.size != 1) "s" else ""}",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextSecondary
                            )

                            // Tarjeta Inset Grouped de opciones
                            CardOpcionesProductosApple(
                                cantidadProductos = productosVinculados.size,
                                opcionSeleccionada = opcionProductos,
                                onSeleccionarOpcion = { opcionProductos = it },
                                otrosProveedoresActivos = otrosProveedoresActivos,
                                proveedorDestinoId = proveedorDestinoId,
                                onSeleccionarDestino = { proveedorDestinoId = it },
                                busquedaDestino = busquedaDestino,
                                onCambiarBusquedaDestino = { busquedaDestino = it },
                                menuDestinoAbierto = menuDestinoAbierto,
                                onCambiarMenuDestino = { menuDestinoAbierto = it }
                            )
                        }
                    } else {
                        // Proveedor sin productos
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EstiloApple.fondoPista)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircleOutline,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Este proveedor no tiene productos vinculados. Puedes archivarlo directamente.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                color = FDColors.TextPrimary
                            )
                        }
                    }

                    // Mensaje de error si falla
                    errorBaja?.let { msg ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EstiloApple.rojo.copy(alpha = 0.10f))
                                .border(BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.25f)), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, null, tint = EstiloApple.rojo, modifier = Modifier.size(16.dp))
                            Text(msg, style = EstiloApple.auxiliar.copy(fontSize = 12.sp), color = EstiloApple.rojo)
                        }
                    }
                }

                ReglaDocumentoApple(sangria = 0.dp)

                // Barra de botones Apple
                BarraBotonesArchivarApple(
                    opcionProductos = opcionProductos,
                    pista = when {
                        faltaDecidir -> "Elige una opción para continuar"
                        faltaDestino -> "Selecciona el proveedor que recibirá los productos"
                        else -> null
                    },
                    puedeConfirmar = puedeConfirmar,
                    onCancelar = onCerrar,
                    onConfirmar = {
                        enviandoLocal = true
                        errorBaja = null
                        val destino = if (opcionProductos == OPCION_REASIGNAR) provDestino else null
                        val desvincular = opcionProductos == OPCION_DESVINCULAR
                        onDarDeBaja(proveedor, destino, desvincular) { ok, msg ->
                            enviandoLocal = false
                            if (ok) {
                                exitoBaja = msg
                            } else {
                                errorBaja = msg
                            }
                        }
                    }
                )
            }
        }
    }
}

/**
 * Tarjeta Inset Grouped contenedora de las tres opciones de productos.
 */
@Composable
private fun CardOpcionesProductosApple(
    cantidadProductos: Int,
    opcionSeleccionada: String,
    onSeleccionarOpcion: (String) -> Unit,
    otrosProveedoresActivos: List<Proveedor>,
    proveedorDestinoId: String?,
    onSeleccionarDestino: (String) -> Unit,
    busquedaDestino: String,
    onCambiarBusquedaDestino: (String) -> Unit,
    menuDestinoAbierto: Boolean,
    onCambiarMenuDestino: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EstiloApple.fondoPista)
            .border(BorderStroke(0.5.dp, EstiloApple.bordeSubbloque), RoundedCornerShape(16.dp))
    ) {
        // Opción 1: Conservar el vínculo (los productos vuelven al reactivar)
        FilaOpcionArchivarApple(
            seleccionada = opcionSeleccionada == OPCION_CONSERVAR,
            titulo = "Conservar vinculación",
            detalle = "Los productos guardan el vínculo con este proveedor. Mientras esté archivado se muestran en «Sin proveedor» para no perderlos, y al reactivarlo vuelven a su ficha.",
            onClick = { onSeleccionarOpcion(OPCION_CONSERVAR) }
        )

        ReglaDocumentoApple(sangria = 48.dp)

        // Opción 2: Transferir a otro proveedor
        if (otrosProveedoresActivos.isNotEmpty()) {
            FilaOpcionArchivarApple(
                seleccionada = opcionSeleccionada == OPCION_REASIGNAR,
                titulo = "Transferir a otro proveedor",
                detalle = "Reasigna los $cantidadProductos productos a otro proveedor activo para continuar emitiendo pedidos.",
                onClick = { onSeleccionarOpcion(OPCION_REASIGNAR) }
            )

            if (opcionSeleccionada == OPCION_REASIGNAR) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EstiloApple.fondoTarjeta)
                        .padding(start = 48.dp, end = 16.dp, top = 4.dp, bottom = 14.dp)
                ) {
                    SelectorDestinoApple(
                        otrosProveedoresActivos = otrosProveedoresActivos,
                        proveedorDestinoId = proveedorDestinoId,
                        onSeleccionarDestino = onSeleccionarDestino,
                        busquedaDestino = busquedaDestino,
                        onCambiarBusquedaDestino = onCambiarBusquedaDestino,
                        menuAbierto = menuDestinoAbierto,
                        onCambiarMenuAbierto = onCambiarMenuDestino
                    )
                }
            }

            ReglaDocumentoApple(sangria = 48.dp)
        }

        // Opción 3: Desvincular productos
        FilaOpcionArchivarApple(
            seleccionada = opcionSeleccionada == OPCION_DESVINCULAR,
            titulo = "Desvincular productos",
            detalle = "Se borra el vínculo de los $cantidadProductos productos: quedan en «Sin proveedor» y al reactivar este proveedor NO vuelven. El historial del producto registra la desvinculación; stock y precio de venta no se alteran.",
            onClick = { onSeleccionarOpcion(OPCION_DESVINCULAR) }
        )
    }
}

/**
 * Fila interactiva para cada opción de producto con indicador radio Apple.
 */
@Composable
private fun FilaOpcionArchivarApple(
    seleccionada: Boolean,
    titulo: String,
    detalle: String,
    insignia: String? = null,
    colorInsignia: Color = EstiloApple.acento,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (seleccionada) EstiloApple.fondoTarjeta else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Indicador circular de selección estilo Apple
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (seleccionada) EstiloApple.acento else Color.Transparent)
                .border(
                    BorderStroke(
                        if (seleccionada) 0.dp else 1.5.dp,
                        if (seleccionada) Color.Transparent else EstiloApple.separador
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (seleccionada) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                if (insignia != null) {
                    InsigniaCapsula(
                        texto = insignia,
                        color = colorInsignia
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}

/**
 * Selector desplegable limpio para el proveedor destino.
 */
@Composable
private fun SelectorDestinoApple(
    otrosProveedoresActivos: List<Proveedor>,
    proveedorDestinoId: String?,
    onSeleccionarDestino: (String) -> Unit,
    busquedaDestino: String,
    onCambiarBusquedaDestino: (String) -> Unit,
    menuAbierto: Boolean,
    onCambiarMenuAbierto: (Boolean) -> Unit
) {
    val provDestino = otrosProveedoresActivos.find { it.id == proveedorDestinoId }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(EstiloApple.fondoPista)
                .border(BorderStroke(1.dp, if (provDestino != null) EstiloApple.acento.copy(alpha = 0.5f) else EstiloApple.separador), RoundedCornerShape(10.dp))
                .clickable { onCambiarMenuAbierto(true) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = provDestino?.nombre ?: "Seleccionar proveedor destino…",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = if (provDestino != null) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (provDestino != null) FDColors.TextPrimary else FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        if (menuAbierto) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.6.dp, EstiloApple.separador),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    val estadoBusqueda = rememberTextoSincronizado(busquedaDestino, onCambiarBusquedaDestino)
                    OutlinedCajaTextoAutoAjustable(
                        value = estadoBusqueda.value,
                        onValueChange = { estadoBusqueda.onValueChange(it) },
                        placeholder = "Buscar droguería o RUC…",
                        iconoInicio = {
                            Icon(Icons.Default.Search, null, tint = FDColors.TextTertiary, modifier = Modifier.size(16.dp))
                        },
                        textStyle = EstiloApple.cuerpo.copy(color = FDColors.TextPrimary),
                        placeholderStyle = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        placeholderColor = FDColors.TextTertiary,
                        cursorColor = EstiloApple.acento,
                        containerColor = EstiloApple.fondoTarjeta,
                        focusedBorderColor = EstiloApple.acento,
                        unfocusedBorderColor = EstiloApple.separador,
                        shape = RoundedCornerShape(8.dp),
                        minHeight = 44.dp,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        campoModifier = Modifier.vioraKeyboard(
                            idCampo = "archivar_buscar_destino",
                            etiqueta = "Buscar proveedor",
                            valorActual = estadoBusqueda.value.text,
                            modo = ModoTecladoViora.ALFANUMERICO,
                            placeholder = "Droguería o RUC…",
                            alCambiarValor = { estadoBusqueda.onTextoDirecto(it) }
                        )
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    val filtrados = remember(otrosProveedoresActivos, busquedaDestino) {
                        val q = busquedaDestino.trim().lowercase()
                        if (q.isBlank()) otrosProveedoresActivos
                        else otrosProveedoresActivos.filter {
                            it.nombre.lowercase().contains(q) || it.idFiscal.lowercase().contains(q)
                        }
                    }

                    if (filtrados.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sin resultados para la búsqueda",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            filtrados.forEach { prov ->
                                val seleccionado = prov.id == proveedorDestinoId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (seleccionado) EstiloApple.acento.copy(alpha = 0.10f) else Color.Transparent)
                                        .clickable {
                                            onSeleccionarDestino(prov.id)
                                            onCambiarMenuAbierto(false)
                                            onCambiarBusquedaDestino("")
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prov.nombre,
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 13.sp,
                                                fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (seleccionado) EstiloApple.acento else FDColors.TextPrimary
                                        )
                                        if (prov.idFiscal.isNotBlank()) {
                                            Text(
                                                text = "RUC ${prov.idFiscal}",
                                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                    }
                                    if (seleccionado) {
                                        Icon(Icons.Default.Check, null, tint = EstiloApple.acento, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Llamadas de atención discretas sin saturación de colores ni alarmismos.
 */
@Composable
private fun AvisosBajaDiscretosApple(
    proveedor: Proveedor,
    pedidosAbiertos: List<PedidoCompra>,
    facturasPendientesCount: Int,
    deudaPendiente: Double,
    saldoAFavor: Double = 0.0,
    simboloMoneda: String
) {
    val pedidosEnCursoCount = remember(proveedor.id, proveedor.nombre, pedidosAbiertos) {
        val estadosEnCurso = listOf("BORRADOR", "ENVIADO", "ENTREGA_PARCIAL")
        pedidosAbiertos.count { p ->
            p.estado in estadosEnCurso && (
                (p.proveedorId.isNotBlank() && p.proveedorId == proveedor.id) ||
                    (proveedor.nombre.isNotBlank() && p.proveedorNombre.equals(proveedor.nombre, ignoreCase = true))
                )
        }
    }

    // Lo PRIMERO: si el proveedor te debe plata, archivar esconde la ficha y el
    // crédito se vuelve difícil de encontrar. Se avisa con el monto y la salida (R3).
    if (saldoAFavor > 0.01) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(EstiloApple.verde.copy(alpha = 0.08f))
                .border(BorderStroke(0.5.dp, EstiloApple.verde.copy(alpha = 0.30f)), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = EstiloApple.verde,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = "Te debe $simboloMoneda ${String.format(Locale.US, "%.2f", saldoAFavor)} a favor. " +
                    "Aplícalo a una factura o pide el reembolso antes de archivar; si no, quedará guardado en la ficha archivada.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                color = FDColors.TextPrimary
            )
        }
    }

    if (pedidosEnCursoCount > 0) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(EstiloApple.ambar.copy(alpha = 0.08f))
                .border(BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.30f)), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = if (pedidosEnCursoCount == 1) {
                    "Tiene 1 pedido en camino. Se recomienda recibirlo o cancelarlo antes de archivar."
                } else {
                    "Tiene $pedidosEnCursoCount pedidos en camino. Se recomienda recibirlos o cancelarlos antes de archivar."
                },
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                color = FDColors.TextPrimary
            )
        }
    }

    if (facturasPendientesCount > 0) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(EstiloApple.fondoPista)
                .border(BorderStroke(0.5.dp, EstiloApple.bordeSubbloque), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = "Tiene $facturasPendientesCount factura${if (facturasPendientesCount != 1) "s" else ""} pendiente${if (facturasPendientesCount != 1) "s" else ""} por $simboloMoneda ${String.format(Locale.US, "%.2f", deudaPendiente)}. La deuda permanecerá en Cuentas por pagar.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                color = FDColors.TextPrimary
            )
        }
    }
}

/**
 * Barra inferior de acciones con espacio de respeto.
 */
@Composable
private fun BarraBotonesArchivarApple(
    opcionProductos: String,
    pista: String?,
    puedeConfirmar: Boolean,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoCabeceraPanel)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        pista?.let { aviso ->
            Text(
                text = aviso,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = EstiloApple.ambar,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BotonPastilla(
                texto = "Cancelar",
                onClick = onCancelar
            )
            Spacer(modifier = Modifier.width(10.dp))
            BotonPastilla(
                texto = when (opcionProductos) {
                    OPCION_REASIGNAR -> "Transferir y archivar"
                    OPCION_DESVINCULAR -> "Desvincular y archivar"
                    else -> "Archivar proveedor"
                },
                icono = Icons.Default.Archive,
                principal = true,
                habilitado = puedeConfirmar,
                onClick = onConfirmar
            )
        }
    }
}

/**
 * Pantalla de progreso limpia mientras el servidor asienta el archivado.
 */
@Composable
private fun VistaProgresoApple(
    opcionProductos: String,
    provDestino: Proveedor?,
    productosCount: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Actualizando en el servidor…",
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = EstiloApple.acento
        )

        val texto = when {
            opcionProductos == OPCION_REASIGNAR && provDestino != null ->
                "Transfiriendo $productosCount productos a ${provDestino.nombre} y archivando proveedor…"
            opcionProductos == OPCION_DESVINCULAR && productosCount > 0 ->
                "Desvinculando $productosCount productos y archivando proveedor…"
            else ->
                "Archivando proveedor…"
        }

        Text(
            text = texto,
            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Por favor espera un instante mientras se actualiza en el servidor.",
            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Pantalla de éxito tras confirmar el archivado.
 */
@Composable
private fun VistaExitoApple(
    mensaje: String,
    onEntendido: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(EstiloApple.verde.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = EstiloApple.verde,
                modifier = Modifier.size(24.dp)
            )
        }

        Text(
            text = "Proveedor archivado",
            style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )

        Text(
            text = mensaje,
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        BotonPastilla(
            texto = "Entendido",
            principal = true,
            onClick = onEntendido
        )
    }
}

/**
 * Compatibilidad con la firma anterior de [SeccionArchivarProveedor].
 * Invoca el Sheet modal Apple sin deformar la pantalla.
 */
@Composable
internal fun SeccionArchivarProveedor(
    proveedor: Proveedor,
    otrosProveedoresActivos: List<Proveedor>,
    productosVinculados: List<PharmProduct>,
    pedidosAbiertos: List<PedidoCompra>,
    facturasPendientesCount: Int,
    deudaPendiente: Double,
    simboloMoneda: String,
    estaEliminando: Boolean,
    onDarDeBaja: (Proveedor, Proveedor?, Boolean, (Boolean, String) -> Unit) -> Unit,
    onCerrar: () -> Unit,
    altoMax: Dp = 470.dp,
    modifier: Modifier = Modifier
) {
    DialogoArchivarProveedorApple(
        proveedor = proveedor,
        otrosProveedoresActivos = otrosProveedoresActivos,
        productosVinculados = productosVinculados,
        pedidosAbiertos = pedidosAbiertos,
        facturasPendientesCount = facturasPendientesCount,
        deudaPendiente = deudaPendiente,
        simboloMoneda = simboloMoneda,
        estaEliminando = estaEliminando,
        onDarDeBaja = onDarDeBaja,
        onCerrar = onCerrar
    )
}
