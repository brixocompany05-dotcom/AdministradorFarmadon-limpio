package com.app.administradorfarmadon.soporte.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.soporte.modelo.CanalesSoporteOficial

/**
 * Cabecera de iOS del módulo Soporte.
 *
 * Título grande arriba y su subtítulo debajo, sin recuadros: la navegación la
 * da el menú lateral, así que no hay "volver" que tenga sentido. Los canales
 * oficiales (WhatsApp y correo) viven en su propia fila y **solo aparecen si
 * la central los publicó**: nunca se inventa un dato de contacto (R11).
 *
 * @param sede Nombre de la sede desde la que se escribe.
 * @param casosAbiertos Cuántas solicitudes siguen abiertas.
 * @param cargando true mientras llegan los datos del servidor.
 * @param canales Canales oficiales publicados por la central.
 * @param onCanalWhatsApp Aviso al abrir el canal de WhatsApp.
 * @param onCanalEmail Aviso al abrir el canal de correo.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun BarraSoporteApple(
    sede: String,
    casosAbiertos: Int,
    cargando: Boolean,
    canales: CanalesSoporteOficial,
    onCanalWhatsApp: () -> Unit,
    onCanalEmail: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Título grande: manda la pantalla, como en iOS.
        Text(
            text = "Soporte BRIXO",
            style = EstiloApple.tituloGrande,
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Subtítulo: dónde escribe y cuántas solicitudes tiene abiertas.
        Text(
            text = when {
                cargando -> "Cargando tus solicitudes…"
                casosAbiertos == 0 -> "Sede: $sede · sin casos abiertos"
                casosAbiertos == 1 -> "Sede: $sede · 1 caso abierto"
                else -> "Sede: $sede · $casosAbiertos casos abiertos"
            },
            style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Canales oficiales: fila propia, nunca junto al título.
        if (canales.tieneWhatsapp || canales.tieneEmail) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canales.tieneWhatsapp) {
                    CanalSoportePilla(
                        texto = "WhatsApp",
                        icono = null,
                        onClick = onCanalWhatsApp
                    )
                }
                if (canales.tieneEmail) {
                    CanalSoportePilla(
                        texto = "Correo",
                        icono = Icons.Default.Email,
                        onClick = onCanalEmail
                    )
                }
            }
        }
    }
}

/**
 * Píldora de canal oficial: blanca, con borde de pelo y con la forma totalmente
 * redondeada de iOS.
 *
 * @param texto Nombre del canal.
 * @param icono Icono opcional a la izquierda.
 * @param onClick Aviso al tocarla.
 */
@Composable
private fun CanalSoportePilla(
    texto: String,
    icono: ImageVector?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.heightIn(min = 32.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icono != null) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = texto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    color = FDColors.TextPrimary,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}
