package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Iconos editoriales duotono diseñados en Figma (VIORA · 28dp) para el sidebar.
 * Combinan una placa de relleno suave (18 % de opacidad) con trazos limpios de 2 px
 * para verse más grandes, elegantes y distintos a los iconos tradicionales de Android.
 */
internal object IconosSidebarModernos {

    private val trazo = SolidColor(Color.Black)
    private val rellenoDuotono = SolidColor(Color.Black.copy(alpha = 0.18f))

    val Ventas: ImageVector by lazy {
        ImageVector.Builder("VioraVentas", 28.dp, 28.dp, 28f, 28f).apply {
            path(
                fill = rellenoDuotono,
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(4f, 7.5f)
                curveTo(4f, 5.6f, 5.6f, 4f, 7.5f, 4f)
                lineTo(20.5f, 4f)
                curveTo(22.4f, 4f, 24f, 5.6f, 24f, 7.5f)
                lineTo(24f, 18.5f)
                curveTo(24f, 21.5f, 21.5f, 24f, 18.5f, 24f)
                lineTo(9.5f, 24f)
                curveTo(6.5f, 24f, 4f, 21.5f, 4f, 18.5f)
                close()
            }
            path(
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9.5f, 11.5f)
                curveTo(9.5f, 14.2f, 11.5f, 16f, 14f, 16f)
                curveTo(16.5f, 16f, 18.5f, 14.2f, 18.5f, 11.5f)
            }
        }.build()
    }

    val Inventario: ImageVector by lazy {
        ImageVector.Builder("VioraInventario", 28.dp, 28.dp, 28f, 28f).apply {
            path(
                fill = rellenoDuotono,
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14f, 3f)
                lineTo(24f, 8.2f)
                lineTo(24f, 19.8f)
                lineTo(14f, 25f)
                lineTo(4f, 19.8f)
                lineTo(4f, 8.2f)
                close()
            }
            path(
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 8.2f)
                lineTo(14f, 13.4f)
                lineTo(24f, 8.2f)
                moveTo(14f, 13.4f)
                lineTo(14f, 25f)
            }
        }.build()
    }

    val Compras: ImageVector by lazy {
        ImageVector.Builder("VioraCompras", 28.dp, 28.dp, 28f, 28f).apply {
            path(
                fill = rellenoDuotono,
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 7f)
                lineTo(17f, 7f)
                lineTo(17f, 19f)
                lineTo(3f, 19f)
                close()
            }
            path(
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(17f, 10.5f)
                lineTo(22f, 10.5f)
                lineTo(25f, 14f)
                lineTo(25f, 19f)
                lineTo(17f, 19f)
                close()
            }
            path(
                fill = trazo
            ) {
                moveTo(8f, 20f)
                curveTo(9.4f, 20f, 10.5f, 21.1f, 10.5f, 22.5f)
                curveTo(10.5f, 23.9f, 9.4f, 25f, 8f, 25f)
                curveTo(6.6f, 25f, 5.5f, 23.9f, 5.5f, 22.5f)
                curveTo(5.5f, 21.1f, 6.6f, 20f, 8f, 20f)
                close()
                moveTo(20.5f, 20f)
                curveTo(21.9f, 20f, 23f, 21.1f, 23f, 22.5f)
                curveTo(23f, 23.9f, 21.9f, 25f, 20.5f, 25f)
                curveTo(19.1f, 25f, 18f, 23.9f, 18f, 22.5f)
                curveTo(18f, 21.1f, 19.1f, 20f, 20.5f, 20f)
                close()
            }
        }.build()
    }

    val Facturacion: ImageVector by lazy {
        ImageVector.Builder("VioraFacturacion", 28.dp, 28.dp, 28f, 28f).apply {
            path(
                fill = rellenoDuotono,
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 3f)
                lineTo(18f, 3f)
                lineTo(22f, 7f)
                lineTo(22f, 24f)
                lineTo(18f, 22f)
                lineTo(14f, 24f)
                lineTo(10f, 22f)
                lineTo(6f, 24f)
                close()
            }
            path(
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10f, 11f)
                lineTo(18f, 11f)
                moveTo(10f, 15.5f)
                lineTo(15.5f, 15.5f)
            }
        }.build()
    }

    val Clientes: ImageVector by lazy {
        ImageVector.Builder("VioraClientes", 28.dp, 28.dp, 28f, 28f).apply {
            path(
                fill = rellenoDuotono,
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14f, 4.2f)
                curveTo(16.3f, 4.2f, 18.2f, 6.1f, 18.2f, 8.4f)
                curveTo(18.2f, 10.7f, 16.3f, 12.6f, 14f, 12.6f)
                curveTo(11.7f, 12.6f, 9.8f, 10.7f, 9.8f, 8.4f)
                curveTo(9.8f, 6.1f, 11.7f, 4.2f, 14f, 4.2f)
                close()
            }
            path(
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 23.5f)
                curveTo(5f, 19.2f, 9f, 16.5f, 14f, 16.5f)
                curveTo(19f, 16.5f, 23f, 19.2f, 23f, 23.5f)
            }
        }.build()
    }

    val Reportes: ImageVector by lazy {
        ImageVector.Builder("VioraReportes", 28.dp, 28.dp, 28f, 28f).apply {
            path(
                fill = rellenoDuotono,
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 16f)
                lineTo(9f, 16f)
                lineTo(9f, 23f)
                lineTo(5f, 23f)
                close()
                moveTo(12f, 10f)
                lineTo(16f, 10f)
                lineTo(16f, 23f)
                lineTo(12f, 23f)
                close()
                moveTo(19f, 5f)
                lineTo(23f, 5f)
                lineTo(23f, 23f)
                lineTo(19f, 23f)
                close()
            }
        }.build()
    }

    val Soporte: ImageVector by lazy {
        ImageVector.Builder("VioraSoporte", 28.dp, 28.dp, 28f, 28f).apply {
            path(
                fill = rellenoDuotono,
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 6f)
                curveTo(5f, 4.3f, 6.3f, 3f, 8f, 3f)
                lineTo(20f, 3f)
                curveTo(21.7f, 3f, 23f, 4.3f, 23f, 6f)
                lineTo(23f, 17f)
                curveTo(23f, 18.7f, 21.7f, 20f, 20f, 20f)
                lineTo(12f, 20f)
                lineTo(7f, 24f)
                lineTo(7f, 20f)
                lineTo(8f, 20f)
                curveTo(6.3f, 20f, 5f, 18.7f, 5f, 17f)
                close()
            }
            path(
                stroke = trazo,
                strokeLineWidth = 2.4f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(10f, 11.5f)
                lineTo(10.2f, 11.5f)
                moveTo(14f, 11.5f)
                lineTo(14.2f, 11.5f)
                moveTo(18f, 11.5f)
                lineTo(18.2f, 11.5f)
            }
        }.build()
    }

    val Ajustes: ImageVector by lazy {
        ImageVector.Builder("VioraAjustes", 28.dp, 28.dp, 28f, 28f).apply {
            path(
                fill = rellenoDuotono,
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14f, 5f)
                lineTo(22f, 9.5f)
                lineTo(22f, 18.5f)
                lineTo(14f, 23f)
                lineTo(6f, 18.5f)
                lineTo(6f, 9.5f)
                close()
            }
            path(
                stroke = trazo,
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14f, 11f)
                curveTo(15.7f, 11f, 17f, 12.3f, 17f, 14f)
                curveTo(17f, 15.7f, 15.7f, 17f, 14f, 17f)
                curveTo(12.3f, 17f, 11f, 15.7f, 11f, 14f)
                curveTo(11f, 12.3f, 12.3f, 11f, 14f, 11f)
                close()
            }
        }.build()
    }
}
