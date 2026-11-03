package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoIaSugerencia
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CondicionVenta

/**
 * Tarjeta flotante estilo Apple con la interpretación de la ayuda.
 *
 * No es un diálogo ni un menú de Android: es una tarjeta con sombra suave,
 * esquinas grandes y animación de entrada, que flota sobre el panel derecho
 * (o la barra inferior en pantalla angosta). No llena nada hasta que la
 * persona toca "Usar"; "Descartar" deja el formulario intacto.
 *
 * @param sugerencia Propuesta completa que devolvió la ayuda.
 * @param nombreActual Nombre que escribió la persona (contexto del aviso).
 * @param onUsar Aviso para aplicar la propuesta a los campos vacíos.
 * @param onDescartar Aviso para cerrar sin cambiar nada.
 * @param modifier Modificador del contenedor (posición y ancho los decide la pantalla).
 */
@Composable
fun TarjetaSugerenciaIa(
    sugerencia: ProductoIaSugerencia,
    nombreActual: String,
    onUsar: () -> Unit,
    onDescartar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nombreVisible = sugerencia.nombreComercialSugerido.trim()
        .ifBlank { sugerencia.nombreCorregido.trim() }
        .ifBlank { nombreActual.trim().ifBlank { "Producto" } }
    val esInterpretacion = sugerencia.nombreComercialSugerido.isNotBlank() &&
        !sugerencia.nombreComercialSugerido.equals(nombreActual.trim(), ignoreCase = true)
    val corrigeNombre = sugerencia.nombreCorregido.isNotBlank() &&
        !sugerencia.nombreCorregido.equals(nombreActual.trim(), ignoreCase = true)

    val presentacion = listOf(
        sugerencia.empaque.trim(),
        listOf(sugerencia.cantidadContenido.trim(), sugerencia.unidadMedida.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
    ).filter { it.isNotBlank() }.joinToString(" · ")

    val datos = listOf(sugerencia.categoriaNombre.trim(), presentacion)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    val senalMedica = sugerencia.requiereReceta || sugerencia.esRefrigerado ||
        sugerencia.principioActivo.isNotBlank()
    val condicionSugerida = CondicionVenta.desdeClave(sugerencia.clasificacionControl)
        ?.takeUnless { it == CondicionVenta.VENTA_LIBRE && senalMedica }
    val condicion = when {
        condicionSugerida != null -> condicionSugerida.etiqueta
        sugerencia.requiereReceta -> "Con receta"
        sugerencia.esRefrigerado -> "Refrigerado"
        senalMedica -> "Condición de venta por definir"
        else -> "Venta libre"
    }

    Surface(
        modifier = modifier,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        shadowElevation = 16.dp,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(FDSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "La ayuda cree que es",
                    style = FDType.Caption.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.acento
                    ),
                    modifier = Modifier.weight(1f)
                )
                if (esInterpretacion || corrigeNombre) {
                    Text(
                        text = if (esInterpretacion) "Interpretado" else "Corregido",
                        style = FDType.Caption.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = EstiloApple.ambar
                        )
                    )
                }
            }

            Text(
                text = nombreVisible,
                style = FDType.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (datos.isNotBlank()) {
                Text(
                    text = datos,
                    style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                )
            }
            if (sugerencia.principioActivo.isNotBlank()) {
                Text(
                    text = "Principio activo: ${sugerencia.principioActivo.trim()}",
                    style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                )
            }
            Text(
                text = condicion,
                style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextTertiary)
            )

            Spacer(modifier = Modifier.size(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BotonPastilla(
                    texto = "Usar",
                    onClick = onUsar,
                    principal = true,
                    modifier = Modifier.weight(1f)
                )
                BotonPastilla(
                    texto = "Descartar",
                    onClick = onDescartar,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Solo se llenan los campos vacíos.",
                style = FDType.Caption.copy(fontSize = 10.sp, color = FDColors.TextTertiary)
            )
        }
    }
}
