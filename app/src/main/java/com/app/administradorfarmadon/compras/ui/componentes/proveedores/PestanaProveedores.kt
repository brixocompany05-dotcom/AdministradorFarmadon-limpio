package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import compose.icons.FeatherIcons
import compose.icons.feathericons.WifiOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ALTURA_DOCK_VIORA_DP
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Pestaña Proveedores bajo estética Apple Editorial / iPadOS 11" (`12-cerebro-diseno` §R31 & §R32):
 * Alterna con claridad entre:
 * - **Vista 2 (Directorio):** métricas globales, filtros subrayados, buscador y tabla espaciosa
 *   en [PanelDirectorioProveedores].
 * - **Vista 1 (Ficha del proveedor):** cabecera ejecutiva con `"← Proveedores"`, métricas
 *   individuales y pestañas internas en [PanelDetalleProveedor].
 * - **Sheet iPadOS (Nuevo / Editar):** anclado en la mitad superior (`maxWidth = 760.dp`, barra de
 *   acción `Cancelar | Título | Guardar` arriba) sobre [TecladoVioraOverlayProveedor] (`268.dp`).
 */
@Composable
fun PestanaProveedores(
    mostrarFormulario: Boolean = false,
    proveedorEditando: Proveedor? = null,
    guardandoProveedor: Boolean = false,
    errorGuardadoProveedor: String? = null,
    paisIso: String = "",
    sucursalNombre: String = "",
    mostrarSedesCompartidas: Boolean = false,
    onConsultarDocumento: ((tipo: String, numero: String, onResultado: (nombre: String?, direccion: String?) -> Unit) -> Unit)? = null,
    /** Búsqueda del RUC en el padrón con resultado completo (alta guiada por RUC). */
    onBuscarRuc: ((numero: String, onResultado: (com.app.administradorfarmadon.compartido.datos.ResultadoConsultaDoc) -> Unit) -> Unit)? = null,
    onGuardarProveedor: (
        nombre: String,
        idFiscal: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onCerrarFormulario: () -> Unit = {},
    proveedores: List<Proveedor>,
    todosLosProveedores: List<Proveedor> = proveedores,
    proveedorSeleccionado: Proveedor?,
    deudaPendiente: Double = 0.0,
    facturasPendientesCount: Int = 0,
    productosDelProveedor: List<PharmProduct>,
    todosLosProductos: List<PharmProduct> = emptyList(),
    facturasTodas: List<FacturaCompra> = emptyList(),
    pedidosAbiertos: List<PedidoCompra> = emptyList(),
    eliminandoProveedor: Boolean = false,
    procesandoSaldoAFavor: Boolean = false,
    onSeleccionarProveedor: (String) -> Unit,
    onCrearProveedor: () -> Unit,
    onEditarProveedor: (Proveedor) -> Unit,
    onNuevoPedido: ((Proveedor) -> Unit)? = null,
    onDarDeBajaProveedor: (Proveedor, Proveedor?, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, _, _ -> },
    onReactivarProveedor: (Proveedor, (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    @Suppress("UNUSED_PARAMETER") onAvisoContexto: (String) -> Unit = {},
    onVincularProducto: (PharmProduct, Proveedor, Int, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onDesvincularProducto: (PharmProduct, ((Result<Unit>) -> Unit)?) -> Unit = { _, _ -> },
    onDeclararSaldoPerdido: (Double, String, List<ComandoOperacionCompras.ConsumoCreditoNota>, (Result<Unit>) -> Unit) -> Unit,
    facturasProveedor: List<FacturaCompra> = emptyList(),
    onAplicarCreditoFactura: (String, List<ComandoOperacionCompras.ConsumoCreditoNota>, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onRegistrarReembolso: (String, List<ComandoOperacionCompras.ConsumoCreditoNota>, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    /** Abre la factura de origen de un movimiento de saldo a favor desde la ficha del proveedor. */
    onAbrirFacturaOrigen: (String) -> Unit = {},
    /** Pestaña one-shot que la ficha debe abrir al regresar de una factura (p. ej. HISTORIAL). */
    subpestanaSolicitada: String? = null,
    /** Consume la pestaña solicitada para no forzarla en cada recomposición. */
    onSubpestanaSolicitadaConsumida: () -> Unit = {},
    listaState: LazyListState = LazyListState(),
    cargando: Boolean = false,
    errorEscucha: String? = null,
    simboloMoneda: String = "",
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()

    val focusManagerProv = LocalFocusManager.current
    val keyboardControllerProv = LocalSoftwareKeyboardController.current
    val densityProv = LocalDensity.current
    val isKeyboardVisibleProv = WindowInsets.ime.getBottom(densityProv) > 0
    val tecladoCompras = LocalVioraKeyboardController.current
    val tecladoVioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()

    LaunchedEffect(mostrarFormulario) {
        if (!mostrarFormulario) {
            tecladoCompras?.cerrar()
        }
    }

    var seccionArchivarAbierta by remember(proveedorSeleccionado?.id) { mutableStateOf(false) }
    var mostrarDialogoAsignar by remember { mutableStateOf(false) }
    var productoParaCambiar by remember { mutableStateOf<PharmProduct?>(null) }
    var guardandoCambioProveedor by remember { mutableStateOf(false) }
    var errorCambioProveedor by remember { mutableStateOf<String?>(null) }

    val otrosProveedoresActivos = remember(todosLosProveedores, proveedorSeleccionado?.id) {
        todosLosProveedores.filter { it.activo && it.id != (proveedorSeleccionado?.id ?: "") }
    }

    val nombresProveedoresPorId = remember(todosLosProveedores) {
        todosLosProveedores.associate { it.id to it.nombre }
    }

    val sesionTeclado = if (tecladoVioraHabilitado) tecladoCompras?.sesionActiva else null
    val tecladoVioraVisible = sesionTeclado != null

    val hayAlgoQueCerrarProv = isKeyboardVisibleProv ||
        tecladoVioraVisible ||
        mostrarFormulario ||
        seccionArchivarAbierta ||
        mostrarDialogoAsignar ||
        productoParaCambiar != null ||
        proveedorSeleccionado != null

    BackHandler(enabled = hayAlgoQueCerrarProv) {
        when {
            isKeyboardVisibleProv -> {
                keyboardControllerProv?.hide()
                focusManagerProv.clearFocus(force = true)
            }
            tecladoVioraVisible -> {
                tecladoCompras?.cerrar()
                focusManagerProv.clearFocus(force = true)
            }
            mostrarFormulario -> {
                if (!guardandoProveedor) onCerrarFormulario()
            }
            seccionArchivarAbierta -> {
                if (!eliminandoProveedor) seccionArchivarAbierta = false
            }
            mostrarDialogoAsignar -> {
                mostrarDialogoAsignar = false
            }
            productoParaCambiar != null -> {
                productoParaCambiar = null
            }
            proveedorSeleccionado != null -> {
                onSeleccionarProveedor("")
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            cargando && proveedores.isEmpty() && todosLosProveedores.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(EstiloApple.fondoAgrupado)
                        .padding(s.xxl),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cargando directorio de proveedores…",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }

            errorEscucha != null && proveedores.isEmpty() && todosLosProveedores.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(EstiloApple.fondoAgrupado)
                        .padding(s.xxl),
                    contentAlignment = Alignment.Center
                ) {
                    EstadoVacioApple(
                        icono = FeatherIcons.WifiOff,
                        titulo = "No se pudo cargar el directorio",
                        detalle = "Motivo real: $errorEscucha. Toca Reintentar en la barra superior para volver a intentarlo."
                    )
                }
            }

            proveedorSeleccionado != null -> {
                PanelDetalleProveedor(
                    proveedor = proveedorSeleccionado,
                    deudaPendiente = deudaPendiente,
                    productosDelProveedor = productosDelProveedor,
                    simboloMoneda = simboloMoneda,
                    errorEscucha = errorEscucha,
                    mostrarSedesCompartidas = mostrarSedesCompartidas,
                    otrosProveedoresActivos = otrosProveedoresActivos,
                    nombresProveedoresPorId = nombresProveedoresPorId,
                    pedidosAbiertos = pedidosAbiertos,
                    facturasPendientesCount = facturasPendientesCount,
                    eliminandoProveedor = eliminandoProveedor,
                    procesandoSaldoAFavor = procesandoSaldoAFavor,
                    archivarAbierto = seccionArchivarAbierta,
                    onEditarProveedor = onEditarProveedor,
                    onAlternarSeccionArchivar = {
                        if (!eliminandoProveedor) seccionArchivarAbierta = !seccionArchivarAbierta
                    },
                    onDarDeBajaProveedor = onDarDeBajaProveedor,
                    onReactivarProveedor = onReactivarProveedor,
                    onAbrirVincularProductos = { mostrarDialogoAsignar = true },
                    onSolicitarCambiarProducto = { productoParaCambiar = it },
                    onDesvincularProductoDirecto = { prod, onRes ->
                        onDesvincularProducto(prod, onRes)
                    },
                    onDeclararSaldoPerdido = { motivo, consumos, cb ->
                        val montoTotal = if (consumos.isNotEmpty()) {
                            consumos.sumOf { it.monto }
                        } else {
                            proveedorSeleccionado.saldoAFavor.coerceAtLeast(0.0)
                        }
                        onDeclararSaldoPerdido(montoTotal, motivo, consumos, cb)
                    },
                    facturasProveedor = facturasProveedor,
                    onAplicarCreditoFactura = onAplicarCreditoFactura,
                    onRegistrarReembolso = onRegistrarReembolso,
                    onAbrirFacturaOrigen = onAbrirFacturaOrigen,
                    pestanaSolicitada = subpestanaSolicitada,
                    onPestanaSolicitadaConsumida = onSubpestanaSolicitadaConsumida,
                    onNuevoPedido = onNuevoPedido,
                    mostrarVolver = true,
                    onCerrarSeleccion = {
                        tecladoCompras?.cerrar()
                        focusManagerProv.clearFocus(force = true)
                        onSeleccionarProveedor("")
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            else -> {
                PanelDirectorioProveedores(
                    proveedores = proveedores,
                    todosLosProductos = todosLosProductos,
                    todosLosProveedores = todosLosProveedores,
                    facturasTodas = facturasTodas,
                    sucursalNombre = sucursalNombre,
                    listaState = listaState,
                    onSeleccionarProveedor = { id ->
                        tecladoCompras?.cerrar()
                        focusManagerProv.clearFocus(force = true)
                        onSeleccionarProveedor(id)
                    },
                    onCrearProveedor = {
                        tecladoCompras?.cerrar()
                        focusManagerProv.clearFocus(force = true)
                        onCrearProveedor()
                    },
                    simboloMoneda = simboloMoneda,
                    mostrarSedesCompartidas = mostrarSedesCompartidas,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // ── Sheet nativo iPadOS de Nuevo / Editar proveedor (anclado en la mitad superior) ──
        if (mostrarFormulario) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = !guardandoProveedor,
                        onClick = {
                            tecladoCompras?.cerrar()
                            focusManagerProv.clearFocus(force = true)
                            onCerrarFormulario()
                        }
                    )
                    .padding(
                        top = 12.dp,
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (tecladoVioraVisible) (tecladoCompras?.reservaAlturaDp ?: ALTURA_DOCK_VIORA_DP) + 12.dp else 16.dp
                    ),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                ) {
                    PanelFormularioProveedorApple(
                        proveedorEditando = proveedorEditando,
                        proveedoresExistentes = todosLosProveedores,
                        guardando = guardandoProveedor,
                        errorGuardado = errorGuardadoProveedor,
                        simboloMoneda = simboloMoneda,
                        paisIso = paisIso,
                        onConsultarDocumento = onConsultarDocumento,
                        onBuscarRuc = onBuscarRuc,
                        onGuardar = { nom, ruc, cont, tel, em, dir, min ->
                            tecladoCompras?.cerrar()
                            focusManagerProv.clearFocus(force = true)
                            onGuardarProveedor(nom, ruc, cont, tel, em, dir, min)
                        },
                        onDismiss = {
                            tecladoCompras?.cerrar()
                            focusManagerProv.clearFocus(force = true)
                            onCerrarFormulario()
                        },
                        onSeleccionarProveedorExistente = { idProv ->
                            tecladoCompras?.cerrar()
                            focusManagerProv.clearFocus(force = true)
                            onSeleccionarProveedor(idProv)
                            onCerrarFormulario()
                        }
                    )
                }
            }
        }
    }

    // ── DIÁLOGOS MODALES DESACOPLADOS ──
    if (mostrarDialogoAsignar && proveedorSeleccionado != null) {
        DialogoAsignarProductosAProveedor(
            proveedor = proveedorSeleccionado,
            todosLosProductos = todosLosProductos,
            onVincularProducto = { prodAsignar, provAsignar, cb ->
                onVincularProducto(prodAsignar, provAsignar, 0, cb)
            },
            onDismiss = { mostrarDialogoAsignar = false }
        )
    }

    productoParaCambiar?.let { prod ->
        DialogoCambiarProveedor(
            producto = prod,
            proveedores = proveedores,
            guardando = guardandoCambioProveedor,
            errorGuardado = errorCambioProveedor,
            onGuardar = { nuevoProv, cantidadAPedir ->
                guardandoCambioProveedor = true
                errorCambioProveedor = null
                onVincularProducto(prod, nuevoProv, cantidadAPedir) { res ->
                    guardandoCambioProveedor = false
                    res.onSuccess {
                        productoParaCambiar = null
                    }.onFailure { ex ->
                        errorCambioProveedor = ex.localizedMessage ?: "Error al cambiar el proveedor"
                    }
                }
            },
            onDesvincular = {
                guardandoCambioProveedor = true
                errorCambioProveedor = null
                onDesvincularProducto(prod) { res ->
                    guardandoCambioProveedor = false
                    res.onSuccess {
                        productoParaCambiar = null
                    }.onFailure { ex ->
                        errorCambioProveedor = ex.localizedMessage ?: "Error al desvincular el producto"
                    }
                }
            },
            onDismiss = {
                if (!guardandoCambioProveedor) {
                    productoParaCambiar = null
                    errorCambioProveedor = null
                }
            }
        )
    }
}
