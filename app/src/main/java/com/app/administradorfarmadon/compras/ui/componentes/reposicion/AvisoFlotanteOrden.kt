package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.app.administradorfarmadon.compras.recepcion.logica.ConflictoLote
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Aviso flotante con el aire de una notificación de iOS.
 *
 * Informa sin bloquear la pantalla y sin regañar: ícono en su ficha de color,
 * título y una explicación breve; si hay una decisión que tomar, las acciones
 * viven en su propia fila (F7) para que nada se aplaste.
 *
 * @param visible Controla la entrada y salida animada.
 * @param icono Símbolo que resume el tipo de aviso.
 * @param colorAcento Color del ícono y de su ficha (azul, ámbar o rojo).
 * @param titulo Frase corta que dice qué pasó.
 * @param mensaje Explicación humana de la consecuencia y la salida.
 * @param modifier Modificador externo de posición.
 * @param zIndice Prioridad de dibujado sobre el contenido de la pantalla.
 * @param colorTitulo Color opcional del título cuando el aviso lo amerita.
 * @param acciones Fila opcional de botones; si no hay, el aviso es solo informativo.
 */
@Composable
private fun BannerFlotanteApple(
    visible: Boolean,
    icono: ImageVector,
    colorAcento: Color,
    titulo: String,
    mensaje: String,
    modifier: Modifier = Modifier,
    zIndice: Float = 90f,
    colorTitulo: Color = FDColors.TextPrimary,
    acciones: (@Composable RowScope.() -> Unit)? = null
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .zIndex(zIndice)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colorAcento.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icono,
                            contentDescription = null,
                            tint = colorAcento,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = titulo,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = colorTitulo
                        )
                        Text(
                            text = mensaje,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
                if (acciones != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        acciones()
                    }
                }
            }
        }
    }
}

/**
 * Avisa que la orden cambió en otra terminal y ofrece refrescar los saldos.
 *
 * @param visible Controla la aparición del aviso.
 * @param onActualizar Recarga la orden con los datos vigentes del servidor.
 * @param onDescartar Cierra el aviso sin recargar.
 * @param modifier Modificador externo.
 */
@Composable
fun AvisoFlotanteOrdenActualizada(
    visible: Boolean,
    onActualizar: () -> Unit,
    onDescartar: () -> Unit,
    modifier: Modifier = Modifier
) {
    BannerFlotanteApple(
        visible = visible,
        icono = Icons.Default.Sync,
        colorAcento = EstiloApple.acento,
        titulo = "La orden cambió en otra terminal",
        mensaje = "Se registraron entregas o cambios recientes. Actualiza para trabajar con los saldos vigentes.",
        modifier = modifier,
        zIndice = 100f
    ) {
        BotonPastilla(
            texto = "Salir",
            onClick = onDescartar,
            modifier = Modifier.weight(1f)
        )
        BotonPastilla(
            texto = "Actualizar",
            onClick = onActualizar,
            principal = true,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Avisa que la orden ya fue cerrada o cancelada en otra terminal.
 *
 * @param visible Controla la aparición del aviso.
 * @param onEntendido Cierra el aviso con calma.
 * @param modifier Modificador externo.
 */
@Composable
fun AvisoFlotanteOrdenCerrada(
    visible: Boolean,
    onEntendido: () -> Unit,
    modifier: Modifier = Modifier
) {
    BannerFlotanteApple(
        visible = visible,
        icono = Icons.Default.Warning,
        colorAcento = EstiloApple.rojo,
        titulo = "La orden ya fue cerrada o cancelada",
        mensaje = "Otro usuario finalizó esta orden en otra terminal. No se pueden ingresar más recepciones.",
        modifier = modifier,
        zIndice = 100f
    ) {
        Spacer(Modifier.weight(1f))
        BotonPastilla(
            texto = "Entendido",
            onClick = onEntendido,
            modifier = Modifier.height(36.dp)
        )
    }
}

/**
 * Alerta en tiempo real cuando un lote ya pertenece a otro producto o está
 * duplicado entre filas (R3, R18, 12-cerebro-diseno).
 *
 * @param conflicto Conflicto detectado, o null cuando ya se corrigió.
 * @param onCorregir Lleva el foco a la fila que debe corregirse.
 * @param modifier Modificador externo.
 */
@Composable
fun AvisoFlotanteConflictoLote(
    conflicto: ConflictoLote?,
    onCorregir: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (conflicto == null) return

    val mensaje = if (conflicto.esDeInventario) {
        buildString {
            append("El lote existente N° ${conflicto.loteNumero} pertenece al producto ")
            append("'${conflicto.productoDuplicadoNombre}'")
            if (conflicto.vencimientoExistente.isNotBlank()) {
                append(" (vence ${conflicto.vencimientoExistente}, ")
                append("stock: ${conflicto.stockExistente.toInt()} und)")
            }
            append(". No lo asignes a '${conflicto.productoActualNombre}'.")
        }
    } else {
        "Le estás asignando el lote N° ${conflicto.loteNumero} a " +
            "'${conflicto.productoActualNombre}', pero ya fue asignado a " +
            "'${conflicto.productoDuplicadoNombre}'. Bórralo de una de las filas " +
            "para poder asentar."
    }

    BannerFlotanteApple(
        visible = true,
        icono = Icons.Default.Warning,
        colorAcento = EstiloApple.rojo,
        titulo = if (conflicto.esDeInventario) {
            "Lote existente pertenece a otro producto"
        } else {
            "Lote duplicado en esta orden"
        },
        mensaje = mensaje,
        modifier = modifier,
        zIndice = 90f,
        colorTitulo = EstiloApple.rojo
    ) {
        Spacer(Modifier.weight(1f))
        BotonPastilla(
            texto = "Corregir",
            onClick = onCorregir,
            principal = true,
            modifier = Modifier.height(36.dp)
        )
    }
}

/**
 * Aviso informativo (no alarmista) para la recepción de mercadería: dice con
 * calma que otra persona ya está recibiendo esta orden en otra terminal, razón
 * por la cual los campos llegan bloqueados desde el primer segundo (R22, R26).
 *
 * @param nombre Nombre de quien está recibiendo, o null cuando ya terminó.
 * @param modifier Modificador externo.
 */
@Composable
fun AvisoFlotantePresenciaAjena(
    nombre: String?,
    modifier: Modifier = Modifier
) {
    // Retiene el último nombre conocido para que, cuando la presencia ajena
    // expira, el aviso SALGA con la animación suave y no desaparezca en seco.
    var ultimoNombre by remember { mutableStateOf<String?>(null) }
    if (nombre != null) ultimoNombre = nombre

    val nombreMostrado = ultimoNombre ?: return

    BannerFlotanteApple(
        visible = nombre != null,
        icono = Icons.Default.Info,
        colorAcento = EstiloApple.ambar,
        titulo = "Otro compañero está recibiendo esta orden",
        mensaje = com.app.administradorfarmadon.compras.modelo.describirAvisoPresenciaHumana(
            nombreMostrado
        ),
        modifier = modifier,
        zIndice = 95f
    )
}
