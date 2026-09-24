package com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

@Composable
fun PanelProveedoresCompras(
    compras: ComprasAnalytics,
    proveedorSeleccionado: String?,
    onSeleccionarProveedor: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Storefront,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "Proveedores",
                        style = FDType.Heading2.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                }
                Text(
                    "[ ${compras.comprasPorProveedor.size} ]",
                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Primary
                )
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Tarjeta para "TODOS LOS PROVEEDORES" (Desfiltrar)
                val todosSeleccionado = proveedorSeleccionado == null
                Surface(
                    color = if (todosSeleccionado) FDColors.Primary.copy(alpha = 0.12f) else FDColors.InputBackground.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        if (todosSeleccionado) 1.5.dp else 0.5.dp,
                        if (todosSeleccionado) FDColors.Primary else FDColors.Border.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSeleccionarProveedor(null) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TODOS LOS PROVEEDORES",
                                style = FDType.BodySmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (todosSeleccionado) FontWeight.Black else FontWeight.Bold
                                ),
                                color = if (todosSeleccionado) FDColors.Primary else FDColors.TextPrimary
                            )
                            Text(
                                text = "${compras.facturas.size} facturas emitidas",
                                style = FDType.Caption.copy(fontSize = 9.5.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                        Text(
                            text = "${sim} %.2f".format(Locale.US, compras.comprasNetas),
                            style = FDType.BodySmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = if (todosSeleccionado) FDColors.Primary else FDColors.TextPrimary
                        )
                    }
                }

                if (compras.comprasPorProveedor.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.Center) {
                        Text("Sin proveedores registrados", style = FDType.Caption, color = FDColors.TextTertiary)
                    }
                } else {
                    compras.comprasPorProveedor.toList().sortedByDescending { it.second }.forEach { (prov, monto) ->
                        val estaSeleccionado = proveedorSeleccionado?.trim().equals(prov.trim(), ignoreCase = true)
                        val cantFacturasProv = compras.facturas.count {
                            it.proveedorNombre.trim().equals(prov.trim(), ignoreCase = true)
                        }

                        Surface(
                            color = if (estaSeleccionado) FDColors.Primary.copy(alpha = 0.12f) else FDColors.InputBackground.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(
                                if (estaSeleccionado) 1.5.dp else 0.5.dp,
                                if (estaSeleccionado) FDColors.Primary else FDColors.Border.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSeleccionarProveedor(if (estaSeleccionado) null else prov)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (estaSeleccionado) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = FDColors.Primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        Text(
                                            text = prov,
                                            style = FDType.BodySmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = if (estaSeleccionado) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (estaSeleccionado) FDColors.Primary else FDColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "$cantFacturasProv ${if (cantFacturasProv == 1) "comprobante" else "comprobantes"}",
                                        style = FDType.Caption.copy(fontSize = 9.5.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${sim} %.2f".format(Locale.US, monto),
                                    style = FDType.BodySmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (estaSeleccionado) FDColors.Primary else FDColors.TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
