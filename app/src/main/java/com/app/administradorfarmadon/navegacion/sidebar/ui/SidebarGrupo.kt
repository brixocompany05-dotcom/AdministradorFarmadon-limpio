package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa

/**
 * Grupo del menú lateral: título opcional y sus opciones debajo.
 *
 * El título usa el estilo de iOS: versalitas pequeñas, semibold y grises,
 * alineadas con el hueco que dejan los iconos de las filas. Si alguna opción
 * del grupo es la ruta actual, el título se tiñe de acento para que la persona
 * sepa dónde está de un vistazo.
 *
 * Las categorías técnicas (operación, sistema) no muestran título: solo
 * separan. Contraído, el título se vuelve una línea fina.
 *
 * @param label Nombre de la categoría.
 * @param isActive Si alguna opción del grupo es la ruta actual.
 * @param isCollapsed Si el menú está contraído (solo iconos).
 * @param content Opciones del grupo.
 */
@Composable
fun SidebarGrupo(
    label: String,
    isActive: Boolean = false,
    isCollapsed: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val s = recordarMedidaAdaptativa()
    val mostrarLabel = label.isNotBlank() &&
            !label.equals("OPERACIÓN", ignoreCase = true) &&
            !label.equals("OPERACION", ignoreCase = true) &&
            !label.equals("SISTEMA", ignoreCase = true)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (mostrarLabel) (if (isCollapsed) s.sm * 1.25f else s.md * 1.4f) else s.xs)
    ) {
        if (mostrarLabel) {
            androidx.compose.animation.Crossfade(
                targetState = isCollapsed,
                animationSpec = androidx.compose.animation.core.tween(200),
                label = "grupo_colapso"
            ) { colapsado ->
                if (colapsado) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = s.lg, vertical = s.xs * 1.5f)
                            .fillMaxWidth()
                            .height(s.separatorH)
                            .background(SidebarTheme.Border.copy(alpha = 0.35f))
                    )
                } else {
                    Text(
                        text = label.uppercase(),
                        style = FDType.Label.copy(
                            color = if (isActive) {
                                SidebarTheme.acento
                            } else {
                                SidebarTheme.TextSecondary.copy(alpha = 0.55f)
                            },
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.9.sp
                        ),
                        modifier = Modifier.padding(
                            start = SidebarMetrics.insetPastilla + s.sm,
                            end = s.md,
                            top = s.xs,
                            bottom = s.xs * 1.5f
                        )
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(top = if (mostrarLabel && !isCollapsed) s.xs else 0.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}
