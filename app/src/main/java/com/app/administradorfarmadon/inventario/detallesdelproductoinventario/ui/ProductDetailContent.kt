package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material3.*
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.Edit3
import androidx.compose.runtime.*
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ProgresoBorrado
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.BlancoPerladoAmoled
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleUnidades
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrecioCompartido
import com.app.administradorfarmadon.inventario.compartido.modelo.PreviewRetiroLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.feathericons.ChevronRight
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ModuloLotesYStock
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.ModuloPreciosYFraccionamiento
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.DialogoAppleConfirmacion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion.ModuloConfiguracionPrincipal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionEtiquetas
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.OrdenLotesFefo
import com.app.administradorfarmadon.inventario.compartido.logica.ValorInventarioHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.OperacionesEnCurso
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.RitmoReposicion

/**
 * Pestañas que se leen con el MES completo y no con la página del Kardex.
 *
 * Analítica (3) proyecta con 30 días reales: el Kardex solo
 * pagina y su tope de filas no es un periodo de tiempo (R3).
 */
private val PESTANAS_CON_VENTANA_MENSUAL = setOf(3, 4)

/**
 * Vista de Detalle de Producto Enterprise a Pantalla Completa.
 * Organizada en 4 módulos operativos directos (Lotes, Precios, Kardex, Configuración y Logística).
 *
 * @param guardandoPreciosEnCurso Candado del VM para el módulo de precios.
 * @param operacionesEnCurso Operaciones atómicas de lotes y precios en curso.
 */
@Composable
fun ProductDetailContent(
    p: MoldeProductos,
    movements: List<MovimientoInventario>,
    movimientosCargando: Boolean = false,
    kardexError: String? = null,
    onReintentarKardex: () -> Unit = {},
    lotesCargando: Boolean = false,
    isPrivileged: Boolean,
    precioCompartido: PrecioCompartido = PrecioCompartido(),
    precioCompartidoError: String? = null,
    mostrarAlcanceMultisede: Boolean = false,
    onPrevisualizarRetiroLote: (LoteProducto) -> Unit = {},
    onMarcarRetiroLote: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onLiberarRetiroLote: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    previewRetiroLote: PreviewRetiroLote? = null,
    cargandoPreviewRetiro: Boolean = false,
    errorPreviewRetiro: String? = null,
    procesandoRetiroLote: Boolean = false,
    errorRetiroLote: String? = null,
    initialTabIndex: Int = 0,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onRegistrarEntrada: () -> Unit,
    onRegistrarSalida: (LoteProducto?) -> Unit = {},
    onAjustarStock: (LoteProducto?) -> Unit = {},
    contenidoAjuste: (@Composable (LoteProducto, () -> Unit) -> Unit)? = null,
    contenidoSalida: (@Composable (LoteProducto, () -> Unit) -> Unit)? = null,
    onVerLote: (LoteProducto) -> Unit,
    hayMasMovimientos: Boolean = false,
    kardexCargandoMas: Boolean = false,
    onCargarMasKardex: () -> Unit = {},
    // Ventana real de 30 días que alimenta Analítica y Mermas (R3): se lee por
    // fecha, no por el tope de 200 filas del Kardex.
    progresoBorrado: ProgresoBorrado? = null,
    movimientosVentana: List<MovimientoInventario> = emptyList(),
    ventanaCargando: Boolean = false,
    ventanaTruncada: Boolean = false,
    ventanaError: String? = null,
    ritmoProveedor: RitmoReposicion? = null,
    ritmoCargando: Boolean = false,
    errorRitmo: String? = null,
    onReintentarVentana: () -> Unit = {},
    onNecesitaHistorialVentana: () -> Unit = {},
    onNecesitaRitmoProveedor: () -> Unit = {},
    // Asignación directa del proveedor habitual desde la analítica: evita
    // salir a Compras y volver a buscar el producto (R24/R29).
    proveedoresDisponibles: List<Proveedor> = emptyList(),
    cargandoProveedores: Boolean = false,
    asignandoProveedor: Boolean = false,
    onNecesitaProveedores: () -> Unit = {},
    onAsignarProveedor: (Proveedor) -> Unit = {},
    ubicacionesDisponibles: List<String> = emptyList(),
    onSolicitarEliminarBorrado: () -> Unit = {},
    onGuardarPrecios: (
        presentaciones: List<com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto>,
        presentacionesOriginales: List<com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto>,
        presentacionConteoId: String,
        presentacionConteoOriginal: String,
        onComplete: (Result<Unit>) -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    onGuardarConfiguracion: (campos: Set<com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.CampoConfiguracion>, ubicacion: String, stockMinimo: Double, activo: Boolean, diasAlertaVencimiento: Int, nuevoCodigo: String?, ubicacionSecundaria: String, onComplete: (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onCambiarConfiguracionAutomatica: (Boolean, (Result<Unit>) -> Unit) -> Unit = { _, _ -> },
    onAplicarConfiguracionAutomatica: (Double, Int, Double, Int, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _, _ -> },
    onGenerarCodigoUnico: suspend () -> String = { "" },
    onVerificarDuplicadoCodigo: suspend (String) -> String? = { null },
    onMarcarEtiquetaImpresa: (Map<String, Int>) -> Unit = {},
    // Avisa qué pestaña mira la persona para que al volver de editar
    // la ficha abra donde estaba y no salte a la primera (R14/R15).
    onTabChanged: (Int) -> Unit = {},
    guardandoPreciosEnCurso: Boolean = false,
    operacionesEnCurso: OperacionesEnCurso = OperacionesEnCurso(),
    onDefinirPrioridad: (String?, (Result<Unit>) -> Unit) -> Unit = { _, _ -> },
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onCorregirCosto: (LoteProducto, Double, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onCorregirProveedor: (LoteProducto, String, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onGuardarObservaciones: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    onEntregarMuestra: (LoteProducto, Double, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onDevolverProveedor: (LoteProducto, Double, String, String, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onDarDeBaja: (LoteProducto, Double, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    reclamosProveedor: List<ExpedienteReclamoProveedor> = emptyList(),
    onAbrirReclamos: () -> Unit = {},
    corrigiendoDevolucion: Boolean = false,
    onCorregirDevolucion: (MovimientoInventario) -> Unit = {},
) {
    val context = LocalContext.current
    val scopeEtiquetas = rememberCoroutineScope()
    var imprimiendoPendientes by remember { mutableStateOf(false) }
    var selectedTabIndex by remember(initialTabIndex) { mutableIntStateOf(initialTabIndex) }
    // Búsqueda pre-cargada del Kardex cuando se pide "historial de ESTE lote" desde Lotes.
    // Al SALIR de la pestaña Kardex se limpia: jamás un filtro fantasma que esconda datos.
    var filtroKardexInicial by remember { mutableStateOf("") }
    var filtroCategoriaKardexInicial by remember { mutableStateOf("TODOS") }
    // Estado de Analítica que sobrevive al cambiar de pestaña y volver (R33):
    // el lote a inspeccionar, el desglose abierto, la semana elegida y el scroll.
    var loteParaAbrirAnalitica by remember(p.indice) { mutableStateOf<String?>(null) }
    var analiticaDesgloseAbierto by remember(p.indice) { mutableStateOf(false) }
    var analiticaSemanaSeleccionada by remember(p.indice) { mutableStateOf<Int?>(null) }
    val analiticaScrollState = remember(p.indice) { ScrollState(0) }
    LaunchedEffect(selectedTabIndex, p.indice) {
        if (selectedTabIndex != 2) {
            if (filtroKardexInicial.isNotBlank()) filtroKardexInicial = ""
            if (filtroCategoriaKardexInicial != "TODOS") filtroCategoriaKardexInicial = "TODOS"
        }
        onTabChanged(selectedTabIndex)
        // Analítica (3) mira el MES completo: el historial por
        // fecha se pide la primera vez que se abre esa pestaña y no
        // antes (F11: quien solo mira precios o lotes no paga esas lecturas).
        // Se repite si cambia el producto, porque el mes del anterior se apagó.
        if (selectedTabIndex in PESTANAS_CON_VENTANA_MENSUAL) {
            onNecesitaHistorialVentana()
            // El ritmo del proveedor también se mide solo en Analítica. Al
            // volver a la pestaña, un fallo anterior se reintenta sin que la
            // persona tenga que salir de la ficha (R10/R28).
            onNecesitaRitmoProveedor()
        }
    }

    // La cabecera habla de lo que se puede vender: una muestra no es stock de venta.
    val stockDisponible = remember(p.lotes) { p.stockVendible }
    val unidadesRetenidas = remember(p.lotes) {
        p.lotes.values.sumOf { it.cantidadBloqueada.coerceAtLeast(0.0) }
    }
    val reclamosPendientes = remember(reclamosProveedor) {
        reclamosProveedor.count { EstadoReclamoProveedor.estaPendiente(it.estado) }
    }
    val totalStock = stockDisponible
    val stockMinimo = p.stockMinimoBase
    // "Por debajo" es estrictamente menor. Estar exactamente en el mínimo es
    // el punto de reposición, no una falta: la cabecera lo dice con verdad.
    val toleranciaMinimo = 0.001
    val isLowStock = stockMinimo > 0 && stockDisponible < stockMinimo - toleranciaMinimo
    val isAtMinimo = stockMinimo > 0 &&
        kotlin.math.abs(stockDisponible - stockMinimo) <= toleranciaMinimo
    val isAgotado = stockDisponible <= 0

    val valorTotalInventario = remember(p.lotes) {
        // El capital que se compara contra el valor de mostrador debe ser el de
        // la mercadería vendible: una muestra no se vende y no puede inflar la
        // inversión hasta inventar una pérdida (R25/R3).
        ValorInventarioHelper.valorDeLotesVendibles(p.lotes.values)
    }

    val nearestExpiryLote = remember(p.lotes) {
        OrdenLotesFefo.ordenar(p.lotes.values).firstOrNull()
    }
    val diasVencimiento = nearestExpiryLote?.let { ProductDetailMapper.diasHastaVencer(it.vencimiento) }

    val lotesActivos = remember(p.lotes) { p.lotes.values.count { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 } }
    var borradorPrecios by remember(p.indice) { mutableStateOf<List<com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto>?>(null) }
    var borradorConteoId by remember(p.indice) { mutableStateOf<String?>(null) }
    var mostrarConfirmacionSalidaConCambios by remember { mutableStateOf(false) }

    val hayCambiosPreciosPendientes = remember(borradorPrecios, borradorConteoId, p.presentaciones, p.presentacionConteoId) {
        val b = borradorPrecios
        val cambioLista = b != null && !com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.sonListasPresentacionesIdenticas(b, p.presentaciones)
        val cambioConteo = borradorConteoId != null && borradorConteoId != p.presentacionConteoId
        cambioLista || cambioConteo
    }

    var creandoPresentacion by remember(p.indice) { mutableStateOf(false) }

    val solicitarCierre = {
        if (selectedTabIndex == 1 && creandoPresentacion) {
            creandoPresentacion = false
        } else if (hayCambiosPreciosPendientes) {
            mostrarConfirmacionSalidaConCambios = true
        } else {
            onClose()
        }
    }

    BackHandler(enabled = (selectedTabIndex == 1 && creandoPresentacion) || hayCambiosPreciosPendientes) {
        solicitarCierre()
    }

    val tabs = listOf(
        "Lotes" to "$lotesActivos",
        "Precios" to "${p.presentaciones.size}",
        "Kardex" to if (movements.isNotEmpty()) {
            if (hayMasMovimientos) "${movements.size}+" else "${movements.size}"
        } else null,
        "Demanda" to null,
        "Ajustes" to null
    )
    // Un cajero ve stock, precios y kardex; la analítica y la configuración
    // destructiva del producto son de quien opera inventario/dinero.
    val tabsVisibles = if (isPrivileged) tabs else tabs.take(3)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        // ── 1. CABECERA ÚNICA ESTILO IPADOS (SIN SÁNDWICH NI "+ MOVIMIENTO") ──
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoAgrupado)
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp)
        ) {
            val esCabeceraUnaLinea = maxWidth >= 900.dp

            val bloqueIzquierdo: @Composable (Modifier) -> Unit = { mod ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = mod
                ) {
                    Surface(
                        shape = CircleShape,
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { solicitarCierre() }
                            .bounceClick()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.ChevronLeft,
                                contentDescription = "Volver",
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Text(
                        text = p.nombre.ifBlank { "Sin nombre" },
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (reclamosPendientes > 0) {
                        Surface(
                            color = EstiloApple.fondoTarjeta,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .bounceClick()
                                .clickable(onClick = onAbrirReclamos)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(EstiloApple.ambar, CircleShape)
                                )
                                Text(
                                    text = if (reclamosPendientes == 1) "1 reclamo" else "$reclamosPendientes reclamos",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FDColors.TextPrimary
                                    ),
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = FeatherIcons.ChevronRight,
                                    contentDescription = "Resolver reclamo",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }

            val tutorialTabId = when (selectedTabIndex) {
                1 -> "producto_precios_presentaciones"
                2 -> "producto_kardex"
                3 -> "producto_demanda"
                4 -> "producto_ajustes"
                else -> "lotes_vencimientos"
            }

            if (esCabeceraUnaLinea) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    bloqueIzquierdo(Modifier.weight(1f))

                    BarraPestanasDetalleProducto(
                        tabs = tabsVisibles,
                        selectedTabIndex = selectedTabIndex,
                        onTabSelected = { selectedTabIndex = it }
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    bloqueIzquierdo(Modifier.fillMaxWidth())
                    BarraPestanasDetalleProducto(
                        tabs = tabsVisibles,
                        selectedTabIndex = selectedTabIndex,
                        onTabSelected = { selectedTabIndex = it }
                    )
                }
            }
        }

        // ── BANNER ACCIONABLE DE ETIQUETAS PENDIENTES POR CAMBIO DE PRECIOS ──
        if (p.etiquetaPendienteReimpresion && p.etiquetaPendienteDetalle.isNotBlank()) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(EstiloApple.acento.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalOffer,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Etiquetas pendientes de reimpresión",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.textoSecundario
                                )
                            )
                            Text(
                                text = p.etiquetaPendienteDetalle,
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BotonPastilla(
                            texto = "Ver panel",
                            onClick = { selectedTabIndex = 4 }
                        )

                        val estadoImpresora by ImpresionPrefs.estadoFlow.collectAsState()
                        val tieneImpresoraAsignada = estadoImpresora.tieneImpresoraAsignada
                        // El número del botón y la tanda que sale son la MISMA regla
                        // (ImpresionEtiquetas): lo pendiente vigente de la ficha.
                        val pedidosPendientes = ImpresionEtiquetas.pedidosDePendientes(p)
                        Button(
                            onClick = {
                                if (imprimiendoPendientes || !tieneImpresoraAsignada) return@Button
                                if (pedidosPendientes.isEmpty()) return@Button
                                // Directo a la impresora de la caja: nada de PDF.
                                imprimiendoPendientes = true
                                scopeEtiquetas.launch {
                                    try {
                                        when (val r = ImpresionEtiquetas.imprimir(context, pedidosPendientes)) {
                                            is ImpresionEtiquetas.Resultado.Ok -> onMarcarEtiquetaImpresa(emptyMap())
                                            is ImpresionEtiquetas.Resultado.Fallo ->
                                                android.widget.Toast.makeText(
                                                    context, r.mensaje.take(140),
                                                    android.widget.Toast.LENGTH_LONG
                                                ).show()
                                            is ImpresionEtiquetas.Resultado.Sistema ->
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Conecta tu impresora Bluetooth para imprimir las etiquetas.",
                                                    android.widget.Toast.LENGTH_LONG
                                                ).show()
                                        }
                                    } finally {
                                        imprimiendoPendientes = false
                                    }
                                }
                            },
                            enabled = !imprimiendoPendientes && tieneImpresoraAsignada,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EstiloApple.acento,
                                contentColor = Color.White,
                                disabledContainerColor = EstiloApple.fondoPista,
                                disabledContentColor = EstiloApple.textoSecundario
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (imprimiendoPendientes) {
                                    CargaApple(size = 14.dp, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Print, null, modifier = Modifier.size(15.dp))
                                }
                                Text(
                                    text = if (!tieneImpresoraAsignada) "Sin impresora"
                                    else if (pedidosPendientes.size > 1) "Imprimir (${pedidosPendientes.size})"
                                    else "Imprimir",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── 2. CONTENIDO PRINCIPAL ──
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(EstiloApple.fondoAgrupado)
        ) {
            // Sombra interna sutil bajo las pestañas para dar profundidad
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(
                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.03f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Documento continuo a ancho completo —” el panel derecho de "liquidación" fue retirado.
            // Cerrar vive en la flecha de la cabecera (y gesto atrás); editar en "Editar Ficha".
            // SIN verticalScroll aquí: cada módulo gestiona su propio scroll interno y necesita
            // altura ACOTADA —” una capa extra entregaba altura infinita y tumbaba la app.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Cambio de pestaña directo: no se compone la pestaña anterior
                // mientras entra la nueva. En historiales grandes eso evitaba
                // un tirón de cientos de milisegundos.
                when (selectedTabIndex) {
                        0 -> ModuloLotesYStock(
                            p = p,
                            lotesCargando = lotesCargando,
                            movements = movements,
                            reclamosPendientes = reclamosPendientes,
                            onAbrirReclamos = onAbrirReclamos,
                            totalStock = totalStock,
                            stockMinimo = stockMinimo,
                            valorTotalInventario = valorTotalInventario,
                            nearestExpiryLote = nearestExpiryLote,
                            diasVencimiento = diasVencimiento,
                            isPrivileged = isPrivileged,
                            operacionesEnCurso = operacionesEnCurso,
                            onVerKardexDelLote = { numero ->
                                filtroKardexInicial = numero
                                selectedTabIndex = 2
                            },
                            onRegistrarEntrada = onRegistrarEntrada,
                            onRegistrarSalida = onRegistrarSalida,
                            onAjustarStock = onAjustarStock,
                            contenidoAjuste = contenidoAjuste,
                            contenidoSalida = contenidoSalida,
                            onVerLote = onVerLote,
                            loteInicialParaAbrir = loteParaAbrirAnalitica,
                            onLoteInicialConsumido = { loteParaAbrirAnalitica = null },
                            onDefinirPrioridad = onDefinirPrioridad,
                            onCambiarBloqueo = onCambiarBloqueo,
                            onAnularIngreso = onAnularIngreso,
                            onCorregirVencimiento = onCorregirVencimiento,
                            onCorregirCosto = onCorregirCosto,
                            onCorregirProveedor = onCorregirProveedor,
                            onGuardarObservaciones = onGuardarObservaciones,
                            proveedoresDisponibles = proveedoresDisponibles,
                            cargandoProveedores = cargandoProveedores,
                            onNecesitaProveedores = onNecesitaProveedores,
                            onEntregarMuestra = onEntregarMuestra,
                            onDevolverProveedor = onDevolverProveedor,
                            onDarDeBaja = onDarDeBaja,
                            onPrevisualizarRetiroLote = onPrevisualizarRetiroLote,
                            onMarcarRetiroLote = onMarcarRetiroLote,
                            onLiberarRetiroLote = onLiberarRetiroLote,
                            previewRetiroLote = previewRetiroLote,
                            cargandoPreviewRetiro = cargandoPreviewRetiro,
                            errorPreviewRetiro = errorPreviewRetiro,
                            procesandoRetiroLote = procesandoRetiroLote,
                            errorRetiroLote = errorRetiroLote,
                            mostrarAlcanceMultisede = mostrarAlcanceMultisede
                        )
                        1 -> ModuloPreciosYFraccionamiento(
                            product = p,
                            precioCosto = CostoRealLote.calcularCostoReferenciaProducto(p.lotes.values).let { if (it > 0.0) it else if (p.lotes.isEmpty()) p.precioCompra else 0.0 },
                            isPrivileged = isPrivileged,
                            precioCompartido = precioCompartido,
                            precioCompartidoError = precioCompartidoError,
                            mostrarAlcanceMultisede = mostrarAlcanceMultisede,
                            onGuardarPrecios = onGuardarPrecios,
                            guardandoEnCurso = guardandoPreciosEnCurso,
                            borradorExterno = borradorPrecios,
                            onBorradorChanged = { borradorPrecios = it },
                            borradorConteoExterno = borradorConteoId,
                            onBorradorConteoChanged = { borradorConteoId = it },
                            creandoPresentacion = creandoPresentacion,
                            onCreandoPresentacionChange = { creandoPresentacion = it }
                        )
                        2 -> ModuloKardexYAuditoria(
                            movements = movements,
                            p = p,
                            busquedaInicial = filtroKardexInicial,
                            filtroCategoriaInicial = filtroCategoriaKardexInicial,
                            movimientosCargando = movimientosCargando,
                            kardexError = kardexError,
                            onReintentarKardex = onReintentarKardex,
                            hayMasMovimientos = hayMasMovimientos,
                            cargandoMasMovimientos = kardexCargandoMas,
                            onCargarMasMovimientos = onCargarMasKardex,
                            puedeCorregirDevolucion = isPrivileged,
                            corrigiendoDevolucion = corrigiendoDevolucion,
                            onCorregirDevolucion = onCorregirDevolucion
                        )
                        3 -> ModuloAnaliticaYPrediccion(
                            product = p,
                            movements = movimientosVentana,
                            scrollState = analiticaScrollState,
                            movimientosCargando = ventanaCargando,
                            periodoTruncado = ventanaTruncada,
                            errorLectura = ventanaError,
                            ritmoProveedor = ritmoProveedor,
                            ritmoCargando = ritmoCargando,
                            errorRitmo = errorRitmo,
                            onReintentar = onReintentarVentana,
                            onVerDevoluciones = {
                                filtroCategoriaKardexInicial = "DEVOLUCIONES"
                                selectedTabIndex = 2
                            },
                            onVerLote = { numero ->
                                if (numero.isNotBlank()) {
                                    loteParaAbrirAnalitica = numero
                                    selectedTabIndex = 0
                                }
                            },
                            onAjustarPrecio = { selectedTabIndex = 1 },
                            desgloseAbierto = analiticaDesgloseAbierto,
                            onDesgloseAbiertoChange = { analiticaDesgloseAbierto = it },
                            semanaSeleccionada = analiticaSemanaSeleccionada,
                            onSemanaSeleccionadaChange = { analiticaSemanaSeleccionada = it },
                            proveedores = proveedoresDisponibles,
                            cargandoProveedores = cargandoProveedores,
                            asignandoProveedor = asignandoProveedor,
                            onNecesitaProveedores = onNecesitaProveedores,
                            onAsignarProveedor = onAsignarProveedor,
                            onDefinirMinimo = { selectedTabIndex = 4 }
                        )
                        4 -> ModuloConfiguracionPrincipal(
                            product = p,
                            movements = movements,
                            progresoBorrado = progresoBorrado,
                            movimientosVentana = movimientosVentana,
                            ventanaCargando = ventanaCargando,
                            ventanaError = ventanaError,
                            ritmoProveedor = ritmoProveedor,
                            ritmoCargando = ritmoCargando,
                            ubicacionesDisponibles = ubicacionesDisponibles,
                            onGuardarConfiguracion = onGuardarConfiguracion,
                            onCambiarConfiguracionAutomatica = onCambiarConfiguracionAutomatica,
                            onAplicarConfiguracionAutomatica = onAplicarConfiguracionAutomatica,
                            onGenerarCodigoUnico = onGenerarCodigoUnico,
                            onVerificarDuplicadoCodigo = onVerificarDuplicadoCodigo,
                            onMarcarEtiquetaImpresa = onMarcarEtiquetaImpresa,
                            isPrivileged = isPrivileged,
                            onEditarProducto = if (isPrivileged) onEdit else null,
                            onSolicitarEliminarBorrado = onSolicitarEliminarBorrado
                        )
                }
            }
        }
    }

    if (mostrarConfirmacionSalidaConCambios) {
        DialogoAppleConfirmacion(
            titulo = "¿Salir sin guardar cambios?",
            mensaje = "Tienes modificaciones pendientes en la pestaña de precios de este producto.",
            detalleAdicional = "Si sales ahora de la ficha, se perderán los cambios no guardados.",
            textoConfirmar = "Descartar y salir",
            textoCancelar = "Seguir editando",
            esDestructivo = true,
            icono = FeatherIcons.AlertTriangle,
            onConfirmar = {
                mostrarConfirmacionSalidaConCambios = false
                borradorPrecios = null
                onClose()
            },
            onCancelar = { mostrarConfirmacionSalidaConCambios = false }
        )
    }
}

/**
 * Barra de navegación por pestañas de la ficha de detalle de producto.
 *
 * Implementa la estética AMOLED de alto contraste y confort óptico:
 * - Cumple con la regla R22 y diferenciación visual por función: no utiliza el color de botón primario
 *   ([FDColors.Primary]), evitando que la pestaña activa se dibuje como un bloque negro invasivo.
 * - En Modo Oscuro AMOLED: destaca con una cápsula translúcida suave y borde en [BlancoPerladoAmoled],
 *   manteniendo el fondo negro absoluto de la superficie y tipografía nítida en blanco perlado.
 * - En Modo Claro: utiliza una cápsula suave en blanco perlado con borde sutil de alto contraste,
 *   garantizando diferenciación inmediata sin recurrir a rellenos negros de botón.
 *
 * @param tabs Lista de pares con el título de cada pestaña y su contador opcional.
 * @param selectedTabIndex Índice de la pestaña actualmente seleccionada.
 * @param onTabSelected Callback invocado al seleccionar una pestaña.
 * @param modifier Modificador de Compose para posicionamiento.
 */
/**
 * Barra de pestañas estilo iPadOS en cápsula compacta (Human Interface Guidelines).
 *
 * En lugar de estirarse al 100% como pestañas cuadradas de Android, abraza
 * el contenido de forma esbelta y elegante con esquinas en cápsula (999.dp).
 */
@Composable
private fun BarraPestanasDetalleProducto(
    tabs: List<Pair<String, String?>>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = EstiloApple.fondoPista,
        shape = CircleShape,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val (title, _) = tab
                val isSelected = selectedTabIndex == index
                Surface(
                    color = if (isSelected) EstiloApple.segmentoActivo else Color.Transparent,
                    shape = RoundedCornerShape(15.dp),
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(15.dp))
                        .bounceClick()
                        .clickable { onTabSelected(index) }
                ) {
                    Text(
                        text = title,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) EstiloApple.textoTitulo else EstiloApple.textoSecundario
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}
