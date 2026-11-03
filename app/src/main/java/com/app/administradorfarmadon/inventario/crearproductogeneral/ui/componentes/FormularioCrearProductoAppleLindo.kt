package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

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
import androidx.compose.material.icons.outlined.AutoAwesome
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
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaPresentacionFisicaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorCatalogoPopoverPadreApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaAplicacionIa
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.FocosCrearProducto

/**
 * 🍎 FORMULARIO DE ALTA PROFESIONAL ESTILO APPLE STUDIO INSET GROUPED.
 *
 * Características de diseño Apple:
 * - Paneles planos (cero elevación con sombras Android) delimitados por micro-bordes sutiles y contraste de fondo.
 * - Tipografía y numeración limpias y estilizadas (01, 02, 03).
 * - Filas de configuración y controles fraccionados integrados con divisores finos Retina, sin cajas anidadas.
 * - Entradas de texto estilo System Gray con foco en Apple Blue (#007AFF).
 * - Soporte para estación de trabajo horizontal de 2 columnas simétricas o formato vertical continuo.
 */
@Composable
fun FormularioCrearProductoAppleLindo(
    state: CrearProductoUiState,
    focos: FocosCrearProducto,
    campoActivo: CampoActivoCrearProducto,
    indiceConcentracionAdicionalActivo: Int?,
    onCambiarCampoActivo: (CampoActivoCrearProducto) -> Unit,
    onActivarConcentracion: (Int?) -> Unit,
    onQuitarPrincipioAdicional: (Int) -> Unit,
    onConcentracionChange: (String) -> Unit,
    onConcentracionAdicionalChange: (Int, String) -> Unit = { _, _ -> },
    onEmpaqueYUnidadChange: (String, String) -> Unit,
    onCantidadContenidoChange: (String) -> Unit,
    onUnidadMedidaChange: (String) -> Unit,
    onCondicionVentaChange: (String) -> Unit,
    onCondicionComercialChange: (String) -> Unit,
    onPermiteFraccionarChange: (Boolean) -> Unit,
    onEsRefrigeradoChange: (Boolean) -> Unit = {},
    onEjecutarAnalisisIa: () -> Unit,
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
    busquedaForma: String = "",
    onBusquedaFormaChange: (String) -> Unit = {},
    busquedaLaboratorio: String = "",
    onBusquedaLaboratorioChange: (String) -> Unit = {},
    onCrearPrincipioActivoGlobal: (String, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onCambiarModoMedicamento: (Boolean) -> Unit = {},
    onTocarFondo: () -> Unit = {},
    esModoHorizontal: Boolean = false,
    modifier: Modifier = Modifier
) {
    // 🧩 SSOT PADRE-HIJOS (R25): Un único selector desplegado en toda la pantalla a la vez.
    // Si uno se abre, cualquier otro que estuviera abierto se cierra inmediatamente.
    var selectorAbiertoId by remember { mutableStateOf<String?>(null) }

    /**
     * Abre o cierra el selector único de la pantalla.
     *
     * Cuando un selector se repliega (porque se eligió una opción, se tocó otro
     * campo o el sistema lo cerró), su buscador se vacía: al reabrirlo se ve la
     * lista completa, nunca la búsqueda de la vez anterior.
     */
    val cambiarSelectorAbierto: (String?) -> Unit = { nuevo ->
        val anterior = selectorAbiertoId
        selectorAbiertoId = nuevo
        if (anterior == "forma_farmaceutica" && nuevo != "forma_farmaceutica") {
            onBusquedaFormaChange("")
        }
        if (anterior == "laboratorio" && nuevo != "laboratorio") {
            onBusquedaLaboratorioChange("")
        }
    }

    LaunchedEffect(campoActivo) {
        cambiarSelectorAbierto(
            when (campoActivo) {
                CampoActivoCrearProducto.CATEGORIA -> "categoria"
                CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> "principio_activo"
                CampoActivoCrearProducto.FORMA_FARMACEUTICA -> "forma_farmaceutica"
                CampoActivoCrearProducto.LABORATORIO -> "laboratorio"
                else -> null
            }
        )
    }

    val manejarTocarFondo = {
        cambiarSelectorAbierto(null)
        onTocarFondo()
    }

    // 🍎 Foco y cierre inmediato en UN SOLO TOQUE: Al tocar cualquier campo para escribir,
    // cualquier selector abierto se repliega sincrónicamente y el campo destino toma el foco
    // al instante sin requerir un segundo toque (Cero doble toque / R22 UX fluida).
    val manejarCambioCampoActivo: (CampoActivoCrearProducto) -> Unit = { campo ->
        cambiarSelectorAbierto(
            when (campo) {
                CampoActivoCrearProducto.CATEGORIA -> "categoria"
                CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> "principio_activo"
                CampoActivoCrearProducto.FORMA_FARMACEUTICA -> "forma_farmaceutica"
                CampoActivoCrearProducto.LABORATORIO -> "laboratorio"
                else -> null
            }
        )
        onCambiarCampoActivo(campo)
    }

    val manejarActivarConcentracion: (Int?) -> Unit = { indice ->
        cambiarSelectorAbierto(null)
        onActivarConcentracion(indice)
    }

    // 🧩 Cierre condicional de selector (R22/R25): cuando un selector se repliega (por dismiss del sistema),
    // SOLO se restablece selectorAbiertoId a null si el selector que lo pide sigue siendo el que estaba abierto.
    // Si la persona tocó OTRO selector, el nuevo ya tomó la batuta (selectorAbiertoId == nuevoId),
    // evitando que el evento de cierre del viejo cancele al nuevo en un milisegundo (Cero doble toque entre selectores).
    val cerrarSelectorSiEs: (String) -> Unit = { id ->
        if (selectorAbiertoId == id) {
            cambiarSelectorAbierto(null)
        }
    }

    val esOscuro = FDColors.isDark
    // Micro-borde fino estilo Apple Retina (cero bordes gruesos ni sombras Android)
    val bordePanelApple = if (esOscuro) Color(0x25FFFFFF) else Color(0x0E000000)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { manejarTocarFondo() }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    // Modo Médico: 2 Paneles Apple planos y simétricos
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Columna Izquierda: Panel de Identificación (01) + Presentación Física (03)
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
                                verticalArrangement = Arrangement.spacedBy(22.dp)
                            ) {
                                SeccionIdentificacionStudio(
                                    state = state,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    onCambiarCampoActivo = manejarCambioCampoActivo,
                                    onCategoriaChange = onCategoriaChange,
                                    busquedaCategoria = busquedaCategoria,
                                    onBusquedaCategoriaChange = onBusquedaCategoriaChange,
                                    onEjecutarAnalisisIa = onEjecutarAnalisisIa,
                                    selectorAbiertoId = selectorAbiertoId,
                                    onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                    onCerrarSelectorSiEs = cerrarSelectorSiEs
                                )
                                SeccionPresentacionStudio(
                                    state = state,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    onCambiarCampoActivo = manejarCambioCampoActivo,
                                    onEmpaqueYUnidadChange = onEmpaqueYUnidadChange,
                                    onCantidadContenidoChange = onCantidadContenidoChange,
                                    onUnidadMedidaChange = onUnidadMedidaChange,
                                    onPermiteFraccionarChange = onPermiteFraccionarChange,
                                    selectorAbiertoId = selectorAbiertoId,
                                    onCambiarSelectorAbierto = cambiarSelectorAbierto,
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
                                SeccionFarmacologicaStudio(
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
                                    onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                    onCerrarSelectorSiEs = cerrarSelectorSiEs,
                                    onQuitarPrincipioPrincipal = onQuitarPrincipioPrincipal,
                                    busquedaPrincipio = busquedaPrincipio,
                                    onBusquedaPrincipioChange = onBusquedaPrincipioChange,
                                    onPrincipioActivoGlobalSelected = onPrincipioActivoGlobalSelected,
                                    onAgregarPrincipioActivo = onAgregarPrincipioActivo,
                                    onCrearPrincipioActivoGlobal = onCrearPrincipioActivoGlobal,
                                    busquedaForma = busquedaForma,
                                    onBusquedaFormaChange = onBusquedaFormaChange,
                                    busquedaLaboratorio = busquedaLaboratorio,
                                    onBusquedaLaboratorioChange = onBusquedaLaboratorioChange,
                                    onEsRefrigeradoChange = onEsRefrigeradoChange
                                )
                            }
                        }
                    }
                } else {
                    // Modo Producto General: Panel Apple centrado a 720dp (Cero desierto blanco)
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
                            SeccionIdentificacionStudio(
                                state = state,
                                focos = focos,
                                campoActivo = campoActivo,
                                onCambiarCampoActivo = manejarCambioCampoActivo,
                                onCategoriaChange = onCategoriaChange,
                                busquedaCategoria = busquedaCategoria,
                                onBusquedaCategoriaChange = onBusquedaCategoriaChange,
                                onEjecutarAnalisisIa = onEjecutarAnalisisIa,
                                selectorAbiertoId = selectorAbiertoId,
                                onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                onCerrarSelectorSiEs = cerrarSelectorSiEs
                            )
                            SeccionPresentacionStudio(
                                state = state,
                                focos = focos,
                                campoActivo = campoActivo,
                                onCambiarCampoActivo = manejarCambioCampoActivo,
                                onEmpaqueYUnidadChange = onEmpaqueYUnidadChange,
                                onCantidadContenidoChange = onCantidadContenidoChange,
                                onUnidadMedidaChange = onUnidadMedidaChange,
                                onPermiteFraccionarChange = onPermiteFraccionarChange,
                                selectorAbiertoId = selectorAbiertoId,
                                onCambiarSelectorAbierto = cambiarSelectorAbierto,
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
                    SeccionIdentificacionStudio(
                        state = state,
                        focos = focos,
                        campoActivo = campoActivo,
                        onCambiarCampoActivo = manejarCambioCampoActivo,
                        onCategoriaChange = onCategoriaChange,
                        busquedaCategoria = busquedaCategoria,
                        onBusquedaCategoriaChange = onBusquedaCategoriaChange,
                        onEjecutarAnalisisIa = onEjecutarAnalisisIa,
                        selectorAbiertoId = selectorAbiertoId,
                        onCambiarSelectorAbierto = cambiarSelectorAbierto,
                        onCerrarSelectorSiEs = cerrarSelectorSiEs
                    )

                    AnimatedVisibility(
                        visible = state.esMedicamento,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        SeccionFarmacologicaStudio(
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
                            onCambiarSelectorAbierto = cambiarSelectorAbierto,
                            onCerrarSelectorSiEs = cerrarSelectorSiEs,
                            onQuitarPrincipioPrincipal = onQuitarPrincipioPrincipal,
                            busquedaPrincipio = busquedaPrincipio,
                            onBusquedaPrincipioChange = onBusquedaPrincipioChange,
                            onPrincipioActivoGlobalSelected = onPrincipioActivoGlobalSelected,
                            onAgregarPrincipioActivo = onAgregarPrincipioActivo,
                            onCrearPrincipioActivoGlobal = onCrearPrincipioActivoGlobal,
                            busquedaForma = busquedaForma,
                            onBusquedaFormaChange = onBusquedaFormaChange,
                            busquedaLaboratorio = busquedaLaboratorio,
                            onBusquedaLaboratorioChange = onBusquedaLaboratorioChange,
                            onEsRefrigeradoChange = onEsRefrigeradoChange
                        )
                    }

                    SeccionPresentacionStudio(
                        state = state,
                        focos = focos,
                        campoActivo = campoActivo,
                        onCambiarCampoActivo = manejarCambioCampoActivo,
                        onEmpaqueYUnidadChange = onEmpaqueYUnidadChange,
                        onCantidadContenidoChange = onCantidadContenidoChange,
                        onUnidadMedidaChange = onUnidadMedidaChange,
                        onPermiteFraccionarChange = onPermiteFraccionarChange,
                        selectorAbiertoId = selectorAbiertoId,
                        onCambiarSelectorAbierto = cambiarSelectorAbierto,
                        onCerrarSelectorSiEs = cerrarSelectorSiEs
                    )
                }
            }
        }
    }
}
}

// ═══════════════════════════════════════════════════════════════════════
// SECCIONES MODULARES DEDICADAS (R23 / R25)
// ═══════════════════════════════════════════════════════════════════════

/**
 * 01. SECCIÓN DE IDENTIFICACIÓN Y CLASIFICACIÓN.
 */
@Composable
private fun SeccionIdentificacionStudio(
    state: CrearProductoUiState,
    focos: FocosCrearProducto,
    campoActivo: CampoActivoCrearProducto,
    onCambiarCampoActivo: (CampoActivoCrearProducto) -> Unit,
    onCategoriaChange: (String) -> Unit,
    busquedaCategoria: String = "",
    onBusquedaCategoriaChange: (String) -> Unit = {},
    onEjecutarAnalisisIa: () -> Unit,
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
        CabeceraSeccionStudio(
            numero = "01",
            titulo = "Identificación y Presentación"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Nombre en catálogo
            CampoEntradaStudio(
                label = "Nombre Comercial en Catálogo *",
                subLabel = null,
                activo = campoActivo == CampoActivoCrearProducto.NOMBRE,
                error = state.errores["nombre"],
                onClick = { onCambiarCampoActivo(CampoActivoCrearProducto.NOMBRE) },
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextoConCursorParpadeante(
                        texto = state.nombre,
                        placeholder = if (state.esMedicamento) "Ej. Panadol Antigripal…" else "Ej. Alcohol, Shampoo, Pañales…",
                        activo = campoActivo == CampoActivoCrearProducto.NOMBRE,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.clasificandoIa) {
                        CircularProgressIndicator(
                            color = if (FDColors.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF),
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(14.dp)
                        )
                    } else if (state.nombre.trim().length >= 2) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Completar con IA",
                            tint = if (FDColors.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF),
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onEjecutarAnalisisIa() }
                        )
                    }
                }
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
                error = state.errores["categoria"],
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

        // Aviso discreto si la ayuda no pudo completar el autocompletado (R19).
        // Se borra solo en cuanto la persona sigue escribiendo el nombre.
        state.mensajeErrorIa?.let { mensaje ->
            Text(
                text = mensaje,
                style = FDType.Caption.copy(
                    fontSize = 11.sp,
                    color = FDColors.Error
                ),
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

/**
 * 02. SECCIÓN FARMACOLÓGICA Y CLÍNICA (PRODUCTOS MÉDICOS).
 */
@Composable
private fun SeccionFarmacologicaStudio(
    state: CrearProductoUiState,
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
    onCondicionVentaChange: (String) -> Unit,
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
    busquedaForma: String = "",
    onBusquedaFormaChange: (String) -> Unit = {},
    busquedaLaboratorio: String = "",
    onBusquedaLaboratorioChange: (String) -> Unit = {},
    onEsRefrigeradoChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(focos.farmaceutico),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CabeceraSeccionStudio(
            numero = "02",
            titulo = "Ficha Clínica y Farmacológica",
            subtitulo = "Regulado Sanitario"
        )

        // Fila 1: Principio Activo Principal + Concentración / Dosis
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Principio Activo Principal
            Box(modifier = Modifier.weight(1f)) {
                CampoEntradaStudio(
                    label = "Principio Activo *",
                    subLabel = null,
                    activo = campoActivo == CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
                    error = state.errores["principioActivo"],
                    onClick = {
                        onCambiarCampoActivo(CampoActivoCrearProducto.PRINCIPIO_ACTIVO)
                        onCambiarSelectorAbierto(if (selectorAbiertoId == "principio_activo") null else "principio_activo")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state.principioActivo.isEmpty()) "Seleccionar principio activo" else state.principioActivo,
                            style = FDType.Body.copy(
                                fontSize = 14.sp,
                                fontWeight = if (state.principioActivo.isEmpty()) FontWeight.Normal else FontWeight.Medium,
                                color = if (state.principioActivo.isEmpty()) FDColors.TextTertiary else FDColors.TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (state.principioActivo.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        onQuitarPrincipioPrincipal()
                                        onCambiarSelectorAbierto(null)
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Quitar principio activo",
                                        tint = EstiloApple.rojo,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Popover nativo de principio activo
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
                    CampoEntradaStudio(
                        label = null,
                        subLabel = null,
                        activo = campoActivo == CampoActivoCrearProducto.CONCENTRACION && indiceConcentracionAdicionalActivo == null,
                        error = state.errores["concentracionFarmaceutica"],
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
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (FDColors.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF))
                    )
                    Text(
                        text = "+ ${principio.nombre}",
                        style = FDType.Body.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ValorConcentracionSoloLectura(
                        valor = dosisAdiVal,
                        placeholder = "Dosis",
                        activo = campoActivo == CampoActivoCrearProducto.CONCENTRACION && indiceConcentracionAdicionalActivo == index,
                        onClick = { onActivarConcentracion(index) },
                        modifier = Modifier.width(82.dp)
                    )
                    SelectorCatalogoPopoverPadreApple(
                        valor = dosisAdiUni,
                        placeholder = "Unidad",
                        titulo = "Unidad de ${principio.nombre}",
                        items = state.unidadesConcentracionDisponibles,
                        onSeleccionar = { nuevaUni ->
                            onConcentracionAdicionalChange(index, CatalogoFarmaceutico.unirDosis(dosisAdiVal, nuevaUni))
                            onCambiarSelectorAbierto(null)
                        },
                        anchoMenu = 140.dp,
                        abiertoExterno = selectorAbiertoId == "dosis_unidad_adicional_$index",
                        onAbrirChange = { nuevo ->
                            if (nuevo) onCambiarSelectorAbierto("dosis_unidad_adicional_$index")
                            else onCerrarSelectorSiEs("dosis_unidad_adicional_$index")
                        },
                        modifier = Modifier.width(100.dp)
                    )
                    IconButton(
                        onClick = { onQuitarPrincipioAdicional(index) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Quitar principio adicional",
                            tint = EstiloApple.rojo,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Aviso discreto cuando falta concentración en un principio activo adicional
        state.errores["principiosAdicionales"]?.let { errAdicionales ->
            Text(
                text = errAdicionales,
                style = FDType.Caption.copy(
                    fontSize = 11.sp,
                    color = FDColors.Error
                ),
                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
            )
        }

        // Fila 2: Forma Farmacéutica, Laboratorio Oficial, Registro Sanitario
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Forma Farmacéutica
            SelectorCatalogoPopoverPadreApple(
                label = "Forma Farmacéutica *",
                subLabel = null,
                valor = state.formaFarmaceutica,
                placeholder = "Seleccionar forma",
                titulo = "Forma farmacéutica",
                items = state.formasFarmaceuticasDisponibles,
                onSeleccionar = { ff ->
                    onFormaFarmaceuticaChange(ff)
                    onCambiarSelectorAbierto(null)
                },
                error = state.errores["formaFarmaceutica"],
                activo = campoActivo == CampoActivoCrearProducto.FORMA_FARMACEUTICA,
                busquedaExterna = busquedaForma,
                onBusquedaExternaChange = onBusquedaFormaChange,
                onClickCampo = { onCambiarCampoActivo(CampoActivoCrearProducto.FORMA_FARMACEUTICA) },
                abiertoExterno = selectorAbiertoId == "forma_farmaceutica",
                onAbrirChange = { nuevo ->
                    if (nuevo) onCambiarSelectorAbierto("forma_farmaceutica")
                    else onCerrarSelectorSiEs("forma_farmaceutica")
                },
                modifier = Modifier.weight(1f)
            )

            // Laboratorio Oficial
            SelectorCatalogoPopoverPadreApple(
                label = "Laboratorio Oficial *",
                subLabel = null,
                valor = state.laboratorio,
                placeholder = "Elegir laboratorio",
                titulo = "Laboratorio",
                items = state.estadoLaboratoriosEnTexto.valoresConfirmados(),
                onSeleccionar = { lab ->
                    onLaboratorioChange(lab)
                    onCambiarSelectorAbierto(null)
                },
                permiteCrear = true,
                textoCrear = "+ Crear nuevo laboratorio",
                onCrear = { lab ->
                    onLaboratorioChange(lab)
                    onCambiarSelectorAbierto(null)
                },
                error = state.errores["laboratorio"],
                activo = campoActivo == CampoActivoCrearProducto.LABORATORIO,
                busquedaExterna = busquedaLaboratorio,
                onBusquedaExternaChange = onBusquedaLaboratorioChange,
                onClickCampo = { onCambiarCampoActivo(CampoActivoCrearProducto.LABORATORIO) },
                abiertoExterno = selectorAbiertoId == "laboratorio",
                onAbrirChange = { nuevo ->
                    if (nuevo) onCambiarSelectorAbierto("laboratorio")
                    else onCerrarSelectorSiEs("laboratorio")
                },
                modifier = Modifier.weight(1f)
            )

            // Registro Sanitario
            CampoEntradaStudio(
                label = "Registro Sanitario *",
                subLabel = null,
                activo = campoActivo == CampoActivoCrearProducto.REGISTRO_SANITARIO,
                error = state.errores["registroSanitario"],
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

        // Fila 3: Condición de Dispensación + Régimen Comercial
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .bringIntoViewRequester(focos.condicionVenta),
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
                    error = state.errores["condicionVenta"],
                    resaltadoIa = state.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_CLASIFICACION),
                    onSeleccionar = { cv ->
                        onCondicionVentaChange(cv.clave)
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
                modifier = Modifier
                    .weight(1f)
                    .bringIntoViewRequester(focos.condicionComercial),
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
                    error = state.errores["condicionComercial"],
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

        // Cadena de frío al pie de la ficha farmacológica: el interruptor deja
        // marcado el producto que exige nevera (insulina, vacunas…).
        HorizontalDivider(
            thickness = 0.5.dp,
            color = if (FDColors.isDark) Color(0x22FFFFFF) else Color(0x0F000000),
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
                    text = "Cadena de frío",
                    style = FDType.Body.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    )
                )
                Text(
                    text = if (state.esRefrigerado) {
                        "Requiere refrigeración constante, como insulina o vacunas."
                    } else {
                        "No requiere refrigeración."
                    },
                    style = FDType.BodySmall.copy(
                        fontSize = 11.5.sp,
                        color = FDColors.TextSecondary
                    )
                )
            }

            InterruptorApple(
                activo = state.esRefrigerado,
                onToggle = { onEsRefrigeradoChange(!state.esRefrigerado) }
            )
        }
    }
}

/**
 * 03. SECCIÓN DE PRESENTACIÓN FÍSICA, CÓDIGO Y FRACCIONAMIENTO.
 */
@Composable
private fun SeccionPresentacionStudio(
    state: CrearProductoUiState,
    focos: FocosCrearProducto,
    campoActivo: CampoActivoCrearProducto,
    onCambiarCampoActivo: (CampoActivoCrearProducto) -> Unit,
    onEmpaqueYUnidadChange: (String, String) -> Unit,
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
            Text(
                text = "Presentación Física de Venta *",
                style = FDType.Label.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = FDColors.TextPrimary,
                    letterSpacing = 0.sp
                )
            )
            FilaPresentacionFisicaApple(
                empaque = state.empaque,
                cantidad = state.cantidadContenido,
                unidad = state.unidadMedida,
                onEmpaqueYUnidadChange = { emp, uni ->
                    onEmpaqueYUnidadChange(emp, uni)
                    onCambiarSelectorAbierto(null)
                },
                onCantidadChange = onCantidadContenidoChange,
                onUnidadChange = { uni ->
                    onUnidadMedidaChange(uni)
                    onCambiarSelectorAbierto(null)
                },
                onActivarCantidad = { onCambiarCampoActivo(CampoActivoCrearProducto.PRESENTACION) },
                cantidadSoloLectura = true,
                cantidadActiva = campoActivo == CampoActivoCrearProducto.PRESENTACION,
                empaquesDisponibles = state.empaquesCompatiblesFicha,
                unidadesDisponibles = state.unidadesContenidoCompatiblesFicha,
                empaqueAbiertoExterno = selectorAbiertoId == "empaque",
                onEmpaqueAbrirChange = { nuevo ->
                    if (nuevo) onCambiarSelectorAbierto("empaque")
                    else onCerrarSelectorSiEs("empaque")
                },
                unidadAbiertaExterno = selectorAbiertoId == "unidad_medida",
                onUnidadAbrirChange = { nuevo ->
                    if (nuevo) onCambiarSelectorAbierto("unidad_medida")
                    else onCerrarSelectorSiEs("unidad_medida")
                },
                modifier = Modifier.fillMaxWidth()
            )
            // Aviso de validación limpio cuando el envase, cantidad o unidad requieren corrección
            val errorPresentacion = state.errores["empaque"]
                ?: state.errores["cantidadContenido"]
                ?: state.errores["unidadMedida"]
            if (errorPresentacion != null) {
                Text(
                    text = errorPresentacion,
                    style = FDType.Caption.copy(
                        fontSize = 11.sp,
                        color = FDColors.Error
                    ),
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )
            }
        }

        // Código de barras en fila dedicada (44dp de altura ergonómica)
        CampoEntradaStudio(
            label = "Código de Barras",
            subLabel = null,
            activo = campoActivo == CampoActivoCrearProducto.CODIGO_BARRAS,
            error = state.errores["codigoBarras"],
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

        // Aviso discreto si la búsqueda en otras sedes no se pudo completar por red (R19).
        // Se borra solo en cuanto la persona toca el código o la búsqueda vuelve a salir.
        state.mensajeErrorOtraSede?.let { mensaje ->
            Text(
                text = mensaje,
                style = FDType.Caption.copy(
                    fontSize = 11.sp,
                    color = FDColors.Error
                ),
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        // Fila Venta Fraccionada estilo Apple Settings List Row (sin cajas anidadas Android)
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
                enabled = state.puedeFraccionarPresentacion,
                onToggle = { onPermiteFraccionarChange(!state.permiteFraccionar) }
            )
        }
    }
}

/**
 * Cabecera editorial de sección con tipografía Apple y línea Retina fina.
 */
@Composable
private fun CabeceraSeccionStudio(
    numero: String,
    titulo: String,
    subtitulo: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = numero,
                    style = FDType.Label.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (FDColors.isDark) Color(0x77FFFFFF) else Color(0x77000000)
                    )
                )
                Text(
                    text = titulo,
                    style = FDType.Heading3.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary,
                        letterSpacing = (-0.2).sp
                    )
                )
            }
            if (subtitulo != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (FDColors.isDark) Color(0x223B82F6) else Color(0x15007AFF),
                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0x443B82F6) else Color(0x30007AFF))
                ) {
                    Text(
                        text = subtitulo,
                        style = FDType.Caption.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (FDColors.isDark) Color(0xFF93C5FD) else Color(0xFF007AFF)
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = if (FDColors.isDark) Color(0x1FFFFFFF) else Color(0x0C000000)
        )
    }
}

/**
 * Contenedor de entrada táctil estilo Apple System Gray con foco en Apple Blue.
 */
@Composable
private fun CampoEntradaStudio(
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
            else -> Color(0xFFF2F2F7) // Apple System Gray 6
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

/**
 * 🍏 TEXTO CON CURSOR VERTICAL PARPADEANTE ESTILO APPLE.
 */
@Composable
fun TextoConCursorParpadeante(
    texto: String,
    placeholder: String,
    activo: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "cursorBlink")
    val alphaCursor by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1000
                1f at 0
                1f at 500
                0f at 501
                0f at 999
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "cursorAlpha"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (texto.isEmpty()) {
            if (activo) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(if (FDColors.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF))
                        .alpha(alphaCursor)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = placeholder,
                style = FDType.Body.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = FDColors.TextTertiary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = texto,
                style = FDType.Body.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FDColors.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (activo) {
                Spacer(modifier = Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(if (FDColors.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF))
                        .alpha(alphaCursor)
                )
            }
        }
    }
}

/**
 * Muestra una concentración como texto de solo lectura para principios adicionales.
 */
@Composable
private fun ValorConcentracionSoloLectura(
    valor: String,
    placeholder: String,
    activo: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val esOscuro = FDColors.isDark
    val fondo = if (esOscuro) {
        if (activo) Color(0xFF2C2C2E) else Color(0xFF1C1C1E)
    } else {
        if (activo) Color.White else Color(0xFFF2F2F7)
    }
    val borde = if (esOscuro) {
        if (activo) Color(0xFF0A84FF) else Color(0x25FFFFFF)
    } else {
        if (activo) Color(0xFF007AFF) else Color(0x12000000)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fondo)
            .border(
                width = if (activo) 1.dp else 0.5.dp,
                color = borde,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = valor.ifBlank { placeholder },
            style = FDType.Body.copy(
                fontSize = 13.5.sp,
                fontWeight = if (valor.isBlank()) FontWeight.Normal else FontWeight.Medium,
                color = if (valor.isBlank()) FDColors.TextTertiary else FDColors.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
