package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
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
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager.DispositivoBt
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Fila de un equipo hallado (solo pinta).
 * Ocupada = SIN botón: nunca se ofrece lo prohibido.
 */
@Composable
fun FilaEquipo(
    equipo: DispositivoBt,
    duenaDesc: String?,
    enProceso: Boolean,
    bloqueado: Boolean,
    esAdmin: Boolean,
    onUsar: () -> Unit,
    onLiberarAdmin: () -> Unit
) {
    val ocupada = duenaDesc != null
    AnimatedVisibility(
        visible = true,
        enter = expandVertically() + fadeIn()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EstiloApple.fondoPista,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.Print, null, modifier = Modifier.width(18.dp),
                        tint = if (ocupada) FDColors.TextDisabled else EstiloApple.acento
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            equipo.nombre,
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                            color = if (ocupada) FDColors.TextDisabled else FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (ocupada) "Está en $duenaDesc. Elige otra."
                            else if (equipo.vinculado) "Emparejada · lista para usar aquí."
                            else "Sin emparejar · al tocar Usar, la tablet puede pedir emparejarla.",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary, lineHeight = 17.sp
                        )
                    }
                    if (!ocupada) {
                        BotonPastilla(
                            texto = "Usar aquí",
                            onClick = onUsar,
                            principal = true,
                            habilitado = !bloqueado,
                            cargando = enProceso
                        )
                    }
                }
            }
            // Admin: vía de rescate cuando la tablet dueña se perdió.
            if (ocupada && esAdmin) {
                BotonTexto(texto = "Soy administrador: liberar", onClick = onLiberarAdmin)
            }
        }
    }
}
