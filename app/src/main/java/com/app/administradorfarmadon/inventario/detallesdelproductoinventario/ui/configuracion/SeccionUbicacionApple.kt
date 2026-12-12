package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*

/**
 * Sección de Ubicación del producto en tienda (flujo progresivo humano).
 *
 * 1. Pregunta de forma directa dónde se ubicará la mercancía del producto (+ Agregar).
 * 2. Una vez asignado el sitio principal, aparece suavemente la opción de agregar
 *    un sitio de reserva adicional.
 * 3. Permite editar con un toque o quitar con un toque, evitando duplicados entre
 *    sitio principal y reserva o nombres repetidos en el catálogo.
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

    val catalogoOrdenado = remember(ubicacionesDisponibles) {
        ubicacionesDisponibles
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sorted()
    }

    val mostrarReserva = ubicacionPrincipal.isNotBlank() || ubicacionSecundaria.isNotBlank()

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = EstiloApple.sombraPanel,
                spotColor = EstiloApple.sombraPanel
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Ubicación del producto",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextSecondary
            )

            // ── SITIO PRINCIPAL ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EstiloApple.fondoPista),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Place,
                        contentDescription = null,
                        tint = if (ubicacionPrincipal.isNotBlank()) EstiloApple.acento else FDColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (ubicacionPrincipal.isNotBlank()) {
                            "Sitio en tu negocio"
                        } else {
                            "¿Dónde se ubicará la mercancía?"
                        },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (ubicacionPrincipal.isNotBlank()) {
                            "Toca para cambiar o × para quitar"
                        } else {
                            "Para encontrarlo rápido al vender"
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (ubicacionPrincipal.isNotBlank()) {
                    UbicacionBadge(
                        ubicacion = ubicacionPrincipal,
                        habilitado = !isGuardando,
                        onCambiar = {
                            editandoPrincipal = true
                            editandoSecundaria = false
                        },
                        onQuitar = { onUbicacionPrincipalChange("") }
                    )
                } else {
                    BotonAgregarUbicacion(
                        habilitado = !isGuardando,
                        onClick = {
                            editandoPrincipal = true
                            editandoSecundaria = false
                        }
                    )
                }
            }

            // ── SITIO DE RESERVA (APARECE PROGRESIVAMENTE TRAS ELEGIR EL PRINCIPAL) ──
            AnimatedVisibility(
                visible = mostrarReserva,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(
                        color = EstiloApple.separador.copy(alpha = 0.35f),
                        thickness = 1.dp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(EstiloApple.fondoPista),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Inventory2,
                                contentDescription = null,
                                tint = if (ubicacionSecundaria.isNotBlank()) EstiloApple.acento else FDColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (ubicacionSecundaria.isNotBlank()) {
                                    "Sitio de reserva"
                                } else {
                                    "¿Tienes un sitio de reserva más?"
                                },
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Opcional · para cajas extra o almacén aparte",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (ubicacionSecundaria.isNotBlank()) {
                            UbicacionBadge(
                                ubicacion = ubicacionSecundaria,
                                habilitado = !isGuardando,
                                onCambiar = {
                                    editandoSecundaria = true
                                    editandoPrincipal = false
                                },
                                onQuitar = { onUbicacionSecundariaChange("") }
                            )
                        } else {
                            BotonAgregarUbicacion(
                                habilitado = !isGuardando,
                                onClick = {
                                    editandoSecundaria = true
                                    editandoPrincipal = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (editandoPrincipal) {
        DialogoAsignarUbicacionApple(
            titulo = "¿Dónde se ubicará este producto?",
            subtitulo = "Elige un sitio guardado o escribe uno nuevo",
            valorInicial = ubicacionPrincipal,
            ubicacionExcluida = ubicacionSecundaria,
            catalogo = catalogoOrdenado,
            onGuardar = { nueva ->
                onUbicacionPrincipalChange(nueva)
                editandoPrincipal = false
            },
            onDescartar = { editandoPrincipal = false }
        )
    }

    if (editandoSecundaria) {
        DialogoAsignarUbicacionApple(
            titulo = "Sitio de reserva",
            subtitulo = "Elige otro sitio distinto al principal o escribe uno nuevo",
            valorInicial = ubicacionSecundaria,
            ubicacionExcluida = ubicacionPrincipal,
            catalogo = catalogoOrdenado,
            onGuardar = { nueva ->
                onUbicacionSecundariaChange(nueva)
                editandoSecundaria = false
            },
            onDescartar = { editandoSecundaria = false }
        )
    }
}

@Composable
private fun BotonAgregarUbicacion(
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .background(EstiloApple.acento.copy(alpha = 0.11f))
            .clickable(enabled = habilitado) { onClick() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            tint = EstiloApple.acento,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = "Agregar",
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = EstiloApple.acento
            )
        )
    }
}

@Composable
private fun UbicacionBadge(
    ubicacion: String,
    habilitado: Boolean,
    onCambiar: () -> Unit,
    onQuitar: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = EstiloApple.fondoPista,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .height(38.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = habilitado) { onCambiar() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Place,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = ubicacion,
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
                .clickable(enabled = habilitado) { onQuitar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Quitar ubicación",
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun DialogoAsignarUbicacionApple(
    titulo: String,
    subtitulo: String,
    valorInicial: String,
    ubicacionExcluida: String,
    catalogo: List<String>,
    onGuardar: (String) -> Unit,
    onDescartar: () -> Unit
) {
    var texto by remember { mutableStateOf(valorInicial) }
    val consulta = normalizarUbicacionInteligente(texto, emptyList()).take(40)
    val disponibleSinExcluida = remember(catalogo, ubicacionExcluida) {
        if (ubicacionExcluida.isBlank()) catalogo
        else catalogo.filterNot { it.equals(ubicacionExcluida.trim(), ignoreCase = true) }
    }
    val existentes = remember(disponibleSinExcluida, consulta) {
        if (consulta.isBlank()) disponibleSinExcluida
        else disponibleSinExcluida.filter { it.contains(consulta, ignoreCase = true) }
    }
    val esIgualAExcluida = ubicacionExcluida.isNotBlank() &&
        consulta.equals(ubicacionExcluida.trim(), ignoreCase = true)
    val coincidenciaExacta = disponibleSinExcluida.any { it.equals(consulta, ignoreCase = true) }
    val longitudValida = consulta.length >= 2
    val puedeCrear = longitudValida && !coincidenciaExacta && !esIgualAExcluida

    Dialog(
        onDismissRequest = onDescartar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = titulo,
                            style = EstiloApple.cuerpo.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = subtitulo,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary
                        )
                    }

                    CampoTextoApple(
                        texto = texto,
                        onTextoCambiado = { if (it.length <= 40) texto = it },
                        marcador = "Ej: Vitrina 1, Estante B2, Refrigerador…"
                    )

                    if (esIgualAExcluida) {
                        Text(
                            text = "Ya elegiste «${ubicacionExcluida.trim()}» en la otra ubicación.",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            color = EstiloApple.ambar
                        )
                    } else if (consulta.length == 1) {
                        Text(
                            text = "Escribe al menos 2 letras para crear un sitio nuevo.",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextTertiary
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (existentes.isEmpty() && consulta.isNotBlank()) {
                                "Sin coincidencias en sitios guardados"
                            } else {
                                "Sitios guardados en tu negocio"
                            },
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextTertiary
                        )
                        if (existentes.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                existentes.forEachIndexed { index, ubi ->
                                    val activa = ubi.equals(valorInicial, ignoreCase = true)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onGuardar(ubi) }
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Place,
                                            contentDescription = null,
                                            tint = if (activa) EstiloApple.acento else EstiloApple.textoSecundario,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = ubi,
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 14.sp,
                                                fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Normal
                                            ),
                                            color = FDColors.TextPrimary,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (activa) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Ubicación actual",
                                                tint = EstiloApple.acento,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    if (index < existentes.lastIndex) {
                                        HorizontalDivider(
                                            color = EstiloApple.separador.copy(alpha = 0.35f),
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(start = 32.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (puedeCrear) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(EstiloApple.acento.copy(alpha = 0.10f))
                                .clickable {
                                    onGuardar(normalizarUbicacionInteligente(consulta, disponibleSinExcluida))
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Crear «$consulta»",
                                style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.acento,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (valorInicial.isNotBlank()) {
                        HorizontalDivider(
                            color = EstiloApple.separador.copy(alpha = 0.35f),
                            thickness = 0.5.dp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onGuardar("") }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Quitar ubicación",
                                style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BotonTexto(texto = "Cancelar", onClick = onDescartar)
                    }
                }
            }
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
