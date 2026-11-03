package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Tarjeta de acción geográfica para elegir la dirección, con el aspecto de
 * Ajustes de iOS.
 *
 * No parece un campo de texto: es una fila con icono en círculo, el nombre de
 * la acción y su explicación. Cuando ya hay dirección, muestra la dirección
 * real y el visto bueno verde de "ubicación verificada".
 */
@Composable
fun FDTarjetaDireccionProfesional(
    direccion: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    error: String? = null,
    advertencia: String? = null,
    s: MedidaAdaptativa
) {
    val estaVacia = direccion.isBlank()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Dirección de la farmacia",
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = if (error != null) EstiloApple.rojo else FDColors.TextSecondary
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (!habilitado) {
                        EstiloApple.fondoCampo.copy(alpha = 0.4f)
                    } else {
                        EstiloApple.fondoCampo
                    },
                    RoundedCornerShape(EstiloApple.radioCampo)
                )
                .then(
                    if (error != null) {
                        Modifier.border(
                            width = 1.dp,
                            color = EstiloApple.rojo.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(EstiloApple.radioCampo)
                        )
                    } else {
                        Modifier
                    }
                )
                .clickable(enabled = habilitado) { onClick() }
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (estaVacia) EstiloApple.fondoPista else EstiloApple.verde.copy(alpha = 0.16f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (estaVacia) Icons.Default.Map else Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = if (estaVacia) EstiloApple.grisIcono else EstiloApple.verde,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.size(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (estaVacia) {
                    Text(
                        text = "Tocar para ubicar en el mapa",
                        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                    )
                    Text(
                        text = "Selecciona la posición exacta de tu negocio",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary
                    )
                } else {
                    Text(
                        text = direccion,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = EstiloApple.verde,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Ubicación verificada",
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = EstiloApple.verde
                            )
                        }
                    }
                }

            if (habilitado) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = EstiloApple.grisGrupo,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (error != null) {
            Text(
                text = error,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = EstiloApple.rojo
            )
        } else if (advertencia != null) {
            Text(
                text = advertencia,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = EstiloApple.ambar
            )
        }
    }
}
