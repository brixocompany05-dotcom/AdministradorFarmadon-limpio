package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*

private val PREFIJOS_PRINCIPAL = listOf("Pasillo ", "Vitrina ", "Estante ", "Nevera ", "Mostrador ")
private val PREFIJOS_SECUNDARIA = listOf("Depósito ", "Almacén ", "Reserva ", "Nevera ")

/**
 * Sección 1: Ubicación y Logística en Tienda (Apple Inset Grouped).
 *
 * Muestra la ubicación principal y secundaria en filas agrupadas continuas con
 * squircles semánticos y edición fluida inline sin popups intrusivos.
 */
@Composable
internal fun SeccionUbicacionApple(
    ubicacionPrincipal: String,
    ubicacionSecundaria: String,
    ubicacionesDisponibles: List<String>,
    onUbicacionPrincipalChange: (String) -> Unit,
    onUbicacionSecundariaChange: (String) -> Unit,
    isGuardando: Boolean = false,
    modifier: Modifier = Modifier
) {
    var editandoPrincipal by remember(ubicacionPrincipal) { mutableStateOf(false) }
    var editandoSecundaria by remember(ubicacionSecundaria) { mutableStateOf(false) }

    var inputPrincipal by remember(ubicacionPrincipal) { mutableStateOf(ubicacionPrincipal) }
    var inputSecundaria by remember(ubicacionSecundaria) { mutableStateOf(ubicacionSecundaria) }

    val catalogoOrdenado = remember(ubicacionesDisponibles) {
        ubicacionesDisponibles.filter { it.isNotBlank() }.distinct().sorted()
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "UBICACIÓN Y LOGÍSTICA EN TIENDA",
            style = EstiloApple.tituloGrupo.copy(fontSize = 11.5.sp, letterSpacing = 0.5.sp),
            color = EstiloApple.grisGrupo,
            modifier = Modifier.padding(start = 12.dp)
        )

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // ── FILA 1: UBICACIÓN PRINCIPAL (MOSTRADOR) ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Squircle verde Apple
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.verde.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Place,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Ubicación principal (Mostrador)",
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Visible en pantalla de venta rápida (POS)",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (ubicacionPrincipal.isNotBlank()) {
                            Text(
                                text = ubicacionPrincipal,
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                                color = FDColors.TextPrimary,
                                maxLines = 1
                            )
                            BotonTexto(
                                texto = if (editandoPrincipal) "Cerrar" else "Cambiar",
                                onClick = {
                                    editandoPrincipal = !editandoPrincipal
                                    if (editandoPrincipal) {
                                        inputPrincipal = ubicacionPrincipal
                                        editandoSecundaria = false
                                    }
                                }
                            )
                            if (!editandoPrincipal) {
                                BotonTexto(
                                    texto = "Desasignar",
                                    color = EstiloApple.rojo,
                                    onClick = { onUbicacionPrincipalChange("") }
                                )
                            }
                        } else {
                            Text(
                                text = "Sin asignar",
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextTertiary
                            )
                            BotonTexto(
                                texto = if (editandoPrincipal) "Cerrar" else "+ Asignar",
                                onClick = {
                                    editandoPrincipal = !editandoPrincipal
                                    if (editandoPrincipal) {
                                        inputPrincipal = ""
                                        editandoSecundaria = false
                                    }
                                }
                            )
                        }
                    }
                }

                // Editor inline de ubicación principal
                AnimatedVisibility(
                    visible = editandoPrincipal,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    EditorInlineUbicacion(
                        valorActual = inputPrincipal,
                        onValorChange = { inputPrincipal = it },
                        prefijos = PREFIJOS_PRINCIPAL,
                        catalogo = catalogoOrdenado,
                        onGuardar = {
                            val limpia = normalizarUbicacionInteligente(inputPrincipal, catalogoOrdenado)
                            onUbicacionPrincipalChange(limpia)
                            editandoPrincipal = false
                        },
                        onCancelar = { editandoPrincipal = false }
                    )
                }

                HorizontalDivider(
                    color = EstiloApple.separador.copy(alpha = 0.35f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 58.dp)
                )

                // ── FILA 2: UBICACIÓN SECUNDARIA (RESERVA) ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Squircle gris Apple
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.fondoPista),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = EstiloApple.grafito,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Ubicación secundaria (Reserva o Almacén)",
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Para lotes de respaldo fuera de anaquel",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (ubicacionSecundaria.isNotBlank()) {
                            Text(
                                text = ubicacionSecundaria,
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                                color = FDColors.TextPrimary,
                                maxLines = 1
                            )
                            BotonTexto(
                                texto = if (editandoSecundaria) "Cerrar" else "Cambiar",
                                onClick = {
                                    editandoSecundaria = !editandoSecundaria
                                    if (editandoSecundaria) {
                                        inputSecundaria = ubicacionSecundaria
                                        editandoPrincipal = false
                                    }
                                }
                            )
                            if (!editandoSecundaria) {
                                BotonTexto(
                                    texto = "Desasignar",
                                    color = EstiloApple.rojo,
                                    onClick = { onUbicacionSecundariaChange("") }
                                )
                            }
                        } else {
                            Text(
                                text = "Sin asignar",
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextTertiary
                            )
                            BotonTexto(
                                texto = if (editandoSecundaria) "Cerrar" else "+ Asignar",
                                onClick = {
                                    editandoSecundaria = !editandoSecundaria
                                    if (editandoSecundaria) {
                                        inputSecundaria = ""
                                        editandoPrincipal = false
                                    }
                                }
                            )
                        }
                    }
                }

                // Editor inline de ubicación secundaria
                AnimatedVisibility(
                    visible = editandoSecundaria,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    EditorInlineUbicacion(
                        valorActual = inputSecundaria,
                        onValorChange = { inputSecundaria = it },
                        prefijos = PREFIJOS_SECUNDARIA,
                        catalogo = catalogoOrdenado,
                        onGuardar = {
                            val limpia = normalizarUbicacionInteligente(inputSecundaria, catalogoOrdenado)
                            onUbicacionSecundariaChange(limpia)
                            editandoSecundaria = false
                        },
                        onCancelar = { editandoSecundaria = false }
                    )
                }
            }
        }
    }
}

/**
 * Editor inline expandible con prefijos y catálogo de ubicaciones.
 */
@Composable
private fun EditorInlineUbicacion(
    valorActual: String,
    onValorChange: (String) -> Unit,
    prefijos: List<String>,
    catalogo: List<String>,
    onGuardar: () -> Unit,
    onCancelar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPista.copy(alpha = 0.5f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BuscadorApple(
            texto = valorActual,
            onTextoCambiado = onValorChange,
            marcador = "Escribe pasillo, vitrina, estante o almacén…",
            modifier = Modifier.fillMaxWidth()
        )

        // Prefijos rápidos
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Prefijos:",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextTertiary
            )
            prefijos.forEach { prefijo ->
                PillSeleccion(
                    etiqueta = prefijo.trim(),
                    conteo = null,
                    seleccionado = valorActual.startsWith(prefijo, ignoreCase = true),
                    onClick = {
                        val cuerpo = prefijos.fold(valorActual) { acc, p ->
                            if (acc.startsWith(p, ignoreCase = true)) acc.removePrefix(p) else acc
                        }.trim()
                        onValorChange("$prefijo$cuerpo".trim())
                    }
                )
            }
        }

        // Catálogo existente de ubicaciones
        if (catalogo.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Existentes:",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextTertiary
                )
                catalogo.take(8).forEach { ubi ->
                    val activa = valorActual.trim().equals(ubi.trim(), ignoreCase = true)
                    PillSeleccion(
                        etiqueta = ubi,
                        conteo = null,
                        seleccionado = activa,
                        onClick = { onValorChange(ubi) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BotonTexto(texto = "Cancelar", onClick = onCancelar)
            Spacer(modifier = Modifier.width(10.dp))
            BotonPastilla(
                texto = "Guardar ubicación",
                onClick = onGuardar,
                destacado = true,
                habilitado = valorActual.isNotBlank()
            )
        }
    }
}

/**
 * Normaliza la ubicación ingresada: limpia espacios múltiples y, si coincide
 * insensible a mayúsculas con alguna del catálogo de la farmacia, adopta su grafía canónica.
 */
internal fun normalizarUbicacionInteligente(texto: String, catalogo: List<String>): String {
    val limpia = texto.trim().replace(Regex("\\s+"), " ")
    if (limpia.isBlank()) return ""
    val existente = catalogo.firstOrNull { it.trim().equals(limpia, ignoreCase = true) }
    return existente?.trim() ?: limpia
}
