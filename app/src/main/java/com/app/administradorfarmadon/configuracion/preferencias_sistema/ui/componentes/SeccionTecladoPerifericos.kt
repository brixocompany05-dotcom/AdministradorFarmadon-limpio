package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo

/**
 * Sección de preferencias de teclado en pantalla y periféricos de la terminal.
 *
 * Permite apagar por completo el teclado táctil Viora cuando se opera con
 * teclado físico (sin ocupar espacio en ninguna pantalla) o mantenerlo activo
 * con minimización inteligente ante tecleo humano.
 */
@Composable
fun SeccionTecladoPerifericos(modifier: Modifier = Modifier) {
    val mostrarTecladoEnPantalla by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    var minimizarAlTeclear by remember { mutableStateOf(UxPrefs.minimizarTecladoProductoAlTeclear) }

    Column(modifier = modifier) {
        TituloGrupo("Teclado y pistola")

        TarjetaGrupo {
            FilaInterruptorPreferencia(
                titulo = "Teclado Viora en pantalla",
                descripcion = "Apágalo si usas teclado físico; no aparecerá ni ocupará espacio en ninguna pantalla.",
                icono = Icons.Outlined.Keyboard,
                colorIcono = EstiloApple.acento,
                checked = mostrarTecladoEnPantalla,
                onCheckedChange = { UxPrefs.mostrarTecladoVioraEnPantalla = it }
            )
            AnimatedVisibility(visible = mostrarTecladoEnPantalla) {
                Column {
                    HorizontalDivider(
                        color = EstiloApple.bordeTarjeta.copy(alpha = 0.7f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 58.dp)
                    )
                    FilaInterruptorPreferencia(
                        titulo = "Minimizar el teclado en pantalla al teclear",
                        descripcion = "Solo con tecleo humano; la pistola de códigos nunca lo minimiza.",
                        icono = Icons.Outlined.KeyboardHide,
                        colorIcono = EstiloApple.textoSecundario,
                        checked = minimizarAlTeclear,
                        onCheckedChange = {
                            minimizarAlTeclear = it
                            UxPrefs.minimizarTecladoProductoAlTeclear = it
                        }
                    )
                }
            }
        }
    }
}
