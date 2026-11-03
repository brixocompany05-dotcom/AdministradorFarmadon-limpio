package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PopoverAncladoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.anclaMenu

/**
 * Selector de sede del menú lateral con el aspecto de Ajustes de iOS.
 *
 * No es el desplegable típico de Android: es una **lista agrupada** que baja
 * justo debajo del control que la abrió, con las filas separadas por líneas de
 * pelo.
 *
 * - La **sede principal** se distingue: va primera, con su estrella y sin
 *   número, porque es la que manda sobre las demás.
 * - Las demás van **enumeradas 01, 02, 03…** en el orden en que la app las
 *   muestra, con el número en una chapa para que se lean de un vistazo.
 * - La activa se marca con el visto bueno de iOS y su número se tiñe del color
 *   de acento.
 *
 * @param sedes Sedes activas disponibles.
 * @param sedeActualId Id de la sede activa.
 * @param sedeActualNombre Nombre visible de la sede activa.
 * @param puedeCambiar Si la persona puede elegir sede (más de una y con plan
 *   que lo permita). Cuando es false solo se muestra el dato, sin chevron.
 * @param onSeleccionar Aviso con la sede elegida.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun SelectorSedeApple(
    sedes: List<Sucursal>,
    sedeActualId: String,
    sedeActualNombre: String,
    puedeCambiar: Boolean = true,
    onSeleccionar: (Sucursal) -> Unit,
    modifier: Modifier = Modifier
) {
    var abierto by remember { mutableStateOf(false) }
    var anclaje by remember { mutableStateOf(IntOffset.Zero) }

    // La principal manda: va primera y sin número. Las demás se enumeran.
    // La enumeración se calcula por posición (nunca por id), así una sede sin
    // id no rompe ni duplica números.
    val filas = remember(sedes) {
        buildList {
            sedes.firstOrNull { it.esPrincipal }?.let { add(FilaSede(it, null)) }
            sedes.filter { !it.esPrincipal }.forEachIndexed { indice, sede ->
                add(FilaSede(sede, indice + 1))
            }
        }
    }

    val seleccionadaId = remember(sedeActualId, sedeActualNombre, sedes) {
        when {
            sedeActualId.isNotBlank() -> sedes.firstOrNull { it.id == sedeActualId }?.id
            else -> sedes.firstOrNull { it.nombre == sedeActualNombre }?.id
        }
    }

    Box(modifier = modifier) {
        // ── Disparador ──
        // Sin caja ni fondo gris: es una fila de texto con chevron, como las
        // filas que abren un menú en Ajustes de iOS. Con una sola sede no hay
        // chevron ni acción: el mismo componente para los dos casos.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .anclaMenu { anclaje = it }
                .then(
                    if (puedeCambiar) {
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { abierto = !abierto }
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SEDE",
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = SidebarTheme.TextSecondary.copy(alpha = 0.7f)
                )
                Text(
                    text = sedeActualNombre,
                    color = SidebarTheme.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (puedeCambiar) {
                Spacer(modifier = Modifier.width(8.dp))

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Cambiar de sede",
                    tint = SidebarTheme.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // ── Lista agrupada ──
        if (puedeCambiar) {
            PopoverAncladoApple(
                abierto = abierto,
                onCerrar = { abierto = false },
                ancho = 272.dp,
                offset = anclaje
            ) {
                Text(
                    text = "CAMBIAR DE SEDE",
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = SidebarTheme.TextSecondary.copy(alpha = 0.75f),
                    modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 6.dp)
                )

                filas.forEachIndexed { indice, fila ->
                    if (indice > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(SidebarTheme.Border.copy(alpha = 0.45f))
                        )
                    }
                    FilaSedeApple(
                        numero = fila.numero,
                        sede = fila.sede,
                        esPrincipal = fila.sede.esPrincipal,
                        seleccionada = fila.sede.id == seleccionadaId,
                        onClick = {
                            abierto = false
                            onSeleccionar(fila.sede)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Una sede con su número de orden dentro del selector.
 *
 * @param sede Datos de la sede.
 * @param numero Número de orden (null en la sede principal, que no se numera).
 */
private data class FilaSede(
    val sede: Sucursal,
    val numero: Int?
)

/**
 * Chapa con el número de orden de la sede, o la estrella de la principal.
 *
 * Es la misma chapa en el disparador y en la lista, para que la persona
 * reconozca la sede activa de un vistazo.
 *
 * @param numero Número de orden (null para la principal).
 * @param esPrincipal true si es la sede principal.
 * @param tintada true si la sede está activa (colorea la chapa de acento).
 */
@Composable
private fun ChapaSedeApple(
    numero: Int?,
    esPrincipal: Boolean,
    tintada: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    esPrincipal -> SidebarTheme.acento.copy(alpha = 0.16f)
                    tintada -> SidebarTheme.acento.copy(alpha = 0.10f)
                    else -> SidebarTheme.RellenoTenue
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (esPrincipal) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = "Sede principal",
                tint = SidebarTheme.acento,
                modifier = Modifier.size(14.dp)
            )
        } else {
            Text(
                text = numero?.let { "%02d".format(it) } ?: "",
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                ),
                color = if (tintada) SidebarTheme.acento else SidebarTheme.TextSecondary
            )
        }
    }
}

/**
 * Fila de una sede dentro de la lista agrupada.
 *
 * @param numero Número de orden de la sede (null para la principal).
 * @param sede Datos de la sede.
 * @param esPrincipal true si es la sede principal.
 * @param seleccionada true si es la sede activa.
 * @param onClick Aviso al tocar la fila.
 */
@Composable
private fun FilaSedeApple(
    numero: Int?,
    sede: Sucursal,
    esPrincipal: Boolean,
    seleccionada: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Chapa con el número de orden, al estilo iOS.
        ChapaSedeApple(
            numero = numero,
            esPrincipal = esPrincipal,
            tintada = seleccionada
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = sede.nombre,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = if (seleccionada || esPrincipal) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (seleccionada) SidebarTheme.acento else SidebarTheme.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (esPrincipal) {
                Text(
                    text = "Principal",
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = SidebarTheme.TextSecondary.copy(alpha = 0.8f)
                )
            }
        }

        if (seleccionada) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Sede activa",
                tint = SidebarTheme.acento,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
