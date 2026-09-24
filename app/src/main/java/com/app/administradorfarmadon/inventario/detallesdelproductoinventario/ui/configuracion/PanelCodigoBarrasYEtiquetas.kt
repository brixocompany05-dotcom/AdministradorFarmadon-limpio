package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CodigoEtiquetaRegla
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionEtiquetas
import com.app.administradorfarmadon.ventas.compartido.logica.VerdadPapel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Sub-módulo 5: Generador e Impresor de Códigos de Barra y Etiquetas Comerciales.
 * Directo, sin opciones falsas de almacén, enfocado 100% en etiquetas de venta al público.
 */
@Composable
fun PanelCodigoBarrasYEtiquetas(
    producto: MoldeProductos,
    onCodigoChange: (String) -> Unit,
    onGenerarCodigoUnico: suspend () -> String = { "" },
    onVerificarDuplicadoCodigo: suspend (String) -> String? = { null },
    onMarcarEtiquetaImpresa: () -> Unit = {},
    modifier: Modifier = Modifier,
    isGuardando: Boolean = false
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val codigoActual = remember(producto.codigo) {
        producto.codigo.trim()
    }

    var inputCodigo by remember(codigoActual) { mutableStateOf(codigoActual) }
    var errorDuplicado by remember { mutableStateOf<String?>(null) }
    var isGenerandoCodigo by remember { mutableStateOf(false) }

    var cantidadCopias by remember { mutableIntStateOf(1) }

    // Presentaciones con precio real > 0
    val presentacionesValidas = remember(producto.presentaciones, FDColors.isDark) {
        producto.presentaciones.filter { it.precioventa > 0 }
    }

    var presentacionSeleccionada by remember(presentacionesValidas) {
        mutableStateOf(presentacionesValidas.firstOrNull())
    }

    var modoEdicionCodigo by remember { mutableStateOf(false) }

    LaunchedEffect(inputCodigo) {
        val limpio = inputCodigo.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase()
        if (limpio.isNotBlank() && limpio != codigoActual) {
            delay(500)
            val conflicto = onVerificarDuplicadoCodigo(limpio)
            if (conflicto != null) {
                errorDuplicado = conflicto
            } else {
                errorDuplicado = null
                onCodigoChange(limpio)
            }
        } else if (limpio.isBlank() && codigoActual.isNotBlank()) {
            errorDuplicado = null
        } else {
            errorDuplicado = null
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ── 1. CÓDIGO DE BARRAS (UNA SOLA LÍNEA LIMPIA) ──
        Surface(
            color = FDColors.SurfaceElevated,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(0.5.dp, if (errorDuplicado != null) FDColors.Error else FDColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCode,
                            contentDescription = null,
                            tint = if (codigoActual.isNotBlank()) FDColors.Primary else FDColors.Warning,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = if (codigoActual.isNotBlank()) "Código: $codigoActual" else "—",
                                style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp, color = FDColors.TextPrimary)
                            )
                            if (errorDuplicado != null) {
                                Text(
                                    text = "En uso por: $errorDuplicado",
                                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.Error, fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (codigoActual.isBlank()) {
                            Button(
                                onClick = {
                                    if (!isGenerandoCodigo) {
                                        isGenerandoCodigo = true
                                        coroutineScope.launch {
                                            val nuevo = onGenerarCodigoUnico()
                                            if (nuevo.isNotBlank()) {
                                                inputCodigo = nuevo
                                                onCodigoChange(nuevo)
                                            }
                                            isGenerandoCodigo = false
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FDColors.Primary,
                                    contentColor = FDColors.PrimaryText
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = if (isGenerandoCodigo) "Generando..." else "Generar FMD",
                                        style = FDType.Caption.copy(
                                            fontWeight = FontWeight.Bold, 
                                            fontSize = 11.sp,
                                            color = Color.Unspecified
                                        )
                                    )
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { modoEdicionCodigo = !modoEdicionCodigo },
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.5.dp, FDColors.Border),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(
                                    text = if (modoEdicionCodigo) "Cerrar" else "Cambiar",
                                    style = FDType.Caption.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                )
                            }
                        }
                    }
                }

                // Campo desplegable solo si el usuario pide cambiar el código
                if (modoEdicionCodigo) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputCodigo,
                            onValueChange = { nuevo ->
                                inputCodigo = nuevo.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase()
                            },
                            placeholder = { Text("Escanear o escribir nuevo código", style = FDType.Caption) },
                            singleLine = true,
                            textStyle = FDType.Body.copy(fontSize = 12.5.sp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(6.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FDColors.Primary,
                                unfocusedBorderColor = FDColors.Border
                            )
                        )

                        Button(
                            onClick = {
                                if (!isGenerandoCodigo) {
                                    isGenerandoCodigo = true
                                    coroutineScope.launch {
                                        val nuevo = onGenerarCodigoUnico()
                                        if (nuevo.isNotBlank()) {
                                            inputCodigo = nuevo
                                            onCodigoChange(nuevo)
                                        }
                                        isGenerandoCodigo = false
                                    }
                                }
                            },
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = FDColors.Surface, contentColor = FDColors.TextPrimary),
                            border = BorderStroke(0.5.dp, FDColors.Border),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, tint = FDColors.Primary, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        // ── 2. SELECCIÓN DE PRESENTACIÓN COMERCIAL ──
        if (presentacionesValidas.isEmpty()) {
            Surface(
                color = FDColors.Warning.copy(alpha = 0.08f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Info, null, tint = FDColors.Warning, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Este producto aún no tiene precio de venta. Asigna su precio en la pestaña \"Precios\" para poder imprimir etiquetas comerciales.",
                        style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "PRESENTACIÓN A ETIQUETAR:",
                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = FDColors.TextSecondary)
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presentacionesValidas.forEach { pres ->
                        val isPresSelected = presentacionSeleccionada == pres
                        Surface(
                            color = if (isPresSelected) FDColors.Primary.copy(alpha = 0.15f) else FDColors.Surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (isPresSelected) FDColors.Primary else FDColors.Border),
                            modifier = Modifier
                                .clickable { presentacionSeleccionada = pres }
                                .bounceClick()
                        ) {
                            Text(
                                text = "${pres.nombre.ifBlank { "Presentación" }} (${MonedaHelper.formatearSimple(pres.precioventa)})",
                                style = FDType.Caption.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (isPresSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isPresSelected) FDColors.Primary else FDColors.TextSecondary
                                ),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // ── 3. COPIAS (la etiqueta siempre sale en estándar 50x30) ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Copias:", style = FDType.Caption, color = FDColors.TextSecondary)
            IconButton(
                onClick = { if (cantidadCopias > 1) cantidadCopias-- },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Default.Remove, null, tint = FDColors.TextPrimary, modifier = Modifier.size(14.dp))
            }
            Text(
                text = "$cantidadCopias",
                style = FDType.Heading3.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
            )
            IconButton(
                onClick = { if (cantidadCopias < 50) cantidadCopias++ },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Default.Add, null, tint = FDColors.TextPrimary, modifier = Modifier.size(14.dp))
            }
        }

        // ── 4. TARJETA DE VISTA PREVIA ADAPTADA AL TEMA ──
        Surface(
            color = FDColors.SurfaceElevated,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tituloEtiqueta = if (presentacionSeleccionada != null) {
                    "${producto.nombre.ifBlank { "Producto" }} (${presentacionSeleccionada?.nombre})"
                } else {
                    producto.nombre.ifBlank { "Producto" }
                }

                // Mismo código que saldrá impreso (una sola regla, cero sorpresas).
                val codigoParaEtiqueta = if (presentacionSeleccionada == null) ""
                else com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CodigoEtiquetaRegla.codigoFinal(
                    codigoActual, producto.presentaciones, presentacionSeleccionada!!
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tituloEtiqueta,
                                style = FDType.Heading3.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary),
                                maxLines = 1
                            )
                            // R12: la etiqueta solo imprime datos reales; si no hay
                            // concentración ni ubicación, muestra el envase (siempre real).
                            Text(
                                text = listOfNotNull(
                                    producto.concentracion.ifBlank { null },
                                    producto.ubicacion.ifBlank { null }?.let { "Ubic: $it" }
                                ).joinToString(" · ").ifBlank { producto.empaque.ifBlank { "Producto" } },
                                style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary),
                                maxLines = 1
                            )
                        }

                        if (presentacionSeleccionada != null && presentacionSeleccionada!!.precioventa > 0) {
                            Text(
                                text = MonedaHelper.formatearSimple(presentacionSeleccionada!!.precioventa),
                                style = FDType.Heading3.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = FDColors.Success)
                            )
                        } else {
                            Text(
                                text = "Sin precio",
                                style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextTertiary)
                            )
                        }
                    }

                    // Código de barras Canvas adaptado al tema
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (codigoParaEtiqueta.isNotBlank()) {
                            BarcodeCanvas(
                                codigo = codigoParaEtiqueta,
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .fillMaxHeight(),
                                barColor = FDColors.TextPrimary
                            )
                        } else {
                            Text(
                                text = "[ Código no asignado ]",
                                style = FDType.Caption.copy(color = FDColors.TextTertiary, fontSize = 11.sp)
                            )
                        }
                    }

                    if (codigoParaEtiqueta.isNotBlank()) {
                        Text(
                            text = codigoParaEtiqueta,
                            style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = FDColors.TextPrimary),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
            }
        }

        // ─ 5. IMPRESIÓN DIRECTA (solo Bluetooth de la caja, nada de PDF) ──
        // Regla única de unicidad (R15): si dos presentaciones saldrían con el mismo
        // código —o alguna no tiene código— NO se ofrece imprimir: se dice la verdad
        // antes de gastar papel y se explica cómo arreglarlo. El botón nace bloqueado.
        val conflictoCodigos = remember(producto.codigo, producto.presentaciones) {
            CodigoEtiquetaRegla.conflictoDeUnicidad(producto, exigirCodigo = true)
        }
        val puedeImprimir = conflictoCodigos == null && codigoActual.isNotBlank() && errorDuplicado == null && presentacionSeleccionada != null && presentacionSeleccionada!!.precioventa > 0
        val puedeImprimirTodas = conflictoCodigos == null && codigoActual.isNotBlank() && errorDuplicado == null && presentacionesValidas.size > 1
        // Si no hay impresora, los botones nacen bloqueados con su motivo:
        // jamás se ofrece un camino que se sabe imposible.
        val hayImpresora = ImpresionPrefs.tieneImpresora

        var imprimiendoEtiqueta by remember { mutableStateOf(false) }
        var avisoEtiqueta by remember { mutableStateOf<String?>(null) }
        var avisoEtiquetaError by remember { mutableStateOf(false) }

        fun avisarEtiqueta(texto: String, error: Boolean = false) {
            avisoEtiqueta = texto
            avisoEtiquetaError = error
        }

        if (!hayImpresora) {
            Surface(
                color = FDColors.Primary.copy(alpha = 0.06f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Para imprimir, configura tu impresora en Configuración > Preferencias de la Terminal.",
                    modifier = Modifier.padding(10.dp),
                    style = FDType.Caption,
                    color = FDColors.TextPrimary
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        if (conflictoCodigos != null) {
            Surface(
                color = FDColors.Warning.copy(alpha = 0.10f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "No se puede imprimir todavía",
                        style = FDType.Caption.copy(fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        conflictoCodigos,
                        style = FDType.Caption,
                        color = FDColors.TextSecondary,
                        lineHeight = FDType.Caption.lineHeight
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (presentacionesValidas.size > 1) {
            OutlinedButton(
                onClick = {
                    if (!puedeImprimirTodas || imprimiendoEtiqueta || !hayImpresora) return@OutlinedButton
                    imprimiendoEtiqueta = true
                    avisarEtiqueta("")
                    coroutineScope.launch {
                        try {
                            val pedidos = presentacionesValidas.map { pres ->
                                ImpresionEtiquetas.Pedido(
                                    "${producto.nombre} (${pres.nombre})",
                                    com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CodigoEtiquetaRegla.codigoFinal(producto, pres),
                                    pres.precioventa,
                                    producto.concentracion
                                )
                            }
                            when (val r = ImpresionEtiquetas.imprimir(context, pedidos)) {
                                is ImpresionEtiquetas.Resultado.Ok -> {
                                    onMarcarEtiquetaImpresa()
                                    // Verdad del papel: la impresora aceptó los datos; el papel
                                    // lo confirma la persona. Nunca "impresas" (R3/VerdadPapel).
                                    avisarEtiqueta(VerdadPapel.textoEnviadoCorto())
                                }
                                is ImpresionEtiquetas.Resultado.Fallo ->
                                    avisarEtiqueta(r.mensaje, true)
                                is ImpresionEtiquetas.Resultado.Sistema ->
                                    avisarEtiqueta("Configura tu impresora en Configuración > Preferencias de la Terminal.", true)
                            }
                        } finally {
                            imprimiendoEtiqueta = false
                        }
                    }
                },
                enabled = puedeImprimirTodas && !imprimiendoEtiqueta && hayImpresora,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (puedeImprimirTodas) FDColors.Primary else FDColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .bounceClick()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (imprimiendoEtiqueta) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FDColors.Primary)
                    } else {
                        Icon(Icons.Default.Print, null, tint = if (puedeImprimirTodas && hayImpresora) FDColors.Primary else FDColors.TextTertiary, modifier = Modifier.size(16.dp))
                    }
                    Text("Imprimir todas las presentaciones (${presentacionesValidas.size})", style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (puedeImprimirTodas && hayImpresora) FDColors.Primary else FDColors.TextTertiary))
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Button(
            onClick = {
                if (!puedeImprimir || imprimiendoEtiqueta || !hayImpresora) return@Button
                imprimiendoEtiqueta = true
                avisarEtiqueta("")
                coroutineScope.launch {
                    try {
                        val sel = presentacionSeleccionada ?: return@launch
                        val pedidos = List(cantidadCopias.coerceIn(1, 50)) {
                            ImpresionEtiquetas.Pedido(
                                "${producto.nombre} (${sel.nombre})",
                                CodigoEtiquetaRegla.codigoFinal(producto, sel),
                                sel.precioventa,
                                producto.concentracion
                            )
                        }
                        when (val r = ImpresionEtiquetas.imprimir(context, pedidos)) {
                            is ImpresionEtiquetas.Resultado.Ok -> {
                                onMarcarEtiquetaImpresa()
                                avisarEtiqueta(VerdadPapel.textoEnviadoCorto())
                            }
                            is ImpresionEtiquetas.Resultado.Fallo ->
                                avisarEtiqueta(r.mensaje, true)
                            is ImpresionEtiquetas.Resultado.Sistema ->
                                avisarEtiqueta("Configura tu impresora en Configuración > Preferencias de la Terminal.", true)
                        }
                    } finally {
                        imprimiendoEtiqueta = false
                    }
                }
            },
            enabled = puedeImprimir && !imprimiendoEtiqueta && hayImpresora,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = FDColors.Primary,
                contentColor = FDColors.PrimaryText,
                disabledContainerColor = FDColors.SurfaceElevated,
                disabledContentColor = FDColors.TextTertiary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .bounceClick()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (imprimiendoEtiqueta) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Print, null, modifier = Modifier.size(16.dp))
                }
                Text("Imprimir ($cantidadCopias)", style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = Color.Unspecified))
            }
        }

        // Aviso visible donde ocurre: éxito real o causa real con su salida.
        if (!avisoEtiqueta.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = if (avisoEtiquetaError) FDColors.Error.copy(alpha = 0.08f) else FDColors.Success.copy(alpha = 0.08f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    (if (avisoEtiquetaError) FDColors.Error else FDColors.Success).copy(alpha = 0.3f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    avisoEtiqueta!!,
                    modifier = Modifier.padding(10.dp),
                    style = FDType.Caption,
                    color = FDColors.TextPrimary
                )
            }
        }
    }
}
