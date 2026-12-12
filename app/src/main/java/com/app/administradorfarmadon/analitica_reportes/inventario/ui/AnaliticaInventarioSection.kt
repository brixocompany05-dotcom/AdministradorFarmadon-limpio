package com.app.administradorfarmadon.analitica_reportes.inventario.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.PanelMercaderiaInmovilizada
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.PanelPrincipiosInventario
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.PanelQuiebresStock
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.SemaforoVencimientosSection
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Submódulo: Inventario.
 * Diseño Bento en 2 columnas estilo Apple HIG 2026 sin pestañas dobles ni semáforos:
 * - Izquierda: Capital en stock (con barra de rotación) + Lotes próximos a vencer.
 * - Derecha: Productos por reponer + Productos sin movimiento (+ principios activos si hay).
 */
@Composable
fun AnaliticaInventarioSection(
    inventario: InventarioAnalytics,
    periodo: String = "Período actual",
    sedeNombre: String = "",
    s: MedidaAdaptativa,
    monedaSimbolo: String = "S/"
) {
    val sim = monedaSimbolo
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (inventario.productosSinCostoDefinido > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.ambar.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${inventario.productosSinCostoDefinido} producto(s) tienen stock físico pero costo $sim 0.00; no suman al valorizado hasta registrar su costo.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = EstiloApple.textoTitulo
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (maxWidth >= 820.dp) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // ── COLUMNA IZQUIERDA: CAPITAL + LOTES PRÓXIMOS A VENCER ──
                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TarjetaCapitalInventario(
                            inventario = inventario,
                            sim = sim
                        )
                        SemaforoVencimientosSection(
                            inventario = inventario,
                            monedaSimbolo = sim,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // ── COLUMNA DERECHA: POR REPONER + SIN MOVIMIENTO ──
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PanelQuiebresStock(
                            inventario = inventario,
                            monedaSimbolo = sim,
                            modifier = Modifier.fillMaxWidth()
                        )
                        PanelMercaderiaInmovilizada(
                            inventario = inventario,
                            monedaSimbolo = sim,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (inventario.porPrincipio.isNotEmpty()) {
                            PanelPrincipiosInventario(
                                inventario = inventario,
                                monedaSimbolo = sim
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TarjetaCapitalInventario(inventario = inventario, sim = sim)
                    SemaforoVencimientosSection(inventario = inventario, monedaSimbolo = sim)
                    PanelQuiebresStock(inventario = inventario, monedaSimbolo = sim, modifier = Modifier.fillMaxWidth())
                    PanelMercaderiaInmovilizada(inventario = inventario, monedaSimbolo = sim, modifier = Modifier.fillMaxWidth())
                    if (inventario.porPrincipio.isNotEmpty()) {
                        PanelPrincipiosInventario(inventario = inventario, monedaSimbolo = sim)
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaCapitalInventario(
    inventario: InventarioAnalytics,
    sim: String
) {
    val pctRotacion = inventario.tasaRotacionPorcentaje.toInt().coerceIn(0, 100)
    val fracRotacion = (pctRotacion / 100f).coerceIn(0f, 1f)

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "CAPITAL EN STOCK",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp, letterSpacing = 0.4.sp),
                        color = EstiloApple.textoMuted
                    )
                    Text(
                        text = "$sim %.2f".format(Locale.US, inventario.valorInventarioTotal),
                        style = EstiloApple.cifra.copy(fontSize = 26.sp, fontFeatureSettings = "tnum"),
                        color = EstiloApple.textoTitulo
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "$pctRotacion% en rotación",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoTitulo
                    )
                    Text(
                        text = "Sin movimiento: $sim %.2f".format(Locale.US, inventario.capitalInmovilizado),
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoMuted
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(EstiloApple.fondoPista)
            ) {
                if (fracRotacion > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fracRotacion)
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(EstiloApple.verde.copy(alpha = 0.75f))
                    )
                }
            }
        }
    }
}
