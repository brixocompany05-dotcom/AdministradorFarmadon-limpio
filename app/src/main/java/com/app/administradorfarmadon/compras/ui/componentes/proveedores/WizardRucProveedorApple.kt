package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.datos.ResultadoConsultaDoc
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConDocumentoFiscal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PanelDocumentoApple

/**
 * Alta de proveedor guiada por RUC, estilo Apple.
 *
 * Paso 1 (único campo): se escribe el RUC. Con 11 dígitos se enciende "Buscar".
 * Paso 2: se consulta el padrón con una transición suave (el botón pasa a
 * "Buscando…" y no se puede repetir).
 * Paso 3: si aparece, se muestra una tarjeta de **solo lectura** con razón
 * social, RUC, dirección, estado y condición, y desde ahí se crea el proveedor.
 * Si no aparece o falla, se explica el motivo y se pasa al formulario manual con
 * el RUC ya escrito (nunca se pierde lo digitado).
 *
 * Reglas de negocio del alta:
 * - RUC ya registrado → no se crea otro; se ofrece abrir el existente.
 * - RUC NO HABIDO o estado distinto de ACTIVO → se avisa y **no se deja crear**.
 * - Nunca se inventa el estado: si el padrón no lo informa, se dice así.
 *
 * @param paisIso País de la sesión (para el formato del documento).
 * @param proveedoresExistentes Proveedores de la sede (detección de duplicados).
 * @param guardando true mientras se persiste el proveedor.
 * @param errorGuardado Causa real del fallo al guardar, si la hay.
 * @param onBuscarRuc Consulta del padrón con resultado completo.
 * @param onCrear Alta directa desde la tarjeta de resultado.
 * @param onEscribirAMano Pasa al formulario manual conservando el RUC.
 * @param onVerProveedorExistente Abre la ficha del proveedor ya registrado.
 * @param onDismiss Cierra el alta sin guardar.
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
    val rucListo = rucLimpio.length == 11
    val ubicacion = if (paisIso.isBlank()) "Perú" else paisIso.uppercase()

    fun buscar() {
        if (!rucListo || buscando) return
        focusManager.clearFocus()
        teclado?.hide()
        buscando = true
        resultado = null
        onBuscarRuc(rucLimpio) { res ->
            buscando = false
            resultado = res
        }
    }

    PanelDocumentoApple(
        modifier = modifier.imePadding(),
        color = EstiloApple.fondoAgrupado
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CabeceraAltaProveedor(
                guardando = guardando,
                onDismiss = onDismiss
            )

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
                    Text(
                        text = "RUC del proveedor",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = EstiloApple.textoSecundario
                    )
                    CampoRucApple(
                        valor = rucLimpio,
                        habilitado = !buscando && !guardando,
                        onCambio = {
                            ruc = it.filter { c -> c.isDigit() }.take(11)
                            resultado = null
                        },
                        onBuscar = { buscar() }
                    )
                    BotonPastilla(
                        texto = if (buscando) "Buscando…" else "Buscar",
                        onClick = { buscar() },
                        principal = true,
                        habilitado = rucListo && !buscando && !guardando,
                        cargando = buscando,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Se consulta el padrón oficial de $ubicacion. Si no aparece, escribes los datos a mano.",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = EstiloApple.textoMuted
                    )
                    // Salida SIEMPRE disponible: nunca hay un callejón sin salida
                    // (documento que no es RUC, padrón caído o nombre ya existente).
                    Text(
                        text = "Escribir los datos a mano",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        color = EstiloApple.acento,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !guardando) { onEscribirAMano(rucLimpio) }
                            .padding(vertical = 2.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = resultado != null || errorGuardado != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (val res = resultado) {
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
                                detalle = "El RUC ${rucLimpio} no está registrado o no se pudo leer. " +
                                    "Puedes escribir los datos a mano; el RUC queda puesto.",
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

                        null -> Unit
                    }
                    errorGuardado?.let { motivo ->
                        Text(
                            text = motivo,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.rojo,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

/** Barra superior del alta: título y salida clara sin guardar. */
@Composable
private fun CabeceraAltaProveedor(
    guardando: Boolean,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "Nuevo proveedor",
                style = EstiloApple.cuerpo.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                color = EstiloApple.textoTitulo
            )
            Text(
                text = "Empieza por el RUC",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = EstiloApple.textoSecundario
            )
        }
        BotonPastilla(
            texto = "Cancelar",
            onClick = { if (!guardando) onDismiss() },
            habilitado = !guardando
        )
    }
}

/** Campo único del alta: solo números, once dígitos, con la lupa del teclado. */
@Composable
private fun CampoRucApple(
    valor: String,
    habilitado: Boolean,
    onCambio: (String) -> Unit,
    onBuscar: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoPista,
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BasicTextField(
                value = valor,
                onValueChange = { if (habilitado) onCambio(it) },
                singleLine = true,
                enabled = habilitado,
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.5.sp,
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
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                color = if (valor.length == 11) EstiloApple.acento else EstiloApple.textoMuted
            )
        }
    }
}

/**
 * Tarjeta de solo lectura con lo que devolvió el padrón y la acción de alta.
 * Si el RUC ya existe o no está habido, no deja crear y explica por qué.
 */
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
    // Cualquiera de los dos datos que no esté en regla frena el alta: un RUC
    // ACTIVO pero NO HABIDO tampoco sirve para comprar (R3, R13).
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
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.textoSecundario
                )
                when {
                    bloqueadoPorDuplicado -> InsigniaCapsula(
                        texto = "Ya registrado",
                        color = EstiloApple.ambar,
                        icono = Icons.Default.Warning
                    )
                    bloqueadoPorEstado -> InsigniaCapsula(
                        texto = if (condicion.isNotBlank()) condicion else estado,
                        color = EstiloApple.rojo,
                        icono = Icons.Default.Warning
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
                style = EstiloApple.cuerpo.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = EstiloApple.textoTitulo
            )
            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.4f), thickness = 1.dp)
            FilaDatoRuc(etiqueta = "RUC", valor = resultado.numero)
            if (resultado.direccion.isNotBlank()) {
                FilaDatoRuc(etiqueta = "Dirección", valor = resultado.direccion)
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
                        "No se puede crear un proveedor con ese estado; regulariza el RUC en SUNAT.",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.textoSecundario
                )
            } else {
                BotonPastilla(
                    texto = if (guardando) "Creando…" else "Crear proveedor",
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

/** Fila de dato de solo lectura: etiqueta pequeña y valor legible. */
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
            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
            color = EstiloApple.textoTitulo
        )
    }
}

/**
 * Salida honesta cuando no hay resultado: motivo real y paso al formulario
 * manual con el RUC conservado.
 */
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
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        shadowElevation = if (FDColors.isDark) 0.dp else 1.dp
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
            if (onReintentar != null) {
                BotonPastilla(
                    texto = "Reintentar",
                    onClick = onReintentar,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            BotonPastilla(
                texto = "Escribir los datos a mano",
                onClick = onEscribirAMano,
                principal = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
