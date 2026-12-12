package com.app.administradorfarmadon.ventas.cierrecaja.historial.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui.AnimacionCierreCaja
import com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui.FiltrosAnimacionCierre
import com.app.administradorfarmadon.ventas.cierrecaja.logica.DetalleTurnoCerrado
import com.app.administradorfarmadon.ventas.cierrecaja.logica.ResumenVentaTurno
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Historial de Cierres con diseño Apple + Material 3 Expressive en Master-Detail (36% / 64%):
 * - Izquierda: filtros serenos (Cajera si es Encargado + Días) y lista limpia de turnos.
 * - Derecha: detalle completo e inmediato del turno seleccionado con su animación de estado,
 *   comparativa Esperado / Contado / Diferencia, resumen del turno y botón de impresión.
 */
@Composable
fun PanelHistorialSesiones(
    historial: List<CajaSesion>,
    simboloMoneda: String,
    esEncargado: Boolean = false,
    detalleTurno: DetalleTurnoCerrado = DetalleTurnoCerrado(),
    onSeleccionarSesion: ((CajaSesion) -> Unit)? = null,
    onImprimir: ((CajaSesion) -> Unit)? = null,
    imprimiendoReporte: Boolean = false
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    val zona = remember { ZonaComercial.horaria() }
    val fmtClaveDia = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = zona } }
    val fmtCortoDia = remember { SimpleDateFormat("dd MMM", Locale.forLanguageTag("es-PE")).apply { timeZone = zona } }
    val fmtHora = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()).apply { timeZone = zona } }

    val hoyClave = remember { fmtClaveDia.format(Date()) }
    val ayerClave = remember {
        Calendar.getInstance(zona).apply { add(Calendar.DAY_OF_YEAR, -1) }.time.let { fmtClaveDia.format(it) }
    }

    fun claveDiaDe(sesion: CajaSesion): String {
        val ms = if (sesion.cierreMs > 0L) sesion.cierreMs else sesion.aperturaMs
        return if (ms > 0L) fmtClaveDia.format(Date(ms)) else "sin-fecha"
    }

    fun epochDayDe(clave: String): Long? {
        if (clave == "sin-fecha") return null
        return try {
            val d = fmtClaveDia.parse(clave) ?: return null
            (d.time + 43_200_000L) / 86_400_000L
        } catch (_: Exception) {
            null
        }
    }

    val hoyEpoch = remember(hoyClave) { epochDayDe(hoyClave) }

    fun mensajeDiasSinTurnos(epochReciente: Long?, epochAntiguo: Long?): String? {
        if (epochReciente == null || epochAntiguo == null) return null
        val saltados = (epochReciente - epochAntiguo).toInt() - 1
        if (saltados <= 0) return null
        val desdeMs = (epochAntiguo + 1L) * 86_400_000L
        val hastaMs = (epochReciente - 1L) * 86_400_000L
        return if (saltados == 1) {
            "El ${fmtCortoDia.format(Date(desdeMs))} no hubo turnos"
        } else {
            "Del ${fmtCortoDia.format(Date(desdeMs))} al ${fmtCortoDia.format(Date(hastaMs))} no hubo turnos"
        }
    }

    fun etiquetaDia(clave: String, ms: Long): String = when (clave) {
        hoyClave -> "Hoy · ${fmtCortoDia.format(Date(ms))}"
        ayerClave -> "Ayer · ${fmtCortoDia.format(Date(ms))}"
        "sin-fecha" -> "Otros"
        else -> if (ms > 0L) fmtCortoDia.format(Date(ms)) else clave
    }

    fun cajeroNombreDe(sesion: CajaSesion): String =
        sesion.cerradoPorNombre.ifBlank { sesion.abiertoPorNombre }.ifBlank { "Cajero" }

    val cajerasDisponibles = remember(historial, esEncargado) {
        if (!esEncargado) emptyList()
        else historial.map { it.abiertoPorId to cajeroNombreDe(it) }
            .filter { it.first.isNotBlank() || it.second.isNotBlank() }
            .distinctBy { it.first.ifBlank { it.second } }
    }

    var cajeraSeleccionada by remember(esEncargado) { mutableStateOf<String?>(null) }
    var verTodosLosDias by remember { mutableStateOf(false) }
    var diaSeleccionado by remember { mutableStateOf<String?>(null) }
    var avisoSaltoDias by remember { mutableStateOf<String?>(null) }

    val sesionesPorCajera = remember(historial, esEncargado, cajeraSeleccionada) {
        if (!esEncargado || cajeraSeleccionada == null) historial
        else historial.filter {
            val id = it.abiertoPorId.ifBlank { cajeroNombreDe(it) }
            id == cajeraSeleccionada
        }
    }

    val diasDisponibles = remember(sesionesPorCajera) {
        sesionesPorCajera.map { ses ->
            val clave = claveDiaDe(ses)
            val ms = if (ses.cierreMs > 0L) ses.cierreMs else ses.aperturaMs
            Triple(clave, etiquetaDia(clave, ms), epochDayDe(clave))
        }.distinctBy { it.first }
    }

    // Respeta el día elegido al cambiar de cajero; si ese cajero no tuvo turnos ese día, cae a su último día con actividad
    val diaEfectivo = remember(diasDisponibles, diaSeleccionado, verTodosLosDias) {
        when {
            verTodosLosDias -> null
            diaSeleccionado != null && diasDisponibles.any { it.first == diaSeleccionado } -> diaSeleccionado
            else -> diasDisponibles.firstOrNull()?.first
        }
    }

    LaunchedEffect(diasDisponibles, diaEfectivo, verTodosLosDias) {
        if (!verTodosLosDias && diasDisponibles.isNotEmpty()) {
            if (diaSeleccionado != diaEfectivo) {
                diaSeleccionado = diaEfectivo
                val actual = diasDisponibles.firstOrNull { it.first == diaEfectivo }
                if (actual != null && actual.first != hoyClave) {
                    val sinTurnos = mensajeDiasSinTurnos(hoyEpoch, actual.third)
                    avisoSaltoDias = if (sinTurnos != null) {
                        "Hoy aún no hay turnos · $sinTurnos"
                    } else {
                        "Hoy aún no hay turnos cerrados"
                    }
                } else {
                    avisoSaltoDias = null
                }
            }
        } else if (verTodosLosDias) {
            avisoSaltoDias = null
        }
    }

    val sesionesFiltradas = remember(sesionesPorCajera, diaEfectivo, verTodosLosDias) {
        if (verTodosLosDias || diaEfectivo == null) sesionesPorCajera
        else sesionesPorCajera.filter { claveDiaDe(it) == diaEfectivo }
    }

    var sesionSeleccionadaId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sesionesFiltradas) {
        if (sesionesFiltradas.isNotEmpty() && sesionesFiltradas.none { it.id == sesionSeleccionadaId }) {
            sesionSeleccionadaId = sesionesFiltradas.first().id
        } else if (sesionesFiltradas.isEmpty()) {
            sesionSeleccionadaId = null
        }
    }
    val sesionActiva = remember(sesionesFiltradas, sesionSeleccionadaId) {
        sesionesFiltradas.firstOrNull { it.id == sesionSeleccionadaId } ?: sesionesFiltradas.firstOrNull()
    }

    LaunchedEffect(sesionActiva?.id) {
        sesionActiva?.let { onSeleccionarSesion?.invoke(it) }
    }

    val textoPrincipal = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
    val textoSecundario = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
    val fondoSuave = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7)
    val divisorColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // ───────────── PANEL IZQUIERDO (36%): FILTROS + LISTA LIMPIA ─────────────
        Column(
            modifier = Modifier
                .weight(0.37f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (esEncargado) "Cierres por cajera" else "Mis turnos cerrados",
                        fontFamily = InterPremium,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textoPrincipal
                    )
                    Text(
                        text = "${sesionesFiltradas.size} ${if (sesionesFiltradas.size == 1) "turno" else "turnos"}",
                        fontFamily = InterPremium,
                        fontSize = 12.sp,
                        color = textoSecundario
                    )
                }
                if (diasDisponibles.size > 1) {
                    Surface(
                        onClick = { verTodosLosDias = !verTodosLosDias },
                        shape = CircleShape,
                        color = if (verTodosLosDias) Color(0xFF0071E3).copy(alpha = 0.12f) else fondoSuave
                    ) {
                        Text(
                            text = if (verTodosLosDias) "Por día" else "Ver todos",
                            fontFamily = InterPremium,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (verTodosLosDias) Color(0xFF0071E3) else textoSecundario,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Selector claro de Cajero (solo para Encargado / Dueño)
            if (esEncargado && cajerasDisponibles.isNotEmpty()) {
                var menuCajeroAbierto by remember { mutableStateOf(false) }
                val nombreCajeraActual = cajerasDisponibles
                    .firstOrNull { (id, nombre) -> id.ifBlank { nombre } == cajeraSeleccionada }
                    ?.second ?: "Todos los cajeros"

                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { menuCajeroAbierto = true },
                        shape = RoundedCornerShape(12.dp),
                        color = fondoSuave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = Color(0xFF0071E3),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = nombreCajeraActual,
                                    fontFamily = InterPremium,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textoPrincipal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Elegir cajero",
                                tint = textoSecundario,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (menuCajeroAbierto) {
                        Dialog(
                            onDismissRequest = { menuCajeroAbierto = false },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                                shadowElevation = 18.dp,
                                modifier = Modifier
                                    .widthIn(max = 360.dp)
                                    .fillMaxWidth(0.9f)
                                    .padding(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Elegir cajero",
                                            fontFamily = InterPremium,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textoPrincipal
                                        )
                                        Surface(
                                            onClick = { menuCajeroAbierto = false },
                                            shape = CircleShape,
                                            color = fondoSuave,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = textoPrincipal, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }

                                    SelectorCajeroFilaApple(
                                        nombre = "Todos los cajeros",
                                        iniciales = "∞",
                                        seleccionado = cajeraSeleccionada == null,
                                        fondoSuave = fondoSuave,
                                        textoPrincipal = textoPrincipal,
                                        onClick = {
                                            cajeraSeleccionada = null
                                            menuCajeroAbierto = false
                                        }
                                    )

                                    cajerasDisponibles.forEach { (id, nombre) ->
                                        val clave = id.ifBlank { nombre }
                                        val iniciales = nombre.trim().split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "C" }
                                        SelectorCajeroFilaApple(
                                            nombre = nombre,
                                            iniciales = iniciales,
                                            seleccionado = cajeraSeleccionada == clave,
                                            fondoSuave = fondoSuave,
                                            textoPrincipal = textoPrincipal,
                                            onClick = {
                                                cajeraSeleccionada = clave
                                                menuCajeroAbierto = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Selector de Día con flechas laterales (< Día >) empezando en Hoy / último día con cierres
            if (!verTodosLosDias && diasDisponibles.isNotEmpty()) {
                val indiceActual = diasDisponibles.indexOfFirst { it.first == diaEfectivo }.let { if (it >= 0) it else 0 }
                val puedeIrMasAntiguo = indiceActual < diasDisponibles.lastIndex
                val puedeIrMasReciente = indiceActual > 0
                val diaActual = diasDisponibles[indiceActual]

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = fondoSuave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                onClick = {
                                    if (puedeIrMasAntiguo) {
                                        val destino = diasDisponibles[indiceActual + 1]
                                        diaSeleccionado = destino.first
                                        avisoSaltoDias = mensajeDiasSinTurnos(diaActual.third, destino.third)
                                    }
                                },
                                enabled = puedeIrMasAntiguo,
                                shape = CircleShape,
                                color = if (puedeIrMasAntiguo) (if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White) else Color.Transparent,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronLeft,
                                        contentDescription = "Día anterior",
                                        tint = if (puedeIrMasAntiguo) textoPrincipal else textoSecundario.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = Color(0xFF0071E3),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = diaActual.second,
                                    fontFamily = InterPremium,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textoPrincipal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = {
                                    if (puedeIrMasReciente) {
                                        val destino = diasDisponibles[indiceActual - 1]
                                        diaSeleccionado = destino.first
                                        avisoSaltoDias = mensajeDiasSinTurnos(destino.third, diaActual.third)
                                    }
                                },
                                enabled = puedeIrMasReciente,
                                shape = CircleShape,
                                color = if (puedeIrMasReciente) (if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White) else Color.Transparent,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Día siguiente",
                                        tint = if (puedeIrMasReciente) textoPrincipal else textoSecundario.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (!avisoSaltoDias.isNullOrBlank()) {
                        Text(
                            text = avisoSaltoDias!!,
                            fontFamily = InterPremium,
                            fontSize = 11.sp,
                            color = Color(0xFF0071E3),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = divisorColor, thickness = 0.5.dp)

            if (sesionesFiltradas.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    POSEmptyState(
                        icono = Icons.Default.History,
                        titulo = "Sin turnos cerrados",
                        subtitulo = "No hay cierres para este filtro."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(sesionesFiltradas, key = { it.id }) { sesion ->
                        val seleccionado = sesion.id == sesionActiva?.id
                        val cuadra = abs(sesion.diferenciaEfectivo) < 0.01
                        val falta = sesion.diferenciaEfectivo < -0.01
                        val colorPunto = when {
                            cuadra -> Color(0xFF34C759)
                            falta -> Color(0xFFFF9500)
                            else -> Color(0xFF0071E3)
                        }
                        val ms = if (sesion.cierreMs > 0L) sesion.cierreMs else sesion.aperturaMs
                        val diaTxt = etiquetaDia(claveDiaDe(sesion), ms)
                        val horaTxt = if (ms > 0L) fmtHora.format(Date(ms)) else sesion.cierreLegible

                        Surface(
                            onClick = { sesionSeleccionadaId = sesion.id },
                            shape = RoundedCornerShape(14.dp),
                            color = if (seleccionado) Color(0xFF0071E3).copy(alpha = 0.10f) else Color.Transparent,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colorPunto)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (esEncargado) "${cajeroNombreDe(sesion)} · $diaTxt" else "$diaTxt · $horaTxt",
                                            fontFamily = InterPremium,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (seleccionado) Color(0xFF0071E3) else textoPrincipal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                if (esEncargado) append("$horaTxt · ")
                                                val vtas = sesion.cantidadVentas
                                                append(if (vtas == 1) "1 venta" else "$vtas ventas")
                                            },
                                            fontFamily = InterPremium,
                                            fontSize = 11.5.sp,
                                            color = textoSecundario,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Spacer(Modifier.width(8.dp))

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatearMoneda(sesion.efectivoContado),
                                        fontFamily = InterPremium,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textoPrincipal,
                                        softWrap = false,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                    Text(
                                        text = when {
                                            cuadra -> "Cuadró"
                                            falta -> "−${formatearMoneda(abs(sesion.diferenciaEfectivo))}"
                                            else -> "+${formatearMoneda(sesion.diferenciaEfectivo)}"
                                        },
                                        fontFamily = InterPremium,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorPunto,
                                        softWrap = false,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Divisor vertical sutil
        Box(
            modifier = Modifier
                .width(0.5.dp)
                .fillMaxHeight()
                .background(divisorColor)
        )

        // ───────────── PANEL DERECHO (63%): DETALLE LIMPIO E INMEDIATO ─────────────
        Box(
            modifier = Modifier
                .weight(0.63f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            if (sesionActiva == null) {
                POSEmptyState(
                    icono = Icons.Default.History,
                    titulo = "Elige un turno",
                    subtitulo = "Selecciona un turno de la lista para ver su resumen completo."
                )
            } else {
                val sesion = sesionActiva
                val filtroAnim = FiltrosAnimacionCierre.clasificarResultado(sesion.diferenciaEfectivo, huboError = false)
                val cuadra = abs(sesion.diferenciaEfectivo) < 0.01
                val falta = sesion.diferenciaEfectivo < -0.01
                val (colorEstado, tituloEstado) = when {
                    cuadra -> Color(0xFF34C759) to "Turno cuadrado"
                    falta -> Color(0xFFFF9500) to "Cerró con faltante"
                    else -> Color(0xFF0071E3) to "Cerró con sobrante"
                }
                val horaInicio = if (sesion.aperturaMs > 0L) "${fmtCortoDia.format(Date(sesion.aperturaMs))} · ${fmtHora.format(Date(sesion.aperturaMs))}" else "—"
                val horaFin = if (sesion.cierreMs > 0L) "${fmtCortoDia.format(Date(sesion.cierreMs))} · ${fmtHora.format(Date(sesion.cierreMs))}" else sesion.cierreLegible
                val detalleActivo = if (detalleTurno.sesionId == sesion.id) detalleTurno else null
                var tabDetalle by remember(sesion.id) { mutableStateOf(0) } // 0=Resumen, 1=Hora por hora, 2=Entradas y salidas

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Cabecera fija: Animación + Título + Horario Apertura/Cierre + Imprimir
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            AnimacionCierreCaja.Resultado(filtro = filtroAnim, size = 66.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = tituloEstado,
                                    fontFamily = InterPremium,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textoPrincipal
                                )
                                Text(
                                    text = cajeroNombreDe(sesion),
                                    fontFamily = InterPremium,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0071E3)
                                )
                                Text(
                                    text = "Abierto: $horaInicio  →  Cerrado: $horaFin",
                                    fontFamily = InterPremium,
                                    fontSize = 12.sp,
                                    color = textoSecundario
                                )
                            }
                        }

                        if (onImprimir != null) {
                            Button(
                                onClick = { onImprimir(sesion) },
                                enabled = !imprimiendoReporte,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0071E3),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(Icons.Default.Print, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (imprimiendoReporte) "Imprimiendo..." else "Imprimir",
                                    fontFamily = InterPremium,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 3 Métricas principales fijas
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricaDetalleApple(
                            etiqueta = "ESPERADO",
                            valor = formatearMoneda(sesion.efectivoEsperado),
                            colorValor = textoPrincipal,
                            fondo = fondoSuave,
                            modifier = Modifier.weight(1f)
                        )
                        MetricaDetalleApple(
                            etiqueta = "CONTADO",
                            valor = formatearMoneda(sesion.efectivoContado),
                            colorValor = textoPrincipal,
                            fondo = fondoSuave,
                            modifier = Modifier.weight(1f)
                        )
                        MetricaDetalleApple(
                            etiqueta = when {
                                cuadra -> "CUADRE"
                                falta -> "FALTÓ"
                                else -> "SOBRÓ"
                            },
                            valor = if (cuadra) "Exacto" else formatearMoneda(abs(sesion.diferenciaEfectivo)),
                            colorValor = colorEstado,
                            fondo = colorEstado.copy(alpha = 0.12f),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Selector segmentado Apple (cero apilamiento de cards)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = fondoSuave,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("Resumen", "Hora por hora", "Entradas y salidas").forEachIndexed { idx, label ->
                                val activo = tabDetalle == idx
                                Surface(
                                    onClick = { tabDetalle = idx },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (activo) (if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White) else Color.Transparent,
                                    shadowElevation = if (activo) 1.dp else 0.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = label,
                                        fontFamily = InterPremium,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (activo) FontWeight.Bold else FontWeight.Medium,
                                        color = if (activo) textoPrincipal else textoSecundario,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Contenido limpio de la pestaña elegida
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (tabDetalle) {
                            0 -> {
                                // PESTAÑA 1: RESUMEN (Cómo pagaron + Fondo + Devoluciones + Nota)
                                BloqueMediosPagoTurno(
                                    ventasPorMetodo = sesion.ventasPorMetodo,
                                    abonosPorMetodo = sesion.abonosPorMetodo,
                                    fondoInicial = sesion.fondoInicial,
                                    totalVentas = sesion.totalVentas,
                                    cantidadVentas = sesion.cantidadVentas,
                                    simboloMoneda = simboloMoneda,
                                    fondo = fondoSuave,
                                    textoPrincipal = textoPrincipal,
                                    textoSecundario = textoSecundario,
                                    divisorColor = divisorColor
                                )

                                val ventasAnuladas = detalleActivo?.ventas?.filter {
                                    it.estado == "ANULADA" || it.estado.startsWith("DEVOLUCION")
                                }.orEmpty()
                                val devs = detalleActivo?.devoluciones.orEmpty()
                                if (devs.isNotEmpty() || ventasAnuladas.isNotEmpty() || sesion.cantidadDevoluciones > 0) {
                                    BloqueDevolucionesTurnoHistorial(
                                        sesion = sesion,
                                        devoluciones = devs,
                                        ventasAnuladas = ventasAnuladas,
                                        simboloMoneda = simboloMoneda,
                                        fmtHora = fmtHora,
                                        fondo = fondoSuave,
                                        textoPrincipal = textoPrincipal,
                                        textoSecundario = textoSecundario,
                                        divisorColor = divisorColor
                                    )
                                }

                                if (sesion.observaciones.isNotBlank()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "NOTA AL CERRAR TURNO",
                                            fontFamily = InterPremium,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp,
                                            color = textoSecundario
                                        )
                                        Text(
                                            text = sesion.observaciones,
                                            fontFamily = InterPremium,
                                            fontSize = 13.sp,
                                            color = textoPrincipal
                                        )
                                    }
                                }
                            }
                            1 -> {
                                // PESTAÑA 2: ESTADÍSTICA HORA POR HORA
                                BloqueEstadisticaHoraria(
                                    sesion = sesion,
                                    detalle = detalleActivo,
                                    simboloMoneda = simboloMoneda,
                                    zona = zona,
                                    fondo = fondoSuave,
                                    textoPrincipal = textoPrincipal,
                                    textoSecundario = textoSecundario
                                )
                            }
                            else -> {
                                // PESTAÑA 3: TABLA EN DOS COLUMNAS (ENTRÓ vs SALIÓ)
                                BloqueEntradasYSalidasTabla(
                                    sesion = sesion,
                                    detalle = detalleActivo,
                                    simboloMoneda = simboloMoneda,
                                    fmtHora = fmtHora,
                                    fondo = fondoSuave,
                                    textoPrincipal = textoPrincipal,
                                    textoSecundario = textoSecundario,
                                    divisorColor = divisorColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChipFiltroSereno(
    texto: String,
    seleccionado: Boolean,
    colorActivo: Color,
    textoActivo: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (seleccionado) colorActivo else (if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7))
    ) {
        Text(
            text = texto,
            fontFamily = InterPremium,
            fontSize = 12.sp,
            fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium,
            color = if (seleccionado) textoActivo else (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MetricaDetalleApple(
    etiqueta: String,
    valor: String,
    colorValor: Color,
    fondo: Color,
    modifier: Modifier = Modifier
) {
    val textoSecundario = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(fondo)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = etiqueta,
            fontFamily = InterPremium,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            color = textoSecundario,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valor,
            fontFamily = InterPremium,
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colorValor,
            style = TextStyle(fontFeatureSettings = "tnum"),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FilaResumenHistorial(
    etiqueta: String,
    valor: String,
    colorValor: Color,
    colorEtiqueta: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            fontFamily = InterPremium,
            fontSize = 13.sp,
            color = colorEtiqueta
        )
        Text(
            text = valor,
            fontFamily = InterPremium,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = colorValor,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BloqueEstadisticaHoraria(
    sesion: CajaSesion,
    detalle: DetalleTurnoCerrado?,
    simboloMoneda: String,
    zona: java.util.TimeZone,
    fondo: Color,
    textoPrincipal: Color,
    textoSecundario: Color
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    val calInicio = remember(sesion.aperturaMs, detalle?.ventas) {
        val baseMs = when {
            sesion.aperturaMs > 0L -> sesion.aperturaMs
            else -> detalle?.ventas?.minOfOrNull { it.fechaHoraMs } ?: System.currentTimeMillis()
        }
        Calendar.getInstance(zona).apply {
            timeInMillis = baseMs
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val finMs = remember(sesion.cierreMs, calInicio.timeInMillis, detalle?.ventas) {
        maxOf(
            sesion.cierreMs,
            calInicio.timeInMillis,
            detalle?.ventas?.maxOfOrNull { it.fechaHoraMs } ?: 0L
        )
    }
    val horasRango = remember(sesion.id, calInicio.timeInMillis, finMs, detalle?.ventas) {
        val setHoras = linkedSetOf<Long>()
        val c = Calendar.getInstance(zona).apply { timeInMillis = calInicio.timeInMillis }
        while (c.timeInMillis <= finMs && setHoras.size < 24) {
            setHoras.add(c.timeInMillis)
            c.add(Calendar.HOUR_OF_DAY, 1)
        }
        // Si el turno duró más de 24h, asegurar que toda hora con venta real aparezca en la gráfica
        detalle?.ventas?.filter { it.estado != "ANULADA" && it.fechaHoraMs > 0L }?.forEach { v ->
            val calV = Calendar.getInstance(zona).apply {
                timeInMillis = v.fechaHoraMs
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            setHoras.add(calV.timeInMillis)
        }
        if (setHoras.isEmpty()) setHoras.add(calInicio.timeInMillis)
        setHoras.sorted()
    }

    val ventasPorHora = remember(detalle?.ventas, horasRango) {
        val ventasValidas = detalle?.ventas?.filter { it.estado != "ANULADA" }.orEmpty()
        horasRango.map { inicioHoraMs ->
            val finHoraMs = inicioHoraMs + 3_600_000L
            val enHora = ventasValidas.filter { it.fechaHoraMs in inicioHoraMs until finHoraMs }
            Triple(inicioHoraMs, enHora.sumOf { it.total }, enHora)
        }
    }

    val maxMontoHora = remember(ventasPorHora) {
        ventasPorHora.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
    }
    var horaSeleccionadaMs by remember(sesion.id, detalle?.ventas) {
        val mejor = ventasPorHora.maxByOrNull { it.second }
        mutableStateOf(if (mejor != null && mejor.second > 0.0) mejor.first else horasRango.firstOrNull())
    }

    val fmtHoraCorta = remember { SimpleDateFormat("ha", Locale.US).apply { timeZone = zona } }
    val fmtRango = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()).apply { timeZone = zona } }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = fondo,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ACTIVIDAD POR HORA DEL TURNO",
                    fontFamily = InterPremium,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = textoSecundario
                )
                Text(
                    text = "Toca una barra para ver detalle",
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    color = textoSecundario
                )
            }

            if (detalle == null || detalle.cargando) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp),
                    contentAlignment = Alignment.Center
                ) {
                    com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                        size = 24.dp,
                        strokeWidth = 2.2.dp,
                        color = Color(0xFF0071E3)
                    )
                }
            } else {
                // Barras interactivas por hora (incluye horas con S/ 0.00)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    ventasPorHora.forEach { (hMs, montoH, listaH) ->
                        val seleccionada = hMs == horaSeleccionadaMs
                        val fraccion = if (montoH > 0.0) (montoH / maxMontoHora).toFloat().coerceIn(0.18f, 1f) else 0.08f
                        val colorBarra = when {
                            seleccionada -> Color(0xFF0071E3)
                            montoH > 0.0 -> Color(0xFF34C759)
                            else -> if (FDColors.isDark) Color(0xFF3A3A3C) else Color(0xFFD1D1D6)
                        }
                        val etiquetaHora = fmtHoraCorta.format(Date(hMs)).lowercase().replace(".", "")

                        Surface(
                            onClick = { horaSeleccionadaMs = hMs },
                            shape = RoundedCornerShape(10.dp),
                            color = if (seleccionada) Color(0xFF0071E3).copy(alpha = 0.12f) else Color.Transparent
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(42.dp)
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(64.dp)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(20.dp)
                                            .fillMaxHeight(fraction = fraccion)
                                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                            .background(colorBarra)
                                    )
                                }
                                Text(
                                    text = etiquetaHora,
                                    fontFamily = InterPremium,
                                    fontSize = 10.sp,
                                    fontWeight = if (seleccionada || listaH.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                                    color = if (seleccionada) Color(0xFF0071E3) else textoSecundario,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Detalle de la hora seleccionada al presionar
                val infoHora = ventasPorHora.firstOrNull { it.first == horaSeleccionadaMs }
                if (infoHora != null) {
                    val (hMs, montoH, ventasH) = infoHora
                    val rangoTxt = "${fmtRango.format(Date(hMs))} – ${fmtRango.format(Date(hMs + 3_540_000L))}"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rangoTxt,
                                    fontFamily = InterPremium,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0071E3)
                                )
                                Text(
                                    text = if (ventasH.isEmpty()) "Sin ventas" else "${ventasH.size} ${if (ventasH.size == 1) "venta" else "ventas"} · ${formatearMoneda(montoH)}",
                                    fontFamily = InterPremium,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (ventasH.isEmpty()) textoSecundario else textoPrincipal,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                            if (ventasH.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ventasH.forEach { v ->
                                        Surface(
                                            shape = CircleShape,
                                            color = fondo
                                        ) {
                                            Text(
                                                text = "${v.numeroCompleto.ifBlank { "Ticket" }} · ${formatearMoneda(v.total)}",
                                                fontFamily = InterPremium,
                                                fontSize = 11.sp,
                                                color = textoPrincipal,
                                                style = TextStyle(fontFeatureSettings = "tnum"),
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BloqueMediosPagoTurno(
    ventasPorMetodo: Map<String, Double>,
    abonosPorMetodo: Map<String, Double> = emptyMap(),
    fondoInicial: Double,
    totalVentas: Double,
    cantidadVentas: Int,
    simboloMoneda: String,
    fondo: Color,
    textoPrincipal: Color,
    textoSecundario: Color,
    divisorColor: Color
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)
    val metodos = remember(ventasPorMetodo) {
        ventasPorMetodo.entries
            .filter { it.value > 0.009 }
            .sortedByDescending { it.value }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = fondo,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MEDIOS DE PAGO RECIBIDOS",
                    fontFamily = InterPremium,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = textoSecundario
                )
                Text(
                    text = "${if (cantidadVentas == 1) "1 venta" else "$cantidadVentas ventas"} · ${formatearMoneda(totalVentas)}",
                    fontFamily = InterPremium,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textoPrincipal,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            if (metodos.isEmpty()) {
                Text(
                    text = "No se registraron cobros de ventas en este turno.",
                    fontFamily = InterPremium,
                    fontSize = 12.5.sp,
                    color = textoSecundario
                )
            } else {
                val sumaMetodos = metodos.sumOf { it.value }.coerceAtLeast(0.01)
                // Barra visual proporcional de colores por medio de pago
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    metodos.forEach { (metodo, monto) ->
                        val colorMetodo = when (metodo.uppercase()) {
                            "EFECTIVO" -> Color(0xFF34C759)
                            "YAPE", "PLIN" -> Color(0xFF7C3AED)
                            "TARJETA" -> Color(0xFF0071E3)
                            else -> Color(0xFFD97706)
                        }
                        Box(
                            modifier = Modifier
                                .weight((monto / sumaMetodos).toFloat().coerceAtLeast(0.05f))
                                .fillMaxHeight()
                                .background(colorMetodo)
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    metodos.forEach { (metodo, monto) ->
                        val colorMetodo = when (metodo.uppercase()) {
                            "EFECTIVO" -> Color(0xFF34C759)
                            "YAPE", "PLIN" -> Color(0xFF7C3AED)
                            "TARJETA" -> Color(0xFF0071E3)
                            else -> Color(0xFFD97706)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(colorMetodo)
                                )
                                Text(
                                    text = if (metodo.equals("CUENTA_CORRIENTE", ignoreCase = true)) {
                                        "Fiar a cuenta (por cobrar)"
                                    } else {
                                        metodo.lowercase().replaceFirstChar { it.uppercase() }
                                    },
                                    fontFamily = InterPremium,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textoSecundario
                                )
                                Text(
                                    text = formatearMoneda(monto),
                                    fontFamily = InterPremium,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textoPrincipal,
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }
            }

            if (abonosPorMetodo.isNotEmpty()) {
                val totalAbonos = abonosPorMetodo.values.sum()
                if (totalAbonos > 0.009) {
                    HorizontalDivider(color = divisorColor, thickness = 0.5.dp)
                    FilaResumenHistorial(
                        "Abonos de fiados cobrados (ya en caja)",
                        formatearMoneda(totalAbonos),
                        textoPrincipal,
                        textoSecundario
                    )
                }
            }

            HorizontalDivider(color = divisorColor, thickness = 0.5.dp)
            FilaResumenHistorial("Fondo inicial de gaveta", formatearMoneda(fondoInicial), textoPrincipal, textoSecundario)
        }
    }
}

@Composable
private fun BloqueEntradasYSalidasTabla(
    sesion: CajaSesion,
    detalle: DetalleTurnoCerrado?,
    simboloMoneda: String,
    fmtHora: SimpleDateFormat,
    fondo: Color,
    textoPrincipal: Color,
    textoSecundario: Color,
    divisorColor: Color
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)
    val movs = detalle?.movimientosManuales.orEmpty()
    val entradas = movs.filter { it.tipo == MovimientoCaja.TIPO_INGRESO || it.tipo == MovimientoCaja.AJUSTE_SUMA }
    val salidas = movs.filter { it.tipo == MovimientoCaja.TIPO_RETIRO || it.tipo == MovimientoCaja.AJUSTE_RESTA }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = fondo,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // LADO IZQUIERDO: LO QUE ENTRÓ (VERDE)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF34C759))
                        )
                        Text(
                            text = "LO QUE ENTRÓ",
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = Color(0xFF1F9D4C)
                        )
                    }
                    Text(
                        text = "+ ${formatearMoneda(sesion.ingresos)}",
                        fontFamily = InterPremium,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1F9D4C),
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                HorizontalDivider(color = divisorColor, thickness = 0.5.dp)

                if (entradas.isEmpty()) {
                    Text(
                        text = "Sin ingresos extras",
                        fontFamily = InterPremium,
                        fontSize = 12.5.sp,
                        color = textoSecundario,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    entradas.forEachIndexed { idx, mov ->
                        val horaTxt = if (mov.fechaMs > 0L) fmtHora.format(Date(mov.fechaMs)) else ""
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mov.motivo.ifBlank { "Ingreso" },
                                    fontFamily = InterPremium,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textoPrincipal
                                )
                                val sub = listOfNotNull(
                                    horaTxt.takeIf { it.isNotBlank() },
                                    mov.observacion.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        fontFamily = InterPremium,
                                        fontSize = 11.sp,
                                        color = textoSecundario
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "+ ${formatearMoneda(abs(mov.monto))}",
                                fontFamily = InterPremium,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F9D4C),
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        if (idx < entradas.lastIndex) {
                            HorizontalDivider(color = divisorColor, thickness = 0.5.dp)
                        }
                    }
                }
            }

            // SEPARADOR VERTICAL CENTRAL
            Box(
                modifier = Modifier
                    .width(0.8.dp)
                    .fillMaxHeight()
                    .background(divisorColor)
            )

            // LADO DERECHO: LO QUE SALIÓ (ÁMBAR)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF9500))
                        )
                        Text(
                            text = "LO QUE SALIÓ",
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = Color(0xFFD97706)
                        )
                    }
                    Text(
                        text = "− ${formatearMoneda(sesion.retiros)}",
                        fontFamily = InterPremium,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFD97706),
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                HorizontalDivider(color = divisorColor, thickness = 0.5.dp)

                if (salidas.isEmpty()) {
                    Text(
                        text = "Sin salidas extras",
                        fontFamily = InterPremium,
                        fontSize = 12.5.sp,
                        color = textoSecundario,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    salidas.forEachIndexed { idx, mov ->
                        val horaTxt = if (mov.fechaMs > 0L) fmtHora.format(Date(mov.fechaMs)) else ""
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mov.motivo.ifBlank { "Egreso" },
                                    fontFamily = InterPremium,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textoPrincipal
                                )
                                val sub = listOfNotNull(
                                    horaTxt.takeIf { it.isNotBlank() },
                                    mov.observacion.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        fontFamily = InterPremium,
                                        fontSize = 11.sp,
                                        color = textoSecundario
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "− ${formatearMoneda(abs(mov.monto))}",
                                fontFamily = InterPremium,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD97706),
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        if (idx < salidas.lastIndex) {
                            HorizontalDivider(color = divisorColor, thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BloqueDevolucionesTurnoHistorial(
    sesion: CajaSesion,
    devoluciones: List<com.app.administradorfarmadon.ventas.cierrecaja.logica.ResumenDevolucionTurno>,
    ventasAnuladas: List<ResumenVentaTurno>,
    simboloMoneda: String,
    fmtHora: SimpleDateFormat,
    fondo: Color,
    textoPrincipal: Color,
    textoSecundario: Color,
    divisorColor: Color
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)
    val fondoItem = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White
    val totalOps = devoluciones.size + ventasAnuladas.count { v -> devoluciones.none { it.numeroVenta == v.numeroCompleto } }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = fondo,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DEVOLUCIONES Y ANULACIONES",
                    fontFamily = InterPremium,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = textoSecundario
                )
                if (totalOps > 0) {
                    Text(
                        text = if (totalOps == 1) "1 operación" else "$totalOps operaciones",
                        fontFamily = InterPremium,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textoSecundario
                    )
                }
            }

            devoluciones.forEach { dev ->
                val horaTxt = if (dev.fechaMs > 0L) fmtHora.format(Date(dev.fechaMs)) else ""
                val tipoLegible = when (dev.tipoDevolucion.uppercase()) {
                    "ANULACION" -> "Anulación"
                    "CAMBIO_PRODUCTO" -> "Cambio de producto"
                    "NOTA_CREDITO" -> "Devolución (NC)"
                    else -> "Devolución"
                }
                val metodoLegible = dev.metodoReembolso.lowercase().replaceFirstChar { it.uppercase() }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = fondoItem,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(shape = CircleShape, color = fondo) {
                                    Text(
                                        text = tipoLegible,
                                        fontFamily = InterPremium,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textoPrincipal,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = dev.numeroVenta.ifBlank { "Venta" },
                                    fontFamily = InterPremium,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textoPrincipal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "− ${formatearMoneda(dev.montoReembolso)}",
                                fontFamily = InterPremium,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textoPrincipal,
                                softWrap = false,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        Text(
                            text = buildString {
                                if (horaTxt.isNotBlank()) append("$horaTxt · ")
                                append("Reembolso en $metodoLegible")
                                if (dev.motivo.isNotBlank()) append(" · Motivo: ${dev.motivo}")
                            },
                            fontFamily = InterPremium,
                            fontSize = 12.sp,
                            color = textoSecundario
                        )
                    }
                }
            }

            ventasAnuladas.filter { v -> devoluciones.none { it.numeroVenta == v.numeroCompleto } }.forEach { v ->
                val horaTxt = if (v.fechaHoraMs > 0L) fmtHora.format(Date(v.fechaHoraMs)) else ""
                val estadoLegible = when (v.estado.uppercase()) {
                    "ANULADA" -> "Venta anulada"
                    "DEVOLUCION_TOTAL" -> "Devolución total"
                    "DEVOLUCION_PARCIAL" -> "Devolución parcial"
                    else -> v.estado.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = fondoItem,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(shape = CircleShape, color = fondo) {
                                    Text(
                                        text = estadoLegible,
                                        fontFamily = InterPremium,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textoPrincipal,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = v.numeroCompleto.ifBlank { "Ticket" },
                                    fontFamily = InterPremium,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textoPrincipal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatearMoneda(v.total),
                                fontFamily = InterPremium,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = textoSecundario,
                                softWrap = false,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        if (horaTxt.isNotBlank()) {
                            Text(
                                text = "$horaTxt · Registrada en este turno",
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                color = textoSecundario
                            )
                        }
                    }
                }
            }

            if (devoluciones.isEmpty() && ventasAnuladas.isEmpty() && sesion.cantidadDevoluciones > 0) {
                Text(
                    text = "${sesion.cantidadDevoluciones} devolución(es) · Reembolso en efectivo: ${formatearMoneda(sesion.devolucionesEfectivo)}",
                    fontFamily = InterPremium,
                    fontSize = 12.5.sp,
                    color = textoSecundario
                )
            }
        }
    }
}

@Composable
private fun SelectorCajeroFilaApple(
    nombre: String,
    iniciales: String,
    seleccionado: Boolean,
    fondoSuave: Color,
    textoPrincipal: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (seleccionado) Color(0xFF0071E3).copy(alpha = 0.11f) else fondoSuave,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (seleccionado) Color(0xFF0071E3) else (if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = iniciales,
                        fontFamily = InterPremium,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (seleccionado) Color.White else textoPrincipal
                    )
                }
                Text(
                    text = nombre,
                    fontFamily = InterPremium,
                    fontSize = 13.5.sp,
                    fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium,
                    color = if (seleccionado) Color(0xFF0071E3) else textoPrincipal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (seleccionado) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color(0xFF0071E3),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
