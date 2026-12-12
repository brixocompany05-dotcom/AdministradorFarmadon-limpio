package com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.TutorialResuelto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.CheckCircle

/**
 * Panel derecho limpio del tutorial:
 * Cabecera directa con píldora de estado + botón de acción, y el reproductor
 * animado ocupando el protagonismo sin tarjetas de texto repetidas.
 */
@Composable
fun PanelDetalleTutorial(
    tutorial: TutorialResuelto,
    onIrARuta: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val def = tutorial.definicion
    val ruta = def.rutaAccionDirecta
    val textoBoton = def.textoBotonAccion

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            InsigniaTutorialApple(
                icono = def.icono,
                colorSemantico = def.colorInsignia,
                tamano = 42.dp,
                radio = 12.dp,
                activo = true
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = def.titulo,
                        color = EstiloApple.textoTitulo,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    tutorial.estadoVivo?.let { vivo ->
                        val colorVivo = if (vivo.completado) EstiloApple.verde else EstiloApple.ambar
                        Surface(
                            shape = CircleShape,
                            color = colorVivo.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (vivo.completado) {
                                    Icon(
                                        imageVector = FeatherIcons.CheckCircle,
                                        contentDescription = null,
                                        tint = colorVivo,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                Text(
                                    text = vivo.etiquetaBadge,
                                    color = colorVivo,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Text(
                    text = tutorial.estadoVivo?.takeIf { !it.completado }?.detalleEstado ?: def.subtitulo,
                    color = EstiloApple.textoSecundario,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (ruta != null && textoBoton != null && tutorial.accionDisponible && onIrARuta != null) {
                Surface(
                    onClick = { onIrARuta(ruta) },
                    shape = CircleShape,
                    color = EstiloApple.acento
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = textoBoton,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = FeatherIcons.ArrowRight,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        LineaFina()

        ReproductorTutorialAnimado(
            tutorialId = def.id,
            escena = def.escenaVisual,
            pasos = def.pasos
        )
    }
}
