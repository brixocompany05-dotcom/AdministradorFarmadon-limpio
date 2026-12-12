package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Alerta de iOS: la tarjeta que aparece en el centro de la pantalla para
 * preguntar o avisar de algo que necesita una respuesta.
 *
 * Es un paso de un solo boton de texto arriba y las acciones en píldoras
 * abajo, con el título centrado. No hay botones con marco ni tresrayas: el
 * mensaje se lee de un vistazo y la salida está a un toque.
 *
 * @param titulo Titular de la alerta.
 * @param mensaje Explicación en palabras simples.
 * @param textoPrimario Nombre de la acción principal.
 * @param onPrimario Aviso al elegir la acción principal.
 * @param icono Glifo opcional arriba del título.
 * @param colorIcono Color del glifo.
 * @param textoSecundario Nombre de la acción secundaria (opcional).
 * @param onSecundario Aviso al elegir la acción secundaria.
 * @param destructiva true si la acción principal borra o revierte algo.
 * @param detalle Nota contextual dentro de una cápsula (opcional).
 * @param error Causa real de un fallo, visible sin cerrar la alerta (opcional).
 * @param habilitada false mientras una operación está en curso: bloquea las
 *   acciones y el cierre para no duplicar ni perder el trabajo escrito.
 * @param cargando true mientras la acción principal está en curso: muestra el
 *   indicador de actividad en el botón principal y bloquea el cierre.
 */
@Composable
fun AlertaApple(
    titulo: String,
    mensaje: String,
    textoPrimario: String,
    onPrimario: () -> Unit,
    icono: androidx.compose.ui.graphics.vector.ImageVector? = null,
    colorIcono: Color = EstiloApple.acento,
    textoSecundario: String? = null,
    onSecundario: (() -> Unit)? = null,
    destructiva: Boolean = false,
    detalle: String? = null,
    error: String? = null,
    habilitada: Boolean = true,
    cargando: Boolean = false
) {
    val colorAccion = if (destructiva) EstiloApple.rojo else EstiloApple.acento
    val puedeInteractuar = habilitada && !cargando

    Dialog(
        onDismissRequest = {
            if (puedeInteractuar) {
                onSecundario?.invoke() ?: onPrimario()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .padding(24.dp),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (icono != null) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .background(colorIcono.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icono,
                                contentDescription = null,
                                tint = colorIcono,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Text(
                        text = titulo,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = mensaje,
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    if (!detalle.isNullOrBlank()) {
                        Text(
                            text = detalle,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = FDColors.TextTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EstiloApple.fondoPista, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    if (!error.isNullOrBlank()) {
                        NotaEnLineaApple(
                            icono = Icons.Default.Warning,
                            texto = error,
                            color = EstiloApple.rojo
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    BotonPastilla(
                        texto = textoPrimario,
                        onClick = onPrimario,
                        principal = true,
                        habilitado = habilitada,
                        cargando = cargando,
                        colorFondo = if (destructiva) EstiloApple.rojo else null,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (textoSecundario != null && onSecundario != null) {
                        BotonPastilla(
                            texto = textoSecundario,
                            onClick = onSecundario,
                            habilitado = puedeInteractuar,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
