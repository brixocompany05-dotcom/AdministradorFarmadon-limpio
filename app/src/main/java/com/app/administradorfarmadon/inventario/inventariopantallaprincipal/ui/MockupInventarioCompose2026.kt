package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * MOCKUP COMPOSE REAL: Inventario y Stock — Estilo Apple iOS/iPadOS 2026 (Lenguaje Humano + System HIG)
 *
 * Sigue estrictamente:
 *  1. Lenguaje Humano Nivel Apple (Cero tecnicismos ni Mayúsculas agresivas).
 *  2. Estilo de Botones e Íconos iOS Nativos (Botonería redondeada System Gray / Solid White).
 *  3. Inset Grouped Table de Vidrio Oscuro estilo Apple Settings / Health.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MockupInventarioScreen2026(
    modifier: Modifier = Modifier,
    onProductClick: (String) -> Unit = {},
    onNuevoProducto: () -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedProductId by remember { mutableStateOf<String?>("2") }

    val productosDemo = remember {
        listOf(
            DemoProduct("1", "Coca Cola 1.5 L", "775123456001", "Bebidas", stockFisico = 0, stockMinimo = 12, venceLote = "Dic 2026 · Lote L-2201"),
            DemoProduct("2", "Panadol Antigripal", "775123456002", "Analgésicos", stockFisico = 5, stockMinimo = 10, venceLote = "Oct 2026 · Lote L-9921"),
            DemoProduct("3", "Amoxicilina 500mg", "775123456003", "Antibióticos", stockFisico = 120, stockMinimo = 20, venceLote = "Ago 2027 · Lote L-8812"),
            DemoProduct("4", "Sprite 500ml", "775123456004", "Bebidas", stockFisico = 0, stockMinimo = 24, venceLote = "Nov 2026 · Lote L-1011"),
            DemoProduct("5", "Paracetamol 500mg", "775123456005", "Analgésicos", stockFisico = 45, stockMinimo = 15, venceLote = "May 2027 · Lote L-4040")
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF000000)) // Apple True Black
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ═════════════════════════════════════════════════════════════════════════
        // 1. IPADOS TOP TOOLBAR (Apple Search Bar + iOS System Buttons)
        // ═════════════════════════════════════════════════════════════════════════
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Buscador Integrado Estilo Apple iOS (40dp de alto, bordes suaves de 10dp)
            Surface(
                color = Color(0xFF1C1C1E),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.8.dp, Color(0xFF2C2C2E)),
                modifier = Modifier
                    .width(360.dp)
                    .height(40.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = Color(0xFF8E8E93),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (searchQuery.isBlank()) "Buscar por nombre, código o lote…" else searchQuery,
                        style = FDType.Body.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Normal),
                        color = if (searchQuery.isBlank()) Color(0xFF8E8E93) else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Derecha: Botón Filtros (System Gray) + Botón Primario (+ Nuevo Producto)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Botón Filtros Estilo iOS (System Gray #1C1C1E)
                Surface(
                    onClick = {},
                    color = Color(0xFF1C1C1E),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, Color(0xFF2C2C2E)),
                    modifier = Modifier.height(40.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Filtros (1)",
                            style = FDType.Label.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }

                // Botón Primario Estilo Apple (Blanco Puro con Texto Negro)
                Surface(
                    onClick = onNuevoProducto,
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Nuevo producto",
                            style = FDType.Label.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = Color.Black
                        )
                    }
                }
            }
        }

        // ═════════════════════════════════════════════════════════════════════════
        // 2. CINTA DE MÉTRICAS CON LENGUAJE HUMANO (1 sola línea de 38dp de alto)
        // ═════════════════════════════════════════════════════════════════════════
        Surface(
            color = Color(0xFF1C1C1E),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(0.8.dp, Color(0xFF2C2C2E)),
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ItemMetricaHumana("Valor del stock", "S/ 48,250.00")
                VerticalDivider(color = Color(0xFF2C2C2E), thickness = 0.5.dp, modifier = Modifier.height(18.dp))

                ItemMetricaHumana("Productos activos", "1,280")
                VerticalDivider(color = Color(0xFF2C2C2E), thickness = 0.5.dp, modifier = Modifier.height(18.dp))

                ItemMetricaHumana("Presentaciones", "3,420")
                VerticalDivider(color = Color(0xFF2C2C2E), thickness = 0.5.dp, modifier = Modifier.height(18.dp))

                ItemMetricaHumana("Próximos a vencer", "12 Lotes")
                VerticalDivider(color = Color(0xFF2C2C2E), thickness = 0.5.dp, modifier = Modifier.height(18.dp))

                ItemMetricaHumana("Sin stock", "4 productos")
                VerticalDivider(color = Color(0xFF2C2C2E), thickness = 0.5.dp, modifier = Modifier.height(18.dp))

                ItemMetricaHumana("Por agotarse", "8 productos")
            }
        }

        // ═════════════════════════════════════════════════════════════════════════
        // 3. TABLA PRINCIPAL IPADOS INSET GROUPED CARD (Estilo Apple Settings/Health)
        // ═════════════════════════════════════════════════════════════════════════
        Surface(
            color = Color(0xFF1C1C1E),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.8.dp, Color(0xFF2C2C2E)),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                // Sticky Header Estilo Apple iOS (#2C2C2E Surface)
                stickyHeader(key = "header") {
                    Surface(
                        color = Color(0xFF2C2C2E),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Nombre", style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFF8E8E93), modifier = Modifier.weight(2.2f))
                            Text("Código", style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFF8E8E93), textAlign = TextAlign.Center, modifier = Modifier.weight(1.4f))
                            Text("Categoría", style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFF8E8E93), textAlign = TextAlign.Center, modifier = Modifier.weight(1.4f))
                            Text("Stock disponible", style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFF8E8E93), textAlign = TextAlign.Center, modifier = Modifier.weight(1.4f))
                            Text("Vencimiento", style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFF8E8E93), textAlign = TextAlign.End, modifier = Modifier.weight(1.6f))
                        }
                        HorizontalDivider(color = Color(0xFF38383A), thickness = 0.5.dp)
                    }
                }

                // Celdas Monocromáticas de Alto Contraste (0.5dp divisores)
                itemsIndexed(
                    items = productosDemo,
                    key = { _, item -> item.id }
                ) { index, prod ->
                    val seleccionado = prod.id == selectedProductId

                    Surface(
                        onClick = {
                            selectedProductId = prod.id
                            onProductClick(prod.id)
                        },
                        color = if (seleccionado) Color.White.copy(alpha = 0.08f) else Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Col 1: Nombre
                            Text(
                                text = prod.nombre,
                                style = FDType.Body.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(2.2f).padding(end = 8.dp)
                            )

                            // Col 2: Código
                            Text(
                                text = prod.codigo,
                                style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal),
                                color = Color(0xFF8E8E93),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1.4f)
                            )

                            // Col 3: Categoría
                            Text(
                                text = prod.categoria,
                                style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal),
                                color = Color(0xFF8E8E93),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1.4f)
                            )

                            // Col 4: Stock Disponible (Punto discreto + Texto Limpio)
                            Box(
                                modifier = Modifier.weight(1.4f),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (prod.stockFisico <= prod.stockMinimo) {
                                        Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF8E8E93)))
                                    }
                                    Text(
                                        text = if (prod.stockFisico <= 0) "Sin stock" else "${prod.stockFisico} und",
                                        style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                        color = if (prod.stockFisico <= 0) Color(0xFF8E8E93) else Color.White
                                    )
                                }
                            }

                            // Col 5: Vencimiento
                            Text(
                                text = prod.venceLote,
                                style = FDType.Caption.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal),
                                color = Color(0xFF8E8E93),
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.6f)
                            )
                        }
                    }

                    // Divisor Capilar Interior estilo Apple (0.5dp)
                    if (index < productosDemo.lastIndex) {
                        HorizontalDivider(
                            color = Color(0xFF2C2C2E),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Item de Métrica con Lenguaje Humano (Estilo Apple System) */
@Composable
private fun ItemMetricaHumana(
    etiqueta: String,
    valor: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
            color = Color(0xFF8E8E93)
        )
        Text(
            text = valor,
            style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
            color = Color.White
        )
    }
}

private data class DemoProduct(
    val id: String,
    val nombre: String,
    val codigo: String,
    val categoria: String,
    val stockFisico: Int,
    val stockMinimo: Int,
    val venceLote: String
)

@Preview(widthDp = 1024, heightDp = 768)
@Composable
private fun PreviewMockupInventarioScreen2026() {
    MockupInventarioScreen2026()
}
