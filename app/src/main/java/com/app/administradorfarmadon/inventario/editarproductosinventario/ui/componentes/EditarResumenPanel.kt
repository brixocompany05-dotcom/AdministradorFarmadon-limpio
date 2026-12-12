package com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDLottieFeedback
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaValorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.ProgresoCamposObligatoriosApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFichaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.logica.filasResultado
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.BotonGuardarFichaApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.FilaVerificacionItem
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.PanelVerificacionGuardado
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EstadoGuardadoEdicion

/**
 * Panel derecho: resumen en vivo de la ficha en edición y acción principal.
 *
 * El botón se activa cuando hay cambios reales; los datos faltantes lo
 * explican como siempre y tocar conduce al campo en el formulario.
 * Comparte el botón con crear (dueño único: [BotonGuardarFichaApple]).
 */
@Composable
fun EditarResumenPanel(
    state: EditarProductoUiState,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onCorregir: () -> Unit,
    onSuccessExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isChanged = state.isAnyFieldChanged
    val esMedicamento = state.esMedicamento

    Surface(
        modifier = modifier.fillMaxWidth(),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            AnimatedContent(
                targetState = state.estadoGuardado,
                label = "EstadoGuardadoEdicionTransition",
                modifier = Modifier.fillMaxWidth()
            ) { estado ->
                when (estado) {
                    EstadoGuardadoEdicion.IDLE -> {
                        val condicionVenta = CondicionVenta.desdeClave(state.clasificacionControl)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                    TituloGrupo("Resumen en vivo")

                                    if (isChanged) {
                                        InsigniaCapsula(
                                            texto = "CAMBIOS PENDIENTES",
                                            color = EstiloApple.ambar
                                        )
                                    } else {
                                        InsigniaCapsula(
                                            texto = "SIN CAMBIOS",
                                            color = FDColors.TextTertiary
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = state.nombre.ifBlank { "Nombre del producto" },
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (state.nombre.isBlank()) FDColors.TextTertiary else FDColors.TextPrimary
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = state.categoriaNombre.ifBlank { "Sin categoría" },
                                        style = EstiloApple.cuerpoPequeno.copy(color = FDColors.TextSecondary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    val badges = buildList {
                                        if (state.permiteFraccionarFicha && state.permiteFraccionar) add("FRACCIONABLE")
                                        if (condicionVenta != null && condicionVenta != CondicionVenta.VENTA_LIBRE) {
                                            add(condicionVenta.etiqueta.uppercase())
                                        } else if (state.requiereReceta) {
                                            add("RECETA MÉDICA")
                                        }
                                        if (state.esRefrigerado) add("REFRIGERADO")
                                    }
                                    if (badges.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            badges.forEach { b ->
                                                InsigniaCapsula(
                                                    texto = b,
                                                    color = EstiloApple.acento
                                                )
                                            }
                                        }
                                    }
                                }

                                SeparadorFichaApple()

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    FilaValorApple(
                                        icono = Icons.Outlined.Inventory2,
                                        etiqueta = "Presentación",
                                        valor = if (state.medidaConcentracion.isNotBlank()) {
                                            "${state.empaque} · ${state.medidaConcentracion}"
                                        } else {
                                            state.empaque.ifBlank { "—" }
                                        }
                                    )

                                    if (state.laboratorio.isNotBlank()) {
                                        FilaValorApple(
                                            icono = Icons.Outlined.Business,
                                            etiqueta = "Laboratorio",
                                            valor = state.laboratorio
                                        )
                                    }

                                    FilaValorApple(
                                        icono = Icons.Outlined.LocalShipping,
                                        etiqueta = "Proveedor habitual",
                                        valor = state.proveedorNombre.ifBlank { "Ninguna (opcional)" }
                                    )

                                    if (esMedicamento && state.principioActivo.isNotBlank()) {
                                        FilaValorApple(
                                            icono = Icons.Outlined.Science,
                                            etiqueta = "Principio activo",
                                            valor = state.principioActivo
                                        )
                                    }

                                    FilaValorApple(
                                        icono = Icons.Outlined.QrCodeScanner,
                                        etiqueta = "Código de barras",
                                        valor = state.codigoBarras.ifBlank { "—" }
                                    )

                                    val textoNormativa = if (esMedicamento) {
                                        condicionVenta?.etiqueta ?: if (state.requiereReceta) "Receta médica" else "Venta libre"
                                    } else {
                                        "Venta libre"
                                    }
                                    FilaValorApple(
                                        icono = Icons.Outlined.VerifiedUser,
                                        etiqueta = "Condición de venta",
                                        valor = textoNormativa
                                    )

                                    if (esMedicamento && state.condicionComercial.isNotBlank()) {
                                        val condicionNorm = CatalogoFarmaceutico.normalizarCondicionComercial(state.condicionComercial)
                                        val etiquetaCondicion = when (condicionNorm) {
                                            "COMERCIAL" -> "Comercial"
                                            "GENERICO" -> "Genérico"
                                            else -> state.condicionComercial
                                        }
                                        FilaValorApple(
                                            icono = Icons.Outlined.LocalOffer,
                                            etiqueta = "Condición comercial",
                                            valor = etiquetaCondicion
                                        )
                                    }

                                    FilaValorApple(
                                        icono = Icons.Outlined.AcUnit,
                                        etiqueta = "Conservación",
                                        valor = if (state.esRefrigerado) "Refrigerado" else "Ambiente"
                                    )
                                }

                                SeparadorFichaApple()

                                ProgresoCamposObligatoriosApple(pendientes = state.camposPendientes)

                            Column(
                                modifier = Modifier.padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BotonGuardarFichaApple(
                                    texto = state.textoBotonGuardar,
                                    listoParaGuardar = state.listoParaGuardar,
                                    habilitado = state.isAnyFieldChanged,
                                    onSave = onSave,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = if (isChanged) {
                                        "Se actualiza al instante en el inventario de la farmacia."
                                    } else {
                                        "Toca un campo para empezar a editar."
                                    },
                                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextTertiary)
                                )
                            }
                        }
                    }

                    EstadoGuardadoEdicion.GUARDANDO -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CargaApple(
                                size = 28.dp,
                                strokeWidth = 3.dp,
                                color = EstiloApple.acento
                            )
                            Text(
                                text = "Actualizando...",
                                style = EstiloApple.tituloSeccion.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = EstiloApple.textoTitulo,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = state.nombre.ifBlank { "Producto" },
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = EstiloApple.textoSecundario,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    EstadoGuardadoEdicion.EXITO -> {
                        LaunchedEffect(Unit) {
                            kotlinx.coroutines.delay(900)
                            onSuccessExit()
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.verde.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = EstiloApple.verde,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = "Actualizado con éxito",
                                style = EstiloApple.tituloSeccion.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.verde,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = state.nombre.ifBlank { "Producto" },
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = EstiloApple.textoSecundario,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    EstadoGuardadoEdicion.ERROR -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Spacer(modifier = Modifier.height(20.dp))

                                FDLottieFeedback(
                                    resId = R.raw.anim_error,
                                    isLoop = false,
                                    size = 90.dp
                                )

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (state.baselineSnapshot == null) "No se pudo cargar la ficha" else "No se pudieron guardar los cambios",
                                        style = EstiloApple.tituloSeccion.copy(
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = EstiloApple.rojo
                                        ),
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = state.mensajeErrorGuardado ?: "Ocurrió un error inesperado al actualizar la ficha.",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 14.sp,
                                            color = FDColors.TextSecondary
                                        ),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }

                                // Resultado real del intento: lo verificado, el paso exacto
                                // que falló y lo que no llegó a revisarse. Sin huecos.
                                val filasResultadoIntento = filasResultado(
                                    fasesCompletadas = state.fasesCompletadas,
                                    faseFallida = state.faseFallida
                                )
                                if (filasResultadoIntento.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        filasResultadoIntento.forEach { fila ->
                                            FilaVerificacionItem(fila = fila)
                                        }
                                    }
                                }
                            }

                            if (state.errorReintentable) {
                                BotonPastilla(
                                    texto = if (state.baselineSnapshot == null) "Reintentar carga" else "Reintentar actualización",
                                    onClick = onRetry,
                                    icono = Icons.Default.Refresh,
                                    principal = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bounceClick()
                                )
                            } else if (state.baselineSnapshot == null) {
                                // La ficha no se pudo cargar por una causa que no se
                                // arregla reintentando (por ejemplo, ya no existe):
                                // la salida honesta es volver al inventario.
                                BotonPastilla(
                                    texto = "Volver al inventario",
                                    onClick = onSuccessExit,
                                    principal = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bounceClick()
                                )
                            } else {
                                // Error de negocio: no se reintenta a ciegas. Se
                                // vuelve a la ficha con lo escrito para corregir
                                // el dato que corresponda.
                                BotonPastilla(
                                    texto = "Volver a la ficha",
                                    onClick = onCorregir,
                                    principal = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bounceClick()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
