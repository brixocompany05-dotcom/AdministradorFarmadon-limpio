package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.modelo.ProductoEnCamino
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct


// ESCUDO ANTI DOBLE PEDIDO
@Composable
fun DialogoAntiDoblePedido(
    prod: PharmProduct,
    info: ProductoEnCamino?,
    cantidadExtraPropuesta: Int,
    onConfirmar: () -> Unit,
    onDescartar: () -> Unit
) {
    val s = recordarMedidaAdaptativa()

    AlertDialog(
        onDismissRequest = onDescartar,
        icon = {
            Icon(
                Icons.Default.LocalShipping,
                contentDescription = null,
                tint = FDColors.Warning,
                modifier = Modifier.size(32.dp)
            )
        },
        containerColor = FDColors.SurfaceElevated,
        title = {
            Text(
                "Este producto ya está en camino",
                style = FDType.Heading3.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = FDColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(s.gapSmall * 0.8f)) {
                Text(
                    "${prod.name}: ya tiene ${info?.unidades ?: 0} unidades en camino.",
                    style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                // Desglose por orden: de dónde viene cada parte del total.
                // Sin esto, el número suena a "otro pedido" y se presta a confusión.
                info?.detalle?.forEach { linea ->
                    Text(
                        "· ${linea.unidadesPendientes} und. — ${linea.numeroOrden} · ${linea.proveedorNombre}",
                        style = FDType.BodySmall.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )
                }
                // Dato legado sin desglose: se cae al texto antiguo sin romper.
                if (info != null && info.detalle.isEmpty() && info.ordenes.isNotEmpty()) {
                    val ordenesTxt = info.ordenes.filter { o -> o.isNotBlank() }.joinToString()
                    if (ordenesTxt.isNotBlank()) {
                        Text(
                            "· en orden $ordenesTxt",
                            style = FDType.BodySmall.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
                Text(
                    "¿Deseas sumar $cantidadExtraPropuesta unidades más a la reposición de este producto?",
                    style = FDType.BodySmall.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }
        },
        confirmButton = {
            // M5: sin candado local irreversible. El padre es dueño de la operación
            // (cola del carrito); aquí solo se confirma o se descarta. Un procesando
            // local que nunca se liberaba dejaba el diálogo en "SUMANDO..." para siempre.
            Button(
                onClick = onConfirmar,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FDColors.Primary,
                    contentColor = FDColors.PrimaryText
                ),
                shape = RoundedCornerShape(s.radiusInput * 0.75f)
            ) {
                Text(
                    "SÍ, SUMAR $cantidadExtraPropuesta UNIDADES",
                    style = FDType.Label.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDescartar,
                shape = RoundedCornerShape(s.radiusInput * 0.75f)
            ) {
                Text(
                    "CANCELAR",
                    style = FDType.Label.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    )
}
