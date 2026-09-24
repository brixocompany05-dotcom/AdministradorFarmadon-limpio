package com.app.administradorfarmadon.ventas.compartido.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.logica.diaLimaDeFechaUtc
import com.app.administradorfarmadon.ventas.compartido.logica.esDeJornadaAnterior
import com.app.administradorfarmadon.ventas.compartido.logica.inicioDiaLima
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * MÓDULO CAJA & PAGOS — PANEL DUAL MASTER-DETAIL (60% TABLA / 40% DESGLOSE).
 *
 * Verdad honesta R3/R8/R12:
 * - La fuente trae en vivo los últimos 50 turnos (límite del repositorio).
 * - Aquí se muestran TODOS los recibidos, con scroll, sin partir en páginas.
 * - Filtro por fecha a elegir (día contable Lima) + filtro por cajero según modo.
 * - En POS (soloMisTurnos=true) cada cajero ve SOLO sus turnos, sin selector ajeno.
 * - Tabla 60% aquí, auditoría 40% en [PanelDetalleTurnoCaja].
 */
@Composable
fun TablaHistorialCajaSesiones(
    sesiones: List<CajaSesion>,
    movimientos: List<MovimientoCaja> = emptyList(),
    simboloMoneda: String = "S/",
    modifier: Modifier = Modifier,
    soloMisTurnos: Boolean = false,
    imprimiendoReporte: Boolean = false,
    onReimprimirCierre: ((CajaSesion) -> Unit)? = null
) {
    val tzLima = remember { com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria() }
    val fmtHora = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()).apply { timeZone = tzLima } }
    val fmtFechaCorta = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { timeZone = tzLima } }

    var diaFiltroMs by remember { mutableStateOf<Long?>(null) }
    var cajeroFiltroId by remember { mutableStateOf<String?>(null) }
    var mostrarDatePicker by remember { mutableStateOf(false) }
    var sesionSeleccionadaId by remember { mutableStateOf<String?>(null) }

    // Cajeros presentes en lo ya cargado (solo filtra lo visible, no pide nada nuevo).
    // En POS (soloMisTurnos=true) no se ofrece selector: la fuente ya trae solo lo del cajero.
    val cajerosDisponibles = remember(sesiones) {
        sesiones.map { s ->
            s.abiertoPorId.ifBlank { s.abiertoPorNombre.ifBlank { "Sin cajero" } } to
                s.abiertoPorNombre.ifBlank { "Cajero" }
        }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
    }
    // Si el cajero filtrado desaparece de la lista, se suelta el filtro.
    LaunchedEffect(cajerosDisponibles, soloMisTurnos) {
        if (soloMisTurnos) {
            cajeroFiltroId = null
        } else if (cajeroFiltroId != null && cajerosDisponibles.none { it.first == cajeroFiltroId }) {
            cajeroFiltroId = null
        }
    }

    // Filtrado honesto en memoria: día exacto de apertura (Lima, día contable) + cajero si aplica.
    val sesionesFiltradas = remember(sesiones, diaFiltroMs, cajeroFiltroId, soloMisTurnos) {
        sesiones.filter { s ->
            val pasaDia = diaFiltroMs == null ||
                (s.aperturaMs > 0L && inicioDiaLima(s.aperturaMs) == diaFiltroMs)
            val pasaCajero = soloMisTurnos || cajeroFiltroId == null ||
                s.abiertoPorId.ifBlank { s.abiertoPorNombre.ifBlank { "Sin cajero" } } == cajeroFiltroId
            pasaDia && pasaCajero
        }.sortedByDescending { if (it.aperturaMs > 0L) it.aperturaMs else it.cierreMs }
    }

    // Si lo seleccionado desaparece por filtro, se suelta para no mostrar detalle fantasma.
    LaunchedEffect(sesionesFiltradas) {
        if (sesionSeleccionadaId != null && sesionesFiltradas.none { it.id == sesionSeleccionadaId }) {
            sesionSeleccionadaId = null
        }
    }

    // Detalle vivo: lo elegido si sigue en lista, si no el primero real.
    val sesionActivaDetalle = remember(sesionesFiltradas, sesionSeleccionadaId) {
        sesionesFiltradas.find { it.id == sesionSeleccionadaId }
            ?: sesionesFiltradas.firstOrNull()
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ── 1. FILTROS: FECHA EXACTA + CAJERO (el día contable del turno) ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Fecha exacta
            Surface(
                onClick = { mostrarDatePicker = true },
                color = if (diaFiltroMs != null) FDColors.Primary.copy(alpha = 0.12f) else FDColors.InputBackground,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (diaFiltroMs != null) FDColors.Primary else FDColors.InputBorder
                ),
                modifier = Modifier.height(44.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = if (diaFiltroMs != null) FDColors.Primary else FDColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (diaFiltroMs != null) fmtFechaCorta.format(Date(diaFiltroMs!!)) else "Fecha: todas",
                        style = FDType.Label.copy(
                            fontSize = 12.sp,
                            fontWeight = if (diaFiltroMs != null) FontWeight.Black else FontWeight.SemiBold
                        ),
                        color = if (diaFiltroMs != null) FDColors.Primary else FDColors.TextSecondary
                    )
                    if (diaFiltroMs != null) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Quitar filtro de fecha",
                            tint = FDColors.Primary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { diaFiltroMs = null }
                        )
                    }
                }
            }

            // Cajero: en POS cada cajero ve solo lo suyo, sin selector ajeno.
            // En reportes (jefe) sí se ofrece cuando hay más de uno.
            if (!soloMisTurnos && cajerosDisponibles.size > 1) {
                var expandidoCajero by remember { mutableStateOf(false) }
                val nombreCajeroSel = cajeroFiltroId?.let { id ->
                    cajerosDisponibles.firstOrNull { it.first == id }?.second
                }
                Box {
                    Surface(
                        onClick = { expandidoCajero = true },
                        color = if (cajeroFiltroId != null) FDColors.Primary.copy(alpha = 0.12f) else FDColors.InputBackground,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (cajeroFiltroId != null) FDColors.Primary else FDColors.InputBorder
                        ),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                tint = if (cajeroFiltroId != null) FDColors.Primary else FDColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = nombreCajeroSel ?: "Cajero: todos",
                                style = FDType.Label.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (cajeroFiltroId != null) FontWeight.Black else FontWeight.SemiBold
                                ),
                                color = if (cajeroFiltroId != null) FDColors.Primary else FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = expandidoCajero,
                        onDismissRequest = { expandidoCajero = false },
                        containerColor = FDColors.Surface
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Todos los cajeros",
                                    style = FDType.Body.copy(fontSize = 13.sp),
                                    color = FDColors.TextPrimary
                                )
                            },
                            trailingIcon = if (cajeroFiltroId == null) {
                                { Icon(Icons.Default.Check, null, tint = FDColors.Success, modifier = Modifier.size(18.dp)) }
                            } else null,
                            onClick = {
                                expandidoCajero = false
                                cajeroFiltroId = null
                            }
                        )
                        cajerosDisponibles.forEach { (id, nombre) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        nombre,
                                        style = FDType.Body.copy(fontSize = 13.sp),
                                        color = FDColors.TextPrimary
                                    )
                                },
                                trailingIcon = if (id == cajeroFiltroId) {
                                    { Icon(Icons.Default.Check, null, tint = FDColors.Success, modifier = Modifier.size(18.dp)) }
                                } else null,
                                onClick = {
                                    expandidoCajero = false
                                    cajeroFiltroId = id
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = if (soloMisTurnos) "${sesionesFiltradas.size} mi(s) turno(s) · últimos 50 en vivo"
                else "${sesionesFiltradas.size} turno(s) · últimos 50 en vivo",
                style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextSecondary
            )
        }

        if (mostrarDatePicker) {
            val datePickerState = rememberDatePickerState()
            POSSideSheet(
                visible = true,
                onClose = { mostrarDatePicker = false },
                titulo = "Filtrar Turno por Fecha",
                subtitulo = "Selecciona el día del turno de caja que deseas consultar",
                ancho = 560.dp,
                acciones = {
                    OutlinedButton(
                        onClick = { mostrarDatePicker = false },
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = FDShapes.Small
                    ) {
                        Text("CANCELAR", color = FDColors.TextSecondary)
                    }
                    Button(
                        onClick = {
                            datePickerState.selectedDateMillis?.let { ms ->
                                diaFiltroMs = diaLimaDeFechaUtc(ms)
                            }
                            mostrarDatePicker = false
                        },
                        modifier = Modifier.weight(1.3f).height(42.dp),
                        shape = FDShapes.Small,
                        colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
                    ) {
                        Text("VER TURNO(S)", style = FDType.Label.copy(fontWeight = FontWeight.Black))
                    }
                },
                contenido = {
                    DatePicker(
                        state = datePickerState,
                        colors = DatePickerDefaults.colors(
                            containerColor = FDColors.Surface,
                            titleContentColor = FDColors.TextPrimary,
                            headlineContentColor = FDColors.Primary,
                            weekdayContentColor = FDColors.TextSecondary,
                            subheadContentColor = FDColors.TextSecondary,
                            yearContentColor = FDColors.TextPrimary,
                            currentYearContentColor = FDColors.Primary,
                            selectedYearContentColor = FDColors.PrimaryText,
                            selectedYearContainerColor = FDColors.Primary,
                            dayContentColor = FDColors.TextPrimary,
                            selectedDayContentColor = FDColors.PrimaryText,
                            selectedDayContainerColor = FDColors.Primary,
                            todayContentColor = FDColors.Primary,
                            todayDateBorderColor = FDColors.Primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )
        }

        // ── 2. PANEL DUAL MASTER-DETAIL (60% TABLA TIPO EXCEL / 40% AUDITORÍA DETALLADA) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── PANEL IZQUIERDO (60% ANCHO): TABLA ESTILO EXCEL CON PAGINACIÓN INTEGRADA ──
            Surface(
                color = FDColors.Surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier
                    .weight(0.6f)
                    .fillMaxHeight()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Cabecera Fija de la Tabla
                    Surface(
                        color = FDColors.SurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Turno / Cajero",
                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.weight(1.9f)
                            )
                            Text(
                                "Horario",
                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.weight(1.4f)
                            )
                            Text(
                                "Cobrado",
                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.weight(1.2f)
                            )
                            Text(
                                "Egresos",
                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.weight(1.2f)
                            )
                            Text(
                                "Arqueo",
                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.weight(1.2f)
                            )
                            Text(
                                "Diferencia",
                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.weight(1.2f)
                            )
                            Text(
                                "Estado",
                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.weight(1.0f)
                            )
                        }
                    }

                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f))

                    // Cuerpo de la Tabla (lista completa honesta, con scroll)
                    if (sesionesFiltradas.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = if (diaFiltroMs != null || (cajeroFiltroId != null && !soloMisTurnos)) {
                                        val partes = mutableListOf<String>()
                                        if (diaFiltroMs != null) partes.add("el ${fmtFechaCorta.format(Date(diaFiltroMs!!))}")
                                        if (cajeroFiltroId != null && !soloMisTurnos) {
                                            val nom = cajerosDisponibles.firstOrNull { it.first == cajeroFiltroId }?.second ?: "cajero"
                                            partes.add("de $nom")
                                        }
                                        if (soloMisTurnos) "No tienes turnos ${partes.joinToString(" ")}"
                                        else "No hay turnos ${partes.joinToString(" ")}"
                                    } else if (soloMisTurnos) "Aún no tienes turnos registrados"
                                    else "No se registraron turnos en el período seleccionado",
                                    style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                    color = FDColors.TextSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            items(
                                items = sesionesFiltradas,
                                key = { it.id }
                            ) { sesion ->
                                val esSel = sesionActivaDetalle?.id == sesion.id
                                val esAbierta = sesion.estado == CajaSesion.ESTADO_ABIERTA
                                val horaAbre = if (sesion.aperturaMs > 0L) fmtHora.format(Date(sesion.aperturaMs)) else "--:--"
                                val horaCierra = if (sesion.cierreMs > 0L) fmtHora.format(Date(sesion.cierreMs)) else "En curso"

                                Surface(
                                    color = if (esSel) FDColors.Primary.copy(alpha = 0.12f) else Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { sesionSeleccionadaId = sesion.id }
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // 1. Turno / Cajero
                                            Row(
                                                modifier = Modifier.weight(1.9f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .background(
                                                            color = if (esAbierta) FDColors.Success else FDColors.TextDisabled,
                                                            shape = RoundedCornerShape(50)
                                                        )
                                                )
                                                Column {
                                                    Text(
                                                        text = sesion.abiertoPorNombre.ifBlank { "Cajero" },
                                                        style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                                        color = FDColors.TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (sesion.aperturaMs > 0L) fmtFechaCorta.format(Date(sesion.aperturaMs)) else "",
                                                        style = FDType.Caption.copy(fontSize = 10.sp),
                                                        color = FDColors.TextTertiary
                                                    )
                                                }
                                            }

                                            // 2. Horario
                                            Column(modifier = Modifier.weight(1.4f)) {
                                                Text(
                                                    text = horaAbre,
                                                    style = FDType.Caption.copy(fontSize = 10.5.sp, fontFamily = InterPremium, fontWeight = FontWeight.Medium),
                                                    color = FDColors.TextPrimary
                                                )
                                                Text(
                                                    text = if (esAbierta) "En curso" else horaCierra,
                                                    style = FDType.Caption.copy(fontSize = 11.sp, fontFamily = InterPremium),
                                                    color = if (esAbierta) FDColors.Success else FDColors.TextTertiary
                                                )
                                            }

                                            // 3. Cobrado
                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                modifier = Modifier.weight(1.2f)
                                            ) {
                                                Text(
                                                    text = "$simboloMoneda %.2f".format(Locale.US, sesion.totalVentas),
                                                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = InterPremium, textAlign = TextAlign.End),
                                                    color = FDColors.TextPrimary
                                                )
                                            }

                                            // 4. Egresos / Retiros
                                            Text(
                                                text = if (sesion.retiros > 0.0) "−$simboloMoneda %.2f".format(Locale.US, sesion.retiros) else "$simboloMoneda 0.00",
                                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = if (sesion.retiros > 0.0) FontWeight.Bold else FontWeight.Normal, fontFamily = InterPremium, textAlign = TextAlign.End),
                                                color = if (sesion.retiros > 0.0) FDColors.Error else FDColors.TextTertiary,
                                                modifier = Modifier.weight(1.2f)
                                            )

                                            // 5. Arqueo Contado
                                            Text(
                                                text = if (esAbierta) "En curso" else "$simboloMoneda %.2f".format(Locale.US, sesion.efectivoContado),
                                                style = FDType.Label.copy(fontSize = 11.sp, fontFamily = InterPremium, textAlign = TextAlign.End),
                                                color = FDColors.TextSecondary,
                                                modifier = Modifier.weight(1.2f)
                                            )

                                            // 6. Diferencia: con turno abierto aún no hay arqueo;
                                            // se pinta "—", jamás un cero que parezca cuadrado (R12).
                                            val dif = sesion.diferenciaEfectivo
                                            val textDif = when {
                                                esAbierta -> "—"
                                                dif < -0.01 -> "-$simboloMoneda %.2f".format(Locale.US, abs(dif))
                                                dif > 0.01 -> "+$simboloMoneda %.2f".format(Locale.US, dif)
                                                else -> "$simboloMoneda 0.00"
                                            }
                                            Text(
                                                text = textDif,
                                                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = InterPremium, textAlign = TextAlign.End),
                                                color = if (!esAbierta && dif < -0.01) FDColors.Error else FDColors.TextPrimary,
                                                modifier = Modifier.weight(1.2f)
                                            )

                                            // 7. Estado Badge: el turno abierto de día anterior
                                            // no está "al día": es PENDIENTE DE CIERRE.
                                            val esPendiente = esAbierta && sesion.esDeJornadaAnterior()
                                            Box(
                                                modifier = Modifier.weight(1.0f),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Surface(
                                                    color = when {
                                                        esPendiente -> FDColors.Warning.copy(alpha = 0.15f)
                                                        esAbierta -> FDColors.SuccessSubtle
                                                        else -> FDColors.InputBackground
                                                    },
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = when {
                                                            esPendiente -> "PENDIENTE"
                                                            esAbierta -> "ABIERTA"
                                                            else -> "CERRADA"
                                                        },
                                                        style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                                        color = when {
                                                            esPendiente -> FDColors.Warning
                                                            esAbierta -> FDColors.Success
                                                            else -> FDColors.TextSecondary
                                                        },
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.2f))
                                    }
                                }
                            }
                        }
                    }

                    // ── 3. PIE HONESTO: conteo real, sin páginas falsas ──
                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f))
                    Surface(
                        color = FDColors.SurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (soloMisTurnos) "${sesionesFiltradas.size} mi(s) turno(s)"
                                else "${sesionesFiltradas.size} turno(s)",
                                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextSecondary
                            )
                            Text(
                                text = "Lista en vivo · últimos 50",
                                style = FDType.Caption.copy(fontSize = 10.5.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                    }
                }
            }

            // ── PANEL DERECHO (40% ANCHO): AUDITORÍA Y DESGLOSE COMPLETO DEL TURNO ──
            PanelDetalleTurnoCaja(
                sesion = sesionActivaDetalle,
                movimientos = movimientos,
                simboloMoneda = simboloMoneda,
                modifier = Modifier
                    .weight(0.4f)
                    .fillMaxHeight(),
                imprimiendoReporte = imprimiendoReporte,
                onReimprimirCierre = onReimprimirCierre
            )
        }
    }
}
