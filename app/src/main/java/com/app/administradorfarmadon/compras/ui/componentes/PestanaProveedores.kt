package com.app.administradorfarmadon.compras.ui.componentes

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDDialogoContenedor
import com.app.administradorfarmadon.compras.logica.productoPerteneceAProveedor
import com.app.administradorfarmadon.compras.logica.proveedorDeProducto
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import java.util.*

@Composable
fun PestanaProveedores(
    proveedores: List<Proveedor>,
    todosLosProveedores: List<Proveedor> = proveedores,
    proveedorSeleccionado: Proveedor?,
    deudaPendiente: Double = 0.0,
    facturasPendientesCount: Int = 0,
    facturasPagadasCount: Int = 0,
    subTabActual: String,
    productosDelProveedor: List<PharmProduct>,
    todosLosProductos: List<PharmProduct> = emptyList(),
    pedidosGuardados: List<PedidoCompra> = emptyList(),
    eliminandoProveedor: Boolean = false,
    onSeleccionarSubTab: (String) -> Unit,
    onSeleccionarProveedor: (String) -> Unit,
    onCrearProveedor: () -> Unit,
    onEditarProveedor: (Proveedor) -> Unit,
    onDarDeBajaProveedor: (Proveedor, Proveedor?, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, _, _ -> },
    onReactivarProveedor: (Proveedor, (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onMigrarProductosLegados: ((Boolean, String) -> Unit) -> Unit = {},
    onAvisoContexto: (String) -> Unit = {},
    onVincularProducto: (PharmProduct, Proveedor, (Result<Unit>) -> Unit) -> Unit = { _, _, _ -> },
    onDesvincularProducto: (PharmProduct) -> Unit = {},
    // Operaciones de DINERO: sin valor por defecto — el botón jamás queda
    // "REGISTRANDO..." infinito por un llamante olvidadizo; el compilador lo exige.
    onCobrarSaldoAFavor: (Double, String, (Result<Unit>) -> Unit) -> Unit,
    onDeclararSaldoPerdido: (Double, String, (Result<Unit>) -> Unit) -> Unit,
    listaState: LazyListState = LazyListState(),
    cargando: Boolean = false,
    errorEscucha: String? = null,
    modifier: Modifier = Modifier
) {
    val s = recordarMedidaAdaptativa()
    val context = LocalContext.current
    val simboloMoneda = SessionManager.monedaSimbolo.ifBlank { "S/" }
    // BackHandler quiet — teclado primero
    val focusManagerProv = LocalFocusManager.current
    val keyboardControllerProv = LocalSoftwareKeyboardController.current
    val densityProv = LocalDensity.current
    val isKeyboardVisibleProv = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(densityProv) > 0
    var mostrarDialogoEliminar by remember(proveedorSeleccionado?.id) { mutableStateOf(false) }
    var errorEliminar by remember(proveedorSeleccionado?.id) { mutableStateOf<String?>(null) }
    var eliminando by remember { mutableStateOf(false) }
    val estaEliminando = eliminando || eliminandoProveedor
    var mostrarDialogoAsignar by remember { mutableStateOf(false) }
    var productoParaCambiar by remember { mutableStateOf<PharmProduct?>(null) }
    var busquedaProveedor by remember { mutableStateOf("") }
    var filtroRapido by remember { mutableStateOf("ACTIVOS") } // "ACTIVOS" | "CON_SALDO" | "ARCHIVADOS" | "TODOS"

    // Productos asociados al proveedor actual y otros proveedores activos para transferir
    val productosVinculados = remember(todosLosProductos, proveedorSeleccionado?.id, proveedorSeleccionado?.nombre) {
        if (proveedorSeleccionado == null) emptyList()
        else todosLosProductos.filter { p ->
            productoPerteneceAProveedor(p, proveedorSeleccionado)
        }
    }
    val otrosProveedoresActivos = remember(todosLosProveedores, proveedorSeleccionado?.id) {
        todosLosProveedores.filter { it.activo && it.id != (proveedorSeleccionado?.id ?: "") }
    }
    var opcionProductosBaja by remember(proveedorSeleccionado?.id) { mutableStateOf("CONSERVAR") } // "CONSERVAR" | "REASIGNAR" | "DESVINCULAR"
    var proveedorDestinoId by remember(proveedorSeleccionado?.id) { mutableStateOf<String?>(null) }
    var busquedaProveedorDestino by remember(proveedorSeleccionado?.id, mostrarDialogoEliminar) { mutableStateOf("") }
    var menuProveedoresDestinoAbierto by remember(proveedorSeleccionado?.id, mostrarDialogoEliminar) { mutableStateOf(false) }
    var migrandoLegados by remember { mutableStateOf(false) }

    val productosLegadosPendientes = remember(todosLosProductos, todosLosProveedores) {
        todosLosProductos.count { p ->
            p.proveedorId.trim().isBlank() && proveedorDeProducto(p, todosLosProveedores) != null
        }
    }

    val totalProveedores = proveedores.size
    val cantActivos = remember(proveedores) { proveedores.count { it.activo } }
    val cantConSaldo = remember(proveedores) { proveedores.count { it.saldoAFavor > 0.01 } }
    val cantArchivados = remember(proveedores) { proveedores.count { !it.activo } }

    val proveedoresFiltrados = remember(proveedores, busquedaProveedor, filtroRapido) {
        val q = busquedaProveedor.trim().lowercase()
        proveedores.filter { prov ->
            val coincideFiltro = when (filtroRapido) {
                "ACTIVOS" -> prov.activo
                "CON_SALDO" -> prov.saldoAFavor > 0.01
                "ARCHIVADOS" -> !prov.activo
                else -> true
            }
            if (!coincideFiltro) return@filter false
            if (q.isBlank()) return@filter true
            prov.nombre.contains(q, ignoreCase = true) ||
                prov.idFiscal.contains(q, ignoreCase = true) ||
                prov.contacto.contains(q, ignoreCase = true) ||
                prov.telefono.contains(q, ignoreCase = true)
        }
    }

    BackHandler(enabled = true) {
        when {
            isKeyboardVisibleProv -> { keyboardControllerProv?.hide(); focusManagerProv.clearFocus(force = true) }
            mostrarDialogoEliminar -> { if (!estaEliminando && !eliminandoProveedor) mostrarDialogoEliminar = false }
            else -> { }
        }
    }

    // Verdad de la lista: "vacío" solo se declara cuando la carga terminó SIN error.
    // Jamás se confunde "aún no llega la data" ni "falló la actualización" con vacío.
    if (proveedores.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(s.xxl),
            contentAlignment = Alignment.Center
        ) {
            if (cargando || errorEscucha != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(s.lg)
                ) {
                    if (cargando) {
                        CircularProgressIndicator(color = FDColors.Primary, modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                        Text(
                            text = "Cargando directorio de proveedores…",
                            style = FDType.Body,
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = "No se pudo cargar el directorio",
                            style = FDType.Heading2,
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "Motivo real: ${errorEscucha ?: ""}. Usa el botón REINTENTAR de arriba.",
                            style = FDType.Body,
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
            Surface(
                color = FDColors.Surface,
                shape = FDShapes.Large,
                border = BorderStroke(s.borderWidth, FDColors.Border),
                modifier = Modifier.widthIn(max = 480.dp)
            ) {
                Column(
                    modifier = Modifier.padding(s.xxl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(s.lg)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(FDColors.TextPrimary.copy(alpha = 0.05f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Business,
                            contentDescription = null,
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(s.iconMedium)
                        )
                    }
                    Text(
                        text = "Directorio de Proveedores Vacío",
                        style = FDType.Heading2,
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "Registra a tus droguerías, distribuidores y contactos comerciales para organizar tus pedidos de compra y facturas.",
                        style = FDType.Body,
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    FDBotonPrimario(
                        texto = "REGISTRAR PRIMER PROVEEDOR",
                        onClick = onCrearProveedor,
                        icono = Icons.Default.Add,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            }
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = s.xl, vertical = s.lg),
        horizontalArrangement = Arrangement.spacedBy(s.gapMedium)
    ) {
        // ── PANEL IZQUIERDO: DIRECTORIO COMERCIAL (340 DP) ──
        Surface(
            color = FDColors.Surface,
            shape = FDShapes.Large,
            border = BorderStroke(s.borderWidth, FDColors.Border),
            modifier = Modifier
                .width(340.dp)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(s.lg),
                verticalArrangement = Arrangement.spacedBy(s.lg)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "DIRECTORIO COMERCIAL",
                            style = FDType.Label.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                letterSpacing = 1.2.sp
                            ),
                            color = FDColors.TextTertiary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Droguerías y Aliados",
                            style = FDType.Heading3.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                    }

                    FDBotonSecundario(
                        texto = "NUEVO",
                        onClick = onCrearProveedor,
                        icono = Icons.Default.Add,
                        modifier = Modifier.height(s.btnSmallH)
                    )
                }

                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.6f), thickness = s.separatorH)

                // ── BUSCADOR DE PROVEEDOR CÓMODO Y ESPACIOSO ──
                CampoBuscadorModerno(
                    busqueda = busquedaProveedor,
                    onBusquedaChange = { busquedaProveedor = it },
                    placeholder = "Buscar droguería, RUC o contacto...",
                    altura = s.inputMinH
                )

                // ── FILTROS RÁPIDOS (iOS Segmented Picker Container) ──
                Surface(
                    color = FDColors.InputBackground,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, FDColors.InputBorder),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(
                            Triple("ACTIVOS", "Activos", cantActivos),
                            Triple("CON_SALDO", "Con Saldo", cantConSaldo),
                            Triple("ARCHIVADOS", "Archivados", cantArchivados)
                        ).forEach { (idFiltro, label, count) ->
                            val isSel = filtroRapido == idFiltro
                            Surface(
                                onClick = { filtroRapido = idFiltro },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSel) FDColors.SurfaceElevated else Color.Transparent,
                                border = if (isSel) BorderStroke(0.8.dp, FDColors.Border) else null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = FDType.Caption.copy(
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 11.sp
                                        ),
                                        color = if (isSel) FDColors.TextPrimary else FDColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Surface(
                                        color = if (isSel) FDColors.Primary.copy(alpha = 0.15f) else FDColors.SurfaceElevated.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "$count",
                                            style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = if (isSel) FDColors.Primary else FDColors.TextSecondary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Banner de ordenamiento y vinculación de productos legados (C.1)
                if (productosLegadosPendientes > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = FDColors.Warning.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = FDColors.Warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$productosLegadosPendientes por vincular",
                                    style = FDType.Caption.copy(fontWeight = FontWeight.Black, fontSize = 11.sp),
                                    color = FDColors.TextPrimary
                                )
                            }
                            Text(
                                text = "Coinciden con droguerías activas por texto antiguo.",
                                style = FDType.Caption.copy(fontSize = 10.sp),
                                color = FDColors.TextSecondary
                            )
                            FDBotonPrimario(
                                texto = if (migrandoLegados) "VINCULANDO..." else "VINCULAR AHORA",
                                onClick = {
                                    if (!migrandoLegados) {
                                        migrandoLegados = true
                                        onMigrarProductosLegados { ok, msg ->
                                            migrandoLegados = false
                                            onAvisoContexto(msg)
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(28.dp)
                            )
                        }
                    }
                }

                if (proveedoresFiltrados.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(s.gapSmall),
                            modifier = Modifier.padding(s.md)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Sin resultados",
                                style = FDType.Heading3.copy(fontSize = 14.sp),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = if (busquedaProveedor.isNotBlank()) "No se encontró '$busquedaProveedor'" else "No hay proveedores con el filtro seleccionado",
                                style = FDType.BodySmall.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            if (busquedaProveedor.isNotBlank() || filtroRapido != "ACTIVOS") {
                                Spacer(Modifier.height(4.dp))
                                FDBotonSecundario(
                                    texto = "RESTAURAR FILTRO",
                                    onClick = {
                                        busquedaProveedor = ""
                                        filtroRapido = "ACTIVOS"
                                    },
                                    modifier = Modifier.height(32.dp)
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listaState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(s.sm)
                    ) {
                    items(proveedoresFiltrados, key = { it.id }) { prov ->
                        val isSelected = prov.id == (proveedorSeleccionado?.id ?: "")
                        
                        // Barra de Selección Animada
                        val indicatorWidth by animateDpAsState(
                            targetValue = if (isSelected) 4.dp else 0.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessLow),
                            label = "Indicator"
                        )

                        Surface(
                            color = if (isSelected) FDColors.SurfaceElevated else Color.Transparent,
                            shape = FDShapes.Medium,
                            border = BorderStroke(
                                if (isSelected) 1.dp else 0.dp,
                                if (isSelected) FDColors.Primary.copy(alpha = 0.5f) else Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeleccionarProveedor(prov.id) }
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                // Indicador Vertical Izquierdo
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .width(indicatorWidth)
                                        .fillMaxHeight()
                                        .background(FDColors.Primary, FDShapes.Full)
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(s.gapMedium * 0.85f)
                                ) {
                                    // Avatar de Negocio (Iniciales con Gradiente)
                                    val iniciales = prov.nombre.take(2).uppercase()
                                    Box(
                                        modifier = Modifier
                                            .size(s.iconLarge * 1.5f)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(FDColors.TextPrimary.copy(alpha = 0.08f), FDColors.TextPrimary.copy(alpha = 0.03f))
                                                )
                                            )
                                            .border(1.dp, FDColors.Border.copy(alpha = 0.3f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = iniciales,
                                            style = FDType.Numeric.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Black,
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = FDColors.TextSecondary
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prov.nombre,
                                            style = FDType.Body.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            ),
                                            color = if (isSelected) FDColors.Primary else FDColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (prov.idFiscal.isNotBlank()) "RUC: ${prov.idFiscal}" else "Sin RUC",
                                                style = FDType.BodySmall.copy(fontSize = 11.sp),
                                                color = FDColors.TextTertiary,
                                                maxLines = 1
                                            )
                                            if (!prov.activo) {
                                                Surface(
                                                    color = FDColors.Warning.copy(alpha = 0.12f),
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = "ARCHIVADO",
                                                        style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                        color = FDColors.Warning,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = null,
                                            tint = FDColors.Primary,
                                            modifier = Modifier.size(s.iconSmall)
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

        // ── PANEL DERECHO: EXPEDIENTE DE NEGOCIO (65%) ──
        Surface(
            color = FDColors.Surface,
            shape = FDShapes.Large,
            border = BorderStroke(s.borderWidth, FDColors.Border),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            if (proveedorSeleccionado == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Selecciona un proveedor para gestionar su ficha comercial",
                        color = FDColors.TextTertiary,
                        style = FDType.Body.copy(fontSize = 13.5.sp)
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // ── CABECERA: TARJETA DE PRESENTACIÓN EMPRESARIAL ──
                    Surface(
                        color = FDColors.SurfaceElevated.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(s.padCardLarge),
                            verticalArrangement = Arrangement.spacedBy(s.gapMedium)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(s.gapLarge)
                            ) {
                                // Avatar Gigante de Identidad
                                val iniciales = proveedorSeleccionado.nombre.take(2).uppercase()
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(FDColors.Primary.copy(alpha = 0.15f), FDColors.Primary.copy(alpha = 0.05f))
                                            )
                                        )
                                        .border(2.dp, FDColors.Primary.copy(alpha = 0.4f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = iniciales,
                                        style = FDType.Numeric.copy(
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 1.sp
                                        ),
                                        color = FDColors.Primary
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = proveedorSeleccionado.nombre.uppercase(),
                                            style = FDType.Heading2.copy(
                                                fontWeight = FontWeight.Black,
                                                fontSize = 20.sp,
                                                letterSpacing = 0.5.sp
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                        if (!proveedorSeleccionado.activo) {
                                            Surface(
                                                color = FDColors.Warning.copy(alpha = 0.12f),
                                                shape = RoundedCornerShape(4.dp),
                                                border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f))
                                            ) {
                                                Text(
                                                    text = "ARCHIVADO",
                                                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp),
                                                    color = FDColors.Warning,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    var errorContacto by remember(proveedorSeleccionado.id) { mutableStateOf<String?>(null) }
                                    Spacer(Modifier.height(2.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = FDColors.TextPrimary.copy(alpha = 0.05f),
                                            shape = RoundedCornerShape(4.dp),
                                            border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.3f))
                                        ) {
                                            Text(
                                                text = "RUC: ${proveedorSeleccionado.idFiscal.ifBlank { "NO REGISTRADO" }}",
                                                style = FDType.Numeric.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Black,
                                                    letterSpacing = 0.8.sp
                                                ),
                                                color = FDColors.TextSecondary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (proveedorSeleccionado.telefono.isNotBlank()) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Chat,
                                                null,
                                                tint = FDColors.Success,
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable {
                                                        try {
                                                            val uri = Uri.parse("https://wa.me/${proveedorSeleccionado.telefono.replace(" ", "").replace("+", "").replace("-", "")}")
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                                            errorContacto = null
                                                        } catch (e: Exception) {
                                                            // Fallo real visible: la persona necesita la verdad y el siguiente paso.
                                                            errorContacto = "No se pudo abrir WhatsApp (${e.message ?: "sin detalle del sistema"}). Llama al ${proveedorSeleccionado.telefono}."
                                                        }
                                                    }
                                            )
                                        }
                                    }
                                    errorContacto?.let { err ->
                                        Text(
                                            text = err,
                                            style = FDType.BodySmall.copy(fontSize = 10.5.sp),
                                            color = FDColors.Error
                                        )
                                    }
                                    if (!proveedorSeleccionado.activo) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Proveedor en archivo histórico. Sus facturas, compras y saldos están resguardados.",
                                            style = FDType.Caption.copy(fontSize = 11.sp),
                                            color = FDColors.Warning
                                        )
                                    }
                                }

                                // Botones de Acción Operativa: Única fuente de verdad en cabecera
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!proveedorSeleccionado.activo) {
                                        FDBotonPrimario(
                                            texto = "REACTIVAR PROVEEDOR",
                                            icono = Icons.Default.Restore,
                                            onClick = {
                                                eliminando = true
                                                onReactivarProveedor(proveedorSeleccionado) { _, _ ->
                                                    eliminando = false
                                                }
                                            },
                                            modifier = Modifier.height(s.btnMediumH)
                                        )
                                        FDBotonSecundario(
                                            texto = "No se borra, solo se guarda como no se usa",
                                            icono = Icons.Default.Info,
                                            onClick = { },
                                            habilitado = false,
                                            modifier = Modifier.height(s.btnMediumH)
                                        )
                                    } else {
                                        FDBotonSecundario(
                                            texto = "EDITAR",
                                            icono = Icons.Default.Edit,
                                            onClick = { onEditarProveedor(proveedorSeleccionado) },
                                            modifier = Modifier.height(s.btnMediumH)
                                        )
                                        Surface(
                                            onClick = { mostrarDialogoEliminar = true },
                                            shape = FDShapes.Medium,
                                            color = FDColors.Warning.copy(alpha = 0.10f),
                                            border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.35f)),
                                            modifier = Modifier.height(s.btnMediumH)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Archive,
                                                    contentDescription = "Archivar proveedor",
                                                    tint = FDColors.Warning,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "ARCHIVAR",
                                                    style = FDType.BodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                                    color = FDColors.Warning
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (mostrarDialogoEliminar) {
                        val esArchivado = !proveedorSeleccionado.activo

                        FDDialogoContenedor(
                            titulo = when {
                                estaEliminando -> "Actualizando catálogo e inventario"
                                esArchivado -> "Ficha de proveedor archivada"
                                else -> "Archivar proveedor"
                            },
                            subtitulo = if (estaEliminando) "Aplicando cambios atómicos en Firestore..." else proveedorSeleccionado.nombre + (if (proveedorSeleccionado.idFiscal.isNotBlank()) " · RUC: ${proveedorSeleccionado.idFiscal}" else ""),
                            onDismiss = {
                                if (!estaEliminando && !eliminandoProveedor) {
                                    mostrarDialogoEliminar = false
                                    errorEliminar = null
                                    busquedaProveedorDestino = ""
                                }
                            },
                            iconoCabecera = if (estaEliminando) Icons.Default.Sync else Icons.Default.Archive,
                            anchoMaximo = 600.dp,
                            bloqueado = estaEliminando
                        ) {
                            if (estaEliminando) {
                                // Vista moderna de progreso y blindaje en vuelo (R3 / R14: Cero estado ambiguo)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(64.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(56.dp),
                                            color = FDColors.Primary,
                                            strokeWidth = 3.5.dp
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Sync,
                                            contentDescription = null,
                                            tint = FDColors.Primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    val provDestino = otrosProveedoresActivos.find { it.id == proveedorDestinoId }
                                    val mensajeOperacion = when {
                                        opcionProductosBaja == "REASIGNAR" && provDestino != null ->
                                            "Transfiriendo ${productosVinculados.size} productos a ${provDestino.nombre} y archivando proveedor..."
                                        opcionProductosBaja == "DESVINCULAR" && productosVinculados.isNotEmpty() ->
                                            "Desvinculando ${productosVinculados.size} productos y archivando proveedor..."
                                        else ->
                                            "Dando de baja y archivando proveedor en Firestore..."
                                    }

                                    Text(
                                        text = mensajeOperacion,
                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 14.5.sp, textAlign = TextAlign.Center),
                                        color = FDColors.TextPrimary
                                    )

                                    Surface(
                                        color = FDColors.Primary.copy(alpha = 0.06f),
                                        shape = FDShapes.Medium,
                                        border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.15f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Info,
                                                contentDescription = null,
                                                tint = FDColors.Primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "Por favor espera y no salgas de la aplicación mientras finaliza la actualización. Este proceso garantiza que ningún producto quede huérfano ni con datos a medias.",
                                                style = FDType.Caption.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                    }

                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                        color = FDColors.Primary,
                                        trackColor = FDColors.Primary.copy(alpha = 0.12f)
                                    )
                                }
                            } else if (esArchivado) {
                                // Ficha archivada: protege historial contable
                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Surface(
                                        color = FDColors.Warning.copy(alpha = 0.08f),
                                        shape = FDShapes.Medium,
                                        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.25f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(Icons.Default.Archive, null, tint = FDColors.Warning, modifier = Modifier.size(22.dp))
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = "Ficha en estado Archivado",
                                                    style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                                                    color = FDColors.Warning
                                                )
                                                Text(
                                                    text = "Este proveedor ya se encuentra archivado. Sus facturas, compras y saldos están resguardados intactos en el historial contable.",
                                                    style = FDType.BodySmall.copy(lineHeight = 18.sp),
                                                    color = FDColors.TextSecondary
                                                )
                                            }
                                        }
                                    }

                                    errorEliminar?.let { err ->
                                        Surface(
                                            color = FDColors.Error.copy(alpha = 0.08f),
                                            shape = FDShapes.Small,
                                            border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.ErrorOutline, null, tint = FDColors.Error, modifier = Modifier.size(16.dp))
                                                Text(text = err, style = FDType.BodySmall, color = FDColors.Error)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FDBotonSecundario(
                                            texto = "CERRAR",
                                            onClick = {
                                                mostrarDialogoEliminar = false
                                                errorEliminar = null
                                            }
                                        )
                                        FDBotonPrimario(
                                            texto = "REACTIVAR PROVEEDOR",
                                            icono = Icons.Default.Restore,
                                            habilitado = !estaEliminando && !eliminandoProveedor,
                                            onClick = {
                                                eliminando = true
                                                errorEliminar = null
                                                onReactivarProveedor(proveedorSeleccionado) { ok, msg ->
                                                    eliminando = false
                                                    if (ok) {
                                                        mostrarDialogoEliminar = false
                                                    } else {
                                                        errorEliminar = msg
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            } else {
                                // Dar de baja a proveedor ACTIVO
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // 1. Explicación de baja y protección contable
                                    Surface(
                                        color = FDColors.Primary.copy(alpha = 0.05f),
                                        shape = FDShapes.Medium,
                                        border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.2f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Default.Archive, null, tint = FDColors.Primary, modifier = Modifier.size(20.dp))
                                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(
                                                    text = "Archivar proveedor",
                                                    style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                                                    color = FDColors.TextPrimary
                                                )
                                                Text(
                                                    text = "Al archivar, este proveedor se retirará de las listas de compras del día a día. Todo su historial comercial, facturas, compras y kardex quedan intactos.",
                                                    style = FDType.Caption.copy(lineHeight = 17.sp),
                                                    color = FDColors.TextSecondary
                                                )
                                            }
                                        }
                                    }

                                    // 2. Avisos de saldo a favor, pedidos en curso o deudas si existen
                                    if (proveedorSeleccionado.saldoAFavor > 0.01) {
                                        Surface(
                                            color = FDColors.Success.copy(alpha = 0.08f),
                                            shape = FDShapes.Small,
                                            border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.25f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.MonetizationOn, null, tint = FDColors.Success, modifier = Modifier.size(18.dp))
                                                Text(
                                                    text = "Saldo a favor de $simboloMoneda ${String.format(Locale.US, "%.2f", proveedorSeleccionado.saldoAFavor)}: Se conserva en la ficha archivada y podrás consultarlo o cobrarlo en cualquier momento.",
                                                    style = FDType.Caption.copy(lineHeight = 16.sp),
                                                    color = FDColors.TextPrimary
                                                )
                                            }
                                        }
                                    }

                                    val pedidosEnCursoProv = remember(proveedorSeleccionado.id, proveedorSeleccionado.nombre, pedidosGuardados) {
                                        val estadosEnCurso = listOf("BORRADOR", "ENVIADO", "ENTREGA_PARCIAL")
                                        pedidosGuardados.filter { p ->
                                            p.estado in estadosEnCurso && (
                                                (p.proveedorId.isNotBlank() && p.proveedorId == proveedorSeleccionado.id) ||
                                                (proveedorSeleccionado.nombre.isNotBlank() && p.proveedorNombre.equals(proveedorSeleccionado.nombre, ignoreCase = true))
                                            )
                                        }
                                    }
                                    val pedidosEnCursoCount = pedidosEnCursoProv.size
                                    if (pedidosEnCursoCount > 0) {
                                        Surface(
                                            color = FDColors.Warning.copy(alpha = 0.08f),
                                            shape = FDShapes.Small,
                                            border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.25f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.LocalShipping, null, tint = FDColors.Warning, modifier = Modifier.size(18.dp))
                                                Text(
                                                    text = "Tiene $pedidosEnCursoCount pedido(s) en camino. Termínalos o cancélalos antes de archivar.",
                                                    style = FDType.Caption.copy(lineHeight = 16.sp),
                                                    color = FDColors.TextSecondary
                                                )
                                            }
                                        }
                                    }

                                    if (facturasPendientesCount > 0) {
                                        Surface(
                                            color = FDColors.Warning.copy(alpha = 0.08f),
                                            shape = FDShapes.Small,
                                            border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.25f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = FDColors.Warning, modifier = Modifier.size(18.dp))
                                                Text(
                                                    text = "Tiene $facturasPendientesCount factura(s) pendiente(s) ($simboloMoneda ${String.format(Locale.US, "%.2f", deudaPendiente)}). Al archivar, la deuda permanece en 'Cuentas por pagar' para su liquidación.",
                                                    style = FDType.Caption.copy(lineHeight = 16.sp),
                                                    color = FDColors.TextSecondary
                                                )
                                            }
                                        }
                                    }

                                    // 3. Gestión de productos vinculados
                                    if (productosVinculados.isNotEmpty()) {
                                        Text(
                                            text = "Este proveedor tiene ${productosVinculados.size} producto(s) vinculado(s). ¿Qué deseas hacer con ellos?",
                                            style = FDType.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                                            color = FDColors.TextPrimary
                                        )

                                        // Opción 1: Conservar vinculados al proveedor archivado
                                        val esConservar = opcionProductosBaja == "CONSERVAR"
                                        Surface(
                                            color = if (esConservar) FDColors.Primary.copy(alpha = 0.05f) else FDColors.Surface,
                                            shape = FDShapes.Medium,
                                            border = BorderStroke(
                                                if (esConservar) 1.5.dp else 1.dp,
                                                if (esConservar) FDColors.Primary else FDColors.Border
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !eliminando) { opcionProductosBaja = "CONSERVAR" }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                RadioButton(
                                                    selected = esConservar,
                                                    onClick = { opcionProductosBaja = "CONSERVAR" },
                                                    enabled = !eliminando,
                                                    colors = RadioButtonDefaults.colors(selectedColor = FDColors.Primary),
                                                    modifier = Modifier.size(20.dp).offset(y = 2.dp)
                                                )
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = "Mantener los ${productosVinculados.size} productos asociados a este proveedor (Recomendado)",
                                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                                        color = FDColors.TextPrimary
                                                    )
                                                    Text(
                                                        text = "Los productos no se alteran y conservan registrada su droguería de origen. Ningún dato queda en el aire.",
                                                        style = FDType.Caption,
                                                        color = FDColors.TextSecondary
                                                    )
                                                }
                                            }
                                        }

                                        // Opción 2: Transferir a otro proveedor activo
                                        if (otrosProveedoresActivos.isNotEmpty()) {
                                            val esReasignar = opcionProductosBaja == "REASIGNAR"
                                            Surface(
                                                color = if (esReasignar) FDColors.Primary.copy(alpha = 0.05f) else FDColors.Surface,
                                                shape = FDShapes.Medium,
                                                border = BorderStroke(
                                                    if (esReasignar) 1.5.dp else 1.dp,
                                                    if (esReasignar) FDColors.Primary else FDColors.Border
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(enabled = !eliminando) { opcionProductosBaja = "REASIGNAR" }
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.Top,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        RadioButton(
                                                            selected = esReasignar,
                                                            onClick = { opcionProductosBaja = "REASIGNAR" },
                                                            enabled = !eliminando,
                                                            colors = RadioButtonDefaults.colors(selectedColor = FDColors.Primary),
                                                            modifier = Modifier.size(20.dp).offset(y = 2.dp)
                                                        )
                                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            Text(
                                                                text = "Transferir los ${productosVinculados.size} productos a otro proveedor activo",
                                                                style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                                                color = FDColors.TextPrimary
                                                            )
                                                            Text(
                                                                text = "Se reasignan automáticamente al proveedor seleccionado para continuar la reposición.",
                                                                style = FDType.Caption,
                                                                color = FDColors.TextSecondary
                                                            )
                                                        }
                                                    }

                                                    if (esReasignar) {
                                                        val provDestino = otrosProveedoresActivos.find { it.id == proveedorDestinoId }
                                                        Box(modifier = Modifier.fillMaxWidth().padding(start = 30.dp)) {
                                                            Surface(
                                                                color = FDColors.InputBackground,
                                                                shape = RoundedCornerShape(10.dp),
                                                                border = BorderStroke(
                                                                    1.dp,
                                                                    if (proveedorDestinoId == null) FDColors.Warning else FDColors.InputBorder
                                                                ),
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .height(48.dp)
                                                                    .clickable(enabled = !eliminando) { menuProveedoresDestinoAbierto = true }
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier
                                                                        .fillMaxSize()
                                                                        .padding(horizontal = 14.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                                ) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                                        modifier = Modifier.weight(1f, fill = false)
                                                                    ) {
                                                                        Icon(
                                                                            Icons.Default.Storefront,
                                                                            contentDescription = null,
                                                                            tint = if (provDestino != null) FDColors.Primary else FDColors.TextTertiary,
                                                                            modifier = Modifier.size(18.dp)
                                                                        )
                                                                        Text(
                                                                            text = provDestino?.nombre ?: "Seleccionar nuevo proveedor...",
                                                                            style = FDType.Body.copy(
                                                                                fontSize = 13.5.sp,
                                                                                fontWeight = if (provDestino != null) FontWeight.SemiBold else FontWeight.Normal,
                                                                                color = if (provDestino != null) FDColors.TextPrimary else FDColors.TextTertiary
                                                                            ),
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                    Icon(
                                                                        Icons.Default.KeyboardArrowDown,
                                                                        contentDescription = null,
                                                                        tint = FDColors.TextSecondary,
                                                                        modifier = Modifier.size(20.dp)
                                                                    )
                                                                }
                                                            }

                                                            DropdownMenu(
                                                                expanded = menuProveedoresDestinoAbierto,
                                                                onDismissRequest = {
                                                                    menuProveedoresDestinoAbierto = false
                                                                    busquedaProveedorDestino = ""
                                                                },
                                                                modifier = Modifier
                                                                    .widthIn(min = 340.dp, max = 460.dp)
                                                                    .background(FDColors.SurfaceElevated)
                                                            ) {
                                                                Column(
                                                                    modifier = Modifier
                                                                        .padding(8.dp)
                                                                        .fillMaxWidth()
                                                                ) {
                                                                    OutlinedTextField(
                                                                        value = busquedaProveedorDestino,
                                                                        onValueChange = { busquedaProveedorDestino = it },
                                                                        placeholder = { Text("Buscar droguería o RUC...", style = FDType.BodySmall) },
                                                                        leadingIcon = {
                                                                            Icon(Icons.Default.Search, null, tint = FDColors.TextTertiary, modifier = Modifier.size(16.dp))
                                                                        },
                                                                        trailingIcon = {
                                                                            if (busquedaProveedorDestino.isNotBlank()) {
                                                                                IconButton(
                                                                                    onClick = { busquedaProveedorDestino = "" },
                                                                                    modifier = Modifier.size(24.dp)
                                                                                ) {
                                                                                    Icon(Icons.Default.Close, null, tint = FDColors.TextTertiary, modifier = Modifier.size(14.dp))
                                                                                }
                                                                            }
                                                                        },
                                                                        singleLine = true,
                                                                        shape = RoundedCornerShape(8.dp),
                                                                        colors = OutlinedTextFieldDefaults.colors(
                                                                            focusedBorderColor = FDColors.Primary,
                                                                            unfocusedBorderColor = FDColors.Border,
                                                                            focusedContainerColor = FDColors.Surface,
                                                                            unfocusedContainerColor = FDColors.Surface
                                                                        ),
                                                                        textStyle = FDType.BodySmall,
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .height(46.dp)
                                                                    )

                                                                    Spacer(Modifier.height(6.dp))

                                                                    val filtradosDestino = remember(otrosProveedoresActivos, busquedaProveedorDestino) {
                                                                        val q = busquedaProveedorDestino.trim().lowercase()
                                                                        if (q.isBlank()) otrosProveedoresActivos
                                                                        else otrosProveedoresActivos.filter {
                                                                            it.nombre.lowercase().contains(q) || it.idFiscal.lowercase().contains(q)
                                                                        }
                                                                    }

                                                                    if (filtradosDestino.isEmpty()) {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .padding(vertical = 16.dp),
                                                                            contentAlignment = Alignment.Center
                                                                        ) {
                                                                            Text(
                                                                                text = "No se encontraron proveedores activos coincidentes",
                                                                                style = FDType.Caption,
                                                                                color = FDColors.TextTertiary
                                                                            )
                                                                        }
                                                                    } else {
                                                                        Column(
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .heightIn(max = 240.dp)
                                                                                .verticalScroll(rememberScrollState())
                                                                        ) {
                                                                            filtradosDestino.forEach { op ->
                                                                                val seleccionado = op.id == proveedorDestinoId
                                                                                Surface(
                                                                                    color = if (seleccionado) FDColors.Primary.copy(alpha = 0.1f) else Color.Transparent,
                                                                                    shape = RoundedCornerShape(6.dp),
                                                                                    modifier = Modifier
                                                                                        .fillMaxWidth()
                                                                                        .clickable {
                                                                                            proveedorDestinoId = op.id
                                                                                            menuProveedoresDestinoAbierto = false
                                                                                            busquedaProveedorDestino = ""
                                                                                        }
                                                                                ) {
                                                                                    Row(
                                                                                        modifier = Modifier
                                                                                            .fillMaxWidth()
                                                                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                                                    ) {
                                                                                        Column(modifier = Modifier.weight(1f)) {
                                                                                            Text(
                                                                                                text = op.nombre,
                                                                                                style = FDType.Body.copy(
                                                                                                    fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium,
                                                                                                    fontSize = 13.sp
                                                                                                ),
                                                                                                color = if (seleccionado) FDColors.Primary else FDColors.TextPrimary,
                                                                                                maxLines = 1,
                                                                                                overflow = TextOverflow.Ellipsis
                                                                                            )
                                                                                            if (op.idFiscal.isNotBlank()) {
                                                                                                Text(
                                                                                                    text = "RUC: ${op.idFiscal}",
                                                                                                    style = FDType.Caption.copy(fontSize = 11.sp),
                                                                                                    color = FDColors.TextTertiary
                                                                                                )
                                                                                            }
                                                                                        }
                                                                                        if (seleccionado) {
                                                                                            Icon(
                                                                                                Icons.Default.Check,
                                                                                                contentDescription = null,
                                                                                                tint = FDColors.Primary,
                                                                                                modifier = Modifier.size(16.dp)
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

                                                        if (proveedorDestinoId == null) {
                                                            Text(
                                                                text = "Selecciona el proveedor activo al que se transferirán los productos.",
                                                                style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.Warning),
                                                                modifier = Modifier.padding(start = 30.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Opción 3: Desvincular productos
                                        val esDesvincular = opcionProductosBaja == "DESVINCULAR"
                                        Surface(
                                            color = if (esDesvincular) FDColors.Primary.copy(alpha = 0.05f) else FDColors.Surface,
                                            shape = FDShapes.Medium,
                                            border = BorderStroke(
                                                if (esDesvincular) 1.5.dp else 1.dp,
                                                if (esDesvincular) FDColors.Primary else FDColors.Border
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !eliminando) { opcionProductosBaja = "DESVINCULAR" }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                RadioButton(
                                                    selected = esDesvincular,
                                                    onClick = { opcionProductosBaja = "DESVINCULAR" },
                                                    enabled = !eliminando,
                                                    colors = RadioButtonDefaults.colors(selectedColor = FDColors.Primary),
                                                    modifier = Modifier.size(20.dp).offset(y = 2.dp)
                                                )
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = "Desvincular los ${productosVinculados.size} productos (quedan como 'Sin proveedor')",
                                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                                        color = FDColors.TextPrimary
                                                    )
                                                    Text(
                                                        text = "Se limpian las referencias en los productos de forma atómica y auditada.",
                                                        style = FDType.Caption,
                                                        color = FDColors.TextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Surface(
                                            color = FDColors.SurfaceElevated,
                                            shape = FDShapes.Medium,
                                            border = BorderStroke(1.dp, FDColors.Border),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(Icons.Default.VerifiedUser, null, tint = FDColors.TextTertiary, modifier = Modifier.size(18.dp))
                                                Text(
                                                    text = "Este proveedor no tiene productos vinculados actualmente.",
                                                    style = FDType.Caption,
                                                    color = FDColors.TextSecondary
                                                )
                                            }
                                        }
                                    }

                                    errorEliminar?.let { err ->
                                        Surface(
                                            color = FDColors.Error.copy(alpha = 0.08f),
                                            shape = FDShapes.Small,
                                            border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Default.ErrorOutline, null, tint = FDColors.Error, modifier = Modifier.size(16.dp))
                                                Text(text = err, style = FDType.BodySmall, color = FDColors.Error)
                                            }
                                        }
                                    }

                                    val provDestino = if (opcionProductosBaja == "REASIGNAR") otrosProveedoresActivos.find { it.id == proveedorDestinoId } else null
                                    val puedeConfirmar = !estaEliminando && !eliminandoProveedor && (opcionProductosBaja != "REASIGNAR" || provDestino != null)

                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FDBotonSecundario(
                                            texto = "CANCELAR",
                                            onClick = {
                                                mostrarDialogoEliminar = false
                                                errorEliminar = null
                                                busquedaProveedorDestino = ""
                                            }
                                        )
                                        FDBotonPrimario(
                                            texto = when {
                                                opcionProductosBaja == "REASIGNAR" -> "TRANSFERIR Y ARCHIVAR"
                                                opcionProductosBaja == "DESVINCULAR" -> "DESVINCULAR Y ARCHIVAR"
                                                else -> "ARCHIVAR"
                                            },
                                            onClick = {
                                                if (opcionProductosBaja == "REASIGNAR" && provDestino == null) return@FDBotonPrimario
                                                eliminando = true
                                                errorEliminar = null
                                                val desvincular = opcionProductosBaja == "DESVINCULAR"
                                                onDarDeBajaProveedor(proveedorSeleccionado, provDestino, desvincular) { ok, msg ->
                                                    eliminando = false
                                                    if (ok) {
                                                        mostrarDialogoEliminar = false
                                                        busquedaProveedorDestino = ""
                                                    } else {
                                                        errorEliminar = msg
                                                    }
                                                }
                                            },
                                            habilitado = puedeConfirmar,
                                            colorFondo = FDColors.Warning,
                                            colorTexto = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. NAVEGACIÓN DE PESTAÑAS (Fija al Top)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = s.padCard),
                        horizontalArrangement = Arrangement.spacedBy(s.gapLarge)
                    ) {
                        listOf(
                            "RESUMEN" to "RESUMEN",
                            "PRODUCTOS" to "PRODUCTOS"
                        ).forEach { (clave, etiqueta) ->
                            val isSelected = subTabActual == clave
                            Column(
                                modifier = Modifier
                                    .clickable { onSeleccionarSubTab(clave) }
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = etiqueta,
                                    style = FDType.Label.copy(
                                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
                                        fontSize = 11.sp,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = if (isSelected) FDColors.Primary else FDColors.TextSecondary
                                )
                                Spacer(Modifier.height(4.dp))
                                AnimatedVisibility(visible = isSelected) {
                                    Box(modifier = Modifier.height(3.dp).width(24.dp).clip(FDShapes.Full).background(FDColors.Primary))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = s.separatorH)

                    // 3. CUERPO DE DATOS (SCROLLEABLE)
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (subTabActual) {
                            "RESUMEN" -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(s.padCard),
                                    verticalArrangement = Arrangement.spacedBy(s.gapLarge)
                                ) {
                                    // Datos del proveedor
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(s.gapLarge),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.AccountBalanceWallet, null, tint = FDColors.TextTertiary, modifier = Modifier.size(s.iconTiny * 1.0f))
                                            Text("DEUDA:", style = FDType.Label.copy(fontSize = 9.sp), color = FDColors.TextTertiary)
                                            Text(
                                                text = if (errorEscucha != null) "SIN DATOS" else if (deudaPendiente > 0.01) "$simboloMoneda " + String.format(Locale.US, "%.2f", deudaPendiente) else "AL DÍA",
                                                style = FDType.Body.copy(fontWeight = FontWeight.Black, fontSize = 12.sp),
                                                color = if (errorEscucha != null) FDColors.Warning else if (deudaPendiente > 0.01) FDColors.Error else FDColors.Success
                                            )
                                        }
                                        VerticalDivider(modifier = Modifier.height(14.dp), color = FDColors.Border)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.LocalShipping, null, tint = FDColors.TextTertiary, modifier = Modifier.size(s.iconTiny * 1.0f))
                                            Text("MÍNIMO DESPACHO:", style = FDType.Label.copy(fontSize = 9.sp), color = FDColors.TextTertiary)
                                            Text(
                                                text = if (proveedorSeleccionado.montoMinimoPedido > 0) "$simboloMoneda " + String.format(Locale.US, "%.2f", proveedorSeleccionado.montoMinimoPedido) else "LIBRE",
                                                style = FDType.Body.copy(fontWeight = FontWeight.Black, fontSize = 12.sp),
                                                color = FDColors.TextPrimary
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f), thickness = s.separatorH)

                                    // Información de Contacto (Business Card Style)
                                    Surface(
                                        color = FDColors.SurfaceElevated.copy(alpha = 0.2f),
                                        shape = FDShapes.Medium,
                                        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(s.padCard),
                                            verticalArrangement = Arrangement.spacedBy(s.gapLarge)
                                        ) {
                                            Text(
                                                text = "CONTACTO",
                                                style = FDType.Label.copy(
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 9.5.sp,
                                                    letterSpacing = 1.2.sp
                                                ),
                                                color = FDColors.TextTertiary
                                            )

                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(s.gapXLarge)) {
                                                DatoRegistro(
                                                    icono = Icons.Default.Person,
                                                    etiqueta = "Contacto",
                                                    valor = proveedorSeleccionado.contacto.ifBlank { "No asignado" },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                DatoRegistro(
                                                    icono = Icons.Default.Phone,
                                                    etiqueta = "Teléfono",
                                                    valor = proveedorSeleccionado.telefono.ifBlank { "No registrado" },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }

                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(s.gapXLarge)) {
                                                DatoRegistro(
                                                    icono = Icons.Default.Email,
                                                    etiqueta = "Correo",
                                                    valor = proveedorSeleccionado.email.ifBlank { "Sin correo registrado" },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                DatoRegistro(
                                                    icono = Icons.Default.LocationOn,
                                                    etiqueta = "Dirección Operativa",
                                                    valor = proveedorSeleccionado.direccion.ifBlank { "No registrada en sistema" },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f), thickness = s.separatorH)

                                    // Saldo a Favor (Ficha Financiera) — el negativo jamás se aplana: es corrupción y se muestra.
                                    val saldoCrudo = proveedorSeleccionado.saldoAFavor
                                    val saldoAFavor = saldoCrudo.coerceAtLeast(0.0)
                                    val saldoCorrupto = saldoCrudo < -0.01
                                    var modoSaldo by remember(proveedorSeleccionado.id) { mutableStateOf<String?>(null) }
                                    var montoSaldo by remember(proveedorSeleccionado.id) { mutableStateOf("") }
                                    var detalleSaldo by remember(proveedorSeleccionado.id) { mutableStateOf("") }
                                    var procesandoSaldo by remember(proveedorSeleccionado.id) { mutableStateOf(false) }
                                    var mensajeSaldo by remember(proveedorSeleccionado.id) { mutableStateOf<String?>(null) }
                                    var mensajeSaldoEsError by remember(proveedorSeleccionado.id) { mutableStateOf(false) }

                                    Surface(
                                        color = if (saldoAFavor > 0.01) FDColors.Success.copy(alpha = 0.03f) else FDColors.SurfaceElevated.copy(alpha = 0.1f),
                                        shape = FDShapes.Medium,
                                        border = BorderStroke(1.dp, if (saldoAFavor > 0.01) FDColors.Success.copy(alpha = 0.25f) else FDColors.Border.copy(alpha = 0.3f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(s.padCard),
                                            verticalArrangement = Arrangement.spacedBy(s.gapMedium)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                    Text(
                                                        text = "SALDO A FAVOR DEL PROVEEDOR",
                                                        style = FDType.Label.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp),
                                                        color = FDColors.TextTertiary
                                                    )
                                                    Text(
                                                        text = if (saldoCorrupto) "Saldo negativo en servidor: avisa a soporte, no se oculta." else if (saldoAFavor > 0.01) "Este proveedor tiene dinero pendiente a tu favor." else "Sin saldos pendientes a tu favor.",
                                                        style = FDType.BodySmall.copy(fontSize = 10.5.sp),
                                                        color = if (saldoCorrupto) FDColors.Error else FDColors.TextSecondary
                                                    )
                                                }
                                                Text(
                                                    text = "$simboloMoneda " + String.format(Locale.US, "%.2f", saldoCrudo),
                                                    style = FDType.Numeric.copy(fontSize = 18.sp, fontWeight = FontWeight.Black),
                                                    color = if (saldoCorrupto) FDColors.Error else if (saldoAFavor > 0.01) FDColors.Success else FDColors.TextTertiary
                                                )
                                            }

                                            if (saldoAFavor > 0.01) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(s.gapSmall)
                                                ) {
                                                    FDBotonSecundario(
                                                        texto = "COBRAR SALDO",
                                                        onClick = { modoSaldo = if (modoSaldo == "COBRAR") null else "COBRAR"; detalleSaldo = ""; montoSaldo = ""; mensajeSaldo = null },
                                                        habilitado = !procesandoSaldo,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    FDBotonSecundario(
                                                        texto = "DECLARAR PÉRDIDA",
                                                        onClick = { modoSaldo = if (modoSaldo == "PERDIDO") null else "PERDIDO"; detalleSaldo = ""; montoSaldo = ""; mensajeSaldo = null },
                                                        habilitado = !procesandoSaldo,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }

                                                if (modoSaldo != null) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(FDColors.SurfaceElevated.copy(alpha = 0.5f), FDShapes.Small)
                                                            .padding(s.padCard * 0.7f),
                                                        verticalArrangement = Arrangement.spacedBy(s.gapSmall)
                                                    ) {
                                                        Text(
                                                            text = if (modoSaldo == "COBRAR") "COBRAR SALDO A FAVOR" else "DECLARAR PÉRDIDA",
                                                            style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                                                            color = FDColors.TextPrimary
                                                        )
                                                        OutlinedTextField(
                                                            value = montoSaldo,
                                                            onValueChange = { nuevo ->
                                                                val limpio = nuevo.filter { it.isDigit() || it == '.' || it == ',' }
                                                                val separadores = limpio.count { it == '.' || it == ',' }
                                                                if (separadores <= 1) montoSaldo = limpio
                                                            },
                                                            enabled = !procesandoSaldo,
                                                            label = { Text("Monto a registrar") },
                                                            singleLine = true,
                                                            shape = FDShapes.Small,
                                                            colors = OutlinedTextFieldDefaults.colors(
                                                                focusedContainerColor = FDColors.InputBackground,
                                                                unfocusedContainerColor = FDColors.InputBackground,
                                                                focusedBorderColor = FDColors.BorderFocus,
                                                                unfocusedBorderColor = FDColors.InputBorder,
                                                                focusedTextColor = FDColors.InputText,
                                                                unfocusedTextColor = FDColors.InputText
                                                            ),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(s.inputMinH)
                                                        )
                                                        OutlinedTextField(
                                                            value = detalleSaldo,
                                                            onValueChange = { detalleSaldo = it },
                                                            enabled = !procesandoSaldo,
                                                            label = { Text(if (modoSaldo == "COBRAR") "Documento o comprobante del cobro" else "Motivo de la pérdida (mínimo 5 letras)") },
                                                            singleLine = true,
                                                            shape = FDShapes.Small,
                                                            colors = OutlinedTextFieldDefaults.colors(
                                                                focusedContainerColor = FDColors.InputBackground,
                                                                unfocusedContainerColor = FDColors.InputBackground,
                                                                focusedBorderColor = FDColors.BorderFocus,
                                                                unfocusedBorderColor = FDColors.InputBorder,
                                                                focusedTextColor = FDColors.InputText,
                                                                unfocusedTextColor = FDColors.InputText
                                                            ),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(s.inputMinH)
                                                        )
                                                        FDBotonPrimario(
                                                            texto = if (procesandoSaldo) "GUARDANDO..." else "CONFIRMAR",
                                                            onClick = {
                                                                val monto = montoSaldo.replace(',', '.').toDoubleOrNull() ?: 0.0
                                                                val detalle = detalleSaldo.trim()
                                                                when {
                                                                    monto <= 0.0 -> { mensajeSaldo = "Escribe un monto mayor a cero."; mensajeSaldoEsError = true }
                                                                    monto > saldoAFavor + 0.01 -> { mensajeSaldo = "El monto no puede superar el saldo a favor de $simboloMoneda ${String.format(Locale.US, "%.2f", saldoAFavor)}."; mensajeSaldoEsError = true }
                                                                    modoSaldo == "COBRAR" && detalle.length < 3 -> { mensajeSaldo = "Indica el documento o comprobante del cobro."; mensajeSaldoEsError = true }
                                                                    modoSaldo == "PERDIDO" && detalle.length < 5 -> { mensajeSaldo = "El motivo de la pérdida debe tener al menos 5 letras."; mensajeSaldoEsError = true }
                                                                    else -> {
                                                                        mensajeSaldo = null
                                                                        procesandoSaldo = true
                                                                        if (modoSaldo == "COBRAR") {
                                                                            onCobrarSaldoAFavor(monto, detalle) { res ->
                                                                                procesandoSaldo = false
                                                                                if (res.isSuccess) {
                                                                                    // El panel QUEDA ABIERTO con el éxito visible: cerrarlo
                                                                                    // escondía la confirmación de un movimiento de dinero.
                                                                                    mensajeSaldo = "Cobro registrado. El saldo a favor bajó."
                                                                                    mensajeSaldoEsError = false
                                                                                    montoSaldo = ""; detalleSaldo = ""
                                                                                } else {
                                                                                    mensajeSaldo = "No se pudo registrar el cobro: ${res.exceptionOrNull()?.message ?: "sin detalle del servidor"}"
                                                                                    mensajeSaldoEsError = true
                                                                                }
                                                                            }
                                                                        } else {
                                                                            onDeclararSaldoPerdido(monto, detalle) { res ->
                                                                                procesandoSaldo = false
                                                                                if (res.isSuccess) {
                                                                                    // El panel QUEDA ABIERTO con el éxito visible (R3).
                                                                                    mensajeSaldo = "Pérdida declarada y registrada con justificación."
                                                                                    mensajeSaldoEsError = false
                                                                                    montoSaldo = ""; detalleSaldo = ""
                                                                                } else {
                                                                                    mensajeSaldo = "No se pudo declarar la pérdida: ${res.exceptionOrNull()?.message ?: "sin detalle del servidor"}"
                                                                                    mensajeSaldoEsError = true
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            },
                                                            habilitado = !procesandoSaldo,
                                                            cargando = procesandoSaldo,
                                                            icono = Icons.Default.Check,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(s.btnMediumH)
                                                        )
                                                        mensajeSaldo?.let { msg ->
                                                            Surface(
                                                                color = if (mensajeSaldoEsError) FDColors.Error.copy(alpha = 0.08f) else FDColors.Success.copy(alpha = 0.08f),
                                                                shape = FDShapes.XSmall,
                                                                border = BorderStroke(
                                                                    s.borderWidth * 0.6f,
                                                                    if (mensajeSaldoEsError) FDColors.Error.copy(alpha = 0.35f) else FDColors.Success.copy(alpha = 0.35f)
                                                                ),
                                                                modifier = Modifier.fillMaxWidth()
                                                            ) {
                                                                Text(
                                                                    text = msg,
                                                                    style = FDType.BodySmall.copy(fontSize = 11.sp),
                                                                    color = if (mensajeSaldoEsError) FDColors.Error else FDColors.Success,
                                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // HISTORIAL DEL SALDO A FAVOR
                                            val historialSaldo = proveedorSeleccionado.historialSaldoAFavor.sortedByDescending { it.fechaMs }
                                            if (historialSaldo.isNotEmpty()) {
                                                var verHistorialSaldo by remember(proveedorSeleccionado.id) { mutableStateOf(false) }
                                                FDBotonSecundario(
                                                    texto = if (verHistorialSaldo) "OCULTAR MOVIMIENTOS" else "VER MOVIMIENTOS (${historialSaldo.size})",
                                                    onClick = { verHistorialSaldo = !verHistorialSaldo },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                if (verHistorialSaldo) {
                                                    Column(
                                                        verticalArrangement = Arrangement.spacedBy(s.gapSmall)
                                                    ) {
                                                        historialSaldo.forEach { mov ->
                                                            val esIngreso = mov.tipo == "SALDO_A_FAVOR_ANULACION"
                                                            Surface(
                                                                color = FDColors.Surface,
                                                                shape = FDShapes.XSmall,
                                                                border = BorderStroke(s.borderWidth * 0.6f, FDColors.Border),
                                                                modifier = Modifier.fillMaxWidth()
                                                            ) {
                                                                Column(
                                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                                ) {
                                                                    Row(
                                                                        modifier = Modifier.fillMaxWidth(),
                                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                                        verticalAlignment = Alignment.CenterVertically
                                                                    ) {
                                                                        Text(
                                                                            text = etiquetaMovimientoSaldo(mov.tipo),
                                                                            style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black),
                                                                            color = if (esIngreso) FDColors.Success else FDColors.Warning,
                                                                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                                                                        )
                                                                        Text(
                                                                            text = (if (esIngreso) "+" else "-") + "$simboloMoneda " + String.format(Locale.US, "%.2f", kotlin.math.abs(mov.monto)),
                                                                            style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Black),
                                                                            color = FDColors.TextPrimary
                                                                        )
                                                                    }
                                                                    Text(
                                                                        text = (mov.motivo.ifBlank { mov.documento }).ifBlank { "Movimiento registrado" },
                                                                        style = FDType.BodySmall.copy(fontSize = 10.5.sp),
                                                                        color = FDColors.TextSecondary
                                                                    )
                                                                    Text(
                                                                        text = (mov.fechaLegible.ifBlank { "—" }) + (if (mov.usuarioNombre.isNotBlank()) " · ${mov.usuarioNombre}" else ""),
                                                                        style = FDType.Caption.copy(fontSize = 10.sp),
                                                                        color = FDColors.TextTertiary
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

                            "PRODUCTOS" -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = s.padCard),
                                    verticalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    item {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 10.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "PRODUCTOS",
                                                    style = FDType.Label.copy(fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Black),
                                                    color = FDColors.TextTertiary
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = FDColors.Primary.copy(alpha = 0.12f)
                                                ) {
                                                    Text(
                                                        text = "${productosDelProveedor.size}",
                                                        style = FDType.Caption.copy(fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                                                        color = FDColors.Primary,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                    )
                                                }
                                            }

                                            FDBotonPrimario(
                                                texto = "VINCULAR PRODUCTOS",
                                                icono = Icons.Default.Add,
                                                onClick = { mostrarDialogoAsignar = true },
                                                modifier = Modifier.height(30.dp)
                                            )
                                        }
                                        HorizontalDivider(color = FDColors.Border, thickness = s.separatorH)
                                    }
                                    if (productosDelProveedor.isEmpty()) {
                                        item {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = "Este proveedor aún no tiene productos vinculados.",
                                                        style = FDType.BodySmall.copy(fontSize = 12.sp),
                                                        color = FDColors.TextSecondary
                                                    )
                                                    FDBotonSecundario(
                                                        texto = "VINCULAR PRIMER PRODUCTO",
                                                        icono = Icons.Default.Add,
                                                        onClick = { mostrarDialogoAsignar = true },
                                                        modifier = Modifier.height(30.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    items(productosDelProveedor, key = { it.id }) { prod ->
                                        Column {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(FDShapes.XSmall)
                                                        .background(FDColors.TextPrimary.copy(alpha = 0.04f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Default.Inventory2, null, tint = FDColors.TextTertiary, modifier = Modifier.size(s.iconSmall * 0.85f))
                                                }
                                                Spacer(Modifier.width(14.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = prod.name,
                                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                                                        color = FDColors.TextPrimary
                                                    )
                                                    val especificacion = listOfNotNull(
                                                        prod.empaque.takeIf { it.isNotBlank() },
                                                        "${prod.content} ${prod.contentUnit}".takeIf { prod.content.isNotBlank() }
                                                    ).joinToString(" · ")
                                                    if (especificacion.isNotBlank()) {
                                                        Text(
                                                            text = especificacion.uppercase(),
                                                            style = FDType.Label.copy(fontSize = 9.sp, color = FDColors.TextTertiary)
                                                        )
                                                    }
                                                }

                                                // Stock, precio y acción de cambio
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text(
                                                            text = "Stock: ${prod.stock}u",
                                                            style = FDType.BodySmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                                            color = if (prod.stock <= prod.minStock && prod.minStock > 0) FDColors.Warning else FDColors.TextPrimary
                                                        )
                                                        if (prod.purchasePrice > 0) {
                                                            Text(
                                                                text = "$simboloMoneda ${String.format(Locale.US, "%.2f", prod.purchasePrice)}",
                                                                style = FDType.Caption.copy(fontSize = 10.5.sp),
                                                                color = FDColors.TextTertiary
                                                            )
                                                        }
                                                    }

                                                    FDBotonSecundario(
                                                        texto = "CAMBIAR",
                                                        icono = Icons.Default.SwapHoriz,
                                                        onClick = { productoParaCambiar = prod },
                                                        modifier = Modifier.height(28.dp)
                                                    )
                                                }
                                            }
                                            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = s.separatorH)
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

    if (mostrarDialogoAsignar && proveedorSeleccionado != null) {
        DialogoAsignarProductosAProveedor(
            proveedor = proveedorSeleccionado,
            todosLosProductos = todosLosProductos,
            onVincularProducto = onVincularProducto,
            onDismiss = { mostrarDialogoAsignar = false }
        )
    }

    productoParaCambiar?.let { prod ->
        DialogoCambiarProveedor(
            producto = prod,
            proveedores = proveedores,
            onGuardar = { nuevoProv, _ ->
                onVincularProducto(prod, nuevoProv) {}
                productoParaCambiar = null
            },
            onDesvincular = {
                onDesvincularProducto(prod)
                productoParaCambiar = null
            },
            onDismiss = { productoParaCambiar = null }
        )
    }
}

@Composable
fun DatoRegistro(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier,
    accion: (() -> Unit)? = null
) {
    val s = recordarMedidaAdaptativa()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icono, null, tint = FDColors.TextTertiary, modifier = Modifier.size(13.dp))
            Text(etiqueta.uppercase(), style = FDType.Label.copy(fontSize = 9.sp), color = FDColors.TextTertiary)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.then(if (accion != null) Modifier.clickable { accion() } else Modifier)
        ) {
            Text(
                text = valor,
                style = FDType.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                color = if (accion != null) FDColors.Primary else FDColors.TextPrimary
            )
            if (accion != null) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Default.OpenInNew, null, tint = FDColors.Primary.copy(alpha = 0.6f), modifier = Modifier.size(12.dp))
            }
        }
    }
}

/** Traducción humana de cada tipo de movimiento del saldo a favor (R12: nada falso). */
private fun etiquetaMovimientoSaldo(tipo: String): String = when (tipo) {
    "SALDO_A_FAVOR_ANULACION" -> "Saldo a favor por anulación"
    "SALDO_USADO_RECEPCION" -> "Usado en recepción"
    "SALDO_COBRADO_EFECTIVO" -> "Cobrado en efectivo"
    "SALDO_DECLARADO_PERDIDO" -> "Declarado perdido"
    else -> tipo.ifBlank { "Movimiento" }
}
