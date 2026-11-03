package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.logica.haceCuantoTexto
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.describirChipPresenciaHumana
import com.app.administradorfarmadon.compras.modelo.identificadorPresenciaActual
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ReglaDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Tarjeta de orden de compra en camino o entrega parcial, con el aire Apple SaaS iPadOS.
 *
 * Superficie flotante con borde fino (#E2E8F0), esquinas generosas (16dp),
 * elevación sutil y bloques limpios de métricas y manifiesto de carga.
 *
 * @param pedido Orden de compra enviada ([PedidoCompra]).
 * @param simboloMoneda Símbolo monetario para formatear costos de recepciones.
 * @param onRecibirMercaderia Callback al iniciar la recepción física.
 * @param onAbrirDetalle Callback opcional para abrir el detalle completo.
 */
@Composable
fun TarjetaPedidoEnviado(
    pedido: PedidoCompra,
    simboloMoneda: String,
    onRecibirMercaderia: () -> Unit,
    onAbrirDetalle: (() -> Unit)? = null
) {
    var expandirHistorial by remember { mutableStateOf(false) }

    val esParcial = pedido.estado == "ENTREGA_PARCIAL"
    val unidadesPendientes = pedido.totalUnidadesPendientes
    val unidadesRecibidas = pedido.totalUnidadesRecibidas

    val miIdentificador = remember { identificadorPresenciaActual() }
    val ahoraMs = HoraServidor.ahoraMs()
    val hayPresenciaAjena = pedido.presenciaAjenaActiva(miIdentificador, ahoraMs)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            // ── 1. Encabezado de la Orden: Proveedor con código ORD y Badge de Estado ──
            val textoNumeroOrden = remember(pedido.numeroOrden) {
                val limpia = pedido.numeroOrden.trim()
                when {
                    limpia.isBlank() -> "ORD-SIN-NÚMERO"
                    limpia.startsWith("ORD-", ignoreCase = true) -> limpia
                    else -> "ORD-$limpia"
                }
            }

            val fondoBadgeEstado = if (esParcial) {
                if (FDColors.isDark) Color(0xFF78350F).copy(alpha = 0.5f) else Color(0xFFFEF3C7)
            } else {
                if (FDColors.isDark) Color(0xFF0C4A6E).copy(alpha = 0.5f) else Color(0xFFE0F2FE)
            }
            val textoBadgeEstado = if (esParcial) {
                if (FDColors.isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
            } else {
                if (FDColors.isDark) Color(0xFF38BDF8) else Color(0xFF0369A1)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = pedido.proveedorNombre,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (FDColors.isDark) Color(0xFF0C4A6E).copy(alpha = 0.5f) else Color(0xFFE0F2FE)
                    ) {
                        Text(
                            text = textoNumeroOrden,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (FDColors.isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = fondoBadgeEstado
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (esParcial) Icons.Default.Inventory2 else Icons.Default.LocalShipping,
                            contentDescription = null,
                            tint = textoBadgeEstado,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (esParcial) "Entrega parcial" else "En camino",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = textoBadgeEstado
                        )
                    }
                }
            }

            // Presencia de otra terminal sobre la misma orden (R26 Concurrencia multiusuario)
            if (hayPresenciaAjena) {
                InsigniaCapsula(
                    texto = describirChipPresenciaHumana(
                        pedido.recepcionEditandoPor,
                        miIdentificador
                    ),
                    color = EstiloApple.ambar
                )
            }

            val antiguedadTexto = if (pedido.fechaEmisionMs > 0) {
                haceCuantoTexto(pedido.fechaEmisionMs, ahoraMs)
            } else {
                ""
            }

            // ── 2. Bloque de Métricas Clave (Costo Estimado y Fecha de Envío) ──
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = EstiloApple.fondoSubbloque,
                border = BorderStroke(1.dp, EstiloApple.bordeSubbloque)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Columna Costo Estimado
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "COSTO ESTIMADO",
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                            color = EstiloApple.textoSecundario
                        )
                        Text(
                            text = if (pedido.totalInversion > 0.01) {
                                "$simboloMoneda ${String.format(Locale.US, "%.2f", pedido.totalInversion)}"
                            } else {
                                "$simboloMoneda 0.00"
                            },
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                            color = EstiloApple.textoTitulo
                        )
                        Text(
                            text = if (esParcial) "Pendiente liquidar" else "Por liquidar en recepción",
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                            color = EstiloApple.textoMuted
                        )
                    }

                    // Columna Fecha de Envío
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "FECHA DE ENVÍO",
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                            color = EstiloApple.textoSecundario
                        )
                        Text(
                            text = pedido.fechaEmision.ifBlank { "Hoy" },
                            style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                            color = EstiloApple.textoTitulo
                        )
                        Text(
                            text = if (antiguedadTexto.isNotBlank()) "$antiguedadTexto en ruta" else "Recién despachado",
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                            color = EstiloApple.textoMuted
                        )
                    }
                }
            }

            // ── 3. Previsualización de Mercadería (Manifiesto del cargamento) ──
            if (pedido.items.isNotEmpty()) {
                val itemPrincipal = pedido.items.first()
                val adicionales = pedido.items.size - 1
                val fondoCargoBox = if (FDColors.isDark) Color(0xFF141416) else Color.White
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = fondoCargoBox,
                    border = BorderStroke(1.dp, EstiloApple.bordeSubbloque)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (FDColors.isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Medication,
                                    contentDescription = null,
                                    tint = if (FDColors.isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (adicionales > 0) {
                                    "${itemPrincipal.productoNombre} (${itemPrincipal.cantidad} ${itemPrincipal.presentacion}) + $adicionales más"
                                } else {
                                    "${itemPrincipal.productoNombre} (${itemPrincipal.cantidad} ${itemPrincipal.presentacion})"
                                },
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.textoTitulo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE2E8F0)
                        ) {
                            Text(
                                text = if (esParcial) "$unidadesRecibidas de ${pedido.totalUnidades} und" else "${pedido.totalUnidades} und",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF334155),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // ── 4. Acciones Verticales de la Orden ──
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                BotonPastilla(
                    texto = if (esParcial) "Recibir faltantes" else "Recibir mercadería",
                    onClick = onRecibirMercaderia,
                    principal = true,
                    habilitado = !hayPresenciaAjena,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                )
                if (onAbrirDetalle != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .toqueApple(enabled = true, onClick = onAbrirDetalle),
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Ver detalle de la orden",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.textoSecundario
                            )
                        }
                    }
                }
            }

            // ── 5. Trazabilidad de entregas previas (si existen) ──
            if (pedido.recepciones.isNotEmpty()) {
                SeccionEntregasAnteriores(
                    recepciones = pedido.recepciones,
                    simboloMoneda = simboloMoneda,
                    expandido = expandirHistorial,
                    onToggleExpandir = { expandirHistorial = !expandirHistorial }
                )
            }
        }
    }
}

/**
 * Acordeón limpio de recepciones previas para trazabilidad física.
 */
@Composable
private fun SeccionEntregasAnteriores(
    recepciones: List<com.app.administradorfarmadon.compras.modelo.RecepcionEntrega>,
    simboloMoneda: String,
    expandido: Boolean,
    onToggleExpandir: () -> Unit
) {
    HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 1.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toqueApple(enabled = true, onClick = onToggleExpandir)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
            contentDescription = null,
            tint = EstiloApple.acento,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "Entregas anteriores",
            style = EstiloApple.auxiliar.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            ),
            color = EstiloApple.textoTitulo,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "${recepciones.size}",
            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
            color = EstiloApple.textoMuted
        )
        Icon(
            imageVector = if (expandido) {
                Icons.Default.ExpandLess
            } else {
                Icons.Default.ExpandMore
            },
            contentDescription = null,
            tint = EstiloApple.textoMuted,
            modifier = Modifier.size(16.dp)
        )
    }

    AnimatedVisibility(visible = expandido) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (rec in recepciones) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = EstiloApple.fondoSubbloque,
                    border = BorderStroke(1.dp, EstiloApple.bordeSubbloque)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Factura ${rec.numeroFactura} · $simboloMoneda " +
                                String.format(
                                    Locale.US,
                                    "%.2f",
                                    rec.items.sumOf { it.costoTotalReal }
                                ),
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = EstiloApple.textoTitulo
                        )
                        Text(
                            text = rec.fechaLegible,
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = EstiloApple.textoSecundario
                        )
                    }
                }
            }
        }
    }
}
