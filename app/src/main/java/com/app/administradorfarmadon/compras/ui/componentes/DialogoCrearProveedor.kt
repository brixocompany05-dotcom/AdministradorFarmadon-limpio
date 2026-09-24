package com.app.administradorfarmadon.compras.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDCampoTexto
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDDialogoContenedor
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.compartido.datos.ApiDocumentosPeru
import com.app.administradorfarmadon.compartido.datos.ResultadoConsultaDoc
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun DialogoCrearProveedor(
    proveedorEditando: Proveedor? = null,
    proveedoresExistentes: List<Proveedor> = emptyList(),
    guardando: Boolean = false,
    errorGuardado: String? = null,
    onGuardar: (
        nombre: String,
        idFiscal: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val colores = TokensFarmadon.colores
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val claveEdicion = proveedorEditando?.id ?: "nuevo"
    var nombre by remember(claveEdicion) { mutableStateOf(proveedorEditando?.nombre ?: "") }
    var contacto by remember(claveEdicion) { mutableStateOf(proveedorEditando?.contacto ?: "") }
    var idFiscal by remember(claveEdicion) { mutableStateOf(proveedorEditando?.idFiscal ?: "") }
    var telefono by remember(claveEdicion) { mutableStateOf(proveedorEditando?.telefono ?: "") }
    var email by remember(claveEdicion) { mutableStateOf(proveedorEditando?.email ?: "") }
    var direccion by remember(claveEdicion) { mutableStateOf(proveedorEditando?.direccion ?: "") }
    var montoMinimoTexto by remember(claveEdicion) {
        mutableStateOf(
            if (proveedorEditando != null && proveedorEditando.montoMinimoPedido > 0)
                String.format(Locale.US, "%.2f", proveedorEditando.montoMinimoPedido)
            else ""
        )
    }

    var errorMontoMinimo by remember { mutableStateOf<String?>(null) }

    var menuDominioExpandido by remember { mutableStateOf(false) }
    val dominiosComunes = listOf("@gmail.com", "@outlook.com", "@hotmail.com", "@yahoo.com", "@empresa.com")
    val esEdicion = proveedorEditando != null

    val scope = rememberCoroutineScope()
    var consultandoRuc by remember { mutableStateOf(false) }

    // Lo que la persona YA escribió jamás se sobrescribe con la respuesta de SUNAT:
    // cada campo recuerda si fue tocado a mano en esta sesión del diálogo.
    var nombreEditadoPorUsuario by remember(claveEdicion) {
        mutableStateOf(proveedorEditando?.nombre?.isNotBlank() == true)
    }
    var direccionEditadaPorUsuario by remember(claveEdicion) {
        mutableStateOf(proveedorEditando?.direccion?.isNotBlank() == true)
    }
    // Una sola consulta viva a la vez: cada tecla cancela la anterior y espera
    // 700 ms de pausa antes de llamar a la red (cero parpadeo por tecla).
    var trabajoConsultaDoc by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(claveEdicion) {
        onDispose { trabajoConsultaDoc?.cancel() }
    }

    val rucLimpio = idFiscal.trim()
    // Documento fiscal nacional publicado (o legado explícito): vale si algún
    // documento del país acepta esa longitud.
    val (paisProv, errorLecturaPais) = remember {
        try {
            com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso to false
        } catch (e: Exception) {
            android.util.Log.e("DialogoCrearProveedor", "Error leyendo país de sesión: ${e.message}", e)
            "" to true
        }
    }
    val rucFormatoValido = com.app.administradorfarmadon.compartido.logica.ConfigNacional.longitudDocumentoValida(rucLimpio, paisProv)
    val rucValido = rucLimpio.isNotBlank() && rucFormatoValido
    val proveedorConMismoRuc = remember(rucLimpio, proveedoresExistentes) {
        if (rucLimpio.isNotBlank() && rucFormatoValido) {
            proveedoresExistentes.firstOrNull { it.id != proveedorEditando?.id && it.idFiscal.trim() == rucLimpio }
        } else null
    }
    val esRucDuplicado = proveedorConMismoRuc != null
    val nombreLimpio = nombre.trim()
    val proveedorConMismoNombre = remember(nombreLimpio, proveedoresExistentes) {
        if (nombreLimpio.isNotBlank()) {
            proveedoresExistentes.firstOrNull { it.id != proveedorEditando?.id && it.nombre.trim().equals(nombreLimpio, ignoreCase = true) }
        } else null
    }
    val esNombreDuplicado = proveedorConMismoNombre != null
    val formularioValido = nombreLimpio.isNotBlank() && rucValido && !esRucDuplicado && !esNombreDuplicado

    FDDialogoContenedor(
        titulo = if (esEdicion) "EDITAR PROVEEDOR" else "REGISTRAR NUEVO PROVEEDOR",
        subtitulo = "Los datos se sincronizan con compras, reposición y recepción de facturas",
        iconoCabecera = Icons.Outlined.Business,
        onDismiss = onDismiss,
        bloqueado = guardando
    ) {
        // Regla "Bloquear Teclado": este diálogo tampoco abre el teclado si está activada.
        AplicarBloqueoTecladoVentana()
        // Teclado visible = botones de acción ocultos (vuelven al ocultarse).
        // Se lee DENTRO del diálogo (su propia ventana), no afuera: reacciona
        // solo a abrir/cerrar el teclado, no a cada letra.
        val tecladoVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        // ── FORMULARIO EN CUADRÍCULA 50% / 50% ESPACIOSA ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (errorLecturaPais) {
                Surface(
                    color = colores.estadoAlerta.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, colores.estadoAlerta.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = colores.estadoAlerta,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "No se pudo leer el país; revisa el formato del documento a mano.",
                            style = TokensFarmadon.tipografia.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = colores.textoPrincipal
                        )
                    }
                }
            }

            // FILA 1 (50% / 50%): Razón Social + RUC / Documento Fiscal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                FDCampoTexto(
                    valor = nombre,
                    onValorCambio = {
                        nombre = it
                        nombreEditadoPorUsuario = true
                    },
                    etiqueta = "RAZÓN SOCIAL O NOMBRE COMERCIAL",
                    placeholder = "",
                    iconoInicio = Icons.Default.Business,
                    esObligatorio = true,
                    textoError = when {
                        esNombreDuplicado -> "Ya existe un proveedor con este nombre"
                        else -> null
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    habilitado = !guardando,
                    modifier = Modifier.weight(1f)
                )

                FDCampoTexto(
                    valor = idFiscal,
                    onValorCambio = { nuevo ->
                        // Tope amplio de digitación; la longitud real la valida la ficha del país.
                        val soloDigitos = nuevo.filter { it.isDigit() }.take(15)
                        idFiscal = soloDigitos
                        // Cada tecla cancela la consulta anterior: solo se llama a la
                        // red tras 700 ms de pausa, y la respuesta solo rellena los
                        // campos que la persona NO tocó (jamás pisa lo escrito).
                        trabajoConsultaDoc?.cancel()
                        trabajoConsultaDoc = null
                        if (com.app.administradorfarmadon.compartido.logica.ConfigNacional.longitudDocumentoValida(soloDigitos, paisProv) && !esEdicion) {
                            trabajoConsultaDoc = scope.launch {
                                try {
                                    delay(700)
                                    consultandoRuc = true
                                    val tipo = com.app.administradorfarmadon.compartido.logica.ConfigNacional.tipoPorLongitud(soloDigitos, paisProv) ?: "RUC"
                                    when (val res = ApiDocumentosPeru.consultar(tipo, soloDigitos)) {
                                        is ResultadoConsultaDoc.Encontrado -> {
                                            // Si la persona cambió el RUC o escribió los
                                            // campos mientras la red respondía, se respeta.
                                            if (soloDigitos == idFiscal.trim()) {
                                                if (!nombreEditadoPorUsuario) nombre = res.nombreCompleto
                                                if (!direccionEditadaPorUsuario && res.direccion.isNotBlank()) direccion = res.direccion
                                            }
                                        }
                                        else -> {}
                                    }
                                } catch (e: Exception) {
                                    android.util.Log.w("DialogoCrearProveedor", "Error consultando: ${e.message}")
                                } finally {
                                    consultandoRuc = false
                                }
                            }
                        }
                    },
                    etiqueta = if (consultandoRuc) "Documento fiscal (consultando padrón...)" else "Documento fiscal (${com.app.administradorfarmadon.compartido.logica.ConfigNacional.descripcionDocs(paisProv)})",
                    placeholder = "Documento fiscal del proveedor",
                    iconoInicio = if (consultandoRuc) Icons.Default.HourglassTop else Icons.Default.Badge,
                    esObligatorio = true,
                    textoError = when {
                        esRucDuplicado -> "Documento ya registrado en '${proveedorConMismoRuc?.nombre}'"
                        rucLimpio.isNotBlank() && !rucFormatoValido -> "Debe cumplir el formato de tu país (${com.app.administradorfarmadon.compartido.logica.ConfigNacional.descripcionDocs(paisProv)})"
                        else -> null
                    },
                    textoAyuda = if (errorLecturaPais) "No se pudo leer el país; revisa el formato del documento a mano." else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    habilitado = !guardando,
                    modifier = Modifier.weight(1f)
                )
            }

            // Asesor comercial: antes no existía el campo y siempre quedaba "No asignado".
            FDCampoTexto(
                valor = contacto,
                onValorCambio = { contacto = it },
                etiqueta = "ASESOR COMERCIAL (OPCIONAL)",
                placeholder = "Nombre del vendedor del proveedor",
                iconoInicio = Icons.Default.Person,
                iconoFin = if (contacto.isNotBlank() && !guardando) {
                    {
                        IconButton(onClick = { contacto = "" }) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = "Limpiar asesor",
                                tint = colores.textoSecundario,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else null,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                habilitado = !guardando,
                modifier = Modifier.fillMaxWidth()
            )

            // FILA 2 (50% / 50%): Teléfono/WhatsApp + Correo con Dropdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                FDCampoTexto(
                    valor = telefono,
                    onValorCambio = { telefono = it },
                    etiqueta = "TELÉFONO / WHATSAPP (OPCIONAL)",
                    placeholder = "",
                    iconoInicio = Icons.Default.Phone,
                    iconoInicioColor = if (telefono.isNotBlank()) Color(0xFF25D366) else null,
                    iconoFin = if (telefono.isNotBlank() && !guardando) {
                        {
                            IconButton(onClick = { telefono = "" }) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "Limpiar teléfono",
                                    tint = colores.textoSecundario,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    ),
                    habilitado = !guardando,
                    modifier = Modifier.weight(1f)
                )

                // Correo con Selector Desplegable integrado
                Box(modifier = Modifier.weight(1f)) {
                    FDCampoTexto(
                        valor = email,
                        onValorCambio = { email = it },
                        etiqueta = "CORREO ELECTRÓNICO (OPCIONAL)",
                        placeholder = "",
                        iconoInicio = Icons.Outlined.AlternateEmail,
                        iconoFin = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (email.isNotBlank() && !guardando) {
                                    IconButton(onClick = { email = "" }) {
                                        Icon(
                                            Icons.Default.Clear,
                                            contentDescription = "Limpiar correo",
                                            tint = colores.textoSecundario,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = { menuDominioExpandido = true }) {
                                    Icon(
                                        Icons.Default.ArrowDropDown,
                                        contentDescription = "Elegir dominio",
                                        tint = colores.botonPrimarioFondo,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        habilitado = !guardando,
                        modifier = Modifier.fillMaxWidth()
                    )

                    DropdownMenu(
                        expanded = menuDominioExpandido,
                        onDismissRequest = { menuDominioExpandido = false },
                        modifier = Modifier.background(colores.cardElevada)
                    ) {
                        dominiosComunes.forEach { dominio ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = dominio,
                                        style = TokensFarmadon.tipografia.cuerpo.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.5.sp
                                        ),
                                        color = colores.textoPrincipal
                                    )
                                },
                                onClick = {
                                    val usuarioParte = if (email.contains("@")) {
                                        email.substringBefore("@")
                                    } else {
                                        email.trim()
                                    }
                                    email = if (usuarioParte.isNotBlank()) "$usuarioParte$dominio" else dominio
                                    menuDominioExpandido = false
                                }
                            )
                        }
                    }
                }
            }

            // FILA 3 (50% / 50%): Dirección Fiscal + Pedido Mínimo con Guía
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                FDCampoTexto(
                    valor = direccion,
                    onValorCambio = {
                        direccion = it
                        direccionEditadaPorUsuario = true
                    },
                    etiqueta = "DIRECCIÓN FISCAL / ALMACÉN (OPCIONAL)",
                    placeholder = "Ciudad, avenida o sede de despacho",
                    iconoInicio = Icons.Default.LocationOn,
                    iconoFin = if (direccion.isNotBlank() && !guardando) {
                        {
                            IconButton(onClick = {
                                direccion = ""
                                direccionEditadaPorUsuario = true
                            }) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "Limpiar dirección",
                                    tint = colores.textoSecundario,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    habilitado = !guardando,
                    modifier = Modifier.weight(1f)
                )

                FDCampoTexto(
                    valor = montoMinimoTexto,
                    onValorCambio = { nuevo ->
                        // Teclado decimal peruano: la coma es separador válido; letras no.
                        montoMinimoTexto = nuevo.filter { it.isDigit() || it == '.' || it == ',' }
                        errorMontoMinimo = null
                    },
                    etiqueta = "PEDIDO MÍNIMO DE DESPACHO (${SessionManager.monedaSimbolo.ifBlank { "S/" }}) (OPCIONAL)",
                    placeholder = "0.00",
                    iconoInicio = Icons.Default.ShoppingBag,
                    textoError = errorMontoMinimo,
                    textoAyuda = if (errorMontoMinimo == null) "ℹ️ Monto mínimo exigido por el proveedor para despachar pedido." else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                        }
                    ),
                    habilitado = !guardando,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Error REAL del guardado visible aquí mismo, en el lugar del bloqueo (R3):
        // si el proveedor fue eliminado mientras se editaba, la persona lo ve y decide.
        errorGuardado?.let { error ->
            Spacer(Modifier.height(8.dp))
            Surface(
                color = colores.estadoPeligro.copy(alpha = 0.07f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colores.estadoPeligro.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = colores.estadoPeligro,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = error,
                        style = TokensFarmadon.tipografia.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colores.estadoPeligro,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Zona de acción: invisible mientras el teclado está abierto (el formulario
        // respira a pantalla completa) y reaparece al ocultarse. Vale para crear
        // y editar porque es el mismo diálogo.
        if (!tecladoVisible) {
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = colores.divisor.copy(alpha = 0.5f))
            Spacer(Modifier.height(14.dp))

            // ── BOTONES DE ACCIÓN SIMÉTRICOS (50% / 50%) ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FDBotonSecundario(
                    texto = "CANCELAR",
                    onClick = onDismiss,
                    habilitado = !guardando,
                    modifier = Modifier.weight(1f)
                )

                FDBotonPrimario(
                    texto = if (esEdicion) "ACTUALIZAR PROVEEDOR" else "GUARDAR PROVEEDOR",
                    icono = Icons.Default.Check,
                    onClick = {
                        // La coma decimal peruana se acepta y se normaliza. Un texto no
                        // numérico JAMÁS se convierte en 0 a escondidas: se bloquea aquí.
                        val textoMonto = montoMinimoTexto.trim()
                        val montoDouble = if (textoMonto.isBlank()) 0.0
                        else textoMonto.replace(',', '.').toDoubleOrNull() ?: -1.0
                        if (montoDouble < 0.0) {
                            errorMontoMinimo = "Escribe un monto válido (ej. 0.00 o 50.00) o déjalo vacío."
                        } else {
                            errorMontoMinimo = null
                            onGuardar(
                                nombre.trim(),
                                idFiscal.trim(),
                                contacto.trim(),
                                telefono.trim(),
                                email.trim(),
                                direccion.trim(),
                                montoDouble
                            )
                        }
                    },
                    habilitado = !guardando && formularioValido,
                    cargando = guardando,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
