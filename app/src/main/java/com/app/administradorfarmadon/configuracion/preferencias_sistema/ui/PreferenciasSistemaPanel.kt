package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.EncabezadoPreferenciasTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.FilaModuloPreferencias
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.PiePreferenciasTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.SeccionIdentidadTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.SeccionImpresionTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.SeccionInterfazTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.SeccionNuevaVentaPos
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.SeccionTecladoPerifericos
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo
import com.app.administradorfarmadon.navegacion.sidebar.datos.SidebarPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Hoja de Preferencias de la Terminal con el aspecto de Ajustes de iPhone.
 *
 * Raíz: tarjeta "Esta terminal" (solo lectura) y la lista de MÓDULOS con sus
 * preferencias. Seleccionar un módulo abre su sección (drill-down) con volver;
 * no es una sábana infinita de controles.
 *
 * Todo se guarda solo: el botón "Listo" solo cierra la hoja.
 *
 * @param isVisible true si la hoja está abierta.
 * @param onDismiss Aviso al cerrar la hoja.
 */
@Composable
fun PreferenciasSistemaPanel(
    isVisible: Boolean,
    onDismiss: () -> Unit
) {
    if (!isVisible) return

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            ImpresionPrefs.init(context)
            UxPrefs.init(context)
            SidebarPrefs.init(context)
        }
    }

    val onDismissRemembered = remember(onDismiss) { onDismiss }

    Dialog(
        onDismissRequest = onDismissRemembered,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AplicarBloqueoTecladoVentana()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 680.dp)
                    .padding(20.dp)
                    .graphicsLayer {
                        clip = true
                        shape = RoundedCornerShape(18.dp)
                    },
                shape = RoundedCornerShape(18.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 0.dp
            ) {
                var seccion by remember { mutableStateOf<SeccionPreferencias?>(null) }
                val onAbrirModuloRemembered = remember { { sec: SeccionPreferencias -> seccion = sec } }
                val onVolverRemembered = remember { { seccion = null } }

                Column(modifier = Modifier.fillMaxWidth()) {
                    EncabezadoPreferenciasTerminal(onCerrar = onDismissRemembered)
                    LineaFina()

                    AnimatedContent(
                        targetState = seccion,
                        transitionSpec = {
                            (fadeIn(tween(140)) + slideInHorizontally(tween(140)) { it / 8 }) togetherWith
                                (fadeOut(tween(100)) + slideOutHorizontally(tween(100)) { -it / 8 })
                        },
                        label = "preferenciasModulos",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .graphicsLayer()
                    ) { modulo ->
                        if (modulo == null) {
                            RaizPreferencias(onAbrirModulo = onAbrirModuloRemembered)
                        } else {
                            DetallePreferencias(modulo = modulo, onVolver = onVolverRemembered)
                        }
                    }

                    LineaFina()
                    PiePreferenciasTerminal(onCerrar = onDismissRemembered)
                }
            }
        }
    }
}

/** Secciones con contenido propio dentro de la hoja (raíz = ninguna elegida). */
private enum class SeccionPreferencias { NUEVA_VENTA, IMPRESION, TECLADO, INTERFAZ }

/** Raíz: identidad de la terminal + módulos con sus preferencias. */
@Composable
private fun RaizPreferencias(onAbrirModulo: (SeccionPreferencias) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SeccionIdentidadTerminal()

        Column {
            TituloGrupo("Preferencias")

            TarjetaGrupo {
                FilaModuloPreferencias(
                    iconoRes = R.drawable.ic_pref_nueva_venta,
                    titulo = "Nueva Venta",
                    resumen = "Pulso del día, sonidos, vista compacta y cobro",
                    onClick = { onAbrirModulo(SeccionPreferencias.NUEVA_VENTA) }
                )
                SeparadorModulo()
                FilaModuloPreferencias(
                    iconoRes = R.drawable.ic_pref_impresion,
                    titulo = "Impresión",
                    resumen = "Ticket automático al cobrar y tu impresora de caja",
                    onClick = { onAbrirModulo(SeccionPreferencias.IMPRESION) }
                )
                SeparadorModulo()
                FilaModuloPreferencias(
                    iconoRes = R.drawable.ic_pref_teclado_pistola,
                    titulo = "Teclado y pistola",
                    resumen = "Teclado Apple en pantalla y minimizado con teclado físico",
                    onClick = { onAbrirModulo(SeccionPreferencias.TECLADO) }
                )
                SeparadorModulo()
                FilaModuloPreferencias(
                    iconoRes = R.drawable.ic_pref_interfaz,
                    titulo = "Interfaz",
                    resumen = "Menú lateral contraído al abrir la aplicación",
                    onClick = { onAbrirModulo(SeccionPreferencias.INTERFAZ) }
                )
            }
        }
    }
}

/** Detalle de un módulo: barra de volver (Ajustes de iPhone) + su sección. */
@Composable
private fun DetallePreferencias(
    modulo: SeccionPreferencias,
    onVolver: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Volver: “‹ Preferencias” (raíz real), como en Ajustes de iPhone.
        // El título del módulo vive solo en su grupo, sin duplicar en 22sp.
        Row(
            modifier = Modifier
                .clickable(onClick = onVolver)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = "Volver a Preferencias",
                tint = EstiloApple.acento,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = "Preferencias",
                style = EstiloApple.cuerpo.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = EstiloApple.acento,
                maxLines = 1
            )
            Spacer(Modifier.weight(1f))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            when (modulo) {
                SeccionPreferencias.NUEVA_VENTA -> SeccionNuevaVentaPos()
                SeccionPreferencias.IMPRESION -> SeccionImpresionTerminal()
                SeccionPreferencias.TECLADO -> SeccionTecladoPerifericos()
                SeccionPreferencias.INTERFAZ -> SeccionInterfazTerminal()
            }
        }
    }
}

/** Separador de pelo entre filas de módulos (inset alineado al texto). */
@Composable
private fun SeparadorModulo() {
    HorizontalDivider(
        color = EstiloApple.bordeTarjeta.copy(alpha = 0.7f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = 58.dp)
    )
}
