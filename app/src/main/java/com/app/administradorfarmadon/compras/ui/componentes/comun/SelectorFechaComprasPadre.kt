package com.app.administradorfarmadon.compras.ui.componentes.comun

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.logica.ANIO_MINIMO_HISTORIAL
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CalendarioFlotanteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorMesFlotanteApple
import java.util.Calendar
import java.util.Locale

/**
 * Parsea una fecha en formato "dd/MM/yyyy" o "dd/MM/yy" o "yyyy-MM-dd" extrayendo (día, mes, año).
 */
internal fun parsearDiaMesAnio(texto: String): Triple<Int, Int, Int>? {
    val t = texto.trim()
    if (t.isBlank()) return null
    return try {
        when {
            t.contains("/") -> {
                val partes = t.split("/")
                if (partes.size >= 3) {
                    val dia = partes[0].toIntOrNull() ?: return null
                    val mes = partes[1].toIntOrNull() ?: return null
                    val anioRaw = partes[2].toIntOrNull() ?: return null
                    val anio = if (anioRaw < 100) 2000 + anioRaw else anioRaw
                    if (mes in 1..12 && dia in 1..31) Triple(dia, mes, anio) else null
                } else null
            }
            t.contains("-") -> {
                val partes = t.split("-")
                if (partes.size >= 3) {
                    if (partes[0].length == 4) {
                        val anio = partes[0].toIntOrNull() ?: return null
                        val mes = partes[1].toIntOrNull() ?: return null
                        val dia = partes[2].toIntOrNull() ?: return null
                        if (mes in 1..12 && dia in 1..31) Triple(dia, mes, anio) else null
                    } else {
                        val dia = partes[0].toIntOrNull() ?: return null
                        val mes = partes[1].toIntOrNull() ?: return null
                        val anioRaw = partes[2].toIntOrNull() ?: return null
                        val anio = if (anioRaw < 100) 2000 + anioRaw else anioRaw
                        if (mes in 1..12 && dia in 1..31) Triple(dia, mes, anio) else null
                    }
                } else null
            }
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

/**
 * Selector de mes y año flotante (iPadOS) para los filtros por periodo.
 *
 * Antes ocupaba toda la pantalla con un diálogo modal; ahora es una tarjeta
 * flotante que se cierra tocando fuera, sin apagar el contenido de detrás.
 *
 * @param anioInicial Año visible al abrir.
 * @param mesInicial Mes visible al abrir (1..12).
 * @param titulo Título del selector (opcional).
 * @param subtitulo Texto de ayuda (opcional).
 * @param permitirMesesPasados true si se puede elegir hacia atrás.
 * @param permitirMesesFuturos true si se puede elegir hacia adelante.
 * @param anioMinimo Año más antiguo permitido.
 * @param anioMaximo Año más nuevo permitido.
 * @param mostrarBotonMesActual true si se ofrece el atajo "Este mes".
 * @param onMesSeleccionado Aviso con el mes tocado (año, mes).
 * @param onDismissRequest Cierre del selector.
 */
@Composable
fun DialogoMesAnioComprasPadre(
    anioInicial: Int,
    mesInicial: Int,
    titulo: String = "Seleccionar mes",
    subtitulo: String? = "Toca un mes para continuar",
    permitirMesesPasados: Boolean = true,
    permitirMesesFuturos: Boolean = true,
    anioMinimo: Int? = null,
    anioMaximo: Int? = null,
    mostrarBotonMesActual: Boolean = false,
    onMesSeleccionado: (anio: Int, mes: Int) -> Unit,
    onDismissRequest: () -> Unit
) {
    val calHoy = remember {
        Calendar.getInstance(ZonaComercial.horaria()).apply {
            timeInMillis = HoraServidor.ahoraMs()
        }
    }
    val anioHoy = calHoy.get(Calendar.YEAR)
    val mesHoy = calHoy.get(Calendar.MONTH) + 1

    val minAnio = anioMinimo ?: if (!permitirMesesPasados) anioHoy else (anioHoy - 5).coerceAtLeast(ANIO_MINIMO_HISTORIAL)
    val maxAnio = anioMaximo ?: if (!permitirMesesFuturos) anioHoy else (anioHoy + 15)

    Popup(
        alignment = Alignment.Center,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        SelectorMesFlotanteApple(
            anioInicial = anioInicial,
            mesInicial = mesInicial,
            permitirMesesPasados = permitirMesesPasados,
            permitirMesesFuturos = permitirMesesFuturos,
            anioMinimo = minAnio,
            anioMaximo = maxAnio,
            onMesSeleccionado = { anio, mes ->
                onMesSeleccionado(anio, mes)
                onDismissRequest()
            },
            onIrAHoy = if (mostrarBotonMesActual) {
                {
                    onMesSeleccionado(anioHoy, mesHoy)
                    onDismissRequest()
                }
            } else null
        )
    }
}

/**
 * Popover anclado de selección de mes y año (estilo iPadOS / macOS).
 *
 * Se ancla directamente al control disparador (botón o campo) usando [DropdownMenu] transparente,
 * emergiendo desde donde se presiona sin diálogo modal centrado en pantalla.
 *
 * @param expandido Si el popover está desplegado.
 * @param onDismissRequest Cierre del popover al tocar fuera o presionar atrás.
 * @param anioInicial Año visible al abrir.
 * @param mesInicial Mes visible al abrir (1..12).
 * @param permitirMesesPasados true si se puede elegir hacia atrás.
 * @param permitirMesesFuturos true si se puede elegir hacia adelante (false para historiales).
 * @param anioMinimo Año más antiguo permitido.
 * @param anioMaximo Año más nuevo permitido.
 * @param mostrarBotonMesActual true si se ofrece el atajo "Este mes".
 * @param onMesSeleccionado Notificación con (año, mes 1..12) al elegir.
 */
@Composable
fun PopoverMesComprasPadre(
    expandido: Boolean,
    onDismissRequest: () -> Unit,
    anioInicial: Int,
    mesInicial: Int,
    permitirMesesPasados: Boolean = true,
    permitirMesesFuturos: Boolean = false,
    anioMinimo: Int? = null,
    anioMaximo: Int? = null,
    mostrarBotonMesActual: Boolean = false,
    onMesSeleccionado: (anio: Int, mes: Int) -> Unit
) {
    val calHoy = remember {
        Calendar.getInstance(ZonaComercial.horaria()).apply {
            timeInMillis = HoraServidor.ahoraMs()
        }
    }
    val anioHoy = calHoy.get(Calendar.YEAR)
    val mesHoy = calHoy.get(Calendar.MONTH) + 1

    val minAnio = anioMinimo ?: if (!permitirMesesPasados) anioHoy else (anioHoy - 5).coerceAtLeast(ANIO_MINIMO_HISTORIAL)
    val maxAnio = anioMaximo ?: if (!permitirMesesFuturos) anioHoy else (anioHoy + 15)

    DropdownMenu(
        expanded = expandido,
        onDismissRequest = onDismissRequest,
        containerColor = Color.Transparent,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        border = null,
        modifier = Modifier.background(Color.Transparent)
    ) {
        SelectorMesFlotanteApple(
            anioInicial = anioInicial,
            mesInicial = mesInicial,
            permitirMesesPasados = permitirMesesPasados,
            permitirMesesFuturos = permitirMesesFuturos,
            anioMinimo = minAnio,
            anioMaximo = maxAnio,
            onMesSeleccionado = { anio, mes ->
                onMesSeleccionado(anio, mes)
                onDismissRequest()
            },
            onIrAHoy = if (mostrarBotonMesActual) {
                {
                    onMesSeleccionado(anioHoy, mesHoy)
                    onDismissRequest()
                }
            } else null
        )
    }
}

/**
 * Selector de fecha completo flotante (iPadOS).
 *
 * Antes era un diálogo de pantalla completa; ahora es una tarjeta flotante
 * anclada sobre el contenido, como el calendario de iPadOS: un solo toque
 * elige el día y cierra.
 *
 * @param fechaActual Fecha seleccionada en "dd/MM/yyyy" (opcional).
 * @param titulo Título del selector (opcional).
 * @param subtitulo Texto de ayuda (opcional).
 * @param soloPasadasOHoy true si solo se permiten días hasta hoy.
 * @param soloFuturasOHoy true si solo se permiten días desde hoy.
 * @param fechaMinima Fecha mínima permitida en "dd/MM/yyyy" (opcional).
 * @param onFechaSeleccionada Aviso con la fecha elegida en "dd/MM/yyyy".
 * @param onDismissRequest Cierre del selector.
 */
@Composable
fun DialogoFechaCompletaComprasPadre(
    fechaActual: String? = null,
    titulo: String = "Seleccionar fecha",
    subtitulo: String? = null,
    soloPasadasOHoy: Boolean = false,
    soloFuturasOHoy: Boolean = false,
    fechaMinima: String? = null,
    onFechaSeleccionada: (String) -> Unit,
    onDismissRequest: () -> Unit
) {
    val calHoy = remember {
        Calendar.getInstance(ZonaComercial.horaria()).apply {
            timeInMillis = HoraServidor.ahoraMs()
        }
    }
    val diaHoy = calHoy.get(Calendar.DAY_OF_MONTH)
    val mesHoy = calHoy.get(Calendar.MONTH) + 1
    val anioHoy = calHoy.get(Calendar.YEAR)

    val fechaInicialParsed = remember(fechaActual) { fechaActual?.let { parsearDiaMesAnio(it) } }
    val fechaMinimaParsed = remember(fechaMinima) { fechaMinima?.let { parsearDiaMesAnio(it) } }

    val diaInicial = fechaInicialParsed?.first ?: diaHoy
    val mesInicial = fechaInicialParsed?.second ?: mesHoy
    val anioInicial = fechaInicialParsed?.third ?: anioHoy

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
            diaInicial = diaInicial,
            mesInicial = mesInicial,
            anioInicial = anioInicial,
            soloPasadasOHoy = soloPasadasOHoy,
            soloFuturasOHoy = soloFuturasOHoy,
            fechaMinima = fechaMinimaParsed,
            onDiaSeleccionado = { dia, mes, anio ->
                val fechaFinal = String.format(Locale.US, "%02d/%02d/%04d", dia, mes, anio)
                onFechaSeleccionada(fechaFinal)
                onDismissRequest()
            },
            onIrAHoy = {
                val fechaFinal = String.format(Locale.US, "%02d/%02d/%04d", diaHoy, mesHoy, anioHoy)
                onFechaSeleccionada(fechaFinal)
                onDismissRequest()
            }
        )
    }
}

/**
 * Campo de fecha de compras con el aspecto "inset" de iOS.
 *
 * Es el disparador del calendario flotante: al tocarlo se abre la tarjeta
 * del calendario encima, sin Dialogue y sinCoverage de pantalla.
 *
 * @param valor Fecha actual en "dd/MM/yyyy".
 * @param etiqueta Nombre del campo.
 * @param pista Texto de ayuda cuando está vacío.
 * @param habilitado Si el campo admite interacción.
 * @param esError Si el campo está en error.
 * @param mensajeError Causa del error.
 * @param mensajeAyuda Texto secundario descriptivo.
 * @param onClick Acción al tocar el campo (abre el calendario flotante).
 * @param onLimpiar Callback opcional para limpiar el campo en 1 toque.
 * @param modifier Modificador externo.
 */
@Composable
fun CampoSelectorFechaPadre(
    valor: String,
    etiqueta: String,
    pista: String = "dd/mm/aaaa",
    habilitado: Boolean = true,
    esError: Boolean = false,
    mensajeError: String? = null,
    mensajeAyuda: String? = null,
    onClick: () -> Unit,
    onLimpiar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (etiqueta.isNotBlank()) {
            Text(
                text = etiqueta,
                style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = if (esError) FDColors.Error else FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            color = EstiloApple.fondoCampo,
            shape = RoundedCornerShape(EstiloApple.radioCampo),
            border = BorderStroke(
                1.dp,
                when {
                    esError -> FDColors.Error
                    valor.isNotBlank() -> EstiloApple.acento.copy(alpha = 0.45f)
                    else -> androidx.compose.ui.graphics.Color.Transparent
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(EstiloApple.radioCampo))
                .clickable(enabled = habilitado) { onClick() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = if (valor.isNotBlank()) EstiloApple.acento else FDColors.TextTertiary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (valor.isNotBlank()) valor else pista,
                        style = if (valor.isNotBlank()) {
                            EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold)
                        } else {
                            EstiloApple.cuerpo.copy()
                        },
                        color = if (valor.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onLimpiar != null && valor.isNotBlank() && habilitado) {
                        IconButton(
                            onClick = onLimpiar,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Limpiar fecha",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (mensajeError != null && esError) {
            Text(
                text = mensajeError,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                color = FDColors.Error,
                modifier = Modifier.padding(start = 4.dp)
            )
        } else if (mensajeAyuda != null) {
            Text(
                text = mensajeAyuda,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextTertiary,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}
