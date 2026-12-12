package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoTextoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoHojaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Confirmación para suspender o reactivar el acceso de un colaborador, con
 * el aspecto de iOS.
 *
 * @param nombreUsuario Nombre del colaborador.
 * @param estaActivo true si el acceso está habilitado (se va a suspender).
 * @param onConfirm Aviso al confirmar.
 * @param onDismiss Aviso al cerrar sin hacer nada.
 */
@Composable
fun DialogoConfirmarSuspension(
    nombreUsuario: String,
    estaActivo: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val accion = if (estaActivo) "Suspender acceso" else "Reactivar acceso"

    AlertaApple(
        titulo = "¿$accion?",
        mensaje = if (estaActivo) {
            "¿Confirmas que deseas suspender el acceso de \"$nombreUsuario\"? No podrá abrir caja ni ingresar al sistema, pero su historial de ventas quedará intacto."
        } else {
            "¿Confirmas que deseas reactivar el acceso de \"$nombreUsuario\" al punto de venta?"
        },
        icono = Icons.Default.Block,
        colorIcono = if (estaActivo) EstiloApple.rojo else EstiloApple.verde,
        textoPrimario = accion,
        onPrimario = onConfirm,
        destructiva = estaActivo,
        textoSecundario = "Cancelar",
        onSecundario = onDismiss
    )
}

/**
 * Confirmación para descartar los cambios escritos en el formulario, con el
 * aspecto de iOS. "Seguir editando" es la acción principal: nada de lo que
 * la persona escribió se pierde por un toque fuera de lugar.
 *
 * @param onConfirmDescartar Aviso al descartar los cambios.
 * @param onDismiss Aviso al seguir editando.
 */
@Composable
fun DialogoDescartarCambiosUsuarios(
    onConfirmDescartar: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertaApple(
        titulo = "¿Descartar cambios no guardados?",
        mensaje = "Tienes datos sin guardar en el formulario. Si sales ahora, las modificaciones se perderán.",
        icono = Icons.Default.DeleteOutline,
        colorIcono = EstiloApple.rojo,
        textoPrimario = "Seguir editando",
        onPrimario = onDismiss,
        textoSecundario = "Descartar",
        onSecundario = onConfirmDescartar
    )
}

/**
 * Baja de un colaborador con el aspecto de iOS.
 *
 * Pide el motivo antes de confirmar: la baja deja de ser un toque y pasa a
 * ser una decisión. "Dar de baja" queda apagado mientras no haya motivo.
 *
 * @param nombreUsuario Nombre del colaborador.
 * @param motivo Motivo de la baja.
 * @param onMotivoChange Aviso al escribir el motivo.
 * @param onConfirm Aviso al confirmar la baja.
 * @param onDismiss Aviso al cerrar sin hacer nada.
 */
@Composable
fun DialogoConfirmarEliminarUsuario(
    nombreUsuario: String,
    motivo: String,
    onMotivoChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    DialogoHojaApple(onDismissRequest = onDismiss, anchoMaximo = 360.dp) {
        // Regla "Bloquear Teclado": este diálogo tampoco abre el teclado si está activada.
        AplicarBloqueoTecladoVentana()

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "¿Dar de baja a \"$nombreUsuario\"?",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Perderá el acceso de inmediato y saldrá de la lista activa. Su ficha se archivará: podrás recontratarlo cuando quieras desde la sección Dados de baja.",
                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )

            CampoTextoApple(
                texto = motivo,
                onTextoCambiado = { if (it.length <= 200) onMotivoChange(it) },
                marcador = "Motivo de la baja (obligatorio)"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BotonPastilla(
                    texto = "Cancelar",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                BotonPastilla(
                    texto = "Dar de baja",
                    onClick = onConfirm,
                    principal = true,
                    colorFondo = EstiloApple.rojo,
                    habilitado = motivo.trim().isNotBlank(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
