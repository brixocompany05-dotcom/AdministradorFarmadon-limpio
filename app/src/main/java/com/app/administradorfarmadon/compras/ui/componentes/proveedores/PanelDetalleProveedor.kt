package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.ui.componentes.historial.recordarFlingHistorialControlado
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TextoAutoAjustadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registro unificado (pedido abierto o factura histórica) para la tabla de Historial de un proveedor.
 */
private data class RegistroHistorialProveedorUi(
    val clave: String,
    val documento: String,
    val fechaTexto: String,
    val cantidadTexto: String,
    val totalTexto: String,
    val estadoTexto: String,
    val colorEstado: Color,
    val facturaIdAbrir: String?,
    val ordenMs: Long
)

/**
 * Vista 1 (Ficha del Proveedor) bajo estética Apple Editorial:
 * - Enlace superior de retorno puro `"← Proveedores"`.
 * - Cabecera ejecutiva espaciosa con botones de solo texto (`Editar`, `Archivar`/`Restaurar`, `Nuevo pedido`).
 * - Tarjeta única de 3 métricas (`POR PAGAR` · `SALDO A FAVOR` · `CATÁLOGO AFILIADO`).
 * - Pestañas de texto puro con línea inferior (`Catálogo` · `Créditos y Notas` · `Historial` · `Contacto`).
 * - Desplazamiento unificado en un solo `LazyColumn` con scroll controlado (`12-cerebro-diseno` §R31, §R34).
 */
@Composable
fun PanelDetalleProveedor(
    proveedor: Proveedor,
    deudaPendiente: Double,
    productosDelProveedor: List<PharmProduct>,
    simboloMoneda: String,
    errorEscucha: String?,
    mostrarSedesCompartidas: Boolean = false,
    otrosProveedoresActivos: List<Proveedor> = emptyList(),
    nombresProveedoresPorId: Map<String, String> = emptyMap(),
    pedidosAbiertos: List<PedidoCompra> = emptyList(),
    facturasPendientesCount: Int = 0,
    eliminandoProveedor: Boolean = false,
    procesandoSaldoAFavor: Boolean = false,
    archivarAbierto: Boolean = false,
    onEditarProveedor: (Proveedor) -> Unit,
    onAlternarSeccionArchivar: () -> Unit,
    onDarDeBajaProveedor: (Proveedor, Proveedor?, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, _, _ -> },
    onReactivarProveedor: (Proveedor, (Boolean, String) -> Unit) -> Unit,
    onAbrirVincularProductos: () -> Unit,
    onSolicitarCambiarProducto: (PharmProduct) -> Unit,
    onDesvincularProductoDirecto: ((PharmProduct, (Result<Unit>) -> Unit) -> Unit)? = null,
    onDeclararSaldoPerdido: (String, List<ComandoOperacionCompras.ConsumoCreditoNota>, (Result<Unit>) -> Unit) -> Unit,
    facturasProveedor: List<FacturaCompra> = emptyList(),
    onAplicarCreditoFactura: (String, List<ComandoOperacionCompras.ConsumoCreditoNota>, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onRegistrarReembolso: (String, List<ComandoOperacionCompras.ConsumoCreditoNota>, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onAbrirFacturaOrigen: (String) -> Unit = {},
    /** Pestaña one-shot que debe abrirse al regresar de una factura de origen. */
    pestanaSolicitada: String? = null,
    /** Consume la pestaña solicitada para que no se vuelva a imponer. */
    onPestanaSolicitadaConsumida: () -> Unit = {},
    onNuevoPedido: ((Proveedor) -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") mostrarVolver: Boolean = true,
    onCerrarSeleccion: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var reactivandoLocal by remember(proveedor.id) { mutableStateOf(false) }
    var errorContacto by remember(proveedor.id) { mutableStateOf<String?>(null) }
    var pestanaActiva by rememberSaveable(proveedor.id) { mutableStateOf("CATALOGO") }
    var busquedaCatalogo by rememberSaveable(proveedor.id) { mutableStateOf("") }
    var productoConfirmarDesvincular by remember(proveedor.id) { mutableStateOf<PharmProduct?>(null) }
    var desvinculando by remember(proveedor.id) { mutableStateOf(false) }
    var errorDesvincular by remember(proveedor.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(pestanaSolicitada, proveedor.id) {
        if (!pestanaSolicitada.isNullOrBlank()) {
            pestanaActiva = pestanaSolicitada
            onPestanaSolicitadaConsumida()
        }
    }

    val creditosDisponibles = remember(proveedor) { proveedor.calcularCreditosDisponibles() }
    val movimientosCerrados = remember(proveedor, creditosDisponibles) {
        proveedor.historialSaldoAFavor
            .filter { mov -> clasificarMovimientoSaldo(mov, creditosDisponibles) != EstadoMovimientoSaldo.VIGENTE }
            .sortedByDescending { it.fechaMs }
    }

    val registrosHistorial = remember(
        proveedor.id,
        proveedor.nombre,
        pedidosAbiertos,
        facturasProveedor,
        simboloMoneda
    ) {
        construirRegistrosHistorialProveedor(
            proveedor = proveedor,
            pedidosAbiertos = pedidosAbiertos,
            facturasProveedor = facturasProveedor,
            simboloMoneda = simboloMoneda
        )
    }

    val productosFiltradosCatalogo = remember(productosDelProveedor, busquedaCatalogo) {
        val q = busquedaCatalogo.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) productosDelProveedor
        else productosDelProveedor.filter { p ->
            p.name.lowercase(Locale.ROOT).contains(q) ||
                p.code.lowercase(Locale.ROOT).contains(q) ||
                p.empaque.lowercase(Locale.ROOT).contains(q)
        }
    }

    val conteoHistorialTab = registrosHistorial.size + movimientosCerrados.size

    if (archivarAbierto) {
        DialogoArchivarProveedorApple(
            proveedor = proveedor,
            otrosProveedoresActivos = otrosProveedoresActivos,
            productosVinculados = productosDelProveedor,
            pedidosAbiertos = pedidosAbiertos,
            facturasPendientesCount = facturasPendientesCount,
            deudaPendiente = deudaPendiente,
            saldoAFavor = proveedor.saldoAFavor,
            simboloMoneda = simboloMoneda,
            estaEliminando = eliminandoProveedor,
            onDarDeBaja = onDarDeBajaProveedor,
            onCerrar = onAlternarSeccionArchivar
        )
    }

    productoConfirmarDesvincular?.let { prod ->
        Dialog(
            onDismissRequest = {
                if (!desvinculando) {
                    productoConfirmarDesvincular = null
                    errorDesvincular = null
                }
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(52.dp)
                            .height(52.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.rojo.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.AlertTriangle,
                            contentDescription = null,
                            tint = EstiloApple.rojo
                        )
                    }

                    Text(
                        text = "Desvincular producto",
                        style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "«${prod.name}» dejará de aparecer en el catálogo de ${formatearNombreProveedorDirectorio(proveedor.nombre)} y pasará a Sin proveedor habitual.",
                        style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    errorDesvincular?.let { err ->
                        Text(
                            text = err,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = EstiloApple.rojo,
                            textAlign = TextAlign.Center
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BotonPastilla(
                            texto = if (desvinculando) "Desvinculando…" else "Desvincular",
                            onClick = {
                                val desvincularFn = onDesvincularProductoDirecto
                                if (desvincularFn == null) {
                                    productoConfirmarDesvincular = null
                                    onSolicitarCambiarProducto(prod)
                                } else {
                                    desvinculando = true
                                    errorDesvincular = null
                                    desvincularFn(prod) { res ->
                                        desvinculando = false
                                        res.onSuccess {
                                            productoConfirmarDesvincular = null
                                        }.onFailure { ex ->
                                            errorDesvincular = ex.localizedMessage ?: "No se pudo desvincular."
                                        }
                                    }
                                }
                            },
                            colorFondo = EstiloApple.rojo,
                            habilitado = !desvinculando,
                            cargando = desvinculando,
                            modifier = Modifier.fillMaxWidth()
                        )
                        BotonPastilla(
                            texto = "Cancelar",
                            onClick = {
                                productoConfirmarDesvincular = null
                                errorDesvincular = null
                            },
                            habilitado = !desvinculando,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1120.dp)
                .fillMaxSize(),
            flingBehavior = recordarFlingHistorialControlado(),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 22.dp)
        ) {
            // ── 1. Enlace de retorno al directorio ──
            item(key = "ficha_volver") {
                Text(
                    text = "← Proveedores",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextSecondary,
                    modifier = Modifier
                        .toqueApple(enabled = true, onClick = onCerrarSeleccion)
                        .padding(vertical = 4.dp)
                )
                Spacer(Modifier.height(18.dp))
            }

            // ── 2. Encabezado espacioso del proveedor ──
            item(key = "ficha_cabecera") {
                CabeceraFichaProveedorEditorial(
                    proveedor = proveedor,
                    simboloMoneda = simboloMoneda,
                    mostrarSedesCompartidas = mostrarSedesCompartidas,
                    reactivando = reactivandoLocal,
                    errorContacto = errorContacto,
                    onEditar = { onEditarProveedor(proveedor) },
                    onAlternarArchivar = onAlternarSeccionArchivar,
                    onReactivar = {
                        reactivandoLocal = true
                        onReactivarProveedor(proveedor) { _, _ -> reactivandoLocal = false }
                    },
                    onNuevoPedido = onNuevoPedido?.let { accion -> { accion(proveedor) } }
                )
                Spacer(Modifier.height(24.dp))
            }

            // ── 3. Tarjeta única de 3 métricas financieras ──
            item(key = "ficha_kpis") {
                TarjetaResumenFichaProveedorApple(
                    proveedor = proveedor,
                    deudaPendiente = deudaPendiente,
                    facturasPendientesCount = facturasPendientesCount,
                    productosCount = productosDelProveedor.size,
                    creditosCount = creditosDisponibles.size,
                    simboloMoneda = simboloMoneda,
                    errorEscucha = errorEscucha
                )
                Spacer(Modifier.height(24.dp))
            }

            // ── 4. Pestañas internas de texto puro ──
            item(key = "ficha_tabs") {
                BarraPestanasFichaProveedorApple(
                    pestanaActiva = pestanaActiva,
                    productosCount = productosDelProveedor.size,
                    creditosCount = creditosDisponibles.size,
                    historialCount = conteoHistorialTab,
                    onSeleccionar = { pestanaActiva = it }
                )
                Spacer(Modifier.height(20.dp))
            }

            // ── 5. Contenido dedicado de la pestaña activa ──
            when (pestanaActiva) {
                "CATALOGO" -> {
                    item(key = "cat_barra") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            BuscadorLimpioProveedoresApple(
                                valor = busquedaCatalogo,
                                placeholder = "Filtrar medicamento o código…",
                                idCampo = "prov_buscar_catalogo",
                                etiquetaCampo = "Buscar en catálogo",
                                onValorChange = { busquedaCatalogo = it },
                                modifier = Modifier
                                    .width(320.dp)
                                    .height(38.dp)
                            )
                            if (proveedor.activo) {
                                Surface(
                                    onClick = onAbrirVincularProductos,
                                    shape = RoundedCornerShape(8.dp),
                                    color = EstiloApple.fondoTarjeta,
                                    border = BorderStroke(0.5.dp, FDColors.Border)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(38.dp)
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Vincular producto",
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    item(key = "cat_cabecera") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                                .background(EstiloApple.fondoTarjeta)
                                .bordeSeccionTablaApple(
                                    color = FDColors.Border,
                                    esSuperior = true,
                                    esInferior = false
                                )
                        ) {
                            CabeceraTablaCatalogoProveedorApple()
                            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.7f), thickness = 0.5.dp)
                        }
                    }

                    if (productosFiltradosCatalogo.isEmpty()) {
                        item(key = "cat_vacio") {
                            EstadoVacioTablaFichaApple(
                                titulo = if (productosDelProveedor.isEmpty()) {
                                    "Sin productos vinculados"
                                } else {
                                    "No se encontraron medicamentos"
                                },
                                detalle = if (productosDelProveedor.isEmpty()) {
                                    "Vincula un medicamento para gestionar su costo base y reposición."
                                } else {
                                    "Intenta con otro nombre o código de medicamento."
                                }
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = productosFiltradosCatalogo,
                            key = { _, prod -> prod.id }
                        ) { indice, prod ->
                            val esUltimo = indice == productosFiltradosCatalogo.lastIndex
                            val forma = if (esUltimo) {
                                RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
                            } else {
                                RoundedCornerShape(0.dp)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(forma)
                                    .background(EstiloApple.fondoTarjeta)
                                    .bordeSeccionTablaApple(
                                        color = FDColors.Border,
                                        esSuperior = false,
                                        esInferior = esUltimo
                                    )
                            ) {
                                FilaCatalogoProveedorTablaApple(
                                    producto = prod,
                                    simboloMoneda = simboloMoneda,
                                    puedeDesvincular = proveedor.activo,
                                    onEditar = { onSolicitarCambiarProducto(prod) },
                                    onDesvincular = { productoConfirmarDesvincular = prod }
                                )
                                if (!esUltimo) {
                                    HorizontalDivider(
                                        color = FDColors.Border.copy(alpha = 0.6f),
                                        thickness = 0.5.dp
                                    )
                                }
                            }
                        }
                    }
                }

                "CREDITOS" -> {
                    item(key = "cred_contenido") {
                        val tieneAlgoCredito = proveedor.saldoAFavor > 0.01 ||
                            proveedor.saldoAFavor < -0.01 ||
                            creditosDisponibles.isNotEmpty()
                        if (!tieneAlgoCredito) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = EstiloApple.fondoTarjeta,
                                border = BorderStroke(0.5.dp, FDColors.Border)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 32.dp, vertical = 56.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Sin notas de crédito registradas",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                    Text(
                                        text = "Las devoluciones, descuentos posteriores o saldos a favor emitidos por este proveedor aparecerán listados aquí.",
                                        style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp),
                                        color = FDColors.TextSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.widthIn(max = 440.dp)
                                    )
                                }
                            }
                        } else {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = EstiloApple.fondoTarjeta,
                                border = BorderStroke(0.5.dp, FDColors.Border)
                            ) {
                                Box(modifier = Modifier.padding(20.dp)) {
                                    PanelEstadoCuentaProveedor(
                                        proveedor = proveedor,
                                        facturasProveedor = facturasProveedor,
                                        simboloMoneda = simboloMoneda,
                                        procesando = procesandoSaldoAFavor,
                                        onAplicarCreditoFactura = onAplicarCreditoFactura,
                                        onRegistrarReembolso = onRegistrarReembolso,
                                        onDeclararSaldoPerdido = onDeclararSaldoPerdido
                                    )
                                }
                            }
                        }
                    }
                }

                "HISTORIAL" -> {
                    if (registrosHistorial.isEmpty() && movimientosCerrados.isEmpty()) {
                        item(key = "hist_vacio_total") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = EstiloApple.fondoTarjeta,
                                border = BorderStroke(0.5.dp, FDColors.Border)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 32.dp, vertical = 56.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Sin órdenes ni facturas registradas",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                    Text(
                                        text = "Aún no se han emitido pedidos o comprobantes con este proveedor.",
                                        style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp),
                                        color = FDColors.TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        if (registrosHistorial.isNotEmpty()) {
                            item(key = "hist_tabla_cab") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                                        .background(EstiloApple.fondoTarjeta)
                                        .bordeSeccionTablaApple(
                                            color = FDColors.Border,
                                            esSuperior = true,
                                            esInferior = false
                                        )
                                ) {
                                    CabeceraTablaHistorialProveedorApple()
                                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.7f), thickness = 0.5.dp)
                                }
                            }

                            itemsIndexed(
                                items = registrosHistorial,
                                key = { _, reg -> reg.clave }
                            ) { indice, reg ->
                                val esUltimo = indice == registrosHistorial.lastIndex
                                val forma = if (esUltimo) {
                                    RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
                                } else {
                                    RoundedCornerShape(0.dp)
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(forma)
                                        .background(EstiloApple.fondoTarjeta)
                                        .bordeSeccionTablaApple(
                                            color = FDColors.Border,
                                            esSuperior = false,
                                            esInferior = esUltimo
                                        )
                                ) {
                                    FilaTablaHistorialProveedorApple(
                                        registro = reg,
                                        onClick = {
                                            reg.facturaIdAbrir?.let { id -> onAbrirFacturaOrigen(id) }
                                        }
                                    )
                                    if (!esUltimo) {
                                        HorizontalDivider(
                                            color = FDColors.Border.copy(alpha = 0.6f),
                                            thickness = 0.5.dp
                                        )
                                    }
                                }
                            }
                        }

                        if (movimientosCerrados.isNotEmpty()) {
                            item(key = "hist_movs_titulo") {
                                Spacer(Modifier.height(24.dp))
                                Text(
                                    text = "Movimientos de saldo a favor",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextSecondary,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                            }

                            itemsIndexed(
                                items = movimientosCerrados,
                                key = { _, mov -> "mov_${mov.id.ifBlank { mov.fechaMs.toString() }}" }
                            ) { indice, mov ->
                                val esPrimero = indice == 0
                                val esUltimo = indice == movimientosCerrados.lastIndex
                                val forma = RoundedCornerShape(
                                    topStart = if (esPrimero) 14.dp else 0.dp,
                                    topEnd = if (esPrimero) 14.dp else 0.dp,
                                    bottomStart = if (esUltimo) 14.dp else 0.dp,
                                    bottomEnd = if (esUltimo) 14.dp else 0.dp
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(forma)
                                        .background(EstiloApple.fondoTarjeta)
                                        .bordeSeccionTablaApple(
                                            color = FDColors.Border,
                                            esSuperior = esPrimero,
                                            esInferior = esUltimo
                                        )
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
                                        FilaMovimientoSaldo(
                                            mov = mov,
                                            factura = facturasProveedor.firstOrNull {
                                                it.id == mov.facturaId ||
                                                    it.numeroFactura.equals(mov.facturaNumero, ignoreCase = true)
                                            },
                                            simboloMoneda = simboloMoneda,
                                            estado = clasificarMovimientoSaldo(mov, creditosDisponibles),
                                            onAbrirFactura = onAbrirFacturaOrigen
                                        )
                                    }
                                    if (!esUltimo) {
                                        HorizontalDivider(
                                            color = FDColors.Border.copy(alpha = 0.6f),
                                            thickness = 0.5.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                "CONTACTO" -> {
                    item(key = "contacto_grid") {
                        TarjetaContactoGridProveedorApple(
                            proveedor = proveedor,
                            simboloMoneda = simboloMoneda,
                            onErrorContacto = { errorContacto = it }
                        )
                    }

                    if (proveedor.historialEstado.isNotEmpty()) {
                        item(key = "contacto_historial_estado") {
                            Spacer(Modifier.height(24.dp))
                            Text(
                                text = "Cambios del proveedor",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = EstiloApple.fondoTarjeta,
                                border = BorderStroke(0.5.dp, FDColors.Border)
                            ) {
                                Box(modifier = Modifier.padding(20.dp)) {
                                    SeccionHistorialEstadoProveedor(
                                        entradas = proveedor.historialEstado,
                                        nombresProveedoresPorId = nombresProveedoresPorId
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "ficha_espacio_inferior") {
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun CabeceraFichaProveedorEditorial(
    proveedor: Proveedor,
    simboloMoneda: String,
    mostrarSedesCompartidas: Boolean = false,
    reactivando: Boolean,
    errorContacto: String?,
    onEditar: () -> Unit,
    onAlternarArchivar: () -> Unit,
    onReactivar: () -> Unit,
    onNuevoPedido: (() -> Unit)?
) {
    val prefijoMoneda = if (simboloMoneda.isNotBlank()) "$simboloMoneda " else ""
    val nombreElegante = remember(proveedor.nombre) {
        formatearNombreProveedorDirectorio(proveedor.nombre)
    }
    val despachoTexto = remember(proveedor.montoMinimoPedido, prefijoMoneda) {
        if (proveedor.montoMinimoPedido > 0.01) {
            "Mín. $prefijoMoneda${String.format(Locale.US, "%,.2f", proveedor.montoMinimoPedido)}"
        } else {
            "Despacho libre"
        }
    }
    val rucTexto = if (proveedor.idFiscal.isNotBlank()) "RUC ${proveedor.idFiscal}" else "Sin RUC"
    val colorEstado = if (proveedor.activo) EstiloApple.verde else FDColors.TextTertiary
    val estadoTexto = if (proveedor.activo) "Activo" else "Archivado"

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TextoAutoAjustadoApple(
                texto = nombreElegante,
                tamanoMax = 27.sp,
                tamanoMin = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = FDColors.TextPrimary
            )

            Text(
                text = buildAnnotatedString {
                    append("$rucTexto · $despachoTexto")
                    if (mostrarSedesCompartidas && proveedor.sedesCompartidas > 1) {
                        append(" · ${proveedor.sedesCompartidas} sedes")
                    }
                    append(" · ")
                    withStyle(SpanStyle(color = colorEstado, fontWeight = FontWeight.Medium)) {
                        append(estadoTexto)
                    }
                },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            errorContacto?.let { aviso ->
                Text(
                    text = aviso,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.rojo
                )
            }
        }

        // Botones limpios de solo texto (cero iconos)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BotonTextoFichaApple(
                texto = "Editar",
                colorFondo = EstiloApple.fondoTarjeta,
                colorTexto = FDColors.TextPrimary,
                colorBorde = FDColors.Border,
                onClick = onEditar
            )

            if (proveedor.activo) {
                BotonTextoFichaApple(
                    texto = "Archivar",
                    colorFondo = EstiloApple.fondoTarjeta,
                    colorTexto = FDColors.TextSecondary,
                    colorBorde = FDColors.Border,
                    onClick = onAlternarArchivar
                )
            } else {
                BotonTextoFichaApple(
                    texto = if (reactivando) "Restaurando…" else "Restaurar",
                    colorFondo = EstiloApple.fondoTarjeta,
                    colorTexto = EstiloApple.acento,
                    colorBorde = FDColors.Border,
                    habilitado = !reactivando,
                    onClick = onReactivar
                )
            }

            if (onNuevoPedido != null && proveedor.activo) {
                BotonTextoFichaApple(
                    texto = "Nuevo pedido",
                    colorFondo = EstiloApple.acento,
                    colorTexto = Color.White,
                    colorBorde = null,
                    onClick = onNuevoPedido
                )
            }
        }
    }
}

@Composable
private fun BotonTextoFichaApple(
    texto: String,
    colorFondo: Color,
    colorTexto: Color,
    colorBorde: Color?,
    habilitado: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = habilitado,
        shape = RoundedCornerShape(8.dp),
        color = colorFondo,
        border = colorBorde?.let { BorderStroke(0.5.dp, it) }
    ) {
        Box(
            modifier = Modifier
                .height(36.dp)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = texto,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = colorTexto,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TarjetaResumenFichaProveedorApple(
    proveedor: Proveedor,
    deudaPendiente: Double,
    facturasPendientesCount: Int,
    productosCount: Int,
    creditosCount: Int,
    simboloMoneda: String,
    errorEscucha: String?
) {
    val prefijoMoneda = if (simboloMoneda.isNotBlank()) "$simboloMoneda " else ""
    val deuda = deudaPendiente.coerceAtLeast(0.0)
    val saldoFavor = proveedor.saldoAFavor.coerceAtLeast(0.0)

    val valorDeuda = if (errorEscucha != null) {
        "Sin conexión"
    } else {
        "$prefijoMoneda${String.format(Locale.US, "%,.2f", deuda)}"
    }
    val subDeuda = when {
        errorEscucha != null -> "Error de lectura"
        facturasPendientesCount == 1 -> "1 factura pendiente"
        facturasPendientesCount > 1 -> "$facturasPendientesCount facturas pendientes"
        else -> "Sin facturas pendientes"
    }

    val valorSaldo = "$prefijoMoneda${String.format(Locale.US, "%,.2f", saldoFavor)}"
    val subSaldo = when {
        creditosCount == 1 -> "1 nota de crédito vigente"
        creditosCount > 1 -> "$creditosCount notas de crédito vigentes"
        saldoFavor > 0.01 -> "Crédito disponible"
        else -> "Sin crédito pendiente"
    }

    val subCatalogo = if (productosCount == 1) "1 producto vinculado" else "$productosCount productos vinculados"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            ColumnaMetricaGlobalApple(
                etiqueta = "POR PAGAR",
                valor = valorDeuda,
                subtexto = subDeuda,
                colorValor = when {
                    errorEscucha != null -> EstiloApple.ambar
                    deuda > 0.01 -> EstiloApple.rojo
                    else -> FDColors.TextPrimary
                },
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(0.5.dp)
                    .background(FDColors.Border)
            )
            ColumnaMetricaGlobalApple(
                etiqueta = "SALDO A FAVOR",
                valor = valorSaldo,
                subtexto = subSaldo,
                colorValor = FDColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(0.5.dp)
                    .background(FDColors.Border)
            )
            ColumnaMetricaGlobalApple(
                etiqueta = "CATÁLOGO AFILIADO",
                valor = "$productosCount",
                subtexto = subCatalogo,
                colorValor = FDColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BarraPestanasFichaProveedorApple(
    pestanaActiva: String,
    productosCount: Int,
    creditosCount: Int,
    historialCount: Int,
    onSeleccionar: (String) -> Unit
) {
    val pestanas = listOf(
        "CATALOGO" to "Catálogo ($productosCount)",
        "CREDITOS" to "Créditos y Notas ($creditosCount)",
        "HISTORIAL" to "Historial ($historialCount)",
        "CONTACTO" to "Contacto"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            pestanas.forEach { (clave, etiqueta) ->
                val activa = pestanaActiva == clave
                Column(
                    modifier = Modifier.toqueApple(enabled = true, onClick = { onSeleccionar(clave) }),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = etiqueta,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.5.sp,
                            fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (activa) FDColors.TextPrimary else FDColors.TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 11.dp)
                    )
                    Box(
                        modifier = Modifier
                            .height(2.dp)
                            .width(if (activa) 56.dp else 0.dp)
                            .background(if (activa) EstiloApple.acento else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)
    }
}

@Composable
private fun CabeceraTablaCatalogoProveedorApple() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "MEDICAMENTO",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            modifier = Modifier.weight(3.2f)
        )
        Text(
            text = "PRESENTACIÓN",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            modifier = Modifier.weight(1.9f)
        )
        Text(
            text = "STOCK ACTUAL",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.2f)
        )
        Text(
            text = "COSTO BASE",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.2f)
        )
        Text(
            text = "ACCIÓN",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.7f)
        )
    }
}

@Composable
private fun FilaCatalogoProveedorTablaApple(
    producto: PharmProduct,
    simboloMoneda: String,
    puedeDesvincular: Boolean,
    onEditar: () -> Unit,
    onDesvincular: () -> Unit
) {
    val prefijoMoneda = if (simboloMoneda.isNotBlank()) "$simboloMoneda " else ""
    val presentacion = producto.empaque.trim().ifBlank { "Unidad" }
    val costoTexto = if (producto.purchasePrice > 0.0) {
        "$prefijoMoneda${String.format(Locale.US, "%,.2f", producto.purchasePrice)}"
    } else {
        "—"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(3.2f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            TextoAutoAjustadoApple(
                texto = producto.name,
                tamanoMax = 14.sp,
                tamanoMin = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = FDColors.TextPrimary
            )
            if (producto.code.isNotBlank()) {
                Text(
                    text = producto.code,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Text(
            text = presentacion,
            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.9f)
        )

        Text(
            text = "${producto.stock} und.",
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1.2f)
        )

        Text(
            text = costoTexto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1.2f)
        )

        Row(
            modifier = Modifier.weight(1.7f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cambiar",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = EstiloApple.acento,
                modifier = Modifier
                    .toqueApple(enabled = true, onClick = onEditar)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
            if (puedeDesvincular) {
                Text(
                    text = "·",
                    style = EstiloApple.cuerpoPequeno,
                    color = FDColors.Border,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Text(
                    text = "Desvincular",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextSecondary,
                    modifier = Modifier
                        .toqueApple(enabled = true, onClick = onDesvincular)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun EstadoVacioTablaFichaApple(
    titulo: String,
    detalle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
            .background(EstiloApple.fondoTarjeta)
            .bordeSeccionTablaApple(
                color = FDColors.Border,
                esSuperior = false,
                esInferior = true
            )
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = titulo,
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = detalle,
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CabeceraTablaHistorialProveedorApple() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "ORDEN / FACTURA",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            modifier = Modifier.weight(2.0f)
        )
        Text(
            text = "FECHA",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            modifier = Modifier.weight(1.7f)
        )
        Text(
            text = "CANTIDAD",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.2f)
        )
        Text(
            text = "TOTAL",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.3f)
        )
        Text(
            text = "ESTADO",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.3f)
        )
    }
}

@Composable
private fun FilaTablaHistorialProveedorApple(
    registro: RegistroHistorialProveedorUi,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (registro.facturaIdAbrir != null) Modifier.toqueApple(enabled = true, onClick = onClick) else Modifier)
            .padding(horizontal = 24.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = registro.documento,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = if (registro.facturaIdAbrir != null) EstiloApple.acento else FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(2.0f)
        )
        Text(
            text = registro.fechaTexto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.7f)
        )
        Text(
            text = registro.cantidadTexto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.5.sp,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1.2f)
        )
        Text(
            text = registro.totalTexto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1.3f)
        )
        Text(
            text = registro.estadoTexto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            ),
            color = registro.colorEstado,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(1.3f)
        )
    }
}

@Composable
private fun TarjetaContactoGridProveedorApple(
    proveedor: Proveedor,
    simboloMoneda: String,
    onErrorContacto: (String) -> Unit
) {
    val context = LocalContext.current
    val prefijoMoneda = if (simboloMoneda.isNotBlank()) "$simboloMoneda " else ""
    val sinDato = "Sin registrar"
    val tieneTel = proveedor.telefono.isNotBlank()
    val tieneEmail = proveedor.email.isNotBlank()
    val nombreElegante = remember(proveedor.nombre) {
        formatearNombreProveedorDirectorio(proveedor.nombre)
    }
    val condicionTexto = if (proveedor.montoMinimoPedido > 0.01) {
        "Mín. $prefijoMoneda${String.format(Locale.US, "%,.2f", proveedor.montoMinimoPedido)}"
    } else {
        "Despacho libre"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Fila 1: Razón social | RUC
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                CeldaDatoContactoApple(
                    etiqueta = "Razón social",
                    valor = nombreElegante,
                    tabular = false,
                    vacio = proveedor.nombre.isBlank(),
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.fillMaxHeight().width(0.5.dp).background(FDColors.Border))
                CeldaDatoContactoApple(
                    etiqueta = "RUC",
                    valor = proveedor.idFiscal.ifBlank { sinDato },
                    tabular = true,
                    vacio = proveedor.idFiscal.isBlank(),
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            // Fila 2: Condición de despacho | Asesor comercial
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                CeldaDatoContactoApple(
                    etiqueta = "Condición de despacho",
                    valor = condicionTexto,
                    tabular = true,
                    vacio = false,
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.fillMaxHeight().width(0.5.dp).background(FDColors.Border))
                CeldaDatoContactoApple(
                    etiqueta = "Asesor comercial",
                    valor = proveedor.contacto.ifBlank { sinDato },
                    tabular = false,
                    vacio = proveedor.contacto.isBlank(),
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            // Fila 3: Teléfono (con acciones de texto puro) | Correo electrónico
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Teléfono",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextTertiary
                        )
                        if (tieneTel) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Llamar",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = EstiloApple.acento,
                                    modifier = Modifier.toqueApple(enabled = true, onClick = {
                                        try {
                                            val uri = Uri.parse("tel:${proveedor.telefono.replace(" ", "").replace("-", "")}")
                                            context.startActivity(Intent(Intent.ACTION_DIAL, uri))
                                        } catch (e: Exception) {
                                            onErrorContacto("No se pudo iniciar llamada: ${e.message ?: "sin detalle"}")
                                        }
                                    })
                                )
                                Text(
                                    text = "WhatsApp",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = EstiloApple.verde,
                                    modifier = Modifier.toqueApple(enabled = true, onClick = {
                                        try {
                                            val tel = proveedor.telefono.replace(" ", "").replace("+", "").replace("-", "")
                                            val uri = Uri.parse("https://wa.me/$tel")
                                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                        } catch (e: Exception) {
                                            onErrorContacto("No se pudo abrir WhatsApp: ${e.message ?: "sin detalle"}")
                                        }
                                    })
                                )
                            }
                        }
                    }
                    Text(
                        text = proveedor.telefono.ifBlank { sinDato },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = if (tieneTel) FontWeight.Medium else FontWeight.Normal,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (tieneTel) FDColors.TextPrimary else FDColors.TextTertiary
                    )
                }

                Box(modifier = Modifier.fillMaxHeight().width(0.5.dp).background(FDColors.Border))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Correo electrónico",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextTertiary
                        )
                        if (tieneEmail) {
                            Text(
                                text = "Enviar correo",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = EstiloApple.acento,
                                modifier = Modifier.toqueApple(enabled = true, onClick = {
                                    try {
                                        val uri = Uri.parse("mailto:${proveedor.email.trim()}")
                                        context.startActivity(Intent(Intent.ACTION_SENDTO, uri))
                                    } catch (e: Exception) {
                                        onErrorContacto("No se pudo abrir correo: ${e.message ?: "sin detalle"}")
                                    }
                                })
                            )
                        }
                    }
                    Text(
                        text = proveedor.email.ifBlank { sinDato },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = if (tieneEmail) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = if (tieneEmail) FDColors.TextPrimary else FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            // Fila 4 (ancho completo): Dirección fiscal
            CeldaDatoContactoApple(
                etiqueta = "Dirección fiscal",
                valor = proveedor.direccion.ifBlank { sinDato },
                tabular = false,
                vacio = proveedor.direccion.isBlank(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CeldaDatoContactoApple(
    etiqueta: String,
    valor: String,
    tabular: Boolean,
    vacio: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = FDColors.TextTertiary
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = if (vacio) FontWeight.Normal else FontWeight.Medium,
                fontFeatureSettings = if (tabular) "tnum" else "normal"
            ),
            color = if (vacio) FDColors.TextTertiary else FDColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun construirRegistrosHistorialProveedor(
    proveedor: Proveedor,
    pedidosAbiertos: List<PedidoCompra>,
    facturasProveedor: List<FacturaCompra>,
    simboloMoneda: String
): List<RegistroHistorialProveedorUi> {
    val prefijoMoneda = if (simboloMoneda.isNotBlank()) "$simboloMoneda " else ""
    val fmtFecha = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("es", "PE"))

    val lista = mutableListOf<RegistroHistorialProveedorUi>()

    facturasProveedor.forEach { fact ->
        val monto = fact.totalPapel.coerceAtLeast(0.0)
        val (estadoTexto, colorEstado) = when {
            fact.esAnulada -> "Anulada" to FDColors.TextTertiary
            fact.esTotalmentePagada -> "Conforme" to EstiloApple.verde
            else -> "Con deuda" to EstiloApple.rojo
        }
        val doc = buildString {
            append(if (fact.numeroFactura.isNotBlank()) "Fact. ${fact.numeroFactura}" else "Factura")
            if (fact.pedidoNumeroOrden.isNotBlank()) {
                append(" · ${fact.pedidoNumeroOrden}")
            }
        }
        val fechaMs = fact.creadoElTimestamp?.toDate()?.time ?: 0L
        val fechaTexto = fact.fechaEmision.trim().ifBlank {
            fact.fechaRegistro.trim().ifBlank {
                if (fechaMs > 0L) fmtFecha.format(Date(fechaMs)) else "—"
            }
        }
        val cantItems = fact.items.sumOf { it.cantidadTotal.toInt() }
        val cantidadTexto = if (cantItems > 0) "$cantItems und." else fact.condicionPago.ifBlank { "—" }

        lista.add(
            RegistroHistorialProveedorUi(
                clave = "fact_${fact.id}",
                documento = doc,
                fechaTexto = fechaTexto,
                cantidadTexto = cantidadTexto,
                totalTexto = "$prefijoMoneda${String.format(Locale.US, "%,.2f", monto)}",
                estadoTexto = estadoTexto,
                colorEstado = colorEstado,
                facturaIdAbrir = fact.id,
                ordenMs = fechaMs
            )
        )
    }

    val ordenesYaFacturadas = facturasProveedor.mapNotNull { it.pedidoId.takeIf(String::isNotBlank) }.toSet()
    pedidosAbiertos
        .filter { ped ->
            (ped.proveedorId == proveedor.id || ped.proveedorNombre.equals(proveedor.nombre, ignoreCase = true)) &&
                ped.id !in ordenesYaFacturadas
        }
        .forEach { ped ->
            val unidades = ped.totalUnidades.takeIf { it > 0 } ?: ped.items.sumOf { it.cantidad }
            val (estadoTexto, colorEstado) = if (ped.estado.equals("ENTREGA_PARCIAL", ignoreCase = true)) {
                "Entrega parcial" to EstiloApple.ambar
            } else {
                "En camino" to EstiloApple.acento
            }
            val fechaTexto = ped.fechaEmision.trim().ifBlank {
                if (ped.fechaEmisionMs > 0L) fmtFecha.format(Date(ped.fechaEmisionMs)) else "—"
            }
            lista.add(
                RegistroHistorialProveedorUi(
                    clave = "ped_${ped.id}",
                    documento = ped.numeroOrden.ifBlank { ped.id },
                    fechaTexto = fechaTexto,
                    cantidadTexto = "$unidades und.",
                    totalTexto = "$prefijoMoneda${String.format(Locale.US, "%,.2f", ped.totalInversion)}",
                    estadoTexto = estadoTexto,
                    colorEstado = colorEstado,
                    facturaIdAbrir = null,
                    ordenMs = ped.fechaEmisionMs
                )
            )
        }

    return lista.sortedByDescending { it.ordenMs }
}
