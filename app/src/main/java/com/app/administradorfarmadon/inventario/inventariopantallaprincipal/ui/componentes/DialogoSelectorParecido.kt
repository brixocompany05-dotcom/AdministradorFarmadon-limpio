package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.X
import java.util.Locale

/**
 * Selector del producto parecido al crear uno nuevo (botón «+ Nuevo
 * producto» → «Parecido a uno existente»): una sola cosa por pantalla —
 * buscar y tocar el producto a copiar. El alta nace precargada desde él,
 * sin stock ni historial.
 *
 * @param productos Universo de la sede, tal como lo lee la lista.
 * @param onCerrar Cierra sin elegir nada.
 * @param onElegir Se eligió el producto a copiar (su id).
 */
@Composable
fun DialogoSelectorParecido(
    productos: List<PharmProduct>,
    onCerrar: () -> Unit,
    onElegir: (String) -> Unit
) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    val estadoBusqueda = rememberTextoSincronizado(busqueda) { busqueda = it }
    val filtrados = remember(productos, busqueda) {
        val consulta = busqueda.trim()
        productos
            .filter { prod ->
                consulta.isEmpty() ||
                    prod.name.contains(consulta, ignoreCase = true) ||
                    prod.code.contains(consulta, ignoreCase = true) ||
                    prod.presentation.contains(consulta, ignoreCase = true)
            }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 0.dp,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Parecido a uno existente",
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Elige el producto a copiar",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .clickable { onCerrar() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = "Cerrar",
                            tint = FDColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = CircleShape,
                    color = EstiloApple.fondoPista
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        BasicTextFieldAutoAjustable(
                            value = estadoBusqueda.value,
                            onValueChange = { estadoBusqueda.onValueChange(it) },
                            textStyle = EstiloApple.cuerpo.copy(
                                fontSize = 13.sp,
                                color = FDColors.TextPrimary
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .vioraKeyboard(
                                    idCampo = "selector-parecido-buscar",
                                    etiqueta = "Buscar producto",
                                    valorActual = busqueda,
                                    modo = ModoTecladoViora.ALFANUMERICO,
                                    alCambiarValor = { busqueda = it }
                                ),
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (busqueda.isEmpty()) {
                                        Text(
                                            text = "Buscar producto o código…",
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                            color = FDColors.TextTertiary
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                        if (busqueda.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .toqueApple(enabled = true) { busqueda = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.X,
                                    contentDescription = "Limpiar búsqueda",
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }

                when {
                    productos.isEmpty() -> Text(
                        text = "Todavía no hay productos para copiar.",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                    filtrados.isEmpty() -> Text(
                        text = "Sin coincidencias para «${busqueda.trim()}».",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 440.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(filtrados, key = { it.id }) { prod ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onElegir(prod.id) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prod.name,
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = FDColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (prod.presentation.isNotBlank()) {
                                        Text(
                                            text = prod.presentation,
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                            color = FDColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = FeatherIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
