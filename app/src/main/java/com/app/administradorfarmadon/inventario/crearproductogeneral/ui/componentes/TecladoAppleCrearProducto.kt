package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.view.HapticFeedbackConstants
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Altura de tecla del teclado en tablet. */
private val ALTO_TECLA_APPLE_GRANDE: Dp = 44.dp

/** Altura de tecla en la versión compacta. */
private val ALTO_TECLA_APPLE_COMPACTA: Dp = 36.dp

/** Ventana de tiempo para reconocer el doble toque de las mayúsculas. */
private const val DOBLE_TOQUE_MS = 400L

/** Fila de números del teclado. */
private val FILA_NUMEROS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

/** Primera fila de letras. */
private val FILA_LETRAS_1 = listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")

/** Segunda fila de letras. */
private val FILA_LETRAS_2 = listOf("A", "S", "D", "F", "G", "H", "J", "K", "L", "Ñ")

/** Tercera fila de letras. */
private val FILA_LETRAS_3 = listOf("Z", "X", "C", "V", "B", "N", "M")

/** Capa de tildes: las letras acentuadas que más se usan en una farmacia. */
private val FILA_TILDES_1 = listOf("á", "é", "í", "ó", "ú", "ü", "ñ")

/** Capa de tildes: signos que aparecen en nombres y presentaciones. */
private val FILA_TILDES_2 = listOf("°", "+", "-", "/", "(", ")")

/** Capa de tildes: signos de puntuación. */
private val FILA_TILDES_3 = listOf(",", ";", ":", "%", "¿", "¡")

/** Estado de las mayúsculas del teclado del panel. */
private enum class Mayusculas {
    NORMAL,
    UNA,
    FIJAS
}

/**
 * Estado del teclado del panel.
 */
private data class EstadoTeclado(
    val mayusculas: Mayusculas = Mayusculas.NORMAL,
    val capaTildes: Boolean = false
)

/**
 * Apariencia del teclado sólido profesional Apple iPad.
 */
private data class EstiloTecladoApple(
    val altoTecla: Dp,
    val cuerpoTecla: TextUnit,
    val espaciadoTeclas: Dp,
    val compacto: Boolean,
    val fondoDock: Color,
    val bordeDock: Color,
    val fondoTecla: Color,
    val bordeTecla: Color,
    val textoTecla: Color,
    val fondoTeclaEspecial: Color,
    val textoTeclaEspecial: Color,
    val fondoAccion: Color,
    val textoAccion: Color
)

/**
 * Acciones del teclado del panel.
 */
private data class AccionesTeclado(
    val onLetra: (String) -> Unit,
    val onTecla: (String) -> Unit,
    val onBorrar: () -> Unit,
    val onAccion: () -> Unit,
    val onMayusculas: () -> Unit,
    val onCapa: () -> Unit
)

/**
 * 🍏 TECLADO PROFESIONAL ESTILO APPLE IPAD (SÓLIDO, LIMPIO, CERO DISTRACTORES).
 *
 * Características:
 * - Diseño sólido y limpio: Cero fondos transparentes o borrosos que distraigan.
 * - Teclas físicas táctiles con alto contraste en tema Claro y Oscuro.
 * - Cabecera mínima: Solo indica el campo activo y la opción de borrar todo.
 * - Sin botones raros ni adornos innecesarios.
 */
@Composable
fun TecladoAppleCrearProducto(
    campoActivo: CampoActivoCrearProducto,
    onTecla: (String) -> Unit,
    onBorrar: () -> Unit,
    onBorrarTodo: () -> Unit,
    onChipSugerido: (String) -> Unit = {},
    onSiguienteCampo: () -> Unit,
    compacto: Boolean = false,
    enContenedorPropio: Boolean = true,
    mostrarCabeceraInterna: Boolean = true,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    fun vibrarSuave() {
        try {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        } catch (_: Exception) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val altoTecla = if (compacto) ALTO_TECLA_APPLE_COMPACTA else ALTO_TECLA_APPLE_GRANDE
    val cuerpoTecla = if (compacto) 14.5.sp else 18.5.sp
    val espaciadoTeclas = 3.5.dp

    var mayusculas by remember(campoActivo) { mutableStateOf(Mayusculas.NORMAL) }
    var capaTildes by remember(campoActivo) { mutableStateOf(false) }
    var ultimaPulsacionMayusculas by remember(campoActivo) { mutableStateOf(0L) }

    fun escribirLetra(letra: String) {
        val salida = if (mayusculas == Mayusculas.NORMAL) letra else letra.uppercase()
        if (mayusculas == Mayusculas.UNA) mayusculas = Mayusculas.NORMAL
        onTecla(salida)
    }

    fun alternarMayusculas() {
        val ahora = System.currentTimeMillis()
        val esDobleToque = ahora - ultimaPulsacionMayusculas < DOBLE_TOQUE_MS
        mayusculas = if (esDobleToque) {
            if (mayusculas == Mayusculas.FIJAS) Mayusculas.NORMAL else Mayusculas.FIJAS
        } else {
            when (mayusculas) {
                Mayusculas.NORMAL -> Mayusculas.UNA
                Mayusculas.UNA -> Mayusculas.FIJAS
                Mayusculas.FIJAS -> Mayusculas.NORMAL
            }
        }
        ultimaPulsacionMayusculas = ahora
    }

    val esOscuro = FDColors.isDark
    val estilo = EstiloTecladoApple(
        altoTecla = altoTecla,
        cuerpoTecla = cuerpoTecla,
        espaciadoTeclas = espaciadoTeclas,
        compacto = compacto,
        fondoDock = if (esOscuro) Color(0xFF1C1C1E) else Color.White,
        bordeDock = if (esOscuro) Color(0x2EFFFFFF) else Color(0x18000000),
        fondoTecla = if (esOscuro) Color(0xFF2C2C2E) else Color.White,
        bordeTecla = if (esOscuro) Color(0x1FFFFFFF) else Color(0x14000000),
        textoTecla = if (esOscuro) Color(0xFFF5F5F7) else Color(0xFF111827),
        fondoTeclaEspecial = if (esOscuro) Color(0xFF222224) else Color(0xFFF4F4F6),
        textoTeclaEspecial = if (esOscuro) Color(0xFFE5E5EA) else Color(0xFF111827),
        fondoAccion = if (esOscuro) Color.White else Color(0xFF111827),
        textoAccion = if (esOscuro) Color(0xFF111827) else Color.White
    )

    val acciones = AccionesTeclado(
        onLetra = {
            vibrarSuave()
            escribirLetra(it)
        },
        onTecla = {
            vibrarSuave()
            onTecla(it)
        },
        onBorrar = {
            vibrarSuave()
            onBorrar()
        },
        onAccion = {
            vibrarSuave()
            onSiguienteCampo()
        },
        onMayusculas = {
            vibrarSuave()
            alternarMayusculas()
        },
        onCapa = {
            vibrarSuave()
            capaTildes = !capaTildes
        }
    )
    val estadoTeclado = EstadoTeclado(mayusculas, capaTildes)

    val contenidoTeclado: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (enContenedorPropio) (if (compacto) 8.dp else 12.dp) else 0.dp,
                    vertical = if (enContenedorPropio) (if (compacto) 6.dp else 8.dp) else 0.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (compacto) 4.dp else 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ── CUADRÍCULA DE TECLAS SÓLIDAS APPLE ──
            if (campoActivo.esNumerico) {
                TecladoNumericoAppleStudio(
                    estilo = estilo,
                    acciones = acciones
                )
            } else {
                TecladoLetrasApple(
                    estado = estadoTeclado,
                    estilo = estilo,
                    textoAccion = "Siguiente ➔",
                    acciones = acciones
                )
            }
        }
    }

    if (enContenedorPropio) {
        Surface(
            modifier = modifier
                .widthIn(max = if (campoActivo.esNumerico) 310.dp else 640.dp)
                .clip(RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            color = estilo.fondoDock,
            border = BorderStroke(0.5.dp, estilo.bordeDock),
            shadowElevation = 4.dp
        ) {
            contenidoTeclado()
        }
    } else {
        Box(modifier = modifier) {
            contenidoTeclado()
        }
    }
}

/**
 * Teclado Numérico profesional compacto estilo Apple iPadOS.
 *
 * Diseñado específicamente para evitar colisiones con el formulario:
 * - 4 filas compactas (1-2-3, 4-5-6, 7-8-9, .-0-⌫) con altura ergonómica de 38dp.
 * - Ancho ergonómico contenido (max 310dp), centrado y cómodo para los dedos.
 * - Cero colores grisáceos: teclas blancas limpias y tecla especial en acabado Apple suave.
 * - Sin botones innecesarios: la fila de "Siguiente" fue eliminada para ganar espacio visual.
 */
@Composable
private fun TecladoNumericoAppleStudio(
    estilo: EstiloTecladoApple,
    acciones: AccionesTeclado
) {
    val altoTeclaNum = if (estilo.compacto) 34.dp else 38.dp
    val cuerpoNum = 19.sp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 310.dp),
        verticalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
        ) {
            listOf("1", "2", "3").forEach { num ->
                TeclaAppleBoton(
                    texto = num,
                    onClick = { acciones.onTecla(num) },
                    alto = altoTeclaNum,
                    cuerpo = cuerpoNum,
                    colorFondo = estilo.fondoTecla,
                    colorTexto = estilo.textoTecla,
                    estilo = estilo,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
        ) {
            listOf("4", "5", "6").forEach { num ->
                TeclaAppleBoton(
                    texto = num,
                    onClick = { acciones.onTecla(num) },
                    alto = altoTeclaNum,
                    cuerpo = cuerpoNum,
                    colorFondo = estilo.fondoTecla,
                    colorTexto = estilo.textoTecla,
                    estilo = estilo,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
        ) {
            listOf("7", "8", "9").forEach { num ->
                TeclaAppleBoton(
                    texto = num,
                    onClick = { acciones.onTecla(num) },
                    alto = altoTeclaNum,
                    cuerpo = cuerpoNum,
                    colorFondo = estilo.fondoTecla,
                    colorTexto = estilo.textoTecla,
                    estilo = estilo,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
        ) {
            TeclaAppleBoton(
                texto = ".",
                onClick = { acciones.onTecla(".") },
                alto = altoTeclaNum,
                cuerpo = 21.sp,
                colorFondo = estilo.fondoTeclaEspecial,
                colorTexto = estilo.textoTeclaEspecial,
                estilo = estilo,
                modifier = Modifier.weight(1f)
            )
            TeclaAppleBoton(
                texto = "0",
                onClick = { acciones.onTecla("0") },
                alto = altoTeclaNum,
                cuerpo = cuerpoNum,
                colorFondo = estilo.fondoTecla,
                colorTexto = estilo.textoTecla,
                estilo = estilo,
                modifier = Modifier.weight(1f)
            )
            TeclaBorrarApple(
                onBorrar = acciones.onBorrar,
                alto = altoTeclaNum,
                colorFondo = estilo.fondoTeclaEspecial,
                tinte = estilo.textoTeclaEspecial,
                estilo = estilo,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Cuadrícula de teclas sólidas Apple iPad.
 */
@Composable
private fun TecladoLetrasApple(
    estado: EstadoTeclado,
    estilo: EstiloTecladoApple,
    textoAccion: String,
    acciones: AccionesTeclado
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
    ) {
        // Fila 0: números
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
        ) {
            FILA_NUMEROS.forEach { num ->
                TeclaAppleBoton(
                    texto = num,
                    onClick = { acciones.onTecla(num) },
                    alto = estilo.altoTecla,
                    cuerpo = estilo.cuerpoTecla,
                    colorFondo = estilo.fondoTecla,
                    colorTexto = estilo.textoTecla,
                    estilo = estilo,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (estado.capaTildes) {
            // Capa de tildes y signos comunes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
            ) {
                FILA_TILDES_1.forEach { letra ->
                    TeclaAppleBoton(
                        texto = letra,
                        onClick = { acciones.onLetra(letra) },
                        alto = estilo.altoTecla,
                        cuerpo = estilo.cuerpoTecla,
                        colorFondo = estilo.fondoTecla,
                        colorTexto = estilo.textoTecla,
                        estilo = estilo,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
            ) {
                FILA_TILDES_2.forEach { signo ->
                    TeclaAppleBoton(
                        texto = signo,
                        onClick = { acciones.onTecla(signo) },
                        alto = estilo.altoTecla,
                        cuerpo = estilo.cuerpoTecla,
                        colorFondo = estilo.fondoTecla,
                        colorTexto = estilo.textoTecla,
                        estilo = estilo,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
            ) {
                FILA_TILDES_3.forEach { signo ->
                    TeclaAppleBoton(
                        texto = signo,
                        onClick = { acciones.onTecla(signo) },
                        alto = estilo.altoTecla,
                        cuerpo = estilo.cuerpoTecla,
                        colorFondo = estilo.fondoTecla,
                        colorTexto = estilo.textoTecla,
                        estilo = estilo,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            // Capa normal: letras QWERTY
            FilaLetrasApple(
                letras = FILA_LETRAS_1,
                mayusculas = estado.mayusculas,
                estilo = estilo,
                onLetra = acciones.onLetra
            )
            FilaLetrasApple(
                letras = FILA_LETRAS_2,
                mayusculas = estado.mayusculas,
                estilo = estilo,
                onLetra = acciones.onLetra
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
            ) {
                // Shift / Mayúsculas
                TeclaIconoApple(
                    icono = Icons.Default.ArrowUpward,
                    descripcion = "Mayúsculas",
                    onClick = acciones.onMayusculas,
                    alto = estilo.altoTecla,
                    colorFondo = if (estado.mayusculas != Mayusculas.NORMAL) estilo.textoTecla else estilo.fondoTeclaEspecial,
                    tinte = if (estado.mayusculas != Mayusculas.NORMAL) estilo.fondoDock else estilo.textoTeclaEspecial,
                    estilo = estilo,
                    modifier = Modifier.weight(1.3f)
                )
                FILA_LETRAS_3.forEach { letra ->
                    val salida = if (estado.mayusculas == Mayusculas.NORMAL) letra.lowercase() else letra
                    TeclaAppleBoton(
                        texto = salida,
                        onClick = { acciones.onLetra(salida) },
                        alto = estilo.altoTecla,
                        cuerpo = estilo.cuerpoTecla,
                        colorFondo = estilo.fondoTecla,
                        colorTexto = estilo.textoTecla,
                        estilo = estilo,
                        modifier = Modifier.weight(1f)
                    )
                }
                // Borrar carácter con repetición continua al mantener presionado
                TeclaBorrarApple(
                    onBorrar = acciones.onBorrar,
                    alto = estilo.altoTecla,
                    colorFondo = estilo.fondoTeclaEspecial,
                    tinte = estilo.textoTeclaEspecial,
                    estilo = estilo,
                    modifier = Modifier.weight(1.3f)
                )
            }
        }

        // Fila 4: Barra espaciadora y acciones
        BarraEspaciadoraApple(
            estilo = estilo,
            acciones = acciones,
            textoAccion = textoAccion
        )
    }
}

/**
 * Fila de letras centradas.
 */
@Composable
private fun FilaLetrasApple(
    letras: List<String>,
    mayusculas: Mayusculas,
    estilo: EstiloTecladoApple,
    onLetra: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas)
    ) {
        letras.forEach { letra ->
            val salida = if (mayusculas == Mayusculas.NORMAL) letra.lowercase() else letra
            TeclaAppleBoton(
                texto = salida,
                onClick = { onLetra(salida) },
                alto = estilo.altoTecla,
                cuerpo = estilo.cuerpoTecla,
                colorFondo = estilo.fondoTecla,
                colorTexto = estilo.textoTecla,
                estilo = estilo,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Fila inferior con barra de espacio y botón de acción.
 */
@Composable
private fun BarraEspaciadoraApple(
    estilo: EstiloTecladoApple,
    acciones: AccionesTeclado,
    textoAccion: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(estilo.espaciadoTeclas),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Alternar tildes / signos
        TeclaAppleBoton(
            texto = "á..",
            onClick = acciones.onCapa,
            alto = estilo.altoTecla,
            cuerpo = (estilo.cuerpoTecla.value - 2).sp,
            colorFondo = estilo.fondoTeclaEspecial,
            colorTexto = estilo.textoTeclaEspecial,
            estilo = estilo,
            modifier = Modifier.weight(1.1f)
        )

        // Punto
        TeclaAppleBoton(
            texto = ".",
            onClick = { acciones.onTecla(".") },
            alto = estilo.altoTecla,
            cuerpo = estilo.cuerpoTecla,
            colorFondo = estilo.fondoTecla,
            colorTexto = estilo.textoTecla,
            estilo = estilo,
            modifier = Modifier.weight(0.9f)
        )

        // Barra de espacio
        Surface(
            modifier = Modifier
                .weight(3.6f)
                .height(estilo.altoTecla)
                .clip(RoundedCornerShape(8.dp))
                .clickable { acciones.onTecla(" ") },
            shape = RoundedCornerShape(8.dp),
            color = estilo.fondoTecla,
            border = BorderStroke(0.5.dp, estilo.bordeTecla),
            shadowElevation = 1.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "espacio",
                    style = FDType.BodySmall.copy(
                        fontSize = if (estilo.compacto) 11.5.sp else 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = estilo.textoTecla.copy(alpha = 0.5f)
                    )
                )
            }
        }

        // Botón de acción principal ("Siguiente ➔")
        Surface(
            modifier = Modifier
                .weight(2.4f)
                .height(estilo.altoTecla)
                .clip(RoundedCornerShape(8.dp))
                .clickable { acciones.onAccion() }
                .bounceClick(),
            shape = RoundedCornerShape(8.dp),
            color = estilo.fondoAccion,
            border = BorderStroke(0.5.dp, estilo.bordeTecla),
            shadowElevation = 1.5.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = textoAccion,
                    style = FDType.Body.copy(
                        fontSize = if (estilo.compacto) 11.5.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = estilo.textoAccion
                    )
                )
            }
        }
    }
}

/**
 * Tecla individual sólida.
 */
@Composable
private fun TeclaAppleBoton(
    texto: String,
    onClick: () -> Unit,
    alto: Dp,
    cuerpo: TextUnit,
    colorFondo: Color,
    colorTexto: Color,
    estilo: EstiloTecladoApple,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(alto)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .bounceClick(),
        shape = RoundedCornerShape(8.dp),
        color = colorFondo,
        border = BorderStroke(0.5.dp, estilo.bordeTecla),
        shadowElevation = 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = texto,
                style = FDType.Body.copy(
                    fontSize = cuerpo,
                    fontWeight = FontWeight.SemiBold,
                    color = colorTexto
                )
            )
        }
    }
}

/**
 * Tecla con icono sólida.
 */
@Composable
private fun TeclaIconoApple(
    icono: ImageVector,
    descripcion: String,
    onClick: () -> Unit,
    alto: Dp,
    colorFondo: Color,
    tinte: Color,
    estilo: EstiloTecladoApple,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(alto)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .bounceClick(),
        shape = RoundedCornerShape(8.dp),
        color = colorFondo,
        border = BorderStroke(0.5.dp, estilo.bordeTecla),
        shadowElevation = 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icono,
                contentDescription = descripcion,
                tint = tinte,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * Tecla de borrado táctil Apple con auto-repetición continua al mantener presionada.
 *
 * Al tocar una sola vez, borra un carácter y emite vibración háptica suave.
 * Si la persona mantiene el dedo apoyado, tras 400ms comienza a borrar continuamente
 * cada 55ms hasta que suelta el dedo, replicando la experiencia nativa de iOS y teclados táctiles.
 */
@Composable
private fun TeclaBorrarApple(
    onBorrar: () -> Unit,
    alto: Dp,
    colorFondo: Color,
    tinte: Color,
    estilo: EstiloTecladoApple,
    modifier: Modifier = Modifier
) {
    val currentOnBorrar by rememberUpdatedState(onBorrar)
    var presionado by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .height(alto)
            .clip(RoundedCornerShape(8.dp))
            .graphicsLayer {
                val scale = if (presionado) 0.95f else 1f
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        presionado = true
                        currentOnBorrar()

                        val repeatJob = launch {
                            delay(400L) // Pausa inicial antes de activar repetición continua
                            while (isActive) {
                                currentOnBorrar()
                                delay(55L) // Cadencia suave de borrado (~18 caracteres/segundo)
                            }
                        }

                        waitForUpOrCancellation()
                        repeatJob.cancel()
                        presionado = false
                    }
                }
            },
        shape = RoundedCornerShape(8.dp),
        color = if (presionado) colorFondo.copy(alpha = 0.85f) else colorFondo,
        border = BorderStroke(0.5.dp, estilo.bordeTecla),
        shadowElevation = if (presionado) 0.dp else 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = "Borrar",
                tint = tinte,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * 🍏 LENGÜETA / PESTAÑA FLOTANTE DEL TECLADO APPLE (MINIMIZADO).
 *
 * Permite reabrir el teclado con un toque ergonómico o levantarlo arrastrando hacia arriba.
 */
@Composable
fun BurbujaTecladoApple(
    campoActivo: CampoActivoCrearProducto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val esOscuro = FDColors.isDark
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (esOscuro) Color(0xFF2C2C2E) else Color.White,
        border = BorderStroke(0.6.dp, if (esOscuro) Color(0x33FFFFFF) else Color(0x1F000000)),
        shadowElevation = 5.dp,
        modifier = modifier
            .bounceClick()
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -8f) {
                        onClick()
                    }
                }
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ArrowUpward,
                contentDescription = "Levantar teclado",
                tint = if (esOscuro) Color(0xFF93C5FD) else Color(0xFF007AFF),
                modifier = Modifier.size(13.dp)
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (esOscuro) Color(0xFF30D158) else Color(0xFF34C759))
            )
            Text(
                text = "Teclado • ${campoActivo.titulo}",
                style = FDType.Label.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FDColors.TextPrimary,
                    letterSpacing = 0.sp
                )
            )
        }
    }
}
