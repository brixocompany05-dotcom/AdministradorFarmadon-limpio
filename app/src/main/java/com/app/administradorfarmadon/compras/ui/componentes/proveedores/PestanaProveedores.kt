package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Pestaña Proveedores (Pestaña 3) — Orquestador maestro de la pantalla (R23, R25).
 *
 * Estructura de alta cohesión y responsabilidad única:
 * - Columna izquierda: [PanelDirectorioProveedores] (búsqueda, filtros y listado).
 * - Columna derecha: [PanelDetalleProveedor] (ficha ejecutiva) o [PanelFormularioProveedorApple] (alta/edición).
 * - Archivar vive dentro de la ficha ([SeccionArchivarProveedor]), sin ventana encima.
 * - Diálogos modales: [DialogoAsignarProductosAProveedor], [DialogoCambiarProveedor].
 */
@Composable
fun PestanaProveedores(
    mostrarFormulario: Boolean = false,
    proveedorEditando: Proveedor? = null,
    guardandoProveedor: Boolean = false,
    errorGuardadoProveedor: String? = null,
    paisIso: String = "",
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
    pedidosAbiertos: List<PedidoCompra> = emptyList(),
    eliminandoProveedor: Boolean = false,
    procesandoSaldoAFavor: Boolean = false,
    onSeleccionarProveedor: (String) -> Unit,
    onCrearProveedor: () -> Unit,
    onEditarProveedor: (Proveedor) -> Unit,
    onDarDeBajaProveedor: (Proveedor, Proveedor?, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, _, _ -> },
    onReactivarProveedor: (Proveedor, (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onMigrarProductosLegados: ((Boolean, String) -> Unit) -> Unit = {},
    onAvisoContexto: (String) -> Unit = {},
    onVincularProducto: (PharmProduct, Proveedor, Int, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onDesvincularProducto: (PharmProduct, ((Result<Unit>) -> Unit)?) -> Unit = { _, _ -> },
    onDeclararSaldoPerdido: (Double, String, List<com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras.ConsumoCreditoNota>, (Result<Unit>) -> Unit) -> Unit,
    facturasProveedor: List<com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra> = emptyList(),
    onAplicarCreditoFactura: (String, List<com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras.ConsumoCreditoNota>, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onRegistrarReembolso: (String, List<com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras.ConsumoCreditoNota>, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    /** Abre la factura de origen de un movimiento de saldo a favor desde la ficha del proveedor. */
    onAbrirFacturaOrigen: (String) -> Unit = {},
    listaState: LazyListState = LazyListState(),
    cargando: Boolean = false,
    errorEscucha: String? = null,
    simboloMoneda: String = "",
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    // Ancho real de la ventana: de aquí salen el ancho del riel y el hueco entre columnas.
    val anchoPantalla = LocalConfiguration.current.screenWidthDp.dp
    val esPantallaPequena = anchoPantalla < 650.dp

    // Gestión del teclado y retorno atrás
    val focusManagerProv = LocalFocusManager.current
    val keyboardControllerProv = LocalSoftwareKeyboardController.current
    val densityProv = LocalDensity.current
    val isKeyboardVisibleProv = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(densityProv) > 0

    // Sección de archivar dentro del panel derecho: se despliega en la ficha, sin ventana.
    var seccionArchivarAbierta by remember(proveedorSeleccionado?.id) { mutableStateOf(false) }
    var mostrarDialogoAsignar by remember { mutableStateOf(false) }
    var productoParaCambiar by remember { mutableStateOf<PharmProduct?>(null) }
    var guardandoCambioProveedor by remember { mutableStateOf(false) }
    var errorCambioProveedor by remember { mutableStateOf<String?>(null) }

    // Otros proveedores activos disponibles para transferencia en caso de baja
    val otrosProveedoresActivos = remember(todosLosProveedores, proveedorSeleccionado?.id) {
        todosLosProveedores.filter { it.activo && it.id != (proveedorSeleccionado?.id ?: "") }
    }

    // Nombres por id de TODOS los proveedores (activos y archivados): el destino de una
    // transferencia en el historial pudo archivarse después y su nombre debe seguir viéndose.
    val nombresProveedoresPorId = remember(todosLosProveedores) {
        todosLosProveedores.associate { it.id to it.nombre }
    }

    val hayAlgoQueCerrarProv = isKeyboardVisibleProv ||
        mostrarFormulario ||
        seccionArchivarAbierta ||
        mostrarDialogoAsignar ||
        productoParaCambiar != null ||
        (esPantallaPequena && proveedorSeleccionado != null)

    BackHandler(enabled = hayAlgoQueCerrarProv) {
        when {
            isKeyboardVisibleProv -> {
                keyboardControllerProv?.hide()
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
            esPantallaPequena && proveedorSeleccionado != null -> {
                onSeleccionarProveedor("")
            }
        }
    }

    // Pantalla de estado vacío / error de carga del directorio completo (cuando no se está en formulario de alta)
    if (proveedores.isEmpty() && !mostrarFormulario) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(s.xxl),
            contentAlignment = Alignment.Center
        ) {
            if (cargando) {
                CircularProgressIndicator(
                    color = EstiloApple.acento,
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 3.dp
                )
            } else if (errorEscucha != null) {
                EstadoVacioApple(
                    icono = Icons.Default.WifiOff,
                    titulo = "No se pudo cargar el directorio",
                    detalle = "Motivo real: ${errorEscucha}. Toca Reintentar en la barra de arriba para volver a intentarlo."
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(s.lg),
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                    EstadoVacioApple(
                        icono = Icons.Default.Business,
                        titulo = "Todavía no hay proveedores",
                        detalle = "Registra tus droguerías y distribuidores para poderles pedir mercadería y controlar sus facturas."
                    )
                    BotonPastilla(
                        texto = "Registrar proveedor",
                        icono = Icons.Default.Add,
                        principal = true,
                        onClick = onCrearProveedor
                    )
                }
            }
        }
        return
    }

    // ── DISTRIBUCIÓN RESPONSIVA: MÓVIL (UNA COLUMNA) VS TABLET/ESCRITORIO (DOS COLUMNAS) ──
    if (esPantallaPequena) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = s.lg, vertical = s.md)
        ) {
            when {
                mostrarFormulario -> {
                    PanelFormularioProveedorApple(
                        proveedorEditando = proveedorEditando,
                        proveedoresExistentes = todosLosProveedores,
                        guardando = guardandoProveedor,
                        errorGuardado = errorGuardadoProveedor,
                        simboloMoneda = simboloMoneda,
                        paisIso = paisIso,
                        onConsultarDocumento = onConsultarDocumento,
                        onBuscarRuc = onBuscarRuc,
                        onGuardar = onGuardarProveedor,
                        onDismiss = onCerrarFormulario,
                        onSeleccionarProveedorExistente = { idProv ->
                            onSeleccionarProveedor(idProv)
                            onCerrarFormulario()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                proveedorSeleccionado != null -> {
                    PanelDetalleProveedor(
                        proveedor = proveedorSeleccionado,
                        deudaPendiente = deudaPendiente,
                        productosDelProveedor = productosDelProveedor,
                        simboloMoneda = simboloMoneda,
                        errorEscucha = errorEscucha,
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
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    PanelDirectorioProveedores(
                        proveedores = proveedores,
                        proveedorSeleccionadoId = proveedorSeleccionado?.id,
                        anchoRiel = anchoPantalla,
                        todosLosProductos = todosLosProductos,
                        todosLosProveedores = todosLosProveedores,
                        listaState = listaState,
                        onSeleccionarProveedor = onSeleccionarProveedor,
                        onCrearProveedor = onCrearProveedor,
                        onMigrarProductosLegados = onMigrarProductosLegados,
                        onAvisoContexto = onAvisoContexto,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    } else {
        // ── DOS COLUMNAS (TABLET Y ESCRITORIO) ──
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = s.xl, vertical = s.lg),
            horizontalArrangement = Arrangement.spacedBy(s.gapColumnas(anchoPantalla.value))
        ) {
            // ── COLUMNA IZQUIERDA: DIRECTORIO COMERCIAL ──
            PanelDirectorioProveedores(
                proveedores = proveedores,
                proveedorSeleccionadoId = proveedorSeleccionado?.id,
                anchoRiel = anchoDirectorioProveedores(anchoPantalla.value),
                todosLosProductos = todosLosProductos,
                todosLosProveedores = todosLosProveedores,
                listaState = listaState,
                onSeleccionarProveedor = onSeleccionarProveedor,
                onCrearProveedor = onCrearProveedor,
                onMigrarProductosLegados = onMigrarProductosLegados,
                onAvisoContexto = onAvisoContexto
            )

            // ── COLUMNA DERECHA: FICHA O FORMULARIO APPLE ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                when {
                    mostrarFormulario -> {
                        PanelFormularioProveedorApple(
                            proveedorEditando = proveedorEditando,
                            proveedoresExistentes = todosLosProveedores,
                            guardando = guardandoProveedor,
                            errorGuardado = errorGuardadoProveedor,
                            simboloMoneda = simboloMoneda,
                            paisIso = paisIso,
                            onConsultarDocumento = onConsultarDocumento,
                            onBuscarRuc = onBuscarRuc,
                            onGuardar = onGuardarProveedor,
                            onDismiss = onCerrarFormulario,
                            onSeleccionarProveedorExistente = { idProv ->
                                onSeleccionarProveedor(idProv)
                                onCerrarFormulario()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    proveedorSeleccionado == null -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            EstadoVacioApple(
                                icono = Icons.Default.Business,
                                titulo = "Elige un proveedor",
                                detalle = "Toca un proveedor del directorio para ver su ficha, su deuda y sus productos."
                            )
                        }
                    }
                    else -> {
                        PanelDetalleProveedor(
                            proveedor = proveedorSeleccionado,
                            deudaPendiente = deudaPendiente,
                            productosDelProveedor = productosDelProveedor,
                            simboloMoneda = simboloMoneda,
                            errorEscucha = errorEscucha,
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
                            onAbrirFacturaOrigen = onAbrirFacturaOrigen
                        )
                    }
                }
            }
        }
    }

    // ── DIÁLOGOS MODALES DESACOPLADOS ──
    if (mostrarDialogoAsignar && proveedorSeleccionado != null) {
        DialogoAsignarProductosAProveedor(
            proveedor = proveedorSeleccionado,
            todosLosProductos = todosLosProductos,
            onVincularProducto = { prodAsignar, provAsignar, cb -> onVincularProducto(prodAsignar, provAsignar, 0, cb) },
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
                        errorCambioProveedor = ex.localizedMessage ?: "Error al vincular el producto"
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

/**
 * Ancho del directorio de proveedores.
 *
 * Es una regla PROPIA de esta pantalla (y no el riel genérico que comparten
 * otros módulos) porque esta columna tiene que alojar el buscador, tres filtros
 * con sus contadores y el nombre + RUC de cada fila. Con el ancho genérico todo
 * eso se leía apretado; con este respira y el nombre del proveedor se lee de un
 * vistazo, que es lo que se hace en mostrador.
 *
 * @param anchoDisponible Ancho de la ventana en dp.
 * @return Ancho del directorio en dp.
 */
private fun anchoDirectorioProveedores(anchoDisponible: Float): Dp =
    (anchoDisponible * 0.35f).coerceIn(340f, 430f).dp
