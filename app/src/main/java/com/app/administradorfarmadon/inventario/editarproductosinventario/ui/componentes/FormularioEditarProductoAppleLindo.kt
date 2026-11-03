package com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaPresentacionFisicaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorCatalogoPopoverPadreApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.FocosCrearProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.CampoActivoCrearProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.SelectorCondicionComercialApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.SelectorCondicionVentaApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.SelectorPrincipioActivoPopoverApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.TextoConCursorParpadeante
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState

/**
 * 🍏 FORMULARIO DE EDICIÓN ESTILO APPLE STUDIO (IDÉNTICO A CREAR PRODUCTO).
 *
 * Características:
 * - Tarjeta 01: «01 Identificación y Presentación» (Nombre, Categoría, Presentación física holgada, Código de barras y Fraccionamiento).
 * - Tarjeta 02: «02 Ficha Clínica y Farmacológica» (Principio Activo, Dosis, Forma, Laboratorio, Registro, Condición de Dispensación y Régimen Comercial a 44dp).
 * - Protección de existencias: si el producto ya tiene historial físico o stock, envase, contenido y unidad quedan asegurados sin romperse visualmente.
 * - Sincronizado al 100% con el teclado Apple y transferencias de foco en un solo toque (Cero doble toque).
 */
@Composable
fun FormularioEditarProductoAppleLindo(
    state: EditarProductoUiState,
    focos: FocosCrearProducto,
    campoActivo: CampoActivoCrearProducto,
    indiceConcentracionAdicionalActivo: Int?,
    onCambiarCampoActivo: (CampoActivoCrearProducto) -> Unit,
    onActivarConcentracion: (Int?) -> Unit,
    onQuitarPrincipioAdicional: (Int) -> Unit,
    onConcentracionChange: (String) -> Unit,
    onConcentracionAdicionalChange: (Int, String) -> Unit = { _, _ -> },
    onEmpaqueChange: (String) -> Unit,
    onCantidadContenidoChange: (String) -> Unit,
    onUnidadMedidaChange: (String) -> Unit,
    onCondicionVentaChange: (CondicionVenta) -> Unit,
    onCondicionComercialChange: (String) -> Unit,
    onPermiteFraccionarChange: (Boolean) -> Unit,
    onCategoriaChange: (String) -> Unit = {},
    busquedaCategoria: String = "",
    onBusquedaCategoriaChange: (String) -> Unit = {},
    onLaboratorioChange: (String) -> Unit = {},
    onFormaFarmaceuticaChange: (String) -> Unit = {},
    onPrincipioActivoGlobalSelected: (PrincipioActivoGlobal) -> Unit = {},
    onAgregarPrincipioActivo: (PrincipioActivoGlobal) -> Unit = {},
    onQuitarPrincipioPrincipal: () -> Unit = {},
    busquedaPrincipio: String = "",
    onBusquedaPrincipioChange: (String) -> Unit = {},
    onCrearPrincipioActivoGlobal: (String, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onTocarFondo: () -> Unit = {},
    esModoHorizontal: Boolean = false,
    modifier: Modifier = Modifier
) {
    // 🧩 SSOT PADRE-HIJOS (R25): Un único selector desplegado en toda la pantalla a la vez.
    var selectorAbiertoId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(campoActivo) {
        when (campoActivo) {
            CampoActivoCrearProducto.CATEGORIA -> selectorAbiertoId = "categoria"
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> selectorAbiertoId = "principio_activo"
            CampoActivoCrearProducto.FORMA_FARMACEUTICA -> selectorAbiertoId = "forma_farmaceutica"
            CampoActivoCrearProducto.LABORATORIO -> selectorAbiertoId = "laboratorio"
            else -> selectorAbiertoId = null
        }
    }

    val manejarTocarFondo = {
        selectorAbiertoId = null
        onTocarFondo()
    }

    // 🍎 Foco y cierre inmediato en UN SOLO TOQUE
    val manejarCambioCampoActivo: (CampoActivoCrearProducto) -> Unit = { campo ->
        selectorAbiertoId = when (campo) {
            CampoActivoCrearProducto.CATEGORIA -> "categoria"
            CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> "principio_activo"
            CampoActivoCrearProducto.FORMA_FARMACEUTICA -> "forma_farmaceutica"
            CampoActivoCrearProducto.LABORATORIO -> "laboratorio"
            else -> null
        }
        onCambiarCampoActivo(campo)
    }

    val manejarActivarConcentracion: (Int?) -> Unit = { indice ->
        selectorAbiertoId = null
        onActivarConcentracion(indice)
    }

    val cerrarSelectorSiEs: (String) -> Unit = { id ->
        if (selectorAbiertoId == id) {
            selectorAbiertoId = null
        }
    }

    val esOscuro = FDColors.isDark
    val bordePanelApple = if (esOscuro) Color(0x25FFFFFF) else Color(0x0E000000)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { manejarTocarFondo() }
    ) {
        if (esModoHorizontal) {
            // ═════════════════════════════════════════════════════════
            // DISTRIBUCIÓN WORKSTATION HORIZONTAL (TABLET LANDSCAPE)
            // ═════════════════════════════════════════════════════════
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(tween(260, easing = FastOutSlowInEasing)),
                contentAlignment = Alignment.TopCenter
            ) {
                if (state.esMedicamento) {
                    // Modo Médico: 2 Paneles Apple simétricos
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Columna Izquierda: Identificación y Presentación (01)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { manejarTocarFondo() },
                            shape = RoundedCornerShape(22.dp),
                            color = EstiloApple.fondoTarjeta,
                            border = BorderStroke(0.5.dp, bordePanelApple),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                SeccionIdentificacionEditarStudio(
                                    state = state,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    onCambiarCampoActivo = manejarCambioCampoActivo,
                                    onCategoriaChange = onCategoriaChange,
                                    busquedaCategoria = busquedaCategoria,
                                    onBusquedaCategoriaChange = onBusquedaCategoriaChange,
                                    selectorAbiertoId = selectorAbiertoId,
                                    onCambiarSelectorAbierto = { selectorAbiertoId = it },
                                    onCerrarSelectorSiEs = cerrarSelectorSiEs
                                )
                                SeccionPresentacionEditarStudio(
                                    state = state,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    onCambiarCampoActivo = manejarCambioCampoActivo,
                                    onEmpaqueChange = onEmpaqueChange,
                                    onCantidadContenidoChange = onCantidadContenidoChange,
                                    onUnidadMedidaChange = onUnidadMedidaChange,
                                    onPermiteFraccionarChange = onPermiteFraccionarChange,
                                    selectorAbiertoId = selectorAbiertoId,
                                    onCambiarSelectorAbierto = { selectorAbiertoId = it },
                                    onCerrarSelectorSiEs = cerrarSelectorSiEs
                                )
                            }
                        }

                        // Columna Derecha: Panel de Ficha Farmacológica y Clínica (02)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { manejarTocarFondo() },
                            shape = RoundedCornerShape(22.dp),
                            color = EstiloApple.fondoTarjeta,
                            border = BorderStroke(0.5.dp, bordePanelApple),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                SeccionFarmacologicaEditarStudio(
                                    state = state,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    indiceConcentracionAdicionalActivo = indiceConcentracionAdicionalActivo,
                                    onCambiarCampoActivo = manejarCambioCampoActivo,
                                    onActivarConcentracion = manejarActivarConcentracion,
                                    onQuitarPrincipioAdicional = onQuitarPrincipioAdicional,
                                    onConcentracionChange = onConcentracionChange,
                                    onConcentracionAdicionalChange = onConcentracionAdicionalChange,
                                    onLaboratorioChange = onLaboratorioChange,
                                    onFormaFarmaceuticaChange = onFormaFarmaceuticaChange,
                                    onCondicionVentaChange = onCondicionVentaChange,
                                    onCondicionComercialChange = onCondicionComercialChange,
                                    selectorAbiertoId = selectorAbiertoId,
                                    onCambiarSelectorAbierto = { selectorAbiertoId = it },
                                    onCerrarSelectorSiEs = cerrarSelectorSiEs,
                                    onQuitarPrincipioPrincipal = onQuitarPrincipioPrincipal,
                                    busquedaPrincipio = busquedaPrincipio,
                                    onBusquedaPrincipioChange = onBusquedaPrincipioChange,
                                    onPrincipioActivoGlobalSelected = onPrincipioActivoGlobalSelected,
                                    onAgregarPrincipioActivo = onAgregarPrincipioActivo,
                                    onCrearPrincipioActivoGlobal = onCrearPrincipioActivoGlobal
                                )
                            }
                        }
                    }
                } else {
                    // Modo Producto General: Panel centrado a 720dp
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { manejarTocarFondo() },
                        shape = RoundedCornerShape(22.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, bordePanelApple),
                        shadowElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(22.dp)
                        ) {
                            SeccionIdentificacionEditarStudio(
                                state = state,
                                focos = focos,
                                campoActivo = campoActivo,
                                onCambiarCampoActivo = manejarCambioCampoActivo,
                                onCategoriaChange = onCategoriaChange,
                                busquedaCategoria = busquedaCategoria,
                                onBusquedaCategoriaChange = onBusquedaCategoriaChange,
                                selectorAbiertoId = selectorAbiertoId,
                                onCambiarSelectorAbierto = { selectorAbiertoId = it },
                                onCerrarSelectorSiEs = cerrarSelectorSiEs
                            )
                            SeccionPresentacionEditarStudio(
                                state = state,
                                focos = focos,
                                campoActivo = campoActivo,
                                onCambiarCampoActivo = manejarCambioCampoActivo,
                                onEmpaqueChange = onEmpaqueChange,
                                onCantidadContenidoChange = onCantidadContenidoChange,
                                onUnidadMedidaChange = onUnidadMedidaChange,
                                onPermiteFraccionarChange = onPermiteFraccionarChange,
                                selectorAbiertoId = selectorAbiertoId,
                                onCambiarSelectorAbierto = { selectorAbiertoId = it },
                                onCerrarSelectorSiEs = cerrarSelectorSiEs
                            )
                        }
                    }
                }
            }
        } else {
            // ═════════════════════════════════════════════════════════
            // DISTRIBUCIÓN VERTICAL COMPACTA (MÓVIL O PANTALLA ANGOSTA)
            // ═════════════════════════════════════════════════════════
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { manejarTocarFondo() },
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, bordePanelApple),
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    SeccionIdentificacionEditarStudio(
                        state = state,
                        focos = focos,
                        campoActivo = campoActivo,
                        onCambiarCampoActivo = manejarCambioCampoActivo,
                        onCategoriaChange = onCategoriaChange,
                        busquedaCategoria = busquedaCategoria,
                        onBusquedaCategoriaChange = onBusquedaCategoriaChange,
                        selectorAbiertoId = selectorAbiertoId,
                        onCambiarSelectorAbierto = { selectorAbiertoId = it },
                        onCerrarSelectorSiEs = cerrarSelectorSiEs
                    )

                    AnimatedVisibility(
                        visible = state.esMedicamento,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        SeccionFarmacologicaEditarStudio(
                            state = state,
                            focos = focos,
                            campoActivo = campoActivo,
                            indiceConcentracionAdicionalActivo = indiceConcentracionAdicionalActivo,
                            onCambiarCampoActivo = manejarCambioCampoActivo,
                            onActivarConcentracion = manejarActivarConcentracion,
                            onQuitarPrincipioAdicional = onQuitarPrincipioAdicional,
                            onConcentracionChange = onConcentracionChange,
                            onConcentracionAdicionalChange = onConcentracionAdicionalChange,
                            onLaboratorioChange = onLaboratorioChange,
                            onFormaFarmaceuticaChange = onFormaFarmaceuticaChange,
                            onCondicionVentaChange = onCondicionVentaChange,
                            onCondicionComercialChange = onCondicionComercialChange,
                            selectorAbiertoId = selectorAbiertoId,
                            onCambiarSelectorAbierto = { selectorAbiertoId = it },
                            onCerrarSelectorSiEs = cerrarSelectorSiEs,
                            onQuitarPrincipioPrincipal = onQuitarPrincipioPrincipal,
                            busquedaPrincipio = busquedaPrincipio,
                            onBusquedaPrincipioChange = onBusquedaPrincipioChange,
                            onPrincipioActivoGlobalSelected = onPrincipioActivoGlobalSelected,
                            onAgregarPrincipioActivo = onAgregarPrincipioActivo,
                            onCrearPrincipioActivoGlobal = onCrearPrincipioActivoGlobal
                        )
                    }

                    SeccionPresentacionEditarStudio(
                        state = state,
                        focos = focos,
                        campoActivo = campoActivo,
                        onCambiarCampoActivo = manejarCambioCampoActivo,
                        onEmpaqueChange = onEmpaqueChange,
                        onCantidadContenidoChange = onCantidadContenidoChange,
                        onUnidadMedidaChange = onUnidadMedidaChange,
                        onPermiteFraccionarChange = onPermiteFraccionarChange,
                        selectorAbiertoId = selectorAbiertoId,
                        onCambiarSelectorAbierto = { selectorAbiertoId = it },
                        onCerrarSelectorSiEs = cerrarSelectorSiEs
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// SECCIONES MODULARES DEDICADAS (R23 / R25)
// ═══════════════════════════════════════════════════════════════════════

/**
 * 01. SECCIÓN DE IDENTIFICACIÓN Y PRESENTACIÓN.
 */
@Composable
private fun SeccionIdentificacionEditarStudio(
    state: EditarProductoUiState,
    focos: FocosCrearProducto,
    campoActivo: CampoActivoCrearProducto,
    onCambiarCampoActivo: (CampoActivoCrearProducto) -> Unit,
    onCategoriaChange: (String) -> Unit,
    busquedaCategoria: String = "",
    onBusquedaCategoriaChange: (String) -> Unit = {},
    selectorAbiertoId: String? = null,
    onCambiarSelectorAbierto: (String?) -> Unit = {},
    onCerrarSelectorSiEs: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(focos.nombreVista),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CabeceraSeccionEditarStudio(
            numero = "01",
            titulo = "Identificación y Presentación"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Nombre en catálogo
            CampoEntradaEditarStudio(
                label = "Nombre Comercial en Catálogo *",
                subLabel = null,
                activo = campoActivo == CampoActivoCrearProducto.NOMBRE,
                error = state.fieldErrors["nombre"],
                onClick = { onCambiarCampoActivo(CampoActivoCrearProducto.NOMBRE) },
                modifier = Modifier
                    .weight(1f)
                    .bringIntoViewRequester(focos.nombreVista)
            ) {
                TextoConCursorParpadeante(
                    texto = state.nombre,
                    placeholder = if (state.esMedicamento) "Ej. Panadol Antigripal..." else "Ej. Alcohol, Shampoo, Pañales...",
                    activo = campoActivo == CampoActivoCrearProducto.NOMBRE,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Categoría Oficial
            SelectorCatalogoPopoverPadreApple(
                label = "Categoría Oficial *",
                subLabel = null,
                valor = state.categoriaNombre,
                placeholder = "Seleccionar categoría",
                titulo = "Categoría",
                items = state.categoriasParaResolver.map { it.nombre },
                onSeleccionar = { cat ->
                    onCategoriaChange(cat)
                    onCambiarSelectorAbierto(null)
                },
                error = state.fieldErrors["categoria"],
                permiteCrear = true,
                textoCrear = "+ Crear nueva categoría",
                onCrear = { cat ->
                    onCategoriaChange(cat)
                    onCambiarSelectorAbierto(null)
                },
                activo = campoActivo == CampoActivoCrearProducto.CATEGORIA,
                busquedaExterna = busquedaCategoria,
                onBusquedaExternaChange = onBusquedaCategoriaChange,
                onClickCampo = { onCambiarCampoActivo(CampoActivoCrearProducto.CATEGORIA) },
                abiertoExterno = selectorAbiertoId == "categoria",
                onAbrirChange = { nuevo ->
                    if (nuevo) onCambiarSelectorAbierto("categoria")
                    else onCerrarSelectorSiEs("categoria")
                },
                modifier = Modifier
                    .weight(1f)
                    .bringIntoViewRequester(focos.categoria)
            )
        }
    }
}

/**
 * 02. SECCIÓN FARMACOLÓGICA Y CLÍNICA (PRODUCTOS MÉDICOS).
 */
@Composable
private fun SeccionFarmacologicaEditarStudio(
    state: EditarProductoUiState,
    focos: FocosCrearProducto,
    campoActivo: CampoActivoCrearProducto,
    indiceConcentracionAdicionalActivo: Int?,
    onCambiarCampoActivo: (CampoActivoCrearProducto) -> Unit,
    onActivarConcentracion: (Int?) -> Unit,
    onQuitarPrincipioAdicional: (Int) -> Unit,
    onConcentracionChange: (String) -> Unit,
    onConcentracionAdicionalChange: (Int, String) -> Unit,
    onLaboratorioChange: (String) -> Unit,
    onFormaFarmaceuticaChange: (String) -> Unit,
    onCondicionVentaChange: (CondicionVenta) -> Unit,
    onCondicionComercialChange: (String) -> Unit,
    selectorAbiertoId: String? = null,
    onCambiarSelectorAbierto: (String?) -> Unit = {},
    onCerrarSelectorSiEs: (String) -> Unit = {},
    onQuitarPrincipioPrincipal: () -> Unit = {},
    busquedaPrincipio: String,
    onBusquedaPrincipioChange: (String) -> Unit,
    onPrincipioActivoGlobalSelected: (PrincipioActivoGlobal) -> Unit,
    onAgregarPrincipioActivo: (PrincipioActivoGlobal) -> Unit,
    onCrearPrincipioActivoGlobal: (String, Boolean, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(focos.farmaceutico),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CabeceraSeccionEditarStudio(
            numero = "02",
            titulo = "Ficha Clínica y Farmacológica",
            badge = "Regulado Sanitario"
        )

        // Fila 1: Principio Activo Principal + Concentración Farmacéutica
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Selector Popover de Principio Activo
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Principio Activo *",
                        style = FDType.Label.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = FDColors.TextPrimary,
                            letterSpacing = 0.sp
                        )
                    )
                    if (state.principioActivo.isNotBlank()) {
                        Text(
                            text = "Limpiar",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                color = EstiloApple.acento,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.clickable { onQuitarPrincipioPrincipal() }
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        campoActivo == CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> if (FDColors.isDark) Color(0xFF2C2C2E) else Color.White
                        else -> if (FDColors.isDark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
                    },
                    border = BorderStroke(
                        width = if (campoActivo == CampoActivoCrearProducto.PRINCIPIO_ACTIVO) 1.5.dp else 0.5.dp,
                        color = when {
                            state.fieldErrors.containsKey("principioActivo") -> FDColors.Error
                            campoActivo == CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> if (FDColors.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)
                            else -> if (FDColors.isDark) Color(0x25FFFFFF) else Color(0x12000000)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onCambiarCampoActivo(CampoActivoCrearProducto.PRINCIPIO_ACTIVO)
                            onCambiarSelectorAbierto("principio_activo")
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.principioActivo.ifBlank { "Seleccionar principio activo" },
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.5.sp,
                                fontWeight = if (state.principioActivo.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (state.principioActivo.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                SelectorPrincipioActivoPopoverApple(
                    abierto = selectorAbiertoId == "principio_activo",
                    onCerrar = {
                        onCerrarSelectorSiEs("principio_activo")
                    },
                    estado = state.estadoPrincipiosActivosGlobales,
                    seleccionado = state.principioActivo,
                    principiosSeleccionados = remember(state.principioActivo, state.principiosActivosAdicionales) {
                        buildSet {
                            if (state.principioActivo.isNotBlank()) add(state.principioActivo)
                            state.principiosActivosAdicionales.forEach { add(it.nombre) }
                        }
                    },
                    onSeleccionar = { principio ->
                        if (state.principioActivo.isBlank()) {
                            onPrincipioActivoGlobalSelected(principio)
                        } else {
                            onAgregarPrincipioActivo(principio)
                        }
                        onCambiarSelectorAbierto(null)
                    },
                    onCrear = { nombre, requiereRevision ->
                        onCrearPrincipioActivoGlobal(nombre, state.principioActivo.isNotBlank(), requiereRevision)
                        onCambiarSelectorAbierto(null)
                    },
                    busqueda = busquedaPrincipio,
                    onLimpiarBusqueda = { onBusquedaPrincipioChange("") },
                    onBuscarChange = onBusquedaPrincipioChange,
                    creando = state.creandoPrincipioActivoGlobal,
                    error = state.errorPrincipioActivoGlobal
                )
            }

            // Concentración / Dosis
            val (dosisVal, dosisUni) = CatalogoFarmaceutico.separarDosis(state.concentracionFarmaceutica)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "Concentración / Dosis *",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextPrimary,
                        letterSpacing = 0.sp
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CampoEntradaEditarStudio(
                        label = null,
                        subLabel = null,
                        activo = campoActivo == CampoActivoCrearProducto.CONCENTRACION && indiceConcentracionAdicionalActivo == null,
                        error = state.fieldErrors["concentracionFarmaceutica"],
                        onClick = { onActivarConcentracion(null) },
                        modifier = Modifier.weight(1f)
                    ) {
                        TextoConCursorParpadeante(
                            texto = dosisVal,
                            placeholder = "Ej. 500",
                            activo = campoActivo == CampoActivoCrearProducto.CONCENTRACION && indiceConcentracionAdicionalActivo == null,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    SelectorCatalogoPopoverPadreApple(
                        valor = dosisUni,
                        placeholder = "Unidad",
                        titulo = "Unidad",
                        items = state.unidadesConcentracionDisponibles,
                        onSeleccionar = { nuevaUni ->
                            onConcentracionChange(CatalogoFarmaceutico.unirDosis(dosisVal, nuevaUni))
                            onCambiarSelectorAbierto(null)
                        },
                        anchoMenu = 140.dp,
                        abiertoExterno = selectorAbiertoId == "dosis_unidad_principal",
                        onAbrirChange = { nuevo ->
                            if (nuevo) onCambiarSelectorAbierto("dosis_unidad_principal")
                            else onCerrarSelectorSiEs("dosis_unidad_principal")
                        },
                        modifier = Modifier.width(105.dp)
                    )
                }
            }
        }

        // Principios activos adicionales (si existen)
        state.principiosActivosAdicionales.forEachIndexed { index, principio ->
            val (dosisAdiVal, dosisAdiUni) = CatalogoFarmaceutico.separarDosis(principio.concentracion)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7))
                    .border(0.5.dp, if (FDColors.isDark) Color(0x22FFFFFF) else Color(0x0E000000), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = principio.nombre,
                    style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )

                // Dosis adicional
                CampoEntradaEditarStudio(
                    label = null,
                    subLabel = null,
                    activo = campoActivo == CampoActivoCrearProducto.CONCENTRACION && indiceConcentracionAdicionalActivo == index,
                    error = null,
                    onClick = { onActivarConcentracion(index) },
                    modifier = Modifier.width(90.dp)
                ) {
                    TextoConCursorParpadeante(
                        texto = dosisAdiVal,
                        placeholder = "Dosis",
                        activo = campoActivo == CampoActivoCrearProducto.CONCENTRACION && indiceConcentracionAdicionalActivo == index,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                SelectorCatalogoPopoverPadreApple(
                    valor = dosisAdiUni,
                    placeholder = "Unidad",
                    titulo = "Unidad",
                    items = state.unidadesConcentracionDisponibles,
                    onSeleccionar = { nuevaUni ->
                        onConcentracionAdicionalChange(index, CatalogoFarmaceutico.unirDosis(dosisAdiVal, nuevaUni))
                        onCambiarSelectorAbierto(null)
                    },
                    anchoMenu = 140.dp,
                    abiertoExterno = selectorAbiertoId == "dosis_adicional_$index",
                    onAbrirChange = { nuevo ->
                        if (nuevo) onCambiarSelectorAbierto("dosis_adicional_$index")
                        else onCerrarSelectorSiEs("dosis_adicional_$index")
                    },
                    modifier = Modifier.width(95.dp)
                )

                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Quitar principio activo",
                    tint = FDColors.TextSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onQuitarPrincipioAdicional(index) }
                )
            }
        }

        // Fila 2: Forma Farmacéutica + Laboratorio + Registro Sanitario
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SelectorCatalogoPopoverPadreApple(
                label = "Forma Farmacéutica *",
                subLabel = null,
                valor = state.formaFarmaceutica,
                placeholder = "Seleccionar forma",
                titulo = "Forma Farmacéutica",
                items = CatalogoFarmaceutico.FORMAS_FARMACEUTICAS,
                onSeleccionar = { ff ->
                    onFormaFarmaceuticaChange(ff)
                    onCambiarSelectorAbierto(null)
                },
                error = state.fieldErrors["formaFarmaceutica"],
                activo = campoActivo == CampoActivoCrearProducto.FORMA_FARMACEUTICA,
                onClickCampo = { onCambiarCampoActivo(CampoActivoCrearProducto.FORMA_FARMACEUTICA) },
                abiertoExterno = selectorAbiertoId == "forma_farmaceutica",
                onAbrirChange = { nuevo ->
                    if (nuevo) onCambiarSelectorAbierto("forma_farmaceutica")
                    else onCerrarSelectorSiEs("forma_farmaceutica")
                },
                modifier = Modifier.weight(1f)
            )

            SelectorCatalogoPopoverPadreApple(
                label = "Laboratorio Oficial *",
                subLabel = null,
                valor = state.laboratorio,
                placeholder = "Elegir laboratorio",
                titulo = "Laboratorio",
                items = state.estadoLaboratoriosGlobales.let { est ->
                    if (est is EstadoCatalogo.Disponible) est.items.map { it.nombre }
                    else emptyList()
                },
                onSeleccionar = { lab ->
                    onLaboratorioChange(lab)
                    onCambiarSelectorAbierto(null)
                },
                error = state.fieldErrors["laboratorio"],
                permiteCrear = true,
                textoCrear = "+ Agregar laboratorio",
                onCrear = { lab ->
                    onLaboratorioChange(lab)
                    onCambiarSelectorAbierto(null)
                },
                activo = campoActivo == CampoActivoCrearProducto.LABORATORIO,
                onClickCampo = { onCambiarCampoActivo(CampoActivoCrearProducto.LABORATORIO) },
                abiertoExterno = selectorAbiertoId == "laboratorio",
                onAbrirChange = { nuevo ->
                    if (nuevo) onCambiarSelectorAbierto("laboratorio")
                    else onCerrarSelectorSiEs("laboratorio")
                },
                modifier = Modifier.weight(1f)
            )

            CampoEntradaEditarStudio(
                label = "Registro Sanitario",
                subLabel = null,
                activo = campoActivo == CampoActivoCrearProducto.REGISTRO_SANITARIO,
                error = state.fieldErrors["registroSanitario"],
                onClick = { onCambiarCampoActivo(CampoActivoCrearProducto.REGISTRO_SANITARIO) },
                modifier = Modifier.weight(1f)
            ) {
                TextoConCursorParpadeante(
                    texto = state.registroSanitario,
                    placeholder = "Ej. EE-01234",
                    activo = campoActivo == CampoActivoCrearProducto.REGISTRO_SANITARIO,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Fila 3: Condición de Dispensación + Régimen Comercial (44dp exactos)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "Condición de Dispensación *",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextPrimary,
                        letterSpacing = 0.sp
                    )
                )
                SelectorCondicionVentaApple(
                    condicion = CondicionVenta.desdeClave(state.clasificacionControl),
                    error = state.fieldErrors["condicionVenta"],
                    resaltadoIa = false,
                    onSeleccionar = { cv ->
                        onCondicionVentaChange(cv)
                        onCambiarSelectorAbierto(null)
                    },
                    mostrarDescripcion = false,
                    abiertoExterno = selectorAbiertoId == "condicion_venta",
                    onAbrirChange = { nuevo ->
                        if (nuevo) onCambiarSelectorAbierto("condicion_venta")
                        else onCerrarSelectorSiEs("condicion_venta")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "Régimen Comercial *",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextPrimary,
                        letterSpacing = 0.sp
                    )
                )
                SelectorCondicionComercialApple(
                    condicionComercial = state.condicionComercial,
                    error = state.fieldErrors["condicionComercial"],
                    onSeleccionar = { cc ->
                        onCondicionComercialChange(cc)
                        onCambiarSelectorAbierto(null)
                    },
                    mostrarDescripcion = false,
                    abiertoExterno = selectorAbiertoId == "condicion_comercial",
                    onAbrirChange = { nuevo ->
                        if (nuevo) onCambiarSelectorAbierto("condicion_comercial")
                        else onCerrarSelectorSiEs("condicion_comercial")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * 03. SECCIÓN DE PRESENTACIÓN FÍSICA Y FRACCIONAMIENTO (DENTRO DE LA TARJETA 01).
 */
@Composable
private fun SeccionPresentacionEditarStudio(
    state: EditarProductoUiState,
    focos: FocosCrearProducto,
    campoActivo: CampoActivoCrearProducto,
    onCambiarCampoActivo: (CampoActivoCrearProducto) -> Unit,
    onEmpaqueChange: (String) -> Unit,
    onCantidadContenidoChange: (String) -> Unit,
    onUnidadMedidaChange: (String) -> Unit,
    onPermiteFraccionarChange: (Boolean) -> Unit,
    selectorAbiertoId: String? = null,
    onCambiarSelectorAbierto: (String?) -> Unit = {},
    onCerrarSelectorSiEs: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val esOscuro = FDColors.isDark

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Presentación física de venta en fila completa dedicada (espacio amplio, cero aplastamiento)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(focos.presentacion),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Presentación Física de Venta *",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextPrimary,
                        letterSpacing = 0.sp
                    )
                )
                if (state.hasStockOrHistory) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EstiloApple.ambar.copy(alpha = 0.12f),
                        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = EstiloApple.ambar,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "Bloqueado por existencias (${state.stockActualFisico})",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.ambar
                                )
                            )
                        }
                    }
                }
            }

            FilaPresentacionFisicaApple(
                empaque = state.empaque,
                cantidad = state.cantidadContenido,
                unidad = state.unidadMedida,
                onEmpaqueYUnidadChange = { emp, uni ->
                    if (!state.hasStockOrHistory) {
                        onEmpaqueChange(emp)
                        onUnidadMedidaChange(uni)
                    }
                    onCambiarSelectorAbierto(null)
                },
                onCantidadChange = onCantidadContenidoChange,
                onUnidadChange = { uni ->
                    if (!state.hasStockOrHistory) {
                        onUnidadMedidaChange(uni)
                    }
                    onCambiarSelectorAbierto(null)
                },
                onActivarCantidad = {
                    if (!state.hasStockOrHistory) {
                        onCambiarCampoActivo(CampoActivoCrearProducto.PRESENTACION)
                    }
                },
                habilitado = !state.hasStockOrHistory,
                cantidadSoloLectura = true,
                cantidadActiva = campoActivo == CampoActivoCrearProducto.PRESENTACION && !state.hasStockOrHistory,
                empaquesDisponibles = state.empaquesDisponibles,
                unidadesDisponibles = state.unidadesDisponibles,
                empaqueAbiertoExterno = selectorAbiertoId == "empaque",
                onEmpaqueAbrirChange = { nuevo ->
                    if (!state.hasStockOrHistory) {
                        if (nuevo) onCambiarSelectorAbierto("empaque")
                        else onCerrarSelectorSiEs("empaque")
                    }
                },
                unidadAbiertaExterno = selectorAbiertoId == "unidad_medida",
                onUnidadAbrirChange = { nuevo ->
                    if (!state.hasStockOrHistory) {
                        if (nuevo) onCambiarSelectorAbierto("unidad_medida")
                        else onCerrarSelectorSiEs("unidad_medida")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Código de barras en fila dedicada (44dp de altura ergonómica)
        CampoEntradaEditarStudio(
            label = "Código de Barras",
            subLabel = null,
            activo = campoActivo == CampoActivoCrearProducto.CODIGO_BARRAS,
            error = state.fieldErrors["codigoBarras"],
            onClick = { onCambiarCampoActivo(CampoActivoCrearProducto.CODIGO_BARRAS) },
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(focos.codigoBarras)
        ) {
            TextoConCursorParpadeante(
                texto = state.codigoBarras,
                placeholder = "Escanear con pistola o ingresar código",
                activo = campoActivo == CampoActivoCrearProducto.CODIGO_BARRAS,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Fila Venta Fraccionada estilo Apple Settings List Row
        HorizontalDivider(
            thickness = 0.5.dp,
            color = if (esOscuro) Color(0x22FFFFFF) else Color(0x0F000000),
            modifier = Modifier.padding(top = 2.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp)
            ) {
                Text(
                    text = "Permitir venta fraccionada en mostrador",
                    style = FDType.Body.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    )
                )
                Text(
                    text = if (state.permiteFraccionar) {
                        "Habilita el expendio por unidad suelta o blíster individual al cobrar en mostrador."
                    } else {
                        "Solo se expende en envase original completo sin dividir."
                    },
                    style = FDType.BodySmall.copy(
                        fontSize = 11.5.sp,
                        color = FDColors.TextSecondary
                    )
                )
            }

            InterruptorApple(
                activo = state.permiteFraccionar,
                enabled = state.permiteFraccionarFicha,
                onToggle = { onPermiteFraccionarChange(!state.permiteFraccionar) }
            )
        }
    }
}

/**
 * Cabecera editorial de sección con tipografía Apple y línea Retina fina.
 */
@Composable
private fun CabeceraSeccionEditarStudio(
    numero: String,
    titulo: String,
    badge: String? = null,
    modifier: Modifier = Modifier
) {
    val esOscuro = FDColors.isDark
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (esOscuro) Color(0x2E0A84FF) else Color(0x18007AFF)
                ) {
                    Text(
                        text = numero,
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF)
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = titulo,
                    style = FDType.Heading3.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = FDColors.TextPrimary
                )
            }

            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (esOscuro) Color(0x220A84FF) else Color(0x14007AFF)
                ) {
                    Text(
                        text = badge,
                        style = FDType.Caption.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF)
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = if (esOscuro) Color(0x22FFFFFF) else Color(0x0F000000)
        )
    }
}

/**
 * Campo contenedor estilo Apple Studio (44dp de altura, bordes finos, foco azul).
 */
@Composable
private fun CampoEntradaEditarStudio(
    label: String?,
    subLabel: String?,
    activo: Boolean,
    error: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contenido: @Composable () -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (label != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextPrimary,
                        letterSpacing = 0.sp
                    )
                )
                if (subLabel != null) {
                    Text(
                        text = subLabel,
                        style = FDType.Caption.copy(
                            fontSize = 11.sp,
                            color = FDColors.TextTertiary
                        )
                    )
                }
            }
        }
        val esOscuro = FDColors.isDark
        val fondoCampo = when {
            esOscuro && activo -> Color(0xFF2C2C2E)
            esOscuro -> Color(0xFF1C1C1E)
            activo -> Color.White
            else -> Color(0xFFF2F2F7)
        }
        val bordeCampo = when {
            error != null -> FDColors.Error
            esOscuro && activo -> Color(0xFF0A84FF)
            esOscuro -> Color(0x25FFFFFF)
            activo -> Color(0xFF007AFF)
            else -> Color(0x12000000)
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = fondoCampo,
            border = BorderStroke(
                width = if (activo) 1.5.dp else 0.5.dp,
                color = bordeCampo
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onClick() }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                contenido()
            }
        }
        if (error != null) {
            Text(
                text = error,
                style = FDType.Caption.copy(
                    fontSize = 11.sp,
                    color = FDColors.Error
                ),
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}
