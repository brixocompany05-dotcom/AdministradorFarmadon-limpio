package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager.DispositivoBt
import com.app.administradorfarmadon.disenotemaapp.ui.*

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
                shape = FDShapes.Small, color = FDColors.Surface,
                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.Print, null, modifier = Modifier.size(18.dp),
                        tint = if (ocupada) FDColors.TextDisabled else FDColors.Primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            equipo.nombre,
                            style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                            color = if (ocupada) FDColors.TextDisabled else FDColors.TextPrimary
                        )
                        Text(
                            if (ocupada) "Está en $duenaDesc. Elige otra."
                            else if (equipo.vinculado) "Emparejada · lista para usar aquí."
                            else "Sin emparejar · al tocar Usar, la tablet puede pedir emparejarla.",
                            style = FDType.Caption,
                            color = FDColors.TextSecondary, lineHeight = 15.sp
                        )
                    }
                    if (!ocupada) {
                        Button(onClick = onUsar, enabled = !bloqueado) {
                            if (enProceso) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Usar aquí")
                            }
                        }
                    }
                }
            }
            // Admin: vía de rescate cuando la tablet dueña se perdió.
            if (ocupada && esAdmin) {
                TextButton(onClick = onLiberarAdmin) {
                    Text("Soy administrador: liberar", fontSize = 11.sp)
                }
            }
        }
    }
}
