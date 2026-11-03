package com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui.TecladoNumericoApple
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
    var inputDoc by remember { mutableStateOf(cliente.numeroDocumento) }
    var mostrarTecladoDoc by rememberSaveable { mutableStateOf(false) }
    var advertenciaValidacion by remember { mutableStateOf<String?>(null) }
    var busquedaEnEspera by remember { mutableStateOf(false) }
    var mostrarDialogoManual by remember { mutableStateOf(false) }

    val paisCli = try {
        com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso
    } catch (_: Exception) { "" }

    val esFacturaCli = com.app.administradorfarmadon.compartido.logica.ConfigNacional.tipoComprobanteVenta(
        cliente.tipoDocumento, cliente.numeroDocumento, paisCli
    ) == "FACTURA"

    // Modo activo en el control segmentado: BOLETA, FACTURA o TICKET
    var modoComprobante by remember {
        mutableStateOf(
            when {
                cliente.numeroDocumento.isNotBlank() && esFacturaCli -> "FACTURA"
                cliente.numeroDocumento.isNotBlank() -> "BOLETA"
                else -> "BOLETA"
            }
        )
    }

    // Sincronizar modo si el cliente cambia externamente
    LaunchedEffect(cliente.numeroDocumento, esFacturaCli) {
        if (cliente.numeroDocumento.isNotBlank()) {
            modoComprobante = if (esFacturaCli) "FACTURA" else "BOLETA"
            mostrarTecladoDoc = false
            advertenciaValidacion = null
            busquedaEnEspera = false
        }
    }

    // Sincronizar input si el cliente asignado cambia externamente
    LaunchedEffect(cliente.numeroDocumento) {
        if (inputDoc != cliente.numeroDocumento) {
            inputDoc = cliente.numeroDocumento
        }
    }

    // Debounce automático de 600ms tras completar los dígitos requeridos (8 en DNI, 11 en RUC).
    // Si el usuario cambia o borra un dígito durante la espera, la corrutina se cancela al instante.
    LaunchedEffect(inputDoc, modoComprobante) {
        advertenciaValidacion = null
        val numLimpio = inputDoc.filter { it.isDigit() }.trim()
        val longitudEsperada = if (modoComprobante == "FACTURA") 11 else 8

        if (numLimpio == cliente.numeroDocumento && numLimpio.isNotBlank()) {
            busquedaEnEspera = false
            return@LaunchedEffect
        }

        if (numLimpio.length < longitudEsperada) {
            busquedaEnEspera = false
            if (resultadoDoc != null) {
                onLimpiarResultado()
            }
            return@LaunchedEffect
        }

        if (numLimpio.length == longitudEsperada) {
            busquedaEnEspera = true
            delay(600L)
            busquedaEnEspera = false
            mostrarTecladoDoc = false
            onConsultarDoc(numLimpio)
        }
    }

    // ── TARJETA APPLE INSET GROUPED ──
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EstiloApple.fondoPista.copy(alpha = 0.45f),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Cabecera: Título limpio estilo Apple
            Text(
                text = "COMPROBANTE Y CLIENTE",
                style = TextStyle(
                    fontFamily = InterPremium,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                ),
                color = FDColors.TextSecondary
            )

            // 2. Control Segmentado Apple: [ Boleta | Factura | Ticket simple ]
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = EstiloApple.fondoPista,
                border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(2.5.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SegmentoComprobanteApple(
                        texto = "Boleta",
                        activo = modoComprobante == "BOLETA",
                        onClick = {
                            modoComprobante = "BOLETA"
                            mostrarTecladoDoc = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentoComprobanteApple(
                        texto = "Factura",
                        activo = modoComprobante == "FACTURA",
                        onClick = {
                            modoComprobante = "FACTURA"
                            mostrarTecladoDoc = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentoComprobanteApple(
                        texto = "Ticket simple",
                        activo = modoComprobante == "TICKET",
                        onClick = {
                            modoComprobante = "TICKET"
                            mostrarTecladoDoc = false
                            focusManager.clearFocus()
                            inputDoc = ""
                            onLimpiarResultado()
                            onLimpiarCliente()
                        },
                        modifier = Modifier.weight(1.1f)
                    )
                }
            }

            // 3. Contenido dinámico según el comprobante seleccionado
            when {
                modoComprobante == "TICKET" -> {
                    // Ticket simple: no requiere DNI ni RUC
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Receipt,
                                contentDescription = null,
                                tint = EstiloApple.grafito,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Consumidor final · Sin documento registrado",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 12.sp,
                                    color = FDColors.TextSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                cliente.numeroDocumento.isNotBlank() -> {
                    // Cliente ya confirmado / asignado
                    TarjetaClienteConfirmadoApple(
                        cliente = cliente,
                        esFactura = esFacturaCli,
                        esClienteRegistrado = esClienteRegistrado,
                        onCambiarCliente = {
                            focusManager.clearFocus()
                            inputDoc = ""
                            mostrarTecladoDoc = false
                            onLimpiarResultado()
                            onLimpiarCliente()
                        }
                    )
                }

                else -> {
                    val longitudEsperada = if (modoComprobante == "FACTURA") 11 else 8
                    val nombreDoc = if (modoComprobante == "FACTURA") "RUC" else "DNI"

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

                    // Input de búsqueda de documento con botón 'Consultar' Apple
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                mostrarTecladoDoc = !mostrarTecladoDoc
                                advertenciaValidacion = null
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = EstiloApple.fondoTarjeta,
                            border = BorderStroke(
                                if (mostrarTecladoDoc) 1.dp else 0.5.dp,
                                if (mostrarTecladoDoc) EstiloApple.acento else EstiloApple.bordeTarjeta
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .onKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown) {
                                        val maxLen = if (modoComprobante == "FACTURA") 11 else 8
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
                                            else -> null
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
                                        } else if (event.key == Key.Enter || event.key == Key.NumPadEnter) {
                                            ejecutarConsultaManual()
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
                                            text = if (modoComprobante == "FACTURA") "RUC de 11 dígitos..." else "DNI de 8 dígitos...",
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
                                            if (mostrarTecladoDoc) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(start = 2.dp)
                                                        .size(width = 1.5.dp, height = 15.dp)
                                                        .background(EstiloApple.acento)
                                                )
                                            }
                                            if (consultando || busquedaEnEspera) {
                                                Spacer(Modifier.width(6.dp))
                                                CircularProgressIndicator(
                                                    strokeWidth = 2.dp,
                                                    color = EstiloApple.acento,
                                                    modifier = Modifier.size(12.dp)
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

                        // Botón [ Consultar ] Apple (Plano, sin sombra Android)
                        Surface(
                            onClick = ejecutarConsultaManual,
                            shape = RoundedCornerShape(8.dp),
                            color = EstiloApple.fondoPista,
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                            shadowElevation = 0.dp,
                            modifier = Modifier.height(38.dp)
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
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = EstiloApple.acento,
                                            modifier = Modifier.size(13.dp)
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

                    // Teclado Táctil Integrado Apple (Expansible Inline)
                    AnimatedVisibility(
                        visible = mostrarTecladoDoc,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        val maxLen = if (modoComprobante == "FACTURA") 11 else 8
                        val tituloTeclado = if (modoComprobante == "FACTURA") "TECLADO TÁCTIL · RUC (11 DÍGITOS)" else "TECLADO TÁCTIL · DNI (8 DÍGITOS)"

                        TecladoNumericoApple(
                            titulo = tituloTeclado,
                            permiteDecimal = false,
                            textoAccionDerecha = "Listo ✓",
                            onAccionDerecha = ejecutarConsultaManual,
                            textoAccionSecundaria = if (inputDoc.isNotBlank()) "Borrar todo" else null,
                            onAccionSecundaria = {
                                inputDoc = ""
                                advertenciaValidacion = null
                                busquedaEnEspera = false
                                onLimpiarResultado()
                                onLimpiarCliente()
                            },
                            onTecla = { char ->
                                advertenciaValidacion = null
                                val numLimpio = inputDoc.filter { it.isDigit() }
                                if (numLimpio.length < maxLen) {
                                    inputDoc = numLimpio + char
                                }
                            },
                            onBorrar = {
                                advertenciaValidacion = null
                                if (inputDoc.isNotEmpty()) {
                                    inputDoc = inputDoc.dropLast(1)
                                }
                            },
                            onLimpiar = {
                                inputDoc = ""
                                advertenciaValidacion = null
                                busquedaEnEspera = false
                                onLimpiarResultado()
                                onLimpiarCliente()
                            },
                            modifier = Modifier.padding(top = 4.dp)
                        )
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
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = EstiloApple.acento,
                                            modifier = Modifier.size(15.dp)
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
        shape = RoundedCornerShape(7.dp),
        color = if (activo) EstiloApple.fondoTarjeta else Color.Transparent,
        border = if (activo) BorderStroke(0.5.dp, if (FDColors.isDark) Color(0x33FFFFFF) else Color(0x1F000000)) else null,
        shadowElevation = 0.dp,
        modifier = modifier.height(30.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Text(
                text = texto,
                style = TextStyle(
                    fontFamily = InterPremium,
                    fontSize = 12.sp,
                    fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                    letterSpacing = (-0.2).sp
                ),
                color = if (activo) FDColors.TextPrimary else FDColors.TextSecondary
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
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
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

    AlertDialog(
        onDismissRequest = onDescartar,
        containerColor = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        title = {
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
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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

                OutlinedTextField(
                    value = nombreInput,
                    onValueChange = { nombreInput = it },
                    placeholder = {
                        Text(
                            "Nombre y apellidos / Empresa...",
                            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, color = FDColors.TextTertiary)
                        )
                    },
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
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EstiloApple.acento,
                        unfocusedBorderColor = EstiloApple.bordeTarjeta,
                        focusedContainerColor = EstiloApple.fondoTarjeta,
                        unfocusedContainerColor = EstiloApple.fondoTarjeta,
                        focusedTextColor = FDColors.TextPrimary,
                        unfocusedTextColor = FDColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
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
        },
        dismissButton = {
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
        }
    )
}
