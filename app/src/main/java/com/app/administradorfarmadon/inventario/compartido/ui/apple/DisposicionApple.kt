package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Reparto iPadOS en dos columnas para las pantallas de trabajo.
 *
 * En tablet horizontal y escritorio, la mitad de la pantalla no se desperdicia:
 * el contexto (lote, motivo, nota) va a la izquierda y la decisión (cantidad,
 * balance, confirmación) a la derecha, sin scroll vertical para lo esencial.
 * En teléfono o en una ventana angosta las dos columnas se apilan en el mismo
 * orden, sin cortar ni aplastar nada (R18/R22).
 *
 * El ancho se mide sobre el contenedor real, no sobre la pantalla: la misma
 * pantalla puede vivir dentro de un panel más angosto.
 *
 * @param modifier Modificador del contenedor.
 * @param anchoMinimo A partir de este ancho se usan dos columnas.
 * @param izquierda Contenido de la columna de contexto.
 * @param derecha Contenido de la columna de decisión.
 */
@Composable
fun DosColumnasApple(
    modifier: Modifier = Modifier,
    anchoMinimo: Dp = 720.dp,
    izquierda: @Composable () -> Unit,
    derecha: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth >= anchoMinimo) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier.weight(0.46f),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    izquierda()
                }
                Column(
                    modifier = Modifier.weight(0.54f),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    derecha()
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                izquierda()
                derecha()
            }
        }
    }
}
