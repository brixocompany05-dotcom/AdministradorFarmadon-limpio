package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.PASOS_BORRADO_PRODUCTO
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ProgresoBorrado
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.Check
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Circle
import compose.icons.feathericons.Trash2
import compose.icons.feathericons.X

/** Motivo auditado único del borrado desde la ficha de producto. */
internal const val MOTIVO_BORRADO_PRODUCTO = "Baja definitiva desde ficha de producto"

/**
 * Panel lateral derecho del borrado definitivo de un producto.
 *
 * Contenido puro, sin ventana propia: la pantalla anfitriona lo ubica a la
 * derecha empujando su contenido hacia la izquierda (sin aplastarlo ni
 * reducirlo), y el avance paso a paso viene del repositorio
 * (`ProgresoBorrado`, pasos [PASOS_BORRADO_PRODUCTO]). Confirmación, avance
 * y error viven en un solo lugar: sin diálogo centrado ni banner superior.
 */
@Composable
internal fun PanelBorradoProductoApple(
    productoNombre: String,
    progreso: ProgresoBorrado?,
    procesando: Boolean,
    error: String?,
    onConfirmar: () -> Unit,
    onCerrar: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
        color = EstiloApple.fondoTarjeta,
        shadowElevation = 16.dp
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(EstiloApple.rojo.copy(alpha = 0.11f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.Trash2,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Eliminar producto",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = productoNombre,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!procesando) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .clickable { onCerrar() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = "Cerrar",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            val mostrarPasos = progreso != null || procesando || error != null
            if (!mostrarPasos) {
                Text(
                    text = "«$productoNombre» se retirará del catálogo de forma definitiva.",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        lineHeight = 21.sp
                    ),
                    color = FDColors.TextPrimary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Su historial se conserva archivado en auditoría",
                        "Sale de los carritos de reposición",
                        "Sus reclamos abiertos se cierran registrados"
                    ).forEach { frase ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Check,
                                contentDescription = null,
                                tint = EstiloApple.verde,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = frase,
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val pasoActual = progreso?.paso ?: 0
                    PASOS_BORRADO_PRODUCTO.forEachIndexed { indice, etiqueta ->
                        val completado = indice < pasoActual
                        val enCurso = procesando && error == null && indice == pasoActual
                        val esFallo = error != null && indice == pasoActual
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when {
                                completado -> Icon(
                                    imageVector = FeatherIcons.CheckCircle,
                                    contentDescription = null,
                                    tint = EstiloApple.verde,
                                    modifier = Modifier.size(18.dp)
                                )
                                enCurso -> CargaApple(
                                    color = EstiloApple.acento,
                                    size = 16.dp,
                                    strokeWidth = 2.dp
                                )
                                esFallo -> Icon(
                                    imageVector = FeatherIcons.AlertTriangle,
                                    contentDescription = null,
                                    tint = EstiloApple.rojo,
                                    modifier = Modifier.size(18.dp)
                                )
                                else -> Icon(
                                    imageVector = FeatherIcons.Circle,
                                    contentDescription = null,
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = etiqueta.replaceFirstChar { it.uppercase() },
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = if (enCurso || esFallo) {
                                        FontWeight.SemiBold
                                    } else {
                                        FontWeight.Normal
                                    }
                                ),
                                color = when {
                                    completado -> FDColors.TextSecondary
                                    enCurso || esFallo -> FDColors.TextPrimary
                                    else -> FDColors.TextTertiary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (procesando && progreso != null) {
                        Text(
                            text = progreso.textoPersona(),
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }

            if (error != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = EstiloApple.rojo.copy(alpha = 0.08f),
                    border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = FeatherIcons.AlertTriangle,
                            contentDescription = null,
                            tint = EstiloApple.rojo,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "No se pudo eliminar",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = error,
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp
                                ),
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            when {
                procesando -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(EstiloApple.fondoPista),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CargaApple(
                            color = EstiloApple.acento,
                            size = 16.dp,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Eliminando…",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextSecondary
                        )
                    }
                }
                error != null -> Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BotonPanelBorrado(
                        texto = "Reintentar",
                        colorFondo = EstiloApple.acento,
                        colorTexto = Color.White,
                        onClick = onConfirmar
                    )
                    BotonPanelBorrado(
                        texto = "Cerrar",
                        colorFondo = EstiloApple.fondoPista,
                        colorTexto = FDColors.TextPrimary,
                        onClick = onCerrar
                    )
                }
                else -> Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BotonPanelBorrado(
                        texto = "Sí, eliminar",
                        colorFondo = EstiloApple.rojo,
                        colorTexto = Color.White,
                        onClick = onConfirmar
                    )
                    BotonPanelBorrado(
                        texto = "Cancelar",
                        colorFondo = EstiloApple.fondoPista,
                        colorTexto = FDColors.TextPrimary,
                        onClick = onCerrar
                    )
                }
            }
        }
    }
}

@Composable
private fun BotonPanelBorrado(
    texto: String,
    colorFondo: Color,
    colorTexto: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(50.dp))
            .background(colorFondo)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colorTexto
        )
    }
}
