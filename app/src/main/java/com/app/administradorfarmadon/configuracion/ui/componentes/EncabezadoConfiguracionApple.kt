package com.app.administradorfarmadon.configuracion.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EncabezadoApple

/**
 * Encabezado del Centro de Configuración con el aspecto de iOS: título grande
 * a la izquierda y una sola línea de apoyo debajo que dice qué se puede
 * administrar desde aquí.
 *
 * La cabecera vive en el kit de Apple ([EncabezadoApple]) para que Configuración
 * y Compras compartan el mismo título grande sin duplicar medidas (F1).
 *
 * @param titulo Nombre de la pantalla.
 * @param subtitulo Explicación corta de qué hay adentro.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun EncabezadoConfiguracionApple(
    titulo: String,
    subtitulo: String,
    modifier: Modifier = Modifier
) {
    EncabezadoApple(
        titulo = titulo,
        subtitulo = subtitulo,
        modifier = modifier
    )
}
