package com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.ventas.cierrecaja.logica.ReglaArqueoCierre
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Filtros visuales para la animación mientras se procesa el cierre,
 * según lo que la cajera contó en la gaveta.
 */
enum class FiltroConteoCierre {
    SOLO_BILLETES,
    SOLO_MONEDAS,
    AMBOS
}

/**
 * Filtros visuales para el resultado final del cierre de turno.
 */
enum class FiltroResultadoCierre {
    EXITO_CUADRADA,
    EXITO_FALTANTE,
    EXITO_SOBRANTE,
    ERROR_CONEXION
}

/**
 * Clasificador puro para elegir la animación exacta sin mezclar estados.
 */
object FiltrosAnimacionCierre {
    fun clasificarConteo(conteoDenominaciones: Map<String, Int>): FiltroConteoCierre {
        var tieneBilletes = false
        var tieneMonedas = false
        for ((denom, cantidad) in conteoDenominaciones) {
            if (cantidad <= 0) continue
            val valor = MontoFormateador.normalizarMonto(denom) ?: continue
            if (valor >= 10.0) {
                tieneBilletes = true
            } else if (valor > 0.0) {
                tieneMonedas = true
            }
        }
        return when {
            tieneBilletes && tieneMonedas -> FiltroConteoCierre.AMBOS
            tieneMonedas -> FiltroConteoCierre.SOLO_MONEDAS
            else -> FiltroConteoCierre.SOLO_BILLETES
        }
    }

    fun clasificarResultado(diferenciaEfectivo: Double, huboError: Boolean): FiltroResultadoCierre {
        if (huboError) return FiltroResultadoCierre.ERROR_CONEXION
        return when {
            diferenciaEfectivo < -ReglaArqueoCierre.UMBRAL_ESPERADO -> FiltroResultadoCierre.EXITO_FALTANTE
            diferenciaEfectivo > ReglaArqueoCierre.UMBRAL_ESPERADO -> FiltroResultadoCierre.EXITO_SOBRANTE
            else -> FiltroResultadoCierre.EXITO_CUADRADA
        }
    }
}

/**
 * Clase/componente especializado en las animaciones vectoriales (Canvas) del cierre de caja,
 * con estilo Apple + Material 3 Expressive y filtros separados por estado.
 */
object AnimacionCierreCaja {

    @Composable
    fun Procesando(
        filtro: FiltroConteoCierre,
        modifier: Modifier = Modifier,
        size: Dp = 116.dp
    ) {
        val esOscuro = FDColors.isDark
        val infinite = rememberInfiniteTransition(label = "cierre_procesando")
        val progreso by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "progreso_conteo"
        )
        val pulso by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulso_conteo"
        )

        Canvas(modifier = modifier.size(size)) {
            when (filtro) {
                FiltroConteoCierre.SOLO_BILLETES -> dibujarMaquinaBilletes(progreso, pulso, esOscuro)
                FiltroConteoCierre.SOLO_MONEDAS -> dibujarManoMonedas(progreso, pulso, esOscuro)
                FiltroConteoCierre.AMBOS -> dibujarFajoYMonedas(progreso, pulso, esOscuro)
            }
        }
    }

    @Composable
    fun Resultado(
        filtro: FiltroResultadoCierre,
        modifier: Modifier = Modifier,
        size: Dp = 104.dp
    ) {
        val esOscuro = FDColors.isDark
        val infinite = rememberInfiniteTransition(label = "cierre_resultado")
        val flotar by infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "flotar_resultado"
        )
        val giro by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "giro_reintentar"
        )

        Canvas(modifier = modifier.size(size)) {
            when (filtro) {
                FiltroResultadoCierre.EXITO_CUADRADA -> dibujarCajaEstado(
                    estado = filtro,
                    flotar = flotar,
                    esOscuro = esOscuro
                )
                FiltroResultadoCierre.EXITO_FALTANTE -> dibujarCajaEstado(
                    estado = filtro,
                    flotar = flotar,
                    esOscuro = esOscuro
                )
                FiltroResultadoCierre.EXITO_SOBRANTE -> dibujarCajaEstado(
                    estado = filtro,
                    flotar = flotar,
                    esOscuro = esOscuro
                )
                FiltroResultadoCierre.ERROR_CONEXION -> dibujarReintentar(
                    flotar = flotar,
                    giro = giro,
                    esOscuro = esOscuro
                )
            }
        }
    }

    private fun DrawScope.dibujarMaquinaBilletes(progreso: Float, pulso: Float, esOscuro: Boolean) {
        val w = size.width
        val h = size.height
        val cuerpo = if (esOscuro) Color(0xFF2C2C2E) else Color(0xFFE5E7EB)
        val cuerpoBorde = if (esOscuro) Color(0xFF48484A) else Color(0xFFD1D5DB)
        val pantalla = Color(0xFF111827)
        val billete = Color(0xFF34C759)
        val billeteOscuro = Color(0xFF1F9D4C)

        // Fondo circular suave
        drawCircle(
            color = billete.copy(alpha = 0.10f + 0.04f * pulso),
            radius = w * 0.46f
        )

        // Billetes entrando por la tolva superior
        for (i in 0..2) {
            val fase = (progreso + i * 0.33f) % 1f
            val yBillete = h * (0.12f + fase * 0.24f)
            val alpha = if (fase < 0.8f) 1f else (1f - fase) * 5f
            rotate(degrees = -6f + i * 3f, pivot = Offset(w * 0.5f, yBillete)) {
                drawRoundRect(
                    color = billete.copy(alpha = alpha.coerceIn(0f, 1f)),
                    topLeft = Offset(w * 0.30f, yBillete),
                    size = Size(w * 0.40f, h * 0.14f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = billeteOscuro.copy(alpha = alpha.coerceIn(0f, 1f)),
                    topLeft = Offset(w * 0.34f, yBillete + h * 0.03f),
                    size = Size(w * 0.32f, h * 0.08f),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = Stroke(width = 2f)
                )
            }
        }

        // Cuerpo principal de la máquina contadora
        drawRoundRect(
            color = cuerpo,
            topLeft = Offset(w * 0.18f, h * 0.36f),
            size = Size(w * 0.64f, h * 0.46f),
            cornerRadius = CornerRadius(18f, 18f)
        )
        drawRoundRect(
            color = cuerpoBorde,
            topLeft = Offset(w * 0.18f, h * 0.36f),
            size = Size(w * 0.64f, h * 0.46f),
            cornerRadius = CornerRadius(18f, 18f),
            style = Stroke(width = 2.2f)
        )

        // Pantalla digital OLED con barras de conteo
        drawRoundRect(
            color = pantalla,
            topLeft = Offset(w * 0.26f, h * 0.43f),
            size = Size(w * 0.48f, h * 0.16f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        val barras = 4
        for (b in 0 until barras) {
            val activo = ((progreso * 8).toInt() % barras) == b
            drawRoundRect(
                color = if (activo) Color(0xFF30D158) else Color(0xFF30D158).copy(alpha = 0.35f),
                topLeft = Offset(w * (0.31f + b * 0.10f), h * 0.47f),
                size = Size(w * 0.06f, h * 0.08f),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }

        // Rodillo giratorio y bandeja inferior
        rotate(degrees = progreso * 360f, pivot = Offset(w * 0.50f, h * 0.68f)) {
            drawCircle(
                color = billeteOscuro,
                radius = w * 0.055f,
                center = Offset(w * 0.50f, h * 0.68f),
                style = Stroke(width = 3f)
            )
            drawLine(
                color = billete,
                start = Offset(w * 0.45f, h * 0.68f),
                end = Offset(w * 0.55f, h * 0.68f),
                strokeWidth = 2.5f,
                cap = StrokeCap.Round
            )
        }
        drawRoundRect(
            color = billete,
            topLeft = Offset(w * 0.28f, h * 0.77f),
            size = Size(w * 0.44f, h * 0.06f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }

    private fun DrawScope.dibujarManoMonedas(progreso: Float, pulso: Float, esOscuro: Boolean) {
        val w = size.width
        val h = size.height
        val oro = Color(0xFFF59E0B)
        val oroBrillo = Color(0xFFFCD34D)
        val manoColor = if (esOscuro) Color(0xFFE5C1A1) else Color(0xFFF2C9A5)
        val manoSombra = if (esOscuro) Color(0xFFC59B78) else Color(0xFFD9A982)

        drawCircle(
            color = oro.copy(alpha = 0.11f + 0.04f * pulso),
            radius = w * 0.46f
        )

        // Mano estilizada inclinando moneda desde arriba
        val tilt = sin(progreso * 2 * PI).toFloat() * 6f
        rotate(degrees = tilt, pivot = Offset(w * 0.42f, h * 0.28f)) {
            drawRoundRect(
                color = manoColor,
                topLeft = Offset(w * 0.18f, h * 0.22f),
                size = Size(w * 0.30f, h * 0.14f),
                cornerRadius = CornerRadius(14f, 14f)
            )
            // Dedo pulgar/índice sosteniendo
            drawRoundRect(
                color = manoSombra,
                topLeft = Offset(w * 0.42f, h * 0.25f),
                size = Size(w * 0.14f, h * 0.07f),
                cornerRadius = CornerRadius(8f, 8f)
            )
        }

        // Monedas cayendo al montoncito
        for (i in 0..1) {
            val fase = (progreso + i * 0.5f) % 1f
            val yMoneda = h * (0.28f + fase * 0.34f)
            val alpha = if (fase < 0.85f) 1f else (1f - fase) * 6f
            drawCircle(
                color = oro.copy(alpha = alpha.coerceIn(0f, 1f)),
                radius = w * 0.085f,
                center = Offset(w * 0.58f, yMoneda)
            )
            drawCircle(
                color = oroBrillo.copy(alpha = alpha.coerceIn(0f, 1f)),
                radius = w * 0.055f,
                center = Offset(w * 0.58f, yMoneda),
                style = Stroke(width = 2f)
            )
        }

        // Pila de monedas contadas abajo
        for (k in 0..3) {
            val yBase = h * (0.78f - k * 0.06f)
            drawRoundRect(
                color = if (k % 2 == 0) oro else oroBrillo,
                topLeft = Offset(w * 0.42f, yBase),
                size = Size(w * 0.32f, h * 0.05f),
                cornerRadius = CornerRadius(8f, 8f)
            )
        }
    }

    private fun DrawScope.dibujarFajoYMonedas(progreso: Float, pulso: Float, esOscuro: Boolean) {
        val w = size.width
        val h = size.height
        val billete = Color(0xFF34C759)
        val fajoFaja = Color(0xFF0071E3)
        val oro = Color(0xFFF59E0B)
        val oroBrillo = Color(0xFFFCD34D)
        val manoColor = if (esOscuro) Color(0xFFE5C1A1) else Color(0xFFF2C9A5)

        drawCircle(
            color = fajoFaja.copy(alpha = 0.09f + 0.04f * pulso),
            radius = w * 0.47f
        )

        // Izquierda: Fajo de billetes en una mano
        val abanico = sin(progreso * 2 * PI).toFloat() * 5f
        for (i in 0..2) {
            rotate(degrees = -12f + i * 8f + abanico * 0.4f, pivot = Offset(w * 0.30f, h * 0.58f)) {
                drawRoundRect(
                    color = billete.copy(alpha = 0.85f + i * 0.05f),
                    topLeft = Offset(w * 0.14f, h * (0.36f + i * 0.03f)),
                    size = Size(w * 0.34f, h * 0.22f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
            }
        }
        // Faja azul del fajo + manito sosteniendo
        drawRoundRect(
            color = fajoFaja,
            topLeft = Offset(w * 0.26f, h * 0.38f),
            size = Size(w * 0.09f, h * 0.24f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = manoColor,
            topLeft = Offset(w * 0.14f, h * 0.62f),
            size = Size(w * 0.26f, h * 0.11f),
            cornerRadius = CornerRadius(12f, 12f)
        )

        // Derecha: Otra mano contando monedas
        val fase = progreso % 1f
        val yMoneda = h * (0.28f + fase * 0.28f)
        drawRoundRect(
            color = manoColor,
            topLeft = Offset(w * 0.58f, h * 0.20f),
            size = Size(w * 0.24f, h * 0.11f),
            cornerRadius = CornerRadius(12f, 12f)
        )
        drawCircle(
            color = oro,
            radius = w * 0.075f,
            center = Offset(w * 0.68f, yMoneda)
        )
        for (k in 0..2) {
            drawRoundRect(
                color = if (k % 2 == 0) oro else oroBrillo,
                topLeft = Offset(w * 0.56f, h * (0.72f - k * 0.06f)),
                size = Size(w * 0.26f, h * 0.05f),
                cornerRadius = CornerRadius(7f, 7f)
            )
        }
    }

    private fun DrawScope.dibujarCajaEstado(
        estado: FiltroResultadoCierre,
        flotar: Float,
        esOscuro: Boolean
    ) {
        val w = size.width
        val h = size.height
        val (colorPrincipal, colorFondo) = when (estado) {
            FiltroResultadoCierre.EXITO_CUADRADA -> Color(0xFF34C759) to Color(0xFF34C759).copy(alpha = 0.14f)
            FiltroResultadoCierre.EXITO_FALTANTE -> Color(0xFFF59E0B) to Color(0xFFF59E0B).copy(alpha = 0.15f)
            FiltroResultadoCierre.EXITO_SOBRANTE -> Color(0xFF0071E3) to Color(0xFF0071E3).copy(alpha = 0.14f)
            FiltroResultadoCierre.ERROR_CONEXION -> Color(0xFFFF3B30) to Color(0xFFFF3B30).copy(alpha = 0.14f)
        }

        val yShift = flotar * (h * 0.025f)
        drawCircle(color = colorFondo, radius = w * 0.46f)

        // Cuerpo de la caja cerrada
        val boxColor = if (esOscuro) Color(0xFF2C2C2E) else Color.White
        drawRoundRect(
            color = boxColor,
            topLeft = Offset(w * 0.20f, h * 0.28f + yShift),
            size = Size(w * 0.60f, h * 0.50f),
            cornerRadius = CornerRadius(18f, 18f)
        )
        drawRoundRect(
            color = colorPrincipal,
            topLeft = Offset(w * 0.20f, h * 0.28f + yShift),
            size = Size(w * 0.60f, h * 0.50f),
            cornerRadius = CornerRadius(18f, 18f),
            style = Stroke(width = 3.2f)
        )
        // Tapa superior de caja cerrada
        drawRoundRect(
            color = colorPrincipal.copy(alpha = 0.18f),
            topLeft = Offset(w * 0.17f, h * 0.22f + yShift),
            size = Size(w * 0.66f, h * 0.12f),
            cornerRadius = CornerRadius(10f, 10f)
        )

        // Expresión según el filtro de resultado
        val ojoY = h * 0.48f + yShift
        val bocaY = h * 0.61f + yShift
        when (estado) {
            FiltroResultadoCierre.EXITO_CUADRADA -> {
                // Ojos felices arqueados + sonrisa alegre
                drawArc(
                    color = colorPrincipal,
                    startAngle = 190f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = Offset(w * 0.32f, ojoY - h * 0.03f),
                    size = Size(w * 0.10f, h * 0.07f),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = colorPrincipal,
                    startAngle = 190f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = Offset(w * 0.58f, ojoY - h * 0.03f),
                    size = Size(w * 0.10f, h * 0.07f),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = colorPrincipal,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(w * 0.37f, bocaY - h * 0.05f),
                    size = Size(w * 0.26f, h * 0.11f),
                    style = Stroke(width = 3.4f, cap = StrokeCap.Round)
                )
            }
            FiltroResultadoCierre.EXITO_FALTANTE -> {
                // Carita triste por el faltante, pero con sello de éxito arriba
                drawCircle(color = colorPrincipal, radius = 4.2f, center = Offset(w * 0.38f, ojoY))
                drawCircle(color = colorPrincipal, radius = 4.2f, center = Offset(w * 0.62f, ojoY))
                drawArc(
                    color = colorPrincipal,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(w * 0.38f, bocaY),
                    size = Size(w * 0.24f, h * 0.09f),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
            }
            FiltroResultadoCierre.EXITO_SOBRANTE -> {
                // Asombrado feliz + incógnito (un ojo grande, ceja levantada, sonrisa pícara)
                drawCircle(color = colorPrincipal, radius = 5.5f, center = Offset(w * 0.37f, ojoY))
                drawCircle(
                    color = colorPrincipal,
                    radius = 7.5f,
                    center = Offset(w * 0.62f, ojoY),
                    style = Stroke(width = 2.8f)
                )
                drawCircle(color = colorPrincipal, radius = 3.2f, center = Offset(w * 0.62f, ojoY))
                // Ceja incógnita levantada
                drawLine(
                    color = colorPrincipal,
                    start = Offset(w * 0.55f, ojoY - h * 0.09f),
                    end = Offset(w * 0.69f, ojoY - h * 0.11f),
                    strokeWidth = 2.8f,
                    cap = StrokeCap.Round
                )
                // Sonrisa asombrada / feliz
                drawArc(
                    color = colorPrincipal,
                    startAngle = 10f,
                    sweepAngle = 145f,
                    useCenter = false,
                    topLeft = Offset(w * 0.39f, bocaY - h * 0.04f),
                    size = Size(w * 0.22f, h * 0.09f),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
            }
            FiltroResultadoCierre.ERROR_CONEXION -> Unit
        }

        // Insignia de cierre exitoso en esquina inferior derecha
        drawCircle(
            color = colorPrincipal,
            radius = w * 0.11f,
            center = Offset(w * 0.77f, h * 0.74f + yShift)
        )
        val check = Path().apply {
            moveTo(w * 0.72f, h * 0.74f + yShift)
            lineTo(w * 0.76f, h * 0.78f + yShift)
            lineTo(w * 0.83f, h * 0.70f + yShift)
        }
        drawPath(
            path = check,
            color = Color.White,
            style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    private fun DrawScope.dibujarReintentar(flotar: Float, giro: Float, esOscuro: Boolean) {
        val w = size.width
        val h = size.height
        val coral = Color(0xFFFF3B30)

        drawCircle(
            color = coral.copy(alpha = 0.12f + 0.03f * flotar),
            radius = w * 0.45f
        )

        // Arco giratorio de reintento
        rotate(degrees = giro, pivot = Offset(w * 0.5f, h * 0.5f)) {
            drawArc(
                color = coral,
                startAngle = 25f,
                sweepAngle = 285f,
                useCenter = false,
                topLeft = Offset(w * 0.22f, h * 0.22f),
                size = Size(w * 0.56f, h * 0.56f),
                style = Stroke(width = 5.0f, cap = StrokeCap.Round)
            )
            // Punta de flecha
            val rad = (25.0 + 285.0) * PI / 180.0
            val px = (w * 0.5f + w * 0.28f * cos(rad)).toFloat()
            val py = (h * 0.5f + h * 0.28f * sin(rad)).toFloat()
            drawCircle(color = coral, radius = 5f, center = Offset(px, py))
        }

        // Símbolo central suave
        drawCircle(
            color = if (esOscuro) Color(0xFF2C2C2E) else Color.White,
            radius = w * 0.15f
        )
        drawLine(
            color = coral,
            start = Offset(w * 0.5f, h * 0.40f),
            end = Offset(w * 0.5f, h * 0.52f),
            strokeWidth = 4f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = coral,
            radius = 2.6f,
            center = Offset(w * 0.5f, h * 0.59f)
        )
    }
}
