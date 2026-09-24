package com.app.administradorfarmadon.compras.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDCampoTexto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CrearProductoRepository
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoInventario
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.CrearCampoCategoria
import com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Diálogo modal para buscar y agregar un producto adicional del catálogo
 * de la farmacia que llegó físicamente en la factura del proveedor (CASO 4).
 * Si el producto es totalmente nuevo, permite darlo de alta en el mismo acto sin perder el trabajo en curso.
 */
@Composable
fun DialogoAgregarProductoAdicionalFactura(
    catalogoProductos: List<PharmProduct>,
    proveedorId: String = "",
    proveedorNombre: String = "",
    onProductoSeleccionado: (PharmProduct) -> Unit,
    onDismiss: () -> Unit
) {
    var busqueda by remember { mutableStateOf("") }
    var mostrarCrearRapido by remember { mutableStateOf(false) }

    // 3.7: No permitir productos de otro proveedor en la recepción.
    val productosPermitidos = remember(catalogoProductos, proveedorId, proveedorNombre) {
        catalogoProductos.filter { p ->
            if (proveedorId.isNotBlank() && p.proveedorId.isNotBlank() && p.proveedorId != proveedorId) {
                return@filter false
            }
            val coincideId = proveedorId.isNotBlank() && p.proveedorId.isNotBlank() && p.proveedorId == proveedorId
            val idsCompatibles = p.proveedorId.isBlank() || proveedorId.isBlank() || p.proveedorId == proveedorId
            val coincideNombre = idsCompatibles && proveedorNombre.isNotBlank() && p.proveedor.isNotBlank() && p.proveedor.equals(proveedorNombre, ignoreCase = true)
            val sinProveedor = p.proveedorId.isBlank() && (p.proveedor.isBlank() || p.proveedor.equals("Sin Proveedor", ignoreCase = true))
            coincideId || coincideNombre || sinProveedor
        }
    }

    val filtrados = remember(productosPermitidos, busqueda) {
        if (busqueda.isBlank()) productosPermitidos.take(20)
        else {
            val q = busqueda.trim().lowercase()
            productosPermitidos.filter { p ->
                p.name.lowercase().contains(q) ||
                p.code.lowercase().contains(q) ||
                p.category.lowercase().contains(q)
            }.take(30)
        }
    }

    if (mostrarCrearRapido) {
        DialogoCrearProductoRapido(
            proveedorId = proveedorId,
            proveedorNombre = proveedorNombre,
            onProductoCreado = { nuevoProd ->
                mostrarCrearRapido = false
                onProductoSeleccionado(nuevoProd)
            },
            onDismiss = { mostrarCrearRapido = false }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .heightIn(max = 620.dp),
            shape = RoundedCornerShape(16.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Agregar Producto Adicional de la Factura",
                        style = FDType.Heading3.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = FDColors.TextSecondary)
                    }
                }

                Text(
                    text = "Busca un producto registrado o da de alta un producto nuevo si es la primera vez que llega a la farmacia.",
                    style = FDType.BodySmall.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )

                // ── BOTÓN DE ACCIÓN RÁPIDA: DAR DE ALTA PRODUCTO NUEVO ──
                Surface(
                    color = FDColors.Primary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { mostrarCrearRapido = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.AddCircleOutline,
                                contentDescription = null,
                                tint = FDColors.Primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "El producto es nuevo en la farmacia",
                                    style = FDType.Label.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.Primary
                                )
                                Text(
                                    text = "Da de alta el producto en 1 toque e incorpóralo sin cerrar la recepción",
                                    style = FDType.Caption.copy(fontSize = 10.5.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                        }

                        Surface(
                            color = FDColors.Primary,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "+ CREAR RÁPIDO",
                                style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                                color = FDColors.PrimaryText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                CampoBuscadorModerno(
                    busqueda = busqueda,
                    onBusquedaChange = { busqueda = it },
                    placeholder = "Buscar producto registrado por nombre o código...",
                    altura = 44.dp
                )

                if (filtrados.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (busqueda.isBlank()) "Sin productos de este proveedor en catálogo" else "Ningún producto de este proveedor coincide con la búsqueda. No se permiten productos de otro proveedor en esta recepción.",
                                style = FDType.BodySmall.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Button(
                                onClick = { mostrarCrearRapido = true },
                                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary, contentColor = FDColors.PrimaryText),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("DAR DE ALTA PRODUCTO NUEVO", style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtrados, key = { it.id }) { prod ->
                            Surface(
                                color = FDColors.Surface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, FDColors.Border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onProductoSeleccionado(prod)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = prod.name,
                                            style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${prod.empaque.ifBlank { "Und" }} · Stock: ${prod.stock}",
                                            style = FDType.Caption.copy(fontSize = 11.sp),
                                            color = FDColors.TextTertiary
                                        )
                                    }
                                    Surface(
                                        color = FDColors.Primary.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.Add, null, tint = FDColors.Primary, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "AGREGAR",
                                                style = FDType.Label.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                                color = FDColors.Primary
                                            )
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
}

/**
 * Diálogo modal de alta rápida de producto nuevo durante la recepción física.
 * Garantiza que la persona no pierda ningún dato ni tenga que cerrar la recepción en curso.
 */
@Composable
private fun DialogoCrearProductoRapido(
    proveedorId: String,
    proveedorNombre: String,
    onProductoCreado: (PharmProduct) -> Unit,
    onDismiss: () -> Unit
) {
    var nombre by remember { mutableStateOf("") }
    var categoriaNombre by remember { mutableStateOf("") }
    var empaque by remember { mutableStateOf("Caja") }
    var cantidadContenido by remember { mutableStateOf("1") }
    var unidadMedida by remember { mutableStateOf("Und") }
    var guardando by remember { mutableStateOf(false) }
    var errorGuardado by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    // Diccionario propio de la farmacia (vacío honesto al inicio: se crea al guardar).
    var categoriasRepo by remember { mutableStateOf<List<CategoriaProducto>>(emptyList()) }
    var errorCategorias by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            CategoriaRepository().observarCategorias().collect {
                categoriasRepo = it
                errorCategorias = null
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            errorCategorias = e.message ?: e.toString()
        }
    }

    Dialog(onDismissRequest = { if (!guardando) onDismiss() }) {
        Surface(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Medication, null, tint = FDColors.Primary, modifier = Modifier.size(22.dp))
                        Text(
                            text = "Alta Rápida de Medicamento / Producto",
                            style = FDType.Heading3.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                    }
                    IconButton(onClick = onDismiss, enabled = !guardando, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Close, "Cerrar", tint = FDColors.TextSecondary)
                    }
                }

                Text(
                    text = "Registra los datos básicos del producto para incorporarlo inmediatamente a esta recepción. No se perderá ningún dato digitado.",
                    style = FDType.Caption.copy(fontSize = 11.sp),
                    color = FDColors.TextSecondary
                )

                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))

                FDCampoTexto(
                    valor = nombre,
                    onValorCambio = { nombre = it },
                    etiqueta = "Nombre Comercial del Producto *",
                    placeholder = "Ej: Amoxicilina 500mg, Panadol Forte, Paracetamol..."
                )

                CrearCampoCategoria(
                    value = categoriaNombre,
                    onValueChange = { categoriaNombre = it },
                    diccionario = categoriasRepo,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorCategorias != null) {
                    Text(
                        text = "No se pudieron cargar tus categorías: $errorCategorias. Puedes escribir la categoría a mano.",
                        style = FDType.Caption.copy(fontSize = 11.sp),
                        color = FDColors.Error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FDCampoTexto(
                            valor = empaque,
                            onValorCambio = { empaque = it },
                            etiqueta = "Envase *",
                            placeholder = "Caja, Frasco, Blíster..."
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        FDCampoTexto(
                            valor = cantidadContenido,
                            onValorCambio = { cantidadContenido = it },
                            etiqueta = "Contenido *",
                            placeholder = "100, 120, 1..."
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        FDCampoTexto(
                            valor = unidadMedida,
                            onValorCambio = { unidadMedida = it },
                            etiqueta = "Unidad *",
                            placeholder = "Tab, ml, Und..."
                        )
                    }
                }

                errorGuardado?.let { err ->
                    Surface(
                        color = FDColors.Error.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Error,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FDBotonSecundario(
                        texto = "CANCELAR",
                        onClick = onDismiss,
                        modifier = Modifier.height(36.dp)
                    )

                    FDBotonPrimario(
                        texto = "GUARDAR E INCORPORAR",
                        onClick = {
                            if (nombre.trim().isBlank()) {
                                errorGuardado = "Escribe el nombre del producto."
                                return@FDBotonPrimario
                            }
                            if (categoriaNombre.trim().isBlank()) {
                                errorGuardado = "Escribe la categoría del producto."
                                return@FDBotonPrimario
                            }
                            guardando = true
                            errorGuardado = null
                            scope.launch {
                                try {
                                    val cid = SessionManager.clienteIdGarantizado
                                    val prodInv = ProductoInventario(
                                        clienteId = cid,
                                        nombre = nombre.trim(),
                                        categoriaNombre = categoriaNombre.trim(),
                                        empaque = empaque.trim().ifBlank { "Caja" },
                                        contenido = cantidadContenido.trim().ifBlank { "1" },
                                        contenidoUnidad = unidadMedida.trim().ifBlank { "Und" },
                                        medidaConcentracion = if (cantidadContenido.isBlank()) "" else "${cantidadContenido.trim()} ${unidadMedida.trim()}".trim(),
                                        proveedorId = proveedorId.trim(),
                                        proveedorNombre = proveedorNombre.trim(),
                                        tipoProducto = "MEDICAMENTO"
                                    )
                                    val nuevoId = CrearProductoRepository().guardarProducto(prodInv)
                                    val nuevoPharm = PharmProduct(
                                        id = nuevoId,
                                        name = nombre.trim(),
                                        presentation = empaque.trim().ifBlank { "Caja" },
                                        code = "",
                                        category = categoriaNombre.trim(),
                                        empaque = empaque.trim().ifBlank { "Caja" },
                                        stock = 0,
                                        minStock = 0,
                                        expiryDate = "",
                                        status = "Disponible",
                                        purchasePrice = 0.0,
                                        proveedor = proveedorNombre.trim(),
                                        proveedorId = proveedorId.trim(),
                                        content = cantidadContenido.trim().ifBlank { "1" },
                                        contentUnit = unidadMedida.trim().ifBlank { "Und" }
                                    )
                                    onProductoCreado(nuevoPharm)
                                } catch (e: IdentidadParecidaException) {
                                    // Aquí no hay confirmación de parecidos: se explica el paso correcto.
                                    guardando = false
                                    errorGuardado = "Se parece a '${e.similar.nombre} — ${e.similar.presentacionVisible()}', que ya tienes. " +
                                        "Revisa el nombre; si es un producto distinto, créalo desde Inventario → Nuevo producto."
                                } catch (e: Exception) {
                                    guardando = false
                                    errorGuardado = e.message ?: "No se pudo guardar el nuevo producto."
                                }
                            }
                        },
                        cargando = guardando,
                        modifier = Modifier.height(36.dp)
                    )
                }
            }
        }
    }
}
