package com.app.administradorfarmadon.navegacion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PrintDisabled
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.EstadoConexionImpresora
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import kotlinx.coroutines.launch

/**
 * Único lugar global de la aplicación (Padre a Hijos R25) que informa cuando se pierde
 * la conexión con la impresora Bluetooth de la terminal.
 *
 * - Mientras la impresora está conectada o no hay impresora asignada, permanece oculto
 *   para no saturar la pantalla ni mostrar semáforos innecesarios (R18).
 * - Si la impresora asignada se apaga, pierde el enlace Bluetooth o se apaga el Bluetooth
 *   de la tablet, aparece arriba de cualquier módulo con el motivo claro y un botón directo
 *   para reconectar sin salir de la tarea actual.
 */
@Composable
fun BannerImpresoraGlobal() {
    val estadoImpresora by ImpresionPrefs.estadoFlow.collectAsState()
    val scope = rememberCoroutineScope()
    var reconectando by remember { mutableStateOf(false) }

    val esVisible = estadoImpresora.tieneImpresoraAsignada && estadoImpresora.tieneProblemaConexion

    AnimatedVisibility(
        visible = esVisible,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
            color = FDColors.Warning.copy(alpha = 0.94f),
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PrintDisabled,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = estadoImpresora.detalleEstado,
                        style = TokensFarmadon.tipografia.cuerpoPequeno.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (estadoImpresora.estadoConexion == EstadoConexionImpresora.CONEXION_PERDIDA) {
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = {
                            if (reconectando) return@OutlinedButton
                            val mac = estadoImpresora.mac
                            if (mac.isBlank()) return@OutlinedButton
                            reconectando = true
                            scope.launch {
                                try {
                                    BluetoothImpresoraManager.reconectarPadre(mac)
                                } finally {
                                    reconectando = false
                                }
                            }
                        },
                        enabled = !reconectando,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.8f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        if (reconectando) {
                            com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                                size = 12.dp,
                                strokeWidth = 1.8.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reconectando…",
                                style = TokensFarmadon.tipografia.etiqueta.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Reconectar",
                                style = TokensFarmadon.tipografia.etiqueta.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
