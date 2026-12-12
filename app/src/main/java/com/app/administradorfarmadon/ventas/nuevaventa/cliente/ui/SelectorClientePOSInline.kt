package com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.OutlinedCajaTextoAutoAjustable
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.ResultadoDocUi
import kotlinx.coroutines.delay

/**
 * Selector de Comprobante y Cliente POS con Estilo Apple Inset Grouped.
 *
 * Incluye Segmented Control [ Boleta | Factura | Ticket simple ], entrada directa con
 * botón [ Consultar ], búsqueda automática (RENIEC / SUNAT) y tarjeta verificada de cliente.
 */
@Composable
fun SelectorClientePOSInline(
    cliente: ClienteDeVenta,
    documentoExigido: Boolean = false,
    consultando: Boolean,
    resultadoDoc: ResultadoDocUi?,
    esClienteRegistrado: Boolean = true,
    onConsultarDoc: (String) -> Unit,
    onAplicarResultado: (ResultadoDocUi.Encontrado) -> Unit,
    onLimpiarResultado: () -> Unit,
    onLimpiarCliente: () -> Unit,
    onAsignarManual: ((tipo: String, numero: String, nombre: String, direccion: String) -> Unit)? = null
) {
    val focusManager = LocalFocusManager.current
    val tecladoPos = LocalVioraKeyboardController.current
    val tecladoEnPantalla by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val docFocusRequester = remember { FocusRequester() }
    var docEnfocado by remember { mutableStateOf(false) }
    var inputDoc by remember { mutableStateOf(cliente.numeroDocumento) }
    var mostrarTecladoDoc by rememberSaveable { mutableStateOf(false) }
    var mostrarCampoDoc by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(tecladoEnPantalla) {
        if (!tecladoEnPantalla) {
            mostrarTecladoDoc = false
            if (tecladoPos?.sesionActiva?.idCampo == "pos_cliente_doc") {
                tecladoPos.cerrar()
            }
        }
    }
    LaunchedEffect(inputDoc) {
        tecladoPos?.sincronizarSiActivo("pos_cliente_doc", inputDoc)
    }
    val sesionDocActiva = (tecladoPos?.sesionActiva?.idCampo == "pos_cliente_doc" && tecladoEnPantalla) ||
        (mostrarTecladoDoc && tecladoEnPantalla) ||
        docEnfocado
    var advertenciaValidacion by remember { mutableStateOf<String?>(null) }
    var busquedaEnEspera by remember { mutableStateOf(false) }
    var mostrarDialogoManual by remember { mutableStateOf(false) }
    // En Boleta sin cliente ni obligación, el DNI nace colapsado (R33).
    var clienteExpandido by remember { mutableStateOf(documentoExigido) }

    val paisCli = try {
        com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso
    } catch (_: Exception) { "" }

    val esFacturaCli = com.app.administradorfarmadon.compartido.logica.ConfigNacional.tipoComprobanteVenta(
        cliente.tipoDocumento, cliente.numeroDocumento, paisCli
    ) == "FACTURA"

    // Modo activo: TICKET por defecto; al escribir 1-8 dígitos pasa a BOLETA y con 9-11 a FACTURA
    var modoComprobante by remember {
        mutableStateOf(
            when {
                cliente.numeroDocumento.isNotBlank() && esFacturaCli -> "FACTURA"
                cliente.numeroDocumento.isNotBlank() -> "BOLETA"
                documentoExigido -> "BOLETA"
                else -> "TICKET"
            }
        )
    }

    // Sincronizar modo si el cliente o el monto obligatorio cambia externamente
    LaunchedEffect(cliente.numeroDocumento, esFacturaCli, documentoExigido) {
        if (cliente.numeroDocumento.isNotBlank()) {
            modoComprobante = if (esFacturaCli) "FACTURA" else "BOLETA"
            mostrarTecladoDoc = false
            advertenciaValidacion = null
            busquedaEnEspera = false
        } else {
            val digitos = inputDoc.filter { it.isDigit() }
            modoComprobante = when {
                digitos.length > 8 -> "FACTURA"
                digitos.isNotEmpty() || documentoExigido -> "BOLETA"
                else -> "TICKET"
            }
        }
    }

    // Si el total pasa a exigir documento, el campo se revela solo (R33).
    LaunchedEffect(documentoExigido) {
        if (documentoExigido) {
            clienteExpandido = true
        }
    }

    // Sincronizar input si el cliente asignado cambia externamente
    LaunchedEffect(cliente.numeroDocumento) {
        if (inputDoc != cliente.numeroDocumento) {
            inputDoc = cliente.numeroDocumento
        }
    }

    // Auto-detección de comprobante al escribir y debounce automático (8 dígitos = Boleta/DNI, 11 = Factura/RUC).
    LaunchedEffect(inputDoc) {
        advertenciaValidacion = null
        val numLimpio = inputDoc.filter { it.isDigit() }.trim()
        modoComprobante = when {
            numLimpio.length > 8 -> "FACTURA"
            numLimpio.isNotEmpty() || documentoExigido -> "BOLETA"
            else -> "TICKET"
        }

        if (numLimpio == cliente.numeroDocumento && numLimpio.isNotBlank()) {
            busquedaEnEspera = false
            return@LaunchedEffect
        }

        val esConsultaLista = numLimpio.length == 8 || numLimpio.length == 11
        if (!esConsultaLista) {
            busquedaEnEspera = false
            if (resultadoDoc != null) {
                onLimpiarResultado()
            }
            return@LaunchedEffect
        }

        busquedaEnEspera = true
        delay(600L)
        busquedaEnEspera = false
        mostrarTecladoDoc = false
        onConsultarDoc(numLimpio)
    }

    // SECCION PLANA: una sola capa, separada por regla de pelo (R31)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
            // 1. Cabecera con badge auto-detectado (Ticket simple por defecto; Boleta con DNI; Factura con RUC)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Comprobante",
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp
                    ),
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val (etiquetaModo, colorModo) = when (modoComprobante) {
                    "FACTURA" -> "Factura · RUC" to EstiloApple.textoSecundario
                    "BOLETA" -> "Boleta · DNI" to EstiloApple.textoSecundario
                    else -> "Ticket simple · Sin doc." to EstiloApple.textoSecundario
                }
                Surface(
                    shape = CircleShape,
                    color = EstiloApple.fondoPista,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                ) {
                    Text(
                        text = etiquetaModo,
                        style = TextStyle(
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colorModo,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // 2. Contenido directo sin fricción: colapsado en Ticket simple salvo que pidan DNI/RUC o sea obligatorio
            val mostrarOpcionesDoc = mostrarCampoDoc ||
                documentoExigido ||
                cliente.numeroDocumento.isNotBlank() ||
                resultadoDoc != null ||
                consultando
            if (!mostrarOpcionesDoc) {
                // Texto plano informativo (sin caja de botón): solo el enlace
                // «+ DNI / RUC» es tocable; el resto no parece acción.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Venta rápida sin documento",
                        style = TextStyle(
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = EstiloApple.textoSecundario,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "+ DNI / RUC",
                        style = TextStyle(
                            fontFamily = InterPremium,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textDecoration = TextDecoration.Underline
                        ),
                        color = EstiloApple.acento,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clickable { mostrarCampoDoc = true }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    )
                }
            } else {
                when {
                    cliente.numeroDocumento.isNotBlank() -> {
                    TarjetaClienteConfirmadoApple(
                        cliente = cliente,
                        esFactura = esFacturaCli,
                        esClienteRegistrado = esClienteRegistrado,
                        onCambiarCliente = {
                            focusManager.clearFocus()
                            inputDoc = ""
                            modoComprobante = if (documentoExigido) "BOLETA" else "TICKET"
                            mostrarTecladoDoc = false
                            onLimpiarResultado()
                            onLimpiarCliente()
                        }
                    )
                }

                else -> {
                    val longitudEsperada = if (inputDoc.filter { it.isDigit() }.length > 8) 11 else 8
                    val nombreDoc = if (longitudEsperada == 11) "RUC" else "DNI"

                    val ejecutarConsultaManual: () -> Unit = {
                        val num = inputDoc.filter { it.isDigit() }.trim()
                        when {
                            num.isBlank() -> {
                                advertenciaValidacion = "Ingresa el número de $nombreDoc"
                            }
                            num.length < longitudEsperada -> {
                                advertenciaValidacion = "El $nombreDoc requiere $longitudEsperada dígitos (ingresaste ${num.length})"
                            }
                            else -> {
                                advertenciaValidacion = null
                                busquedaEnEspera = false
                                mostrarTecladoDoc = false
                                focusManager.clearFocus()
                                onConsultarDoc(num)
                            }
                        }
                    }

                    // Si este total exige documento, se dice una vez y sin presión (R13/R22).
                    if (documentoExigido && cliente.numeroDocumento.isBlank()) {
                        Text(
                            text = "Este total requiere el documento del cliente.",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 12.5.sp,
                                color = EstiloApple.ambar,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }

                    // Input de búsqueda de documento con botón 'Consultar' Apple
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                advertenciaValidacion = null
                                try { docFocusRequester.requestFocus() } catch (_: Exception) {}
                                if (tecladoEnPantalla) {
                                    if (tecladoPos != null) {
                                        if (tecladoPos.sesionActiva?.idCampo == "pos_cliente_doc") {
                                            tecladoPos.cerrar()
                                        } else {
                                            tecladoPos.abrirCampo(
                                                idCampo = "pos_cliente_doc",
                                                etiqueta = if (modoComprobante == "FACTURA") "RUC del cliente (11 dígitos)" else "DNI / RUC",
                                                valorActual = inputDoc,
                                                modo = ModoTecladoViora.NUMERICO_ENTERO,
                                                placeholder = "DNI (8) o RUC (11)",
                                                longitudMaxima = 11,
                                                alCambiarValor = { nuevo ->
                                                    advertenciaValidacion = null
                                                    inputDoc = nuevo.filter { it.isDigit() }.take(11)
                                                },
                                                alListo = {
                                                    ejecutarConsultaManual()
                                                    tecladoPos.cerrar()
                                                }
                                            )
                                        }
                                    } else {
                                        mostrarTecladoDoc = !mostrarTecladoDoc
                                    }
                                } else {
                                    mostrarTecladoDoc = false
                                    tecladoPos?.cerrar()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = EstiloApple.fondoTarjeta,
                            border = BorderStroke(
                                if (sesionDocActiva) 1.dp else 0.5.dp,
                                if (sesionDocActiva) EstiloApple.acento else EstiloApple.bordeTarjeta
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .focusRequester(docFocusRequester)
                                .onFocusChanged { docEnfocado = it.isFocused }
                                .focusable()
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown) {
                                        val maxLen = 11
                                        val unicode = event.nativeKeyEvent.unicodeChar
                                        val digito = when (event.key) {
                                            Key.Zero, Key.NumPad0 -> "0"
                                            Key.One, Key.NumPad1 -> "1"
                                            Key.Two, Key.NumPad2 -> "2"
                                            Key.Three, Key.NumPad3 -> "3"
                                            Key.Four, Key.NumPad4 -> "4"
                                            Key.Five, Key.NumPad5 -> "5"
                                            Key.Six, Key.NumPad6 -> "6"
                                            Key.Seven, Key.NumPad7 -> "7"
                                            Key.Eight, Key.NumPad8 -> "8"
                                            Key.Nine, Key.NumPad9 -> "9"
                                            else -> {
                                                val ch = unicode.toChar()
                                                if (unicode in '0'.code..'9'.code) ch.toString() else null
                                            }
                                        }
                                        if (digito != null) {
                                            advertenciaValidacion = null
                                            val numLimpio = inputDoc.filter { it.isDigit() }
                                            if (numLimpio.length < maxLen) {
                                                inputDoc = numLimpio + digito
                                            }
                                            true
                                        } else if (event.key == Key.Backspace) {
                                            advertenciaValidacion = null
                                            if (inputDoc.isNotEmpty()) {
                                                inputDoc = inputDoc.dropLast(1)
                                            }
                                            true
                                        } else if (event.key == Key.Delete) {
                                            advertenciaValidacion = null
                                            inputDoc = ""
                                            true
                                        } else if (event.key == Key.Enter || event.key == Key.NumPadEnter) {
                                            ejecutarConsultaManual()
                                            true
                                        } else if (event.key == Key.Escape) {
                                            tecladoPos?.cerrar()
                                            mostrarTecladoDoc = false
                                            focusManager.clearFocus()
                                            true
                                        } else false
                                    } else false
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (modoComprobante == "FACTURA") Icons.Default.Business else Icons.Default.Person,
                                    contentDescription = null,
                                    tint = if (mostrarTecladoDoc) EstiloApple.acento else FDColors.TextTertiary,
                                    modifier = Modifier.size(16.dp)
                                )

                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (inputDoc.isBlank()) {
                                        Text(
                                            text = "DNI (8) o RUC (11) opcional...",
                                            style = EstiloApple.cuerpo.copy(
                                                color = FDColors.TextTertiary,
                                                fontSize = 12.5.sp
                                            )
                                        )
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = inputDoc,
                                                style = EstiloApple.cuerpo.copy(
                                                    color = FDColors.TextPrimary,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.5.sp
                                                )
                                            )
                                            if (sesionDocActiva) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(start = 2.dp)
                                                        .size(width = 1.5.dp, height = 15.dp)
                                                        .background(EstiloApple.acento)
                                                )
                                            }
                                            if (consultando || busquedaEnEspera) {
                                                Spacer(Modifier.width(6.dp))
                                                CargaApple(
                                                    strokeWidth = 2.dp,
                                                    color = EstiloApple.acento,
                                                    size = 12.dp
                                                )
                                            }
                                        }
                                    }
                                }

                                if (inputDoc.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            focusManager.clearFocus()
                                            inputDoc = ""
                                            advertenciaValidacion = null
                                            busquedaEnEspera = false
                                            onLimpiarResultado()
                                            onLimpiarCliente()
                                        },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Clear,
                                            contentDescription = "Limpiar campo",
                                            tint = EstiloApple.grisIcono,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Botón [ Consultar ] Apple (Plano, sin sombra Android, acento táctil)
                        Surface(
                            onClick = ejecutarConsultaManual,
                            shape = RoundedCornerShape(10.dp),
                            color = if (consultando || busquedaEnEspera) EstiloApple.fondoPista else EstiloApple.acento.copy(alpha = 0.12f),
                            border = BorderStroke(0.5.dp, if (consultando || busquedaEnEspera) EstiloApple.bordeTarjeta else EstiloApple.acento.copy(alpha = 0.3f)),
                            shadowElevation = 0.dp,
                            modifier = Modifier.height(42.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                if (consultando || busquedaEnEspera) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CargaApple(
                                            strokeWidth = 2.dp,
                                            color = EstiloApple.acento,
                                            size = 13.dp
                                        )
                                        Text(
                                            text = "Buscando...",
                                            style = TextStyle(
                                                fontFamily = InterPremium,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                letterSpacing = (-0.2).sp
                                            ),
                                            color = EstiloApple.acento
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Consultar",
                                        style = TextStyle(
                                            fontFamily = InterPremium,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = (-0.2).sp
                                        ),
                                        color = EstiloApple.acento
                                    )
                                }
                            }
                        }
                    }

                    // Advertencia sutil de validación de dígitos incompletos (Punto 3)
                    AnimatedVisibility(
                        visible = advertenciaValidacion != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            color = EstiloApple.ambar.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = EstiloApple.ambar,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = advertenciaValidacion.orEmpty(),
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EstiloApple.ambar
                                    )
                                )
                            }
                        }
                    }

                    // Resultados debajo del input: consultando, encontrado o error
                    AnimatedVisibility(
                        visible = consultando || busquedaEnEspera || resultadoDoc != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        when {
                            consultando || busquedaEnEspera -> {
                                Surface(
                                    color = EstiloApple.acento.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(0.5.dp, EstiloApple.acento.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CargaApple(
                                            strokeWidth = 2.dp,
                                            color = EstiloApple.acento,
                                            size = 15.dp
                                        )
                                        Text(
                                            "Consultando padrón oficial (RENIEC / SUNAT)...",
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 11.5.sp,
                                                color = EstiloApple.acento,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                }
                            }

                            resultadoDoc is ResultadoDocUi.Encontrado -> {
                                TarjetaResultadoDocEncontrado(
                                    resultadoDoc = resultadoDoc,
                                    paisCli = paisCli,
                                    onAplicar = {
                                        focusManager.clearFocus()
                                        onAplicarResultado(resultadoDoc)
                                    }
                                )
                            }

                            resultadoDoc is ResultadoDocUi.Error -> {
                                TarjetaResultadoDocError(
                                    resultadoDoc = resultadoDoc,
                                    onIngresarManual = { mostrarDialogoManual = true }
                                )
                            }
                        }
                    }

                    // Diálogo Apple de registro manual si el DNI/RUC no existe en padrón o no hay red (Punto 2)
                    if (mostrarDialogoManual) {
                        DialogoClienteManualApple(
                            tipo = if (modoComprobante == "FACTURA") "RUC" else "DNI",
                            numero = inputDoc.filter { it.isDigit() },
                            onConfirmar = { nombre ->
                                onAsignarManual?.invoke(
                                    if (modoComprobante == "FACTURA") "RUC" else "DNI",
                                    inputDoc.filter { it.isDigit() },
                                    nombre,
                                    ""
                                )
                                mostrarDialogoManual = false
                            },
                            onDescartar = { mostrarDialogoManual = false }
                        )
                    }
                }
            }
            }
        }
    }

/**
 * Píldora individual del Segmented Control Apple de Comprobante.
 */
@Composable
private fun SegmentoComprobanteApple(
    texto: String,
    activo: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (activo) EstiloApple.segmentoActivo else Color.Transparent,
        border = if (activo) BorderStroke(0.5.dp, if (FDColors.isDark) Color(0x33FFFFFF) else Color(0x18000000)) else null,
        shadowElevation = if (activo) 1.5.dp else 0.dp,
        modifier = modifier.height(34.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Text(
                text = texto,
                style = TextStyle(
                    fontFamily = InterPremium,
                    fontSize = 12.5.sp,
                    fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                    letterSpacing = (-0.2).sp
                ),
                color = if (activo) (if (FDColors.isDark) Color.White else EstiloApple.textoTitulo) else EstiloApple.textoSecundario
            )
        }
    }
}

/**
 * Tarjeta de cliente confirmado con estilo Apple Inset.
 */
@Composable
private fun TarjetaClienteConfirmadoApple(
    cliente: ClienteDeVenta,
    esFactura: Boolean,
    esClienteRegistrado: Boolean,
    onCambiarCliente: () -> Unit
) {
    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(EstiloApple.radioRecorte),
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(EstiloApple.acento.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (esFactura) Icons.Default.Business else Icons.Default.Person,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        cliente.nombre,
                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = EstiloApple.fondoPista,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                    ) {
                        Text(
                            text = if (esClienteRegistrado) "Registrado" else "Nuevo",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = EstiloApple.textoSecundario
                            ),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "${cliente.tipoDocumento}: ${cliente.numeroDocumento}",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextSecondary
                )
                if (cliente.direccion.isNotBlank()) {
                    Text(
                        "Dirección: ${cliente.direccion}",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = onCambiarCliente,
                shape = RoundedCornerShape(8.dp),
                color = EstiloApple.fondoPista,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Cambiar cliente",
                        tint = EstiloApple.textoTitulo,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta de resultado cuando se encuentra el documento consultado.
 */
@Composable
private fun TarjetaResultadoDocEncontrado(
    resultadoDoc: ResultadoDocUi.Encontrado,
    paisCli: String,
    onAplicar: () -> Unit
) {
    Surface(
        color = EstiloApple.verde.copy(alpha = 0.08f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, EstiloApple.verde.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(EstiloApple.verde.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (com.app.administradorfarmadon.compartido.logica.ConfigNacional.tipoComprobanteVenta(resultadoDoc.tipo, resultadoDoc.numero, paisCli) == "FACTURA") Icons.Default.Business else Icons.Default.Person,
                        contentDescription = null,
                        tint = EstiloApple.verde,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resultadoDoc.nombreCompleto,
                        style = EstiloApple.cuerpo.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = EstiloApple.verde.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "${resultadoDoc.tipo} ${resultadoDoc.numero}",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.verde
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = if (resultadoDoc.esDeDirectorio) "Directorio Local" else "Padrón Oficial",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextSecondary
                        )
                    }
                    if (resultadoDoc.direccion.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = resultadoDoc.direccion,
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                onClick = onAplicar,
                shape = RoundedCornerShape(7.dp),
                color = EstiloApple.verde,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Asignar Cliente a la Venta",
                        style = EstiloApple.cuerpo.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta de error cuando no se encuentra el documento, con acción rápida
 * para registrar al cliente a mano sin detener la venta en mostrador (R28).
 */
@Composable
private fun TarjetaResultadoDocError(
    resultadoDoc: ResultadoDocUi.Error,
    onIngresarManual: () -> Unit
) {
    Surface(
        color = EstiloApple.rojo.copy(alpha = 0.08f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = EstiloApple.rojo,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "No se pudo identificar:",
                        style = EstiloApple.auxiliar.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = EstiloApple.rojo
                        )
                    )
                    Text(
                        text = resultadoDoc.mensaje,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 10.5.sp,
                            color = FDColors.TextSecondary
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = onIngresarManual,
                shape = RoundedCornerShape(7.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.acento.copy(alpha = 0.5f)),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "+ Ingresar nombre manual",
                        style = EstiloApple.cuerpo.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = EstiloApple.acento
                        )
                    )
                }
            }
        }
    }
}

/**
 * Diálogo Apple para registrar el nombre de un cliente de forma rápida
 * sin perder el número de documento que ya se ingresó en el mostrador.
 */
@Composable
private fun DialogoClienteManualApple(
    tipo: String,
    numero: String,
    onConfirmar: (nombre: String) -> Unit,
    onDescartar: () -> Unit
) {
    var nombreInput by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDescartar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(0.92f)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Registrar Cliente Manual",
                            style = EstiloApple.tituloSeccion.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                    }

                    Text(
                        text = "No figura en el padrón o no hay conexión. Ingresa el nombre o razón social para asignarlo a esta venta:",
                        style = EstiloApple.cuerpo.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EstiloApple.fondoPista,
                        border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$tipo:",
                                style = EstiloApple.auxiliar.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                color = EstiloApple.acento
                            )
                            Text(
                                text = numero,
                                style = EstiloApple.auxiliar.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                color = FDColors.TextPrimary
                            )
                        }
                    }

                    OutlinedCajaTextoAutoAjustable(
                        value = nombreInput,
                        onValueChange = { nombreInput = it },
                        placeholder = "Nombre y apellidos / Empresa...",
                        textStyle = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, color = FDColors.TextPrimary),
                        placeholderStyle = EstiloApple.cuerpo.copy(fontSize = 12.5.sp),
                        placeholderColor = FDColors.TextTertiary,
                        cursorColor = EstiloApple.acento,
                        containerColor = EstiloApple.fondoTarjeta,
                        focusedBorderColor = EstiloApple.acento,
                        unfocusedBorderColor = EstiloApple.bordeTarjeta,
                        shape = RoundedCornerShape(8.dp),
                        minHeight = 44.dp,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words,
                            autoCorrectEnabled = false,
                            imeAction = androidx.compose.ui.text.input.ImeAction.Done
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onDone = {
                                if (nombreInput.isNotBlank()) onConfirmar(nombreInput.trim())
                            }
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        campoModifier = Modifier.vioraKeyboard(
                            idCampo = "pos_cliente_manual_nombre",
                            etiqueta = "Nombre / Razón social",
                            valorActual = nombreInput,
                            modo = ModoTecladoViora.ALFANUMERICO,
                            placeholder = "Nombre y apellidos / Empresa...",
                            alCambiarValor = { nombreInput = it },
                            alListo = {
                                if (nombreInput.isNotBlank()) onConfirmar(nombreInput.trim())
                            }
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onDescartar,
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(
                                "Cancelar",
                                style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                color = FDColors.TextSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = {
                                if (nombreInput.isNotBlank()) {
                                    onConfirmar(nombreInput.trim())
                                }
                            },
                            shape = RoundedCornerShape(7.dp),
                            color = if (nombreInput.isNotBlank()) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.4f),
                            enabled = nombreInput.isNotBlank(),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    "Guardar y Asignar",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
