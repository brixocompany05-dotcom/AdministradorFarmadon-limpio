package com.app.administradorfarmadon.ventas.compartido.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CalendarioFlotanteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.logica.zonaLima
import java.util.Calendar
import java.util.Locale

/**
 * Nombres de meses en español para la cabecera del calendario Apple POS.
 */
private val NOMBRES_MESES_POS = listOf(
    "Enero", "Febrero", "Marzo", "Abril",
    "Mayo", "Junio", "Julio", "Agosto",
    "Setiembre", "Octubre", "Noviembre", "Diciembre"
)

/**
 * Iniciales de los días de la semana iniciando en Domingo (índice Calendar 1..7).
 */
private val DIAS_SEMANA_POS = listOf("D", "L", "M", "M", "J", "V", "S")

/**
 * SELECTOR PADRE DE FECHA ESTILO APPLE IPAD PARA PUNTO DE VENTAS (SSOT R25).
 *
 * Elimina totalmente los diálogos modales invasivos de pantalla completa (`Dialog`),
 * implementando el patrón oficial de iPadOS: un popover flotante ligero (`Popup`),
 * anclado de forma natural debajo del botón disparador.
 *
 * Características de diseño Apple HIG:
 * 1. Cero diálogos modales que bloqueen o atenúen toda la pantalla de la tablet.
 * 2. Popover flotante compacto (290dp) con bordes suaves, sombra sutil y tema oscuro de lujo.
 * 3. Navegación fluida de mes `[ ‹ ]  Mes Año  [ › ]`.
 * 4. Matriz limpia de 7 columnas de días con pastillas circulares táctiles.
 * 5. Selección en 1 solo toque: al tocar un día habilitado, se aplica el filtro y se cierra el popover al instante.
 * 6. Atajo rápido "Hoy" y botón de limpieza inmediata integrado en el mismo disparador.
 *
 * @param texto Texto actual a visualizar en el botón (ej. "Hoy (19/10/2026)", "Fecha: todas").
 * @param esFiltrado Si el filtro está activo (resalta el botón con acento azul primario).
 * @param fechaActualMs Fecha activa en milisegundos de medianoche (opcional).
 * @param fechaActualIso Fecha activa en formato "yyyy-MM-dd" (opcional).
 * @param habilitado Si el control es interactivo.
 * @param soloPasadasOHoy Si restringe la selección a días <= hoy (defecto true en POS).
 * @param onFechaConfirmada Callback emitido en 1 toque con los datos del día seleccionado:
 *        - dia: Día del mes (1..31).
 *        - mes: Mes del año (1..12).
 *        - anio: Año calendario.
 *        - msLima: Timestamp de medianoche 00:00:00 en zona horaria Lima.
 *        - fechaIso: String "yyyy-MM-dd".
 *        - fechaCorta: String "dd/MM/yyyy".
 * @param onLimpiar Callback para restablecer el filtro a hoy o todas (opcional).
 * @param modifier Modificador visual externo.
 */
@Composable
fun SelectorFechaVentasPadre(
    texto: String,
    esFiltrado: Boolean,
    fechaActualMs: Long? = null,
    fechaActualIso: String? = null,
    habilitado: Boolean = true,
    soloPasadasOHoy: Boolean = true,
    alinearAlFinal: Boolean = false,
    onFechaConfirmada: (dia: Int, mes: Int, anio: Int, msLima: Long, fechaIso: String, fechaCorta: String) -> Unit,
    onLimpiar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var mostrarPopover by remember { mutableStateOf(false) }

    val calHoy = remember {
        Calendar.getInstance(zonaLima()).apply {
            timeInMillis = HoraServidor.ahoraMs()
        }
    }
    val diaHoy = calHoy.get(Calendar.DAY_OF_MONTH)
    val mesHoy = calHoy.get(Calendar.MONTH) + 1 // 1..12
    val anioHoy = calHoy.get(Calendar.YEAR)

    val (diaInit, mesInit, anioInit) = remember(fechaActualMs, fechaActualIso, mostrarPopover) {
        when {
            fechaActualMs != null && fechaActualMs > 0L -> {
                val cal = Calendar.getInstance(zonaLima()).apply { timeInMillis = fechaActualMs }
                Triple(cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR))
            }
            !fechaActualIso.isNullOrBlank() -> {
                try {
                    val partes = fechaActualIso.split("-")
                    if (partes.size == 3) {
                        val a = partes[0].toIntOrNull() ?: anioHoy
                        val m = partes[1].toIntOrNull() ?: mesHoy
                        val d = partes[2].toIntOrNull() ?: diaHoy
                        Triple(d, m, a)
                    } else Triple(diaHoy, mesHoy, anioHoy)
                } catch (_: Exception) {
                    Triple(diaHoy, mesHoy, anioHoy)
                }
            }
            else -> Triple(diaHoy, mesHoy, anioHoy)
        }
    }

    Box(modifier = modifier) {
        // ── BOTÓN DISPARADOR ESTILO APPLE ──
        Surface(
            onClick = { if (habilitado) mostrarPopover = !mostrarPopover },
            enabled = habilitado,
            color = if (esFiltrado) Color(0xFF0284C7).copy(alpha = 0.12f) else FDColors.InputBackground,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(
                1.dp,
                if (esFiltrado) Color(0xFF0284C7) else FDColors.Border.copy(alpha = 0.4f)
            ),
            modifier = Modifier
                .height(42.dp)
                .bounceClick()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = if (esFiltrado) Color(0xFF0284C7) else FDColors.TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = texto,
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = if (esFiltrado) FontWeight.Black else FontWeight.SemiBold
                    ),
                    color = if (esFiltrado) Color(0xFF0284C7) else FDColors.TextSecondary
                )
                if (esFiltrado && onLimpiar != null && habilitado) {
                    IconButton(
                        onClick = {
                            mostrarPopover = false
                            onLimpiar()
                        },
                        modifier = Modifier.size(22.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpiar filtro",
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // ── POPOVER FLOTANTE APPLE IPAD (SIN DIÁLOGO NI SCRIM) ──
        if (mostrarPopover) {
            val offsetY = with(LocalDensity.current) { 46.dp.roundToPx() }
            Popup(
                alignment = if (alinearAlFinal) Alignment.TopEnd else Alignment.TopStart,
                offset = IntOffset(x = 0, y = offsetY),
                onDismissRequest = { mostrarPopover = false },
                properties = PopupProperties(
                    focusable = true,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true
                )
            ) {
                CalendarioFlotanteApple(
                    diaInicial = diaInit,
                    mesInicial = mesInit,
                    anioInicial = anioInit,
                    soloPasadasOHoy = soloPasadasOHoy,
                    onDiaSeleccionado = { dia, mes, anio ->
                        val calLima = Calendar.getInstance(zonaLima()).apply {
                            clear()
                            set(anio, mes - 1, dia, 0, 0, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val msLima = calLima.timeInMillis
                        val fechaIso = String.format(Locale.US, "%04d-%02d-%02d", anio, mes, dia)
                        val fechaCorta = String.format(Locale.US, "%02d/%02d/%04d", dia, mes, anio)

                        onFechaConfirmada(dia, mes, anio, msLima, fechaIso, fechaCorta)
                        mostrarPopover = false
                    },
                    onIrAHoy = {
                        val calLima = Calendar.getInstance(zonaLima()).apply {
                            clear()
                            set(anioHoy, mesHoy - 1, diaHoy, 0, 0, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val msLima = calLima.timeInMillis
                        val fechaIso = String.format(Locale.US, "%04d-%02d-%02d", anioHoy, mesHoy, diaHoy)
                        val fechaCorta = String.format(Locale.US, "%02d/%02d/%04d", diaHoy, mesHoy, anioHoy)

                        onFechaConfirmada(diaHoy, mesHoy, anioHoy, msLima, fechaIso, fechaCorta)
                        mostrarPopover = false
                    },
                    onLimpiar = onLimpiar?.let {
                        {
                            it()
                            mostrarPopover = false
                        }
                    }
                )
            }
        }
    }
}


/**
 * Compatibilidad de diálogo (si se invoca de forma flotante independiente).
 * Renderiza el mismo popover de Apple sin pantalla completa.
 */
@Composable
fun DialogoFechaVentasPadre(
    fechaActualMs: Long? = null,
    fechaActualIso: String? = null,
    titulo: String = "Filtrar por fecha",
    subtitulo: String? = null,
    soloPasadasOHoy: Boolean = true,
    onFechaConfirmada: (dia: Int, mes: Int, anio: Int, msLima: Long, fechaIso: String, fechaCorta: String) -> Unit,
    onDismissRequest: () -> Unit
) {
    val calHoy = remember {
        Calendar.getInstance(zonaLima()).apply {
            timeInMillis = HoraServidor.ahoraMs()
        }
    }
    val diaHoy = calHoy.get(Calendar.DAY_OF_MONTH)
    val mesHoy = calHoy.get(Calendar.MONTH) + 1
    val anioHoy = calHoy.get(Calendar.YEAR)

    val (diaInit, mesInit, anioInit) = remember(fechaActualMs, fechaActualIso) {
        when {
            fechaActualMs != null && fechaActualMs > 0L -> {
                val cal = Calendar.getInstance(zonaLima()).apply { timeInMillis = fechaActualMs }
                Triple(cal.get(Calendar.DAY_OF_MONTH), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR))
            }
            !fechaActualIso.isNullOrBlank() -> {
                try {
                    val partes = fechaActualIso.split("-")
                    if (partes.size == 3) {
                        val a = partes[0].toIntOrNull() ?: anioHoy
                        val m = partes[1].toIntOrNull() ?: mesHoy
                        val d = partes[2].toIntOrNull() ?: diaHoy
                        Triple(d, m, a)
                    } else Triple(diaHoy, mesHoy, anioHoy)
                } catch (_: Exception) {
                    Triple(diaHoy, mesHoy, anioHoy)
                }
            }
            else -> Triple(diaHoy, mesHoy, anioHoy)
        }
    }

    Popup(
        alignment = Alignment.Center,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        CalendarioFlotanteApple(
            diaInicial = diaInit,
            mesInicial = mesInit,
            anioInicial = anioInit,
            soloPasadasOHoy = soloPasadasOHoy,
            onDiaSeleccionado = { dia, mes, anio ->
                val calLima = Calendar.getInstance(zonaLima()).apply {
                    clear()
                    set(anio, mes - 1, dia, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val msLima = calLima.timeInMillis
                val fechaIso = String.format(Locale.US, "%04d-%02d-%02d", anio, mes, dia)
                val fechaCorta = String.format(Locale.US, "%02d/%02d/%04d", dia, mes, anio)

                onFechaConfirmada(dia, mes, anio, msLima, fechaIso, fechaCorta)
                onDismissRequest()
            },
            onIrAHoy = {
                val calLima = Calendar.getInstance(zonaLima()).apply {
                    clear()
                    set(anioHoy, mesHoy - 1, diaHoy, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val msLima = calLima.timeInMillis
                val fechaIso = String.format(Locale.US, "%04d-%02d-%02d", anioHoy, mesHoy, diaHoy)
                val fechaCorta = String.format(Locale.US, "%02d/%02d/%04d", diaHoy, mesHoy, anioHoy)

                onFechaConfirmada(diaHoy, mesHoy, anioHoy, msLima, fechaIso, fechaCorta)
                onDismissRequest()
            }
        )
    }
}

/**
 * Disparador de botón de filtro por fecha para Punto de Ventas (compatibilidad).
 */
@Composable
fun BotonFiltroFechaVentasPadre(
    texto: String,
    esFiltrado: Boolean,
    habilitado: Boolean = true,
    onClick: () -> Unit,
    onLimpiar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = habilitado,
        color = if (esFiltrado) Color(0xFF0284C7).copy(alpha = 0.12f) else FDColors.InputBackground,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (esFiltrado) Color(0xFF0284C7) else FDColors.Border.copy(alpha = 0.4f)
        ),
        modifier = modifier.height(42.dp).bounceClick()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarMonth,
                contentDescription = null,
                tint = if (esFiltrado) Color(0xFF0284C7) else FDColors.TextSecondary,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = texto,
                style = FDType.Label.copy(
                    fontSize = 12.sp,
                    fontWeight = if (esFiltrado) FontWeight.Black else FontWeight.SemiBold
                ),
                color = if (esFiltrado) Color(0xFF0284C7) else FDColors.TextSecondary
            )
            if (esFiltrado && onLimpiar != null && habilitado) {
                IconButton(
                    onClick = onLimpiar,
                    modifier = Modifier.size(22.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Quitar filtro de fecha",
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
