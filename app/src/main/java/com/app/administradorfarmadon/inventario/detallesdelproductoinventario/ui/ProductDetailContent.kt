package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.BlancoPerladoAmoled
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleUnidades
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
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
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.OperacionesEnCurso

/**
 * Pestañas que se leen con el MES completo y no con la página del Kardex.
 *
 * Analítica (3) proyecta con 30 días reales: el Kardex solo
 * pagina y su tope de filas no es un periodo de tiempo (R3).
 */
private val PESTANAS_CON_VENTANA_MENSUAL = setOf(3)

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
    isPrivileged: Boolean,
    initialTabIndex: Int = 0,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onRegistrarEntrada: () -> Unit,
    onRegistrarSalida: (LoteProducto?) -> Unit = {},
    onAjustarStock: (LoteProducto?) -> Unit = {},
    onVerLote: (LoteProducto) -> Unit,
    hayMasMovimientos: Boolean = false,
    kardexCargandoMas: Boolean = false,
    onCargarMasKardex: () -> Unit = {},
    // Ventana real de 30 días que alimenta Analítica y Mermas (R3): se lee por
    // fecha, no por el tope de 200 filas del Kardex.
    movimientosVentana: List<MovimientoInventario> = emptyList(),
    ventanaCargando: Boolean = false,
    ventanaTruncada: Boolean = false,
    ventanaError: String? = null,
    onReintentarVentana: () -> Unit = {},
    onNecesitaHistorialVentana: () -> Unit = {},
    ubicacionesDisponibles: List<String> = emptyList(),
    onEliminarProducto: (product: MoldeProductos, motivo: String, onComplete: (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    onEliminadoExito: () -> Unit = {},
    onGuardarPrecios: (presentaciones: List<com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto>, presentacionesOriginales: List<com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto>, onComplete: (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    onGuardarConfiguracion: (campos: Set<com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.CampoConfiguracion>, ubicacion: String, stockMinimo: Double, activo: Boolean, diasAlertaVencimiento: Int, nuevoCodigo: String?, ubicacionSecundaria: String, fefoAutomatico: Boolean, onComplete: (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onGenerarCodigoUnico: suspend () -> String = { "" },
    onVerificarDuplicadoCodigo: suspend (String) -> String? = { null },
    onMarcarEtiquetaImpresa: () -> Unit = {},
    // Avisa qué pestaña mira la persona para que al volver de editar
    // la ficha abra donde estaba y no salte a la primera (R14/R15).
    onTabChanged: (Int) -> Unit = {},
    guardandoPreciosEnCurso: Boolean = false,
    operacionesEnCurso: OperacionesEnCurso = OperacionesEnCurso(),
    onDefinirPrioridad: (String?, () -> Unit) -> Unit = { _, _ -> },
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
) {
    val context = LocalContext.current
    val scopeEtiquetas = rememberCoroutineScope()
    var imprimiendoPendientes by remember { mutableStateOf(false) }
    var selectedTabIndex by remember(initialTabIndex) { mutableIntStateOf(initialTabIndex) }
    // Búsqueda pre-cargada del Kardex cuando se pide "historial de ESTE lote" desde Lotes.
    // Al SALIR de la pestaña Kardex se limpia: jamás un filtro fantasma que esconda datos.
    var filtroKardexInicial by remember { mutableStateOf("") }
    LaunchedEffect(selectedTabIndex, p.indice) {
        if (selectedTabIndex != 2 && filtroKardexInicial.isNotBlank()) filtroKardexInicial = ""
        onTabChanged(selectedTabIndex)
        // Analítica (3) mira el MES completo: el historial por
        // fecha se pide la primera vez que se abre esa pestaña y no
        // antes (F11: quien solo mira precios o lotes no paga esas lecturas).
        // Se repite si cambia el producto, porque el mes del anterior se apagó.
        if (selectedTabIndex in PESTANAS_CON_VENTANA_MENSUAL) onNecesitaHistorialVentana()
    }

    val stockDisponible = remember(p.lotes) { p.stockDisponibleUnidades }
    val totalStock = stockDisponible
    val stockMinimo = p.stockMinimoBase
    val isLowStock = stockDisponible <= stockMinimo && stockMinimo > 0
    val isAgotado = stockDisponible <= 0

    val valorTotalInventario = remember(p.lotes) {
        if (p.lotes.isNotEmpty()) {
            p.lotes.values.sumOf { lote ->
                val costoLote = CostoRealLote.costoUnitario(lote)
                (lote.cantidad + lote.cantidadBloqueada) * costoLote
            }
        } else {
            0.0
        }
    }

    val nearestExpiryLote = remember(p.lotes) {
        p.lotes.values.minByOrNull { ProductDetailMapper.diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE }
    }
    val diasVencimiento = nearestExpiryLote?.let { ProductDetailMapper.diasHastaVencer(it.vencimiento) }

    val lotesActivos = remember(p.lotes) { p.lotes.values.count { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 } }
    var borradorPrecios by remember(p.indice) { mutableStateOf<List<com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto>?>(null) }
    var mostrarConfirmacionSalidaConCambios by remember { mutableStateOf(false) }

    val hayCambiosPreciosPendientes = remember(borradorPrecios, p.presentaciones) {
        val b = borradorPrecios
        b != null && !com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.sonListasPresentacionesIdenticas(b, p.presentaciones)
    }

    val solicitarCierre = {
        if (hayCambiosPreciosPendientes) {
            mostrarConfirmacionSalidaConCambios = true
        } else {
            onClose()
        }
    }

    BackHandler(enabled = hayCambiosPreciosPendientes) {
        solicitarCierre()
    }

    val tabs = listOf(
        "Lotes y Stock" to "$lotesActivos",
        "Precios y Presentaciones" to "${p.presentaciones.size}",
        "Kardex y Mermas" to if (movements.isNotEmpty()) "${movements.size}" else null,
        "Analítica de Demanda" to null,
        "Ficha y Configuración" to null
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        // ── 1. CABECERA LIMPIA Y ESBELTA ESTILO APPLE (SIN TEXTO INVENTARIO NI AMONTONAMIENTO) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp) // Altura esbelta
                .background(EstiloApple.fondoAgrupado)
                .padding(horizontal = 20.dp), // Padding reducido
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Izquierda: Botón Volver (solo chevron) + Identidad del Medicamento + Estado
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = solicitarCierre,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = p.nombre.ifBlank { "Sin nombre" },
                        style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    when {
                        isAgotado -> EnterpriseStatusPill("Agotado", EstiloApple.rojo)
                        isLowStock -> EnterpriseStatusPill("Bajo stock · ${stockDisponible.toInt()} disp.", EstiloApple.ambar)
                        else -> EnterpriseStatusPill("${stockDisponible.toInt()} disponibles", EstiloApple.verde)
                    }
                }
            }

            // Derecha: Acción de Edición de Ficha
            BotonPastilla(
                texto = "Editar ficha",
                onClick = onEdit,
                icono = Icons.Default.Edit
            )
        }

        // ── BANNER ACCIONABLE DE ETIQUETAS PENDIENTES POR CAMBIO DE PRECIOS ──
        if (p.etiquetaPendienteReimpresion && p.etiquetaPendienteDetalle.isNotBlank()) {
            Surface(
                color = FDColors.SurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.5.dp, FDColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalOffer,
                            contentDescription = null,
                            tint = FDColors.Primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Etiquetas pendientes de reimpresión",
                                style = FDType.Caption.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = FDColors.TextSecondary,
                                    letterSpacing = 0.2.sp
                                )
                            )
                            Text(
                                text = p.etiquetaPendienteDetalle,
                                style = FDType.Body.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FDColors.TextPrimary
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
                            texto = "Ver Panel",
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
                                            is ImpresionEtiquetas.Resultado.Ok -> onMarcarEtiquetaImpresa()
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
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EstiloApple.acento,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (imprimiendoPendientes) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Print, null, modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = if (!tieneImpresoraAsignada) "Sin impresora"
                                    else if (pedidosPendientes.size > 1) "Imprimir (${pedidosPendientes.size})"
                                    else "Imprimir",
                                    style = FDType.Caption.copy(fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)

        // ── 2. NAVEGACIÓN ADAPTABLE (CONTENEDOR PADRE DE PESTAÑAS) ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            BarraPestanasDetalleProducto(
                tabs = tabs,
                selectedTabIndex = selectedTabIndex,
                onTabSelected = { selectedTabIndex = it }
            )
        }

        HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)

        // ── 3. CONTENIDO PRINCIPAL ──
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
                // Cambio de pestaña con fundido corto: el contenido entra y sale
                // sin saltos, y se siente cuidado (premium) en tablet.
                AnimatedContent(
                    targetState = selectedTabIndex,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
                    },
                    label = "TransicionPestanaDetalle"
                ) { indicePestana ->
                    when (indicePestana) {
                        0 -> ModuloLotesYStock(
                            p = p,
                            totalStock = totalStock,
                            stockMinimo = stockMinimo,
                            valorTotalInventario = valorTotalInventario,
                            nearestExpiryLote = nearestExpiryLote,
                            diasVencimiento = diasVencimiento,
                            isPrivileged = isPrivileged,
                            operacionesEnCurso = operacionesEnCurso,
                            movements = movements,
                            onVerKardexDelLote = { numero ->
                                filtroKardexInicial = numero
                                selectedTabIndex = 2
                            },
                            onRegistrarEntrada = onRegistrarEntrada,
                            onRegistrarSalida = onRegistrarSalida,
                            onAjustarStock = onAjustarStock,
                            onVerLote = onVerLote,
                            onDefinirPrioridad = onDefinirPrioridad,
                            onCambiarBloqueo = onCambiarBloqueo,
                            onAnularIngreso = onAnularIngreso,
                            onCorregirVencimiento = onCorregirVencimiento
                        )
                        1 -> ModuloPreciosYFraccionamiento(
                            product = p,
                            precioCosto = CostoRealLote.calcularCostoReferenciaProducto(p.lotes.values).let { if (it > 0.0) it else if (p.lotes.isEmpty()) p.precioCompra else 0.0 },
                            isPrivileged = true, // Edición habilitada para todos según instrucción
                            onGuardarPrecios = onGuardarPrecios,
                            guardandoEnCurso = guardandoPreciosEnCurso,
                            borradorExterno = borradorPrecios,
                            onBorradorChanged = { borradorPrecios = it }
                        )
                        2 -> ModuloKardexYAuditoria(
                            movements = movements,
                            p = p,
                            busquedaInicial = filtroKardexInicial,
                            movimientosCargando = movimientosCargando,
                            kardexError = kardexError,
                            onReintentarKardex = onReintentarKardex,
                            hayMasMovimientos = hayMasMovimientos,
                            cargandoMasMovimientos = kardexCargandoMas,
                            onCargarMasMovimientos = onCargarMasKardex
                        )
                        3 -> ModuloAnaliticaYPrediccion(
                            product = p,
                            movements = movimientosVentana,
                            movimientosCargando = ventanaCargando,
                            periodoTruncado = ventanaTruncada,
                            errorLectura = ventanaError,
                            onReintentar = onReintentarVentana
                        )
                        4 -> ModuloConfiguracionPrincipal(
                            product = p,
                            movements = movements,
                            ubicacionesDisponibles = ubicacionesDisponibles,
                            onGuardarConfiguracion = onGuardarConfiguracion,
                            onGenerarCodigoUnico = onGenerarCodigoUnico,
                            onVerificarDuplicadoCodigo = onVerificarDuplicadoCodigo,
                            onMarcarEtiquetaImpresa = onMarcarEtiquetaImpresa,
                            isPrivileged = isPrivileged,
                            onEliminarProducto = { motivo, cb -> onEliminarProducto(p, motivo, cb) },
                            onEliminadoExito = onEliminadoExito
                        )
                    }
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
            icono = Icons.Outlined.WarningAmber,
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
@Composable
private fun BarraPestanasDetalleProducto(
    tabs: List<Pair<String, String?>>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val (title, count) = tab
                val isSelected = selectedTabIndex == index

                // Segmentado de iOS: pista gris con el segmento elegido en blanco / tarjeta.
                val fondoPestana = if (isSelected) EstiloApple.fondoTarjeta else Color.Transparent
                val colorTexto = if (isSelected) FDColors.TextPrimary else FDColors.TextSecondary

                Surface(
                    color = fondoPestana,
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .bounceClick()
                        .clickable { onTabSelected(index) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = title,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = colorTexto
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (count != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) EstiloApple.acento.copy(alpha = 0.12f)
                                        else FDColors.TextTertiary.copy(alpha = 0.12f)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = count,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) EstiloApple.acento else FDColors.TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
