package com.app.administradorfarmadon.autenticacion.login.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.logica.SolicitudEstadoUi
import com.app.administradorfarmadon.autenticacion.login.logica.TonoEstadoSolicitud
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaVidrioApple

/**
 * Pantalla de acceso restringido: dice el motivo real y ofrece volver al inicio.
 *
 * @param s             medidas adaptativas del tema.
 * @param message       motivo real del bloqueo (nunca vacío: lo escribe la puerta).
 * @param titulo        título del bloqueo.
 * @param onVolverClick devuelve a la pantalla de inicio de sesión.
 */
@Composable
fun AccesoRestringidoContent(
    s: MedidaAdaptativa,
    message: String,
    titulo: String = "Acceso restringido",
    onVolverClick: () -> Unit
) {
    val esOscuro = FDColors.isDark
    val colorTitulo = if (esOscuro) Color.White else FDColors.TextPrimary
    val colorSecundario = if (esOscuro) Color.White.copy(alpha = 0.6f) else FDColors.TextSecondary

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(EstiloApple.ambar.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = titulo,
            color = colorTitulo,
            style = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.SemiBold
            ),
            textAlign = TextAlign.Center
        )

        Text(
            text = message,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = colorSecundario,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (esOscuro) Color.White.copy(alpha = 0.06f) else EstiloApple.fondoPista,
                    RoundedCornerShape(12.dp)
                )
                .padding(16.dp)
        )

        BotonPastilla(
            texto = "Volver",
            onClick = onVolverClick,
            principal = true,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        )
    }
}

/**
 * Velo de carga del login: dice lo que de verdad se está haciendo y siempre
 * deja salir con Cancelar.
 *
 * @param s             medidas adaptativas del tema.
 * @param detalleCarga  operación real en curso (la escribe quien la inicia).
 * @param onCancelar    corta la operación en vuelo y vuelve al formulario.
 */
@Composable
internal fun LoadingOverlay(
    s: MedidaAdaptativa,
    detalleCarga: String,
    onCancelar: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        TarjetaVidrioApple(
            modifier = Modifier.widthIn(max = 320.dp),
            colorFondo = Color.White.copy(alpha = 0.08f),
            colorBorde = Color.White.copy(alpha = 0.16f),
            elevacion = 16.dp,
            colorSombra = Color.Black.copy(alpha = 0.6f)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    color = EstiloApple.acento,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    "Conectando con el servidor...",
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White
                )
                if (detalleCarga.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        detalleCarga,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = Color.White.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                BotonTexto(
                    texto = "Cancelar",
                    onClick = onCancelar,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }
    }
}

/**
 * Aviso del estado de la solicitud: dibuja el rótulo, el mensaje y el tono que
 * el modelo definió (una sola verdad); no interpreta ni inventa estados.
 *
 * @param estado     estado real de la solicitud leído del servidor.
 * @param onCerrar   cierra el aviso.
 * @param onCorregir lleva a corregir la solicitud cuando la central lo pidió.
 * @param modifier   ajustes de posición y tamaño.
 */
@Composable
internal fun SolicitudEstadoOverlay(
    estado: SolicitudEstadoUi,
    onCerrar: () -> Unit,
    onCorregir: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorEstado = when (estado.tono) {
        TonoEstadoSolicitud.ERROR -> EstiloApple.rojo
        TonoEstadoSolicitud.ALERTA -> EstiloApple.ambar
        TonoEstadoSolicitud.EXITO -> EstiloApple.verde
        TonoEstadoSolicitud.NEUTRO -> EstiloApple.grisIcono
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {},
        contentAlignment = Alignment.Center
    ) {
        TarjetaVidrioApple(
            modifier = modifier.widthIn(max = 420.dp),
            colorFondo = Color.White.copy(alpha = 0.08f),
            colorBorde = Color.White.copy(alpha = 0.16f),
            elevacion = 16.dp,
            colorSombra = Color.Black.copy(alpha = 0.6f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(colorEstado)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Estado de tu solicitud",
                        style = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            letterSpacing = 0.4.sp
                        ),
                        color = Color.White.copy(alpha = 0.6f)
                    )
                }

                Text(
                    estado.etiqueta,
                    style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = colorEstado
                )

                Text(
                    estado.mensaje,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    ),
                    color = Color.White.copy(alpha = 0.8f)
                )

                if (estado.correccionSolicitada && estado.fechaCorreccion.isBlank()) {
                    BotonPastilla(
                        texto = "Corregir mi solicitud",
                        onClick = onCorregir,
                        icono = Icons.Default.EditNote,
                        principal = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BotonPastilla(
                        texto = "Cerrar",
                        onClick = onCerrar,
                        principal = true
                    )
                }
            }
        }
    }
}
