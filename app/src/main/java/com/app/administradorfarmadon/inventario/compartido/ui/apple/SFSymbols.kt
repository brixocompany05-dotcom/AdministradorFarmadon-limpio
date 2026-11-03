package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 🍏 COLECCIÓN DE ICONOS VECTORIALES ESTILO APPLE SF SYMBOLS.
 *
 * Reemplaza los iconos Material Design estándar de Android por la geometría
 * curva, trazos limpios y proporciones de Apple SF Symbols de iOS / iPadOS.
 */
object SFSymbols {

    /**
     * SF Symbol: exclamationmark.triangle.fill (Apple Warning).
     * Triángulo de advertencia redondeado característico de iOS con exclamación en píldora.
     */
    val ExclamationmarkTriangle: ImageVector by lazy {
        ImageVector.Builder(
            name = "SFExclamationmarkTriangle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                // Contorno redondeado Apple del triángulo
                moveTo(10.59f, 2.86f)
                curveTo(11.21f, 1.73f, 12.79f, 1.73f, 13.41f, 2.86f)
                lineTo(22.68f, 19.34f)
                curveTo(23.29f, 20.43f, 22.50f, 21.80f, 21.27f, 21.80f)
                horizontalLineTo(2.73f)
                curveTo(1.50f, 21.80f, 0.71f, 20.43f, 1.32f, 19.34f)
                close()
                // Píldora de exclamación vertical Apple
                moveTo(12f, 7.8f)
                curveTo(12.55f, 7.8f, 13f, 8.25f, 13f, 8.8f)
                verticalLineTo(14.2f)
                curveTo(13f, 14.75f, 12.55f, 15.2f, 12f, 15.2f)
                curveTo(11.45f, 15.2f, 11f, 14.75f, 11f, 14.2f)
                verticalLineTo(8.8f)
                curveTo(11f, 8.25f, 11.45f, 7.8f, 12f, 7.8f)
                close()
                // Punto circular de exclamación
                moveTo(12f, 16.8f)
                curveTo(12.66f, 16.8f, 13.2f, 17.34f, 13.2f, 18f)
                curveTo(13.2f, 18.66f, 12.66f, 19.2f, 12f, 19.2f)
                curveTo(11.34f, 19.2f, 10.8f, 18.66f, 10.8f, 18f)
                curveTo(10.8f, 17.34f, 11.34f, 16.8f, 12f, 16.8f)
                close()
            }
        }.build()
    }

    /**
     * SF Symbol: pencil (Apple Pencil / Edit).
     * El icónico lápiz estilizado de Apple con punta fina y borrador superior.
     */
    val Pencil: ImageVector by lazy {
        ImageVector.Builder(
            name = "SFPencil",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(17.71f, 3.29f)
                curveTo(18.10f, 2.90f, 18.73f, 2.90f, 19.12f, 3.29f)
                lineTo(20.71f, 4.88f)
                curveTo(21.10f, 5.27f, 21.10f, 5.90f, 20.71f, 6.29f)
                lineTo(8.29f, 18.71f)
                curveTo(8.11f, 18.89f, 7.87f, 19.00f, 7.61f, 19.00f)
                horizontalLineTo(4.50f)
                curveTo(4.22f, 19.00f, 4.00f, 18.78f, 4.00f, 18.50f)
                verticalLineTo(15.39f)
                curveTo(4.00f, 15.13f, 4.11f, 14.89f, 4.29f, 14.71f)
                lineTo(17.71f, 3.29f)
                close()
                // Separador de la punta
                moveTo(16.29f, 6.12f)
                lineTo(6.00f, 16.41f)
                verticalLineTo(17.00f)
                horizontalLineTo(6.59f)
                lineTo(16.88f, 6.71f)
                lineTo(16.29f, 6.12f)
                close()
            }
        }.build()
    }

    /**
     * SF Symbol: shippingbox.fill (Apple Package / Inventory).
     * Caja de producto Apple con solapa y perspectiva sutil.
     */
    val ShippingBox: ImageVector by lazy {
        ImageVector.Builder(
            name = "SFShippingBox",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(3.50f, 5.25f)
                curveTo(3.50f, 4.28f, 4.28f, 3.50f, 5.25f, 3.50f)
                horizontalLineTo(18.75f)
                curveTo(19.72f, 3.50f, 20.50f, 4.28f, 20.50f, 5.25f)
                verticalLineTo(7.50f)
                horizontalLineTo(3.50f)
                verticalLineTo(5.25f)
                close()
                moveTo(3.50f, 9.00f)
                horizontalLineTo(20.50f)
                verticalLineTo(18.75f)
                curveTo(20.50f, 19.72f, 19.72f, 20.50f, 18.75f, 20.50f)
                horizontalLineTo(5.25f)
                curveTo(4.28f, 20.50f, 3.50f, 19.72f, 3.50f, 18.75f)
                verticalLineTo(9.00f)
                close()
                moveTo(9.50f, 11.50f)
                curveTo(9.09f, 11.50f, 8.75f, 11.84f, 8.75f, 12.25f)
                curveTo(8.75f, 12.66f, 9.09f, 13.00f, 9.50f, 13.00f)
                horizontalLineTo(14.50f)
                curveTo(14.91f, 13.00f, 15.25f, 12.66f, 15.25f, 12.25f)
                curveTo(15.25f, 11.84f, 14.91f, 11.50f, 14.50f, 11.50f)
                horizontalLineTo(9.50f)
                close()
            }
        }.build()
    }

    /**
     * SF Symbol: arrow.clockwise (Apple Reload / Retry).
     */
    val ArrowClockwise: ImageVector by lazy {
        ImageVector.Builder(
            name = "SFArrowClockwise",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(12f, 4f)
                curveTo(7.58f, 4f, 4f, 7.58f, 4f, 12f)
                curveTo(4f, 16.42f, 7.58f, 20f, 12f, 20f)
                curveTo(15.73f, 20f, 18.84f, 17.44f, 19.71f, 14f)
                horizontalLineTo(17.61f)
                curveTo(16.83f, 16.33f, 14.61f, 18f, 12f, 18f)
                curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
                curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
                curveTo(13.72f, 6f, 15.26f, 6.82f, 16.27f, 8.12f)
                lineTo(14f, 10.5f)
                horizontalLineTo(20f)
                verticalLineTo(4.5f)
                lineTo(17.71f, 6.79f)
                curveTo(16.32f, 5.07f, 14.28f, 4f, 12f, 4f)
                close()
            }
        }.build()
    }

    /**
     * SF Symbol: checkmark (Apple Checkmark).
     * Trazo curvo balanceado de confirmación característico de iOS.
     */
    val Checkmark: ImageVector by lazy {
        ImageVector.Builder(
            name = "SFCheckmark",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(20.29f, 6.29f)
                curveTo(20.68f, 6.68f, 20.68f, 7.31f, 20.29f, 7.71f)
                lineTo(9.71f, 18.29f)
                curveTo(9.32f, 18.68f, 8.68f, 18.68f, 8.29f, 18.29f)
                lineTo(3.71f, 13.71f)
                curveTo(3.32f, 13.32f, 3.32f, 12.68f, 3.71f, 12.29f)
                curveTo(4.10f, 11.90f, 4.74f, 11.90f, 5.12f, 12.29f)
                lineTo(9.00f, 16.17f)
                lineTo(18.88f, 6.29f)
                curveTo(19.27f, 5.90f, 19.90f, 5.90f, 20.29f, 6.29f)
                close()
            }
        }.build()
    }

    /**
     * SF Symbol: xmark (Apple Close / Cancel / Cross).
     */
    val Xmark: ImageVector by lazy {
        ImageVector.Builder(
            name = "SFXmark",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(5.29f, 5.29f)
                curveTo(5.68f, 4.90f, 6.32f, 4.90f, 6.71f, 5.29f)
                lineTo(12.00f, 10.59f)
                lineTo(17.29f, 5.29f)
                curveTo(17.68f, 4.90f, 18.32f, 4.90f, 18.71f, 5.29f)
                curveTo(19.10f, 5.68f, 19.10f, 6.32f, 18.71f, 6.71f)
                lineTo(13.41f, 12.00f)
                lineTo(18.71f, 17.29f)
                curveTo(19.10f, 17.68f, 19.10f, 18.32f, 18.71f, 18.71f)
                curveTo(18.32f, 19.10f, 17.68f, 19.10f, 17.29f, 18.71f)
                lineTo(12.00f, 13.41f)
                lineTo(6.71f, 18.71f)
                curveTo(6.32f, 19.10f, 5.68f, 19.10f, 5.29f, 18.71f)
                curveTo(4.90f, 18.32f, 4.90f, 17.68f, 5.29f, 17.29f)
                lineTo(10.59f, 12.00f)
                lineTo(5.29f, 6.71f)
                curveTo(4.90f, 6.32f, 4.90f, 5.68f, 5.29f, 5.29f)
                close()
            }
        }.build()
    }

    /**
     * SF Symbol: delete.backward (Apple Backspace / Delete Left).
     * El característico icono de borrado de teclado en iOS/iPadOS.
     */
    val DeleteLeft: ImageVector by lazy {
        ImageVector.Builder(
            name = "SFDeleteLeft",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(8.50f, 4.50f)
                curveTo(8.00f, 4.50f, 7.50f, 4.80f, 7.15f, 5.25f)
                lineTo(1.40f, 11.45f)
                curveTo(1.05f, 11.85f, 1.05f, 12.45f, 1.40f, 12.85f)
                lineTo(7.15f, 19.05f)
                curveTo(7.50f, 19.50f, 8.00f, 19.80f, 8.50f, 19.80f)
                horizontalLineTo(20.50f)
                curveTo(21.60f, 19.80f, 22.50f, 18.90f, 22.50f, 17.80f)
                verticalLineTo(6.50f)
                curveTo(22.50f, 5.40f, 21.60f, 4.50f, 20.50f, 4.50f)
                horizontalLineTo(8.50f)
                close()
                moveTo(8.80f, 6.50f)
                horizontalLineTo(20.50f)
                verticalLineTo(17.80f)
                horizontalLineTo(8.80f)
                lineTo(3.90f, 12.15f)
                lineTo(8.80f, 6.50f)
                close()
                moveTo(11.29f, 9.29f)
                lineTo(13.59f, 11.59f)
                lineTo(15.88f, 9.29f)
                lineTo(17.29f, 10.71f)
                lineTo(15.00f, 13.00f)
                lineTo(17.29f, 15.29f)
                lineTo(15.88f, 16.71f)
                lineTo(13.59f, 14.41f)
                lineTo(11.29f, 16.71f)
                lineTo(9.88f, 15.29f)
                lineTo(12.17f, 13.00f)
                lineTo(9.88f, 10.71f)
                close()
            }
        }.build()
    }
}
