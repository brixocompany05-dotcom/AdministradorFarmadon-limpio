package com.app.administradorfarmadon.configuracion.metodospago.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.datos.SucursalCatalogo
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Cabecera principal de la pantalla de Métodos de Cobro y Pago con el aspecto
 * de iOS: botón de volver circular, título grande, selector de sede y el
 * total de canales activos.
 *
 * @param sucursales Sedes visibles para esta persona.
 * @param sucursalConfiguradaId Sede que se está configurando.
 * @param totalActivas Cuántos canales están activos.
 * @param onSeleccionarSucursal Aviso al cambiar de sede.
 * @param onBack Aviso al volver.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun HeaderMetodosPago(
    sucursales: List<SucursalCatalogo>,
    sucursalConfiguradaId: String?,
    totalActivas: Int,
    onSeleccionarSucursal: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoTarjeta)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Métodos de cobro y pago",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Canales y cuentas oficiales para cobrar en mostrador",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Selector de Sede y Resumen de Canales
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BotonGuiaDirecta(tutorialId = "metodos_pago")

            SelectorSucursal(
                sucursales = sucursales,
                sucursalConfiguradaId = sucursalConfiguradaId,
                onSeleccionar = onSeleccionarSucursal
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(EstiloApple.verde.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EstiloApple.verde,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (totalActivas == 1) "1 activo" else "$totalActivas activos",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.verde
                )
            }
        }
    }
}
