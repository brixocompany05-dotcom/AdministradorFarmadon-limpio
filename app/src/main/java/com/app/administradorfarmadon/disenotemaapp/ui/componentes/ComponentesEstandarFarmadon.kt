package com.app.administradorfarmadon.disenotemaapp.ui.componentes

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.Locale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.aModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.OutlinedCajaTextoAutoAjustable
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado

/**
 *                                                                                
 * COMPONENTES ESTÁNDAR UNIVERSALES DE FARMADON (ENTERPRISE TABLET SAAS 2026)
 *                                                                                
 * Garantizan 100% de coherencia matemática, geométrica y cromática en toda la app:
 * - Mismas medidas y radios (10.dp en inputs/botones, 16.dp/18.dp en modales/cards).
 * - Mismas alturas (52.dp en inputs, 48.dp en botones principales).
 * - Mismos colores institucionales (Éxito, Alerta, Peligro, Neutral).
 * - Misma escala tipográfica sin variaciones arbitrarias.
 */

/**
 * Campo de texto Enterprise estandarizado con etiqueta superior, altura geométrica uniforme
 * y manejo coherente de teclados y estados.
 */
@Composable
fun FDCampoTexto(
    valor: String,
    onValorCambio: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    iconoInicio: ImageVector? = null,
    iconoInicioColor: Color? = null,
    iconoFin: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    habilitado: Boolean = true,
    esObligatorio: Boolean = false,
    textoAyuda: String? = null,
    textoError: String? = null
) {
    val colores = TokensFarmadon.colores

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Etiqueta Superior Externa
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (esObligatorio) "$etiqueta *" else etiqueta,
                style = TokensFarmadon.tipografia.etiqueta.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = if (textoError != null) colores.estadoPeligro else colores.textoSecundario
            )
        }

        // Input Box con Medidas Estandarizadas
        val estadoTexto = rememberTextoSincronizado(valor, onValorCambio)
        OutlinedCajaTextoAutoAjustable(
            value = estadoTexto.value,
            onValueChange = { estadoTexto.onValueChange(it) },
            placeholder = placeholder,
            iconoInicio = iconoInicio?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint = iconoInicioColor ?: if (valor.isNotBlank()) colores.botonPrimarioFondo else colores.textoTerciario,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            iconoFin = iconoFin,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = true,
            enabled = habilitado,
            textStyle = TokensFarmadon.tipografia.cuerpo.copy(color = colores.textoPrincipal),
            placeholderStyle = TokensFarmadon.tipografia.cuerpo.copy(fontSize = 13.5.sp),
            placeholderColor = colores.inputPlaceholder,
            cursorColor = colores.textoPrincipal,
            containerColor = colores.inputFondo,
            focusedBorderColor = if (textoError != null) colores.estadoPeligro else colores.bordeEnfoque,
            unfocusedBorderColor = if (textoError != null) colores.estadoPeligro else colores.inputBorde,
            shape = RoundedCornerShape(12.dp),
            minHeight = 48.dp,
            modifier = Modifier.fillMaxWidth(),
            campoModifier = Modifier.vioraKeyboard(
                idCampo = "fd_campo_${etiqueta.hashCode()}",
                etiqueta = etiqueta,
                valorActual = estadoTexto.value.text,
                modo = keyboardOptions.keyboardType.aModoTecladoViora(),
                habilitado = habilitado,
                placeholder = placeholder,
                alCambiarValor = { estadoTexto.onTextoDirecto(it) }
            )
        )

        // Texto de Error o de Ayuda
        if (textoError != null) {
            Text(
                text = textoError,
                style = TokensFarmadon.tipografia.etiqueta.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colores.estadoPeligro
            )
        } else if (textoAyuda != null) {
            Text(
                text = textoAyuda,
                style = TokensFarmadon.tipografia.etiqueta.copy(
                    fontSize = 10.sp,
                    lineHeight = 13.5.sp
                ),
                color = colores.textoTerciario
            )
        }
    }
}

/**
 * Botón Primario Enterprise con altura estándar (48.dp) y estados de carga y bloqueo.
 */
@Composable
fun FDBotonPrimario(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    cargando: Boolean = false,
    colorFondo: Color = TokensFarmadon.colores.botonPrimarioFondo,
    colorTexto: Color = TokensFarmadon.colores.botonPrimarioTexto
) {
    Button(
        onClick = onClick,
        enabled = habilitado && !cargando,
        colors = ButtonDefaults.buttonColors(
            containerColor = colorFondo,
            contentColor = colorTexto,
            disabledContainerColor = colorFondo.copy(alpha = 0.4f),
            disabledContentColor = colorTexto.copy(alpha = 0.6f)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.height(48.dp)
    ) {
        if (cargando) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = colorTexto,
                strokeWidth = 2.2.dp
            )
        } else {
            if (icono != null) {
                Icon(icono, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = texto,
                style = TokensFarmadon.tipografia.etiqueta.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp
                )
            )
        }
    }
}

/**
 * Botón Secundario / Cancelar con altura estándar (48.dp) y fondo SystemGray estilo iOS.
 */
@Composable
fun FDBotonSecundario(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true
) {
    val colores = TokensFarmadon.colores
    OutlinedButton(
        onClick = onClick,
        enabled = habilitado,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colores.botonSecundarioBorde),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colores.botonSecundarioFondo,
            contentColor = colores.botonSecundarioTexto,
            disabledContainerColor = colores.botonSecundarioFondo.copy(alpha = 0.4f),
            disabledContentColor = colores.botonSecundarioTexto.copy(alpha = 0.5f)
        ),
        modifier = modifier.height(48.dp)
    ) {
        if (icono != null) {
            Icon(icono, null, modifier = Modifier.size(18.dp), tint = colores.botonSecundarioTexto)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = texto,
            style = TokensFarmadon.tipografia.etiqueta.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.5.sp
            ),
            color = colores.botonSecundarioTexto
        )
    }
}

/**
 * Botón Terciario / Ghost Enterprise (iOS Style: sin fondo, solo texto o ícono tenue).
 */
@Composable
fun FDBotonTerciario(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true
) {
    val colores = TokensFarmadon.colores
    TextButton(
        onClick = onClick,
        enabled = habilitado,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = colores.botonGhostTexto,
            disabledContentColor = colores.botonGhostTexto.copy(alpha = 0.4f)
        ),
        modifier = modifier.height(44.dp)
    ) {
        if (icono != null) {
            Icon(icono, null, modifier = Modifier.size(18.dp), tint = colores.botonGhostTexto)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = texto,
            style = TokensFarmadon.tipografia.etiqueta.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.4.sp
            ),
            color = colores.botonGhostTexto
        )
    }
}

/**
 * Botón Destructivo Enterprise (iOS Style: carmesí para eliminar / cancelar pedido).
 */
@Composable
fun FDBotonDestructivo(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    cargando: Boolean = false
) {
    val colores = TokensFarmadon.colores
    Button(
        onClick = onClick,
        enabled = habilitado && !cargando,
        colors = ButtonDefaults.buttonColors(
            containerColor = colores.estadoPeligro.copy(alpha = 0.15f),
            contentColor = colores.estadoPeligro,
            disabledContainerColor = colores.estadoPeligro.copy(alpha = 0.05f),
            disabledContentColor = colores.estadoPeligro.copy(alpha = 0.4f)
        ),
        border = BorderStroke(1.dp, colores.estadoPeligro.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.height(48.dp)
    ) {
        if (cargando) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = colores.estadoPeligro,
                strokeWidth = 2.2.dp
            )
        } else {
            if (icono != null) {
                Icon(icono, null, modifier = Modifier.size(18.dp), tint = colores.estadoPeligro)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = texto,
                style = TokensFarmadon.tipografia.etiqueta.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp
                )
            )
        }
    }
}

/**
 * Contenedor Maestro para Diálogos y Modales en Tablet Horizontal.
 * Garantiza proporciones amplias (780dp - 920dp), borde y esquinas redondeadas uniformes.
 */
@Composable
fun FDDialogoContenedor(
    titulo: String,
    subtitulo: String,
    onDismiss: () -> Unit,
    iconoCabecera: ImageVector,
    modifier: Modifier = Modifier,
    anchoMaximo: Dp = 920.dp,
    bloqueado: Boolean = false,
    contenido: @Composable ColumnScope.() -> Unit
) {
    val colores = TokensFarmadon.colores

    Dialog(
        onDismissRequest = { if (!bloqueado) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // Velo de iOS: la app se intuye detrás, sin taparla de negro.
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.55f else 0.25f))
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = modifier
                    .widthIn(min = 560.dp, max = anchoMaximo)
                    .fillMaxWidth(0.95f)
                    .heightIn(min = 520.dp, max = 680.dp)
                    .fillMaxHeight(0.90f),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, if (FDColors.isDark) FDColors.BorderStrong else FDColors.Border),
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                        // Cabecera Estandarizada
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f).padding(end = 16.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(EstiloApple.acento),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = iconoCabecera,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = titulo,
                                        style = TokensFarmadon.tipografia.titulo1.copy(
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = colores.textoPrincipal,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = subtitulo,
                                        style = TokensFarmadon.tipografia.cuerpoPequeno.copy(fontSize = 13.sp),
                                        color = colores.textoSecundario,
                                        maxLines = 2
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(EstiloApple.fondoPista)
                                    .clickable(enabled = !bloqueado) { onDismiss() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = colores.textoSecundario,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = colores.divisor.copy(alpha = 0.5f))
                        Spacer(Modifier.height(16.dp))

                        // Contenido del Diálogo con altura flexible y garantizada.
                        // Column (y no Box): el contenido es un ColumnScope y dentro de
                        // un Box sus hijos se apilan unos sobre otros (el buscador se
                        // montaba encima del primer ítem de la lista).
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            // Se invoca SIN receiver explícito: así el contenido hereda
                            // el ColumnScope de esta columna y su weight(1f) reparte el
                            // alto sobrante, no el de la columna exterior.
                            contenido()
                        }
                    }
                }
            }
        }
        }
}

/**
 * Chip / Badge de Estado Institucional Unificado.
 */
enum class TipoEstadoFarmadon {
    EXITO,
    ALERTA,
    PELIGRO,
    NEUTRO
}

/**
 * Color de texto de un estado semántico (dueño único, F1).
 *
 * Lo usan el badge del sistema de diseño y las cápsulas de estilo iOS: así
 * "exito", "alerta", "peligro" y "neutro" significan lo mismo en toda la app.
 *
 * @param tipo Estado semántico.
 * @return Color con el que se pinta el texto del estado.
 */
@Composable
fun colorDeEstado(tipo: TipoEstadoFarmadon): Color = when (tipo) {
    TipoEstadoFarmadon.EXITO -> TokensFarmadon.colores.estadoExito
    TipoEstadoFarmadon.ALERTA -> TokensFarmadon.colores.estadoAlerta
    TipoEstadoFarmadon.PELIGRO -> TokensFarmadon.colores.estadoPeligro
    TipoEstadoFarmadon.NEUTRO -> TokensFarmadon.colores.estadoNeutral
}

@Composable
fun FDBadgeEstado(
    texto: String,
    tipo: TipoEstadoFarmadon,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null
) {
    val colores = TokensFarmadon.colores
    val (colorFondo, colorTexto) = when (tipo) {
        TipoEstadoFarmadon.EXITO -> colores.exitoSutil to colorDeEstado(tipo)
        TipoEstadoFarmadon.ALERTA -> colores.alertaSutil to colorDeEstado(tipo)
        TipoEstadoFarmadon.PELIGRO -> colores.peligroSutil to colorDeEstado(tipo)
        TipoEstadoFarmadon.NEUTRO -> colores.neutroSutil to colorDeEstado(tipo)
    }

    Surface(
        color = colorFondo,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, colorTexto.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icono != null) {
                Icon(icono, null, tint = colorTexto, modifier = Modifier.size(12.dp))
            }
            Text(
                text = texto,
                style = TokensFarmadon.tipografia.etiqueta.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colorTexto
            )
        }
    }
}
