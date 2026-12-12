package com.app.administradorfarmadon.ventas.nuevaventa.receta.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.delay
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.Calendar
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.FileText
import compose.icons.feathericons.Folder
import compose.icons.feathericons.X
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CalendarioFlotanteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DatosRecetaMedica
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.receta.logica.CamposFormularioReceta
import com.app.administradorfarmadon.ventas.nuevaventa.receta.logica.EstadoFormularioReceta
import com.app.administradorfarmadon.ventas.nuevaventa.receta.logica.construirDatosReceta
import com.app.administradorfarmadon.ventas.nuevaventa.receta.logica.evaluarEstadoFormularioReceta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pantalla completa de verificación de receta médica en el POS (aprobada con BRIXO).
 *
 * Es la ÚNICA puerta de verificación: aparece al tocar Cobrar cuando la venta
 * lleva productos que piden receta, y nunca al presionar el ítem del carrito.
 *
 * Estructura (mockup aprobado, sin pestañas):
 * - Cabecera: botón Volver circular (LIFO: salir no verifica ni asienta nada)
 *   y subtítulo con la cantidad de productos por verificar.
 * - Tarjeta de productos con receta en esta venta, en texto puro.
 * - Tarjeta del Libro Oficial (DIGEMID), OPCIONAL: número, fecha, médico,
 *   colegiatura, paciente, documento, custodia física y observaciones.
 * - Pie: nota de qué pasa si se confirma sin formulario + botón Confirmar.
 *
 * Regla de confirmación (matriz aprobada): formulario completo asienta en el
 * Libro; formulario vacío registra "verificación a la vista"; formulario a
 * medias avisa en ámbar y exige un segundo toque "Confirmar de todos modos",
 * que descarta lo escrito y registra verificación a la vista.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaVerificacionRecetaApple(
    itemsReceta: List<ItemVenta>,
    cliente: ClienteDeVenta,
    procesando: Boolean,
    onVolver: () -> Unit,
    onConfirmar: (datosReceta: DatosRecetaMedica?) -> Unit
) {
    val fechaHoy = remember {
        SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date())
    }

    // El paciente precarga al cliente asignado real; "Consumidor Final" no es
    // un paciente: se deja el campo en blanco para que lo llenen si quieren.
    val clienteNombreLimpio = remember(cliente) {
        val n = cliente.nombre.trim()
        if (n.equals("Consumidor Final", ignoreCase = true) || n.equals("Cliente General", ignoreCase = true)) "" else n
    }
    val clienteDocLimpio = remember(cliente) {
        if (cliente.tipoDocumento == "NINGUNO") "" else cliente.numeroDocumento.trim()
    }

    // Si la venta vino de una reanudación con datos previos, el formulario
    // nace con ellos (borrador precargado; nunca dato inventado).
    val datosPrevios = remember(itemsReceta) {
        itemsReceta.firstOrNull { it.datosReceta != null }?.datosReceta
    }

    var numeroReceta by remember { mutableStateOf(datosPrevios?.numeroReceta.orEmpty()) }
    var fechaReceta by remember { mutableStateOf(datosPrevios?.fechaReceta?.ifBlank { fechaHoy } ?: fechaHoy) }
    var medicoNombre by remember { mutableStateOf(datosPrevios?.medicoNombre.orEmpty()) }
    var medicoColegiatura by remember { mutableStateOf(datosPrevios?.medicoColegiatura.orEmpty()) }
    var pacienteNombre by remember {
        mutableStateOf(datosPrevios?.pacienteNombre?.ifBlank { clienteNombreLimpio } ?: clienteNombreLimpio)
    }
    var pacienteDocumento by remember {
        mutableStateOf(datosPrevios?.pacienteDocumento?.ifBlank { clienteDocLimpio } ?: clienteDocLimpio)
    }
    var esRetenida by remember { mutableStateOf(datosPrevios?.esRetenida ?: true) }
    var observaciones by remember { mutableStateOf(datosPrevios?.observaciones.orEmpty()) }
    var advertenciaArmada by remember { mutableStateOf(false) }

    // Cualquier edición desarma la advertencia: corregir vuelve al camino normal.
    val campos = CamposFormularioReceta(
        numeroReceta = numeroReceta,
        fechaReceta = fechaReceta,
        medicoNombre = medicoNombre,
        medicoColegiatura = medicoColegiatura,
        pacienteNombre = pacienteNombre,
        pacienteDocumento = pacienteDocumento,
        esRetenida = esRetenida,
        observaciones = observaciones
    )
    // Precarga de la pantalla: un campo que sigue igual a estos valores no
    // cuenta como "escrito" y no bloquea el camino rápido de un solo toque.
    val precarga = CamposFormularioReceta(
        fechaReceta = fechaHoy,
        pacienteNombre = clienteNombreLimpio,
        pacienteDocumento = clienteDocLimpio
    )
    val estadoForm = evaluarEstadoFormularioReceta(campos, precarga)
    val enAdvertencia = estadoForm == EstadoFormularioReceta.A_MEDIAS && advertenciaArmada
    val pendientes = itemsReceta.count { !it.recetaVerificada }

    ProveedorTecladoVioraSiFalta(despejarTeclado = true) {
        val tecladoViora = LocalVioraKeyboardController.current
        val tecladoVioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
        val focusManagerReceta = LocalFocusManager.current
        val tecladoVisible = (tecladoViora?.visible == true && tecladoVioraHabilitado) || WindowInsets.isImeVisible
        val focusNumReceta = remember { FocusRequester() }
        val focusMedico = remember { FocusRequester() }
        val focusPaciente = remember { FocusRequester() }

        BackHandler(enabled = true) {
            when {
                tecladoViora?.visible == true && tecladoVioraHabilitado -> {
                    tecladoViora.cerrar()
                    focusManagerReceta.clearFocus(force = true)
                }
                !procesando -> onVolver()
            }
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            // La tarjeta nunca desborda: su alto máximo es el espacio libre
            // real (el contenedor ya descuenta el teclado abierto).
            val altoTarjeta = (maxHeight - 32.dp).coerceAtLeast(340.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 16.dp, bottom = 16.dp),
                contentAlignment = Alignment.Center
            ) {
            // Scrim: el POS queda detrás, atenuado; la receta se llena encima
            // en segundos sin salir del cobro (nada de pantalla completa).
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.22f))
                    .clickable(enabled = false) {}
            )
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .heightIn(max = altoTarjeta)
                    .padding(horizontal = 20.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp)
                    ) {
                    // Cabecera compacta: insignia + títulos + cerrar (volver al cobro)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(EstiloApple.fondoPista),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.FileText,
                                contentDescription = null,
                                tint = EstiloApple.textoSecundario,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Receta médica",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                text = "$pendientes ${if (pendientes == 1) "producto" else "productos"} requieren verificación del químico.",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.5.sp,
                                    color = EstiloApple.textoSecundario
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onVolver, enabled = !procesando) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Volver al cobro",
                                tint = EstiloApple.textoSecundario,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    }
                    // Solo rueda el cuerpo: cabecera y pie quedan fijos.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = (altoTarjeta - 190.dp).coerceAtLeast(200.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                    // Productos con receta de esta venta, en texto compacto.
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsReceta.forEachIndexed { indice, item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = item.nombreProducto,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EstiloApple.textoTitulo,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = item.presentacionNombre.ifBlank { item.empaque },
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 12.5.sp,
                                        color = EstiloApple.textoSecundario
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (item.recetaVerificada) {
                                    Icon(
                                        imageVector = FeatherIcons.Check,
                                        contentDescription = "Receta verificada",
                                        tint = EstiloApple.verde,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = "${item.cantidad} ${if (item.cantidad == 1) "unidad" else "unidades"}",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 12.5.sp,
                                        color = EstiloApple.textoSecundario,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                            if (indice < itemsReceta.lastIndex) {
                                HorizontalDivider(
                                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f),
                                    thickness = 0.5.dp
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f),
                        thickness = 0.5.dp
                    )

                    // Custodia física: interruptor Apple de un toque.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Se retiene",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                text = if (esRetenida) {
                                    "La original queda archivada en la farmacia"
                                } else {
                                    "El cliente se queda con la receta"
                                },
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.sp,
                                    color = EstiloApple.textoSecundario
                                )
                            )
                        }
                        Switch(
                            checked = esRetenida,
                            onCheckedChange = {
                                esRetenida = !esRetenida
                                advertenciaArmada = false
                            },
                            enabled = !procesando,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = EstiloApple.textoTitulo,
                                checkedThumbColor = EstiloApple.fondoTarjeta,
                                uncheckedTrackColor = EstiloApple.fondoPista,
                                uncheckedThumbColor = Color.White,
                                uncheckedBorderColor = EstiloApple.bordeTarjeta
                            )
                        )
                    }

                    // Solo lo básico que está en el papel y el sistema no sabe.
                    CampoTextoReceta(
                        etiqueta = "NÚMERO DE RECETA",
                        valor = numeroReceta,
                        placeholder = "Ej. R-001854",
                        modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                        focusRequester = focusNumReceta,
                        accionTeclado = ImeAction.Next,
                        alSiguiente = { runCatching { focusMedico.requestFocus() } },
                        modifier = Modifier.fillMaxWidth(),
                        alCambiar = { numeroReceta = it; advertenciaArmada = false }
                    )
                    CampoFechaReceta(
                        etiqueta = "FECHA DE LA RECETA",
                        valor = fechaReceta,
                        fechaHoy = fechaHoy,
                        modifier = Modifier.fillMaxWidth(),
                        alCambiar = { fechaReceta = it; advertenciaArmada = false }
                    )
                    CampoTextoReceta(
                        etiqueta = "NOMBRE DEL MÉDICO",
                        valor = medicoNombre,
                        placeholder = "Ej. Dra. Quiroz Ramos",
                        modo = ModoTecladoViora.ALFANUMERICO,
                        focusRequester = focusMedico,
                        accionTeclado = ImeAction.Next,
                        alSiguiente = { runCatching { focusPaciente.requestFocus() } },
                        modifier = Modifier.fillMaxWidth(),
                        alCambiar = { medicoNombre = it; advertenciaArmada = false }
                    )
                    CampoTextoReceta(
                        etiqueta = "NOMBRE DEL PACIENTE",
                        valor = pacienteNombre,
                        placeholder = "Ej. Juan Pérez Soto",
                        modo = ModoTecladoViora.ALFANUMERICO,
                        focusRequester = focusPaciente,
                        accionTeclado = ImeAction.Done,
                        alListo = {
                            tecladoViora?.cerrar()
                            focusManagerReceta.clearFocus(force = true)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        alCambiar = { pacienteNombre = it; advertenciaArmada = false }
                    )

                    if (enAdvertencia) {
                        AvisoFormularioAMedias()
                    }

                    }
                    // Pie compacto y fijo: la nota cede su espacio cuando el
                    // teclado está abierto; el botón siempre queda a la vista.
                    Row(
                        modifier = Modifier.padding(start = 22.dp, end = 22.dp, bottom = 22.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!tecladoVisible) {
                            Text(
                                text = when (estadoForm) {
                                    EstadoFormularioReceta.COMPLETO ->
                                        "Se asentará en el Libro Oficial DIGEMID."
                                    EstadoFormularioReceta.VACIO ->
                                        "Sin datos del Libro queda como verificación a la vista."
                                    EstadoFormularioReceta.A_MEDIAS ->
                                        "Faltan datos del Libro para asentar."
                                },
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = EstiloApple.textoSecundario
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        Button(
                            onClick = {
                                when (estadoForm) {
                                    EstadoFormularioReceta.COMPLETO -> onConfirmar(construirDatosReceta(campos))
                                    EstadoFormularioReceta.VACIO -> onConfirmar(null)
                                    EstadoFormularioReceta.A_MEDIAS -> {
                                        if (!advertenciaArmada) {
                                            advertenciaArmada = true
                                        } else {
                                            onConfirmar(null)
                                        }
                                    }
                                }
                            },
                            enabled = !procesando,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (enAdvertencia) EstiloApple.ambar else EstiloApple.acento,
                                contentColor = Color.White,
                                disabledContainerColor = EstiloApple.fondoPista,
                                disabledContentColor = EstiloApple.textoMuted
                            ),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Check,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    enAdvertencia -> "Confirmar de todos modos"
                                    estadoForm == EstadoFormularioReceta.COMPLETO -> "Registrar en el Libro"
                                    estadoForm == EstadoFormularioReceta.VACIO -> "Confirmar a la vista"
                                    else -> "Confirmar receta"
                                },
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        }
    }
}


/** Aviso ámbar del segundo toque cuando el formulario quedó a medias. */
@Composable
private fun AvisoFormularioAMedias() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.ambar.copy(alpha = 0.12f),
        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = FeatherIcons.AlertTriangle,
                contentDescription = null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Hay datos del Libro a medias. Si confirmas de nuevo, se registrará como " +
                    "verificación a la vista (sin asiento en el Libro) y se descartará lo escrito. " +
                    "Completa los campos o borra el formulario.",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = EstiloApple.textoTitulo
                )
            )
        }
    }
}

/**
 * Selector de fecha del Libro: campo Apple idéntico a los de texto, pero al
 * tocarlo abre el calendario flotante de la app (iPadOS). Un toque elige el
 * día (solo hoy o pasadas: una receta no puede ser futura) y cierra.
 */
@Composable
private fun CampoFechaReceta(
    etiqueta: String,
    valor: String,
    fechaHoy: String,
    modifier: Modifier = Modifier,
    alCambiar: (String) -> Unit
) {
    var mostrarCalendario by remember { mutableStateOf(false) }
    val (diaInit, mesInit, anioInit) = partesFechaCorta(valor)
        ?: partesFechaCorta(fechaHoy)
        ?: Triple(1, 1, 2000)

    Column(modifier = modifier) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                color = EstiloApple.textoSecundario
            )
        )
        Spacer(Modifier.height(4.dp))
        Box {
            Surface(
                onClick = { mostrarCalendario = true },
                shape = RoundedCornerShape(12.dp),
                color = EstiloApple.fondoPista,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.Calendar,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (valor == fechaHoy) "Hoy ($valor)" else valor.ifBlank { "Elegir fecha" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = EstiloApple.textoTitulo
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (mostrarCalendario) {
                val offsetY = with(LocalDensity.current) { 46.dp.roundToPx() }
                Popup(
                    alignment = Alignment.TopEnd,
                    offset = IntOffset(x = 0, y = offsetY),
                    onDismissRequest = { mostrarCalendario = false },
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
                        soloPasadasOHoy = true,
                        onDiaSeleccionado = { dia, mes, anio ->
                            alCambiar(String.format(Locale.US, "%02d/%02d/%04d", dia, mes, anio))
                            mostrarCalendario = false
                        },
                        onIrAHoy = {
                            alCambiar(fechaHoy)
                            mostrarCalendario = false
                        }
                    )
                }
            }
        }
    }
}

/** Parte "dd/MM/yyyy" en (día, mes, año); null si la fecha no es válida. */
private fun partesFechaCorta(fecha: String): Triple<Int, Int, Int>? {
    val partes = fecha.trim().split("/")
    if (partes.size != 3) return null
    val dia = partes[0].trim().toIntOrNull() ?: return null
    val mes = partes[1].trim().toIntOrNull() ?: return null
    val anio = partes[2].trim().toIntOrNull() ?: return null
    return if (mes in 1..12 && dia in 1..31 && anio in 1900..2200) Triple(dia, mes, anio) else null
}

/**
 * Campo de texto Apple del formulario: etiqueta arriba, caja redondeada con
 * foco sincronizado al teclado iPadOS cuando la tablet no tiene teclado físico.
 */
@Composable
private fun CampoTextoReceta(
    etiqueta: String,
    valor: String,
    placeholder: String,
    modo: ModoTecladoViora,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    accionTeclado: ImeAction = ImeAction.Next,
    alSiguiente: (() -> Unit)? = null,
    alListo: (() -> Unit)? = null,
    alCambiar: (String) -> Unit
) {
    // Al enfocarse, el campo (con su etiqueta) sube siempre visible sobre
    // el teclado: el teclado jamás tapa lo que se está escribiendo.
    val solicitanteVista = remember { BringIntoViewRequester() }
    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current
    var enfocado by remember { mutableStateOf(false) }
    LaunchedEffect(enfocado) {
        if (enfocado) {
            delay(60)
            runCatching { solicitanteVista.bringIntoView() }
        }
    }
    Column(
        modifier = modifier
            .visibleSobreTeclado(80.dp)
            .bringIntoViewRequester(solicitanteVista)
            .onFocusChanged { enfocado = it.isFocused }
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                color = EstiloApple.textoSecundario
            )
        )
        Spacer(Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoPista,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            BasicTextFieldAutoAjustable(
                value = valor,
                onValueChange = alCambiar,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = EstiloApple.textoTitulo
                ),
                cursorBrush = SolidColor(EstiloApple.acento),
                keyboardOptions = KeyboardOptions(imeAction = accionTeclado),
                keyboardActions = KeyboardActions(
                    onNext = { alSiguiente?.invoke() },
                    onDone = {
                        if (alListo != null) {
                            alListo()
                        } else {
                            controllerViora?.cerrar()
                            focusManager.clearFocus(force = true)
                        }
                    }
                ),
                decorationBox = { innerTextField ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (valor.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 14.sp,
                                        color = EstiloApple.textoMuted.copy(alpha = 0.5f)
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                        if (valor.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoTarjeta)
                                    .clickable { alCambiar("") },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.X,
                                    contentDescription = "Limpiar $etiqueta",
                                    tint = EstiloApple.textoMuted,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .vioraKeyboard(
                        idCampo = remember(etiqueta) { "receta_cobro_${etiqueta.hashCode()}" },
                        etiqueta = etiqueta,
                        valorActual = valor,
                        modo = modo,
                        placeholder = placeholder,
                        alSiguiente = alSiguiente,
                        alListo = alListo,
                        cerrarAlListo = accionTeclado == ImeAction.Done && alSiguiente == null,
                        alCambiarValor = alCambiar
                    )
            )
        }
    }
}
