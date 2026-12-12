package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.compartido.ui.teclado.EstadoTextoSincronizado
import com.app.administradorfarmadon.compartido.escaneo.ProtectorCampoEscanerHid
import com.app.administradorfarmadon.compartido.escaneo.ReglasEscanerHid
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.*
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import com.app.administradorfarmadon.compartido.ui.texto.TextoAutoAjustable
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.ui.componentes.comun.DialogoMesAnioComprasPadre
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Piezas compartidas del panel de recepción de mercadería: el selector de mes y
 * año del vencimiento, la fila de resumen de liquidación y las celdas de trazabilidad Apple.
 */

@Composable
fun SelectorMesAnioVencimiento(
    valorActual: String,
    onFechaSeleccionada: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val calHoy = Calendar.getInstance(ZonaComercial.horaria())
    val anioHoy = calHoy.get(Calendar.YEAR)
    val mesHoy = calHoy.get(Calendar.MONTH) + 1

    val partes = valorActual.split("/")
    val mesInit = partes.firstOrNull()?.toIntOrNull()?.coerceIn(1, 12) ?: mesHoy
    val anioRaw = partes.getOrNull(1)?.toIntOrNull()
    val anioInit = if (anioRaw != null && anioRaw < 100) 2000 + anioRaw else anioRaw ?: (anioHoy + 1)

    DialogoMesAnioComprasPadre(
        anioInicial = anioInit,
        mesInicial = mesInit,
        titulo = "Vencimiento del lote",
        subtitulo = "Elige año y mes de expiración",
        permitirMesesPasados = false,
        permitirMesesFuturos = true,
        mostrarBotonMesActual = false,
        onMesSeleccionado = { anio, mes ->
            val formateada = String.format(Locale.US, "%02d/%d", mes, anio)
            onFechaSeleccionada(formateada)
        },
        onDismissRequest = onDismiss
    )
}

/**
 * Celda limpia de edición directa (R31 §2) para trazabilidad (Lote, Costo, Bonificación).
 *
 * Superficie sutil `EstiloApple.fondoPista` sin bordes pesados. Solo pinta contorno
 * rojo cuando existe un error real de lote o costo. Al recibir el foco notifica a la
 * fila contenedora para que el usuario siempre vea iluminado a qué producto pertenece
 * el lote que está escaneando o digitando.
 *
 * @param etiqueta Texto corto descriptivo (ej: LOTE, COSTO, BONIF).
 * @param valor Contenido del campo.
 * @param onValorCambio Notificación de cambio de texto.
 * @param placeholder Texto de sugerencia cuando está vacío.
 * @param teclado Configuración del teclado virtual.
 * @param alineacion Alineación del texto.
 * @param habilitado Si el campo admite edición.
 * @param alerta Si debe destacarse por inconsistencia o dato faltante.
 * @param onEnfocado Callback opcional invocado cuando el campo recibe el foco.
 * @param modifier Modificador de layout.
 */
@Composable
fun CeldaTrazabilidadApple(
    etiqueta: String,
    valor: String,
    onValorCambio: (String) -> Unit,
    placeholder: String = "",
    nota: String = "",
    teclado: KeyboardType = KeyboardType.Text,
    alineacion: TextAlign = TextAlign.Start,
    habilitado: Boolean = true,
    alerta: Boolean = false,
    onEnfocado: (() -> Unit)? = null,
    campoTactilId: String? = null,
    modoTecladoTactil: ModoTecladoViora = ModoTecladoViora.ALFANUMERICO,
    alSiguienteTactil: (() -> Unit)? = null,
    accionDerecha: (@Composable () -> Unit)? = null,
    /** Protege el campo frente a la pistola: la ráfaga no ensucia lo digitado. */
    protegerEscaner: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fondo = if (alerta) {
        EstiloApple.rojo.copy(alpha = 0.08f)
    } else {
        EstiloApple.fondoPista
    }

    Column(
        modifier = modifier.visibleSobreTeclado(68.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = etiqueta.uppercase(),
            style = EstiloApple.auxiliar.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            ),
            color = if (alerta) EstiloApple.rojo else FDColors.TextTertiary,
            maxLines = 1
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(fondo)
                .then(
                    if (alerta) {
                        Modifier.border(
                            1.dp,
                            EstiloApple.rojo.copy(alpha = 0.45f),
                            RoundedCornerShape(11.dp)
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val estadoValor = rememberTextoSincronizado(valor, onValorCambio)
            val protectorEscaner = remember { ProtectorCampoEscanerHid() }
            val alcanceEscaner = rememberCoroutineScope()
            BasicTextFieldAutoAjustable(
                value = estadoValor.value,
                onValueChange = { estadoValor.onValueChange(it) },
                enabled = habilitado,
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (campoTactilId != null) {
                            Modifier.vioraKeyboard(
                                idCampo = campoTactilId,
                                etiqueta = etiqueta,
                                valorActual = estadoValor.value.text,
                                modo = modoTecladoTactil,
                                habilitado = habilitado,
                                placeholder = placeholder,
                                alCambiarValor = { estadoValor.onTextoDirecto(it) },
                                alSiguiente = alSiguienteTactil
                            )
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (protegerEscaner) {
                            Modifier.onPreviewKeyEvent { evento ->
                                manejarTeclaCeldaEscaner(
                                    evento = evento,
                                    estadoValor = estadoValor,
                                    protector = protectorEscaner,
                                    alcance = alcanceEscaner
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            onEnfocado?.invoke()
                        }
                    },
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary,
                    textAlign = alineacion
                ),
                cursorBrush = SolidColor(EstiloApple.acento),
                keyboardOptions = KeyboardOptions(
                    keyboardType = teclado,
                    imeAction = ImeAction.Next,
                    autoCorrectEnabled = false
                ),
                decorationBox = { campo ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = if (alineacion == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart
                    ) {
                        if (valor.isEmpty() && placeholder.isNotBlank()) {
                            Text(
                                text = placeholder,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    textAlign = alineacion
                                ),
                                color = FDColors.TextTertiary.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        campo()
                    }
                }
            )
            accionDerecha?.invoke()
        }
        if (nota.isNotBlank()) {
            Text(
                text = nota,
                style = EstiloApple.auxiliar.copy(fontSize = 9.5.sp),
                color = FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


/**
 * Decide qué hacer con una tecla que llega a una celda de trazabilidad.
 *
 * La pistola de códigos dispara sus caracteres pegados: si el campo los acepta,
 * ensucia el lote y el Enter final termina disparando la acción del campo. Con
 * este protector la ráfaga se consume y el campo vuelve a su valor anterior;
 * la escritura humana sigue exactamente igual.
 */
private fun manejarTeclaCeldaEscaner(
    evento: KeyEvent,
    estadoValor: EstadoTextoSincronizado,
    protector: ProtectorCampoEscanerHid,
    alcance: CoroutineScope
): Boolean {
    if (evento.type != KeyEventType.KeyDown) return false
    val unicode = evento.nativeKeyEvent.unicodeChar
    if (unicode == 0) return false
    val caracter = unicode.toChar()
    if (!ReglasEscanerHid.esCaracterDeCodigo(caracter)) return false
    val ahora = SystemClock.uptimeMillis()
    return when (val decision = protector.caracter(caracter, ahora, estadoValor.value.text)) {
        is ProtectorCampoEscanerHid.Decision.Retener -> {
            alcance.launch {
                delay(ReglasEscanerHid.VENTANA_LIBERACION_MS)
                val devuelto = protector.expirar(SystemClock.uptimeMillis())
                if (devuelto is ProtectorCampoEscanerHid.Decision.TextoHumano) {
                    estadoValor.onTextoDirecto(devuelto.texto)
                }
            }
            true
        }
        is ProtectorCampoEscanerHid.Decision.Rafaga -> {
            estadoValor.onTextoDirecto(decision.valorBase)
            true
        }
        is ProtectorCampoEscanerHid.Decision.TextoHumano -> {
            estadoValor.onTextoDirecto(decision.texto)
            true
        }
        ProtectorCampoEscanerHid.Decision.DejarPasar -> false
    }
}
/**
 * Celda táctil de vencimiento (MM/AAAA) bajo el estándar R31.
 */
@Composable
fun CeldaTrazabilidadSelectorApple(
    etiqueta: String,
    valor: String,
    onClick: () -> Unit,
    placeholder: String = "MM/AAAA",
    habilitado: Boolean = true,
    alerta: Boolean = false,
    accionDerecha: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fondo = if (alerta) {
        EstiloApple.rojo.copy(alpha = 0.08f)
    } else {
        EstiloApple.fondoPista
    }

    Column(
        modifier = modifier.visibleSobreTeclado(68.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = etiqueta.uppercase(),
            style = EstiloApple.auxiliar.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            ),
            color = if (alerta) EstiloApple.rojo else FDColors.TextTertiary,
            maxLines = 1
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(fondo)
                .then(
                    if (alerta) {
                        Modifier.border(
                            1.dp,
                            EstiloApple.rojo.copy(alpha = 0.45f),
                            RoundedCornerShape(11.dp)
                        )
                    } else {
                        Modifier
                    }
                )
                .clickable(enabled = habilitado, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            TextoAutoAjustable(
                text = valor.ifBlank { placeholder },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = if (valor.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.7f)
                ),
                modifier = Modifier.weight(1f)
            )
            if (accionDerecha != null) {
                accionDerecha()
            } else {
                Icon(
                    imageVector = FeatherIcons.ChevronDown,
                    contentDescription = null,
                    tint = FDColors.TextTertiary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Fila de resumen clave-valor para métricas y totales dentro del panel de liquidación y recepción.
 */
@Composable
fun FilaResumenIndustrial(etiqueta: String, valor: String) {
    val colores = TokensFarmadon.colores
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(etiqueta, style = TokensFarmadon.tipografia.cuerpoPequeno, color = colores.textoSecundario)
        Text(valor, style = TokensFarmadon.tipografia.etiqueta.copy(fontWeight = FontWeight.Black), color = colores.textoPrincipal)
    }
}

/**
 * Micro-botón táctil dentro de una celda de trazabilidad (ej. autogenerar lote o +2 años).
 */
@Composable
fun MicroBotonCeldaApple(
    texto: String? = null,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .heightIn(min = 22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(EstiloApple.fondoTarjeta)
            .toqueApple(enabled = habilitado, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        if (icono != null) {
            Icon(
                imageVector = icono,
                contentDescription = texto,
                tint = if (habilitado) EstiloApple.acento else FDColors.TextTertiary,
                modifier = Modifier.size(13.dp)
            )
        } else if (!texto.isNullOrBlank()) {
            Text(
                text = texto,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (habilitado) EstiloApple.acento else FDColors.TextTertiary,
                maxLines = 1
            )
        }
    }
}

/**
 * Cápsula táctil de bonificación (`−  +N  +`) para ajustar unidades regaladas en 1 toque.
 */
@Composable
fun StepperBonificacionApple(
    valor: String,
    habilitado: Boolean,
    onCambio: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cant = valor.toIntOrNull() ?: 0
    Column(
        modifier = modifier.visibleSobreTeclado(68.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "BONIFICACIÓN",
            style = EstiloApple.auxiliar.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            ),
            color = FDColors.TextTertiary,
            maxLines = 1
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(EstiloApple.fondoPista)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MicroBotonCeldaApple(
                texto = "−",
                habilitado = habilitado && cant > 0,
                onClick = { onCambio((cant - 1).coerceAtLeast(0).toString()) }
            )
            Text(
                text = "+$cant",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextPrimary,
                maxLines = 1
            )
            MicroBotonCeldaApple(
                texto = "+",
                habilitado = habilitado,
                onClick = { onCambio((cant + 1).toString()) }
            )
        }
    }
}
