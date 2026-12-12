package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Icono de campana limpio estilo Apple SF Symbols (trazo fino redondeado).
 */
internal val CampanaAppleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "CampanaApple",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        val trazo = SolidColor(Color.Black)
        // Aro superior discreto
        path(
            stroke = trazo,
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(12f, 2.5f)
            verticalLineTo(4f)
        }
        // Silueta estilizada de campana
        path(
            stroke = trazo,
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(18f, 9.5f)
            curveTo(18f, 6.2f, 15.3f, 4f, 12f, 4f)
            curveTo(8.7f, 4f, 6f, 6.2f, 6f, 9.5f)
            curveTo(6f, 13.8f, 4.3f, 15.8f, 3.6f, 16.6f)
            curveTo(3.2f, 17.1f, 3.5f, 17.8f, 4.2f, 17.8f)
            horizontalLineTo(19.8f)
            curveTo(20.5f, 17.8f, 20.8f, 17.1f, 20.4f, 16.6f)
            curveTo(19.7f, 15.8f, 18f, 13.8f, 18f, 9.5f)
            close()
        }
        // Badajo inferior suave
        path(
            stroke = trazo,
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(10.2f, 20.3f)
            curveTo(10.7f, 21.1f, 11.3f, 21.5f, 12f, 21.5f)
            curveTo(12.7f, 21.5f, 13.3f, 21.1f, 13.8f, 20.3f)
        }
    }.build()
}

/**
 * Icono de filtro tipo embudo limpio (reemplaza las barras de ecualizador).
 */
internal val FiltroEmbudoAppleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "FiltroEmbudoApple",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        val trazo = SolidColor(Color.Black)
        path(
            stroke = trazo,
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(4.2f, 5.2f)
            horizontalLineTo(19.8f)
            curveTo(20.4f, 5.2f, 20.7f, 5.9f, 20.3f, 6.4f)
            lineTo(14.3f, 13.2f)
            verticalLineTo(18.6f)
            curveTo(14.3f, 19.0f, 14.0f, 19.3f, 13.7f, 19.5f)
            lineTo(10.7f, 20.9f)
            curveTo(10.2f, 21.1f, 9.7f, 20.8f, 9.7f, 20.2f)
            verticalLineTo(13.2f)
            lineTo(3.7f, 6.4f)
            curveTo(3.3f, 5.9f, 3.6f, 5.2f, 4.2f, 5.2f)
            close()
        }
    }.build()
}
