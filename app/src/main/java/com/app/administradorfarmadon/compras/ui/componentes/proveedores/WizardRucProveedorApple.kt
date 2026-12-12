package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.datos.ResultadoConsultaDoc
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConDocumentoFiscal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PanelDocumentoApple

/**
 * Alta de proveedor guiada por RUC, diseñada bajo el estándar Apple iPadOS HIG (R18, R31, R32).
 *
 * Estructura visual en tablet/escritorio:
 * - Barra superior Apple unificada (`< Cancelar`, `Nuevo proveedor · Paso 1 de 2`, `Escribir a mano →`).
 * - Columna izquierda: captura de RUC + resultado oficial de padrón (o guía de verificación activa).
 * - Columna derecha: monitor de estado/unicidad arriba + teclado numérico anclado abajo (nunca flotando en el centro).
 * - Overlay de carga Apple nativo ([CargaApple]) mientras consulta padrón o persiste en Firestore.
 *
 * @param paisIso Código ISO del país de la sesión para validación del documento.
 * @param proveedoresExistentes Directorio actual para detección en vivo de RUC duplicados.
 * @param guardando true mientras se está registrando el proveedor en Firestore.
 * @param errorGuardado Error real devuelto por coordinación/repositorio, si existe.
 * @param onBuscarRuc Acción para consultar el padrón oficial por RUC.
 * @param onCrear Alta directa cuando el padrón confirma RUC activo, habido y único.
 * @param onEscribirAMano Transición al formulario manual conservando solo un RUC no bloqueado.
 * @param onVerProveedorExistente Abre la ficha del proveedor dueño de ese RUC.
 * @param onDismiss Cierra el flujo sin guardar cambios.
 * @param modifier Modificador de layout externo.
 */
@Composable
fun WizardRucProveedorApple(
    paisIso: String,
    proveedoresExistentes: List<Proveedor>,
    guardando: Boolean,
    errorGuardado: String?,
    onBuscarRuc: (numero: String, onResultado: (ResultadoConsultaDoc) -> Unit) -> Unit,
    onCrear: (razonSocial: String, ruc: String, direccion: String) -> Unit,
    onEscribirAMano: (ruc: String) -> Unit,
    onVerProveedorExistente: (Proveedor) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var ruc by rememberSaveable { mutableStateOf("") }
    var buscando by remember { mutableStateOf(false) }
    var resultado by remember { mutableStateOf<ResultadoConsultaDoc?>(null) }
    val focusManager = LocalFocusManager.current
    val teclado = LocalSoftwareKeyboardController.current

    val rucLimpio = ruc.filter { it.isDigit() }.take(11)
    val validacionRuc = remember(rucLimpio, paisIso) {
        com.app.administradorfarmadon.compras.logica.ProveedorDocumentoValidator.evaluar(
            documentoBruto = rucLimpio,
            paisIso = paisIso,
            permiteDni = false
        )
    }
    val rucListo = validacionRuc.esValido
    val mensajeValidacionRuc = validacionRuc.mensajeEnVivo
    val ubicacion = if (paisIso.isBlank()) "Perú" else paisIso.uppercase()

    // Detección inmediata mientras se digita el RUC, sin esperar a consultar SUNAT.
    val duplicadoEnMemoria = remember(rucLimpio, proveedoresExistentes) {
        if (rucLimpio.length == 11) {
            proveedorConDocumentoFiscal(rucLimpio, null, proveedoresExistentes)
        } else {
            null
        }
    }

    // Evita que un RUC ya bloqueado (BAJA / NO HABIDO) o ya registrado se arrastre al formulario manual.
    val resultadoBloqueadoParaManual = when (val res = resultado) {
        is ResultadoConsultaDoc.Encontrado -> {
            val est = res.estado.trim()
            val cond = res.condicion.trim()
            val bloqueadoEstado = (est.isNotBlank() && !est.equals("ACTIVO", ignoreCase = true)) ||
                (cond.isNotBlank() && !cond.equals("HABIDO", ignoreCase = true))
            val bloqueadoDup = proveedorConDocumentoFiscal(res.numero, null, proveedoresExistentes) != null
            bloqueadoEstado || bloqueadoDup
        }
        else -> duplicadoEnMemoria != null
    }
    val rucSeguroParaManual = if (resultadoBloqueadoParaManual) "" else rucLimpio

    fun buscar() {
        if (!rucListo || buscando || guardando || duplicadoEnMemoria != null) return
        focusManager.clearFocus()
        teclado?.hide()
        buscando = true
        resultado = null
        onBuscarRuc(rucLimpio) { res ->
            buscando = false
            resultado = res
        }
    }

    fun agregarDigitoRuc(digito: String) {
        val soloNum = digito.filter { it.isDigit() }
        if (soloNum.isEmpty() || buscando || guardando) return
        val nuevo = (rucLimpio + soloNum).take(11)
        if (nuevo != rucLimpio) {
            ruc = nuevo
            resultado = null
        }
    }

    fun borrarDigitoRuc() {
        if (buscando || guardando || rucLimpio.isEmpty()) return
        ruc = rucLimpio.dropLast(1)
        resultado = null
    }

    PanelDocumentoApple(
        modifier = modifier
            .despejarTecladoViora(),
        color = EstiloApple.fondoAgrupado
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                BarraNavegacionWizardRuc(
                    guardando = guardando,
                    buscando = buscando,
                    onDismiss = onDismiss,
                    onEscribirAMano = { onEscribirAMano(rucSeguroParaManual) }
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val enDosColumnas = maxWidth >= 700.dp

                    val contenidoResultadoOGuia: @Composable (Modifier) -> Unit = { modCard ->
                        Column(
                            modifier = modCard,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when {
                                buscando -> {
                                    TarjetaEstadoCargaWizard(
                                        titulo = "Consultando padrón oficial ($ubicacion)…",
                                        detalle = "Verificando razón social, estado activo y condición tributaria."
                                    )
                                }

                                duplicadoEnMemoria != null && resultado == null -> {
                                    TarjetaRucYaVinculadoWizard(
                                        ruc = rucLimpio,
                                        existente = duplicadoEnMemoria,
                                        onVerExistente = { onVerProveedorExistente(duplicadoEnMemoria) }
                                    )
                                }

                                else -> when (val res = resultado) {
                                    is ResultadoConsultaDoc.Encontrado -> {
                                        val existente = remember(res.numero, proveedoresExistentes) {
                                            proveedorConDocumentoFiscal(res.numero, null, proveedoresExistentes)
                                        }
                                        TarjetaResultadoRuc(
                                            resultado = res,
                                            existente = existente,
                                            guardando = guardando,
                                            onCrear = { onCrear(res.nombreCompleto, res.numero, res.direccion) },
                                            onVerExistente = { existente?.let(onVerProveedorExistente) }
                                        )
                                    }

                                    is ResultadoConsultaDoc.NoEncontrado -> {
                                        SinResultadoRuc(
                                            titulo = "No aparece en el padrón",
                                            detalle = "El RUC $rucLimpio no devolvió datos automáticos. Puedes completar la ficha manualmente; el RUC queda precargado.",
                                            onEscribirAMano = { onEscribirAMano(rucLimpio) }
                                        )
                                    }

                                    is ResultadoConsultaDoc.Error -> {
                                        SinResultadoRuc(
                                            titulo = "No se pudo consultar el padrón",
                                            detalle = res.mensaje,
                                            onReintentar = { buscar() },
                                            onEscribirAMano = { onEscribirAMano(rucLimpio) }
                                        )
                                    }

                                    is ResultadoConsultaDoc.SinToken -> {
                                        SinResultadoRuc(
                                            titulo = "Consulta automática no disponible",
                                            detalle = res.mensaje,
                                            onEscribirAMano = { onEscribirAMano(rucLimpio) }
                                        )
                                    }

                                    null -> {
                                        TarjetaGuiaVerificacionRuc(ubicacion = ubicacion)
                                    }
                                }
                            }

                            errorGuardado?.let { motivo ->
                                BannerErrorWizardRuc(motivo = motivo)
                            }
                        }
                    }

                    if (enDosColumnas) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // COLUMNA IZQUIERDA: Captura de RUC arriba + Padrón / Guía abajo
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                TarjetaCapturaRucWizard(
                                    rucLimpio = rucLimpio,
                                    rucListo = rucListo,
                                    mensajeValidacion = mensajeValidacionRuc,
                                    ubicacion = ubicacion,
                                    buscando = buscando,
                                    guardando = guardando,
                                    bloqueadoDuplicado = duplicadoEnMemoria != null,
                                    onCambioRuc = {
                                        ruc = it.filter { c -> c.isDigit() }.take(11)
                                        resultado = null
                                    },
                                    onBuscar = { buscar() },
                                    onLimpiar = {
                                        ruc = ""
                                        resultado = null
                                    }
                                )

                                contenidoResultadoOGuia(Modifier.fillMaxWidth())
                            }

                            // COLUMNA DERECHA: Monitor de documento arriba + Teclado numérico ANCLADO abajo
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                TarjetaMonitorRucDerecha(
                                    rucLimpio = rucLimpio,
                                    rucListo = rucListo,
                                    mensajeValidacion = mensajeValidacionRuc,
                                    ubicacion = ubicacion,
                                    duplicadoEnMemoria = duplicadoEnMemoria
                                )

                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            TarjetaCapturaRucWizard(
                                rucLimpio = rucLimpio,
                                rucListo = rucListo,
                                mensajeValidacion = mensajeValidacionRuc,
                                ubicacion = ubicacion,
                                buscando = buscando,
                                guardando = guardando,
                                bloqueadoDuplicado = duplicadoEnMemoria != null,
                                onCambioRuc = {
                                    ruc = it.filter { c -> c.isDigit() }.take(11)
                                    resultado = null
                                },
                                onBuscar = { buscar() },
                                onLimpiar = {
                                    ruc = ""
                                    resultado = null
                                }
                            )

                            contenidoResultadoOGuia(Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Overlay Apple nativo al registrar proveedor desde el wizard
            androidx.compose.animation.AnimatedVisibility(
                visible = guardando,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                OverlayCargaProveedorApple(
                    titulo = "Registrando proveedor…",
                    detalle = "Verificando que el RUC y sus datos no pertenezcan a otro proveedor"
                )
            }
        }
    }
}

/** Barra superior unificada Apple para el paso inicial por RUC. */
@Composable
private fun BarraNavegacionWizardRuc(
    guardando: Boolean,
    buscando: Boolean,
    onDismiss: () -> Unit,
    onEscribirAMano: () -> Unit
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
                    .height(58.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !guardando) { onDismiss() }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Cancelar",
                        tint = if (!guardando) EstiloApple.acento else FDColors.TextTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Cancelar",
                        style = EstiloApple.cuerpo.copy(
                            color = if (!guardando) EstiloApple.acento else FDColors.TextTertiary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.5.sp
                        )
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Nuevo proveedor",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "Paso 1 de 2 · Identidad fiscal",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary
                    )
                }

                Surface(
                    onClick = { if (!guardando && !buscando) onEscribirAMano() },
                    enabled = !guardando && !buscando,
                    shape = RoundedCornerShape(99.dp),
                    color = EstiloApple.acento.copy(alpha = 0.10f),
                    border = BorderStroke(0.75.dp, EstiloApple.acento.copy(alpha = 0.28f))
                ) {
                    Text(
                        text = "Escribir a mano →",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.acento,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = EstiloApple.separador
            )
        }
    }
}

/** Tarjeta de entrada de RUC en la columna izquierda. */
@Composable
private fun TarjetaCapturaRucWizard(
    rucLimpio: String,
    rucListo: Boolean,
    mensajeValidacion: String?,
    ubicacion: String,
    buscando: Boolean,
    guardando: Boolean,
    bloqueadoDuplicado: Boolean,
    onCambioRuc: (String) -> Unit,
    onBuscar: () -> Unit,
    onLimpiar: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
        shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.indigo.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = null,
                            tint = EstiloApple.indigo,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "RUC DEL PROVEEDOR ($ubicacion)",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        ),
                        color = EstiloApple.textoSecundario
                    )
                }

                if (rucLimpio.isNotEmpty() && !buscando && !guardando) {
                    Text(
                        text = "Limpiar",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.acento,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onLimpiar() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            CampoRucApple(
                valor = rucLimpio,
                habilitado = !buscando && !guardando,
                tieneError = bloqueadoDuplicado || (rucLimpio.length >= 11 && !rucListo),
                onCambio = onCambioRuc
            )

            if (mensajeValidacion != null && !bloqueadoDuplicado) {
                Text(
                    text = mensajeValidacion,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (rucLimpio.length >= 11) EstiloApple.rojo else EstiloApple.ambar
                )
            }

            BotonPastilla(
                texto = if (buscando) "Buscando en padrón…" else "Buscar en padrón",
                onClick = onBuscar,
                principal = true,
                habilitado = rucListo && !buscando && !guardando && !bloqueadoDuplicado,
                cargando = buscando,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            )
        }
    }
}

/** Monitor de estado en tiempo real ubicado arriba a la derecha para equilibrar las 2 columnas. */
@Composable
private fun TarjetaMonitorRucDerecha(
    rucLimpio: String,
    rucListo: Boolean,
    mensajeValidacion: String?,
    ubicacion: String,
    duplicadoEnMemoria: Proveedor?
) {
    val tipoDocTexto = when {
        rucLimpio.startsWith("20") -> "Persona jurídica (RUC 20)"
        rucLimpio.startsWith("10") -> "Persona natural (RUC 10)"
        rucLimpio.isNotEmpty() -> "Padrón fiscal ($ubicacion)"
        else -> "11 dígitos requeridos"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(
            0.8.dp,
            if (duplicadoEnMemoria != null) EstiloApple.rojo.copy(alpha = 0.45f) else EstiloApple.bordeTarjeta
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Business,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "VISTA PREVIA · RUC",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        ),
                        color = EstiloApple.textoSecundario
                    )
                }

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = when {
                        duplicadoEnMemoria != null || (rucLimpio.length >= 11 && !rucListo) -> EstiloApple.rojo.copy(alpha = 0.14f)
                        rucListo -> EstiloApple.verde.copy(alpha = 0.14f)
                        else -> EstiloApple.fondoPista
                    }
                ) {
                    Text(
                        text = when {
                            duplicadoEnMemoria != null -> "Ya registrado"
                            rucListo -> "11/11 Listo"
                            rucLimpio.length >= 11 -> "RUC inválido"
                            else -> "${rucLimpio.length}/11 dígitos"
                        },
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = when {
                            duplicadoEnMemoria != null || (rucLimpio.length >= 11 && !rucListo) -> EstiloApple.rojo
                            rucListo -> EstiloApple.verde
                            else -> EstiloApple.acento
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = EstiloApple.fondoPista,
                border = BorderStroke(0.8.dp, EstiloApple.bordeSubbloque)
            ) {
                Text(
                    text = rucLimpio.ifBlank { "Digita los 11 números del RUC" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = if (rucLimpio.isBlank()) 15.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = if (rucLimpio.isBlank()) 0.sp else 2.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (rucLimpio.isBlank()) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 13.dp, horizontal = 12.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tipoDocTexto,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val tecladoEnPantalla by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
                Text(
                    text = when {
                        duplicadoEnMemoria != null -> "Vinculado a «${duplicadoEnMemoria.nombre}»"
                        rucListo -> "Libre para consultar"
                        rucLimpio.length >= 11 && mensajeValidacion != null -> "RUC no válido"
                        tecladoEnPantalla -> "Usa el teclado inferior"
                        else -> "Digita con tu teclado"
                    },
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = when {
                        duplicadoEnMemoria != null || (rucLimpio.length >= 11 && !rucListo) -> EstiloApple.rojo
                        rucListo -> EstiloApple.verde
                        else -> FDColors.TextTertiary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Teclado numérico Apple anclado en el bloque inferior derecho. */
/** Campo único de entrada del RUC con contador 0/11. */
@Composable
private fun CampoRucApple(
    valor: String,
    habilitado: Boolean,
    tieneError: Boolean,
    onCambio: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoPista,
        border = BorderStroke(
            1.dp,
            if (tieneError) EstiloApple.rojo.copy(alpha = 0.6f) else EstiloApple.bordeTarjeta
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val estadoRuc = rememberTextoSincronizado(valor, onCambio)
            BasicTextFieldAutoAjustable(
                value = estadoRuc.value,
                onValueChange = { if (habilitado) estadoRuc.onValueChange(it) },
                singleLine = true,
                enabled = habilitado,
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp,
                    fontFeatureSettings = "tnum",
                    color = EstiloApple.textoTitulo
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    autoCorrectEnabled = false
                ),
                modifier = Modifier.weight(1f),
                decorationBox = { campo ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (valor.isEmpty()) {
                            Text(
                                text = "20123456789",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 18.sp,
                                    letterSpacing = 1.5.sp
                                ),
                                color = EstiloApple.textoMuted
                            )
                        }
                        campo()
                    }
                }
            )
            Text(
                text = "${valor.length}/11",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = when {
                    tieneError -> EstiloApple.rojo
                    valor.length == 11 -> EstiloApple.verde
                    else -> EstiloApple.textoMuted
                }
            )
        }
    }
}

/** Tarjeta guía que equilibra la columna izquierda antes de ejecutar la búsqueda. */
@Composable
private fun TarjetaGuiaVerificacionRuc(ubicacion: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.8.dp, EstiloApple.bordeSubbloque)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "VALIDACIÓN AUTOMÁTICA",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                ),
                color = EstiloApple.textoSecundario
            )
            FilaCriterioRuc(
                icono = Icons.Default.VerifiedUser,
                colorIcono = EstiloApple.verde,
                titulo = "Estado activo en padrón ($ubicacion)",
                detalle = "Bloquea RUCs dados de baja o suspendidos para proteger compras."
            )
            FilaCriterioRuc(
                icono = Icons.Default.LocationOn,
                colorIcono = EstiloApple.acento,
                titulo = "Domicilio fiscal HABIDO",
                detalle = "Completa razón social y dirección oficial sin errores de tipeo."
            )
            FilaCriterioRuc(
                icono = Icons.AutoMirrored.Filled.FactCheck,
                colorIcono = EstiloApple.indigo,
                titulo = "Sin datos repetidos en la sede",
                detalle = "Verifica que RUC, nombre, teléfono y correo no pertenezcan a otra droguería."
            )
        }
    }
}

@Composable
private fun FilaCriterioRuc(
    icono: ImageVector,
    colorIcono: Color,
    titulo: String,
    detalle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colorIcono.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = colorIcono,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}

/** Tarjeta mostrada al detectar en vivo que el RUC digitado ya tiene dueño. */
@Composable
private fun TarjetaRucYaVinculadoWizard(
    ruc: String,
    existente: Proveedor,
    onVerExistente: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(1.dp, EstiloApple.ambar.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Proveedor ya registrado",
                    style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                InsigniaCapsula(
                    texto = "RUC duplicado",
                    color = EstiloApple.ambar,
                    icono = Icons.Default.WarningAmber
                )
            }
            Text(
                text = "El RUC $ruc ya está vinculado al proveedor «${existente.nombre}». No se puede crear otro con el mismo documento.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                color = FDColors.TextSecondary
            )
            BotonPastilla(
                texto = "Ver proveedor existente",
                onClick = onVerExistente,
                principal = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Tarjeta de estado de carga mientras se consulta el padrón oficial. */
@Composable
private fun TarjetaEstadoCargaWizard(titulo: String, detalle: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CargaApple(size = 26.dp, strokeWidth = 2.5.dp, color = EstiloApple.acento)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = detalle,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}

/** Tarjeta de solo lectura con lo que devolvió el padrón y acción de alta. */
@Composable
private fun TarjetaResultadoRuc(
    resultado: ResultadoConsultaDoc.Encontrado,
    existente: Proveedor?,
    guardando: Boolean,
    onCrear: () -> Unit,
    onVerExistente: () -> Unit
) {
    val estado = resultado.estado.trim()
    val condicion = resultado.condicion.trim()
    val habido = condicion.equals("HABIDO", ignoreCase = true)
    val activo = estado.equals("ACTIVO", ignoreCase = true)
    val estadoConocido = estado.isNotBlank() || condicion.isNotBlank()
    val bloqueadoPorEstado =
        (estado.isNotBlank() && !activo) || (condicion.isNotBlank() && !habido)
    val bloqueadoPorDuplicado = existente != null

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Datos del padrón",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.textoSecundario
                )
                when {
                    bloqueadoPorDuplicado -> InsigniaCapsula(
                        texto = "Ya registrado",
                        color = EstiloApple.ambar,
                        icono = Icons.Default.WarningAmber
                    )
                    bloqueadoPorEstado -> InsigniaCapsula(
                        texto = if (condicion.isNotBlank()) "$estado · $condicion" else estado,
                        color = EstiloApple.rojo,
                        icono = Icons.Default.WarningAmber
                    )
                    estadoConocido -> InsigniaCapsula(
                        texto = listOf(estado, condicion).filter { it.isNotBlank() }.joinToString(" · "),
                        color = EstiloApple.verde,
                        icono = Icons.Default.CheckCircle
                    )
                    else -> Text(
                        text = "Estado no informado",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = EstiloApple.textoMuted
                    )
                }
            }

            Text(
                text = resultado.nombreCompleto,
                style = EstiloApple.cuerpo.copy(fontSize = 17.5.sp, fontWeight = FontWeight.Bold),
                color = EstiloApple.textoTitulo
            )
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.4f), thickness = 1.dp)
            FilaDatoRuc(etiqueta = "RUC", valor = resultado.numero)
            if (resultado.direccion.isNotBlank()) {
                FilaDatoRuc(etiqueta = "Dirección fiscal", valor = resultado.direccion)
            }
            if (existente != null) {
                Text(
                    text = "Este RUC ya es el proveedor «${existente.nombre}». No se crea otro.",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.textoSecundario
                )
                BotonPastilla(
                    texto = "Ver proveedor existente",
                    onClick = onVerExistente,
                    principal = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (bloqueadoPorEstado) {
                Text(
                    text = "El padrón indica ${listOf(estado, condicion).filter { it.isNotBlank() }.joinToString(" · ")}. " +
                        "No se puede crear un proveedor con ese estado; ingresa otro RUC activo.",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.rojo
                )
            } else {
                BotonPastilla(
                    texto = if (guardando) "Creando proveedor…" else "Crear proveedor",
                    onClick = { if (!guardando) onCrear() },
                    principal = true,
                    habilitado = !guardando,
                    cargando = guardando,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun FilaDatoRuc(etiqueta: String, valor: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
            color = EstiloApple.textoMuted
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
            color = EstiloApple.textoTitulo
        )
    }
}

@Composable
private fun SinResultadoRuc(
    titulo: String,
    detalle: String,
    onReintentar: (() -> Unit)? = null,
    onEscribirAMano: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = EstiloApple.textoTitulo,
                textAlign = TextAlign.Center
            )
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = EstiloApple.textoSecundario,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onReintentar != null) {
                    BotonPastilla(
                        texto = "Reintentar",
                        onClick = onReintentar,
                        modifier = Modifier.weight(1f)
                    )
                }
                BotonPastilla(
                    texto = "Escribir a mano",
                    onClick = onEscribirAMano,
                    principal = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BannerErrorWizardRuc(motivo: String) {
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
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = EstiloApple.rojo,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = motivo,
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                color = EstiloApple.rojo
            )
        }
    }
}

/**
 * Overlay Apple reutilizable para alta y edición de proveedores mientras se guardan datos.
 *
 * @param titulo Mensaje principal de operación en curso.
 * @param detalle Explicación breve del paso en ejecución.
 */
@Composable
internal fun OverlayCargaProveedorApple(
    titulo: String,
    detalle: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 8.dp,
            modifier = Modifier.padding(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(EstiloApple.acento.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    CargaApple(
                        size = 30.dp,
                        strokeWidth = 3.dp,
                        color = EstiloApple.acento
                    )
                }
                Text(
                    text = titulo,
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = detalle,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
