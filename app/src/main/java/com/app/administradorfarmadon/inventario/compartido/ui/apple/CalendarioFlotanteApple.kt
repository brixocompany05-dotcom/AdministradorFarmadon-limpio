package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import java.util.Calendar

/**
 * Nombres de los meses en español para la cabecera del calendario.
 */
private val NOMBRES_MESES_APPLE = listOf(
    "Enero", "Febrero", "Marzo", "Abril",
    "Mayo", "Junio", "Julio", "Agosto",
    "Setiembre", "Octubre", "Noviembre", "Diciembre"
)

/**
 * Iniciales de los días de la semana empezando en domingo (índice Calendar 1..7).
 */
private val DIAS_SEMANA_APPLE = listOf("D", "L", "M", "M", "J", "V", "S")

/**
 * Calendario flotante de iPadOS: **el dueño único** de la selección de fecha
 * en toda la app (POS, compras, vencimientos y canjes).
 *
 * No es un diálogo de pantalla completa: es una tarjeta flotante que aparece
 * anclada al control que la abrió, como en iPadOS. El resto de la pantalla
 * sigue visible y el cierre se hace tocando fuera.
 *
 * Reglas de la casa:
 * - Un solo toque elige el día y cierra (nunca hay que confirmar aparte).
 * - Los días que no se pueden elegir quedan apagados, nunca escondidos.
 * - Atajo "Hoy" siempre visible.
 *
 * @param diaInicial Día marcado al abrir.
 * @param mesInicial Mes marcado al abrir (1..12).
 * @param anioInicial Año marcado al abrir.
 * @param onDiaSeleccionado Aviso con el día tocado (día, mes, año).
 * @param modifier Modificador de la tarjeta.
 * @param soloPasadasOHoy true si solo se permiten días hasta hoy.
 * @param soloFuturasOHoy true si solo se permiten días desde hoy.
 * @param fechaMinima Fecha mínima permitida (día, mes, año); null si no hay tope.
 * @param onIrAHoy Atajo para saltar a hoy (null si no aplica).
 * @param onLimpiar Acción para limpiar el filtro (null si no aplica).
 */
@Composable
fun CalendarioFlotanteApple(
    diaInicial: Int,
    mesInicial: Int,
    anioInicial: Int,
    onDiaSeleccionado: (dia: Int, mes: Int, anio: Int) -> Unit,
    modifier: Modifier = Modifier,
    soloPasadasOHoy: Boolean = false,
    soloFuturasOHoy: Boolean = false,
    fechaMinima: Triple<Int, Int, Int>? = null,
    onIrAHoy: (() -> Unit)? = null,
    onLimpiar: (() -> Unit)? = null
) {
    val hoy = remember { Triple(calendarioActual().get(Calendar.DAY_OF_MONTH), calendarioActual().get(Calendar.MONTH) + 1, calendarioActual().get(Calendar.YEAR)) }
    val (diaHoy, mesHoy, anioHoy) = hoy

    var mesVista by remember(mesInicial) { mutableIntStateOf(mesInicial) }
    var anioVista by remember(anioInicial) { mutableIntStateOf(anioInicial) }

    val calVista = remember(mesVista, anioVista) {
        Calendar.getInstance(ZonaComercial.horaria()).apply {
            set(Calendar.YEAR, anioVista)
            set(Calendar.MONTH, mesVista - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val primerDiaSemana = calVista.get(Calendar.DAY_OF_WEEK)
    val maxDiasEnMes = calVista.getActualMaximum(Calendar.DAY_OF_MONTH)
    val desfaseInicio = primerDiaSemana - 1

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        shadowElevation = 18.dp,
        modifier = modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ── NAVEGADOR DE MES: [ ‹ ]  Octubre 2026  [ › ] ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconoFlechaCalendario(
                    icono = Icons.Default.ChevronLeft,
                    descripcion = "Mes anterior",
                    habilitado = true
                ) {
                    if (mesVista > 1) mesVista-- else {
                        mesVista = 12
                        anioVista--
                    }
                }

                Text(
                    text = "${NOMBRES_MESES_APPLE.getOrElse(mesVista - 1) { "" }} $anioVista",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1
                )

                val puedeAvanzar = !soloPasadasOHoy || anioVista < anioHoy || (anioVista == anioHoy && mesVista < mesHoy)
                IconoFlechaCalendario(
                    icono = Icons.Default.ChevronRight,
                    descripcion = "Mes siguiente",
                    habilitado = puedeAvanzar
                ) {
                    if (puedeAvanzar) {
                        if (mesVista < 12) mesVista++ else {
                            mesVista = 1
                            anioVista++
                        }
                    }
                }
            }

            // ── CABECERA DE DÍAS ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DIAS_SEMANA_APPLE.forEach { letra ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = letra,
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextTertiary
                        )
                    }
                }
            }

            // ── CUADRÍCULA TÁCTIL ──
            val totalCeldas = desfaseInicio + maxDiasEnMes
            val totalFilas = (totalCeldas + 6) / 7

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (fila in 0 until totalFilas) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (col in 0 until 7) {
                            val indice = fila * 7 + col
                            val diaNum = indice - desfaseInicio + 1

                            if (diaNum in 1..maxDiasEnMes) {
                                val esSeleccionado = diaNum == diaInicial && mesVista == mesInicial && anioVista == anioInicial
                                val esHoy = diaNum == diaHoy && mesVista == mesHoy && anioVista == anioHoy

                                val esPasadaHoy = anioVista < anioHoy ||
                                    (anioVista == anioHoy && mesVista < mesHoy) ||
                                    (anioVista == anioHoy && mesVista == mesHoy && diaNum <= diaHoy)
                                val esFuturoHoy = anioVista > anioHoy ||
                                    (anioVista == anioHoy && mesVista > mesHoy) ||
                                    (anioVista == anioHoy && mesVista == mesHoy && diaNum >= diaHoy)

                                val cumpleMinimo = fechaMinima?.let { min ->
                                    val orden = anioVista * 10000 + mesVista * 100 + diaNum
                                    val minOrden = min.third * 10000 + min.second * 100 + min.first
                                    orden >= minOrden
                                } ?: true

                                val habilitado = (!soloPasadasOHoy || esPasadaHoy) &&
                                    (!soloFuturasOHoy || esFuturoHoy) &&
                                    cumpleMinimo

                                Surface(
                                    color = when {
                                        esSeleccionado -> EstiloApple.acento
                                        esHoy -> EstiloApple.acento.copy(alpha = 0.12f)
                                        else -> Color.Transparent
                                    },
                                    shape = CircleShape,
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            esSeleccionado -> EstiloApple.acento
                                            esHoy -> EstiloApple.acento.copy(alpha = 0.4f)
                                            else -> Color.Transparent
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                        .then(
                                            if (habilitado) {
                                                Modifier.clickable { onDiaSeleccionado(diaNum, mesVista, anioVista) }
                                            } else Modifier
                                        )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = diaNum.toString(),
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 13.sp,
                                                fontWeight = if (esSeleccionado || esHoy) FontWeight.SemiBold else FontWeight.Normal
                                            ),
                                            color = when {
                                                esSeleccionado -> Color.White
                                                !habilitado -> FDColors.TextTertiary.copy(alpha = 0.25f)
                                                esHoy -> EstiloApple.acento
                                                else -> FDColors.TextPrimary
                                            }
                                        )
                                    }
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            LineaFina()

            // ── PIE: HOY Y LIMPIAR ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (onLimpiar != null) {
                    Text(
                        text = "Limpiar",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        color = FDColors.TextTertiary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onLimpiar() }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (onIrAHoy != null) {
                    Text(
                        text = "Hoy",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        color = EstiloApple.acento,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onIrAHoy() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * Selector flotante de mes y año (iPadOS) para los filtros por periodo.
 *
 * @param anioInicial Año marcado al abrir.
 * @param mesInicial Mes marcado al abrir (1..12).
 * @param onMesSeleccionado Aviso con el mes tocado (año, mes).
 * @param modifier Modificador de la tarjeta.
 * @param permitirMesesPasados true si se puede elegir hacia atrás.
 * @param permitirMesesFuturos true si se puede elegir hacia adelante.
 * @param anioMinimo Año más antiguo permitido.
 * @param anioMaximo Año más nuevo permitido.
 * @param onIrAHoy Atajo para saltar al mes actual.
 * @param onLimpiar Acción para limpiar el filtro.
 */
@Composable
fun SelectorMesFlotanteApple(
    anioInicial: Int,
    mesInicial: Int,
    onMesSeleccionado: (anio: Int, mes: Int) -> Unit,
    modifier: Modifier = Modifier,
    permitirMesesPasados: Boolean = true,
    permitirMesesFuturos: Boolean = true,
    anioMinimo: Int? = null,
    anioMaximo: Int? = null,
    onIrAHoy: (() -> Unit)? = null,
    onLimpiar: (() -> Unit)? = null
) {
    val calHoy = remember { calendarioActual() }
    val anioHoy = calHoy.get(Calendar.YEAR)
    val mesHoy = calHoy.get(Calendar.MONTH) + 1

    val minAnio = anioMinimo ?: (if (!permitirMesesPasados) anioHoy else (anioHoy - 5).coerceAtLeast(anioHoy - 10))
    val maxAnio = anioMaximo ?: (if (!permitirMesesFuturos) anioHoy else anioHoy + 15)

    var anioSeleccionado by remember(anioInicial) { mutableIntStateOf(anioInicial.coerceIn(minAnio, maxAnio)) }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        shadowElevation = 18.dp,
        modifier = modifier.width(300.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Fila de navegación de año con flechas táctiles (restringidas al rango válido)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconoFlechaCalendario(
                    icono = Icons.Default.ChevronLeft,
                    descripcion = "Año anterior",
                    habilitado = anioSeleccionado > minAnio
                ) {
                    anioSeleccionado--
                }

                Text(
                    text = anioSeleccionado.toString(),
                    style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )

                IconoFlechaCalendario(
                    icono = Icons.Default.ChevronRight,
                    descripcion = "Año siguiente",
                    habilitado = anioSeleccionado < maxAnio
                ) {
                    anioSeleccionado++
                }
            }

            // Atajos rápidos de años (modo vencimiento: futuros; modo historial: pasados hasta hoy)
            val aniosSugeridos = remember(anioHoy, maxAnio, minAnio, permitirMesesFuturos, permitirMesesPasados) {
                when {
                    permitirMesesFuturos && !permitirMesesPasados -> {
                        (anioHoy..(anioHoy + 4).coerceAtMost(maxAnio)).toList()
                    }
                    !permitirMesesFuturos && permitirMesesPasados -> {
                        ((anioHoy - 4).coerceAtLeast(minAnio)..anioHoy).toList()
                    }
                    else -> {
                        val inicio = (anioHoy - 2).coerceAtLeast(minAnio)
                        val fin = (inicio + 4).coerceAtMost(maxAnio)
                        (inicio..fin).toList()
                    }
                }
            }
            if (aniosSugeridos.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    aniosSugeridos.forEach { anioChip ->
                        val esActivo = anioChip == anioSeleccionado
                        Surface(
                            color = if (esActivo) EstiloApple.acento else EstiloApple.fondoCampo,
                            shape = RoundedCornerShape(7.dp),
                            border = if (esActivo) null else BorderStroke(0.5.dp, EstiloApple.separador),
                            modifier = Modifier
                                .weight(1f)
                                .height(28.dp)
                                .clickable { anioSeleccionado = anioChip }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = anioChip.toString(),
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (esActivo) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (esActivo) Color.White else FDColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Cuadrícula 3x4 de meses (un toque elige y cierra)
            val filasMeses = remember { (1..12).chunked(3) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                filasMeses.forEach { fila ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        fila.forEach { mes ->
                            val esMesActual = mes == mesInicial && anioSeleccionado == anioInicial
                            val esHoyMes = mes == mesHoy && anioSeleccionado == anioHoy
                            val esPasado = anioSeleccionado < anioHoy || (anioSeleccionado == anioHoy && mes < mesHoy)
                            val esFuturo = anioSeleccionado > anioHoy || (anioSeleccionado == anioHoy && mes > mesHoy)
                            val habilitado = (permitirMesesPasados || !esPasado) && (permitirMesesFuturos || !esFuturo)

                            Surface(
                                color = when {
                                    esMesActual -> EstiloApple.acento
                                    esHoyMes -> EstiloApple.acento.copy(alpha = 0.12f)
                                    else -> Color.Transparent
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .then(
                                        if (habilitado) {
                                            Modifier.clickable { onMesSeleccionado(anioSeleccionado, mes) }
                                        } else Modifier
                                    ),
                                border = if (habilitado) {
                                    BorderStroke(
                                        1.dp,
                                        when {
                                            esMesActual -> EstiloApple.acento
                                            esHoyMes -> EstiloApple.acento.copy(alpha = 0.4f)
                                            else -> EstiloApple.separador.copy(alpha = 0.5f)
                                        }
                                    )
                                } else null
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = NOMBRES_MESES_APPLE.getOrElse(mes - 1) { "" },
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (esMesActual || esHoyMes) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = when {
                                            esMesActual -> Color.White
                                            !habilitado -> FDColors.TextTertiary.copy(alpha = 0.2f)
                                            esHoyMes -> EstiloApple.acento
                                            else -> FDColors.TextPrimary
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        repeat(3 - fila.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            if (onLimpiar != null || onIrAHoy != null) {
                LineaFina()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (onLimpiar != null) {
                        Text(
                            text = "Limpiar",
                            style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                            color = FDColors.TextTertiary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onLimpiar() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    if (onIrAHoy != null) {
                        Text(
                            text = "Este mes",
                            style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = EstiloApple.acento,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onIrAHoy() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Flecha de navegación del calendario (iPadOS): redonda, discreta y táctil.
 *
 * @param icono Icono de la flecha.
 * @param descripcion Descripción accesible.
 * @param habilitado false si no se puede avanzar en esa dirección.
 * @param onClick Aviso al tocarla.
 */
@Composable
private fun IconoFlechaCalendario(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    descripcion: String,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (habilitado) EstiloApple.fondoPista else Color.Transparent)
            .clickable(enabled = habilitado) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icono,
            contentDescription = descripcion,
            tint = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.25f),
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * Calendario de la zona comercial del negocio (la única verdad de "hoy").
 */
private fun calendarioActual(): Calendar = Calendar.getInstance(ZonaComercial.horaria()).apply {
    timeInMillis = HoraServidor.ahoraMs()
}
