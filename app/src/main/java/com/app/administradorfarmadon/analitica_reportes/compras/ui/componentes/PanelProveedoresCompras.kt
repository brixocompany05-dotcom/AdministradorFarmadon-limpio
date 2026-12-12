package com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MAXIMO_FILAS_ANALITICA
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.PieListaAcotada
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TarjetaPanelAnalytics
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TituloPanelAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Panel de proveedores: quién vendió y cuánto, con filtro por proveedor.
 *
 * El bloque no lleva scroll propio: muestra los proveedores que más vendieron y
 * dice cuántos más hay. Los filtros son filas de iOS (sin cajitas), y el
 * proveedor elegido se resalta en azul.
 *
 * @param compras Métricas consolidadas de compras.
 * @param proveedorSeleccionado Proveedor filtrado (null = todos).
 * @param onSeleccionarProveedor Aviso al elegir o quitar el filtro.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelProveedoresCompras(
    compras: ComprasAnalytics,
    proveedorSeleccionado: String?,
    onSeleccionarProveedor: (String?) -> Unit,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    val proveedores = remember(compras.comprasPorProveedor) {
        compras.comprasPorProveedor.toList().sortedByDescending { it.second }
    }
    val visibles = if (proveedorSeleccionado == null) {
        proveedores.take(MAXIMO_FILAS_ANALITICA)
    } else {
        proveedores.filter {
            it.first.trim().equals(proveedorSeleccionado.trim(), ignoreCase = true)
        }
    }

    TarjetaPanelAnalytics(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TituloPanelAnalytics(
                modifier = Modifier.weight(1f),
                texto = "Proveedores",
                icono = Icons.Default.Storefront,
                colorIcono = EstiloApple.textoSecundario
            )
            if (proveedorSeleccionado != null) {
                Surface(
                    onClick = { onSeleccionarProveedor(null) },
                    shape = RoundedCornerShape(99.dp),
                    color = EstiloApple.fondoPista,
                    border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta)
                ) {
                    Text(
                        text = "Ver todos",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = EstiloApple.textoSecundario,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else {
                Text(
                    text = "${compras.comprasPorProveedor.size}",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                    color = EstiloApple.textoMuted
                )
            }
        }

        LineaFina()

        if (compras.comprasPorProveedor.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Sin proveedores registrados",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextTertiary
                )
            }
        } else {
            visibles.forEach { (prov, monto) ->
                val cantFacturasProv = compras.facturas.count {
                    it.proveedorNombre.trim().equals(prov.trim(), ignoreCase = true)
                }
                FilaProveedor(
                    nombre = prov,
                    detalle = "$cantFacturasProv ${if (cantFacturasProv == 1) "comprobante" else "comprobantes"}",
                    monto = "${sim} %.2f".format(Locale.US, monto),
                    seleccionado = proveedorSeleccionado?.trim().equals(prov.trim(), ignoreCase = true),
                    onClick = {
                        val yaElegido = proveedorSeleccionado?.trim().equals(prov.trim(), ignoreCase = true)
                        onSeleccionarProveedor(if (yaElegido) null else prov)
                    }
                )
                LineaFina()
            }

            if (proveedorSeleccionado == null && proveedores.size > MAXIMO_FILAS_ANALITICA) {
                PieListaAcotada("y ${proveedores.size - MAXIMO_FILAS_ANALITICA} proveedores más")
            }
        }
    }
}

/**
 * Fila de proveedor con el aspecto de iOS: sin caja, con línea de pelo y el
 * nombre en azul cuando está elegido.
 *
 * @param nombre Nombre del proveedor (o "Todos los proveedores").
 * @param detalle Detalle bajo el nombre.
 * @param monto Monto comprado (null si no aplica).
 * @param seleccionado true si es el filtro activo.
 * @param onClick Aviso al tocarla.
 */
@Composable
private fun FilaProveedor(
    nombre: String,
    detalle: String,
    monto: String?,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    val fondo by animateColorAsState(
        targetValue = if (seleccionado) EstiloApple.acento.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "fondoFilaProveedor"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(fondo)
            .toqueApple { onClick() }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (seleccionado) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = nombre,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (seleccionado) EstiloApple.acento else FDColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = detalle,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (monto != null) {
            Text(
                text = monto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (seleccionado) EstiloApple.acento else FDColors.TextPrimary
                ),
                maxLines = 1
            )
        }
    }
}
