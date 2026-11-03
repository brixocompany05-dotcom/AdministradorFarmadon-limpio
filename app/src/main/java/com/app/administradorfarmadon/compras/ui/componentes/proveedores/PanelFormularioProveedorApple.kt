package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.logica.ConfigNacional
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.esNombreDuplicadoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConDocumentoFiscal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PanelDocumentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ReglaDocumentoApple
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Panel de alta y edición de proveedor estilo nativo Apple Inset Grouped Form (iPadOS HIG) (R18, R22, R23, R25).
 *
 * Características del diseño Apple iPadOS / macOS:
 * - Barra de Navegación Apple Pro: botón de texto `[ Cancelar ]` a la izquierda, título nítido centrado,
 *   y acción principal en azul Apple a la derecha (`[ Guardar ]` / `[ Crear ]` o `[ Ver proveedor ]`).
 * - Tarjeta Hero de Identidad: avatar en squircle con monograma dinámico o emoji 🏢 que responde en vivo.
 * - Estructura Inset Grouped: tarjetas blancas suspendidas sobre el fondo agrupado gris de iOS.
 * - Iconografía nativa con emojis tal cual Apple dentro de squircles de colores oficiales HIG (🪪, 🏢, 👤, 📞, ✉️, 📍, 🛍️). Cero iconos Material Android.
 * - Separadores de pelo alineados al texto (`sangria = 58.dp`) sin cortar los iconos.
 * - Chips de dominio rápido horizontales para correo electrónico (cero menús emergentes de Android).
 * - Consulta debounced y botón inline al padrón oficial (SUNAT / RUC).
 * - Área de acción persistente al pie para máxima ergonomía en tablet y escritorio.
 *
 * @param proveedorEditando Instancia del [Proveedor] a modificar, o null para crear uno nuevo.
 * @param proveedoresExistentes Directorio de proveedores para detección de duplicados (SSOT R25).
 * @param guardando Indicador de guardado en curso para deshabilitar controles y mostrar spinner.
 * @param errorGuardado Mensaje de error retornado por la base de datos o lógica de negocio (R3).
 * @param simboloMoneda Símbolo oficial del contrato del cliente (Freno F3).
 * @param paisIso Código ISO del país de la sesión para la validación del padrón.
 * @param onConsultarDocumento Callback opcional para consultar el padrón nacional oficial.
 * @param onGuardar Callback invocado con los datos normalizados para persistir.
 * @param onDismiss Callback invocado para cancelar o cerrar el panel.
 * @param onSeleccionarProveedorExistente Callback para navegar al proveedor si ya existe el documento.
 * @param modifier Modificador visual externo.
 */
@Composable
fun PanelFormularioProveedorApple(
    proveedorEditando: Proveedor? = null,
    proveedoresExistentes: List<Proveedor> = emptyList(),
    guardando: Boolean = false,
    errorGuardado: String? = null,
    simboloMoneda: String = "",
    paisIso: String = "",
    onConsultarDocumento: ((tipo: String, numero: String, onResultado: (nombre: String?, direccion: String?) -> Unit) -> Unit)? = null,
    /** Búsqueda del RUC con resultado completo para el alta guiada por RUC. */
    onBuscarRuc: ((numero: String, onResultado: (com.app.administradorfarmadon.compartido.datos.ResultadoConsultaDoc) -> Unit) -> Unit)? = null,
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

    // Alta guiada por RUC: con un proveedor nuevo se empieza SOLO con el RUC.
    // El formulario completo aparece si el padrón no da resultado (o si se edita).
    var mostrarAltaPorRuc by rememberSaveable(claveEdicion) { mutableStateOf(true) }
    var rucSemilla by rememberSaveable(claveEdicion) { mutableStateOf("") }
    val buscarRuc = onBuscarRuc
    if (!esEdicion && mostrarAltaPorRuc && buscarRuc != null) {
        WizardRucProveedorApple(
            paisIso = paisIso,
            proveedoresExistentes = proveedoresExistentes,
            guardando = guardando,
            errorGuardado = errorGuardado,
            onBuscarRuc = buscarRuc,
            onCrear = { razonSocial, rucEncontrado, direccionEncontrada ->
                onGuardar(razonSocial, rucEncontrado, "", "", "", direccionEncontrada, 0.0)
            },
            onEscribirAMano = { rucEscrito ->
                rucSemilla = rucEscrito
                mostrarAltaPorRuc = false
            },
            onVerProveedorExistente = { existente -> onSeleccionarProveedorExistente(existente.id) },
            onDismiss = onDismiss,
            modifier = modifier
        )
        return
    }

    // Estados de datos del formulario
    var nombre by remember(claveEdicion) { mutableStateOf(proveedorEditando?.nombre ?: "") }
    var idFiscal by remember(claveEdicion) {
        mutableStateOf(proveedorEditando?.idFiscal ?: rucSemilla)
    }
    var contacto by remember(claveEdicion) { mutableStateOf(proveedorEditando?.contacto ?: "") }
    var telefono by remember(claveEdicion) { mutableStateOf(proveedorEditando?.telefono ?: "") }
    var email by remember(claveEdicion) { mutableStateOf(proveedorEditando?.email ?: "") }
    var direccion by remember(claveEdicion) { mutableStateOf(proveedorEditando?.direccion ?: "") }
    var montoMinimoTexto by remember(claveEdicion) {
        mutableStateOf(
            if (proveedorEditando != null && proveedorEditando.montoMinimoPedido > 0) {
                String.format(Locale.US, "%.2f", proveedorEditando.montoMinimoPedido)
            } else ""
        )
    }

    var errorMontoMinimo by remember(claveEdicion) { mutableStateOf<String?>(null) }
    var consultandoRuc by remember { mutableStateOf(false) }
    val dominiosComunes = remember { listOf("@gmail.com", "@outlook.com", "@hotmail.com", "@yahoo.com", "@drogueria.com") }

    // Memorias para no sobrescribir lo que la persona editó a mano tras la consulta
    var nombreEditadoPorUsuario by remember(claveEdicion) {
        mutableStateOf(proveedorEditando?.nombre?.isNotBlank() == true)
    }
    var direccionEditadaPorUsuario by remember(claveEdicion) {
        mutableStateOf(proveedorEditando?.direccion?.isNotBlank() == true)
    }

    val scope = rememberCoroutineScope()
    var trabajoConsultaDoc by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(claveEdicion) {
        onDispose { trabajoConsultaDoc?.cancel() }
    }

    // Reglas canónicas del documento fiscal y duplicados (SSOT R25)
    val rucLimpio = idFiscal.trim()
    val errorLecturaPais = paisIso.isBlank()
    val rucFormatoValido = ConfigNacional.longitudDocumentoValida(rucLimpio, paisIso)
    val rucValido = rucLimpio.isNotBlank() && rucFormatoValido

    val proveedorConMismoRuc = remember(rucLimpio, proveedoresExistentes) {
        if (rucFormatoValido) {
            proveedorConDocumentoFiscal(rucLimpio, proveedorEditando?.id, proveedoresExistentes)
        } else null
    }
    val esRucDuplicado = proveedorConMismoRuc != null

    val nombreLimpio = nombre.trim()
    val esNombreDuplicado = esNombreDuplicadoProveedor(nombreLimpio, proveedorEditando?.id, proveedoresExistentes)

    val formularioValido = nombreLimpio.isNotBlank() &&
        rucValido &&
        !esRucDuplicado &&
        !esNombreDuplicado &&
        errorMontoMinimo == null

    // Consulta desacoplada al padrón oficial
    val ejecutarConsultaPadron: suspend (String) -> Unit = { numero ->
        val consultar = onConsultarDocumento
        if (consultar != null && ConfigNacional.longitudDocumentoValida(numero, paisIso)) {
            try {
                consultandoRuc = true
                val tipo = ConfigNacional.tipoPorLongitud(numero, paisIso) ?: "RUC"
                consultar.invoke(tipo, numero) { nombreEncontrado, direccionEncontrada ->
                    if (numero == idFiscal.trim()) {
                        if (!nombreEditadoPorUsuario && !nombreEncontrado.isNullOrBlank()) {
                            nombre = nombreEncontrado
                        }
                        if (!direccionEditadaPorUsuario && !direccionEncontrada.isNullOrBlank()) {
                            direccion = direccionEncontrada
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("PanelFormularioApple", "Error en consulta padrón: ${e.message}")
            } finally {
                consultandoRuc = false
            }
        }
    }

    val accionConfirmar = {
        val textoMonto = montoMinimoTexto.trim()
        val montoDouble = if (textoMonto.isBlank()) 0.0
        else textoMonto.replace(',', '.').toDoubleOrNull() ?: -1.0
        if (montoDouble < 0.0) {
            errorMontoMinimo = "Escribe un monto válido (ej. 0.00 o 50.00) o déjalo en 0."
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
    }

    val textoErrorRuc = when {
        proveedorConMismoRuc != null -> "Documento ya registrado en '${proveedorConMismoRuc.nombre}'"
        rucLimpio.isNotBlank() && !rucFormatoValido ->
            "Debe cumplir el formato oficial (${ConfigNacional.descripcionDocs(paisIso)})"
        else -> null
    }

    val textoErrorNombre = if (esNombreDuplicado) {
        "Ya existe un proveedor registrado con este nombre"
    } else null

    // Contenedor continuo estilo Apple Inset Grouped
    PanelDocumentoApple(
        modifier = modifier.imePadding(),
        color = EstiloApple.fondoAgrupado
    ) {
        // ── 1. BARRA DE NAVEGACIÓN APPLE PRO ──
        BarraSuperiorFormularioProveedor(
            esEdicion = esEdicion,
            guardando = guardando,
            esRucDuplicado = esRucDuplicado,
            formularioValido = formularioValido,
            onDismiss = onDismiss,
            onVerProveedorExistente = {
                proveedorConMismoRuc?.let { onSeleccionarProveedorExistente(it.id) }
            },
            onConfirmar = accionConfirmar
        )

        // ── 2. CUERPO DEL FORMULARIO CON TARJETAS INSET GROUPED (HIG) ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // TARJETA HERO: Identidad Visual y Monograma en vivo
            HeroIdentidadProveedorApple(
                nombre = nombre,
                esEdicion = esEdicion
            )

            if (errorLecturaPais) {
                AvisoErrorLecturaPaisFormulario()
            }

            // GRUPO 1: Identidad Fiscal y Comercial
            GrupoFormularioApple(
                rotulo = "Identidad fiscal y comercial",
                notaPie = if (esEdicion) {
                    "Edita los datos guardados del proveedor. Aquí no se busca ni se consulta el padrón."
                } else {
                    "El nombre autocompleta con el padrón oficial al escribir el RUC y se usará en pedidos."
                }
            ) {
                // Fila RUC / Documento
                FilaDocumentoFiscalApple(
                    idFiscal = idFiscal,
                    onIdFiscalCambio = { nuevo ->
                        val soloDigitos = nuevo.filter { it.isDigit() }.take(15)
                        idFiscal = soloDigitos
                        // En edición NO se busca ni se consulta: solo se corrigen los
                        // datos guardados (decisión del dueño).
                        if (!esEdicion) {
                            trabajoConsultaDoc?.cancel()
                            trabajoConsultaDoc = scope.launch {
                                delay(700)
                                ejecutarConsultaPadron(soloDigitos)
                            }
                        }
                    },
                    onBuscarDocumento = {
                        trabajoConsultaDoc?.cancel()
                        trabajoConsultaDoc = null
                        scope.launch { ejecutarConsultaPadron(idFiscal.trim()) }
                    },
                    consultandoRuc = consultandoRuc,
                    paisIso = paisIso,
                    rucFormatoValido = rucFormatoValido,
                    textoErrorRuc = textoErrorRuc,
                    habilitado = !guardando,
                    mostrarConsulta = !esEdicion
                )

                ReglaDocumentoApple(sangria = 58.dp)

                // Fila Razón Social / Nombre Comercial
                FilaCampoFormularioApple(
                    valor = nombre,
                    onValorCambio = {
                        nombre = it
                        nombreEditadoPorUsuario = true
                    },
                    etiqueta = "Razón social o nombre comercial *",
                    placeholder = "Nombre con el que se identifica la droguería",
                    emoji = "🏢",
                    colorIcono = EstiloApple.acento,
                    teclado = KeyboardType.Text,
                    capitalizacion = KeyboardCapitalization.Words,
                    textoError = textoErrorNombre,
                    habilitado = !guardando
                )
            }

            // GRUPO 2: Canales de Contacto Directo
            GrupoFormularioApple(
                rotulo = "Canales de contacto directo"
            ) {
                // Fila Asesor comercial
                FilaCampoFormularioApple(
                    valor = contacto,
                    onValorCambio = { contacto = it },
                    etiqueta = "Asesor comercial",
                    placeholder = "Nombre del vendedor o representante",
                    emoji = "👤",
                    colorIcono = EstiloApple.purpura,
                    teclado = KeyboardType.Text,
                    capitalizacion = KeyboardCapitalization.Words,
                    habilitado = !guardando
                )

                ReglaDocumentoApple(sangria = 58.dp)

                // Fila Teléfono / WhatsApp
                FilaCampoFormularioApple(
                    valor = telefono,
                    onValorCambio = { telefono = it },
                    etiqueta = "Teléfono / WhatsApp",
                    placeholder = "Ej. 987654321",
                    emoji = "📞",
                    colorIcono = EstiloApple.verde,
                    teclado = KeyboardType.Phone,
                    habilitado = !guardando
                )

                ReglaDocumentoApple(sangria = 58.dp)

                // Fila Correo electrónico
                FilaCampoFormularioApple(
                    valor = email,
                    onValorCambio = { email = it },
                    etiqueta = "Correo electrónico",
                    placeholder = "pedidos@drogueria.com",
                    emoji = "✉️",
                    colorIcono = EstiloApple.indigo,
                    teclado = KeyboardType.Email,
                    habilitado = !guardando
                )

                // Chips horizontales de dominio rápido estilo Apple (Cero menús emergentes de Android)
                TiraDominiosRapidosApple(
                    dominios = dominiosComunes,
                    onDominioSeleccionado = { dominio ->
                        val usuarioParte = if (email.contains("@")) {
                            email.substringBefore("@")
                        } else {
                            email.trim()
                        }
                        email = if (usuarioParte.isNotBlank()) "$usuarioParte$dominio" else "pedidos$dominio"
                    }
                )
            }

            // GRUPO 3: Logística y Condiciones
            GrupoFormularioApple(
                rotulo = "Logística y despacho",
                notaPie = "Monto mínimo exigido para despachar pedidos (dejar en 0 si no aplica)."
            ) {
                // Fila Dirección fiscal o almacén
                FilaCampoFormularioApple(
                    valor = direccion,
                    onValorCambio = {
                        direccion = it
                        direccionEditadaPorUsuario = true
                    },
                    etiqueta = "Dirección fiscal o almacén",
                    placeholder = "Ciudad o sede de despacho",
                    emoji = "📍",
                    colorIcono = EstiloApple.ambar,
                    teclado = KeyboardType.Text,
                    capitalizacion = KeyboardCapitalization.Sentences,
                    habilitado = !guardando
                )

                ReglaDocumentoApple(sangria = 58.dp)

                // Fila Pedido mínimo
                FilaCampoFormularioApple(
                    valor = montoMinimoTexto,
                    onValorCambio = { nuevo ->
                        montoMinimoTexto = nuevo.filter { it.isDigit() || it == '.' || it == ',' }
                        errorMontoMinimo = null
                    },
                    etiqueta = "Pedido mínimo",
                    placeholder = "0.00",
                    emoji = "🛍️",
                    colorIcono = EstiloApple.turquesa,
                    teclado = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                    sufijo = if (simboloMoneda.isNotBlank()) simboloMoneda else null,
                    textoError = errorMontoMinimo,
                    habilitado = !guardando
                )
            }

            // Error de persistencia en línea (R3, R19)
            errorGuardado?.let { error ->
                BannerErrorFormularioProveedor(error = error)
            }

            // ── 3. SECCIÓN DE ACCIÓN PERSISTENTE AL PIE (ERGONOMÍA TABLET) ──
            SeccionAccionCrearProveedorApple(
                esEdicion = esEdicion,
                guardando = guardando,
                formularioValido = formularioValido,
                esRucDuplicado = esRucDuplicado,
                onVerProveedorExistente = {
                    proveedorConMismoRuc?.let { onSeleccionarProveedorExistente(it.id) }
                },
                onConfirmar = accionConfirmar,
                onDismiss = onDismiss
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Tarjeta Hero de Identidad:
 * Muestra un avatar en squircle de 68dp con esquinas redondeadas continuas y un monograma dinámico
 * o emoji 🏢 generado en tiempo real con las iniciales de la droguería/proveedor.
 */
@Composable
private fun HeroIdentidadProveedorApple(
    nombre: String,
    esEdicion: Boolean,
    modifier: Modifier = Modifier
) {
    val iniciales = remember(nombre) {
        val partes = nombre.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
        when {
            partes.isEmpty() -> ""
            partes.size == 1 -> partes[0].take(2).uppercase(Locale.getDefault())
            else -> "${partes[0].take(1)}${partes[1].take(1)}".uppercase(Locale.getDefault())
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Squircle avatar con monograma o emoji nativo
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(EstiloApple.acento.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                if (iniciales.isNotBlank()) {
                    Text(
                        text = iniciales,
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.acento
                        )
                    )
                } else {
                    Text(
                        text = "🏢",
                        fontSize = 32.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (nombre.isNotBlank()) nombre else if (esEdicion) "Editar Proveedor" else "Nuevo Proveedor",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = if (esEdicion) {
                    "Actualiza los canales de contacto y condiciones comerciales"
                } else {
                    "Ingresa los datos comerciales para habilitar compras y reposición"
                },
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.5.sp,
                    color = FDColors.TextSecondary
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

/**
 * Barra de navegación Apple Pro:
 * - A la izquierda: Botón de texto `[ Cancelar ]` en azul Apple.
 * - Al centro: Título nítido ("Nuevo proveedor" o "Editar proveedor").
 * - A la derecha: Botón principal en azul Apple (`[ Guardar ]` / `[ Crear ]` o `[ Ver proveedor ]`).
 */
@Composable
private fun BarraSuperiorFormularioProveedor(
    esEdicion: Boolean,
    guardando: Boolean,
    esRucDuplicado: Boolean,
    formularioValido: Boolean,
    onDismiss: () -> Unit,
    onVerProveedorExistente: () -> Unit,
    onConfirmar: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // A la izquierda: Botón de texto Cancelar estilo iOS
                Text(
                    text = "Cancelar",
                    style = EstiloApple.cuerpo.copy(
                        color = if (!guardando) EstiloApple.acento else FDColors.TextTertiary,
                        fontWeight = FontWeight.Normal,
                        fontSize = 16.5.sp
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !guardando, onClick = onDismiss)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )

                // Al centro: Título nítido centrado
                Text(
                    text = if (esEdicion) "Editar proveedor" else "Nuevo proveedor",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )

                // A la derecha: Botón principal con tipografía limpia Apple (sin iconos Material de Android)
                if (esRucDuplicado) {
                    BotonPastilla(
                        texto = "Ver proveedor",
                        icono = null,
                        principal = false,
                        onClick = onVerProveedorExistente
                    )
                } else {
                    BotonPastilla(
                        texto = if (esEdicion) "Guardar" else "Crear",
                        icono = null,
                        principal = true,
                        cargando = guardando,
                        habilitado = !guardando && formularioValido,
                        onClick = onConfirmar
                    )
                }
            }

            // Separador de pelo inferior de la barra de navegación
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(EstiloApple.separador)
            )
        }
    }
}

/**
 * Contenedor de Grupo Inset (Apple HIG):
 * Agrupa un rótulo en mayúsculas discretas, una tarjeta blanca suspendida con bordes redondeados y una nota al pie.
 */
@Composable
private fun GrupoFormularioApple(
    rotulo: String,
    modifier: Modifier = Modifier,
    notaPie: String? = null,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = rotulo.uppercase(),
            style = EstiloApple.tituloGrupo.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = EstiloApple.grisGrupo
            ),
            modifier = Modifier.padding(start = 16.dp, bottom = 2.dp)
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = contenido
            )
        }

        if (!notaPie.isNullOrBlank()) {
            Text(
                text = notaPie,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.5.sp,
                    color = FDColors.TextSecondary,
                    lineHeight = 16.sp
                ),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp)
            )
        }
    }
}

/**
 * Fila limpia de campo de texto nativo dentro de una tarjeta Inset Grouped:
 * Con squircle coloreado Apple y emoji nativo a la izquierda, etiqueta legible, cursor azul y soporte para error o sufijo.
 */
@Composable
private fun FilaCampoFormularioApple(
    valor: String,
    onValorCambio: (String) -> Unit,
    etiqueta: String,
    placeholder: String,
    emoji: String,
    colorIcono: Color,
    modifier: Modifier = Modifier,
    teclado: KeyboardType = KeyboardType.Text,
    capitalizacion: KeyboardCapitalization = KeyboardCapitalization.None,
    imeAction: ImeAction = ImeAction.Next,
    sufijo: String? = null,
    textoError: String? = null,
    habilitado: Boolean = true
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Squircle Icon con color representativo Apple HIG y emoji nativo
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colorIcono),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emoji,
                fontSize = 17.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = etiqueta,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = FDColors.TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (valor.isEmpty() && placeholder.isNotBlank()) {
                        Text(
                            text = placeholder,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                color = FDColors.TextTertiary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = valor,
                        onValueChange = onValorCambio,
                        enabled = habilitado,
                        singleLine = true,
                        textStyle = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                        ),
                        cursorBrush = SolidColor(EstiloApple.acento),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = teclado,
                            capitalization = capitalizacion,
                            autoCorrectEnabled = false,
                            imeAction = imeAction
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                            onDone = { focusManager.clearFocus() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }

                if (!sufijo.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = sufijo,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextSecondary
                        )
                    )
                }
            }

            if (!textoError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = textoError,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.rojo
                    )
                )
            }
        }
    }
}

/**
 * Tira horizontal de dominios rápidos Apple:
 * Permite autocompletar el correo en un toque sin abrir popups ni dropdowns pesados de Android.
 */
@Composable
private fun TiraDominiosRapidosApple(
    dominios: List<String>,
    onDominioSeleccionado: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 58.dp, end = 14.dp, top = 2.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Rápido:",
            style = EstiloApple.auxiliar.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = FDColors.TextTertiary
            )
        )

        dominios.forEach { dominio ->
            Surface(
                onClick = { onDominioSeleccionado(dominio) },
                shape = RoundedCornerShape(8.dp),
                color = EstiloApple.fondoPista,
                border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                modifier = Modifier.height(26.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = dominio,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.acento
                        )
                    )
                }
            }
        }
    }
}

/**
 * Fila de documento fiscal (RUC / Cédula / CIF) especializada para Apple Inset Form:
 * Incluye icono squircle en índigo con emoji 🪪, micro-spinner de consulta y botón pastilla `[ 🔍 Padrón ]`.
 *
 * @param mostrarConsulta false en EDICIÓN: se editan los datos guardados, sin buscar
 *   ni consultar el padrón (decisión del dueño).
 */
@Composable
private fun FilaDocumentoFiscalApple(
    idFiscal: String,
    onIdFiscalCambio: (String) -> Unit,
    onBuscarDocumento: () -> Unit,
    consultandoRuc: Boolean,
    paisIso: String,
    rucFormatoValido: Boolean,
    textoErrorRuc: String?,
    habilitado: Boolean,
    mostrarConsulta: Boolean = true,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Squircle Icon índigo oficial Apple con emoji nativo
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(EstiloApple.indigo),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (consultandoRuc) "⏳" else "🪪",
                fontSize = 17.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (consultandoRuc) {
                    "Documento fiscal (consultando padrón...)"
                } else {
                    "Documento fiscal (${ConfigNacional.descripcionDocs(paisIso)}) *"
                },
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (consultandoRuc) EstiloApple.acento else FDColors.TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                if (idFiscal.isEmpty()) {
                    Text(
                        text = "Número de RUC / documento",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            color = FDColors.TextTertiary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = idFiscal,
                    onValueChange = onIdFiscalCambio,
                    enabled = habilitado,
                    singleLine = true,
                    textStyle = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }

            if (!textoErrorRuc.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = textoErrorRuc,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.rojo
                    )
                )
            }
        }

        if (mostrarConsulta) {
            Spacer(modifier = Modifier.width(10.dp))
            // Botón pastilla Apple para consultar el padrón oficial (solo al crear).
            BotonPastilla(
                texto = if (consultandoRuc) "Buscando..." else "Padrón",
                onClick = onBuscarDocumento,
                destacado = true,
                habilitado = rucFormatoValido && habilitado && !consultandoRuc,
                cargando = consultandoRuc,
                modifier = Modifier.height(34.dp)
            )
        }
    }
}

/**
 * Sección de acción persistente al pie:
 * Garantiza ergonomía en tabletas iPad y pantallas táctiles al tener el botón de confirmación
 * y su explicación oficial siempre al alcance al terminar de llenar los campos.
 */
@Composable
private fun SeccionAccionCrearProveedorApple(
    esEdicion: Boolean,
    guardando: Boolean,
    formularioValido: Boolean,
    esRucDuplicado: Boolean,
    onVerProveedorExistente: () -> Unit,
    onConfirmar: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (esRucDuplicado) {
            BotonPastilla(
                texto = "Ver proveedor existente con este RUC",
                icono = null,
                principal = true,
                onClick = onVerProveedorExistente,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            )
        } else {
            BotonPastilla(
                texto = if (esEdicion) "Guardar cambios" else "Registrar proveedor",
                icono = null,
                principal = true,
                cargando = guardando,
                habilitado = !guardando && formularioValido,
                onClick = onConfirmar,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            )
        }

        Text(
            text = if (esEdicion) {
                "Los cambios se actualizarán de inmediato en órdenes y fichas activas."
            } else {
                "Al registrar el proveedor, estará listo para vincular productos y recibir pedidos."
            },
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                color = FDColors.TextTertiary
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

/**
 * Aviso discreto cuando no se pudo determinar el país de la sesión para validación automática.
 */
@Composable
private fun AvisoErrorLecturaPaisFormulario() {
    Surface(
        color = TokensFarmadon.colores.estadoAlerta.copy(alpha = 0.08f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, TokensFarmadon.colores.estadoAlerta.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "⚠️",
                fontSize = 15.sp
            )
            Text(
                text = "No se pudo detectar el país; revisa el formato del documento manualmente.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextPrimary
            )
        }
    }
}

/**
 * Banner de error de persistencia real estilo Apple (R3, R19).
 */
@Composable
private fun BannerErrorFormularioProveedor(error: String) {
    Surface(
        color = EstiloApple.rojo.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "⚠️",
                fontSize = 16.sp
            )
            Text(
                text = error,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = EstiloApple.rojo,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
