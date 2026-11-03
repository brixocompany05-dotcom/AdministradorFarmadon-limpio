package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BandaCabeceraDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PanelDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ReglaDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale

/**
 * Ficha del proveedor seleccionado, rediseñada bajo el estándar **Apple Pro (iPadOS / macOS)**.
 *
 * Estructurada con tarjetas suspendidas Inset Grouped, tipografía refinada San Francisco
 * y controles ergonómicos directos:
 *
 * 1. **Cabecera Pro:** Monograma de marca con gradiente sutil, nombre de alta legibilidad,
 *    RUC con insignia de estado y acciones ejecutivas de alto nivel.
 * 2. **Widget Financiero Unificado (Apple Wallet):** Deuda pendiente destacada en tipografía
 *    grande con semáforo de estado, acompañada de saldo a favor y mínimo de despacho.
 * 3. **Canales de Contacto Táctiles:** Accesos rápidos de un toque (WhatsApp, Llamada directa
 *    y Correo electrónico) sobre tarjeta agrupada.
 * 4. **Catálogo Suministrado:** Inset agrupado de productos vinculados con stock en tiempo real
 *    y costo de adquisición unitario.
 *
 * @param proveedor Proveedor mostrado.
 * @param deudaPendiente Deuda viva del proveedor.
 * @param productosDelProveedor Catálogo vinculado al proveedor.
 * @param simboloMoneda Símbolo de la moneda del negocio.
 * @param errorEscucha Motivo real del fallo de escucha, si lo hay.
 * @param otrosProveedoresActivos Proveedores activos para transferir productos.
 * @param nombresProveedoresPorId Nombres de todos los proveedores por id.
 * @param pedidosAbiertos Pedidos en curso del proveedor.
 * @param facturasPendientesCount Facturas con saldo pendiente.
 * @param eliminandoProveedor true mientras se ejecuta la baja.
 * @param procesandoSaldoAFavor true mientras se mueve el saldo a favor.
 * @param archivarAbierto true cuando la sección de archivar está desplegada.
 * @param onEditarProveedor Acción para abrir la edición del proveedor.
 * @param onAlternarSeccionArchivar Acción para abrir o cerrar el archivado.
 * @param onDarDeBajaProveedor Baja con transferencia opcional de productos.
 * @param onReactivarProveedor Reactivación de un proveedor archivado.
 * @param onAbrirVincularProductos Acción para vincular productos.
 * @param onSolicitarCambiarProducto Acción para cambiar el proveedor de un producto.
 * @param onDeclararSaldoPerdido Declaración formal de pérdida de saldo.
 * @param facturasProveedor Facturas del proveedor.
 * @param onAplicarCreditoFactura Aplicación de crédito a una factura.
 * @param onRegistrarReembolso Registro de reembolso de crédito.
 * @param onAbrirFacturaOrigen Abre la factura de origen de un movimiento de saldo a favor.
 * @param onNuevoPedido Acción opcional para abrir nuevo pedido directo con este proveedor.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun PanelDetalleProveedor(
    proveedor: Proveedor,
    deudaPendiente: Double,
    productosDelProveedor: List<PharmProduct>,
    simboloMoneda: String,
    errorEscucha: String?,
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
    onDeclararSaldoPerdido: (String, List<com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras.ConsumoCreditoNota>, (Result<Unit>) -> Unit) -> Unit,
    facturasProveedor: List<FacturaCompra> = emptyList(),
    onAplicarCreditoFactura: (String, List<com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras.ConsumoCreditoNota>, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onRegistrarReembolso: (String, List<com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras.ConsumoCreditoNota>, String, (Result<Unit>) -> Unit) -> Unit = { _, _, _, _ -> },
    onAbrirFacturaOrigen: (String) -> Unit = {},
    onNuevoPedido: ((Proveedor) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var reactivandoLocal by remember(proveedor.id) { mutableStateOf(false) }
    var errorContacto by remember(proveedor.id) { mutableStateOf<String?>(null) }

    PanelDocumentoApple(modifier = modifier.fillMaxSize()) {

        // ── 1. CABECERA PRO FIJA CON VELO DE ACENTO ──
        BandaCabeceraDocumentoApple {
            CabeceraProveedorApple(
                proveedor = proveedor,
                reactivando = reactivandoLocal,
                archivarAbierto = archivarAbierto,
                errorContacto = errorContacto,
                onEditar = { onEditarProveedor(proveedor) },
                onAlternarArchivar = onAlternarSeccionArchivar,
                onReactivar = {
                    reactivandoLocal = true
                    onReactivarProveedor(proveedor) { _, _ -> reactivandoLocal = false }
                },
                onNuevoPedido = onNuevoPedido?.let { accion -> { accion(proveedor) } }
            )
        }

        ReglaDocumentoApple(sangria = 0.dp)

        // ── 2. MODAL SHEET DE ARCHIVADO APPLE IPADOS ──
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
                onCerrar = { onAlternarSeccionArchivar() }
            )
        }

        // ── 3. SELECTOR DE VISTA APPLE SEGMENTED CONTROL ──
        var pestanaActiva by remember(proveedor.id) { mutableStateOf("FICHA") } // "FICHA" | "CATALOGO"

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoAgrupado)
                .padding(horizontal = 24.dp, vertical = 10.dp)
        ) {
            SegmentoAppleControl(
                segmentos = listOf(
                    SegmentoApple(
                        clave = "FICHA",
                        etiqueta = "Ficha y Contacto"
                    ),
                    SegmentoApple(
                        clave = "CATALOGO",
                        etiqueta = "Catálogo Suministrado",
                        conteo = productosDelProveedor.size
                    )
                ),
                seleccionado = pestanaActiva,
                onSeleccion = { pestanaActiva = it },
                modifier = Modifier.fillMaxWidth()
            )
        }

        ReglaDocumentoApple(sangria = 0.dp)

        if (pestanaActiva == "FICHA") {
            // ── CUERPO DE FICHA Y CONTACTO (Inset Grouped) ──
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 32.dp)
            ) {
                // Widget Financiero Integrado (Apple Wallet)
                item {
                    SeccionEstadoCuentaApple(
                        proveedor = proveedor,
                        deudaPendiente = deudaPendiente,
                        simboloMoneda = simboloMoneda,
                        errorEscucha = errorEscucha
                    )
                }

                // Central de Contacto Táctil
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    SeccionContactoApple(
                        proveedor = proveedor,
                        onErrorContacto = { errorContacto = it }
                    )
                }

                // Gestión de Saldo a Favor (solo si existe saldo o crédito disponible)
                item {
                    SeccionSaldoApple(
                        proveedor = proveedor,
                        facturasProveedor = facturasProveedor,
                        simboloMoneda = simboloMoneda,
                        procesando = procesandoSaldoAFavor,
                        onAplicarCreditoFactura = onAplicarCreditoFactura,
                        onRegistrarReembolso = onRegistrarReembolso,
                        onDeclararSaldoPerdido = onDeclararSaldoPerdido,
                        onAbrirFacturaOrigen = onAbrirFacturaOrigen
                    )
                }

                // Historial de Estados (Auditoría cronológica de bajas y reactivaciones)
                item {
                    Spacer(modifier = Modifier.height(28.dp))
                    BloqueProveedor(titulo = "Historial de estados") {
                        SeccionHistorialEstadoProveedor(
                            entradas = proveedor.historialEstado,
                            nombresProveedoresPorId = nombresProveedoresPorId
                        )
                    }
                }
            }
        } else {
            // ── VISTA DEDICADA DEL CATÁLOGO SUMINISTRADO (APPLE PRO TABLE) ──
            var busquedaCatalogo by remember(proveedor.id) { mutableStateOf("") }
            val productosFiltrados = remember(productosDelProveedor, busquedaCatalogo) {
                val q = busquedaCatalogo.trim().lowercase()
                if (q.isBlank()) productosDelProveedor
                else productosDelProveedor.filter { p ->
                    p.name.lowercase().contains(q) ||
                        p.code.lowercase().contains(q) ||
                        p.empaque.lowercase().contains(q)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                // Barra de herramientas: Buscador Apple + Botón Vincular
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BuscadorApple(
                        texto = busquedaCatalogo,
                        onTextoCambiado = { busquedaCatalogo = it },
                        marcador = "Buscar producto por nombre o código...",
                        modifier = Modifier.weight(1f)
                    )

                    if (proveedor.activo) {
                        BotonPastilla(
                            texto = "Asignar productos",
                            icono = Icons.Default.Add,
                            principal = true,
                            onClick = onAbrirVincularProductos
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (productosDelProveedor.isEmpty()) {
                    EstadoVacioProductosApple(proveedor = proveedor)
                } else if (productosFiltrados.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(EstiloApple.fondoTarjeta)
                            .border(BorderStroke(0.5.dp, EstiloApple.bordeSubbloque), RoundedCornerShape(16.dp))
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Sin resultados para \"$busquedaCatalogo\"",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                                color = FDColors.TextPrimary
                            )
                            BotonPastilla(
                                texto = "Limpiar búsqueda",
                                onClick = { busquedaCatalogo = "" }
                            )
                        }
                    }
                } else {
                    CardProductosApple(
                        productos = productosFiltrados,
                        simboloMoneda = simboloMoneda,
                        onSolicitarCambiarProducto = onSolicitarCambiarProducto,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Rótulo de sección con tipografía Apple en Title Case (sin mayúsculas agresivas).
 *
 * @param titulo Nombre del bloque.
 */
@Composable
private fun RotuloSeccionProveedor(titulo: String) {
    Text(
        text = titulo,
        style = EstiloApple.tituloSeccion.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = FDColors.TextPrimary,
        modifier = Modifier.padding(start = 2.dp)
    )
}

/**
 * Bloque con regla de separación de pelo y aire adecuado para el contenido.
 *
 * @param titulo Nombre del bloque.
 * @param conRegla false en el primer bloque si ya está delimitado por la cabecera.
 * @param contenido Contenido del bloque.
 */
@Composable
private fun BloqueProveedor(
    titulo: String,
    conRegla: Boolean = true,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (conRegla) {
            ReglaDocumentoApple(sangria = 0.dp)
            Spacer(modifier = Modifier.height(20.dp))
        }
        RotuloSeccionProveedor(titulo)
        Spacer(modifier = Modifier.height(12.dp))
        contenido()
    }
}

/**
 * Cabecera de la ficha: monograma, nombre, RUC y fila de acciones Apple.
 */
@Composable
private fun CabeceraProveedorApple(
    proveedor: Proveedor,
    reactivando: Boolean,
    archivarAbierto: Boolean,
    errorContacto: String?,
    onEditar: () -> Unit,
    onAlternarArchivar: () -> Unit,
    onReactivar: () -> Unit,
    onNuevoPedido: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 18.dp)
    ) {
        // Fila 1: Identidad con todo el ancho disponible para nombres largos y RUC
        IdentidadProveedorApple(
            proveedor = proveedor,
            errorContacto = errorContacto,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Fila 2: Barra de acciones dedicada (Nuevo pedido, Editar, Archivar) sin competir por ancho
        AccionesProveedorApple(
            esActivo = proveedor.activo,
            reactivando = reactivando,
            onEditar = onEditar,
            onAlternarArchivar = onAlternarArchivar,
            onReactivar = onReactivar,
            onNuevoPedido = onNuevoPedido
        )
    }
}

/**
 * Identidad del proveedor: squircle con gradiente suave, nombre y badge de estado.
 */
@Composable
private fun IdentidadProveedorApple(
    proveedor: Proveedor,
    errorContacto: String?,
    modifier: Modifier = Modifier
) {
    val iniciales = remember(proveedor.nombre) {
        val palabras = proveedor.nombre.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
        when {
            palabras.size >= 2 -> "${palabras[0].take(1)}${palabras[1].take(1)}".uppercase()
            proveedor.nombre.isNotBlank() -> proveedor.nombre.take(2).uppercase()
            else -> "PR"
        }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            EstiloApple.acento.copy(alpha = 0.18f),
                            EstiloApple.acento.copy(alpha = 0.08f)
                        )
                    )
                )
                .border(
                    BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.22f)),
                    RoundedCornerShape(18.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = iniciales,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = EstiloApple.acento
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = proveedor.nombre,
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = FDColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (proveedor.idFiscal.isNotBlank()) "RUC ${proveedor.idFiscal}" else "Sin RUC",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                InsigniaCapsula(
                    texto = if (proveedor.activo) "Activo" else "Archivado",
                    color = if (proveedor.activo) EstiloApple.verde else EstiloApple.ambar
                )
            }

            errorContacto?.let { aviso ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = aviso,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.rojo
                )
            }

            if (!proveedor.activo) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Proveedor en archivo histórico. Sus compras y saldos están resguardados.",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.ambar
                )
            }
        }
    }
}

/**
 * Barra de acciones de cabecera: nuevo pedido, edición y control de archivado.
 */
@Composable
private fun AccionesProveedorApple(
    esActivo: Boolean,
    reactivando: Boolean,
    onEditar: () -> Unit,
    onAlternarArchivar: () -> Unit,
    onReactivar: () -> Unit,
    onNuevoPedido: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (onNuevoPedido != null && esActivo) {
            BotonPastilla(
                texto = "Nuevo pedido",
                icono = null,
                principal = true,
                onClick = onNuevoPedido
            )
        }

        if (reactivando) {
            BotonPastilla(
                texto = "Reactivando…",
                icono = null,
                principal = true,
                cargando = true,
                habilitado = false,
                onClick = onReactivar
            )
        } else if (!esActivo) {
            BotonPastilla(
                texto = "Reactivar",
                icono = null,
                principal = true,
                onClick = onReactivar
            )
        } else {
            BotonPastilla(
                texto = "Editar",
                icono = null,
                destacado = onNuevoPedido == null,
                onClick = onEditar
            )
        }

        if (esActivo) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista)
                    .clickable { onAlternarArchivar() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "📁",
                    fontSize = 16.sp
                )
            }
        }
    }
}

/**
 * Widget Financiero estilo Apple Wallet: Deuda viva destacada, saldo a favor y mínimo de despacho.
 */
@Composable
private fun SeccionEstadoCuentaApple(
    proveedor: Proveedor,
    deudaPendiente: Double,
    simboloMoneda: String,
    errorEscucha: String?
) {
    val saldoCrudo = proveedor.saldoAFavor
    val saldoAFavor = saldoCrudo.coerceAtLeast(0.0)
    val tieneDeuda = deudaPendiente > 0.01

    BloqueProveedor(titulo = "Estado financiero", conRegla = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(EstiloApple.fondoTarjeta)
                .border(BorderStroke(0.5.dp, EstiloApple.bordeSubbloque), RoundedCornerShape(18.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Métrica Principal: Deuda Pendiente
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DEUDA PENDIENTE",
                        style = EstiloApple.tituloColumna.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            errorEscucha != null -> "Sin datos"
                            tieneDeuda -> "$simboloMoneda " + String.format(Locale.US, "%.2f", deudaPendiente)
                            else -> "Al día"
                        },
                        style = EstiloApple.cifra.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = when {
                            errorEscucha != null -> EstiloApple.ambar
                            tieneDeuda -> EstiloApple.rojo
                            else -> EstiloApple.verde
                        }
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            errorEscucha != null -> "No se pudo leer el estado real"
                            tieneDeuda -> "Facturas pendientes de pago"
                            else -> "Sin facturas pendientes de pago"
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary
                    )
                }

                InsigniaCapsula(
                    texto = if (tieneDeuda) "Con deuda" else "Al día",
                    color = if (tieneDeuda) EstiloApple.rojo else EstiloApple.verde,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            ReglaDocumentoApple(sangria = 0.dp)

            // Sub-métricas: Saldo a favor y Mínimo de despacho
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Saldo a favor
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SALDO A FAVOR",
                        style = EstiloApple.tituloColumna.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$simboloMoneda " + String.format(Locale.US, "%.2f", saldoAFavor),
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (saldoAFavor > 0.01) EstiloApple.verde else FDColors.TextPrimary
                        )
                        if (saldoAFavor > 0.01) {
                            InsigniaCapsula(
                                texto = "Disponible",
                                color = EstiloApple.verde
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (saldoAFavor > 0.01) "Crédito a tu favor" else "Sin saldo disponible",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary
                    )
                }

                // Despacho mínimo
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MÍNIMO DE DESPACHO",
                        style = EstiloApple.tituloColumna.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (proveedor.montoMinimoPedido > 0) {
                            "$simboloMoneda " + String.format(Locale.US, "%.2f", proveedor.montoMinimoPedido)
                        } else {
                            "Libre"
                        },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (proveedor.montoMinimoPedido > 0) "Pedido mínimo exigido" else "Sin pedido mínimo",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }
    }
}

/**
 * Central de contacto táctil Apple: accesos rápidos (WhatsApp, Llamar, Correo) y datos de referencia.
 */
@Composable
private fun SeccionContactoApple(
    proveedor: Proveedor,
    onErrorContacto: (String) -> Unit
) {
    val context = LocalContext.current
    val tieneTelefono = proveedor.telefono.isNotBlank()
    val tieneEmail = proveedor.email.isNotBlank()
    // Una sola forma de decir "no hay dato" en toda la ficha (R3, R25).
    val sinDatos = "Sin datos"

    BloqueProveedor(titulo = "Canales de contacto") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(EstiloApple.fondoTarjeta)
                .border(BorderStroke(0.5.dp, EstiloApple.bordeSubbloque), RoundedCornerShape(18.dp))
        ) {
            // Fila de accesos rápidos táctiles con emojis estilo Apple
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.fondoCabeceraPanel)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // WhatsApp
                BotonAccionRapidaContacto(
                    emoji = "💬",
                    texto = "WhatsApp",
                    color = EstiloApple.verde,
                    fondo = EstiloApple.verde.copy(alpha = 0.12f),
                    habilitado = tieneTelefono,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        try {
                            val tel = proveedor.telefono.replace(" ", "").replace("+", "").replace("-", "")
                            val uri = Uri.parse("https://wa.me/$tel")
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } catch (e: Exception) {
                            onErrorContacto("No se pudo abrir WhatsApp: ${e.message ?: "sin detalle"}")
                        }
                    }
                )

                // Llamar
                BotonAccionRapidaContacto(
                    emoji = "📞",
                    texto = "Llamar",
                    color = EstiloApple.acento,
                    fondo = EstiloApple.acento.copy(alpha = 0.10f),
                    habilitado = tieneTelefono,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        try {
                            val uri = Uri.parse("tel:${proveedor.telefono.replace(" ", "").replace("-", "")}")
                            context.startActivity(Intent(Intent.ACTION_DIAL, uri))
                        } catch (e: Exception) {
                            onErrorContacto("No se pudo iniciar llamada: ${e.message ?: "sin detalle"}")
                        }
                    }
                )

                // Correo
                BotonAccionRapidaContacto(
                    emoji = "✉️",
                    texto = "Correo",
                    color = EstiloApple.purpura,
                    fondo = EstiloApple.purpura.copy(alpha = 0.10f),
                    habilitado = tieneEmail,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        try {
                            val uri = Uri.parse("mailto:${proveedor.email.trim()}")
                            context.startActivity(Intent(Intent.ACTION_SENDTO, uri))
                        } catch (e: Exception) {
                            onErrorContacto("No se pudo abrir correo: ${e.message ?: "sin detalle"}")
                        }
                    }
                )
            }

            if (!tieneTelefono && !tieneEmail) {
                Text(
                    text = "Sin teléfono ni correo. Agrégalos con «Editar ficha» para poder contactar al proveedor.",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.textoMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                )
            }

            ReglaDocumentoApple(sangria = 0.dp)

            // Lista detallada de datos con emojis estilo Apple
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
                FilaDatoContactoApple(
                    emoji = "👤",
                    etiqueta = "Contacto",
                    valor = proveedor.contacto.ifBlank { sinDatos },
                    vacio = proveedor.contacto.isBlank()
                )
                ReglaDocumentoApple(sangria = 32.dp)
                FilaDatoContactoApple(
                    emoji = "📞",
                    etiqueta = "Teléfono",
                    valor = proveedor.telefono.ifBlank { sinDatos },
                    vacio = !tieneTelefono
                )
                ReglaDocumentoApple(sangria = 32.dp)
                FilaDatoContactoApple(
                    emoji = "✉️",
                    etiqueta = "Correo",
                    valor = proveedor.email.ifBlank { sinDatos },
                    vacio = !tieneEmail
                )
                ReglaDocumentoApple(sangria = 32.dp)
                FilaDatoContactoApple(
                    emoji = "📍",
                    etiqueta = "Dirección",
                    valor = proveedor.direccion.ifBlank { sinDatos },
                    vacio = proveedor.direccion.isBlank()
                )
            }
        }
    }
}

/**
 * Botón de acceso rápido de contacto táctil.
 */
@Composable
private fun BotonAccionRapidaContacto(
    emoji: String,
    texto: String,
    color: Color,
    fondo: Color,
    habilitado: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val forma = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .clip(forma)
            .background(if (habilitado) fondo else EstiloApple.fondoPista)
            .clickable(enabled = habilitado, onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = emoji,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (habilitado) color else FDColors.TextTertiary
        )
    }
}

/**
 * Fila de dato informativo de contacto dentro de la tarjeta agrupada.
 */
@Composable
private fun FilaDatoContactoApple(
    emoji: String,
    etiqueta: String,
    valor: String,
    vacio: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = emoji,
            fontSize = 16.sp
        )
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                color = FDColors.TextSecondary
            ),
            modifier = Modifier.width(110.dp)
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.5.sp,
                fontWeight = if (vacio) FontWeight.Normal else FontWeight.Medium
            ),
            // "Sin datos" se lee como ausencia, no como un dato más (R3, R18).
            color = if (vacio) FDColors.TextTertiary else FDColors.TextPrimary,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Gestión de saldo a favor: solo se dibuja cuando existe crédito disponible o saldo que gestionar.
 */
@Composable
private fun SeccionSaldoApple(
    proveedor: Proveedor,
    facturasProveedor: List<FacturaCompra>,
    simboloMoneda: String,
    procesando: Boolean,
    onAplicarCreditoFactura: (String, List<com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras.ConsumoCreditoNota>, String, (Result<Unit>) -> Unit) -> Unit,
    onRegistrarReembolso: (String, List<com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras.ConsumoCreditoNota>, String, (Result<Unit>) -> Unit) -> Unit,
    onDeclararSaldoPerdido: (String, List<com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras.ConsumoCreditoNota>, (Result<Unit>) -> Unit) -> Unit,
    onAbrirFacturaOrigen: (String) -> Unit
) {
    val saldoCrudo = proveedor.saldoAFavor
    // Solo se muestra cuando el proveedor TE DEBE algo: un saldo en cero no
    // aporta nada y ensucia la ficha (R18).
    if (saldoCrudo > 0.01) {
        Spacer(modifier = Modifier.height(24.dp))
        BloqueProveedor(titulo = "Saldo a favor") {
            PanelEstadoCuentaProveedor(
                proveedor = proveedor,
                facturasProveedor = facturasProveedor,
                simboloMoneda = simboloMoneda,
                procesando = procesando,
                onAplicarCreditoFactura = onAplicarCreditoFactura,
                onRegistrarReembolso = onRegistrarReembolso,
                onDeclararSaldoPerdido = onDeclararSaldoPerdido,
                onAbrirFacturaOrigen = onAbrirFacturaOrigen
            )
        }
    } else if (saldoCrudo < -0.01) {
        // Dato inconsistente del servidor: se avisa en una línea, sin un panel
        // entero que confunda a la persona (R3: no se oculta, se explica).
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "El saldo a favor de este proveedor tiene un dato inconsistente. Avisa a soporte.",
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = EstiloApple.rojo,
            modifier = Modifier.fillMaxWidth()
        )
    }
}


/**
 * Estado vacío cuando el proveedor no tiene productos vinculados.
 */
@Composable
private fun EstadoVacioProductosApple(proveedor: Proveedor) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EstiloApple.fondoTarjeta)
            .border(BorderStroke(0.5.dp, EstiloApple.bordeSubbloque), RoundedCornerShape(16.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Inventory2,
                contentDescription = null,
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = if (proveedor.activo) {
                "Aún no hay productos vinculados"
            } else {
                "Este proveedor archivado no tiene productos"
            },
            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary
        )
        Text(
            text = if (proveedor.activo) {
                "Vincula los medicamentos o insumos que le compras para incluirlos en sus sugerencias de pedido."
            } else {
                "No registra catálogo de productos asociado."
            },
            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Tarjeta Inset Grouped contenedora de la lista de productos vinculados en tabla compacta Apple.
 */
@Composable
private fun CardProductosApple(
    productos: List<PharmProduct>,
    simboloMoneda: String,
    onSolicitarCambiarProducto: (PharmProduct) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EstiloApple.fondoTarjeta)
            .border(BorderStroke(0.5.dp, EstiloApple.bordeSubbloque), RoundedCornerShape(16.dp))
    ) {
        // Encabezados discretos de columna (PRODUCTO, STOCK, COSTO, ···)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoCabeceraPanel)
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PRODUCTO",
                style = EstiloApple.tituloColumna.copy(fontSize = 10.5.sp),
                color = FDColors.TextSecondary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "STOCK",
                style = EstiloApple.tituloColumna.copy(fontSize = 10.5.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.End,
                modifier = Modifier.width(72.dp)
            )
            Text(
                text = "COSTO",
                style = EstiloApple.tituloColumna.copy(fontSize = 10.5.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.End,
                modifier = Modifier.width(92.dp)
            )
            Box(
                modifier = Modifier.width(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "···",
                    style = EstiloApple.tituloColumna.copy(fontSize = 11.sp),
                    color = FDColors.TextSecondary
                )
            }
        }

        ReglaDocumentoApple(sangria = 0.dp)

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
        ) {
            itemsIndexed(productos, key = { _, prod -> prod.id }) { indice, producto ->
                if (indice > 0) {
                    ReglaDocumentoApple(sangria = 16.dp)
                }
                FilaProductoProveedorApple(
                    producto = producto,
                    simboloMoneda = simboloMoneda,
                    onCambiar = { onSolicitarCambiarProducto(producto) }
                )
            }
        }
    }
}

/**
 * Fila compacta de producto (48.dp) dentro del Inset Grouped con pastilla de stock, costo y botón contextual [ ··· ].
 */
@Composable
private fun FilaProductoProveedorApple(
    producto: PharmProduct,
    simboloMoneda: String,
    onCambiar: () -> Unit
) {
    val especificacion = listOfNotNull(
        producto.empaque.takeIf { it.isNotBlank() },
        "${producto.content} ${producto.contentUnit}".takeIf { producto.content.isNotBlank() }
    ).joinToString(" · ")

    val stockBajo = producto.stock <= producto.minStock && producto.minStock > 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Columna 1: Nombre y presentación
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = producto.name,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (especificacion.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = especificacion,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Columna 2: Pastilla de stock (stock <= minStock en ámbar suave, caso contrario en neutro)
        Box(
            modifier = Modifier.width(72.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (stockBajo) EstiloApple.ambar.copy(alpha = 0.14f) else EstiloApple.fondoPista
            ) {
                Text(
                    text = "${producto.stock} u",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (stockBajo) EstiloApple.ambar else FDColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // Columna 3: Costo unitario
        Column(
            modifier = Modifier.width(92.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (producto.purchasePrice > 0) {
                    "$simboloMoneda ${String.format(Locale.US, "%.2f", producto.purchasePrice)}"
                } else {
                    "—"
                },
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = FDColors.TextPrimary,
                maxLines = 1
            )
            Text(
                text = "c/u",
                style = EstiloApple.auxiliar.copy(fontSize = 10.sp),
                color = FDColors.TextSecondary
            )
        }

        // Columna 4: Botón contextual sutil [ ··· ]
        Box(
            modifier = Modifier.width(36.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista)
                    .clickable(onClick = onCambiar),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MoreHoriz,
                    contentDescription = "Opciones del producto",
                    tint = EstiloApple.grafito,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
