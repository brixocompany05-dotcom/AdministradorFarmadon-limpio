package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.ui.componentes.proveedores.DialogoCambiarProveedor
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ControlCantidadApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale

/**
 * Fila de producto en el catálogo de reposición bajo el estándar sobrio Apple iPadOS.
 *
 * Utiliza una paleta neutra y contenida:
 * - Icono clínico universal en tonos grises pizarra neutros (cero saturación innecesaria).
 * - Tipografía limpia sin bloques de color chillones: el stock se indica con sutileza tipográfica.
 * - Información de precio en escala de grises neutros sin textos alarmistas en naranja.
 * - Botón «+ Agregar» en pastilla neutra de iPadOS, activando el color de acento únicamente
 *   cuando el producto está realmente seleccionado en el pedido.
 *
 * @param prod Información del producto en catálogo.
 * @param cantPedir Cantidad actual agregada al pedido/borrador.
 * @param enCamino Unidades en camino en órdenes activas.
 * @param simboloMoneda Símbolo monetario vigente de la sesión.
 * @param esSinProveedor Indica si el producto aún carece de proveedor habitual.
 * @param proveedores Lista de proveedores disponibles para asignación/cambio.
 * @param s Medidas adaptativas del tema de diseño.
 * @param enviandoPedido Si hay un envío de orden en proceso para deshabilitar controles.
 * @param onModificarCantidad Notificación de delta de cantidad (+1 o -1).
 * @param onVincular Callback para asignar/vincular a un nuevo proveedor.
 */
@Composable
fun FilaProductoDetalleProveedor(
    prod: PharmProduct,
    cantPedir: Int,
    enCamino: Int,
    simboloMoneda: String,
    esSinProveedor: Boolean,
    proveedores: List<Proveedor>,
    s: MedidaAdaptativa,
    enviandoPedido: Boolean = false,
    onModificarCantidad: (Int) -> Unit,
    onVincular: ((PharmProduct, Proveedor, Int, (Result<Unit>) -> Unit) -> Unit)?
) {
    var mostrarDialogoCambiar by remember { mutableStateOf(false) }

    val stockActual = prod.stock
    val stockMinimo = prod.minStock
    val esAgotado = stockActual <= 0
    val esCritico = stockActual > 0 && stockMinimo > 0 && stockActual <= stockMinimo
    val empaqueStr = prod.empaque.ifBlank { "Und" }

    val enCarrito = cantPedir > 0
    val colorFondoTarjeta = if (enCarrito) {
        if (FDColors.isDark) Color(0xFF161F2E) else Color(0xFFF0F9FF)
    } else {
        EstiloApple.fondoTarjeta
    }
    val colorBordeTarjeta = if (enCarrito) EstiloApple.acento else FDColors.Border

    // Paleta neutra y elegante de Apple
    val fondoIcono = if (FDColors.isDark) Color(0xFF27272A) else Color(0xFFF1F5F9)
    val tinteIcono = if (FDColors.isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colorFondoTarjeta,
        border = BorderStroke(1.dp, colorBordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Icono Clínico Universal Neutro (Sobrio, sin azules chillones) ──
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(fondoIcono),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Medication,
                    contentDescription = null,
                    tint = tinteIcono,
                    modifier = Modifier.size(20.dp)
                )
            }

            // ── Información Central del Producto ──
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = prod.name,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Línea de Presentación y Stock tipográfico limpio (sin bloques de colores revueltos)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = empaqueStr,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "·",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary
                    )

                    when {
                        esAgotado -> {
                            Text(
                                text = if (stockMinimo > 0) "Agotado (0) · Mín $stockMinimo" else "Agotado (0)",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = if (FDColors.isDark) Color(0xFFF87171) else Color(0xFFDC2626),
                                maxLines = 1
                            )
                        }
                        esCritico -> {
                            Text(
                                text = "Quedan $stockActual · Mín $stockMinimo",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = if (FDColors.isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                                maxLines = 1
                            )
                        }
                        else -> {
                            Text(
                                text = "Quedan $stockActual",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    if (enCamino > 0) {
                        Text(
                            text = "·",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextTertiary
                        )
                        Text(
                            text = "$enCamino en camino",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = EstiloApple.acento,
                            maxLines = 1
                        )
                    }
                }

                // Línea de Precio (Elegante y neutral, sin naranjas estridentes)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (prod.purchasePrice > 0.0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "$simboloMoneda ${String.format(Locale.US, "%.2f", prod.purchasePrice)}",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = "por unidad",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = FDColors.TextTertiary,
                                maxLines = 1
                            )
                        }
                    } else {
                        Text(
                            text = "Sin precio registrado",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1
                        )
                    }

                    if (!esSinProveedor && !enviandoPedido && onVincular != null) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = "Cambiar proveedor",
                            tint = EstiloApple.grisIcono,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { mostrarDialogoCambiar = true }
                        )
                    }
                }
            }

            // ── Control de Cantidad Apple (Pastilla neutra o Stepper al sumar) ──
            if (cantPedir == 0) {
                Surface(
                    shape = CircleShape,
                    color = if (FDColors.isDark) Color(0xFF27272A) else Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, if (FDColors.isDark) Color(0xFF3F3F46) else Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !enviandoPedido) { onModificarCantidad(1) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Agregar",
                            tint = FDColors.TextPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Agregar",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary
                        )
                    }
                }
            } else {
                ControlCantidadApple(
                    cantidad = cantPedir,
                    onRestar = { onModificarCantidad(-1) },
                    onSumar = { onModificarCantidad(1) },
                    habilitado = !enviandoPedido
                )
            }
        }
    }

    if (mostrarDialogoCambiar) {
        var guardandoCambio by remember { mutableStateOf(false) }
        var errorCambio by remember { mutableStateOf<String?>(null) }

        DialogoCambiarProveedor(
            producto = prod,
            proveedores = proveedores,
            guardando = guardandoCambio,
            errorGuardado = errorCambio,
            onGuardar = { nuevoProv, cant ->
                if (onVincular != null) {
                    guardandoCambio = true
                    errorCambio = null
                    onVincular(prod, nuevoProv, cant) { res ->
                        guardandoCambio = false
                        res.onSuccess {
                            mostrarDialogoCambiar = false
                        }.onFailure { ex ->
                            errorCambio = ex.localizedMessage ?: "Error al vincular el producto"
                        }
                    }
                } else {
                    mostrarDialogoCambiar = false
                }
            },
            onDismiss = {
                if (!guardandoCambio) {
                    mostrarDialogoCambiar = false
                    errorCambio = null
                }
            }
        )
    }
}
