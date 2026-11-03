package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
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
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DatoFilaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.FichaHeredable

/**
 * Tarjeta con la ficha que ya existe en otra sede del mismo negocio.
 *
 * No es un diálogo ni un menú de Android: es una tarjeta con esquinas grandes,
 * sombra suave y aire entre los datos, como una hoja de Ajustes de iOS. Cuenta
 * en tres lecturas —de dónde viene, qué producto es y con qué envase nace— y
 * deja UNA acción clara: heredarla sin volver a teclearla.
 *
 * Reglas que la tarjeta deja visibles para que nadie se confunda:
 * - Dice la sede de origen para que se entienda por qué aparece ese producto.
 * - Muestra el envase matriz del documento (una caja de 100 es una caja, no un
 *   blíster de 10): la ficha nueva nace con la misma identidad.
 * - Solo se llenan los campos vacíos: lo escrito a mano no se pisa.
 * - El stock de esta sede empieza en 0: no se arrastra mercadería de la otra.
 *
 * @param ficha Ficha real encontrada en la otra sede.
 * @param onUsar Aviso para heredar la ficha al formulario.
 * @param onDescartar Aviso para cerrar la tarjeta sin cambiar nada.
 * @param modifier Modificador del contenedor (ancho y márgenes los decide la pantalla).
 */
@Composable
fun TarjetaFichaOtraSede(
    ficha: FichaHeredable,
    onUsar: () -> Unit,
    onDescartar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val envase = ficha.envaseCanonico

    // Datos que la ficha guarda de verdad: lo vacío no se dibuja (cero relleno).
    val filas = buildList {
        if (ficha.categoriaNombre.isNotBlank()) add("Categoría" to ficha.categoriaNombre)
        if (envase.detalle.isNotBlank()) add("Envase" to envase.detalle)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            EncabezadoSedeOrigen(nombreSede = ficha.sucursalNombre)

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = ficha.nombre.ifBlank { "Producto sin nombre" },
                    style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (ficha.principioActivo.isNotBlank()) {
                    Text(
                        text = "Principio activo: ${ficha.principioActivo}",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (filas.isNotEmpty()) {
                Surface(
                    color = EstiloApple.fondoPista,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
                        filas.forEachIndexed { indice, (etiqueta, valor) ->
                            if (indice > 0) LineaFina()
                            DatoFilaApple(etiqueta = etiqueta, valor = valor)
                        }
                    }
                }
            }

            Text(
                text = "Se llena solo lo que falte y el stock de esta sede empieza en 0.",
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                color = FDColors.TextTertiary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BotonPastilla(
                    texto = "Usar esta ficha",
                    onClick = onUsar,
                    icono = Icons.Outlined.Inventory2,
                    principal = true,
                    modifier = Modifier.weight(1f)
                )
                BotonPastilla(
                    texto = "Ahora no",
                    onClick = onDescartar,
                    modifier = Modifier.weight(0.75f)
                )
            }
        }
    }
}

/**
 * Encabezado con la procedencia de la ficha: de dónde viene este producto.
 *
 * @param nombreSede Nombre visible de la sede donde ya se vende.
 */
@Composable
private fun EncabezadoSedeOrigen(nombreSede: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(EstiloApple.acento.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Inventory2,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = "Ya existe en tu farmacia",
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = EstiloApple.acento,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = nombreSede.ifBlank { "Otra sede" },
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
