// Modificación de Fecha de Vencimiento Física de Lote (Estilo Apple Inset Grouped)
package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.ui.SelectorVencimientoPadre
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle

/**
 * Motivos simples y legibles para corregir el vencimiento de un lote.
 *
 * Son tres opciones cerradas a propósito: evitan texto libre y dejan el
 * Kardex con una razón clara y comparable entre correcciones.
 */
private val motivosCorreccionVencimiento = listOf(
    "Verificación en empaque",
    "Error de digitación",
    "Corrección de proveedor"
)

/**
 * Modificación de Fecha de Vencimiento Física de Lote (Estilo Apple Inset Grouped).
 *
 * Flujo en pasos, sin mostrar trabajo que todavía no toca:
 * 1. La tarjeta abre mostrando solo la fecha registrada y la invitación
 *    "¿Deseas cambiar la fecha?" con la pastilla "Cambiar fecha".
 * 2. Al tocarla aparece el selector de mes/año y se abre en el mismo toque.
 * 3. Solo cuando la persona elige una fecha distinta y válida se muestra
 *    "Nueva fecha" junto al selector y aparece el motivo obligatorio.
 * 4. "Revisar cambio" se habilita con fecha nueva válida y motivo elegido;
 *    abre un diálogo conciso y nada se guarda hasta confirmar.
 *
 * Las validaciones se conservan: no fechas pasadas, no más de 5 años y no la
 * misma fecha registrada.
 *
 * @param vencimientoActual Fecha original guardada en el lote.
 * @param editando Indicador de edición activa.
 * @param procesando Indicador de guardado en servidor.
 * @param error Mensaje de error devuelto por la operación si fallase.
 * @param onIniciarEdicion Callback para abrir modo edición.
 * @param onCancelar Callback para cerrar modo edición.
 * @param onConfirmar Callback de guardado atómico con nueva fecha y motivo.
 * @param numeroLote Identificador del lote para contexto visual.
 * @param onSolicitarScroll Aviso para que el contenedor acerque la tarjeta
 *   cuando crece y no obligue a la persona a buscar el botón.
 * @param modifier Modificador opcional.
 */
@Composable
internal fun TarjetaGestionVencimiento(
    vencimientoActual: String,
    editando: Boolean,
    procesando: Boolean,
    error: String?,
    onIniciarEdicion: () -> Unit,
    onCancelar: () -> Unit,
    onConfirmar: (nuevaFecha: String, motivo: String) -> Unit,
    numeroLote: String = "",
    onSolicitarScroll: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // La fecha nueva nace vacía: la fecha actual no se premarca como si ya
    // hubiera un cambio, y el selector arranca en el mes en curso.
    var fechaArmada by remember(vencimientoActual) { mutableStateOf("") }
    var eligiendoFecha by remember(vencimientoActual) { mutableStateOf(false) }
    var motivoSeleccionado by remember(vencimientoActual) { mutableStateOf("") }
    // La fecha no se guarda con un toque: primero se revisa el cambio exacto.
    var confirmandoCambio by remember(vencimientoActual) { mutableStateOf(false) }

    val fechaActualNormalizada = remember(vencimientoActual) {
        FechaVencimientoHelper.normalizar(vencimientoActual) ?: vencimientoActual
    }

    val esMismaFecha = remember(fechaArmada, fechaActualNormalizada) {
        fechaArmada.equals(fechaActualNormalizada, ignoreCase = true)
    }

    val validacionFecha = remember(fechaArmada, vencimientoActual) {
        FechaVencimientoHelper.validarFechaVencimientoCorreccion(
            fechaNuevaRaw = fechaArmada,
            fechaActualRaw = vencimientoActual,
            ahoraMs = HoraServidor.ahoraMs()
        )
    }

    val hayFechaNuevaValida = fechaArmada.isNotBlank() &&
        !esMismaFecha &&
        validacionFecha.isSuccess

    val puedeRevisar = hayFechaNuevaValida &&
        motivoSeleccionado.isNotBlank() &&
        !procesando

    // Cada vez que la tarjeta crece, el contenedor la acerca para que el
    // selector y el botón de revisión no queden fuera de la vista.
    LaunchedEffect(eligiendoFecha) {
        if (eligiendoFecha) onSolicitarScroll()
    }
    LaunchedEffect(hayFechaNuevaValida) {
        if (hayFechaNuevaValida) onSolicitarScroll()
    }

    val mensajeValidacion = when {
        !eligiendoFecha || fechaArmada.isBlank() -> null
        esMismaFecha -> "Elige una fecha distinta a la registrada."
        validacionFecha.isFailure -> mensajeFechaInvalida(validacionFecha)
        else -> null
    }

    // Plana a propósito: esta tarjeta vive siempre dentro del panel
    // “Vencimiento y trazabilidad” de la ficha, así que no lleva borde ni
    // radio propios. Una sola superficie con su título alineado al del panel.
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(0.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // ── Cabecera: título y lote en filas propias, sin pelear por el ancho ──
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Modificar vencimiento",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                if (numeroLote.isNotBlank()) {
                    Text(
                        text = "Lote $numeroLote",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            color = FDColors.TextSecondary,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }

            // ── Contenido plano sobre el panel (sin caja dentro de caja) ──
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Fila 1: Fecha registrada actual, grande y sin truncar.
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Fecha registrada",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary
                        )
                        val diasVtoActual = FechaVencimientoHelper.diasHastaVencer(vencimientoActual)
                        val hintVto = when {
                            diasVtoActual == null -> "Sin fecha legible"
                            diasVtoActual < 0 -> "Vencido hace ${-diasVtoActual} días"
                            diasVtoActual == 0 -> "Vence hoy"
                            diasVtoActual <= 30 -> "Vence en $diasVtoActual días"
                            else -> "Vence en ${diasVtoActual / 30} meses"
                        }
                        Text(
                            text = vencimientoActual.ifBlank { "Sin fecha" },
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = hintVto,
                            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                            color = if (diasVtoActual != null && diasVtoActual < 0) {
                                FDColors.Error
                            } else {
                                FDColors.TextSecondary
                            }
                        )
                    }

                    HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)

                    if (!eligiendoFecha) {
                        // Fila 2: Invitación. Sin "Nueva fecha" ni motivos todavía.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "¿Deseas cambiar la fecha?",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = FDColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            BotonPastilla(
                                texto = "Cambiar fecha",
                                onClick = {
                                    eligiendoFecha = true
                                    onIniciarEdicion()
                                },
                                principal = true,
                                habilitado = !procesando
                            )
                        }
                    } else {
                        // Fila 2: Selector de mes/año. Se abre en el mismo toque
                        // en que la persona pidió cambiar la fecha.
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (hayFechaNuevaValida) "Nueva fecha" else "Elige mes y año",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary
                            )

                            SelectorVencimientoPadre(
                                vencimiento = fechaArmada,
                                onVencimientoChange = { fechaArmada = it },
                                modifier = Modifier.fillMaxWidth(),
                                abrirAlAparecer = true
                            )
                        }

                        // Fila 3: Motivo obligatorio. Solo aparece con una fecha
                        // nueva, distinta y válida.
                        if (hayFechaNuevaValida) {
                            HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Motivo de corrección",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FDColors.TextPrimary
                                    )
                                )

                                // Lista agrupada iOS: filas planas sobre la
                                // tarjeta, separadas por líneas de pelo. Sin
                                // cajas por motivo y sin azul en el texto: el
                                // color vive solo en el radio elegido.
                                motivosCorreccionVencimiento.forEachIndexed { indice, motivo ->
                                    val activo = motivo == motivoSeleccionado
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !procesando) {
                                                motivoSeleccionado = motivo
                                            }
                                            .padding(vertical = 15.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .border(
                                                    width = 1.6.dp,
                                                    color = if (activo) {
                                                        EstiloApple.acento
                                                    } else {
                                                        EstiloApple.separador
                                                    },
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (activo) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(EstiloApple.acento)
                                                )
                                            }
                                        }
                                        Text(
                                            text = motivo,
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 15.5.sp,
                                                fontWeight = if (activo) {
                                                    FontWeight.SemiBold
                                                } else {
                                                    FontWeight.Normal
                                                }
                                            ),
                                            color = FDColors.TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (indice < motivosCorreccionVencimiento.lastIndex) {
                                        HorizontalDivider(
                                            color = EstiloApple.separador,
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(start = 36.dp)
                                        )
                                    }
                                }

                                if (motivoSeleccionado.isBlank()) {
                                    Text(
                                        text = "Elige un motivo para continuar.",
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

            // Validación corta de la fecha elegida o error del servidor.
            if (mensajeValidacion != null) {
                Text(
                    text = mensajeValidacion,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.Error),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            } else if (error != null) {
                Text(
                    text = error,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.Error),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // ── Acciones de Cierre Apple ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onCancelar,
                    enabled = !procesando
                ) {
                    Text(
                        text = "Cancelar",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            color = FDColors.TextSecondary
                        )
                    )
                }

                if (eligiendoFecha) {
                    Spacer(Modifier.width(8.dp))

                    BotonPastilla(
                        texto = if (procesando) "Guardando…" else "Revisar cambio",
                        onClick = { confirmandoCambio = true },
                        principal = true,
                        habilitado = puedeRevisar,
                        cargando = procesando
                    )
                }
            }
        }
    }

    if (confirmandoCambio && hayFechaNuevaValida && motivoSeleccionado.isNotBlank()) {
        DialogoConfirmarVencimiento(
            vencimientoActual = fechaActualNormalizada,
            vencimientoNuevo = fechaArmada,
            motivo = motivoSeleccionado,
            procesando = procesando,
            onCancelar = { confirmandoCambio = false },
            onConfirmar = {
                confirmandoCambio = false
                onConfirmar(fechaArmada, motivoSeleccionado)
            }
        )
    }
}

/**
 * Diálogo de confirmación del cambio de vencimiento, estilo Apple.
 *
 * Es una sola pieza concisa: icono, pregunta, la transición exacta de fechas,
 * el motivo y la nota de Kardex. La acción principal es "Confirmar cambio" y
 * "Cancelar" queda como texto discreto. Si se cancela, no se guarda nada.
 *
 * @param vencimientoActual Fecha registrada antes del cambio.
 * @param vencimientoNuevo Fecha elegida por la persona.
 * @param motivo Motivo obligatorio elegido.
 * @param procesando true si otra operación del lote ya está en curso.
 * @param onCancelar Aviso al cerrar sin guardar.
 * @param onConfirmar Aviso al confirmar el cambio.
 */
@Composable
private fun DialogoConfirmarVencimiento(
    vencimientoActual: String,
    vencimientoNuevo: String,
    motivo: String,
    procesando: Boolean,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit
) {
    Dialog(
        onDismissRequest = onCancelar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.separador),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = EstiloApple.ambar.copy(alpha = 0.12f),
                    shape = CircleShape,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = FeatherIcons.AlertTriangle,
                            contentDescription = null,
                            tint = EstiloApple.ambar,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Text(
                    text = "¿Cambiar vencimiento?",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "${vencimientoActual.ifBlank { "Sin fecha" }} → $vencimientoNuevo",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Motivo: $motivo",
                    style = EstiloApple.cuerpoPequeno,
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Quedará registrado en el Kardex.",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = EstiloApple.textoMuted,
                    textAlign = TextAlign.Center
                )

                BotonPastilla(
                    texto = "Confirmar cambio",
                    onClick = onConfirmar,
                    principal = true,
                    habilitado = !procesando,
                    modifier = Modifier.fillMaxWidth()
                )

                TextButton(onClick = onCancelar) {
                    Text(
                        text = "Cancelar",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }
    }
}

/**
 * Convierte el fallo técnico de validación en una frase corta y clara.
 *
 * @param resultado Resultado fallido de la validación de fecha.
 * @return Mensaje humano listo para mostrar en la tarjeta.
 */
private fun mensajeFechaInvalida(resultado: Result<String>): String {
    val causa = resultado.exceptionOrNull()?.message.orEmpty()
    return when {
        causa.contains("ya vencida", ignoreCase = true) ->
            "Fecha vencida. Elige este mes o uno posterior."
        causa.contains("5 años", ignoreCase = true) ->
            "La fecha no puede superar 5 años."
        causa.contains("ya es la que tiene", ignoreCase = true) ->
            "Elige una fecha distinta a la registrada."
        else -> "Elige un mes y año válidos."
    }
}
