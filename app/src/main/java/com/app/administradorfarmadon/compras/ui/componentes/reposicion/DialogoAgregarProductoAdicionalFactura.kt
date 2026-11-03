package com.app.administradorfarmadon.compras.ui.componentes.reposicion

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Medication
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Panel lateral integrado estilo Apple Pro (iPadOS / macOS Inspector) para buscar
 * e incorporar a la recepción productos físicos que llegaron en la factura del proveedor.
 *
 * Se dibuja en la columna derecha de la pantalla de recepción sin usar ventanas emergentes
 * ni oscurecer la vista (cero diálogos móviles y cero marcos negros). La columna izquierda con la lista
 * de productos por recibir permanece 100% visible y se actualiza en vivo al tocar "+ Agregar".
 *
 * @param catalogoProductos Catálogo completo de la farmacia.
 * @param proveedorId Identificador del proveedor dueño de la factura (filtro exclusivo).
 * @param proveedorNombre Nombre visible del proveedor.
 * @param productosEnOrden Conjunto de ids de productos ya presentes en la recepción.
 * @param procesando Indica si se está guardando o agregando un ítem actualmente.
 * @param onProductoSeleccionado Notifica el producto elegido para incorporarlo a la recepción.
 * @param onRegistrarNuevoProducto Navega a la ficha oficial de Inventario con el proveedor precargado.
 * @param onCerrar Cierra el panel lateral y regresa a la vista de liquidación.
 * @param modifier Modificador de diseño para el contenedor del panel.
 */
@Composable
fun PanelAgregarProductoAdicionalFacturaApple(
    catalogoProductos: List<PharmProduct>,
    proveedorId: String = "",
    proveedorNombre: String = "",
    productosEnOrden: Set<String> = emptySet(),
    procesando: Boolean = false,
    onProductoSeleccionado: (PharmProduct) -> Unit,
    onRegistrarNuevoProducto: (proveedorId: String, proveedorNombre: String) -> Unit,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var busqueda by remember { mutableStateOf("") }

    // Filtro exclusivo: solo productos de este proveedor que aún no estén en la orden
    val productosDisponiblesDelProveedor = remember(catalogoProductos, proveedorId, productosEnOrden) {
        catalogoProductos.filter { p ->
            p.proveedorId == proveedorId && p.id !in productosEnOrden
        }
    }

    val filtrados = remember(productosDisponiblesDelProveedor, busqueda) {
        if (busqueda.isBlank()) {
            productosDisponiblesDelProveedor.take(25)
        } else {
            val q = busqueda.trim().lowercase()
            productosDisponiblesDelProveedor.filter { p ->
                p.name.lowercase().contains(q) ||
                    p.code.lowercase().contains(q) ||
                    p.category.lowercase().contains(q)
            }.take(35)
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Cabecera Apple Pro del Inspector
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Agregar producto",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = FDColors.TextPrimary
                        )
                        if (proveedorNombre.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = EstiloApple.fondoPista,
                                border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = proveedorNombre,
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                                    color = EstiloApple.acento,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Catálogo exclusivo de este proveedor",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary
                    )
                }
                BotonPastilla(
                    texto = "Listo",
                    onClick = onCerrar,
                    principal = true,
                    habilitado = !procesando
                )
            }

            // Buscador Spotlight
            BuscadorApple(
                texto = busqueda,
                onTextoCambiado = { busqueda = it },
                marcador = if (proveedorNombre.isNotBlank()) "Buscar producto de $proveedorNombre…" else "Buscar por nombre o código…",
                modifier = Modifier.fillMaxWidth()
            )

            // Lista de resultados o estado vacío honesto
            if (filtrados.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 24.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Medication,
                            contentDescription = null,
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (busqueda.isBlank()) {
                            "Ya no hay más productos vinculados a este proveedor"
                        } else {
                            "Ningún otro producto de este proveedor coincide con la búsqueda"
                        },
                        style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (busqueda.isBlank()) {
                            "Todos los productos registrados de $proveedorNombre ya están en la orden o necesitas dar de alta uno nuevo."
                        } else {
                            "Si este producto de $proveedorNombre es nuevo en la farmacia, regístralo formalmente en Inventario."
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                    )
                    BotonPastilla(
                        texto = "¿Deseas registrar un producto nuevo para este proveedor?",
                        onClick = {
                            onCerrar()
                            onRegistrarNuevoProducto(proveedorId, proveedorNombre)
                        },
                        principal = true,
                        habilitado = !procesando
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filtrados.forEachIndexed { indice, prod ->
                        FilaProductoAdicionalRecepcionApple(
                            producto = prod,
                            habilitado = !procesando,
                            onClick = { onProductoSeleccionado(prod) }
                        )
                        if (indice < filtrados.lastIndex) {
                            SeparadorFino()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fila de producto con diseño Apple Pro y el ícono universal de medicación para todos los renglones.
 */
@Composable
private fun FilaProductoAdicionalRecepcionApple(
    producto: PharmProduct,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(EstiloApple.fondoPista.copy(alpha = 0.35f))
            .toqueApple(enabled = habilitado, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Ícono universal de medicación Apple Pro
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(EstiloApple.fondoPista)
                .border(BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.5f)), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Medication,
                contentDescription = null,
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        // Datos del producto
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = producto.name,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = EstiloApple.fondoPista
                ) {
                    Text(
                        text = producto.empaque.ifBlank { "Und" },
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                if (producto.category.isNotBlank()) {
                    Text(
                        text = "·",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary
                    )
                    Text(
                        text = producto.category,
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "·",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = FDColors.TextTertiary
                )
                Text(
                    text = "Stock: ${producto.stock} und",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = EstiloApple.verde
                )
            }
        }

        // Acción rápida en pastilla
        BotonPastilla(
            texto = "+ Agregar",
            onClick = onClick,
            habilitado = habilitado,
            principal = false
        )
    }
}
