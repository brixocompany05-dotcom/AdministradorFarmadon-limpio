package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.puedeVolverDuranteOperacion

/**
 * Marco flotante único de las tareas de stock (entrada y salida).
 *
 * Reúne en un solo lugar lo que ambas pantallas comparten para que no existan
 * dos versiones distintas del mismo panel (R25):
 * - diálogo real de iPadOS que atenúa toda la ventana y conserva la ficha
 *   detrás como contexto,
 * - cabecera con icono, título y producto,
 * - cuerpo desplazable con el ancho de lectura controlado,
 * - una sola acción principal que dice exactamente lo que va a pasar,
 * - confirmación antes de descartar trabajo escrito,
 * - estado de éxito dentro del panel, sin pantallas intermedias.
 *
 * @param titulo Título de la tarea ("Ingresar stock" / "Sacar stock").
 * @param subtitulo Producto y existencia real que se está operando.
 * @param icono Icono de la cabecera.
 * @param colorIcono Color del icono y de su fondo suave.
 * @param procesando Verdadero mientras hay un guardado en vuelo.
 * @param exito Verdadero cuando la nube ya confirmó la operación.
 * @param tituloExito Titular del estado de éxito.
 * @param detalleExito Explicación breve del estado de éxito.
 * @param hayCambiosPendientes Verdadero si hay datos escritos sin guardar.
 * @param tituloDescarte Titular de la confirmación de descarte.
 * @param mensajeDescarte Explicación de lo que se perdería.
 * @param etiquetaAccion Texto exacto del botón principal.
 * @param habilitadoAccion Verdadero si la operación puede guardarse.
 * @param accion Acción principal.
 * @param onCerrar Cierre real del panel.
 * @param contenido Cuerpo propio de cada tarea.
 */
@Composable
internal fun MarcoPanelStock(
    titulo: String,
    subtitulo: String,
    icono: ImageVector,
    colorIcono: Color,
    procesando: Boolean,
    exito: Boolean,
    tituloExito: String,
    detalleExito: String,
    hayCambiosPendientes: Boolean,
    tituloDescarte: String,
    mensajeDescarte: String,
    etiquetaAccion: String,
    habilitadoAccion: Boolean,
    accion: () -> Unit,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier,
    embebido: Boolean = false,
    resumen: (@Composable () -> Unit)? = null,
    contenido: @Composable ColumnScope.() -> Unit
) {
    var pedirConfirmacion by remember { mutableStateOf(false) }

    /**
     * Cierra el panel sin perder trabajo escrito: si hay algo capturado o
     * escrito, primero se pregunta; si no, sale directo.
     */
    val cerrar: () -> Unit = {
        when {
            !puedeVolverDuranteOperacion(procesando, exito) -> Unit
            hayCambiosPendientes -> pedirConfirmacion = true
            else -> onCerrar()
        }
    }

    // El éxito se muestra en el mismo panel y luego vuelve a la ficha. La
    // persona ve qué quedó guardado antes de que el panel desaparezca. Si la
    // nube limpia `exito` antes de que termine la pausa, el panel se cierra
    // igual: nunca queda abierto un formulario ya guardado.
    var exitoConfirmado by remember { mutableStateOf(false) }
    LaunchedEffect(exito) {
        if (exito) {
            exitoConfirmado = true
            kotlinx.coroutines.delay(1200)
            exitoConfirmado = false
            onCerrar()
        } else if (exitoConfirmado && !procesando) {
            exitoConfirmado = false
            onCerrar()
        }
    }

    /**
     * Contenido del panel sin depender del diálogo. En modo embebido se dibuja
     * dentro del inspector del lote: la misma pantalla de trabajo, sin tapar la
     * tabla ni la ficha, y la cabecera la pone el inspector con su botón volver.
     */
    val cuerpoPanel: @Composable () -> Unit = {
        // Misma hoja Apple que Inventario: radio 16 + pelo fino, sin sombra dura.
        Surface(
            modifier = if (embebido) {
                modifier.fillMaxSize()
            } else {
                modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth(0.94f)
                    .heightIn(max = 740.dp)
            },
            shape = if (embebido) RoundedCornerShape(0.dp) else RoundedCornerShape(EstiloApple.radioTarjeta),
            color = EstiloApple.fondoTarjeta,
            border = if (embebido) null else BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 0.dp
        ) {
            Box {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (embebido) Modifier.fillMaxHeight() else Modifier)
                ) {
                    if (!embebido) {
                        CabeceraPanelStock(
                            titulo = titulo,
                            subtitulo = subtitulo,
                            icono = icono,
                            colorIcono = colorIcono,
                            procesando = procesando || exito,
                            onCerrar = cerrar
                        )

                        SeparadorFino()
                    } else {
                        CabeceraEmbebidaPanelStock(
                            titulo = titulo,
                            subtitulo = subtitulo,
                            procesando = procesando || exito,
                            onVolver = cerrar
                        )

                        SeparadorFino()
                    }

                    // El lienzo abraza el contenido (sin estirar a 740dp): así
                    // no queda un vacío pálido bajo un ingreso corto. En
                    // inspector embebido sigue llenando su alto.
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = embebido)
                            .then(if (embebido) Modifier else Modifier.heightIn(max = 540.dp))
                            .fillMaxWidth()
                            .background(EstiloApple.fondoAgrupado)
                            .verticalScroll(rememberScrollState())
                            .padding(
                                horizontal = if (embebido) 16.dp else 24.dp,
                                vertical = if (embebido) 14.dp else 18.dp
                            ),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (embebido) 12.dp else 16.dp)
                        ) {
                            contenido()
                        }
                    }

                    if (resumen != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (embebido) 16.dp else 24.dp,
                                    vertical = 10.dp
                                ),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 860.dp)
                                    .fillMaxWidth()
                            ) {
                                resumen()
                            }
                        }
                    }

                    SeparadorFino()

                    PiePanelStock(
                        etiquetaAccion = etiquetaAccion,
                        habilitado = habilitadoAccion && !procesando && !exito,
                        procesando = procesando,
                        onAccion = accion,
                        compacto = embebido
                    )
                }

                if (exito) {
                    EstadoExitoPanelStock(
                        titulo = tituloExito,
                        detalle = detalleExito
                    )
                }
            }
        }
    }

    if (embebido) {
        cuerpoPanel()
    } else {
        Dialog(
            onDismissRequest = { cerrar() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnClickOutside = false
            )
        ) {
            ContenedorVentanaConTecladoViora {
                cuerpoPanel()
            }
        }
    }

    if (pedirConfirmacion) {
        DialogoAccionApple(
            icono = Icons.Outlined.RemoveCircleOutline,
            colorIcono = EstiloApple.ambar,
            titulo = tituloDescarte,
            mensaje = mensajeDescarte,
            onCerrar = { pedirConfirmacion = false },
            textoPrincipal = "Seguir editando",
            onPrincipal = { pedirConfirmacion = false },
            textoSecundario = "Descartar y salir",
            onSecundario = {
                pedirConfirmacion = false
                onCerrar()
            },
            colorSecundario = EstiloApple.rojo
        )
    }
}

/**
 * Cabecera compacta cuando el panel vive dentro del inspector del lote.
 *
 * Un solo botón para volver; el cierre real pasa por la misma guardia de
 * descarte, así que lo escrito nunca se pierde por accidente.
 */
@Composable
internal fun CabeceraEmbebidaPanelStock(
    titulo: String,
    subtitulo: String,
    procesando: Boolean,
    onVolver: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .clickable(enabled = !procesando) { onVolver() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver al lote",
                tint = EstiloApple.acento,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
            Text(
                text = subtitulo,
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Cabecera del panel: icono, tarea, producto y cierre.
 */
@Composable
private fun CabeceraPanelStock(
    titulo: String,
    subtitulo: String,
    icono: ImageVector,
    colorIcono: Color,
    procesando: Boolean,
    onCerrar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 14.dp, top = 18.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colorIcono.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = colorIcono,
                modifier = Modifier.size(21.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = EstiloApple.tituloSeccion.copy(fontSize = 20.sp),
                color = FDColors.TextPrimary
            )
            Text(
                text = subtitulo,
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .clickable(enabled = !procesando) { onCerrar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Cerrar",
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Pie fijo: cancelar discreto y una sola acción principal.
 */
@Composable
private fun PiePanelStock(
    etiquetaAccion: String,
    habilitado: Boolean,
    procesando: Boolean,
    onAccion: () -> Unit,
    compacto: Boolean = false
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (compacto) 16.dp else 22.dp,
                vertical = if (compacto) 12.dp else 14.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        BotonPastilla(
            texto = if (procesando) "Guardando…" else etiquetaAccion,
            onClick = onAccion,
            principal = true,
            habilitado = habilitado,
            cargando = false,
            modifier = Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
        )
    }
}

/**
 * Estado de éxito dentro del panel: confirma qué quedó guardado y no deja
 * tocar nada hasta volver a la ficha.
 */
@Composable
private fun EstadoExitoPanelStock(titulo: String, detalle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoTarjeta.copy(alpha = 0.98f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = EstiloApple.verde,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = titulo,
                style = EstiloApple.tituloSeccion.copy(fontSize = 20.sp),
                color = FDColors.TextPrimary
            )
            Text(
                text = detalle,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}
