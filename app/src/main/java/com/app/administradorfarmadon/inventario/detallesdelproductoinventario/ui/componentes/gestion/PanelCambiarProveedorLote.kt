package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraAccionLoteApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.loteSinProveedor
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.nombreProveedorVisibleLote
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import compose.icons.FeatherIcons
import compose.icons.feathericons.Check
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Truck
import kotlinx.coroutines.delay

/**
 * Panel lateral para asignar o cambiar el proveedor de un lote.
 *
 * Vive como panel deslizable sobre el detalle del lote: una sola columna
 * con el proveedor actual arriba y la lista agrupada para elegir otro.
 * Nada de menús flotantes. Al elegir, el proveedor queda registrado en
 * el lote y en el Kardex; el panel celebra y vuelve solo al detalle.
 *
 * @param producto Ficha viva del producto.
 * @param lote Lote que se está mirando.
 * @param proveedores Proveedores activos disponibles.
 * @param cargando Verdadero mientras se leen los proveedores.
 * @param procesando Verdadero mientras se guarda la asignación.
 * @param onVolver Vuelve al detalle del lote.
 * @param onElegir Guarda el proveedor elegido en este lote.
 */
@Composable
internal fun PanelCambiarProveedorLote(
    producto: MoldeProductos,
    lote: LoteProducto,
    proveedores: List<Proveedor>,
    cargando: Boolean,
    procesando: Boolean,
    onVolver: () -> Unit,
    onElegir: (Proveedor, (Result<Unit>) -> Unit) -> Unit
) {
    var errorLocal by remember(lote.claveIdentidad) { mutableStateOf<String?>(null) }
    var exito by remember(lote.claveIdentidad) { mutableStateOf(false) }

    LaunchedEffect(exito) {
        if (exito) {
            delay(900)
            onVolver()
        }
    }

    val subtitulo = buildString {
        append(producto.nombre)
        append(" · Lote ")
        append(lote.numero.ifBlank { "sin número" })
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CabeceraAccionLoteApple(
            titulo = if (loteSinProveedor(lote)) "Asignar proveedor" else "Cambiar proveedor",
            subtitulo = subtitulo,
            procesando = procesando || exito,
            tutorialId = "lote_cambiar_proveedor",
            onVolver = onVolver
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Proveedor actual",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.textoTitulo
                )
                if (exito) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = FeatherIcons.CheckCircle,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "Proveedor actualizado",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.textoTitulo
                        )
                    }
                } else {
                    Text(
                        text = nombreProveedorVisibleLote(lote),
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.textoTitulo
                    )
                    Text(
                        text = "Al elegir otro, el nuevo proveedor queda registrado en este lote y en el Kardex.",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                        color = EstiloApple.textoSecundario
                    )
                }
                if (errorLocal != null) {
                    Text(
                        text = errorLocal.orEmpty(),
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = EstiloApple.rojo
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Elige el nuevo proveedor",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.textoTitulo
                )
                when {
                    cargando -> Text(
                        text = "Leyendo proveedores…",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
                        color = EstiloApple.textoSecundario
                    )
                    proveedores.isEmpty() -> Text(
                        text = "No hay proveedores activos. Créalos en Compras > Proveedores.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
                        color = EstiloApple.textoSecundario
                    )
                    else -> proveedores.forEachIndexed { indice, proveedor ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick()
                                .clickable(enabled = !procesando && !exito) {
                                    errorLocal = null
                                    onElegir(proveedor) { res ->
                                        if (res.isSuccess) {
                                            exito = true
                                        } else {
                                            errorLocal = res.exceptionOrNull()?.message
                                                ?: "No se pudo asignar el proveedor."
                                        }
                                    }
                                }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(EstiloApple.acento.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.Truck,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = proveedor.nombre,
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = EstiloApple.textoTitulo,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (proveedor.id == lote.proveedorId) {
                                Icon(
                                    imageVector = FeatherIcons.Check,
                                    contentDescription = "Proveedor actual",
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (indice < proveedores.lastIndex) {
                            SeparadorFino()
                        }
                    }
                }
            }
        }
    }
}
