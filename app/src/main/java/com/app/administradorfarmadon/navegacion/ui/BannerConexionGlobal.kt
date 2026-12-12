package com.app.administradorfarmadon.navegacion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/**
 * Banner superior global de estado de red (Hijo directo de [NetworkHealthMonitor.estadoFlow] — R25).
 *
 * Observa directamente el contrato Padre [com.app.administradorfarmadon.appconexioninternet.EstadoConexionInternet]
 * sin recibir estados ni horas sueltas desde afuera. Solo se muestra cuando realmente no hay
 * salida a internet (`DESCONECTADO` o `SIN_SALIDA`) y permite reevaluar la conexión al instante.
 */
@Composable
fun BannerConexionGlobal() {
    val estadoRed by NetworkHealthMonitor.estadoFlow.collectAsState()

    AnimatedVisibility(
        visible = estadoRed.mostrarBannerGlobal,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
    ) {
        // Píldora flotante suave bajo la barra de estado: sin franja saturada
        // tapando los íconos del sistema; el color vive solo en el punto.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = EstiloApple.ambar.copy(alpha = 0.16f),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.rojo)
                    )
                    Text(
                        text = estadoRed.textoBannerGlobal,
                        style = TokensFarmadon.tipografia.cuerpoPequeno.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        ),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { NetworkHealthMonitor.reevaluarInmediato() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Reintentar",
                            style = TokensFarmadon.tipografia.etiqueta.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            ),
                            color = EstiloApple.acento
                        )
                    }
                }
            }
        }
    }
}
