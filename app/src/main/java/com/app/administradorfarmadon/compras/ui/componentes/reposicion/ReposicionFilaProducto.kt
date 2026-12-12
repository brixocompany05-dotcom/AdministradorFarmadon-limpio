package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import compose.icons.FeatherIcons
import compose.icons.feathericons.Link2
import compose.icons.feathericons.Minus
import compose.icons.feathericons.Plus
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.modelo.SeleccionPresentacionCarrito
import com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
import com.app.administradorfarmadon.compras.logica.calcularSugerenciaProducto
import com.app.administradorfarmadon.compras.logica.diasCoberturaEstimada
import com.app.administradorfarmadon.compras.ui.componentes.proveedores.DialogoCambiarProveedor
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TextoAutoAjustadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PresentacionResumen
import java.util.Locale

/**
 * Fila unificada de producto y pedido bajo el estándar 2026
 * «Interfaz Táctil, Visual y Silenciosa» (`12-cerebro-diseno` §R31).
 *
 * Opera como catálogo y hoja de pedido en un solo lugar:
 * - Muestra estado de stock con cápsula semántica limpia y números tabulares (`tnum`).
 * - Cuando `cantPedir == 0`, ofrece píldora rápida `+ Pedir` (y píldora de cantidad sugerida si
 *   el stock está bajo el mínimo).
 * - Cuando `cantPedir > 0`, resalta suavemente la fila, muestra el subtotal de línea en tiempo real
 *   y activa el stepper táctil `− / +` en el mismo sitio.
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
    lineaAportes: String = "",
    seleccion: SeleccionPresentacionCarrito? = null,
    onSeleccionarPresentacion: (PresentacionResumen) -> Unit = {},
    onModificarCantidad: (Int) -> Unit,
    onVincular: ((PharmProduct, Proveedor, Int, (Result<Unit>) -> Unit) -> Unit)?
) {
    var mostrarDialogoCambiar by remember { mutableStateOf(false) }

    val stockActual = prod.stock
    val stockFisico = prod.stockFisico
    val stockMinimo = prod.minStock
    val esAgotado = stockFisico <= 0.0001
    val esCritico = stockFisico > 0.0 && stockMinimo > 0 && stockFisico <= stockMinimo
    val costoUnitario = PresentacionCompraHelper.costoUnitario(prod, seleccion)
    val esPrecioEstimado = !PresentacionCompraHelper.esCostoRecordado(prod, seleccion)
    val fechaCostoRecordado = PresentacionCompraHelper.fechaCostoRecordado(prod, seleccion)
    val equivalencia = PresentacionCompraHelper.textoEquivalencia(cantPedir, prod, seleccion)
    val stockTexto = prod.stockHumanReadable.ifBlank {
        PresentacionCompraHelper.formatearCantidad(stockFisico)
    }
    val enCarrito = cantPedir > 0
    val subtotalItem = costoUnitario * cantPedir
    val sugerido = remember(prod, enCamino) {
        calcularSugerenciaProducto(prod, enCamino)?.cantidad ?: 0
    }
    val coberturaDias = remember(prod) {
        diasCoberturaEstimada(prod)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (enCarrito) EstiloApple.acento.copy(alpha = 0.05f)
                else androidx.compose.ui.graphics.Color.Transparent
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── Zona 1 (Izquierda): nombre, presentaciones, stock simple y avisos claros ──
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TextoAutoAjustadoApple(
                    texto = prod.name,
                    tamanoMax = 15.5.sp,
                    tamanoMin = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FDColors.TextPrimary,
                    modifier = Modifier.fillMaxWidth()
                )

                // Selector de empaque: solo aparece cuando el producto tiene más de
                // una presentación. La cantidad +/- siempre habla del empaque elegido.
                if (prod.presentaciones.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        prod.presentaciones
                            .sortedByDescending { it.unidades }
                            .forEach { pres ->
                                val activa = PresentacionCompraHelper.esPresentacionActiva(prod, seleccion, pres)
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (activa) {
                                        EstiloApple.acento.copy(alpha = 0.12f)
                                    } else {
                                        EstiloApple.fondoPista
                                    },
                                    border = BorderStroke(
                                        0.5.dp,
                                        if (activa) EstiloApple.acento.copy(alpha = 0.42f) else FDColors.Border
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .toqueApple(enabled = !enviandoPedido) {
                                            onSeleccionarPresentacion(pres)
                                        }
                                ) {
                                    Text(
                                        text = com.app.administradorfarmadon.compras.logica
                                            .CalculoFinancieroFactura.nombrePresentacionVisible(pres.nombre),
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (activa) EstiloApple.acento else FDColors.TextSecondary,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                    }
                }

                // Segunda línea: micro-gráfico de stock (R31) + cobertura estimada
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val colorStock = when {
                        esAgotado -> EstiloApple.rojo
                        esCritico -> EstiloApple.ambar
                        else -> EstiloApple.verde
                    }
                    val textoStock = when {
                        esAgotado -> "0 disponibles"
                        else -> "$stockTexto disponibles"
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(colorStock)
                        )
                        Text(
                            text = textoStock,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                    }

                    if (stockMinimo > 0) {
                        Text(
                            text = "· Stock mínimo: $stockMinimo",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextTertiary,
                            maxLines = 1
                        )
                    }

                    if (coberturaDias != null && !esAgotado) {
                        val colorCobertura = when {
                            coberturaDias <= 7 -> EstiloApple.rojo
                            coberturaDias <= 15 -> EstiloApple.ambar
                            else -> FDColors.TextTertiary
                        }
                        Text(
                            text = "· Alcanza ~$coberturaDias días",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colorCobertura,
                            maxLines = 1
                        )
                    }
                }

                if (enCamino > 0) {
                    Text(
                        text = if (enCamino == 1) {
                            "Ya viene 1 unidad en camino de un pedido realizado"
                        } else {
                            "Ya vienen $enCamino unidades en camino de un pedido realizado"
                        },
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Normal,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!equivalencia.isNullOrBlank()) {
                    Text(
                        text = equivalencia,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = FDColors.TextSecondary,
                        maxLines = 1
                    )
                }

                val soloYo = lineaAportes.trim().startsWith("Tú ", ignoreCase = true) &&
                    !lineaAportes.contains("·") &&
                    !lineaAportes.contains(",")
                if (lineaAportes.isNotBlank() && !soloYo) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = lineaAportes,
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // ── Zona 2: Precio unitario único (sin duplicados) y total solo si pide > 1 ──
            Column(
                modifier = Modifier.width(88.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (cantPedir > 1 && costoUnitario > 0.0) {
                        "Total $simboloMoneda ${String.format(Locale.US, "%.2f", subtotalItem)}"
                    } else {
                        "Costo unit."
                    },
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
                Text(
                    text = if (costoUnitario > 0.0) {
                        (if (esPrecioEstimado) "≈ " else "") +
                            "$simboloMoneda ${String.format(Locale.US, "%.2f", costoUnitario)}"
                    } else {
                        "$simboloMoneda —"
                    },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (costoUnitario > 0.0) FDColors.TextPrimary else FDColors.TextTertiary,
                    maxLines = 1
                )
            }

            // Separador sutil entre datos y acciones
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .height(28.dp)
                    .background(EstiloApple.separador.copy(alpha = 0.45f))
            )

            // ── Zona 4 (Derecha): Asignar (si aplica), Sugerido y Stepper limpio − N + ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!enviandoPedido && onVincular != null && esSinProveedor) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = EstiloApple.fondoPista.copy(alpha = 0.75f),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .toqueApple(enabled = !enviandoPedido) { mostrarDialogoCambiar = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Link2,
                                contentDescription = "Asignar proveedor",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Asignar",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (!enCarrito && sugerido > 1) {
                    Surface(
                        shape = CircleShape,
                        color = EstiloApple.fondoPista,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier
                            .clip(CircleShape)
                            .toqueApple(enabled = !enviandoPedido) {
                                onModificarCantidad(sugerido)
                            }
                    ) {
                        Text(
                            text = "Sugerido +$sugerido",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                if (cantPedir <= 0) {
                    Surface(
                        shape = CircleShape,
                        color = EstiloApple.fondoPista,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier
                            .clip(CircleShape)
                            .toqueApple(enabled = !enviandoPedido) {
                                onModificarCantidad(1)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Plus,
                                contentDescription = "Agregar al pedido",
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Agregar",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    StepperAppleNeutro(
                        cantidad = cantPedir,
                        habilitado = !enviandoPedido,
                        onRestar = { if (cantPedir > 0) onModificarCantidad(-1) },
                        onSumar = { onModificarCantidad(1) }
                    )
                }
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

/**
 * Selector numérico estilo iPadOS en cápsula neutra (trazo fino, sin íconos azules).
 */
@Composable
private fun StepperAppleNeutro(
    cantidad: Int,
    habilitado: Boolean,
    onRestar: () -> Unit,
    onSumar: () -> Unit
) {
    val activo = cantidad > 0
    Surface(
        shape = CircleShape,
        color = if (activo) EstiloApple.fondoTarjeta else EstiloApple.fondoPista.copy(alpha = 0.85f),
        border = BorderStroke(
            width = 0.5.dp,
            color = if (activo) EstiloApple.acento.copy(alpha = 0.35f) else EstiloApple.bordeTarjeta
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .toqueApple(enabled = habilitado && activo, onClick = onRestar),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.Minus,
                    contentDescription = "Quitar una unidad",
                    tint = if (habilitado && activo) FDColors.TextPrimary else FDColors.TextTertiary,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = "$cantidad",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (activo) FDColors.TextPrimary else FDColors.TextSecondary,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .toqueApple(enabled = habilitado, onClick = onSumar),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.Plus,
                    contentDescription = "Agregar una unidad",
                    tint = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}
