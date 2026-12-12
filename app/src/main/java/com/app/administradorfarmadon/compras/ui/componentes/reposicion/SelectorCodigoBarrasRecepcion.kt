package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.verticalScroll
import compose.icons.FeatherIcons
import compose.icons.feathericons.Check
import compose.icons.feathericons.Tag
import compose.icons.feathericons.X
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compras.modelo.LoteExistenteVista
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado

/**
 * CASO B de la Recepción de Pedidos: el código escaneado no coincidió con ningún
 * producto de la orden.
 *
 * Es un PANEL superpuesto dentro de la misma ventana de la recepción (nunca un
 * diálogo): así la pantalla de recepción no puede cerrarse por accidente y el
 * teclado de la pistola sigue capturado por la pantalla.
 *
 * Pregunta dos cosas, en ese orden:
 * 1. A qué producto del pedido se asigna el código.
 * 2. A qué lote se asigna: el lote que ya tiene el ítem, uno ya registrado en
 *    inventario o el código escaneado (o uno nuevo digitado).
 *
 * Cancelar cierra SOLO este panel: la recepción conserva todo lo capturado.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectorCodigoBarrasRecepcion(
    codigo: String,
    estado: RecepcionMercaderiaEstado,
    indiceLotes: Map<String, List<LoteExistenteVista>>,
    productoSugeridoId: String? = null,
    onConfirmar: (productoId: String, loteNumero: String) -> Unit,
    onCancelar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val candidatos = remember(codigo) {
        estado.items.filter { !it.faltanteDescartado }
    }

    var productoId by remember(codigo) {
        mutableStateOf(
            productoSugeridoId?.takeIf { sugerido -> candidatos.any { it.productoId == sugerido } }
                ?: candidatos.firstOrNull()?.productoId.orEmpty()
        )
    }
    var loteElegido by remember(codigo) { mutableStateOf("") }
    var loteDigitado by remember(codigo) { mutableStateOf("") }

    val fila = candidatos.firstOrNull { it.productoId == productoId }
    val loteActual = fila?.loteNumero?.trim().orEmpty()

    // Lotes ya registrados en inventario para el producto elegido.
    val lotesConocidos = remember(fila?.productoId, indiceLotes) {
        indiceLotes.values.asSequence()
            .flatten()
            .filter { it.productoId == fila?.productoId }
            .map { it.numero.trim() }
            .filter { it.isNotBlank() && !it.equals(loteActual, ignoreCase = true) }
            .distinct()
            .toList()
    }

    val loteEfectivo = loteDigitado.trim().ifBlank { loteElegido.trim() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.62f else 0.34f))
            .despejarTecladoViora(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            shape = RoundedCornerShape(22.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── Encabezado: qué se escaneó ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Tag,
                            contentDescription = null,
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Código sin coincidencia",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Elige a qué producto y a qué lote pertenece este código",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .toqueApple { onCancelar() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = "Cancelar",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // El código escaneado, en grande y legible.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(EstiloApple.fondoPista)
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = codigo,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // ── Paso 1: a qué producto ──
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "1 · ¿A QUÉ PRODUCTO DEL PEDIDO?",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        ),
                        color = FDColors.TextTertiary
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        candidatos.forEach { item ->
                            val seleccionado = item.productoId == productoId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (seleccionado) EstiloApple.acento.copy(alpha = 0.08f)
                                        else EstiloApple.fondoPista
                                    )
                                    .border(
                                        0.5.dp,
                                        if (seleccionado) EstiloApple.acento.copy(alpha = 0.45f)
                                        else FDColors.Border,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .toqueApple {
                                        productoId = item.productoId
                                        loteElegido = ""
                                        loteDigitado = ""
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = item.productoNombre,
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = FDColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val detalle = buildList {
                                        add(item.presentacionRecibida)
                                        if (item.loteNumero.isNotBlank()) add("Lote " + item.loteNumero)
                                        val codigoFila = estado.codigoBarrasAsignadoDe(item.productoId)
                                        if (codigoFila.isNotBlank()) add("Código " + codigoFila)
                                    }.joinToString(" · ")
                                    Text(
                                        text = detalle,
                                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                        color = FDColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (seleccionado) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(EstiloApple.acento),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = FeatherIcons.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Paso 2: a qué lote ──
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "2 · ¿A QUÉ LOTE SE ASIGNA?",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        ),
                        color = FDColors.TextTertiary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val opciones = buildList {
                            add(codigo)
                            if (loteActual.isNotBlank()) add(loteActual)
                            addAll(lotesConocidos)
                        }.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.uppercase() }

                        opciones.forEach { opcion ->
                            val elegido = loteElegido.equals(opcion, ignoreCase = true) && loteDigitado.isBlank()
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (elegido) EstiloApple.acento.copy(alpha = 0.12f)
                                        else EstiloApple.fondoPista
                                    )
                                    .border(
                                        0.5.dp,
                                        if (elegido) EstiloApple.acento.copy(alpha = 0.45f)
                                        else FDColors.Border,
                                        RoundedCornerShape(50)
                                    )
                                    .toqueApple {
                                        loteElegido = opcion
                                        loteDigitado = ""
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = opcion,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (elegido) EstiloApple.acento else FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .visibleSobreTeclado(60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (loteDigitado.isBlank()) {
                            Text(
                                text = "Otro lote (digítalo aquí)",
                                style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                                color = FDColors.TextTertiary.copy(alpha = 0.7f),
                                maxLines = 1
                            )
                        }
                        BasicTextFieldAutoAjustable(
                            value = loteDigitado,
                            onValueChange = { loteDigitado = it.uppercase() },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .vioraKeyboard(
                                    idCampo = "rec_selector_otro_lote",
                                    etiqueta = "Otro lote",
                                    valorActual = loteDigitado,
                                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                                    placeholder = "Digita el lote",
                                    longitudMaxima = 60,
                                    alCambiarValor = { loteDigitado = it.uppercase() }
                                ),
                            textStyle = EstiloApple.cuerpo.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                color = FDColors.TextPrimary
                            ),
                            cursorBrush = SolidColor(EstiloApple.acento),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Done
                            )
                        )
                    }
                }

                // ── Acciones ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (loteEfectivo.isBlank()) {
                            "Sin lote: lo puedes completar antes de asentar."
                        } else {
                            "Lote " + loteEfectivo
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    BotonPastilla(
                        texto = "Cancelar",
                        onClick = onCancelar
                    )
                    BotonPastilla(
                        texto = "Asignar código",
                        principal = true,
                        habilitado = productoId.isNotBlank(),
                        onClick = { onConfirmar(productoId, loteEfectivo) }
                    )
                }
            }
        }
    }
}
