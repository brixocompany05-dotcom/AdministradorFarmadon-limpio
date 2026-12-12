package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor
import com.app.administradorfarmadon.compras.logica.perteneceAProveedor
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ALTURA_DOCK_VIORA_DP
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ReglaDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Diálogo modal para vincular productos del catálogo a un proveedor específico.
 *
 * Diseñado bajo el estándar **Apple Form Sheet (iPadOS / macOS)**:
 * - Cabecera Apple con título en Title Case, descripción clara y botón circular de cierre.
 * - Buscador integrado y selector segmentado con pastilla suave (`Todos los productos` · `Solo sin proveedor`).
 * - Checklist táctil multi-selección con checkboxes Apple de 22.dp y badges informativos.
 * - Barra inferior con resumen dinámico de selección y botón principal con vinculación secuencial protegida.
 *
 * @param proveedor Proveedor destino que recibirá los productos vinculados.
 * @param todosLosProductos Catálogo total de productos de la farmacia.
 * @param onVincularProducto Callback para ejecutar la vinculación de cada producto.
 * @param onDismiss Callback para cerrar el diálogo modal.
 */
@Composable
fun DialogoAsignarProductosAProveedor(
    proveedor: Proveedor,
    todosLosProductos: List<PharmProduct>,
    onVincularProducto: (PharmProduct, Proveedor, (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var busquedaProducto by rememberSaveable { mutableStateOf("") }
    var filtroRapido by rememberSaveable { mutableStateOf("TODOS") } // "TODOS" | "SIN_PROVEEDOR"
    var vinculando by remember { mutableStateOf(false) }
    var errorVinculo by remember { mutableStateOf<String?>(null) }
    var seleccionadosIds by rememberSaveable { mutableStateOf(setOf<String>()) }

    val totalSinProveedor = remember(todosLosProductos) {
        todosLosProductos.count { prod ->
            prod.proveedorId.isBlank() && (prod.proveedor.isBlank() || esPlaceholderProveedor(prod.proveedor))
        }
    }

    val totalAsignables = remember(todosLosProductos, proveedor.id, proveedor.nombre, proveedor.idFiscal) {
        todosLosProductos.count { !perteneceAProveedor(it, proveedor) }
    }

    val productosFiltrados = remember(
        todosLosProductos,
        busquedaProducto,
        filtroRapido,
        proveedor.id,
        proveedor.nombre,
        proveedor.idFiscal
    ) {
        val q = busquedaProducto.trim().lowercase()
        todosLosProductos.filter { prod ->
            // Lo que YA es de este proveedor no aparece en la asignación
            if (perteneceAProveedor(prod, proveedor)) return@filter false

            val esSinProv = prod.proveedorId.isBlank() && (prod.proveedor.isBlank() || esPlaceholderProveedor(prod.proveedor))
            val coincideFiltro = when (filtroRapido) {
                "SIN_PROVEEDOR" -> esSinProv
                else -> true
            }
            if (!coincideFiltro) return@filter false

            if (q.isBlank()) return@filter true
            prod.name.lowercase().contains(q) ||
                prod.code.lowercase().contains(q) ||
                prod.category.lowercase().contains(q)
        }
    }

    val segmentosFiltro = remember(totalAsignables, totalSinProveedor) {
        listOf(
            SegmentoApple(
                clave = "TODOS",
                etiqueta = "Todos los productos ($totalAsignables)"
            ),
            SegmentoApple(
                clave = "SIN_PROVEEDOR",
                etiqueta = "Solo sin proveedor ($totalSinProveedor)"
            )
        )
    }

    val tecladoAsignar = LocalVioraKeyboardController.current
    val tecladoVioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val focusManagerAsignar = LocalFocusManager.current
    val tecladoVisible = tecladoAsignar?.visible == true && tecladoVioraHabilitado

    Dialog(
        onDismissRequest = { if (!vinculando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ContenedorVentanaConTecladoViora {
        Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = 14.dp,
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (tecladoVisible) (tecladoAsignar?.reservaAlturaDp ?: ALTURA_DOCK_VIORA_DP) + 10.dp else 14.dp
                ),
            contentAlignment = if (tecladoVisible) Alignment.TopCenter else Alignment.Center
        ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 520.dp, max = 580.dp)
                .fillMaxWidth(0.92f)
                .fillMaxHeight(if (tecladoVisible) 0.96f else 0.85f)
                .heightIn(min = 420.dp, max = 680.dp),
            shape = RoundedCornerShape(22.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {

                // ── 1. CABECERA FORM SHEET APPLE ──
                CabeceraDialogoAsignarApple(
                    proveedor = proveedor,
                    deshabilitado = vinculando,
                    onDismiss = onDismiss
                )

                ReglaDocumentoApple(sangria = 0.dp)

                // ── 2. BUSCADOR Y SELECTOR SEGMENTADO ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BuscadorLimpioProveedoresApple(
                        valor = busquedaProducto,
                        placeholder = "Buscar por nombre, código o categoría…",
                        idCampo = "asignar_buscar_producto",
                        etiquetaCampo = "Buscar medicamento",
                        onValorChange = { busquedaProducto = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                    )

                    SegmentoAppleControl(
                        segmentos = segmentosFiltro,
                        seleccionado = filtroRapido,
                        onSeleccion = { filtroRapido = it },
                        altoMinSegmento = 30.dp,
                        colorPista = EstiloApple.fondoPista
                    )
                }

                // ── 3. LISTA INSET MULTI-SELECCIÓN ──
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque)
                ) {
                    if (productosFiltrados.isEmpty()) {
                        EstadoVacioAsignarProductosApple(busqueda = busquedaProducto)
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(productosFiltrados, key = { _, prod -> prod.id }) { index, prod ->
                                if (index > 0) {
                                    ReglaDocumentoApple(sangria = 52.dp)
                                }
                                val isSeleccionado = seleccionadosIds.contains(prod.id)
                                FilaProductoSeleccionableApple(
                                    prod = prod,
                                    isSeleccionado = isSeleccionado,
                                    deshabilitado = vinculando,
                                    onToggle = {
                                        if (!vinculando) {
                                            seleccionadosIds = if (isSeleccionado) {
                                                seleccionadosIds - prod.id
                                            } else {
                                                seleccionadosIds + prod.id
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Banner de error sutil en caso de falla de red/mutación
                errorVinculo?.let { err ->
                    Surface(
                        color = EstiloApple.rojo.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = EstiloApple.rojo,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = err,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = EstiloApple.rojo,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                ReglaDocumentoApple(sangria = 0.dp)

                // ── 4. BARRA INFERIOR DE ACCIÓN ──
                BarraInferiorAsignarApple(
                    proveedor = proveedor,
                    totalSeleccionados = seleccionadosIds.size,
                    vinculando = vinculando,
                    onDismiss = onDismiss,
                    onConfirmar = {
                        if (!vinculando && seleccionadosIds.isNotEmpty()) {
                            coroutineScope.launch {
                                vinculando = true
                                errorVinculo = null
                                val productosAVincular = todosLosProductos.filter { it.id in seleccionadosIds }
                                var algunFallo: String? = null
                                val vinculadosExitosos = mutableSetOf<String>()

                                for (prod in productosAVincular) {
                                    val res = suspendCancellableCoroutine<Result<Unit>> { cont ->
                                        onVincularProducto(prod, proveedor) { resultado ->
                                            if (cont.isActive) cont.resumeWith(Result.success(resultado))
                                        }
                                    }
                                    if (res.isSuccess) {
                                        vinculadosExitosos.add(prod.id)
                                    } else {
                                        algunFallo = res.exceptionOrNull()?.message
                                            ?: "No se pudo vincular ${prod.name}."
                                        break
                                    }
                                }

                                seleccionadosIds = seleccionadosIds - vinculadosExitosos
                                vinculando = false

                                if (algunFallo == null) {
                                    onDismiss()
                                } else {
                                    errorVinculo = algunFallo
                                }
                            }
                        }
                    }
                )
            }
        }
        }
        }
        }
    }
}

/**
 * Cabecera Form Sheet con título en Title Case, descripción y botón circular de cierre.
 */
@Composable
private fun CabeceraDialogoAsignarApple(
    proveedor: Proveedor,
    deshabilitado: Boolean,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "Vincular productos a ${proveedor.nombre}",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Selecciona los productos que compras a este proveedor para agregarlos a su catálogo.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .clickable(enabled = !deshabilitado, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Cerrar diálogo",
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Fila táctil de producto con checkbox Apple, detalle secundario y advertencia de reasignación.
 */
@Composable
private fun FilaProductoSeleccionableApple(
    prod: PharmProduct,
    isSeleccionado: Boolean,
    deshabilitado: Boolean,
    onToggle: () -> Unit
) {
    val provActual = prod.proveedor.trim()
    val esSinProv = prod.proveedorId.isBlank() && (provActual.isBlank() || esPlaceholderProveedor(provActual))
    val detalle = listOfNotNull(
        prod.empaque.takeIf { it.isNotBlank() },
        "Stock: ${prod.stock} u"
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !deshabilitado, onClick = onToggle)
            .background(if (isSeleccionado) EstiloApple.acento.copy(alpha = 0.05f) else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Checkbox Apple (22.dp con esquinas de 7.dp)
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (isSeleccionado) EstiloApple.acento else Color.Transparent)
                .border(
                    BorderStroke(
                        width = if (isSeleccionado) 0.dp else 1.5.dp,
                        color = if (isSeleccionado) Color.Transparent else EstiloApple.grafito.copy(alpha = 0.35f)
                    ),
                    RoundedCornerShape(7.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isSeleccionado) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Nombre y presentación del producto
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = prod.name,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (detalle.isNotBlank()) {
                Text(
                    text = detalle,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Advertencia informativa serena si pertenece a otra droguería
        if (!esSinProv) {
            InsigniaCapsula(
                texto = "Actualmente: $provActual",
                color = EstiloApple.ambar
            )
        }
    }
}

/**
 * Estado vacío cuando no hay coincidencias con la búsqueda o filtro aplicado.
 */
@Composable
private fun EstadoVacioAsignarProductosApple(busqueda: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (busqueda.isNotBlank()) Icons.Default.SearchOff else Icons.Default.Inventory2,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = if (busqueda.isNotBlank()) "Sin coincidencias" else "Catálogo completo",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = if (busqueda.isNotBlank()) {
                    "No encontramos productos para \"$busqueda\""
                } else {
                    "Todos los productos ya están vinculados a este proveedor."
                },
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Barra inferior con resumen dinámico de selección y botones de confirmación y cancelación.
 */
@Composable
private fun BarraInferiorAsignarApple(
    proveedor: Proveedor,
    totalSeleccionados: Int,
    vinculando: Boolean,
    onDismiss: () -> Unit,
    onConfirmar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (totalSeleccionados == 0) {
                "Selecciona productos para vincular"
            } else {
                "$totalSeleccionados producto${if (totalSeleccionados != 1) "s" else ""} seleccionado${if (totalSeleccionados != 1) "s" else ""}"
            },
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = if (totalSeleccionados == 0) FDColors.TextTertiary else FDColors.TextPrimary
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BotonPastilla(
                texto = "Cancelar",
                habilitado = !vinculando,
                onClick = onDismiss
            )

            val nombreCorto = if (proveedor.nombre.length > 18) {
                "${proveedor.nombre.take(16)}…"
            } else {
                proveedor.nombre
            }

            BotonPastilla(
                texto = if (vinculando) {
                    "Vinculando…"
                } else if (totalSeleccionados > 0) {
                    "Vincular a $nombreCorto"
                } else {
                    "Vincular productos"
                },
                icono = if (vinculando) null else Icons.Default.Link,
                principal = true,
                cargando = vinculando,
                habilitado = totalSeleccionados > 0 && !vinculando,
                onClick = onConfirmar
            )
        }
    }
}
