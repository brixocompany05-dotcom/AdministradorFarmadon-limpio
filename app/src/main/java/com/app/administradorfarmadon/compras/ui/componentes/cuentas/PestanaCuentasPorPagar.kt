package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.logica.FiltroEstadoFactura
import com.app.administradorfarmadon.compras.logica.FiltroProveedorFactura
import com.app.administradorfarmadon.compras.logica.calcularResumenFinanciero
import com.app.administradorfarmadon.compras.logica.extraerOpcionesProveedorFacturas
import com.app.administradorfarmadon.compras.logica.filtrarFacturasPorBusqueda
import com.app.administradorfarmadon.compras.logica.filtrarFacturasPorEstado
import com.app.administradorfarmadon.compras.logica.filtrarFacturasPorProveedor
import com.app.administradorfarmadon.compras.logica.perteneceAlMes
import com.app.administradorfarmadon.compras.logica.rangoMesMs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.DocumentoConError
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Calendar

/** Ancho mínimo para convivir directorio y detalle de factura en dos columnas. */
private val ANCHO_MINIMO_DOS_COLUMNAS_FACTURAS = 740.dp

/**
 * Pestaña Facturas / Cuentas por Pagar.
 *
 * Dos columnas cuando el espacio real alcanza; una columna cómoda en tablet
 * chica, con botón de volver en el detalle. El período y los filtros viven en
 * la columna izquierda; el detalle conserva el contexto de la factura abierta.
 */
@Composable
fun PestanaCuentasPorPagar(
    facturas: List<FacturaCompra>,
    facturaSeleccionada: FacturaCompra?,
    filtroEstado: String,
    procesandoPago: Boolean,
    procesandoNotaCredito: Boolean = false,
    generacionContexto: Int = 0,
    onSeleccionarFactura: (String) -> Unit,
    onCambiarFiltroEstado: (String) -> Unit,
    onAbrirDialogoAbono: (FacturaCompra) -> Unit = {},
    onAbrirDialogoNotaCredito: (FacturaCompra) -> Unit = {},
    onAbrirDialogoProrroga: (FacturaCompra) -> Unit = {},
    onAbrirDialogoAnular: (FacturaCompra) -> Unit = {},
    onAnularAbono: (facturaId: String, abonoId: String) -> Unit = { _, _ -> },
    listaState: LazyListState = rememberLazyListState(),
    documentosConError: List<DocumentoConError> = emptyList(),
    cargando: Boolean = false,
    errorEscucha: String? = null,
    onReintentar: () -> Unit = {},
    /** Búsqueda puntual por N° exacto fuera de la ventana reciente (de a poco). */
    facturasBusquedaExacta: List<FacturaCompra> = emptyList(),
    buscandoFacturaExacta: Boolean = false,
    errorBusquedaFacturaExacta: String? = null,
    onBuscarFacturaExacta: (String) -> Unit = {},
    onLimpiarBusquedaFacturaExacta: () -> Unit = {},
    /** Proveedor desde cuyo historial se abrió la factura; null cuando se entró por Facturas. */
    proveedorOrigenNombre: String? = null,
    /** Regresa a la ficha del proveedor y a su pestaña Historial sin perder el contexto. */
    onVolverAProveedor: () -> Unit = {},
    autorizadoPlata: Boolean = true,
    simboloMoneda: String = ""
) {
    val s = recordarMedidaAdaptativa()
    val zona = ZonaComercial.horaria()
    val hoy = remember { Calendar.getInstance(zona).apply { timeInMillis = HoraServidor.ahoraMs() } }
    val anioActual = hoy.get(Calendar.YEAR)
    val mesActual = hoy.get(Calendar.MONTH)

    // Como en Historial, se abre en el mes en curso y solo se navega por mes.
    var anioSeleccionado by rememberSaveable(generacionContexto) { mutableIntStateOf(anioActual) }
    var mesSeleccionado by rememberSaveable(generacionContexto) { mutableIntStateOf(mesActual) }
    var busquedaComprobante by rememberSaveable(generacionContexto) { mutableStateOf("") }
    var filtroProveedor by rememberSaveable(generacionContexto) { mutableStateOf(FiltroProveedorFactura.TODOS) }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isTecladoVisible = WindowInsets.ime.getBottom(density) > 0

    val facturasDelPeriodo = remember(facturas, anioSeleccionado, mesSeleccionado) {
        val (inicioMs, finMs) = rangoMesMs(anioSeleccionado, mesSeleccionado, zona)
        facturas.filter { perteneceAlMes(it, inicioMs, finMs, zona) }
    }

    val opcionesProveedor = remember(facturasDelPeriodo) {
        extraerOpcionesProveedorFacturas(facturasDelPeriodo)
    }

    val facturasPorProveedor = remember(facturasDelPeriodo, filtroProveedor) {
        filtrarFacturasPorProveedor(facturasDelPeriodo, filtroProveedor)
    }

    val resumenFinanciero = remember(facturasPorProveedor) {
        calcularResumenFinanciero(facturasPorProveedor)
    }

    val facturasFiltradas = remember(facturasPorProveedor, filtroEstado) {
        filtrarFacturasPorEstado(facturasPorProveedor, filtroEstado)
    }

    val facturasMostradas = remember(facturasFiltradas, busquedaComprobante) {
        filtrarFacturasPorBusqueda(facturasFiltradas, busquedaComprobante)
    }

    // Lo que la persona ve: lo del mes + lo que el servidor devolvió por número exacto.
    val facturasVisibles = remember(facturasMostradas, facturasBusquedaExacta) {
        if (facturasBusquedaExacta.isEmpty()) facturasMostradas
        else (facturasMostradas + facturasBusquedaExacta).distinctBy { it.id }
    }

    // Si escribió un número exacto que no está en el mes cargado, se pide al servidor
    // (con tope). Si borra la búsqueda, el resultado puntual desaparece.
    LaunchedEffect(busquedaComprobante, facturasMostradas) {
        if (busquedaComprobante.isBlank()) {
            onLimpiarBusquedaFacturaExacta()
        } else if (facturasMostradas.isEmpty()) {
            onBuscarFacturaExacta(busquedaComprobante)
        }
    }

    // Al cambiar de mes, estado, proveedor o búsqueda, la lista vuelve arriba.
    LaunchedEffect(anioSeleccionado, mesSeleccionado, filtroEstado, filtroProveedor, busquedaComprobante) {
        listaState.scrollToItem(0)
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val esPantallaAmplia = maxWidth >= ANCHO_MINIMO_DOS_COLUMNAS_FACTURAS
        val detalleAbierto = facturaSeleccionada != null

        BackHandler(
            enabled = isTecladoVisible || busquedaComprobante.isNotBlank() || detalleAbierto
        ) {
            when {
                isTecladoVisible -> {
                    keyboardController?.hide()
                    focusManager.clearFocus(force = true)
                }
                busquedaComprobante.isNotBlank() -> busquedaComprobante = ""
                !proveedorOrigenNombre.isNullOrBlank() && detalleAbierto -> onVolverAProveedor()
                else -> onSeleccionarFactura("")
            }
        }

        // ── 1. Libro contable a ancho completo (3 KPIs + tabla unificada) ──
        Column(modifier = Modifier.fillMaxSize()) {
            if (buscandoFacturaExacta) {
                Text(
                    text = "Buscando en el historial…",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.textoMuted,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )
            } else if (errorBusquedaFacturaExacta != null) {
                Text(
                    text = "No se pudo buscar: $errorBusquedaFacturaExacta",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.rojo,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )
            }
            PanelDirectorioFacturas(
                facturasMostradas = facturasVisibles,
                facturaSeleccionadaId = facturaSeleccionada?.id,
                resumenFinanciero = resumenFinanciero,
                anioSeleccionado = anioSeleccionado,
                mesSeleccionado = mesSeleccionado,
                onCambiarMes = { anio, mes ->
                    anioSeleccionado = anio
                    mesSeleccionado = mes
                },
                filtroEstado = filtroEstado,
                onFiltroEstadoChange = onCambiarFiltroEstado,
                filtroProveedor = filtroProveedor,
                opcionesProveedor = opcionesProveedor,
                onFiltroProveedorChange = { filtroProveedor = it },
                busqueda = busquedaComprobante,
                onBusquedaChange = { busquedaComprobante = it },
                onSeleccionarFactura = onSeleccionarFactura,
                simboloMoneda = simboloMoneda,
                totalFacturasPeriodo = facturasDelPeriodo.size,
                totalFacturasHistorico = facturas.size,
                documentosConError = documentosConError,
                listaState = listaState,
                cargando = cargando,
                errorEscucha = errorEscucha,
                onReintentar = onReintentar,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }

        // ── 2. Backdrop translúcido del Slide-Over Inspector ──
        AnimatedVisibility(
            visible = detalleAbierto,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.14f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!proveedorOrigenNombre.isNullOrBlank()) {
                            onVolverAProveedor()
                        } else {
                            onSeleccionarFactura("")
                        }
                    }
            )
        }

        // ── 3. Hoja inspectora flotante estilo Apple (proporcionada al contenido, sin estirarse) ──
        AnimatedVisibility(
            visible = detalleAbierto,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier
                .align(if (esPantallaAmplia) Alignment.CenterEnd else Alignment.Center)
                .padding(if (esPantallaAmplia) 16.dp else 8.dp)
        ) {
            val idSeleccionado = facturaSeleccionada?.id
            val fueraDeFiltro = !idSeleccionado.isNullOrBlank() &&
                facturasMostradas.none { it.id == idSeleccionado }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = if (FDColors.isDark) 0.dp else 18.dp,
                modifier = Modifier
                    .then(
                        if (esPantallaAmplia) Modifier.width(540.dp)
                        else Modifier.fillMaxWidth()
                    )
                    .wrapContentHeight()
                    .heightIn(max = (maxHeight - 32.dp).coerceAtLeast(320.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (fueraDeFiltro) {
                        Surface(
                            color = EstiloApple.ambar.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Esta factura quedó fuera del filtro actual.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                color = FDColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                    if (!proveedorOrigenNombre.isNullOrBlank()) {
                        Surface(
                            onClick = onVolverAProveedor,
                            color = EstiloApple.fondoPista,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.ChevronLeft,
                                    contentDescription = null,
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Volver a $proveedorOrigenNombre · Historial",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    PanelDetalleFactura(
                        factura = facturaSeleccionada,
                        simboloMoneda = simboloMoneda,
                        procesandoPago = procesandoPago,
                        procesandoNotaCredito = procesandoNotaCredito,
                        autorizadoPlata = autorizadoPlata,
                        onAbrirDialogoAbono = onAbrirDialogoAbono,
                        onAbrirDialogoProrroga = onAbrirDialogoProrroga,
                        onAbrirDialogoNotaCredito = onAbrirDialogoNotaCredito,
                        onAbrirDialogoAnular = onAbrirDialogoAnular,
                        onAnularAbono = onAnularAbono,
                        mostrarVolver = false,
                        onVolver = {
                            if (!proveedorOrigenNombre.isNullOrBlank()) {
                                onVolverAProveedor()
                            } else {
                                onSeleccionarFactura("")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

