package com.app.administradorfarmadon.inventario.compartido.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Remove
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarMonth
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorMesFlotanteApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.Calendar
import compose.icons.feathericons.ChevronDown
import java.util.Calendar

/**
 * Controles compartidos del workspace de lotes:
 * - StepperCantidad: [ − ] [ N ] [ + ] en lugar de escribir a mano.
 * - SelectorVencimiento: selector de MES/AÑO con el formato estándar MM/AAAA.
 */

/**
 * Muestra la cantidad exacta con sus decimales, sin recortar nada.
 *
 * Redondea a dos decimales para limpiar el ruido del cálculo y quita los
 * ceros sobrantes: 3.0 se ve "3" y 2.50 se ve "2.5".
 *
 * @param cantidad Cantidad a mostrar.
 * @return Texto exacto listo para la persona.
 */
internal fun formatearCantidadDecimal(cantidad: Double): String {
    if (!cantidad.isFinite()) return "0"
    val redondeada = kotlin.math.round(cantidad * 100.0) / 100.0
    if (redondeada == kotlin.math.floor(redondeada)) return redondeada.toLong().toString()
    return String.format(java.util.Locale.US, "%.2f", redondeada).trimEnd('0').trimEnd('.')
}

/**
 * Aplica un paso del stepper (+/-) respetando el mínimo y el máximo.
 *
 * @param actual Cantidad actual.
 * @param paso Salto por toque (1 conserva fracciones como 2.5 -> 1.5).
 * @param subir Verdadero para sumar, falso para restar.
 * @param minimo Cantidad mínima permitida.
 * @param techo Cantidad máxima permitida.
 * @return Nueva cantidad dentro de los límites.
 */
internal fun aplicarPasoCantidad(
    actual: Double,
    paso: Double,
    subir: Boolean,
    minimo: Double,
    techo: Double
): Double {
    val limite = techo.coerceAtLeast(minimo)
    val base = actual.coerceIn(minimo, limite)
    val siguiente = if (subir) base + paso else base - paso
    return siguiente.coerceIn(minimo, limite)
}

/**
 * Cantidad mínima que acepta el stepper decimal.
 *
 * Normalmente 1; si lo disponible no llega a 1 (ej. 0.5), el mínimo es lo
 * disponible para no bloquear el lote fraccionado.
 *
 * @param maxPermitido Lo máximo que se puede mover.
 * @return Mínimo operativo del stepper.
 */
internal fun minimoStepperDecimal(maxPermitido: Double): Double =
    if (maxPermitido < 1.0) maxPermitido.coerceAtLeast(0.01) else 1.0

/**
 * Stepper de cantidad con decimales: [ − ] [ N ] [ + ].
 *
 * Acepta fracciones (2.5 opera 2.5) y conserva la fracción al sumar o restar
 * de a 1. Dueño único del diseño del stepper.
 *
 * @param cantidad Cantidad actual (puede traer decimales).
 * @param onCantidadChange Avisa la nueva cantidad exacta.
 * @param minimo Cantidad mínima permitida.
 * @param maximo Cantidad máxima permitida.
 * @param paso Salto por toque.
 * @param unidad Presentación (caja, und) o vacío.
 * @param modifier Modificador externo.
 */
@Composable
internal fun StepperCantidadDecimal(
    cantidad: Double,
    onCantidadChange: (Double) -> Unit,
    minimo: Double = 1.0,
    maximo: Double = Double.MAX_VALUE,
    paso: Double = 1.0,
    unidad: String = "",
    producto: MoldeProductos? = null,
    modifier: Modifier = Modifier
) {
    val techo = maximo.coerceAtLeast(minimo)
    val actual = cantidad.coerceIn(minimo, techo)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BotonStepper(
            icono = Icons.Default.Remove,
            habilitado = actual > minimo,
            onClick = { onCantidadChange(aplicarPasoCantidad(actual, paso, false, minimo, techo)) }
        )
        Surface(
            color = FDColors.SurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, FDColors.BorderStrong),
            modifier = Modifier.weight(1f).heightIn(min = 52.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                val texto = formatearCantidadDecimal(actual)
                Text(
                    if (unidad.isBlank()) texto else "$texto $unidad",
                    style = FDType.Numeric.copy(fontSize = 22.sp, fontWeight = FontWeight.Black),
                    color = FDColors.TextPrimary
                )
                if (producto != null) {
                    Text(
                        text = FormatoCantidadInventario.formatear(actual, producto),
                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }
        BotonStepper(
            icono = Icons.Default.Add,
            habilitado = actual < techo,
            onClick = { onCantidadChange(aplicarPasoCantidad(actual, paso, true, minimo, techo)) }
        )
    }
}

/**
 * Stepper de cantidad en enteros.
 *
 * Mantiene la firma histórica y delega al [StepperCantidadDecimal] con paso 1,
 * para que todos los steppers se vean y se comporten igual.
 *
 * @param cantidad Cantidad actual entera.
 * @param onCantidadChange Avisa la nueva cantidad entera.
 * @param minimo Cantidad mínima permitida.
 * @param maximo Cantidad máxima permitida.
 * @param unidad Presentación (caja, und) o vacío.
 * @param modifier Modificador externo.
 */
@Composable
internal fun StepperCantidad(
    cantidad: Int,
    onCantidadChange: (Int) -> Unit,
    minimo: Int = 1,
    maximo: Int = Int.MAX_VALUE,
    unidad: String = "",
    modifier: Modifier = Modifier
) {
    StepperCantidadDecimal(
        cantidad = cantidad.toDouble(),
        onCantidadChange = { onCantidadChange(Math.round(it).toInt()) },
        minimo = minimo.toDouble(),
        maximo = maximo.toDouble(),
        paso = 1.0,
        unidad = unidad,
        modifier = modifier
    )
}

@Composable
private fun BotonStepper(icono: ImageVector, habilitado: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = habilitado,
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (habilitado) FDColors.BorderStrong else FDColors.Border.copy(alpha = 0.4f)),
        modifier = Modifier
            .size(52.dp)
            .bounceClick()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icono,
                null,
                tint = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.4f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Lee el mes (1-12) de un vencimiento "MM/AAAA".
 *
 * @param texto Vencimiento escrito o vacío.
 * @return Mes válido o nulo si falta o no es válido.
 */
internal fun parsearMesVencimiento(texto: String): Int? =
    texto.split("/").firstOrNull()?.toIntOrNull()?.takeIf { it in 1..12 }

/**
 * Lee el año de un vencimiento "MM/AAAA".
 *
 * @param texto Vencimiento escrito o vacío.
 * @return Año o nulo si falta o no es número.
 */
internal fun parsearAnioVencimiento(texto: String): Int? =
    texto.split("/").lastOrNull()?.toIntOrNull()

/**
 * Etiqueta del selector de mes: número o "Elige" si falta elegir.
 *
 * @param mes Mes elegido o nulo.
 * @return Texto para mostrar en el selector.
 */
internal fun etiquetaMesVencimiento(mes: Int?): String =
    mes?.let { "%02d".format(it) } ?: "Elige"

/**
 * Etiqueta del selector de año: número o "Elige" si falta elegir.
 *
 * @param anio Año elegido o nulo.
 * @return Texto para mostrar en el selector.
 */
internal fun etiquetaAnioVencimiento(anio: Int?): String =
    anio?.toString() ?: "Elige"

/**
 * Arma el vencimiento "MM/AAAA" solo cuando mes y año están elegidos.
 *
 * @param mes Mes elegido o nulo.
 * @param anio Año elegido o nulo.
 * @return Vencimiento listo o nulo si falta elegir algo.
 */
internal fun armarVencimientoSiCompleto(mes: Int?, anio: Int?): String? =
    if (mes != null && anio != null) FechaVencimientoHelper.formatear(mes, anio) else null

/**
 * Selector de fecha de vencimiento unificado estilo Apple HIG (R25).
 *
 * Fuente Única de Verdad (SSOT) para toda la selección de fechas en el módulo de Inventario.
 * Diseño minimalista, cómodo y directo para personas de cualquier edad:
 * 1. Campo táctil elegante (46dp, radio 10dp) con formato estándar "MM / AAAA" y badge en vivo.
 * 2. Al tocarlo, abre un diálogo limpio con navegador de año (‹ Año ›) y 12 botones claros de mes.
 * 3. Tocar el mes deseado confirma la fecha y cierra el diálogo en 1 solo toque.
 *
 * @param vencimiento Fecha en formato "MM/AAAA" o vacía.
 * @param onVencimientoChange Callback al seleccionar la fecha completa.
 * @param label Etiqueta superior del campo (opcional).
 * @param modifier Modificador externo.
 * @param abrirAlAparecer true para abrir el selector una sola vez al
 * aparecer en pantalla; por defecto false conserva el comportamiento normal.
 */
@Composable
internal fun SelectorVencimientoPadre(
    vencimiento: String,
    onVencimientoChange: (String) -> Unit,
    label: String? = null,
    modifier: Modifier = Modifier,
    abrirAlAparecer: Boolean = false
) {
    var mostrarModal by remember { mutableStateOf(false) }

    // La corrección de vencimiento abre el calendario en el mismo toque en que
    // la persona pide cambiar la fecha; fuera de ese caso no se abre solo.
    LaunchedEffect(abrirAlAparecer) {
        if (abrirAlAparecer) mostrarModal = true
    }

    val ahora = remember { Calendar.getInstance(ZonaComercial.horaria()) }
    val anioActual = ahora.get(Calendar.YEAR)
    val mesActual = ahora.get(Calendar.MONTH) + 1

    val mesGuardado = remember(vencimiento) { parsearMesVencimiento(vencimiento) }
    val anioGuardado = remember(vencimiento) { parsearAnioVencimiento(vencimiento) }

    var anioSeleccionado by remember(vencimiento, mostrarModal) {
        mutableStateOf(anioGuardado ?: anioActual)
    }

    val diasRestantes = remember(vencimiento) {
        if (vencimiento.isNotBlank()) FechaVencimientoHelper.diasHastaVencer(vencimiento) else null
    }

    val estadoVencimiento = remember(diasRestantes, vencimiento) {
        when {
            vencimiento.isBlank() -> null
            diasRestantes == null || diasRestantes < 0 -> "Vencido"
            diasRestantes <= 180 -> "Por vencer"
            else -> "Vigente"
        }
    }

    // El color vive solo en el punto de estado (7.dp); el texto va neutro.
    val colorEstado = when (estadoVencimiento) {
        "Vencido" -> EstiloApple.rojo
        "Por vencer" -> EstiloApple.ambar
        "Vigente" -> EstiloApple.verde
        else -> Color.Transparent
    }

    val nombresMeses = remember {
        listOf(
            "Ene", "Feb", "Mar", "Abr",
            "May", "Jun", "Jul", "Ago",
            "Sep", "Oct", "Nov", "Dic"
        )
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
        }

        // El calendario se ancla al campo (popover de iPadOS): aparece justo
        // debajo del campo y el resto de la pantalla sigue a la vista.
        Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = EstiloApple.fondoPista,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.separador),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { mostrarModal = true }
                .bounceClick()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Icon(
                        imageVector = FeatherIcons.Calendar,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = if (vencimiento.isNotBlank()) vencimiento else "MM / AAAA",
                        style = if (vencimiento.isNotBlank()) {
                            EstiloApple.cuerpo.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            EstiloApple.cuerpo.copy(fontSize = 17.sp)
                        },
                        color = if (vencimiento.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false
                    )
                }

                if (estadoVencimiento != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(colorEstado, CircleShape)
                        )
                        Text(
                            text = estadoVencimiento,
                            style = FDType.Caption.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextSecondary
                        )
                    }
                } else {
                    Icon(
                        imageVector = FeatherIcons.ChevronDown,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        if (mostrarModal) {
            // Flotante de verdad (iPadOS): centrado bajo el campo, con aire
            // alrededor y sombra suave para despegarse de la hoja de atrás.
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(x = 0, y = with(LocalDensity.current) { 60.dp.roundToPx() }),
                onDismissRequest = { mostrarModal = false },
                properties = PopupProperties(
                    focusable = true,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true
                )
            ) {
                SelectorMesFlotanteApple(
                    anioInicial = anioSeleccionado,
                    mesInicial = mesGuardado ?: mesActual,
                    permitirMesesPasados = false,
                    permitirMesesFuturos = true,
                    anioMinimo = anioActual,
                    anioMaximo = anioActual + 15,
                    onMesSeleccionado = { anio, mes ->
                        val nueva = FechaVencimientoHelper.formatear(mes, anio)
                        onVencimientoChange(nueva)
                        mostrarModal = false
                    }
                )
            }
        }
        }
    }
}

/**
 * Selector de MES/AÑO estándar con el formato MM/AAAA (R25).
 *
 * Delega al [SelectorVencimientoPadre] unificado para garantizar una sola
 * experiencia y fuente de verdad en todo el sistema.
 *
 * @param vencimiento Fecha actual "MM/AAAA" o vacía.
 * @param onVencimientoChange Avisa la fecha completa elegida.
 * @param label Título del campo.
 * @param modifier Modificador externo.
 */
@Composable
internal fun SelectorVencimiento(
    vencimiento: String,
    onVencimientoChange: (String) -> Unit,
    label: String = "Vencimiento",
    modifier: Modifier = Modifier
) {
    SelectorVencimientoPadre(
        vencimiento = vencimiento,
        onVencimientoChange = onVencimientoChange,
        label = label,
        modifier = modifier
    )
}
