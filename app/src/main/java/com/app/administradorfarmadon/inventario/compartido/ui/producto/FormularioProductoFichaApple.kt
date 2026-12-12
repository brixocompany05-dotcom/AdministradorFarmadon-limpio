package com.app.administradorfarmadon.inventario.compartido.ui.producto

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.FocosCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CampoActivoCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.FarmacologicoProductoUi
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.IdentificacionProductoUi
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.PresentacionProductoUi
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.ui.producto.secciones.SeccionIdentificacionProductoApple
import com.app.administradorfarmadon.inventario.compartido.ui.producto.secciones.SeccionFarmacologicaProductoApple
import com.app.administradorfarmadon.inventario.compartido.ui.producto.secciones.SeccionPresentacionProductoApple

/**
 * Formulario de la ficha de producto (crear y editar), estilo Apple Studio
 * Inset Grouped. Una sola implementación para las dos pantallas: solo
 * cambian los datos y callbacks que entran, nunca la lógica visual
 * (R23/R29).
 *
 * Características de diseño Apple:
 * - Paneles planos sin elevación (micro-bordes sutiles).
 * - Numeración y tipografía limpias (01 Identificación · 02 Ficha clínica ·
 *   03 Presentación física).
 * - Inspector de trabajo de 2 columnas simétricas en horizontal, o formato
 *   vertical continuo en ventanas angostas.
 * - Un único selector desplegado en toda la pantalla a la vez (R25).
 * - Foco directo al campo en un solo toque (cero doble toque).
 *
 * @param identificacion Datos de la sección 01.
 * @param farmacologica Datos de la sección 02 (solo visibles en medicamento).
 * @param presentacion Datos de la sección 03.
 * @param focos Anclas de desplazamiento y foco del teclado.
 * @param campoActivo Campo con el foco lógico actual.
 * @param indiceConcentracionAdicionalActivo null = concentración principal;
 *        índice = concentración de un principio adicional.
 * @param onEjecutarAnalisisIa Acción de la ayuda; null si no se ofrece.
 * @param permitirQuitarPrincipios false cuando quitar principios está
 *        protegido (producto con existencias o historial).
 * @param selectorAbiertoId Qué selector está desplegado (null = ninguno).
 * @param onSelectorAbiertoChange La pantalla es dueña de qué selector se abre.
 */
@Composable
fun FormularioProductoFichaApple(
    identificacion: IdentificacionProductoUi,
    farmacologica: FarmacologicoProductoUi,
    presentacion: PresentacionProductoUi,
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
    onCondicionVentaChange: (CondicionVenta) -> Unit,
    onCondicionComercialChange: (String) -> Unit,
    onPermiteFraccionarChange: (Boolean) -> Unit,
    onCategoriaChange: (String) -> Unit,
    onLaboratorioChange: (String) -> Unit = {},
    onFormaFarmaceuticaChange: (String) -> Unit = {},
    onEsRefrigeradoChange: (Boolean) -> Unit = {},
    onEjecutarAnalisisIa: (() -> Unit)? = null,
    onPrincipioActivoGlobalSelected: (PrincipioActivoGlobal) -> Unit = {},
    onAgregarPrincipioActivo: (PrincipioActivoGlobal) -> Unit = {},
    onQuitarPrincipioPrincipal: () -> Unit = {},
    busquedaPrincipio: String = "",
    onBusquedaPrincipioChange: (String) -> Unit = {},
    onCrearPrincipioActivoGlobal: (String, Boolean, Boolean) -> Unit = { _, _, _ -> },
    selectorAbiertoId: String?,
    onSelectorAbiertoChange: (String?) -> Unit,
    busquedaCategoria: String = "",
    onBusquedaCategoriaChange: (String) -> Unit = {},
    busquedaForma: String = "",
    onBusquedaFormaChange: (String) -> Unit = {},
    busquedaLaboratorio: String = "",
    onBusquedaLaboratorioChange: (String) -> Unit = {},
    permitirQuitarPrincipios: Boolean = true,
    onCambiarModoMedicamento: ((Boolean) -> Unit)? = null,
    onTocarFondo: () -> Unit = {},
    esModoHorizontal: Boolean = false,
    mostrarPopoversFlotantes: Boolean = true,
    usarSelectoresInline: Boolean = false,
    onGenerarEan13: (() -> Unit)? = null,
    onLimpiarNombre: (() -> Unit)? = null,
    onLimpiarCodigoBarras: (() -> Unit)? = null,
    onLimpiarRegistro: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // SSOT PADRE-HIJOS (R25): Un unico selector desplegado en toda la pantalla
    // a la vez. La pantalla es duena de cual esta abierto para que Atras,
    // Escape, la cabecera y cualquier accion exterior puedan cerrarlo.
    /**
     * Abre o cierra el selector único de la pantalla.
     *
     * Cuando un selector se repliega (porque se eligió una opción, se tocó
     * otro campo o el sistema lo cerró), su buscador se vacía: al reabrirlo
     * se ve la lista completa, nunca la búsqueda de la vez anterior.
     */
    val cambiarSelectorAbierto: (String?) -> Unit = { nuevo ->
        val anterior = selectorAbiertoId
        onSelectorAbiertoChange(nuevo)
        if (anterior == "categoria" && nuevo != "categoria") {
            onBusquedaCategoriaChange("")
        }
        if (anterior == "principio_activo" && nuevo != "principio_activo") {
            onBusquedaPrincipioChange("")
        }
        if (anterior == "forma_farmaceutica" && nuevo != "forma_farmaceutica") {
            onBusquedaFormaChange("")
        }
        if (anterior == "laboratorio" && nuevo != "laboratorio") {
            onBusquedaLaboratorioChange("")
        }
    }

    LaunchedEffect(campoActivo, mostrarPopoversFlotantes, usarSelectoresInline) {
        if (usarSelectoresInline) {
            // En modo inline el selector vive en la ficha izquierda sin depender de campoActivo.
        } else if (mostrarPopoversFlotantes) {
            cambiarSelectorAbierto(
                when (campoActivo) {
                    CampoActivoCrearProducto.CATEGORIA -> "categoria"
                    CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> "principio_activo"
                    CampoActivoCrearProducto.FORMA_FARMACEUTICA -> "forma_farmaceutica"
                    CampoActivoCrearProducto.LABORATORIO -> "laboratorio"
                    CampoActivoCrearProducto.EMPAQUE -> "empaque"
                    CampoActivoCrearProducto.UNIDAD_MEDIDA -> "unidad_medida"
                    CampoActivoCrearProducto.UNIDAD_CONCENTRACION -> "dosis_unidad_principal"
                    else -> null
                }
            )
        } else {
            cambiarSelectorAbierto(null)
        }
    }

    val manejarTocarFondo = {
        cambiarSelectorAbierto(null)
        onTocarFondo()
    }

    // Foco y cierre inmediato en UN SOLO TOQUE: al tocar cualquier campo para escribir,
    // cualquier selector abierto se repliega sincrónicamente y el campo destino toma el foco
    // al instante sin requerir un segundo toque (Cero doble toque / R22 UX fluida).
    val manejarCambioCampoActivo: (CampoActivoCrearProducto) -> Unit = { campo ->
        if (usarSelectoresInline) {
            cambiarSelectorAbierto(null)
        } else if (mostrarPopoversFlotantes) {
            cambiarSelectorAbierto(
                when (campo) {
                    CampoActivoCrearProducto.CATEGORIA -> "categoria"
                    CampoActivoCrearProducto.PRINCIPIO_ACTIVO -> "principio_activo"
                    CampoActivoCrearProducto.FORMA_FARMACEUTICA -> "forma_farmaceutica"
                    CampoActivoCrearProducto.LABORATORIO -> "laboratorio"
                    CampoActivoCrearProducto.EMPAQUE -> "empaque"
                    CampoActivoCrearProducto.UNIDAD_MEDIDA -> "unidad_medida"
                    CampoActivoCrearProducto.UNIDAD_CONCENTRACION -> "dosis_unidad_principal"
                    else -> null
                }
            )
        }
        onCambiarCampoActivo(campo)
    }

    val manejarActivarConcentracion: (Int?) -> Unit = { indice ->
        cambiarSelectorAbierto(null)
        onActivarConcentracion(indice)
    }

    // Cierre condicional de selector (R22/R25): cuando un selector se repliega (por dismiss
    // del sistema), SOLO se restablece selectorAbiertoId a null si el selector que lo pide
    // sigue siendo el que estaba abierto. Si la persona tocó OTRO selector, el nuevo ya tomó
    // la batuta, evitando que el evento de cierre del viejo cancele al nuevo (cero doble toque).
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
                // DISTRIBUCIÓN WORKSTATION HORIZONTAL (TABLET LANDSCAPE)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(tween(260, easing = FastOutSlowInEasing)),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (identificacion.esMedicamento) {
                        // Modo Médico: 2 Paneles Apple planos y simétricos
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Columna Izquierda: Identificación (01) + Presentación Física (03)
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
                                    SeccionIdentificacionProductoApple(
                                        ui = identificacion,
                                        focos = focos,
                                        campoActivo = campoActivo,
                                        onCambiarCampoActivo = manejarCambioCampoActivo,
                                        onCategoriaChange = onCategoriaChange,
                                        busquedaCategoria = busquedaCategoria,
                                        onBusquedaCategoriaChange = onBusquedaCategoriaChange,
                                        onEjecutarAnalisisIa = onEjecutarAnalisisIa,
                                        selectorAbiertoId = selectorAbiertoId,
                                        onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                        onCerrarSelectorSiEs = cerrarSelectorSiEs,
                                        onLimpiarNombre = onLimpiarNombre
                                    )
                                    SeccionPresentacionProductoApple(
                                        ui = presentacion,
                                        focos = focos,
                                        campoActivo = campoActivo,
                                        onCambiarCampoActivo = manejarCambioCampoActivo,
                                        onEmpaqueYUnidadChange = onEmpaqueYUnidadChange,
                                        onCantidadContenidoChange = onCantidadContenidoChange,
                                        onUnidadMedidaChange = onUnidadMedidaChange,
                                        onPermiteFraccionarChange = onPermiteFraccionarChange,
                                        selectorAbiertoId = selectorAbiertoId,
                                        onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                        onCerrarSelectorSiEs = cerrarSelectorSiEs,
                                        onLimpiarCodigoBarras = onLimpiarCodigoBarras
                                    )
                                }
                            }

                            // Columna Derecha: Ficha Farmacológica y Clínica (02)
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
                                    SeccionFarmacologicaProductoApple(
                                        ui = farmacologica,
                                        focos = focos,
                                        campoActivo = campoActivo,
                                        indiceConcentracionAdicionalActivo = indiceConcentracionAdicionalActivo,
                                        onCambiarCampoActivo = manejarCambioCampoActivo,
                                        onActivarConcentracion = manejarActivarConcentracion,
                                        onQuitarPrincipioAdicional = onQuitarPrincipioAdicional,
                                        onQuitarPrincipioPrincipal = onQuitarPrincipioPrincipal,
                                        onConcentracionChange = onConcentracionChange,
                                        onConcentracionAdicionalChange = onConcentracionAdicionalChange,
                                        onLaboratorioChange = onLaboratorioChange,
                                        onFormaFarmaceuticaChange = onFormaFarmaceuticaChange,
                                        onCondicionVentaChange = onCondicionVentaChange,
                                        onCondicionComercialChange = onCondicionComercialChange,
                                        onEsRefrigeradoChange = onEsRefrigeradoChange,
                                        busquedaPrincipio = busquedaPrincipio,
                                        onBusquedaPrincipioChange = onBusquedaPrincipioChange,
                                        onPrincipioActivoGlobalSelected = onPrincipioActivoGlobalSelected,
                                        onAgregarPrincipioActivo = onAgregarPrincipioActivo,
                                        onCrearPrincipioActivoGlobal = onCrearPrincipioActivoGlobal,
                                        busquedaForma = busquedaForma,
                                        onBusquedaFormaChange = onBusquedaFormaChange,
                                        busquedaLaboratorio = busquedaLaboratorio,
                                        onBusquedaLaboratorioChange = onBusquedaLaboratorioChange,
                                        permitirQuitarPrincipios = permitirQuitarPrincipios,
                                        selectorAbiertoId = selectorAbiertoId,
                                        onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                        onCerrarSelectorSiEs = cerrarSelectorSiEs,
                                        onLimpiarRegistro = onLimpiarRegistro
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
                                SeccionIdentificacionProductoApple(
                                    ui = identificacion,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    onCambiarCampoActivo = manejarCambioCampoActivo,
                                    onCategoriaChange = onCategoriaChange,
                                    busquedaCategoria = busquedaCategoria,
                                    onBusquedaCategoriaChange = onBusquedaCategoriaChange,
                                    onEjecutarAnalisisIa = onEjecutarAnalisisIa,
                                    selectorAbiertoId = selectorAbiertoId,
                                    onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                    onCerrarSelectorSiEs = cerrarSelectorSiEs,
                                    onLimpiarNombre = onLimpiarNombre
                                )
                                SeccionPresentacionProductoApple(
                                    ui = presentacion,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    onCambiarCampoActivo = manejarCambioCampoActivo,
                                    onEmpaqueYUnidadChange = onEmpaqueYUnidadChange,
                                    onCantidadContenidoChange = onCantidadContenidoChange,
                                    onUnidadMedidaChange = onUnidadMedidaChange,
                                    onPermiteFraccionarChange = onPermiteFraccionarChange,
                                    selectorAbiertoId = selectorAbiertoId,
                                    onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                    onCerrarSelectorSiEs = cerrarSelectorSiEs,
                                    onLimpiarCodigoBarras = onLimpiarCodigoBarras
                                )
                            }
                        }
                    }
                }
            } else {
                // DISTRIBUCIÓN VERTICAL DESAHOGADA EN TARJETAS INDEPENDIENTES APPLE (TABLET/DOCK O MÓVIL)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // ── TARJETA 01: IDENTIFICACIÓN ──
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { manejarTocarFondo() },
                        shape = RoundedCornerShape(20.dp),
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
                            SeccionIdentificacionProductoApple(
                                ui = identificacion,
                                focos = focos,
                                campoActivo = campoActivo,
                                onCambiarCampoActivo = manejarCambioCampoActivo,
                                onCategoriaChange = onCategoriaChange,
                                busquedaCategoria = busquedaCategoria,
                                onBusquedaCategoriaChange = onBusquedaCategoriaChange,
                                onEjecutarAnalisisIa = onEjecutarAnalisisIa,
                                selectorAbiertoId = selectorAbiertoId,
                                onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                onCerrarSelectorSiEs = cerrarSelectorSiEs,
                                onLimpiarNombre = onLimpiarNombre,
                                mostrarPopoverFlotante = mostrarPopoversFlotantes,
                                usarSelectorInline = usarSelectoresInline,
                                apilarEnVertical = true
                            )
                        }
                    }

                    // ── TARJETA 02: PRESENTACIÓN FÍSICA Y VENTA ──
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { manejarTocarFondo() },
                        shape = RoundedCornerShape(20.dp),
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
                            SeccionPresentacionProductoApple(
                                ui = presentacion,
                                focos = focos,
                                campoActivo = campoActivo,
                                onCambiarCampoActivo = manejarCambioCampoActivo,
                                onEmpaqueYUnidadChange = onEmpaqueYUnidadChange,
                                onCantidadContenidoChange = onCantidadContenidoChange,
                                onUnidadMedidaChange = onUnidadMedidaChange,
                                onPermiteFraccionarChange = onPermiteFraccionarChange,
                                selectorAbiertoId = selectorAbiertoId,
                                onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                onCerrarSelectorSiEs = cerrarSelectorSiEs,
                                onLimpiarCodigoBarras = onLimpiarCodigoBarras,
                                usarSelectorInline = usarSelectoresInline,
                                onGenerarEan13 = onGenerarEan13
                            )
                        }
                    }

                    // ── TARJETA 03: FICHA CLÍNICA Y FARMACOLÓGICA (Si es Medicamento) ──
                    AnimatedVisibility(
                        visible = identificacion.esMedicamento,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { manejarTocarFondo() },
                            shape = RoundedCornerShape(20.dp),
                            color = EstiloApple.fondoTarjeta,
                            border = BorderStroke(0.8.dp, EstiloApple.verde.copy(alpha = 0.28f)),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                SeccionFarmacologicaProductoApple(
                                    ui = farmacologica,
                                    focos = focos,
                                    campoActivo = campoActivo,
                                    indiceConcentracionAdicionalActivo = indiceConcentracionAdicionalActivo,
                                    onCambiarCampoActivo = manejarCambioCampoActivo,
                                    onActivarConcentracion = manejarActivarConcentracion,
                                    onQuitarPrincipioAdicional = onQuitarPrincipioAdicional,
                                    onQuitarPrincipioPrincipal = onQuitarPrincipioPrincipal,
                                    onConcentracionChange = onConcentracionChange,
                                    onConcentracionAdicionalChange = onConcentracionAdicionalChange,
                                    onLaboratorioChange = onLaboratorioChange,
                                    onFormaFarmaceuticaChange = onFormaFarmaceuticaChange,
                                    onCondicionVentaChange = onCondicionVentaChange,
                                    onCondicionComercialChange = onCondicionComercialChange,
                                    onEsRefrigeradoChange = onEsRefrigeradoChange,
                                    busquedaPrincipio = busquedaPrincipio,
                                    onBusquedaPrincipioChange = onBusquedaPrincipioChange,
                                    onPrincipioActivoGlobalSelected = onPrincipioActivoGlobalSelected,
                                    onAgregarPrincipioActivo = onAgregarPrincipioActivo,
                                    onCrearPrincipioActivoGlobal = onCrearPrincipioActivoGlobal,
                                    busquedaForma = busquedaForma,
                                    onBusquedaFormaChange = onBusquedaFormaChange,
                                    busquedaLaboratorio = busquedaLaboratorio,
                                    onBusquedaLaboratorioChange = onBusquedaLaboratorioChange,
                                    permitirQuitarPrincipios = permitirQuitarPrincipios,
                                    selectorAbiertoId = selectorAbiertoId,
                                    onCambiarSelectorAbierto = cambiarSelectorAbierto,
                                    onCerrarSelectorSiEs = cerrarSelectorSiEs,
                                    mostrarPopoverFlotante = mostrarPopoversFlotantes,
                                    usarSelectorInline = usarSelectoresInline,
                                    onLimpiarRegistro = onLimpiarRegistro
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
