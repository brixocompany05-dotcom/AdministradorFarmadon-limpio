package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Storefront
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ProgresoBorrado
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.movimientoEsVentaQueFrenaBorrado
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario

/**
 * Tarjeta 2 (columna izquierda 52%): Catálogo y estado.
 *
 * Controla la disponibilidad en mostrador (POS) y la eliminación protegida
 * del producto con el mismo lenguaje visual Apple Expressive.
 */
@Composable
internal fun SeccionOperacionCatalogoApple(
    isActivo: Boolean,
    product: MoldeProductos,
    movements: List<MovimientoInventario>,
    progresoBorrado: ProgresoBorrado? = null,
    isPrivileged: Boolean,
    onActivoChange: (Boolean) -> Unit,
    onSolicitarEliminarBorrado: () -> Unit = {},
    isGuardando: Boolean = false,
    modifier: Modifier = Modifier
) {


    val totalLotes = product.lotes.size
    val totalUnidades = product.lotes.values.sumOf { it.cantidad + it.cantidadBloqueada }
    val tieneStock = totalUnidades > 0.01
    // Misma dueña pura que el repositorio: tokens exactos, jamás subcadena
    // ("INVENTARIO" contiene "VENTA" y frenaba borrados sanos).
    val tieneVentas = movements.any { movimientoEsVentaQueFrenaBorrado(it.tipo) }
    val bloqueadoPorEtiquetas = product.etiquetasImpresasPreviamente
    val bloqueado = tieneStock || tieneVentas || bloqueadoPorEtiquetas

    val uidActual = SessionManager.idCajera
    val emailActual = SessionManager.email
    val isCreator = (product.creadoPorUid.isNotBlank() && product.creadoPorUid == uidActual) ||
        (product.auditCreatedByEmail.isNotBlank() && product.auditCreatedByEmail.equals(emailActual, ignoreCase = true))
    val puedeBorrarPorRol = isPrivileged || isCreator || totalLotes == 0

    val mensajeExplicativo = when {
        bloqueadoPorEtiquetas -> "Tiene etiquetas físicas impresas. Usa pausar en su lugar."
        tieneVentas -> "Registra ventas históricas. Usa pausar en su lugar."
        tieneStock -> "Tiene ${formatearCant(totalUnidades)} en almacén. Da de baja el stock primero."
        !puedeBorrarPorRol -> "Solo administradores o su creador pueden eliminarlo."
        else -> "Solo si no tiene stock ni ventas"
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = EstiloApple.sombraPanel,
                spotColor = EstiloApple.sombraPanel
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Catálogo y estado",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextSecondary
            )

            // ── FILA 1: DISPONIBLE PARA VENDER ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EstiloApple.fondoPista),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Storefront,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Disponible para vender",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isActivo) "Se puede cobrar en caja" else "Pausado · no aparece en caja",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                InterruptorApple(
                    activo = isActivo,
                    onToggle = { onActivoChange(!isActivo) }
                )
            }

            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 1.dp)

            // ── FILA 2: ELIMINAR PRODUCTO ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (bloqueado) EstiloApple.fondoPista
                            else EstiloApple.rojo.copy(alpha = 0.11f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = if (bloqueado) FDColors.TextSecondary else EstiloApple.rojo,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Eliminar producto",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (bloqueado) FDColors.TextSecondary else EstiloApple.rojo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = mensajeExplicativo,
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (bloqueado || !puedeBorrarPorRol) {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(EstiloApple.fondoPista)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Inmutable",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextTertiary
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(50))
                            .background(EstiloApple.rojo.copy(alpha = 0.11f))
                            .clickable(enabled = !isGuardando) {
                                onSolicitarEliminarBorrado()
                            }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Eliminar",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.rojo
                        )
                    }
                }
            }
        }
    }


}

private fun formatearCant(valor: Double): String {
    return if (valor % 1.0 == 0.0) valor.toInt().toString()
    else String.format(java.util.Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')
}
