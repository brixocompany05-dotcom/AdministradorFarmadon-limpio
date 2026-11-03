package com.app.administradorfarmadon.analitica_reportes.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.caja.ui.AnaliticaCajaSection
import com.app.administradorfarmadon.analitica_reportes.clientes.ui.AnaliticaClientesSection
import com.app.administradorfarmadon.analitica_reportes.compras.ui.AnaliticaComprasSection
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.AnaliticaInventarioSection
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaUiState
import com.app.administradorfarmadon.analitica_reportes.modelo.FuenteDatos
import com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui.AnaliticaRentabilidadSection
import com.app.administradorfarmadon.analitica_reportes.resumen.ui.AnaliticaResumenSection
import com.app.administradorfarmadon.analitica_reportes.ventas.ui.AnaliticaVentasSection
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * PESTAÑA 1: ANALÍTICA ("¿Cómo está funcionando mi farmacia?")
 *
 * Muestra las subsecciones de analítica con datos reales y alta densidad útil (R8/R12).
 * Sigue el patrón UDF y Freno F3 propagando [monedaSimbolo] hacia cada sección hija.
 * Administra el drill-down y modal de facturas de compra según el modelo Padre-Hijos (R25).
 *
 * @param uiState Estado global observable del módulo de analítica.
 * @param periodo Texto descriptivo del período vigente.
 * @param subSeccionSeleccionada Subsección visible activa (RESUMEN, VENTAS, CAJA, etc.).
 * @param onSeleccionarSubSeccion Callback para conmutar la subsección visible.
 * @param sedeNombre Nombre de la sede evaluada.
 * @param s Medidas adaptativas de la pantalla.
 * @param monedaSimbolo Símbolo monetario del contrato del negocio (Freno F3).
 * @param onBuscarComprobante Callback para auditoría de comprobante por número.
 * @param onVerDetalleVenta Callback para abrir el detalle de una venta.
 * @param onReintentar Callback para reintentar la carga en caso de fallo.
 * @param onSeleccionarSede Callback para cambiar de sede.
 * @param onSeleccionarFacturaCompra Callback UDF invocado al seleccionar una factura para auditoría.
 * @param onCerrarDetalleFacturaCompra Callback UDF invocado al cerrar el diálogo de factura.
 * @param modifier Modificador de diseño Compose.
 */
@Composable
fun PestanaAnalitica(
    uiState: AnaliticaUiState,
    periodo: String,
    subSeccionSeleccionada: String = "RESUMEN",
    onSeleccionarSubSeccion: (String) -> Unit = {},
    sedeNombre: String = "Todas las sedes",
    s: MedidaAdaptativa,
    monedaSimbolo: String = (uiState as? AnaliticaUiState.Exito)?.monedaSimbolo ?: "S/",
    onBuscarComprobante: (String) -> Unit = {},
    onVerDetalleVenta: (Venta) -> Unit = {},
    onReintentar: () -> Unit = {},
    onSeleccionarSede: (String) -> Unit = {},
    onSeleccionarFacturaCompra: (FacturaCompra) -> Unit = {},
    onCerrarDetalleFacturaCompra: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // ── WORKSPACE DE CONTENIDO CON ESTADOS HONESTOS (R3 / R8 / R9) ─────────
    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        when (uiState) {
            is AnaliticaUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = EstiloApple.acento,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "Consolidando las métricas del período…",
                            style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
                        )
                    }
                }
            }

            is AnaliticaUiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AvisoApple(
                        icono = Icons.Default.ErrorOutline,
                        colorIcono = EstiloApple.rojo,
                        titulo = "No pudimos cargar la analítica",
                        texto = uiState.mensaje
                    )
                    BotonPastilla(
                        texto = "Reintentar",
                        onClick = onReintentar,
                        icono = Icons.Default.Refresh,
                        principal = true,
                        modifier = Modifier.height(44.dp)
                    )
                }
            }

            is AnaliticaUiState.Exito -> {
                // Transición 2026: la sección entra con un fundido y un
                // desplazamiento mínimo y FIJO (220 ms, sin rebotes).
                AnimatedContent(
                    targetState = subSeccionSeleccionada,
                    transitionSpec = {
                        (fadeIn(tween(200)) + slideInVertically(tween(220)) { 24 }) togetherWith
                            (fadeOut(tween(140)) + slideOutVertically(tween(180)) { -24 })
                    },
                    label = "AnaliticaSubSectionTransition"
                ) { sub ->
                    val errSub = when (sub) {
                        "INVENTARIO" -> uiState.fuentesFallidas[FuenteDatos.INVENTARIO]
                        "COMPRAS" -> uiState.fuentesFallidas[FuenteDatos.COMPRAS]
                        "CAJA" -> uiState.fuentesFallidas[FuenteDatos.CAJA]
                        else -> null
                    }

                    if (errSub != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AvisoApple(
                                icono = Icons.Default.ErrorOutline,
                                colorIcono = EstiloApple.rojo,
                                titulo = "Esta sección no se pudo sincronizar",
                                texto = "Las ventas y la caja de la farmacia no están afectadas."
                            )
                            BotonPastilla(
                                texto = "Reintentar sincronización",
                                onClick = onReintentar,
                                icono = Icons.Default.Refresh,
                                principal = true,
                                modifier = Modifier.height(44.dp)
                            )
                        }
                    } else {
                        when (sub) {
                            "RESUMEN" -> AnaliticaResumenSection(
                                metricas = uiState.metricas,
                                estadoResultado = uiState.estadoResultado,
                                dineroYCaja = uiState.dineroYCaja,
                                alertasVerdad = uiState.alertasVerdad,
                                compras = uiState.compras,
                                periodo = periodo,
                                sedeNombre = sedeNombre,
                                s = s,
                                esVacio = uiState.esVacio,
                                monedaSimbolo = monedaSimbolo,
                                onNavegarSubSeccion = onSeleccionarSubSeccion
                            )
                            "VENTAS" -> AnaliticaVentasSection(
                                ventas = uiState.listaVentas,
                                devoluciones = uiState.listaDevoluciones,
                                metricas = uiState.metricas,
                                periodo = periodo,
                                sedeNombre = sedeNombre,
                                s = s,
                                monedaSimbolo = monedaSimbolo,
                                onVerDetalleVenta = onVerDetalleVenta
                            )
                            "CAJA" -> AnaliticaCajaSection(
                                metricas = uiState.metricas,
                                estadoCaja = uiState.estadoCaja,
                                historialSesiones = uiState.historialSesionesCaja,
                                movimientos = uiState.listaMovimientosCaja,
                                periodo = periodo,
                                sedeNombre = sedeNombre,
                                metodosConfigurados = uiState.metodosConfigurados,
                                s = s,
                                monedaSimbolo = monedaSimbolo,
                                onNavegarSubSeccion = onSeleccionarSubSeccion
                            )
                            "RENTABILIDAD" -> AnaliticaRentabilidadSection(
                                rentabilidad = uiState.rentabilidad,
                                estadoResultado = uiState.estadoResultado,
                                tieneCostosEstimados = uiState.metricas.tieneCostosEstimados,
                                periodo = periodo,
                                sedeNombre = sedeNombre,
                                s = s,
                                monedaSimbolo = monedaSimbolo
                            )
                            "INVENTARIO" -> AnaliticaInventarioSection(
                                inventario = uiState.inventario,
                                periodo = periodo,
                                sedeNombre = sedeNombre,
                                s = s,
                                monedaSimbolo = monedaSimbolo
                            )
                            "COMPRAS" -> AnaliticaComprasSection(
                                compras = uiState.compras,
                                periodo = periodo,
                                sedeNombre = sedeNombre,
                                s = s,
                                monedaSimbolo = monedaSimbolo,
                                facturaSeleccionada = uiState.facturaCompraSeleccionada,
                                onSeleccionarFactura = onSeleccionarFacturaCompra,
                                onCerrarDetalleFactura = onCerrarDetalleFacturaCompra
                            )
                            "CLIENTES" -> AnaliticaClientesSection(
                                clientes = uiState.clientes,
                                periodo = periodo,
                                sedeNombre = sedeNombre,
                                s = s,
                                monedaSimbolo = monedaSimbolo
                            )
                            else -> AnaliticaResumenSection(
                                metricas = uiState.metricas,
                                estadoResultado = uiState.estadoResultado,
                                dineroYCaja = uiState.dineroYCaja,
                                alertasVerdad = uiState.alertasVerdad,
                                compras = uiState.compras,
                                periodo = periodo,
                                sedeNombre = sedeNombre,
                                s = s,
                                esVacio = uiState.esVacio,
                                monedaSimbolo = monedaSimbolo,
                                onNavegarSubSeccion = onSeleccionarSubSeccion
                            )
                        }
                    }
                }
            }
        }
    }
}
