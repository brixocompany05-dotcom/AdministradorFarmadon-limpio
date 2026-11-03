package com.app.administradorfarmadon.autenticacion.login.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteAccion
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteTipo
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteUi
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaVidrioApple

/**
 * Aviso de incidente del login: causa real, salida clara y cierre con un toque.
 * Se presenta sobre vidrio, en el mismo lenguaje que el resto de la pantalla.
 * Los botones de acción respetan el objetivo táctil mínimo de 48dp.
 *
 * @param incidente          aviso con su título, mensaje y salidas.
 * @param onAccionPrincipal  ejecuta la salida principal del aviso.
 * @param onAccionSecundaria ejecuta la salida secundaria o el cierre.
 * @param modifier           ajustes de posición y tamaño.
 */
@Composable
fun LoginIncidenteBubble(
    incidente: LoginIncidenteUi,
    onAccionPrincipal: (LoginIncidenteAccion) -> Unit,
    onAccionSecundaria: (LoginIncidenteAccion) -> Unit,
    modifier: Modifier = Modifier
) {
    val esOscuro = FDColors.isDark
    val colorTitulo = if (esOscuro) Color.White else FDColors.TextPrimary
    val colorSecundario = if (esOscuro) Color.White.copy(alpha = 0.65f) else FDColors.TextSecondary

    TarjetaVidrioApple(
        modifier = modifier.widthIn(max = 460.dp),
        colorFondo = if (esOscuro) Color.White.copy(alpha = 0.08f) else EstiloApple.fondoTarjeta,
        colorBorde = if (esOscuro) Color.White.copy(alpha = 0.16f) else FDColors.Border,
        elevacion = 18.dp,
        colorSombra = Color.Black.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        when (incidente.tipo) {
                            LoginIncidenteTipo.SIN_INTERNET -> EstiloApple.ambar.copy(alpha = 0.16f)
                            else -> EstiloApple.rojo.copy(alpha = 0.16f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = incidente.icono,
                    contentDescription = null,
                    tint = when (incidente.tipo) {
                        LoginIncidenteTipo.SIN_INTERNET -> EstiloApple.ambar
                        else -> EstiloApple.rojo
                    },
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = incidente.titulo,
                        style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colorTitulo,
                        modifier = Modifier.weight(1f)
                    )

                    // Target táctil mínimo 48x48dp: es la acción de escape de un panel bloqueante.
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onAccionSecundaria(LoginIncidenteAccion.Descartar) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = colorSecundario,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = incidente.mensaje,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    ),
                    color = colorSecundario
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    incidente.accionSecundaria?.let { accion ->
                        BotonTexto(
                            texto = when (accion) {
                                LoginIncidenteAccion.Descartar -> "Descartar"
                                LoginIncidenteAccion.LimpiarCampos -> "Limpiar"
                                LoginIncidenteAccion.IrARegistro -> "Registro"
                                LoginIncidenteAccion.CompletarRegistro -> "Completar"
                                LoginIncidenteAccion.ContactarSoporte -> "Soporte"
                                else -> "Cerrar"
                            },
                            onClick = { onAccionSecundaria(accion) },
                            color = colorSecundario
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    BotonPastilla(
                        texto = when (incidente.accionPrincipal) {
                            LoginIncidenteAccion.Reintentar -> "Reintentar"
                            LoginIncidenteAccion.IrARegistro -> "Ir a registro"
                            LoginIncidenteAccion.CompletarRegistro -> "Completar registro"
                            LoginIncidenteAccion.ContactarSoporte -> "Soporte"
                            LoginIncidenteAccion.CorregirSolicitud -> "Corregir"
                            else -> "Aceptar"
                        },
                        onClick = { onAccionPrincipal(incidente.accionPrincipal) },
                        principal = true,
                        modifier = Modifier.heightIn(min = 44.dp)
                    )
                }
            }
        }
    }
}
