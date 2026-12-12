package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.textoDecimalCorto
import com.app.administradorfarmadon.compras.ui.componentes.reposicion.SelectorMesAnioVencimiento
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.ReemplazoSeleccionado
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleUnidades
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import java.util.Calendar
import java.util.Locale

/**
 * Elección del producto y la presentación que el proveedor entrega como
 * reposición de un canje (R18, R25, R31).
 *
 * El diálogo separa una sola decisión por paso: buscar, elegir presentación,
 * cantidad, lote y costo. No alarga la tarjeta del reclamo ni duplica campos:
 * la tarjeta solo muestra el resumen y el botón para abrir este diálogo.
 *
 * @param reclamo Expediente que se está cerrando.
 * @param productos Resultados de la búsqueda de productos.
 * @param buscando Verdadero mientras el servidor busca.
 * @param error Causa real de la última búsqueda, si falló.
 * @param procesando Verdadero mientras se registra la entrada.
 * @param onBuscar Avisa el texto que la persona escribió.
 * @param onConfirmar Entrega el reemplazo elegido para registrarlo.
 * @param onCerrar Cierre sin registrar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DialogoReposicionProveedor(
    producto: MoldeProductos,
    reclamo: ExpedienteReclamoProveedor,
    productos: List<MoldeProductos>,
    buscando: Boolean,
    error: String?,
    procesando: Boolean,
    onBuscar: (String) -> Unit,
    onConfirmar: (ReemplazoSeleccionado) -> Unit,
    onCerrar: () -> Unit
) {
    var consulta by remember(reclamo.id) { mutableStateOf("") }
    var productoElegido by remember(reclamo.id) { mutableStateOf<MoldeProductos?>(null) }
    var presentacion by remember(reclamo.id) { mutableStateOf("") }
    var cantidad by remember(reclamo.id) { mutableStateOf(1.0) }
    var lote by remember(reclamo.id) { mutableStateOf("") }
    var vencimiento by remember(reclamo.id) { mutableStateOf("") }
    var costoTexto by remember(reclamo.id) { mutableStateOf("") }
    var mostrarVencimiento by remember(reclamo.id) { mutableStateOf(false) }

    LaunchedEffect(reclamo.id) {
        onBuscar("")
    }

    val seleccionarProducto: (MoldeProductos) -> Unit = { elegido ->
        productoElegido = elegido
        val opcionBase = opcionesPresentacionProducto(elegido).firstOrNull()
        presentacion = opcionBase?.nombre.orEmpty()
        val cantidadInicial = when {
            elegido.indice == reclamo.productoId && reclamo.cantidadDevuelta > 0.0 ->
                reclamo.cantidadDevuelta
            opcionBase != null && esPiezaEntera(opcionBase.nombre) -> 1.0
            else -> 0.1
        }
        cantidad = CalculoFinancieroFactura.redondear2(cantidadInicial)
        costoTexto = String.format(
            Locale.US,
            "%.2f",
            costoReferenciaPresentacion(elegido, opcionBase?.nombre.orEmpty())
        )
    }

    val loteSugerido = remember(reclamo.id, reclamo.loteNumero) {
        val base = reclamo.loteNumero.trim().uppercase()
            .replace(Regex("[^A-Z0-9-]"), "")
            .take(8)
            .ifBlank { "R1" }
        "CANJ-$base"
    }

    val opciones = remember(productoElegido) {
        productoElegido?.let { opcionesPresentacionProducto(it) } ?: emptyList()
    }
    val opcionElegida = opciones.firstOrNull {
        it.nombre.equals(presentacion, ignoreCase = true)
    } ?: opciones.firstOrNull()
    val esDiscreto = opcionElegida?.let { esPiezaEntera(it.nombre) } ?: true
    val paso = if (esDiscreto) 1.0 else 0.1
    val costo = costoTexto.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val valorRecibido = CalculoFinancieroFactura.redondear2(cantidad * costo)
    val diferencia = CalculoFinancieroFactura.redondear2(valorRecibido - reclamo.montoTotal)
    val puedeConfirmar = productoElegido != null &&
        opcionElegida != null &&
        cantidad > 0.0 &&
        lote.trim().length >= 2 &&
        vencimiento.trim().length >= 4 &&
        costo > 0.0 &&
        !procesando

    Dialog(
        onDismissRequest = { if (!procesando) onCerrar() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(0.94f)
                .heightIn(max = 780.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CabeceraReposicion(
                    producto = producto,
                    reclamo = reclamo,
                    procesando = procesando,
                    onCerrar = onCerrar
                )

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (productoElegido == null) {
                        if (consulta.isBlank()) {
                            TarjetaMismoProductoRapido(
                                producto = producto,
                                reclamo = reclamo,
                                habilitado = !procesando,
                                onElegir = { seleccionarProducto(producto) }
                            )
                        }

                        CampoInsetApple(
                            valor = consulta,
                            onValorChange = {
                                consulta = it
                                onBuscar(it)
                            },
                            placeholder = if (reclamo.proveedorNombre.isNotBlank()) {
                                "Buscar otro producto de ${reclamo.proveedorNombre}"
                            } else {
                                "Buscar producto por nombre o código"
                            },
                            icono = Icons.Outlined.Search,
                            habilitado = !procesando,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (buscando) {
                            Text(
                                text = "Buscando productos del proveedor…",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                        if (!error.isNullOrBlank()) {
                            Text(
                                text = error,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = EstiloApple.rojo
                            )
                        }

                        val candidatosLista = if (consulta.isBlank()) {
                            productos.filter { it.indice != producto.indice }
                        } else {
                            productos
                        }
                        if (candidatosLista.isNotEmpty()) {
                            Text(
                                text = if (consulta.isBlank()) {
                                    "OTROS PRODUCTOS DE ${reclamo.proveedorNombre.ifBlank { "ESTE PROVEEDOR" }.uppercase()}"
                                } else {
                                    "RESULTADOS DISPONIBLES"
                                },
                                style = EstiloApple.tituloColumna.copy(fontSize = 11.sp),
                                color = EstiloApple.textoMuted
                            )
                            candidatosLista.take(6).forEach { candidato ->
                                FilaProductoReemplazo(
                                    producto = candidato,
                                    habilitado = !procesando,
                                    onClick = { seleccionarProducto(candidato) }
                                )
                            }
                        } else if (!buscando && consulta.trim().length >= 2) {
                            Text(
                                text = if (reclamo.proveedorNombre.isNotBlank()) {
                                    "No hay productos de ${reclamo.proveedorNombre} con ese nombre."
                                } else {
                                    "No encontramos el mismo producto con ese nombre."
                                },
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary
                            )
                        } else if (!buscando && consulta.isBlank() && reclamo.proveedorNombre.isNotBlank()) {
                            Text(
                                text = "Solo aparece ${producto.nombre} o productos vinculados a ${reclamo.proveedorNombre}.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                    } else {
                        FichaProductoElegido(
                            producto = productoElegido!!,
                            habilitado = !procesando,
                            onCambiar = {
                                productoElegido = null
                                presentacion = ""
                                costoTexto = ""
                                onBuscar(consulta)
                            }
                        )
                    }

                    if (productoElegido != null && opciones.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "PRESENTACIÓN QUE LLEGA",
                                style = EstiloApple.tituloColumna.copy(fontSize = 11.sp),
                                color = EstiloApple.textoMuted
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                opciones.forEach { opcion ->
                                    val activa = opcion.nombre.equals(presentacion, ignoreCase = true)
                                    Surface(
                                        color = if (activa) {
                                            EstiloApple.acento.copy(alpha = 0.14f)
                                        } else {
                                            EstiloApple.fondoTarjeta
                                        },
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(
                                            1.dp,
                                            if (activa) {
                                                EstiloApple.acento.copy(alpha = 0.5f)
                                            } else {
                                                EstiloApple.bordeTarjeta
                                            }
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable(enabled = !procesando) {
                                                presentacion = opcion.nombre
                                                if (productoElegido?.indice != reclamo.productoId || !opcion.esEmpaque) {
                                                    cantidad = if (esPiezaEntera(opcion.nombre)) 1.0 else 0.1
                                                } else {
                                                    cantidad = CalculoFinancieroFactura.redondear2(
                                                        reclamo.cantidadDevuelta.coerceAtLeast(1.0)
                                                    )
                                                }
                                                costoTexto = String.format(
                                                    Locale.US,
                                                    "%.2f",
                                                    costoReferenciaPresentacion(
                                                        productoElegido!!,
                                                        opcion.nombre
                                                    )
                                                )
                                            }
                                    ) {
                                        Text(
                                            text = if (opcion.etiquetaDetalle.isNotBlank()) {
                                                "${opcion.nombre} · ${opcion.etiquetaDetalle}"
                                            } else {
                                                opcion.nombre
                                            },
                                            style = TextStyle(
                                                fontSize = 12.sp,
                                                fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (activa) EstiloApple.acento else EstiloApple.textoSecundario
                                            ),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (productoElegido != null) {
                        FilaCantidadReposicion(
                            cantidad = cantidad,
                            paso = paso,
                            unidad = presentacion.ifBlank { productoElegido!!.empaque },
                            habilitado = !procesando,
                            onCambiar = { delta ->
                                val nueva = (cantidad + delta).coerceAtLeast(paso)
                                cantidad = CalculoFinancieroFactura.redondear2(nueva)
                            }
                        )

                        CampoInsetApple(
                            valor = costoTexto,
                            onValorChange = { entrada ->
                                costoTexto = entrada.filter { c -> c.isDigit() || c == '.' || c == ',' }
                            },
                            placeholder = "Costo de proveedor por ${presentacion.ifBlank { "unidad" }}",
                            prefijo = MonedaHelper.simboloMoneda(),
                            teclado = KeyboardType.Decimal,
                            habilitado = !procesando,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CampoInsetApple(
                                    valor = lote,
                                    onValorChange = { lote = it.uppercase() },
                                    placeholder = "Código de lote recibido",
                                    habilitado = !procesando,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = EstiloApple.acento.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(0.8.dp, EstiloApple.acento.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !procesando) { lote = loteSugerido }
                                ) {
                                    Text(
                                        text = "Sugerir lote",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = EstiloApple.acento,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = EstiloApple.fondoPista,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(0.5.dp, EstiloApple.separador),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !procesando) { mostrarVencimiento = true }
                                ) {
                                    Text(
                                        text = if (vencimiento.isBlank()) {
                                            "Elegir vencimiento (MM/AAAA)"
                                        } else {
                                            "Vence $vencimiento"
                                        },
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (vencimiento.isBlank()) {
                                                FontWeight.Medium
                                            } else {
                                                FontWeight.SemiBold
                                            }
                                        ),
                                        color = if (vencimiento.isBlank()) {
                                            EstiloApple.acento
                                        } else {
                                            FDColors.TextPrimary
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                    )
                                }
                                listOf(6 to "+6 m", 12 to "+1 año", 24 to "+2 años").forEach { (meses, etiqueta) ->
                                    val fechaRapida = calcularVencimientoMeses(meses)
                                    val activo = vencimiento == fechaRapida
                                    Surface(
                                        color = if (activo) {
                                            EstiloApple.acento.copy(alpha = 0.14f)
                                        } else {
                                            EstiloApple.fondoSubbloque
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            0.8.dp,
                                            if (activo) EstiloApple.acento.copy(alpha = 0.45f) else EstiloApple.bordeSubbloque
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = !procesando) { vencimiento = fechaRapida }
                                    ) {
                                        Text(
                                            text = etiqueta,
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = if (activo) EstiloApple.acento else FDColors.TextSecondary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (productoElegido != null && costo > 0.0) {
                        SeparadorFino()
                        val impactoTexto = if (opcionElegida?.esEmpaque == true) {
                            FormatoCantidadInventario.formatear(cantidad, productoElegido!!)
                        } else {
                            "${textoDecimalCorto(cantidad)} ${presentacion.ifBlank { productoElegido!!.empaque }}"
                        }
                        ResumenDiferenciaReposicion(
                            valorDevuelto = reclamo.montoTotal,
                            valorRecibido = valorRecibido,
                            diferencia = diferencia,
                            impactoStock = impactoTexto
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BotonPastilla(
                        texto = "Cancelar",
                        onClick = onCerrar,
                        habilitado = !procesando,
                        modifier = Modifier.weight(1f)
                    )
                    BotonPastilla(
                        texto = "Recibir reemplazo",
                        onClick = {
                            val seleccionado = productoElegido ?: return@BotonPastilla
                            val opcion = opcionElegida ?: return@BotonPastilla
                            onConfirmar(
                                ReemplazoSeleccionado(
                                    producto = seleccionado,
                                    presentacion = opcion.nombre,
                                    cantidad = cantidad,
                                    loteNumero = lote.trim(),
                                    vencimiento = vencimiento.trim(),
                                    costoUnitario = costo
                                )
                            )
                        },
                        principal = true,
                        habilitado = puedeConfirmar,
                        cargando = procesando,
                        modifier = Modifier.weight(1.6f)
                    )
                }
            }
        }

        // El selector vive DENTRO del diálogo: si se declara fuera, se dibuja
        // en la ventana de atrás y la persona toca sin ver nada (R18).
        if (mostrarVencimiento) {
            SelectorMesAnioVencimiento(
                valorActual = vencimiento,
                onFechaSeleccionada = {
                    vencimiento = it
                    mostrarVencimiento = false
                },
                onDismiss = { mostrarVencimiento = false }
            )
        }
        }
    }
}

/**
 * Cabecera del diálogo: qué salió y cuánto vale, sin repetir la tarjeta.
 */
@Composable
private fun CabeceraReposicion(
    producto: MoldeProductos,
    reclamo: ExpedienteReclamoProveedor,
    procesando: Boolean,
    onCerrar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 14.dp, top = 18.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(EstiloApple.acento.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.SwapHoriz,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Elegir reemplazo (Canje)",
                style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
            Text(
                text = "Salió: ${FormatoCantidadInventario.formatear(reclamo.cantidadDevuelta, producto)} " +
                    "· Reclamo por ${MonedaHelper.formatear(reclamo.montoTotal)}",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = EstiloApple.fondoPista,
            shape = CircleShape,
            modifier = Modifier
                .size(30.dp)
                .clickable(enabled = !procesando) { onCerrar() }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Cerrar",
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

/**
 * Opción destacada de 1 toque para reponer el mismo producto que salió,
 * precargando su presentación, cantidad devuelta y costo de referencia (R33).
 */
@Composable
private fun TarjetaMismoProductoRapido(
    producto: MoldeProductos,
    reclamo: ExpedienteReclamoProveedor,
    habilitado: Boolean,
    onElegir: () -> Unit
) {
    val cantSaliendo = FormatoCantidadInventario.formatear(reclamo.cantidadDevuelta, producto)
    val stockActual = FormatoCantidadInventario.formatear(producto.stockDisponibleUnidades, producto)
    Surface(
        color = EstiloApple.acento.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = habilitado, onClick = onElegir)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.acento.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "MISMO PRODUCTO · 1 TOQUE",
                    style = EstiloApple.tituloColumna.copy(fontSize = 10.5.sp),
                    color = EstiloApple.acento
                )
                Text(
                    text = producto.nombre.ifBlank { "Producto actual" },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Precarga $cantSaliendo · Stock actual $stockActual",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = EstiloApple.acento,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "Elegir",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * Fila de resultado de búsqueda: nombre, empaque y stock real.
 */
@Composable
private fun FilaProductoReemplazo(
    producto: MoldeProductos,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = habilitado, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = producto.nombre.ifBlank { "Producto" },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        producto.empaque.ifBlank { null },
                        "Stock ${FormatoCantidadInventario.formatear(producto.stockDisponibleUnidades, producto)}"
                    ).joinToString(" · "),
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Elegir",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = EstiloApple.acento
            )
        }
    }
}

/**
 * Producto ya elegido, con una salida clara para cambiarlo.
 */
@Composable
private fun FichaProductoElegido(
    producto: MoldeProductos,
    habilitado: Boolean,
    onCambiar: () -> Unit
) {
    Surface(
        color = EstiloApple.acento.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = producto.nombre.ifBlank { "Producto" },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Entra al inventario en ${producto.empaque.ifBlank { "unidad base" }} · costo proveedor editado aquí",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }
            Text(
                text = "Cambiar",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = EstiloApple.acento,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = habilitado, onClick = onCambiar)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

/**
 * Cápsula de cantidad compacta, con paso 1 o 0.1 según la presentación.
 */
@Composable
private fun FilaCantidadReposicion(
    cantidad: Double,
    paso: Double,
    unidad: String,
    habilitado: Boolean,
    onCambiar: (Double) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Cantidad que llega ($unidad):",
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = FDColors.TextSecondary
        )
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.height(34.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clickable(enabled = habilitado) { onCambiar(-paso) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("−", style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = EstiloApple.acento)
                }
                Text(
                    text = textoDecimalCorto(cantidad),
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.width(46.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clickable(enabled = habilitado) { onCambiar(paso) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+", style = EstiloApple.cuerpo.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = EstiloApple.acento)
                }
            }
        }
    }
}

/**
 * Balance visual del canje: lo devuelto vs lo recibido y su impacto directo en stock/reclamo (R31).
 */
@Composable
private fun ResumenDiferenciaReposicion(
    valorDevuelto: Double,
    valorRecibido: Double,
    diferencia: Double,
    impactoStock: String
) {
    val proporcion = if (valorDevuelto > 0.0) {
        (valorRecibido / valorDevuelto).toFloat().coerceIn(0.05f, 1f)
    } else {
        1f
    }
    val colorBalance = when {
        diferencia > 0.01 -> EstiloApple.ambar
        diferencia < -0.01 -> EstiloApple.verde
        else -> EstiloApple.acento
    }

    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Valor devuelto",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
                Text(
                    text = MonedaHelper.formatear(valorDevuelto),
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Valor del reemplazo",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
                Text(
                    text = MonedaHelper.formatear(valorRecibido),
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(EstiloApple.separador.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(proporcion)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colorBalance)
                )
            }
            Text(
                text = when {
                    diferencia > 0.01 ->
                        "Saldo ${MonedaHelper.formatear(diferencia)} a favor del proveedor"
                    diferencia < -0.01 ->
                        "Diferencia ${MonedaHelper.formatear(-diferencia)} pendiente respecto a lo devuelto"
                    else -> "Cubre exactamente el valor del reclamo"
                },
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = colorBalance
            )
            Text(
                text = "Al confirmar: suma $impactoStock al stock vendible FEFO y cierra este reclamo.",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}

/**
 * Opción de presentación de un producto para la reposición.
 */
private data class OpcionPresentacionProducto(
    val nombre: String,
    val contenido: Double,
    val esEmpaque: Boolean,
    val etiquetaDetalle: String
)

/**
 * Presentaciones del producto, de mayor a menor, sin repetir el envase maestro.
 *
 * Respeta la regla SSOT del envase maestro: un líquido (`750 ml`) con presentación
 * redundante `"Botella (1 ml)"` no vuelve a aparecer como `"Botella · 1"`.
 */
private fun opcionesPresentacionProducto(producto: MoldeProductos): List<OpcionPresentacionProducto> {
    val unidad = producto.contenidoUnidad.ifBlank { producto.unidadBase }
    val factor = UnidadVentaHelper.factorContenido(
        producto.contenido,
        producto.presentaciones,
        unidad
    ).takeIf { it > 0.0 } ?: 1.0
    val nombreBase = producto.empaque.ifBlank { "Unidad" }
    val detalleBase = if (factor > 1.0 && unidad.isNotBlank()) {
        "${textoDecimalCorto(factor)} $unidad"
    } else {
        ""
    }
    val base = OpcionPresentacionProducto(
        nombre = nombreBase,
        contenido = factor,
        esEmpaque = true,
        etiquetaDetalle = detalleBase
    )
    val extras = producto.presentaciones.mapNotNull { pres ->
        if (UnidadVentaHelper.esPresentacionEnvaseMaestro(
                presentacion = pres,
                empaqueMaestro = producto.empaque,
                contenidoMaestroTexto = producto.contenido,
                unidadContenidoMaestro = unidad
            )
        ) {
            return@mapNotNull null
        }
        val nombre = CalculoFinancieroFactura.nombrePresentacionVisible(
            pres.empaque.ifBlank { pres.nombre }
        )
        if (nombre.isBlank() || nombre.equals(base.nombre, ignoreCase = true)) return@mapNotNull null
        val enEnvases = UnidadVentaHelper.esCantidadMedidaEnEnvases(
            presentacion = pres,
            empaqueMaestro = producto.empaque,
            unidadContenidoMaestro = unidad
        )
        val contenido = if (enEnvases) {
            pres.cantidad * factor
        } else {
            PerfilUnidades.normalizarA(pres.cantidad, pres.unidadMedida, unidad)
        }
        if (contenido <= 0.0) return@mapNotNull null
        val detalle = if (enEnvases) {
            "${textoDecimalCorto(pres.cantidad.toDouble())} ${producto.empaque.ifBlank { "und" }}"
        } else if (unidad.isNotBlank()) {
            "${textoDecimalCorto(contenido)} $unidad"
        } else {
            textoDecimalCorto(contenido)
        }
        OpcionPresentacionProducto(
            nombre = nombre,
            contenido = contenido,
            esEmpaque = false,
            etiquetaDetalle = detalle
        )
    }.distinctBy { it.nombre.lowercase() }.sortedByDescending { it.contenido }
    return listOf(base) + extras
}

/**
 * Costo de proveedor de una presentación concreta.
 *
 * Se calcula desde el costo real del inventario y el contenido de la
 * presentación. Si no hay costo, devuelve 0 para que la persona lo escriba.
 */
private fun costoReferenciaPresentacion(producto: MoldeProductos, presentacion: String): Double {
    val opciones = opcionesPresentacionProducto(producto)
    val base = opciones.firstOrNull { it.esEmpaque } ?: return 0.0
    val elegida = opciones.firstOrNull {
        it.nombre.equals(presentacion, ignoreCase = true)
    } ?: base
    val costoEmpaque = CostoRealLote.calcularCostoReferenciaProducto(producto.lotes.values)
        .takeIf { it > 0.0 } ?: producto.precioCompra
    if (base.contenido <= 0.0 || elegida.contenido <= 0.0) return costoEmpaque
    return CalculoFinancieroFactura.redondear2(costoEmpaque * elegida.contenido / base.contenido)
}

/**
 * Calcula una fecha de vencimiento `MM/yyyy` sumando [meses] desde hoy
 * para acelerar la carga de lotes recibidos en canje (R33).
 */
private fun calcularVencimientoMeses(meses: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.MONTH, meses)
    val mes = cal.get(Calendar.MONTH) + 1
    val anio = cal.get(Calendar.YEAR)
    return String.format(Locale.US, "%02d/%04d", mes, anio)
}

/** Perfil físico del contenido: conteo/otro = piezas enteras; líquido/peso = decimales. */
private fun esPiezaEntera(unidad: String): Boolean {
    val perfil = PerfilUnidades.perfilDeUnidad(unidad)
    return perfil != PerfilUnidades.PerfilFisico.LIQUIDO &&
        perfil != PerfilUnidades.PerfilFisico.PESO
}
