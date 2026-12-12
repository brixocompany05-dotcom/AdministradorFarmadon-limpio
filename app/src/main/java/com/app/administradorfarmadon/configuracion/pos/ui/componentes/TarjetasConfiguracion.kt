package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Tarjeta contenedor de las secciones de configuración POS, con el aspecto de
 * Ajustes de iOS: tarjeta blanca con borde de pelo, cuadro de icono de color
 * y una línea de pelo que separa la cabecera del contenido.
 *
 * @param icono Glifo de la sección.
 * @param titulo Nombre de la sección.
 * @param descripcion Explicación de qué se configura ahí.
 * @param contenido Contenido de la sección.
 */
@Composable
fun TarjetaContenedorSeccion(
    icono: ImageVector,
    titulo: String,
    descripcion: String,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(EstiloApple.acento.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = descripcion,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }
        }

        LineaFina()

        contenido()
    }
}

/**
 * Fila de opción con interruptor estilo Apple limpio y compacto.
 */
@Composable
fun TarjetaSwitchInteractiva(
    titulo: String,
    descripcion: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contenidoAdicional: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EstiloApple.fondoPista)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = descripcion,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary
                )
            }
            InterruptorApple(activo = checked) { onCheckedChange(!checked) }
        }
        contenidoAdicional?.invoke()
    }
}

/**
 * Grupo visual de píldoras táctiles para elegir una opción con un toque (R31).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> PildorasOpcionPos(
    pregunta: String,
    opciones: List<Pair<T, String>>,
    seleccionada: T,
    onSeleccionar: (T) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = pregunta,
            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            opciones.forEach { (valor, etiqueta) ->
                val activa = valor == seleccionada
                Surface(
                    onClick = { onSeleccionar(valor) },
                    shape = RoundedCornerShape(99.dp),
                    color = if (activa) EstiloApple.acento else EstiloApple.fondoPista,
                    border = BorderStroke(
                        0.6.dp,
                        if (activa) EstiloApple.acento else FDColors.Border
                    )
                ) {
                    Text(
                        text = etiqueta,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (activa) Color.White else FDColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

/**
 * Cápsula − / + táctil para ajustar cantidades pequeñas sin teclado (R31).
 */
@Composable
fun CapsulaStepperPos(
    etiqueta: String,
    subtitulo: String,
    valorTexto: String,
    puedeRestar: Boolean,
    puedeSumar: Boolean,
    onRestar: () -> Unit,
    onSumar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EstiloApple.fondoPista)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = etiqueta,
                style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            Text(
                text = subtitulo,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(EstiloApple.fondoTarjeta)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Surface(
                onClick = onRestar,
                enabled = puedeRestar,
                shape = CircleShape,
                color = if (puedeRestar) EstiloApple.fondoPista else Color.Transparent,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Reducir",
                        tint = if (puedeRestar) FDColors.TextPrimary else EstiloApple.textoMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = valorTexto,
                style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary,
                modifier = Modifier.padding(horizontal = 6.dp)
            )

            Surface(
                onClick = onSumar,
                enabled = puedeSumar,
                shape = CircleShape,
                color = if (puedeSumar) EstiloApple.acento.copy(alpha = 0.14f) else Color.Transparent,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Aumentar",
                        tint = if (puedeSumar) EstiloApple.acento else EstiloApple.textoMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Banner de feedback de éxito o advertencia, con el aspecto de iOS: caja de
 * color con el mensaje y una X para cerrarla.
 *
 * @param mensaje Texto del aviso.
 * @param esError true si es un error.
 * @param onCerrar Aviso al cerrar el aviso.
 */
@Composable
fun BannerMensaje(
    mensaje: String,
    esError: Boolean,
    onCerrar: () -> Unit
) {
    val color = if (esError) EstiloApple.rojo else EstiloApple.verde

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (esError) Icons.Default.ErrorOutline else Icons.Default.CheckCircleOutline,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = mensaje,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .clickable { onCerrar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Cerrar",
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}
