package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.logica.proveedorDeProducto
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PanelDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ReglaDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Columna izquierda de la pestaña Proveedores: Directorio Comercial.
 *
 * Comparte el mismo lenguaje visual que la ficha de la derecha: **dos mitades
 * de la misma composición**. El buscador y los filtros viven sobre el fondo de
 * la página (sin cajas) y la lista es UNA superficie continua con líneas de
 * pelo entre filas.
 *
 * El riel se ensancha y respira: en un ancho corto el buscador, los tres
 * filtros con sus contadores y el nombre + RUC de cada fila se leían
 * apretados, y con el nombre del proveedor a la vista lo que importa es
 * poder leerlo de un vistazo.
 *
 * Responsabilidad:
 * - Búsqueda de proveedores en tiempo real por nombre, RUC o contacto.
 * - Filtros rápidos: Activos, Con Saldo y Archivados.
 * - Banner informativo para migrar productos legados si existen.
 * - Renderizado de la lista delegando cada fila a [FilaProveedorDirectorio].
 *
 * @param anchoRiel Ancho del riel izquierdo, calculado por el padre según el tamaño de la pantalla.
 */
@Composable
fun PanelDirectorioProveedores(
    proveedores: List<Proveedor>,
    proveedorSeleccionadoId: String?,
    todosLosProductos: List<PharmProduct>,
    todosLosProveedores: List<Proveedor>,
    listaState: LazyListState,
    onSeleccionarProveedor: (String) -> Unit,
    onCrearProveedor: () -> Unit,
    onMigrarProductosLegados: ((Boolean, String) -> Unit) -> Unit,
    onAvisoContexto: (String) -> Unit,
    anchoRiel: Dp = 340.dp,
    modifier: Modifier = Modifier
) {
    var busquedaProveedor by remember { mutableStateOf("") }
    var filtroRapido by remember { mutableStateOf("ACTIVOS") } // "ACTIVOS" | "CON_SALDO" | "ARCHIVADOS"
    var migrandoLegados by remember { mutableStateOf(false) }

    val productosLegadosPendientes = remember(todosLosProductos, todosLosProveedores) {
        todosLosProductos.count { p ->
            p.proveedorId.trim().isBlank() && proveedorDeProducto(p, todosLosProveedores) != null
        }
    }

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

    Column(
        modifier = modifier
            .width(anchoRiel)
            .fillMaxHeight()
            .background(EstiloApple.fondoTarjeta, RoundedCornerShape(14.dp))
            .border(0.5.dp, if (FDColors.isDark) FDColors.BorderStrong else FDColors.Border, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── Acción principal: crear proveedor, en posición cómoda y clara ──
        BotonPastilla(
            texto = "Nuevo proveedor",
            icono = Icons.Default.Add,
            principal = true,
            onClick = onCrearProveedor,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(4.dp))


        // ── Buscador: pista alta para que escribir sea cómodo ──
        BuscadorApple(
            texto = busquedaProveedor,
            onTextoCambiado = { busquedaProveedor = it },
            marcador = "Buscar droguería, RUC o contacto",
            modifier = Modifier.fillMaxWidth(),
            altoMin = 44.dp
        )

        // ── Filtros rápidos: con altura para que los contadores respiren ──
        SegmentoAppleControl(
            segmentos = listOf(
                SegmentoApple(clave = "ACTIVOS", etiqueta = "Activos", conteo = cantActivos),
                SegmentoApple(clave = "CON_SALDO", etiqueta = "Con saldo", conteo = cantConSaldo),
                SegmentoApple(clave = "ARCHIVADOS", etiqueta = "Archivados", conteo = cantArchivados)
            ),
            seleccionado = filtroRapido,
            onSeleccion = { filtroRapido = it },
            modifier = Modifier.fillMaxWidth(),
            colorPista = EstiloApple.fondoCampo,
            altoMinSegmento = 38.dp
        )

        // ── Banner de productos legados pendientes de vinculación ──
        if (productosLegadosPendientes > 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.ambar.copy(alpha = 0.10f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = EstiloApple.ambar,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$productosLegadosPendientes por vincular",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary
                    )
                }
                Text(
                    text = "Coinciden con droguerías activas por texto antiguo.",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
                BotonPastilla(
                    texto = if (migrandoLegados) "Vinculando…" else "Vincular ahora",
                    icono = Icons.Default.Bolt,
                    habilitado = !migrandoLegados,
                    cargando = migrandoLegados,
                    onClick = {
                        if (!migrandoLegados) {
                            migrandoLegados = true
                            onMigrarProductosLegados { _, msg ->
                                migrandoLegados = false
                                onAvisoContexto(msg)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (proveedoresFiltrados.isEmpty()) {
            // Escenario "todo archivado": sin activos que mostrar, se informa con calma
            // y se da salida directa al archivo histórico o a registrar uno nuevo (R18, R22).
            val hayBusquedaActiva = busquedaProveedor.isNotBlank()
            val soloArchivados = !hayBusquedaActiva && cantActivos == 0 && cantArchivados > 0
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    EstadoVacioApple(
                        icono = if (soloArchivados) Icons.Default.Archive else Icons.Default.SearchOff,
                        titulo = when {
                            soloArchivados -> "No hay proveedores activos"
                            proveedores.isEmpty() -> "Aún no hay proveedores"
                            else -> "Sin resultados"
                        },
                        detalle = when {
                            soloArchivados -> "Ahora mismo todos están archivados. Puedes revisar el archivo histórico o registrar uno nuevo."
                            proveedores.isEmpty() -> "Toca el botón + para crear el primero y empezar."
                            hayBusquedaActiva -> "No se encontró \"$busquedaProveedor\"."
                            else -> "No hay proveedores con el filtro seleccionado."
                        }
                    )
                    if (soloArchivados) {
                        BotonPastilla(
                            texto = "Ver archivados ($cantArchivados)",
                            icono = Icons.Default.Archive,
                            principal = true,
                            onClick = { filtroRapido = "ARCHIVADOS" },
                            modifier = Modifier.fillMaxWidth()
                        )
                        BotonPastilla(
                            texto = "Nuevo proveedor",
                            icono = Icons.Default.Add,
                            onClick = onCrearProveedor,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (proveedores.isNotEmpty() && (hayBusquedaActiva || filtroRapido != "ACTIVOS")) {
                        BotonPastilla(
                            texto = "Restaurar filtro",
                            icono = Icons.Default.Refresh,
                            onClick = {
                                busquedaProveedor = ""
                                filtroRapido = "ACTIVOS"
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            // ── Lista: una sola superficie continua con líneas de pelo ──
            PanelDocumentoApple(modifier = Modifier.fillMaxWidth().weight(1f)) {
                LazyColumn(
                    state = listaState,
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    itemsIndexed(proveedoresFiltrados, key = { _, prov -> prov.id }) { indice, prov ->
                        FilaProveedorDirectorio(
                            proveedor = prov,
                            estaSeleccionado = prov.id == (proveedorSeleccionadoId ?: ""),
                            onSeleccionar = { onSeleccionarProveedor(prov.id) }
                        )
                        if (indice < proveedoresFiltrados.lastIndex) {
                            ReglaDocumentoApple(sangria = 56.dp)
                        }
                    }
                }
            }
        }
    }
}
