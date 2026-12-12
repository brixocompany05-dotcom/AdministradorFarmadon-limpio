package com.app.administradorfarmadon.navegacion.ui

import androidx.compose.runtime.Composable
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.sesion.modelo.AvisoCambioSede
import compose.icons.FeatherIcons
import compose.icons.feathericons.MapPin

/**
 * Diálogo de cambio de sede que espera a la persona (R18, R22).
 *
 * Se muestra cuando a alguien le cambia la sucursal —reubicación en vivo,
 * caída de su sede con pase automático, o cambio ocurrido mientras estaba
 * desconectada— y se queda quieto hasta que toca "Entendido": nunca se
 * esconde solo por tiempo mientras atiende en mostrador. El botón de atrás
 * del sistema también confirma (no atrapa a la persona).
 *
 * @param aviso título, mensaje Origen → Destino y texto del botón.
 * @param onEntendido confirma la lectura y retira el diálogo.
 */
@Composable
fun DialogoCambioSede(
    aviso: AvisoCambioSede,
    onEntendido: () -> Unit
) {
    DialogoAccionApple(
        icono = FeatherIcons.MapPin,
        colorIcono = EstiloApple.acento,
        titulo = aviso.titulo,
        mensaje = aviso.mensaje,
        onCerrar = onEntendido,
        textoPrincipal = aviso.textoBoton,
        onPrincipal = onEntendido
    )
}
