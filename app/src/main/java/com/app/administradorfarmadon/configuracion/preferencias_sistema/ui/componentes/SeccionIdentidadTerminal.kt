package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo

import androidx.compose.ui.graphics.graphicsLayer

/**
 * Identificación de la terminal actual (caja, sede y sesión).
 *
 * Grupo de Ajustes de iOS: título en mayúsculas grises y una tarjeta con la
 * caja activa y la sede donde está trabajando ahora.
 */
@Composable
fun SeccionIdentidadTerminal(modifier: Modifier = Modifier) {
    val terminalId = SessionManager.posTerminalId.ifBlank { "N/A" }
    val sucursal = SessionManager.sucursalNombre.ifBlank { "Sede actual" }

    Column(modifier = modifier) {
        TituloGrupo("Identificador de terminal")

        TarjetaGrupo {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_pref_terminal),
                    contentDescription = null,
                    modifier = Modifier
                        .size(40.dp)
                        .graphicsLayer()
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Terminal / Caja: $terminalId",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Asignada a $sucursal",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
