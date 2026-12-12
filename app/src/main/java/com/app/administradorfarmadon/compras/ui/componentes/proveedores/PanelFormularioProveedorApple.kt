package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.datos.ResultadoConsultaDoc
import com.app.administradorfarmadon.compartido.logica.ConfigNacional
import com.app.administradorfarmadon.compras.logica.ProveedorDocumentoValidator
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import compose.icons.FeatherIcons
import compose.icons.feathericons.X
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.normalizarEmailProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.normalizarTelefonoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConDocumentoFiscal
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConEmail
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConNombre
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConTelefono
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Sheet nativo estilo iPadOS 11" (`maxWidth = 760.dp`) anclado en la mitad superior:
 * - Barra superior fija de `52.dp` (`Cancelar` · `Nuevo proveedor` / `Editar proveedor` · `Guardar`).
 * - Cuadrícula compacta de 2 columnas con campos de `44.dp` preparados para convivir encima del
 *   teclado virtual iPadOS de ancho completo (`268.dp`), manteniendo consulta automática SUNAT,
 *   detección de duplicados en vivo y navegación fluida `Anterior` / `Siguiente`.
 */
@Composable
fun PanelFormularioProveedorApple(
    proveedorEditando: Proveedor? = null,
    proveedoresExistentes: List<Proveedor> = emptyList(),
    guardando: Boolean = false,
    errorGuardado: String? = null,
    @Suppress("UNUSED_PARAMETER") simboloMoneda: String = "",
    paisIso: String = "",
    onConsultarDocumento: ((tipo: String, numero: String, onResultado: (nombre: String?, direccion: String?) -> Unit) -> Unit)? = null,
    onBuscarRuc: ((numero: String, onResultado: (ResultadoConsultaDoc) -> Unit) -> Unit)? = null,
    onGuardar: (
        nombre: String,
        idFiscal: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double
    ) -> Unit,
    onDismiss: () -> Unit,
    onSeleccionarProveedorExistente: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val claveEdicion = proveedorEditando?.id ?: "nuevo"
    val esEdicion = proveedorEditando != null
    val focusManager = LocalFocusManager.current
    val controllerViora = LocalVioraKeyboardController.current
    val cerrarTecladoProveedor = {
        controllerViora?.cerrar()
        focusManager.clearFocus(force = true)
    }
    val focusRazon = remember { FocusRequester() }
    val focusRuc = remember { FocusRequester() }
    val focusCondicion = remember { FocusRequester() }
    val focusAsesor = remember { FocusRequester() }
    val focusTelefono = remember { FocusRequester() }
    val focusEmail = remember { FocusRequester() }
    val focusDireccion = remember { FocusRequester() }

    var nombre by remember(claveEdicion) { mutableStateOf(proveedorEditando?.nombre ?: "") }
    var idFiscal by remember(claveEdicion) { mutableStateOf(proveedorEditando?.idFiscal ?: "") }
    var contacto by remember(claveEdicion) { mutableStateOf(proveedorEditando?.contacto ?: "") }
    var telefono by remember(claveEdicion) { mutableStateOf(proveedorEditando?.telefono ?: "") }
    var email by remember(claveEdicion) { mutableStateOf(proveedorEditando?.email ?: "") }
    var direccion by remember(claveEdicion) { mutableStateOf(proveedorEditando?.direccion ?: "") }
    var tienePedidoMinimo by remember(claveEdicion) {
        mutableStateOf(proveedorEditando != null && proveedorEditando.montoMinimoPedido > 0.01)
    }
    var condicionTexto by remember(claveEdicion) {
        mutableStateOf(
            if (proveedorEditando != null && proveedorEditando.montoMinimoPedido > 0.01) {
                String.format(Locale.US, "%.2f", proveedorEditando.montoMinimoPedido)
            } else {
                ""
            }
        )
    }

    var consultandoRuc by remember(claveEdicion) { mutableStateOf(false) }
    var rucConfirmadoSunat by remember(claveEdicion) { mutableStateOf(false) }
    var bloqueadoPorEstadoSunat by remember(claveEdicion) { mutableStateOf(false) }
    var motivoBloqueoSunat by remember(claveEdicion) { mutableStateOf<String?>(null) }
    var nombreEditadoPorUsuario by remember(claveEdicion) {
        mutableStateOf(proveedorEditando?.nombre?.isNotBlank() == true)
    }
    var direccionEditadaPorUsuario by remember(claveEdicion) {
        mutableStateOf(proveedorEditando?.direccion?.isNotBlank() == true)
    }
    var intentoEnvio by remember(claveEdicion) { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var trabajoConsultaDoc by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(claveEdicion) {
        onDispose { trabajoConsultaDoc?.cancel() }
    }

    val rucLimpio = idFiscal.trim()
    val nombreLimpio = nombre.trim()
    val telefonoLimpio = telefono.trim()
    val emailLimpio = email.trim()
    val montoMinimoParseado = remember(condicionTexto) { parsearCondicionDespacho(condicionTexto) }
    val validacionRuc = remember(rucLimpio, paisIso) {
        ProveedorDocumentoValidator.evaluar(rucLimpio, paisIso, permiteDni = true)
    }
    val rucFormatoValido = validacionRuc.listoParaConsultar
    val rucValido = validacionRuc.esValido

    val proveedorDuplicadoRuc = remember(rucLimpio, proveedoresExistentes, proveedorEditando?.id) {
        if (rucFormatoValido) {
            proveedorConDocumentoFiscal(rucLimpio, proveedorEditando?.id, proveedoresExistentes)
        } else null
    }
    val proveedorDuplicadoNombre = remember(nombreLimpio, proveedoresExistentes, proveedorEditando?.id) {
        proveedorConNombre(nombreLimpio, proveedorEditando?.id, proveedoresExistentes)
    }
    val proveedorDuplicadoTelefono = remember(telefonoLimpio, proveedoresExistentes, proveedorEditando?.id) {
        proveedorConTelefono(telefonoLimpio, proveedorEditando?.id, proveedoresExistentes)
    }
    val proveedorDuplicadoEmail = remember(emailLimpio, proveedoresExistentes, proveedorEditando?.id) {
        proveedorConEmail(emailLimpio, proveedorEditando?.id, proveedoresExistentes)
    }

    val primerProveedorDuplicado = proveedorDuplicadoRuc
        ?: proveedorDuplicadoNombre
        ?: proveedorDuplicadoTelefono
        ?: proveedorDuplicadoEmail

    val avisoEnLineaRuc = when {
        proveedorDuplicadoRuc != null -> "Este RUC ya pertenece a «${proveedorDuplicadoRuc.nombre}»."
        bloqueadoPorEstadoSunat -> motivoBloqueoSunat ?: "El RUC figura inhabilitado en el padrón SUNAT."
        validacionRuc.mensajeEnVivo != null -> validacionRuc.mensajeEnVivo
        intentoEnvio -> validacionRuc.mensajeAlGuardar
        else -> null
    }

    val mensajeErrorLocal = when {
        proveedorDuplicadoRuc != null -> "Este RUC ya pertenece a «${proveedorDuplicadoRuc.nombre}»."
        proveedorDuplicadoNombre != null -> "La razón social ya existe en «${proveedorDuplicadoNombre.nombre}»."
        proveedorDuplicadoTelefono != null -> "Teléfono vinculado a «${proveedorDuplicadoTelefono.nombre}»."
        proveedorDuplicadoEmail != null -> "Correo vinculado a «${proveedorDuplicadoEmail.nombre}»."
        bloqueadoPorEstadoSunat -> motivoBloqueoSunat ?: "El RUC figura inhabilitado en el padrón SUNAT."
        montoMinimoParseado == null -> "Condición inválida: deja vacío para «Despacho libre» o escribe un monto mínimo."
        intentoEnvio && nombreLimpio.isBlank() -> "Ingresa la razón social del proveedor."
        else -> null
    }

    val ejecutarConsultaPadron: suspend (String) -> Unit = { numero ->
        if (ConfigNacional.longitudDocumentoValida(numero, paisIso)) {
            if (onBuscarRuc != null && numero.length == 11) {
                consultandoRuc = true
                onBuscarRuc.invoke(numero) { res ->
                    if (numero == idFiscal.trim()) {
                        consultandoRuc = false
                        when (res) {
                            is ResultadoConsultaDoc.Encontrado -> {
                                val estado = res.estado.trim()
                                val condicion = res.condicion.trim()
                                val bloqueado = (estado.isNotBlank() && !estado.equals("ACTIVO", ignoreCase = true)) ||
                                    (condicion.isNotBlank() && !condicion.equals("HABIDO", ignoreCase = true))
                                if (bloqueado) {
                                    bloqueadoPorEstadoSunat = true
                                    rucConfirmadoSunat = false
                                    motivoBloqueoSunat = "SUNAT reporta ${listOf(estado, condicion).filter { it.isNotBlank() }.joinToString(" · ")}. Usa un RUC activo."
                                } else {
                                    bloqueadoPorEstadoSunat = false
                                    motivoBloqueoSunat = null
                                    rucConfirmadoSunat = true
                                    if (!nombreEditadoPorUsuario && res.nombreCompleto.isNotBlank()) {
                                        nombre = res.nombreCompleto
                                    }
                                    if (!direccionEditadaPorUsuario && res.direccion.isNotBlank()) {
                                        direccion = res.direccion
                                    }
                                }
                            }
                            else -> {
                                bloqueadoPorEstadoSunat = false
                                motivoBloqueoSunat = null
                                rucConfirmadoSunat = false
                            }
                        }
                    }
                }
            } else if (onConsultarDocumento != null) {
                try {
                    consultandoRuc = true
                    val tipo = ConfigNacional.tipoPorLongitud(numero, paisIso) ?: "RUC"
                    onConsultarDocumento.invoke(tipo, numero) { nombreEncontrado, direccionEncontrada ->
                        if (numero == idFiscal.trim()) {
                            rucConfirmadoSunat = !nombreEncontrado.isNullOrBlank()
                            if (!nombreEditadoPorUsuario && !nombreEncontrado.isNullOrBlank()) {
                                nombre = nombreEncontrado
                            }
                            if (!direccionEditadaPorUsuario && !direccionEncontrada.isNullOrBlank()) {
                                direccion = direccionEncontrada
                            }
                        }
                        consultandoRuc = false
                    }
                } catch (_: Exception) {
                    consultandoRuc = false
                }
            }
        }
    }

    LaunchedEffect(claveEdicion) {
        val numeroInicial = idFiscal.trim()
        if (numeroInicial.isNotEmpty() && ConfigNacional.longitudDocumentoValida(numeroInicial, paisIso)) {
            ejecutarConsultaPadron(numeroInicial)
        }
    }

    val formularioValido = nombreLimpio.isNotBlank() &&
        rucValido &&
        primerProveedorDuplicado == null &&
        !bloqueadoPorEstadoSunat &&
        montoMinimoParseado != null

    val intentarGuardar = {
        intentoEnvio = true
        val montoFinal = montoMinimoParseado
        when {
            !rucValido || proveedorDuplicadoRuc != null || bloqueadoPorEstadoSunat -> {
                focusRuc.requestFocus()
            }
            nombreLimpio.isBlank() || proveedorDuplicadoNombre != null -> {
                focusRazon.requestFocus()
            }
            formularioValido && montoFinal != null && !guardando -> {
                onGuardar(
                    nombreLimpio,
                    rucLimpio,
                    contacto.trim(),
                    normalizarTelefonoProveedor(telefonoLimpio),
                    normalizarEmailProveedor(emailLimpio),
                    direccion.trim(),
                    montoFinal
                )
            }
        }
    }

    Surface(
        modifier = modifier
            .widthIn(max = 760.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border),
        shadowElevation = if (FDColors.isDark) 0.dp else 18.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // ── Barra superior nativa de iPadOS (52.dp: Cancelar | Título | Guardar) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    text = "Cancelar",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = EstiloApple.acento,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .toqueApple(enabled = !guardando, onClick = onDismiss)
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                )

                Text(
                    text = if (esEdicion) "Editar proveedor" else "Nuevo proveedor",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center)
                )

                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BotonGuiaDirecta(tutorialId = "compras_crear_proveedor")

                    Text(
                        text = if (guardando) "Guardando…" else "Guardar",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (guardando || !formularioValido) FDColors.TextTertiary else EstiloApple.acento,
                        modifier = Modifier
                            .toqueApple(enabled = !guardando, onClick = intentarGuardar)
                            .padding(horizontal = 6.dp, vertical = 10.dp)
                    )
                }
            }

            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            // ── RUC arriba con consulta SUNAT + cuadrícula limpia de 2 columnas ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val etiquetaRuc = when {
                    consultandoRuc -> "RUC · Consultando…"
                    rucConfirmadoSunat -> "RUC · Padrón OK"
                    avisoEnLineaRuc != null -> "RUC · Revisar dígitos"
                    paisIso.isBlank() || paisIso.equals("PE", ignoreCase = true) -> "RUC (11 dígitos)"
                    else -> "RUC"
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    CampoSheetIpadProveedor(
                        etiqueta = etiquetaRuc,
                        colorEtiquetaExtra = when {
                            rucConfirmadoSunat -> EstiloApple.verde
                            avisoEnLineaRuc != null -> if (rucLimpio.length == 11 || intentoEnvio || proveedorDuplicadoRuc != null) EstiloApple.rojo else EstiloApple.ambar
                            else -> null
                        },
                        valor = idFiscal,
                        placeholder = "20512345678",
                        idCampo = "form_prov_ruc",
                        modoTeclado = ModoTecladoViora.NUMERICO_ENTERO,
                        tipoTeclado = KeyboardType.Number,
                        tabular = true,
                        imeAction = ImeAction.Next,
                        focusRequester = focusRuc,
                        onAnterior = null,
                        onSiguiente = { focusRazon.requestFocus() },
                        iconoIzquierdo = {
                            Icon(
                                imageVector = Icons.Default.Business,
                                contentDescription = null,
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        accionDerecha = if (onBuscarRuc != null || onConsultarDocumento != null) {
                            {
                                val habilitadoConsulta = rucFormatoValido && !consultandoRuc && !guardando
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (habilitadoConsulta) {
                                                EstiloApple.acento.copy(alpha = 0.16f)
                                            } else {
                                                EstiloApple.fondoTarjeta
                                            }
                                        )
                                        .clickable(enabled = habilitadoConsulta) {
                                            trabajoConsultaDoc?.cancel()
                                            scope.launch { ejecutarConsultaPadron(rucLimpio) }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = if (habilitadoConsulta) EstiloApple.acento else FDColors.TextTertiary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (consultandoRuc) "Consultando…" else "Consultar SUNAT",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (habilitadoConsulta) EstiloApple.acento else FDColors.TextTertiary,
                                        maxLines = 1
                                    )
                                }
                            }
                        } else null,
                        onValorChange = { nuevo ->
                            val maxDigitos = if (paisIso.isBlank() || paisIso.equals("PE", ignoreCase = true)) 11 else 15
                            val soloDigitos = nuevo.filter { it.isDigit() }.take(maxDigitos)
                            idFiscal = soloDigitos
                            rucConfirmadoSunat = false
                            bloqueadoPorEstadoSunat = false
                            motivoBloqueoSunat = null
                            trabajoConsultaDoc?.cancel()
                            val evalNueva = ProveedorDocumentoValidator.evaluar(soloDigitos, paisIso, permiteDni = true)
                            if (evalNueva.listoParaConsultar) {
                                trabajoConsultaDoc = scope.launch {
                                    delay(300)
                                    ejecutarConsultaPadron(soloDigitos)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (avisoEnLineaRuc != null) {
                        Text(
                            text = avisoEnLineaRuc,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (rucLimpio.length == 11 || intentoEnvio || proveedorDuplicadoRuc != null || bloqueadoPorEstadoSunat) {
                                EstiloApple.rojo
                            } else {
                                EstiloApple.ambar
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CampoSheetIpadProveedor(
                        etiqueta = "Razón social",
                        valor = nombre,
                        placeholder = "Ej. Droguería Prueba S.A.C.",
                        idCampo = "form_prov_razon",
                        modoTeclado = ModoTecladoViora.ALFANUMERICO,
                        capitalizacion = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                        focusRequester = focusRazon,
                        onAnterior = { focusRuc.requestFocus() },
                        onSiguiente = { focusAsesor.requestFocus() },
                        onValorChange = {
                            nombreEditadoPorUsuario = it.isNotBlank()
                            nombre = it
                        },
                        modifier = Modifier.weight(1f)
                    )

                    CampoSheetIpadProveedor(
                        etiqueta = "Asesor comercial",
                        valor = contacto,
                        placeholder = "Nombre y apellido",
                        idCampo = "form_prov_asesor",
                        modoTeclado = ModoTecladoViora.ALFANUMERICO,
                        capitalizacion = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                        focusRequester = focusAsesor,
                        onAnterior = { focusRazon.requestFocus() },
                        onSiguiente = { focusTelefono.requestFocus() },
                        onValorChange = { contacto = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CampoSheetIpadProveedor(
                        etiqueta = "Teléfono",
                        valor = telefono,
                        placeholder = "944 000 000",
                        idCampo = "form_prov_telefono",
                        modoTeclado = ModoTecladoViora.NUMERICO_ENTERO,
                        tipoTeclado = KeyboardType.Phone,
                        tabular = true,
                        imeAction = ImeAction.Next,
                        focusRequester = focusTelefono,
                        onAnterior = { focusAsesor.requestFocus() },
                        onSiguiente = { focusEmail.requestFocus() },
                        onValorChange = { telefono = it },
                        modifier = Modifier.weight(1f)
                    )

                    CampoSheetIpadProveedor(
                        etiqueta = "Correo electrónico",
                        valor = email,
                        placeholder = "ventas@drogueria.pe",
                        idCampo = "form_prov_email",
                        modoTeclado = ModoTecladoViora.CREDENCIALES,
                        tipoTeclado = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                        focusRequester = focusEmail,
                        onAnterior = { focusTelefono.requestFocus() },
                        onSiguiente = { focusDireccion.requestFocus() },
                        onValorChange = { email = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    CampoSheetIpadProveedor(
                        etiqueta = "Dirección fiscal",
                        valor = direccion,
                        placeholder = "Av. España 1240, Trujillo, La Libertad",
                        idCampo = "form_prov_direccion",
                        modoTeclado = ModoTecladoViora.ALFANUMERICO,
                        capitalizacion = KeyboardCapitalization.Sentences,
                        imeAction = if (tienePedidoMinimo) ImeAction.Next else ImeAction.Done,
                        focusRequester = focusDireccion,
                        onAnterior = { focusEmail.requestFocus() },
                        onSiguiente = if (tienePedidoMinimo) ({ focusCondicion.requestFocus() }) else null,
                        onListo = { focusManager.clearFocus() },
                        onValorChange = {
                            direccionEditadaPorUsuario = it.isNotBlank()
                            direccion = it
                        },
                        modifier = Modifier.weight(1f)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Condición de despacho",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        SegmentoAppleControl(
                            segmentos = listOf(
                                SegmentoApple("SIN_MINIMO", "Sin mínimo"),
                                SegmentoApple("PEDIDO_MINIMO", "Pedido mínimo")
                            ),
                            seleccionado = if (tienePedidoMinimo) "PEDIDO_MINIMO" else "SIN_MINIMO",
                            onSeleccion = { sel ->
                                if (sel == "SIN_MINIMO") {
                                    tienePedidoMinimo = false
                                    condicionTexto = ""
                                } else {
                                    tienePedidoMinimo = true
                                }
                            },
                            compacta = false,
                            colorPista = EstiloApple.fondoPista,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (tienePedidoMinimo) {
                            CampoSheetIpadProveedor(
                                etiqueta = "Monto mínimo",
                                valor = condicionTexto,
                                placeholder = "Ej. 150.00",
                                idCampo = "form_prov_condicion",
                                modoTeclado = ModoTecladoViora.NUMERICO_DECIMAL,
                                tipoTeclado = KeyboardType.Decimal,
                                tabular = true,
                                imeAction = ImeAction.Done,
                                focusRequester = focusCondicion,
                                onAnterior = { focusDireccion.requestFocus() },
                                onSiguiente = null,
                                onListo = cerrarTecladoProveedor,
                                onValorChange = { condicionTexto = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                val errorVisible = errorGuardado?.takeIf { it.isNotBlank() } ?: mensajeErrorLocal
                if (errorVisible != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = errorVisible,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = EstiloApple.rojo,
                            modifier = Modifier.weight(1f)
                        )
                        if (primerProveedorDuplicado != null) {
                            Spacer(Modifier.widthIn(min = 12.dp))
                            Text(
                                text = "Abrir existente",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = EstiloApple.acento,
                                modifier = Modifier.toqueApple(enabled = !guardando) {
                                    onSeleccionarProveedorExistente(primerProveedorDuplicado.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CampoSheetIpadProveedor(
    etiqueta: String,
    valor: String,
    placeholder: String,
    idCampo: String,
    modoTeclado: ModoTecladoViora,
    colorEtiquetaExtra: Color? = null,
    tipoTeclado: KeyboardType = KeyboardType.Text,
    capitalizacion: KeyboardCapitalization = KeyboardCapitalization.None,
    tabular: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    focusRequester: FocusRequester = remember { FocusRequester() },
    onAnterior: (() -> Unit)? = null,
    onSiguiente: (() -> Unit)? = null,
    onListo: (() -> Unit)? = null,
    iconoIzquierdo: (@Composable () -> Unit)? = null,
    accionDerecha: (@Composable () -> Unit)? = null,
    onValorChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var enfocado by remember { mutableStateOf(false) }
    val controllerVioraCampo = LocalVioraKeyboardController.current
    val focusManagerCampo = LocalFocusManager.current
    val fondoCampo = when {
        enfocado -> EstiloApple.fondoTarjeta
        else -> EstiloApple.fondoPista
    }
    val bordeColor = if (enfocado) EstiloApple.acento else FDColors.Border

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colorEtiquetaExtra ?: FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(fondoCampo, RoundedCornerShape(10.dp))
                .border(
                    width = if (enfocado) 1.5.dp else 0.8.dp,
                    color = bordeColor,
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(start = 14.dp, end = if (accionDerecha != null) 6.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (iconoIzquierdo != null) {
                iconoIzquierdo()
            }
            val estadoValor = rememberTextoSincronizado(valor, onValorChange)
            BasicTextFieldAutoAjustable(
                value = estadoValor.value,
                onValueChange = { estadoValor.onValueChange(it) },
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    color = FDColors.TextPrimary,
                    fontFeatureSettings = if (tabular) "tnum" else "normal"
                ),
                singleLine = true,
                cursorBrush = SolidColor(EstiloApple.acento),
                keyboardOptions = KeyboardOptions(
                    keyboardType = tipoTeclado,
                    capitalization = capitalizacion,
                    imeAction = imeAction
                ),
                keyboardActions = KeyboardActions(
                    onNext = { onSiguiente?.invoke() },
                    onDone = { (onListo ?: onSiguiente)?.invoke() }
                ),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .onFocusChanged { enfocado = it.isFocused }
                    .vioraKeyboard(
                        idCampo = idCampo,
                        etiqueta = etiqueta.substringBefore(" ·"),
                        valorActual = estadoValor.value.text,
                        modo = modoTeclado,
                        placeholder = placeholder,
                        alCambiarValor = { estadoValor.onTextoDirecto(it) },
                        alSiguiente = onSiguiente,
                        alListo = onListo ?: if (imeAction == ImeAction.Done && onSiguiente == null) {
                            {
                                controllerVioraCampo?.cerrar()
                                focusManagerCampo.clearFocus(force = true)
                            }
                        } else null,
                        cerrarAlListo = imeAction == ImeAction.Done && onSiguiente == null
                    ),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (valor.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = EstiloApple.auxiliar.copy(fontSize = 15.sp),
                                color = FDColors.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (accionDerecha != null) {
                accionDerecha()
            } else if (valor.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoTarjeta)
                        .clickable { estadoValor.onTextoDirecto("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Limpiar $etiqueta",
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * Interpreta la condición de despacho escrita:
 * `"Despacho libre"` o vacío retorna `0.0`; montos mínimos (`"250"`, `"S/ 250.00"`, `"Mín. S/ 250"`)
 * devuelven el número positivo; cualquier texto sin número ni `"libre"` retorna `null`.
 */
private fun parsearCondicionDespacho(texto: String): Double? {
    val limpio = texto.trim()
    if (limpio.isEmpty() || limpio.contains("libre", ignoreCase = true)) {
        return 0.0
    }
    val match = Regex("""\d+(?:[.,]\d+)?""").find(limpio.replace(",", "."))
        ?: return null
    val valor = match.value.toDoubleOrNull() ?: return null
    return valor.takeIf { it >= 0.0 }
}
