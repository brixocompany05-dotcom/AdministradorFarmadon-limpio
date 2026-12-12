package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.OpcionResolucionRetencion
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.ReglasSalidaMuestra
import com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PreviewRetiroLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.OperacionesEnCurso
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraAccionLoteApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion.PanelCambiarProveedorLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion.PanelCorregirCostoLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion.PanelRetenerUnidades
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion.PanelRetirarLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion.TarjetaGestionAnulacion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion.TarjetaGestionVencimiento
import kotlinx.coroutines.launch

/**
 * Pantallas internas del inspector de lote.
 *
 * La operación se abre DENTRO del panel (misma ventana, sin tapar la tabla):
 * la persona conserva el contexto del lote que está mirando y vuelve con un
 * solo toque. Es el patrón de navegación por columnas de iPadOS.
 */
internal enum class VistaInspectorLote {
    /** Ficha del lote con sus acciones. */
    DETALLE,

    /** Cuadre del conteo físico del lote. */
    AJUSTAR,

    /** Salida o baja física del lote. */
    SALIDA,

    /** Retención de unidades en cuarentena. */
    CUARENTENA,

    /** Resolución de unidades retenidas en cuarentena. */
    RESOLVER_RETENCION,

    /** Retiro del lote para toda la farmacia. */
    RETIRO,

    /** Corrección del costo unitario del lote en su propio panel. */
    COSTO,

    /** Asignación o cambio del proveedor del lote en su propio panel. */
    PROVEEDOR,

    /** Anulación del ingreso del lote en su propio panel. */
    ANULAR
}

/**
 * Inspector Lateral Deslizable de Gestión de Lote (Estilo macOS / iPadOS Pro).
 *
 * Sigue 100% el diseño Apple Inset Grouped aprobado en el mockup:
 * - Cabecera ejecutiva con tipografía San Francisco y botón circular de cierre.
 * - Métricas resumidas de stock (Apto para venta vs En cuarentena).
 * - Grupo 1: Dispensación en Mostrador con segmented control nativo Apple.
 * - Grupo 2: Control Sanitario y Cuarentena con filas limpias y acciones por pastilla.
 * - Grupo 3: Trazabilidad y Fechas (Vencimiento, Proveedor, Factura).
 * - Acción Inferior: Zona de anulación administrativa sobria y sin ruido.
 */
@Composable
internal fun InspectorGestionLote(
    lote: LoteProducto,
    p: MoldeProductos,
    movements: List<com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario> = emptyList(),
    loteEnUso: LoteProducto?,
    isPrivileged: Boolean,
    operacionesEnCurso: OperacionesEnCurso = OperacionesEnCurso(),
    onDefinirPrioridad: (String?, (Result<Unit>) -> Unit) -> Unit,
    prioridadEnCurso: Boolean = false,
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit,
    onAnularIngreso: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit,
    onCorregirVencimiento: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit,
    onCorregirCosto: (LoteProducto, Double, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onCorregirProveedor: (LoteProducto, String, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onGuardarObservaciones: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    proveedoresDisponibles: List<com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor> = emptyList(),
    cargandoProveedores: Boolean = false,
    onNecesitaProveedores: () -> Unit = {},
    onEntregarMuestra: (LoteProducto, Double, String, String, (Result<Unit>) -> Unit) -> Unit,
    onDevolverProveedor: (LoteProducto, Double, String, String, String, String, (Result<Unit>) -> Unit) -> Unit,
    onDarDeBaja: (LoteProducto, Double, String, (Result<Unit>) -> Unit) -> Unit,
    onVerKardexDelLote: (String) -> Unit = {},
    onAjustarStock: (LoteProducto) -> Unit,
    onRegistrarSalida: (LoteProducto?) -> Unit = {},
    onPrevisualizarRetiroLote: (LoteProducto) -> Unit = {},
    onMarcarRetiroLote: (LoteProducto, String, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onLiberarRetiroLote: (LoteProducto, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    previewRetiroLote: PreviewRetiroLote? = null,
    cargandoPreviewRetiro: Boolean = false,
    errorPreviewRetiro: String? = null,
    procesandoRetiroLote: Boolean = false,
    errorRetiroLote: String? = null,
    mostrarAlcanceMultisede: Boolean = false,
    vista: VistaInspectorLote = VistaInspectorLote.DETALLE,
    onVistaChange: (VistaInspectorLote) -> Unit = {},
    contenidoAjuste: (@Composable (LoteProducto, () -> Unit) -> Unit)? = null,
    contenidoSalida: (@Composable (LoteProducto, () -> Unit) -> Unit)? = null,
    onCerrar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val (_, empaquePlural) = resolverPerfilUnidad(p)
    val esPrioritario = remember(p.lotePrioritarioId, lote) {
        ProductDetailMapper.esLotePrioritario(lote, p.lotePrioritarioId)
    }
    // La prioridad de venta solo tiene sentido sobre un lote que la caja puede
    // entregar. Una muestra o un lote sin costo se explica, no se ofrece como botón.
    val esVendible = remember(lote, p.precioCompra) {
        VendibilidadLote.esVendible(lote, p.precioCompra)
    }
    // FEFO natural: el lote vendible que vence primero. Si una prioridad manual
    // lo desplaza, el inspector lo avisa y ofrece corregirlo en el sitio.
    val loteFefoNatural = remember(p.lotes, p.precioCompra) {
        ProductDetailMapper.resolverLoteEnConsumo(
            lotes = p.lotes.values,
            prioridadId = "",
            fefoAutomatico = true,
            precioCompraReferencia = p.precioCompra
        )
    }
    val esFefoNatural = loteFefoNatural != null && lote == loteFefoNatural
    val fefoDesplazado = esFefoNatural && loteEnUso != null && lote != loteEnUso

    var errorPrioridad by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(lote.claveIdentidad) {
        errorPrioridad = null
    }

    // Estado local de la entrega de muestra
    var mostrarEntregaMuestra by remember(lote.numero) { mutableStateOf(false) }
    var procesandoMuestra by remember { mutableStateOf(false) }
    var errorMuestra by remember { mutableStateOf<String?>(null) }

    // Estado local de la resolución de retención
    var mostrarResolverRetencion by remember(lote.numero) { mutableStateOf(false) }
    var procesandoResolucion by remember { mutableStateOf(false) }
    var errorResolucion by remember { mutableStateOf<String?>(null) }

    // Estado local para el panel propio de retención
    var procesandoCuarentena by remember { mutableStateOf(false) }
    var errorCuarentena by remember { mutableStateOf<String?>(null) }
    var exitoCuarentena by remember(lote.claveIdentidad) { mutableStateOf(false) }
    var exitoResolucion by remember(lote.claveIdentidad) { mutableStateOf(false) }
    var exitoRetiro by remember(lote.claveIdentidad) { mutableStateOf(false) }
    var exitoLiberacionRetiro by remember(lote.claveIdentidad) { mutableStateOf(false) }

    // Estado local para corrección de vencimiento
    var editandoVencimiento by remember { mutableStateOf(false) }
    var procesandoVencimiento by remember { mutableStateOf(false) }
    var errorVencimiento by remember { mutableStateOf<String?>(null) }

    // Al abrir el retiro, se revisan las sedes que tienen el lote (incluso si ya
    // figura retirado, para contar con sedes, clientes afectados y respaldo).
    LaunchedEffect(vista, lote.claveIdentidad) {
        if (vista == VistaInspectorLote.RETIRO) {
            onPrevisualizarRetiroLote(lote)
        } else if (vista == VistaInspectorLote.PROVEEDOR) {
            onNecesitaProveedores()
        }
    }

    // Última vista lateral abierta: al cerrar, la animación de salida sigue
    // mostrando este panel aunque la vista ya volvió a DETALLE.
    var vistaLateralRecordada by remember { mutableStateOf(VistaInspectorLote.COSTO) }
    LaunchedEffect(vista) {
        if (vista != VistaInspectorLote.DETALLE) {
            vistaLateralRecordada = vista
        }
    }

    // Estado local para anulación
    var confirmandoAnulacion by remember { mutableStateOf(false) }
    var motivoAnulacionStr by remember { mutableStateOf("") }
    var procesandoAnulacion by remember { mutableStateOf(false) }
    var errorAnulacion by remember { mutableStateOf<String?>(null) }

    var tabActiva by remember(lote.claveIdentidad) { mutableStateOf(TabConfiguracionLote.ACCIONES) }

    val definirPrioridadClick: () -> Unit = {
        errorPrioridad = null
        val nuevoId = lote.loteId.ifBlank { lote.numero }
        onDefinirPrioridad(nuevoId) { resultado ->
            if (resultado.isFailure) {
                errorPrioridad = resultado.exceptionOrNull()?.message
                    ?: "No se pudo cambiar la prioridad."
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!prioridadEnCurso) onCerrar() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !prioridadEnCurso,
            dismissOnClickOutside = false
        )
    ) {
        ContenedorVentanaConTecladoViora {
            Surface(
                color = EstiloApple.fondoAgrupado,
                modifier = modifier.fillMaxSize()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) {
                        BarraSuperiorConfiguracionLote(
                            lote = lote,
                            producto = p,
                            tabActiva = tabActiva,
                            onTabChange = { tabActiva = it },
                            isPrivileged = isPrivileged,
                            esVendible = esVendible,
                            esFefoNatural = esFefoNatural,
                            esPrioritario = esPrioritario,
                            fefoDesplazado = fefoDesplazado,
                            prioridadEnCurso = prioridadEnCurso,
                            onDefinirPrioridad = definirPrioridadClick,
                            onCerrar = onCerrar,
                            ocultarEstadoDerecha = vista != VistaInspectorLote.DETALLE
                        )

                        if (errorPrioridad != null) {
                            Surface(
                                color = EstiloApple.rojo.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = errorPrioridad.orEmpty(),
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                    color = EstiloApple.rojo,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Cuerpo principal: 33% resumen vivo / 67% pestañas
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            AnimatedVisibility(
                                visible = vista == VistaInspectorLote.DETALLE,
                                enter = expandHorizontally(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                                    fadeIn(animationSpec = tween(180)),
                                exit = shrinkHorizontally(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                                    fadeOut(animationSpec = tween(120)),
                                modifier = Modifier.weight(0.33f)
                            ) {
                                TarjetaResumenVivoLote(
                                    lote = lote,
                                    producto = p,
                                    isPrivileged = isPrivileged,
                                    onEditarVencimiento = {
                                        tabActiva = TabConfiguracionLote.INFO
                                        editandoVencimiento = true
                                    },
                                    onVerTodosLosLotes = onCerrar,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(0.67f)
                                    .fillMaxHeight()
                            ) {
                                when (tabActiva) {
                                    TabConfiguracionLote.ACCIONES -> PanelAccionesLote(
                                        lote = lote,
                                        producto = p,
                                        isPrivileged = isPrivileged,
                                        onAjusteConteo = {
                                            if (contenidoAjuste != null) {
                                                onVistaChange(VistaInspectorLote.AJUSTAR)
                                            } else {
                                                onAjustarStock(lote)
                                            }
                                        },
                                        onSacarStock = {
                                            if (contenidoSalida != null) {
                                                onVistaChange(VistaInspectorLote.SALIDA)
                                            } else {
                                                onRegistrarSalida(lote)
                                            }
                                        },
                                        onEntregarMuestra = {
                                            errorMuestra = null
                                            mostrarEntregaMuestra = true
                                        },
                                        onRetenerUnidades = {
                                            onVistaChange(VistaInspectorLote.CUARENTENA)
                                        },
                                        onResolverRetencion = {
                                            errorResolucion = null
                                            exitoResolucion = false
                                            onVistaChange(VistaInspectorLote.RESOLVER_RETENCION)
                                        },
                                        onRetirarOReactivar = {
                                            onVistaChange(VistaInspectorLote.RETIRO)
                                        }
                                    )

                                    TabConfiguracionLote.INFO -> PanelInformacionLote(
                                        lote = lote,
                                        producto = p,
                                        empaquePlural = empaquePlural,
                                        isPrivileged = isPrivileged,
                                        operacionesEnCurso = operacionesEnCurso,
                                        editandoVencimiento = editandoVencimiento,
                                        procesandoVencimiento = procesandoVencimiento,
                                        errorVencimiento = errorVencimiento,
                                        onIniciarEdicionVencimiento = { editandoVencimiento = true },
                                        onCancelarEdicionVencimiento = {
                                            editandoVencimiento = false
                                            errorVencimiento = null
                                        },
                                        onConfirmarVencimiento = { nuevaFecha, motivo ->
                                            procesandoVencimiento = true
                                            errorVencimiento = null
                                            onCorregirVencimiento(lote, nuevaFecha, motivo) { res ->
                                                procesandoVencimiento = false
                                                if (res.isSuccess) {
                                                    editandoVencimiento = false
                                                } else {
                                                    errorVencimiento = res.exceptionOrNull()?.message
                                                        ?: "Error al actualizar vencimiento"
                                                }
                                            }
                                        },
                                        onGuardarObservaciones = onGuardarObservaciones,
                                        onAbrirCorreccionCosto = { onVistaChange(VistaInspectorLote.COSTO) },
                                        onAbrirCambioProveedor = { onVistaChange(VistaInspectorLote.PROVEEDOR) },
                                        onAbrirAnulacion = {
                                            confirmandoAnulacion = true
                                            onVistaChange(VistaInspectorLote.ANULAR)
                                        },
                                        onRetenerMas = {
                                            onVistaChange(VistaInspectorLote.CUARENTENA)
                                        }
                                    )

                                    TabConfiguracionLote.MOVIMIENTOS -> {
                                        val movimientosLote = remember(lote.loteId, lote.numero, movements) {
                                            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.HistorialLoteMapper
                                                .extraerHistorialLote(lote, movements)
                                        }
                                        InspectorHistorialLote(
                                            lote = lote,
                                            p = p,
                                            movimientosLote = movimientosLote,
                                            onVerKardexGeneral = { onVerKardexDelLote(lote.numero) },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Panel lateral acoplado: empuja el contenido al abrir
                    // (ocupa su propio espacio al lado, nunca va por encima).
                    AnimatedVisibility(
                        visible = vista != VistaInspectorLote.DETALLE,
                        enter = expandHorizontally(animationSpec = tween(260, easing = FastOutSlowInEasing)) +
                            fadeIn(animationSpec = tween(180)),
                        exit = shrinkHorizontally(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                            fadeOut(animationSpec = tween(120)),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Row(modifier = Modifier.fillMaxHeight()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(0.5.dp)
                                    .background(EstiloApple.bordeTarjeta)
                            )
                            Surface(
                                color = EstiloApple.fondoAgrupado,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = 420.dp)
                                    .fillMaxWidth(0.94f)
                            ) {
                                when (vistaLateralRecordada) {
                                    VistaInspectorLote.AJUSTAR ->
                                        contenidoAjuste?.invoke(lote) { onVistaChange(VistaInspectorLote.DETALLE) }
                                    VistaInspectorLote.SALIDA ->
                                        contenidoSalida?.invoke(lote) { onVistaChange(VistaInspectorLote.DETALLE) }
                                    VistaInspectorLote.CUARENTENA ->
                                        PanelRetenerUnidades(
                                            producto = p,
                                            lote = lote,
                                            procesando = procesandoCuarentena,
                                            error = errorCuarentena,
                                            exito = exitoCuarentena,
                                            onVolver = {
                                                exitoCuarentena = false
                                                onVistaChange(VistaInspectorLote.DETALLE)
                                            },
                                            onAnimacionExitoTerminada = {
                                                exitoCuarentena = false
                                                onVistaChange(VistaInspectorLote.DETALLE)
                                            },
                                            onConfirmar = { cantidad, motivo ->
                                                procesandoCuarentena = true
                                                errorCuarentena = null
                                                onCambiarBloqueo(lote, true, cantidad, motivo) { res ->
                                                    procesandoCuarentena = false
                                                    if (res.isSuccess) {
                                                        exitoCuarentena = true
                                                    } else {
                                                        errorCuarentena = res.exceptionOrNull()?.message
                                                            ?: "No se pudo retener las unidades."
                                                    }
                                                }
                                            }
                                        )
                                    VistaInspectorLote.RESOLVER_RETENCION ->
                                        PanelResolverRetencion(
                                            producto = p,
                                            lote = lote,
                                            procesando = procesandoResolucion,
                                            error = errorResolucion,
                                            exito = exitoResolucion,
                                            onCerrar = {
                                                exitoResolucion = false
                                                onVistaChange(VistaInspectorLote.DETALLE)
                                            },
                                            onAnimacionExitoTerminada = {
                                                exitoResolucion = false
                                                onVistaChange(VistaInspectorLote.DETALLE)
                                            },
                                            puedeDevolverProveedor = (
                                                lote.proveedorId.isNotBlank() ||
                                                    (lote.proveedorNombre.isNotBlank() &&
                                                        !lote.proveedorNombre.trim().equals("Sin Proveedor", ignoreCase = true) &&
                                                        !lote.proveedorNombre.trim().equals("Sin especificar", ignoreCase = true))
                                                ) || ProductoParser.esFacturaFormal(lote.nroFactura),
                                            onResolver = { opcion, cantidadElegida, guia, notaCredito, motivo, compensacion ->
                                                procesandoResolucion = true
                                                errorResolucion = null
                                                val terminar: (Result<Unit>) -> Unit = { res ->
                                                    procesandoResolucion = false
                                                    if (res.isSuccess) {
                                                        exitoResolucion = true
                                                    } else {
                                                        errorResolucion = res.exceptionOrNull()?.message
                                                            ?: "No se pudo resolver la retención."
                                                    }
                                                }
                                                when (opcion) {
                                                    OpcionResolucionRetencion.LIBERAR -> onCambiarBloqueo(
                                                        lote,
                                                        false,
                                                        cantidadElegida,
                                                        "Liberación tras revisión",
                                                        terminar
                                                    )
                                                    OpcionResolucionRetencion.DEVOLVER_PROVEEDOR -> onDevolverProveedor(
                                                        lote,
                                                        cantidadElegida,
                                                        guia,
                                                        notaCredito,
                                                        motivo,
                                                        compensacion.clave,
                                                        terminar
                                                    )
                                                    OpcionResolucionRetencion.DAR_DE_BAJA -> onDarDeBaja(
                                                        lote,
                                                        cantidadElegida,
                                                        motivo,
                                                        terminar
                                                    )
                                                    OpcionResolucionRetencion.DEVOLVER_LABORATORIO -> onEntregarMuestra(
                                                        lote,
                                                        cantidadElegida,
                                                        ReglasSalidaMuestra.DEVOLUCION_PROVEEDOR,
                                                        "",
                                                        terminar
                                                    )
                                                    OpcionResolucionRetencion.DESCARTAR_MUESTRA -> onEntregarMuestra(
                                                        lote,
                                                        cantidadElegida,
                                                        ReglasSalidaMuestra.DESCARTE,
                                                        "",
                                                        terminar
                                                    )
                                                }
                                            }
                                        )
                                    VistaInspectorLote.RETIRO ->
                                        PanelRetirarLote(
                                            producto = p,
                                            lote = lote,
                                            isPrivileged = isPrivileged,
                                            preview = previewRetiroLote,
                                            cargandoPreview = cargandoPreviewRetiro,
                                            errorPreview = errorPreviewRetiro,
                                            procesando = procesandoRetiroLote,
                                            error = errorRetiroLote,
                                            mostrarAlcanceMultisede = mostrarAlcanceMultisede,
                                            exito = exitoRetiro,
                                            exitoLiberacion = exitoLiberacionRetiro,
                                            onVolver = {
                                                exitoRetiro = false
                                                exitoLiberacionRetiro = false
                                                onVistaChange(VistaInspectorLote.DETALLE)
                                            },
                                            onAnimacionExitoTerminada = {
                                                exitoRetiro = false
                                                exitoLiberacionRetiro = false
                                                onVistaChange(VistaInspectorLote.DETALLE)
                                            },
                                            onReintentarPreview = { onPrevisualizarRetiroLote(lote) },
                                            onConfirmar = { motivo, fuente ->
                                                onMarcarRetiroLote(lote, motivo, fuente) { res ->
                                                    if (res.isSuccess) exitoRetiro = true
                                                }
                                            },
                                            onLiberar = { motivo ->
                                                onLiberarRetiroLote(lote, motivo) { res ->
                                                    if (res.isSuccess) exitoLiberacionRetiro = true
                                                }
                                            },
                                            onIrADevolucionOBaja = {
                                                exitoRetiro = false
                                                exitoLiberacionRetiro = false
                                                onVistaChange(VistaInspectorLote.RESOLVER_RETENCION)
                                            }
                                        )
                                    VistaInspectorLote.COSTO -> PanelCorregirCostoLote(
                                        producto = p,
                                        lote = lote,
                                        procesando = operacionesEnCurso.correccionCosto,
                                        onVolver = { onVistaChange(VistaInspectorLote.DETALLE) },
                                        onConfirmar = { nuevoCosto, motivo, alTerminar ->
                                            onCorregirCosto(lote, nuevoCosto, motivo, alTerminar)
                                        }
                                    )
                                    VistaInspectorLote.PROVEEDOR -> PanelCambiarProveedorLote(
                                        producto = p,
                                        lote = lote,
                                        proveedores = proveedoresDisponibles,
                                        cargando = cargandoProveedores,
                                        procesando = operacionesEnCurso.correccionProveedor,
                                        onVolver = { onVistaChange(VistaInspectorLote.DETALLE) },
                                        onElegir = { proveedor, alTerminar ->
                                            onCorregirProveedor(
                                                lote,
                                                proveedor.id,
                                                proveedor.nombre,
                                                "Proveedor asignado desde la ficha del lote",
                                                alTerminar
                                            )
                                        }
                                    )
                                    VistaInspectorLote.ANULAR -> {
                                        val subtituloAnular = buildString {
                                            append(p.nombre)
                                            append(" · Lote ")
                                            append(lote.numero.ifBlank { "sin número" })
                                        }
                                        val volverAlDetalle = {
                                            confirmandoAnulacion = false
                                            motivoAnulacionStr = ""
                                            errorAnulacion = null
                                            onVistaChange(VistaInspectorLote.DETALLE)
                                        }
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            CabeceraAccionLoteApple(
                                                titulo = "Anular ingreso",
                                                subtitulo = subtituloAnular,
                                                procesando = procesandoAnulacion || operacionesEnCurso.anular,
                                                onVolver = volverAlDetalle
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 20.dp, vertical = 16.dp)
                                            ) {
                                                TarjetaGestionAnulacion(
                                                    lote = lote,
                                                    producto = p,
                                                    empaqueStr = empaquePlural,
                                                    confirmando = true,
                                                    motivo = motivoAnulacionStr,
                                                    onMotivoChange = { motivoAnulacionStr = it },
                                                    procesando = procesandoAnulacion || operacionesEnCurso.anular,
                                                    error = errorAnulacion,
                                                    onIniciarConfirmacion = {},
                                                    onCancelar = volverAlDetalle,
                                                    onConfirmar = {
                                                        if (motivoAnulacionStr.trim().length < 5) {
                                                            errorAnulacion = "El motivo de anulación debe tener al menos 5 letras."
                                                        } else {
                                                            procesandoAnulacion = true
                                                            errorAnulacion = null
                                                            onAnularIngreso(lote, motivoAnulacionStr.trim()) { res ->
                                                                procesandoAnulacion = false
                                                                if (res.isSuccess) {
                                                                    volverAlDetalle()
                                                                } else {
                                                                    errorAnulacion = res.exceptionOrNull()?.message
                                                                        ?: "Error al anular ingreso"
                                                                }
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }

    // Paneles modales de entrega de muestra y resolución de retención
    if (mostrarEntregaMuestra) {
                PanelEntregaMuestra(
                    producto = p,
                    lote = lote,
                    procesando = procesandoMuestra,
                    error = errorMuestra,
                    onCerrar = { if (!procesandoMuestra) mostrarEntregaMuestra = false },
                    onEntregar = { cantidad, destino, destinatario ->
                        procesandoMuestra = true
                        errorMuestra = null
                        onEntregarMuestra(lote, cantidad, destino, destinatario) { res ->
                            procesandoMuestra = false
                            if (res.isSuccess) {
                                mostrarEntregaMuestra = false
                            } else {
                                errorMuestra = res.exceptionOrNull()?.message
                                    ?: "No se pudo registrar la entrega de la muestra."
                            }
                        }
                    }
                )
            }
        }

/**
 * Contenedor de Grupo Inset estilo Apple (Ajustes de iPadOS / macOS).
 */
@Composable
private fun AppleGroup(
    header: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = header,
            style = EstiloApple.tituloColumna.copy(fontSize = 11.sp, color = EstiloApple.textoMuted),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )
        Surface(
            color = EstiloApple.fondoSubbloque,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                content = content
            )
        }
    }
}

/**
 * Fila Inset estilo Apple con título, subtítulo opcional y elemento de control a la derecha.
 */
@Composable
private fun AppleRow(
    title: String,
    subtitle: String? = null,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
        trailing()
    }
}

/**
 * Motivo corto y sobrio de por qué un ingreso no se puede anular.
 *
 * @param texto Causa visible en una línea.
 */
@Composable
private fun MotivoAnulacionCompacto(texto: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = EstiloApple.textoMuted,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = texto,
            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
            color = EstiloApple.textoMuted,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Aviso persistente cuando el lote que vence primero fue desplazado por una
 * prioridad manual. La persona decide si mantiene su elección o pone este lote
 * primero; el sistema no revierte nada por su cuenta.
 *
 * @param procesando Verdadero mientras se guarda la corrección.
 * @param onPonerPrimero Pone este lote como primero en caja.
 */
@Composable
private fun TarjetaAvisoPrioridadFefo(
    procesando: Boolean,
    onPonerPrimero: () -> Unit
) {
    Surface(
        color = EstiloApple.rojo.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = EstiloApple.rojo,
                modifier = Modifier.size(18.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Este lote vence primero",
                    style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Pero no está saliendo primero en caja. Corrige la prioridad para no dejar vencer este stock.",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
                BotonPastilla(
                    texto = "Poner este lote primero",
                    onClick = onPonerPrimero,
                    habilitado = !procesando,
                    cargando = procesando
                )
            }
        }
    }
}
