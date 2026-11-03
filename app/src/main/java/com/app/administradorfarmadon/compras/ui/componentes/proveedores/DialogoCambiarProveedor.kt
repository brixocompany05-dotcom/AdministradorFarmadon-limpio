package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor
import com.app.administradorfarmadon.compras.logica.perteneceAProveedor
import com.app.administradorfarmadon.compras.logica.proveedorDeProducto
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ReglaDocumentoApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Diálogo modal para vincular un producto a un proveedor o cambiar su proveedor habitual
 * bajo el estándar de diseño **Apple iPadOS / macOS** (R23, R25).
 *
 * Presentado como un Form Sheet centrado (~530dp), limpio y sin elementos amontonados:
 * - Tarjeta Inset Grouped con la identidad visual del medicamento.
 * - Buscador Apple en vivo para filtrar proveedores elegibles (únicamente activos).
 * - Lista de selección con avatar squircle y selector de radio Apple nativo.
 * - Stepper ergonómico para sumar unidades directamente al pedido borrador.
 * - Garantía de auditoría visible: confirma que no altera facturas pasadas ni Kardex.
 *
 * @param producto Instancia del [PharmProduct] al que se le cambiará o asignará el proveedor.
 * @param proveedores Lista de proveedores del negocio; solo los activos se ofrecen como destino.
 * @param guardando Indicador de persistencia asíncrona en curso.
 * @param errorGuardado Mensaje de error retornado por la lógica de guardado si ocurre alguna falla.
 * @param onGuardar Callback invocado con el proveedor seleccionado y la cantidad a pedir.
 * @param onDesvincular Callback opcional invocado al desvincular el proveedor actual del producto.
 * @param onDismiss Callback invocado para cancelar o cerrar el diálogo modal.
 */
@Composable
fun DialogoCambiarProveedor(
    producto: PharmProduct,
    proveedores: List<Proveedor>,
    guardando: Boolean = false,
    errorGuardado: String? = null,
    onGuardar: (proveedor: Proveedor, cantidadAPedir: Int) -> Unit,
    onDesvincular: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val provActualEntidad = proveedorDeProducto(producto, proveedores)
    val tieneProveedorActual = provActualEntidad != null
    val proveedorActualNombre = provActualEntidad?.nombre
        ?: (if (producto.proveedor.isNotBlank() && !esPlaceholderProveedor(producto.proveedor)) producto.proveedor else "")

    var busquedaProveedor by rememberSaveable { mutableStateOf("") }
    var proveedorSeleccionado by remember(producto.id) { mutableStateOf<Proveedor?>(null) }
    var avisoSeleccionVencida by remember(producto.id) { mutableStateOf(false) }

    // Reconciliación en vivo: si otro usuario archiva al proveedor elegido mientras
    // la ventana está abierta, la selección se desmarca sola para no romper integridad (R26).
    LaunchedEffect(proveedores, producto.id) {
        val selId = proveedorSeleccionado?.id
        if (selId != null && proveedores.none { it.id == selId && it.activo }) {
            proveedorSeleccionado = null
            avisoSeleccionVencida = true
        }
    }

    // Solo proveedores activos como destino (R18)
    val proveedoresElegibles = remember(proveedores) { proveedores.filter { it.activo } }
    val proveedoresFiltrados = remember(proveedoresElegibles, busquedaProveedor) {
        val q = busquedaProveedor.trim().lowercase()
        if (q.isBlank()) proveedoresElegibles
        else proveedoresElegibles.filter { prov ->
            prov.nombre.lowercase().contains(q) ||
                prov.idFiscal.lowercase().contains(q) ||
                prov.contacto.lowercase().contains(q)
        }
    }

    val esMismoProveedor = proveedorSeleccionado != null && (
        if (provActualEntidad != null) proveedorSeleccionado!!.id == provActualEntidad.id
        else perteneceAProveedor(producto, proveedorSeleccionado!!, proveedores)
    )

    val defCant = remember(producto.id) { maxOf(1, producto.minStock - producto.stock) }
    var cantidadAPedir by remember(producto.id) { mutableIntStateOf(if (!tieneProveedorActual) defCant else 0) }

    Dialog(
        onDismissRequest = { if (!guardando) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !guardando,
            dismissOnClickOutside = !guardando
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 460.dp, max = 540.dp)
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight(0.88f),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                shadowElevation = 24.dp,
                border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    // ── 1. CABECERA APPLE PRO ──
                    CabeceraDialogoCambiarProveedorApple(
                        tieneProveedorActual = tieneProveedorActual,
                        guardando = guardando,
                        onDismiss = onDismiss
                    )

                    ReglaDocumentoApple(sangria = 0.dp)

                    // ── 2. TARJETA DE IDENTIDAD DEL MEDICAMENTO ──
                    TarjetaProductoApple(
                        producto = producto,
                        tieneProveedorActual = tieneProveedorActual,
                        proveedorActualNombre = proveedorActualNombre
                    )

                    // ── 3. BUSCADOR EN VIVO DE DROGUERÍAS ──
                    BuscadorApple(
                        texto = busquedaProveedor,
                        onTextoCambiado = { busquedaProveedor = it },
                        marcador = "Buscar droguería por nombre o RUC...",
                        modifier = Modifier.fillMaxWidth()
                    )

                    // ── 4. RÓTULO DE SELECCIÓN ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Selecciona el nuevo proveedor",
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextSecondary
                        )
                        if (avisoSeleccionVencida) {
                            Text(
                                text = "El elegido ya no está activo",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = EstiloApple.ambar
                            )
                        }
                    }

                    // ── 5. LISTA DE PROVEEDORES EN TARJETA INSET GROUPED ──
                    CardListaProveedoresApple(
                        proveedoresFiltrados = proveedoresFiltrados,
                        proveedorSeleccionadoId = proveedorSeleccionado?.id,
                        provActualId = provActualEntidad?.id,
                        producto = producto,
                        todosLosProveedores = proveedores,
                        busqueda = busquedaProveedor,
                        onSeleccionar = { prov ->
                            proveedorSeleccionado = prov
                            avisoSeleccionVencida = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    // ── 6. STEPPER: SUMAR AL PEDIDO DE HOY ──
                    SelectorCantidadAPedirApple(
                        cantidadAPedir = cantidadAPedir,
                        empaque = producto.empaque,
                        onRestar = { if (cantidadAPedir > 0) cantidadAPedir-- },
                        onSumar = { cantidadAPedir++ }
                    )

                    // ── 7. GARANTÍA DE AUDITORÍA Y AVISO DE ERROR ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(EstiloApple.verde.copy(alpha = 0.08f))
                            .border(BorderStroke(0.5.dp, EstiloApple.verde.copy(alpha = 0.25f)), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Garantía de Auditoría: No altera facturas anteriores, lotes ni Kardex.",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }

                    errorGuardado?.let { err ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(EstiloApple.rojo.copy(alpha = 0.08f))
                                .border(BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.3f)), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = err,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = EstiloApple.rojo
                            )
                        }
                    }

                    // ── 8. BARRA INFERIOR DE ACCIONES ──
                    BarraAccionesCambiarProveedorApple(
                        tieneProveedorActual = tieneProveedorActual,
                        onDesvincular = onDesvincular,
                        cantidadAPedir = cantidadAPedir,
                        guardando = guardando,
                        puedeGuardar = !guardando && proveedorSeleccionado != null && !esMismoProveedor,
                        onDismiss = onDismiss,
                        onConfirmar = {
                            proveedorSeleccionado?.let { onGuardar(it, cantidadAPedir) }
                        }
                    )
                }
            }
        }
    }
}

/**
 * Cabecera modal con monograma de intercambio, título en Title Case y botón de cierre discreto.
 */
@Composable
private fun CabeceraDialogoCambiarProveedorApple(
    tieneProveedorActual: Boolean,
    guardando: Boolean,
    onDismiss: () -> Unit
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
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.acento.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (tieneProveedorActual) "Cambiar Proveedor" else "Vincular a Proveedor",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Define qué droguería abastecerá este producto habitualmente",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onDismiss,
            enabled = !guardando,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Cerrar",
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Tarjeta Inset Grouped del producto: nombre, empaque, stock actual y estado del proveedor vigente.
 */
@Composable
private fun TarjetaProductoApple(
    producto: PharmProduct,
    tieneProveedorActual: Boolean,
    proveedorActualNombre: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EstiloApple.fondoAgrupado)
            .border(BorderStroke(0.5.dp, EstiloApple.bordeSubbloque), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(EstiloApple.acento.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Medication,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = producto.name,
                style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val detalles = listOfNotNull(
                producto.empaque.takeIf { it.isNotBlank() },
                "Stock: ${producto.stock}u"
            ).joinToString(" · ")
            Text(
                text = detalles,
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
        }

        InsigniaCapsula(
            texto = if (tieneProveedorActual) proveedorActualNombre else "Sin proveedor",
            color = if (tieneProveedorActual) EstiloApple.acento else EstiloApple.ambar
        )
    }
}

/**
 * Tarjeta contenedora de la lista de proveedores seleccionables con radio button nativo Apple.
 */
@Composable
private fun CardListaProveedoresApple(
    proveedoresFiltrados: List<Proveedor>,
    proveedorSeleccionadoId: String?,
    provActualId: String?,
    producto: PharmProduct,
    todosLosProveedores: List<Proveedor>,
    busqueda: String,
    onSeleccionar: (Proveedor) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        modifier = modifier
    ) {
        if (proveedoresFiltrados.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        busqueda.isNotBlank() -> "No se encontró ningún proveedor activo con '$busqueda'"
                        else -> "No hay proveedores activos para elegir; registra o reactiva uno."
                    },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp)
            ) {
                itemsIndexed(proveedoresFiltrados, key = { _, prov -> prov.id }) { indice, prov ->
                    if (indice > 0) {
                        ReglaDocumentoApple(sangria = 58.dp)
                    }
                    val estaSeleccionado = proveedorSeleccionadoId == prov.id
                    val esElActual = if (provActualId != null) {
                        prov.id == provActualId
                    } else {
                        perteneceAProveedor(producto, prov, todosLosProveedores)
                    }
                    FilaProveedorSeleccionableApple(
                        proveedor = prov,
                        estaSeleccionado = estaSeleccionado,
                        esElActual = esElActual,
                        onClick = { onSeleccionar(prov) }
                    )
                }
            }
        }
    }
}

/**
 * Fila individual con avatar monograma squircle, datos fiscales y selector de radio estilo Apple.
 */
@Composable
private fun FilaProveedorSeleccionableApple(
    proveedor: Proveedor,
    estaSeleccionado: Boolean,
    esElActual: Boolean,
    onClick: () -> Unit
) {
    val iniciales = remember(proveedor.nombre) {
        proveedor.nombre.trim().take(2).uppercase()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .background(
                if (estaSeleccionado) EstiloApple.acento.copy(alpha = 0.08f) else Color.Transparent
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Monograma redondeado
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (estaSeleccionado) EstiloApple.acento.copy(alpha = 0.15f) else EstiloApple.fondoPista
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = iniciales,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (estaSeleccionado) EstiloApple.acento else FDColors.TextSecondary
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = proveedor.nombre,
                    style = EstiloApple.cuerpo.copy(
                        fontWeight = if (estaSeleccionado) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 13.5.sp
                    ),
                    color = if (estaSeleccionado) EstiloApple.acento else FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (esElActual) {
                    InsigniaCapsula(texto = "Actual", color = EstiloApple.acento)
                }
            }

            val datosFiscales = listOfNotNull(
                if (proveedor.idFiscal.isNotBlank()) "RUC: ${proveedor.idFiscal}" else null,
                proveedor.contacto.takeIf { it.isNotBlank() }
            ).joinToString(" · ")

            if (datosFiscales.isNotBlank()) {
                Text(
                    text = datosFiscales,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Radio check estilo Apple
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (estaSeleccionado) EstiloApple.acento else Color.Transparent)
                .border(
                    BorderStroke(
                        if (estaSeleccionado) 0.dp else 1.5.dp,
                        if (estaSeleccionado) Color.Transparent else EstiloApple.grisIcono.copy(alpha = 0.4f)
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (estaSeleccionado) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

/**
 * Stepper para configurar cuántas unidades sumar inmediatamente al pedido borrador.
 */
@Composable
private fun SelectorCantidadAPedirApple(
    cantidadAPedir: Int,
    empaque: String,
    onRestar: () -> Unit,
    onSumar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EstiloApple.fondoAgrupado)
            .border(BorderStroke(0.5.dp, EstiloApple.bordeSubbloque), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Default.ShoppingBag,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(20.dp)
            )

            Column {
                Text(
                    text = "Sumar al pedido de compras",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = if (cantidadAPedir > 0) {
                        "Se sumará al borrador del proveedor"
                    } else {
                        "Solo vincular sin generar compra"
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = FDColors.TextSecondary
                )
            }
        }

        // Stepper nativo Apple
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(EstiloApple.fondoTarjeta)
                .border(BorderStroke(0.5.dp, EstiloApple.bordeSubbloque), RoundedCornerShape(8.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = onRestar,
                enabled = cantidadAPedir > 0,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Restar",
                    tint = if (cantidadAPedir > 0) EstiloApple.acento else EstiloApple.grisIcono.copy(alpha = 0.4f),
                    modifier = Modifier.size(14.dp)
                )
            }

            Text(
                text = "$cantidadAPedir ${empaque.ifBlank { "u" }}",
                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                color = FDColors.TextPrimary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            IconButton(
                onClick = onSumar,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Sumar",
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Barra inferior de acciones con espaciado de respeto: Cancelar, Desvincular y Confirmar.
 */
@Composable
private fun BarraAccionesCambiarProveedorApple(
    tieneProveedorActual: Boolean,
    onDesvincular: (() -> Unit)?,
    cantidadAPedir: Int,
    guardando: Boolean,
    puedeGuardar: Boolean,
    onDismiss: () -> Unit,
    onConfirmar: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BotonPastilla(
            texto = "Cancelar",
            onClick = onDismiss,
            habilitado = !guardando
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (tieneProveedorActual && onDesvincular != null) {
                BotonPastilla(
                    texto = "Desvincular",
                    icono = Icons.Default.LinkOff,
                    colorTexto = EstiloApple.rojo,
                    habilitado = !guardando,
                    onClick = onDesvincular
                )
            }

            val textoBoton = when {
                cantidadAPedir > 0 && tieneProveedorActual -> "Cambiar y pedir ($cantidadAPedir)"
                cantidadAPedir > 0 -> "Asignar y pedir ($cantidadAPedir)"
                tieneProveedorActual -> "Guardar cambio"
                else -> "Vincular proveedor"
            }

            BotonPastilla(
                texto = textoBoton,
                icono = Icons.Default.Check,
                principal = true,
                habilitado = puedeGuardar,
                cargando = guardando,
                onClick = onConfirmar
            )
        }
    }
}

/** Sobrecarga compatible para invocaciones que solo proveen `(Proveedor) -> Unit`. */
@Composable
fun DialogoCambiarProveedor(
    producto: PharmProduct,
    proveedores: List<Proveedor>,
    guardando: Boolean = false,
    errorGuardado: String? = null,
    onGuardar: (Proveedor) -> Unit,
    onDesvincular: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    DialogoCambiarProveedor(
        producto = producto,
        proveedores = proveedores,
        guardando = guardando,
        errorGuardado = errorGuardado,
        onGuardar = { prov, _ -> onGuardar(prov) },
        onDesvincular = onDesvincular,
        onDismiss = onDismiss
    )
}
