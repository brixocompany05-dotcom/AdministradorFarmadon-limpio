package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * 🍏 PANEL DE TECLADO STUDIO APPLE FLOTANTE (TABLET Y MODO HORIZONTAL).
 *
 * Características:
 * - Altura reducida y proporcionada: sin botones innecesarios como "Siguiente".
 * - Cero colores grisáceos: teclas limpias blancas y nítidas estilo Apple.
 * - Barra superior de arrastre (Drag Handle): se puede deslizar hacia abajo para ocultar o tocar.
 * - Ancho ergonómico: teclado numérico compacto (max 310.dp) centrado, cómodo para los dedos.
 */
@Composable
fun PanelStudioAsistenteYTeclado(
    campoActivo: CampoActivoCrearProducto,
    onTecla: (String) -> Unit,
    onBorrar: () -> Unit,
    onSiguienteCampo: () -> Unit,
    onMinimizar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val esOscuro = FDColors.isDark
    val anchoMax = if (campoActivo.esNumerico) 310.dp else 620.dp

    Surface(
        modifier = modifier
            .widthIn(max = anchoMax)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = if (esOscuro) Color(0xFF1C1C1E) else Color.White,
        border = BorderStroke(0.6.dp, if (esOscuro) Color(0x35FFFFFF) else Color(0x18000000)),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ── BARRA DE ARRASTRE TIPO APPLE (DRAG HANDLE PARA OCULTAR CON ARRASTRE) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 5.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount > 10f) {
                                onMinimizar?.invoke()
                            }
                        }
                    }
                    .clickable(enabled = onMinimizar != null) {
                        onMinimizar?.invoke()
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .background(
                            color = if (esOscuro) Color(0x50FFFFFF) else Color(0x30000000),
                            shape = CircleShape
                        )
                )
            }

            TecladoAppleCrearProducto(
                campoActivo = campoActivo,
                onTecla = onTecla,
                onBorrar = onBorrar,
                onBorrarTodo = {},
                onSiguienteCampo = onSiguienteCampo,
                compacto = false,
                enContenedorPropio = false,
                mostrarCabeceraInterna = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
