package com.app.administradorfarmadon.configuracion.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Storefront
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo

/**
 * Tarjeta de sesión activa con el aspecto de iOS: ficha blanca con el avatar
 * de la persona, su nombre y los datos reales de esta sesión (correo, sede,
 * rol y moneda) resumidos en una línea de cápsulas.
 *
 * Solo muestra lo que la sesión trae de verdad: si un dato no existe, la
 * línea desaparece en lugar de inventar un valor.
 *
 * @param nombre Nombre de la persona con la sesión abierta.
 * @param correo Correo de la sesión.
 * @param sucursal Sede donde está trabajando ahora.
 * @param rol Rol de la sesión.
 * @param moneda Moneda del negocio.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun TarjetaSesionApple(
    nombre: String,
    correo: String,
    sucursal: String,
    rol: String,
    moneda: String,
    modifier: Modifier = Modifier
) {
    TarjetaGrupo {
        Column(modifier = modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarSesionApple(nombre = nombre)

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = nombre.ifBlank { "Sesión activa" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (correo.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = correo,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (sucursal.isNotBlank()) {
                        Text(
                            text = sucursal,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (rol.isNotBlank() || moneda.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (rol.isNotBlank()) {
                        InsigniaCapsula(
                            texto = rol.uppercase(),
                            color = EstiloApple.acento,
                            icono = Icons.Default.Badge
                        )
                    }
                    if (moneda.isNotBlank()) {
                        InsigniaCapsula(
                            texto = moneda.uppercase(),
                            color = EstiloApple.grafito,
                            icono = Icons.Default.Payments
                        )
                    }
                }
            }
        }
    }
}

/**
 * Avatar de la sesión: círculo de acento con las iniciales de la persona.
 * Si no hay nombre, muestra el icono de la farmacia para no dejar el hueco.
 */
@Composable
private fun AvatarSesionApple(nombre: String) {
    val iniciales = inicialesDe(nombre)
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(EstiloApple.acento),
        contentAlignment = Alignment.Center
    ) {
        if (iniciales.isNotBlank()) {
            Text(
                text = iniciales,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            )
        } else {
            Icon(
                imageVector = Icons.Default.Storefront,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Iniciales de una persona: la primera letra del nombre y, si hay, la del
 * segundo apellido. Función pura para que la tarjeta nunca invente un avatar.
 */
private fun inicialesDe(nombre: String): String {
    val palabras = nombre.trim().split(' ', '\t').filter { it.isNotBlank() }
    if (palabras.isEmpty()) return ""
    val primera = palabras.first().firstOrNull()?.uppercase().orEmpty()
    val segunda = palabras.getOrNull(1)?.firstOrNull()?.uppercase().orEmpty()
    return (primera + segunda).ifBlank { primera }
}
