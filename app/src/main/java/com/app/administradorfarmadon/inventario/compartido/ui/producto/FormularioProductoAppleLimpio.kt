package com.app.administradorfarmadon.inventario.compartido.ui.producto

import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.aModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.teclado.viora.rememberCampoTextoViora
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.DollarSign
import compose.icons.feathericons.HelpCircle
import compose.icons.feathericons.Layers
import compose.icons.feathericons.Lock
import compose.icons.feathericons.Package
import compose.icons.feathericons.Plus
import compose.icons.feathericons.Shield
import compose.icons.feathericons.Tag
import compose.icons.feathericons.X
import compose.icons.feathericons.Zap
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CampoActivoCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.PanelOpcionesSelectorApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.POSICION_VERTICAL_SELECTOR
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.SelectorCondicionComercialApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.SelectorPrincipioActivoPopoverApple
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Formulario único estilo Apple iPadOS para Crear y Editar Producto.
 *
 * Reemplaza el layout de 2 columnas con teclado en pantalla por una hoja
 * centrada limpia con el estándar Apple:
 * - Cabecera: Cancelar | Nuevo producto / Editar producto | Guardar
 * - Control segmentado: Producto | Medicamento
 * - Tarjeta 1: Nombre, Categoría y Código (+ Auto)
 * - Tarjeta 2 (solo Medicamento): Principio activo (catálogo global con
 *   popover buscable), Concentración y Forma (opcionales), Laboratorio
 *   (catálogo) y Registro sanitario (opcional), Receta médica y Condición
 *   comercial. El medicamento nace con lo esencial; nada más bloquea el alta.
 * - Tarjeta 3: Envase, Unidades en contenido, Unidad y Venta fraccionada
 * - Tarjeta 4: Precio de venta (sin costo de compra ni IGV)
 */
@Composable
fun FormularioProductoAppleLimpio(
    titulo: String,
    esMedicamento: Boolean,
    bloquearCambioTipo: Boolean = false,
    onCambiarTipo: (Boolean) -> Unit,
    nombre: String,
    onNombreChange: (String) -> Unit,
    errorNombre: String? = null,
    categoria: String,
    categoriasDisponibles: List<String>,
    onCategoriaChange: (String) -> Unit,
    errorCategoria: String? = null,
    codigoBarras: String,
    onCodigoBarrasChange: (String) -> Unit,
    onGenerarCodigo: () -> Unit,
    errorCodigoBarras: String? = null,
    // Principio activo: sale del catálogo global compartido (R25); la persona
    // lo busca y elige, o lo crea desde el mismo popover. Nunca texto libre.
    principioActivo: String,
    estadoPrincipiosActivos: EstadoCatalogo<PrincipioActivoGlobal>,
    onPrincipioActivoGlobalSelected: (PrincipioActivoGlobal) -> Unit,
    onPrincipioActivoGlobalCrear: (String, Boolean, Boolean) -> Unit,
    creandoPrincipioActivo: Boolean,
    errorPrincipioActivoGlobal: String?,
    selectorPrincipioAbierto: Boolean,
    onSelectorPrincipioAbrirChange: (Boolean) -> Unit,
    // Selectores simples: la pantalla Padre decide cuál está abierto para poder
    // cerrar el teclado al abrirlos y reabrirlo solo cuando se toque un campo de texto.
    selectorAbiertoId: String? = null,
    onSelectorAbiertoChange: ((String?) -> Unit)? = null,
    // Búsqueda del popover de principios: la dueña es la pantalla (el teclado
    // físico escribe aquí); el formulario solo la muestra y la limpia.
    busquedaPrincipio: String,
    onBusquedaPrincipioChange: (String) -> Unit,
    errorPrincipioActivo: String? = null,
    // Principios activos adicionales (productos compuestos): cada uno conserva
    // su propia concentración y puede quitarse cuando la ficha es editable.
    principiosAdicionales: List<PrincipioActivoProducto> = emptyList(),
    onAgregarPrincipioActivo: (PrincipioActivoGlobal) -> Unit = {},
    onQuitarPrincipioAdicional: (Int) -> Unit = {},
    onQuitarPrincipioPrincipal: (() -> Unit)? = null,
    onConcentracionAdicionalChange: (Int, String) -> Unit = { _, _ -> },
    // El teclado físico necesita saber qué fila de concentración está activa;
    // el principio principal y cada adicional comparten el mismo enum de campo.
    onConcentracionPrincipalTocada: () -> Unit = {},
    onConcentracionAdicionalTocada: (Int) -> Unit = { _ -> },
    errorPrincipiosAdicionales: String? = null,
    permitirAgregarPrincipios: Boolean? = null,
    cantidadPrincipiosProtegidos: Int = 0,
    puedeEditarDosisAdicional: ((Int) -> Boolean)? = null,
    // Datos clínicos opcionales: nacen vacíos y se completan cuando la
    // persona los tiene a mano; lo escrito se valida en su campo (R28).
    concentracionFarmaceutica: String,
    onConcentracionFarmaceuticaChange: (String) -> Unit,
    errorConcentracion: String? = null,
    formaFarmaceutica: String,
    formasDisponibles: List<String>,
    onFormaFarmaceuticaChange: (String) -> Unit,
    errorFormaFarmaceutica: String? = null,
    // Laboratorio: sale del catálogo global compartido; elegirlo de la lista
    // canónica evita variantes de escritura de la misma marca.
    laboratorio: String,
    laboratoriosDisponibles: List<String>,
    onLaboratorioSelected: (String) -> Unit,
    errorLaboratorio: String? = null,
    registroSanitario: String,
    onRegistroSanitarioChange: (String) -> Unit,
    errorRegistroSanitario: String? = null,
    requiereReceta: Boolean,
    onRequiereRecetaChange: (Boolean) -> Unit,
    condicionComercial: String,
    onCondicionComercialChange: (String) -> Unit,
    errorCondicionComercial: String? = null,
    empaque: String,
    empaquesDisponibles: List<String>,
    onEmpaqueChange: (String) -> Unit,
    errorEmpaque: String? = null,
    cantidadContenido: String,
    onCantidadContenidoChange: (String) -> Unit,
    errorCantidad: String? = null,
    unidadMedida: String,
    unidadesDisponibles: List<String>,
    onUnidadMedidaChange: (String) -> Unit,
    errorUnidad: String? = null,
    permiteFraccionar: Boolean,
    onPermiteFraccionarChange: (Boolean) -> Unit,
    // Sincroniza el campo tocado con el teclado físico: al tocar un campo de
    // texto, la pantalla fija su campo activo para que lo tecleado caiga
    // donde la persona ve el cursor (el mismo camino único del Tab).
    onCampoTocado: (CampoActivoCrearProducto) -> Unit,
    mostrarPrecio: Boolean = true,
    precioEditable: Boolean = true,
    precioVentaTexto: String = "",
    onPrecioVentaChange: (String) -> Unit = {},
    bloquearIdentidadFisica: Boolean = false,
    estaGuardando: Boolean = false,
    puedeGuardar: Boolean = true,
    mensajeErrorGeneral: String? = null,
    onCancelar: () -> Unit,
    onGuardar: () -> Unit,
    onAbrirGuia: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val moneda = remember { MonedaHelper.simboloMoneda() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
            .background(EstiloApple.fondoAgrupado)
    ) {
        // Cabecera moderna tipo hoja ejecutiva iPadOS: cierre discreto | título + contexto | ayuda discreta + guardar
        Surface(
            color = EstiloApple.fondoCabeceraPanel,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
                            .toqueApple(enabled = !estaGuardando, onClick = onCancelar)
                            .padding(start = 10.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = null,
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Cancelar",
                            color = EstiloApple.textoTitulo,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = titulo,
                            color = EstiloApple.textoTitulo,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (esMedicamento) {
                                "Ficha clínica · Completa solo lo esencial"
                            } else {
                                "Catálogo general · Completa solo lo esencial"
                            },
                            color = EstiloApple.textoSecundario,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (onAbrirGuia != null) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
                                    .toqueApple(onClick = onAbrirGuia),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.HelpCircle,
                                    contentDescription = "Guía de registro",
                                    tint = EstiloApple.textoSecundario,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (puedeGuardar && !estaGuardando) EstiloApple.acento
                                    else EstiloApple.acento.copy(alpha = 0.45f)
                                )
                                .toqueApple(enabled = puedeGuardar && !estaGuardando, onClick = onGuardar)
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (estaGuardando) {
                                CargaApple(size = 14.dp, strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Text(
                                    text = "Guardar",
                                    color = Color.White,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = EstiloApple.bordeTarjeta
                )
            }
        }

        // Contenido centrado proporcionado para tablet horizontal (sin sentirse estrecho ni recargado)
        val scrollState = rememberScrollState()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Selector segmentado táctil: Producto | Medicamento
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(EstiloApple.fondoCampo)
                        .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SegmentoTipoProducto(
                        etiqueta = "Producto",
                        icono = FeatherIcons.Package,
                        activo = !esMedicamento,
                        habilitado = !bloquearCambioTipo,
                        modifier = Modifier.weight(1f),
                        onClick = { onCambiarTipo(false) }
                    )
                    SegmentoTipoProducto(
                        etiqueta = "Medicamento",
                        icono = FeatherIcons.Shield,
                        activo = esMedicamento,
                        habilitado = !bloquearCambioTipo,
                        modifier = Modifier.weight(1f),
                        onClick = { onCambiarTipo(true) }
                    )
                }

                // Tarjeta 1: Identidad (Nombre, Categoría y Código de barras)
                TarjetaSeccionProductoApple(
                    titulo = "Identidad",
                    subtitulo = "Nombre comercial, categoría y código de barras",
                    icono = FeatherIcons.Tag,
                    colorIcono = EstiloApple.acento
                ) {
                    CampoTextoAppleLimpio(
                        etiqueta = "Nombre",
                        valor = nombre,
                        onValorChange = onNombreChange,
                        placeholder = if (esMedicamento) "Ej. Amoxicilina 500 mg" else "Ej. Alcohol en gel 500 ml",
                        error = errorNombre,
                        capitalizacion = KeyboardCapitalization.Sentences,
                        onCampoTocado = { onCampoTocado(CampoActivoCrearProducto.NOMBRE) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        SelectorDesplegableApple(
                            etiqueta = "Categoría",
                            valorActual = categoria,
                            opciones = categoriasDisponibles,
                            placeholder = "Seleccionar",
                            error = errorCategoria,
                            permitirBuscar = true,
                            permitirCrear = true,
                            placeholderBusqueda = "Buscar o crear categoría…",
                            tituloCrear = "Crear nueva categoría",
                            mensajeVacio = "Aún no hay categorías. Escribe arriba para crearla.",
                            idCampoBusqueda = "popover_busqueda_categoria",
                            abiertoExterno = onSelectorAbiertoChange?.let { selectorAbiertoId == "categoria" },
                            onAbrirChange = onSelectorAbiertoChange?.let { cambiar ->
                                { abierto -> cambiar(if (abierto) "categoria" else null) }
                            },
                            onSeleccionar = onCategoriaChange,
                            scrollState = scrollState,
                            modifier = Modifier.weight(1f)
                        )

                        CampoCodigoConAutoApple(
                            etiqueta = "Código de barras",
                            valor = codigoBarras,
                            onValorChange = onCodigoBarrasChange,
                            onAutoClick = onGenerarCodigo,
                            error = errorCodigoBarras,
                            habilitado = !bloquearIdentidadFisica,
                            onCampoTocado = { onCampoTocado(CampoActivoCrearProducto.CODIGO_BARRAS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Tarjeta 2: Datos clínicos (solo para Medicamento, superficie plana sin tarjetas anidadas)
                AnimatedVisibility(
                    visible = esMedicamento,
                    enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
                ) {
                    TarjetaSeccionProductoApple(
                        titulo = "Fórmula y uso clínico",
                        subtitulo = "Principios activos, laboratorio y control sanitario",
                        icono = FeatherIcons.Shield,
                        colorIcono = EstiloApple.indigo
                    ) {
                        var modoAgregarPrincipio by remember { mutableStateOf(false) }
                        val principiosSeleccionados = remember(principioActivo, principiosAdicionales) {
                            buildSet {
                                if (principioActivo.isNotBlank()) add(principioActivo)
                                principiosAdicionales.forEach { add(it.nombre) }
                            }
                        }

                        val puedeAgregarOtro = permitirAgregarPrincipios ?: !bloquearIdentidadFisica
                        val totalPrincipios = (if (principioActivo.isNotBlank()) 1 else 0) + principiosAdicionales.size

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                        text = "Principios activos",
                                        color = EstiloApple.textoTitulo,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (totalPrincipios > 1) {
                                        Text(
                                            text = "$totalPrincipios de 5",
                                            color = EstiloApple.textoSecundario,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                if (puedeAgregarOtro && principioActivo.isNotBlank() && (1 + principiosAdicionales.size) < 5) {
                                    Box {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(EstiloApple.acento.copy(alpha = 0.10f))
                                                .toqueApple {
                                                    modoAgregarPrincipio = true
                                                    onSelectorPrincipioAbrirChange(true)
                                                }
                                                .padding(horizontal = 11.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = FeatherIcons.Plus,
                                                contentDescription = null,
                                                tint = EstiloApple.acento,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Agregar principio",
                                                color = EstiloApple.acento,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        SelectorPrincipioActivoPopoverApple(
                                            abierto = selectorPrincipioAbierto && modoAgregarPrincipio,
                                            onCerrar = {
                                                modoAgregarPrincipio = false
                                                onSelectorPrincipioAbrirChange(false)
                                                onBusquedaPrincipioChange("")
                                            },
                                            estado = estadoPrincipiosActivos,
                                            seleccionado = "",
                                            principiosSeleccionados = principiosSeleccionados,
                                            onSeleccionar = { principio ->
                                                onAgregarPrincipioActivo(principio)
                                                modoAgregarPrincipio = false
                                                onSelectorPrincipioAbrirChange(false)
                                                onBusquedaPrincipioChange("")
                                            },
                                            onCrear = { nombreNuevo, requiereRevision ->
                                                onPrincipioActivoGlobalCrear(nombreNuevo, true, requiereRevision)
                                            },
                                            busqueda = busquedaPrincipio,
                                            onLimpiarBusqueda = { onBusquedaPrincipioChange("") },
                                            onBuscarChange = onBusquedaPrincipioChange,
                                            creando = creandoPrincipioActivo,
                                            error = errorPrincipioActivoGlobal
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                CampoSelectorCatalogoApple(
                                    etiqueta = if (principiosAdicionales.isNotEmpty()) "1 · Principio principal" else "Principio principal",
                                    valor = principioActivo,
                                    placeholder = "Elegir del catálogo",
                                    error = errorPrincipioActivo,
                                    habilitado = !bloquearIdentidadFisica,
                                    onLimpiar = if (!bloquearIdentidadFisica && principioActivo.isNotBlank() && onQuitarPrincipioPrincipal != null) {
                                        onQuitarPrincipioPrincipal
                                    } else null,
                                    onAbrirChange = { abrir ->
                                        if (!bloquearIdentidadFisica) {
                                            modoAgregarPrincipio = false
                                            onSelectorPrincipioAbrirChange(abrir)
                                        }
                                    },
                                    modifier = Modifier.weight(1.35f),
                                    popover = {
                                        SelectorPrincipioActivoPopoverApple(
                                            abierto = selectorPrincipioAbierto && !modoAgregarPrincipio,
                                            onCerrar = {
                                                onSelectorPrincipioAbrirChange(false)
                                                onBusquedaPrincipioChange("")
                                            },
                                            estado = estadoPrincipiosActivos,
                                            seleccionado = principioActivo,
                                            principiosSeleccionados = principiosSeleccionados,
                                            onSeleccionar = { principio ->
                                                onPrincipioActivoGlobalSelected(principio)
                                                onSelectorPrincipioAbrirChange(false)
                                                onBusquedaPrincipioChange("")
                                            },
                                            onCrear = { nombreNuevo, requiereRevision ->
                                                onPrincipioActivoGlobalCrear(nombreNuevo, false, requiereRevision)
                                            },
                                            busqueda = busquedaPrincipio,
                                            onLimpiarBusqueda = { onBusquedaPrincipioChange("") },
                                            onBuscarChange = onBusquedaPrincipioChange,
                                            creando = creandoPrincipioActivo,
                                            error = errorPrincipioActivoGlobal
                                        )
                                    }
                                )

                                CampoTextoAppleLimpio(
                                    etiqueta = "Concentración (opcional)",
                                    valor = concentracionFarmaceutica,
                                    onValorChange = onConcentracionFarmaceuticaChange,
                                    placeholder = "Ej. 500 mg",
                                    error = errorConcentracion,
                                    habilitado = !bloquearIdentidadFisica,
                                    onCampoTocado = onConcentracionPrincipalTocada,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            val resolverEditarDosis = puedeEditarDosisAdicional ?: { !bloquearIdentidadFisica }
                            principiosAdicionales.forEachIndexed { index, adicional ->
                                HorizontalDivider(
                                    color = EstiloApple.bordeSubbloque,
                                    thickness = 0.5.dp
                                )
                                val puedeQuitarEste = !bloquearIdentidadFisica || index >= cantidadPrincipiosProtegidos
                                val puedeEditarDosisEste = resolverEditarDosis(index)
                                FilaPrincipioAdicionalApple(
                                    orden = index + 2,
                                    nombre = adicional.nombre,
                                    concentracion = adicional.concentracion,
                                    onConcentracionChange = { nueva -> onConcentracionAdicionalChange(index, nueva) },
                                    onCampoTocado = { onConcentracionAdicionalTocada(index) },
                                    habilitadoDosis = puedeEditarDosisEste,
                                    puedeQuitar = puedeQuitarEste,
                                    onQuitar = { onQuitarPrincipioAdicional(index) }
                                )
                            }
                        }

                        HorizontalDivider(
                            color = EstiloApple.bordeSubbloque,
                            thickness = 0.5.dp
                        )

                        SelectorDesplegableApple(
                            etiqueta = "Laboratorio (opcional)",
                            valorActual = laboratorio,
                            opciones = laboratoriosDisponibles,
                            placeholder = "Elegir",
                            error = errorLaboratorio,
                            habilitado = !bloquearIdentidadFisica,
                            permitirBuscar = true,
                            permitirCrear = true,
                            placeholderBusqueda = "Buscar o crear laboratorio…",
                            tituloCrear = "Usar laboratorio nuevo",
                            mensajeVacio = "Aún no hay laboratorios. Escribe arriba para crearlo.",
                            idCampoBusqueda = "popover_busqueda_laboratorio",
                            abiertoExterno = onSelectorAbiertoChange?.let { selectorAbiertoId == "laboratorio" },
                            onAbrirChange = onSelectorAbiertoChange?.let { cambiar ->
                                { abierto -> cambiar(if (abierto) "laboratorio" else null) }
                            },
                            onSeleccionar = onLaboratorioSelected,
                            scrollState = scrollState,
                            modifier = Modifier.fillMaxWidth()
                        )

                        FilaSwitchApple(
                            etiqueta = "Requiere receta médica",
                            checked = requiereReceta,
                            onCheckedChange = onRequiereRecetaChange
                        )

                        val tieneDetallesOpcionales = formaFarmaceutica.isNotBlank() ||
                            registroSanitario.isNotBlank() ||
                            condicionComercial.isNotBlank() ||
                            !errorFormaFarmaceutica.isNullOrBlank() ||
                            !errorRegistroSanitario.isNullOrBlank() ||
                            !errorCondicionComercial.isNullOrBlank()
                        var mostrarDetallesClinicos by remember { mutableStateOf(tieneDetallesOpcionales) }
                        if (tieneDetallesOpcionales && !mostrarDetallesClinicos) {
                            mostrarDetallesClinicos = true
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(EstiloApple.fondoPista.copy(alpha = 0.6f))
                                .toqueApple { mostrarDetallesClinicos = !mostrarDetallesClinicos }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (mostrarDetallesClinicos) {
                                    FeatherIcons.ChevronDown
                                } else {
                                    FeatherIcons.Plus
                                },
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (mostrarDetallesClinicos) {
                                    "Ocultar datos del medicamento"
                                } else {
                                    "Más datos del medicamento (opcional)"
                                },
                                color = EstiloApple.acento,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        AnimatedVisibility(
                            visible = mostrarDetallesClinicos,
                            enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                            exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    SelectorDesplegableApple(
                                        etiqueta = "Forma (opcional)",
                                        valorActual = formaFarmaceutica,
                                        opciones = formasDisponibles,
                                        placeholder = "Elegir",
                                        error = errorFormaFarmaceutica,
                                        habilitado = !bloquearIdentidadFisica,
                                        permitirBuscar = true,
                                        placeholderBusqueda = "Buscar forma farmacéutica…",
                                        idCampoBusqueda = "popover_busqueda_forma",
                                        abiertoExterno = onSelectorAbiertoChange?.let { selectorAbiertoId == "forma_farmaceutica" },
                                        onAbrirChange = onSelectorAbiertoChange?.let { cambiar ->
                                            { abierto -> cambiar(if (abierto) "forma_farmaceutica" else null) }
                                        },
                                        onSeleccionar = onFormaFarmaceuticaChange,
                                        scrollState = scrollState,
                                        modifier = Modifier.weight(1f)
                                    )

                                    CampoTextoAppleLimpio(
                                        etiqueta = "Registro sanitario (opcional)",
                                        valor = registroSanitario,
                                        onValorChange = onRegistroSanitarioChange,
                                        placeholder = "Ej. EN-04821",
                                        error = errorRegistroSanitario,
                                        habilitado = !bloquearIdentidadFisica,
                                        capitalizacion = KeyboardCapitalization.Characters,
                                        onCampoTocado = { onCampoTocado(CampoActivoCrearProducto.REGISTRO_SANITARIO) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                SelectorCondicionComercialApple(
                                    condicionComercial = condicionComercial,
                                    error = errorCondicionComercial,
                                    abiertoExterno = onSelectorAbiertoChange?.let { selectorAbiertoId == "condicion_comercial" },
                                    onAbrirChange = onSelectorAbiertoChange?.let { cambiar ->
                                        { abierto -> cambiar(if (abierto) "condicion_comercial" else null) }
                                    },
                                    onSeleccionar = onCondicionComercialChange,
                                    mostrarDescripcion = false,
                                    scrollState = scrollState
                                )
                            }
                        }
                    }
                }

                // Tarjeta 3: Presentación y venta
                TarjetaSeccionProductoApple(
                    titulo = "Presentación y venta",
                    subtitulo = "Tipo de envase, contenido neto y fraccionado",
                    icono = FeatherIcons.Layers,
                    colorIcono = EstiloApple.turquesa
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        SelectorDesplegableApple(
                            etiqueta = "Tipo de envase",
                            valorActual = empaque,
                            opciones = empaquesDisponibles,
                            placeholder = "Elegir",
                            error = errorEmpaque,
                            habilitado = !bloquearIdentidadFisica,
                            permitirBuscar = true,
                            placeholderBusqueda = "Buscar tipo de envase…",
                            idCampoBusqueda = "popover_busqueda_empaque",
                            abiertoExterno = onSelectorAbiertoChange?.let { selectorAbiertoId == "empaque" },
                            onAbrirChange = onSelectorAbiertoChange?.let { cambiar ->
                                { abierto -> cambiar(if (abierto) "empaque" else null) }
                            },
                            onSeleccionar = onEmpaqueChange,
                            scrollState = scrollState,
                            modifier = Modifier.weight(1.1f)
                        )

                        CampoTextoAppleLimpio(
                            etiqueta = "Cantidad por envase",
                            valor = cantidadContenido,
                            onValorChange = onCantidadContenidoChange,
                            placeholder = "1",
                            error = errorCantidad,
                            habilitado = !bloquearIdentidadFisica,
                            keyboardType = KeyboardType.Decimal,
                            onCampoTocado = { onCampoTocado(CampoActivoCrearProducto.PRESENTACION) },
                            modifier = Modifier.weight(1.3f)
                        )

                        SelectorDesplegableApple(
                            etiqueta = "Unidad",
                            valorActual = unidadMedida,
                            opciones = unidadesDisponibles,
                            placeholder = "Unid.",
                            error = errorUnidad,
                            habilitado = !bloquearIdentidadFisica,
                            permitirBuscar = unidadesDisponibles.size > 6,
                            placeholderBusqueda = "Buscar unidad…",
                            idCampoBusqueda = "popover_busqueda_unidad",
                            abiertoExterno = onSelectorAbiertoChange?.let { selectorAbiertoId == "unidad_medida" },
                            onAbrirChange = onSelectorAbiertoChange?.let { cambiar ->
                                { abierto -> cambiar(if (abierto) "unidad_medida" else null) }
                            },
                            onSeleccionar = onUnidadMedidaChange,
                            scrollState = scrollState,
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    HorizontalDivider(
                        color = EstiloApple.bordeSubbloque,
                        thickness = 0.5.dp
                    )

                    val admiteFraccionamiento = remember(empaque, unidadMedida, cantidadContenido) {
                        CatalogoEmpaques.permiteFraccionarPresentacion(
                            empaque = empaque,
                            unidad = unidadMedida,
                            cantidad = cantidadContenido
                        )
                    }
                    val detalleContenido = listOf(cantidadContenido, unidadMedida)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    FilaSwitchApple(
                        etiqueta = "Se puede vender por unidad",
                        checked = permiteFraccionar && admiteFraccionamiento,
                        habilitado = admiteFraccionamiento,
                        subtitulo = if (!admiteFraccionamiento && empaque.isNotBlank()) {
                            if (detalleContenido.isBlank()) {
                                "Este envase se vende completo"
                            } else {
                                "Se vende completo: $detalleContenido"
                            }
                        } else null,
                        onCheckedChange = onPermiteFraccionarChange
                    )
                }

                // Tarjeta 4: Precio al público (sin costo ni IGV)
                if (mostrarPrecio) {
                    TarjetaSeccionProductoApple(
                        titulo = "Precio al público",
                        subtitulo = "Monto visible para cobro en mostrador",
                        icono = FeatherIcons.DollarSign,
                        colorIcono = EstiloApple.verde
                    ) {
                        CampoTextoAppleLimpio(
                            etiqueta = "Precio de venta",
                            valor = precioVentaTexto,
                            onValorChange = onPrecioVentaChange,
                            placeholder = "0.00",
                            habilitado = precioEditable,
                            keyboardType = KeyboardType.Decimal,
                            textoAcento = true,
                            prefijo = moneda,
                            onCampoTocado = { onCampoTocado(CampoActivoCrearProducto.PRECIO_VENTA) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SegmentoTipoProducto(
    etiqueta: String,
    icono: ImageVector,
    activo: Boolean,
    habilitado: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val fondoPill by animateColorAsState(
        targetValue = if (activo) EstiloApple.segmentoActivo else Color.Transparent,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "fondo_segmento_tipo"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(fondoPill)
            .then(
                if (activo) Modifier.border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(10.dp))
                else Modifier
            )
            .toqueApple(enabled = habilitado && !activo, onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = if (activo) EstiloApple.textoTitulo else EstiloApple.textoMuted,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = etiqueta,
            color = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
            fontSize = 14.5.sp,
            fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun TarjetaSeccionProductoApple(
    titulo: String,
    subtitulo: String,
    icono: ImageVector,
    colorIcono: Color,
    content: @Composable () -> Unit
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    colorIcono.copy(alpha = 0.16f),
                                    colorIcono.copy(alpha = 0.08f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icono,
                        contentDescription = null,
                        tint = colorIcono,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = titulo,
                        color = EstiloApple.textoTitulo,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitulo,
                        color = EstiloApple.textoSecundario,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                color = EstiloApple.bordeSubbloque,
                thickness = 0.5.dp
            )

            content()
        }
    }
}

@Composable
private fun CampoTextoAppleLimpio(
    etiqueta: String,
    valor: String,
    onValorChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    habilitado: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalizacion: KeyboardCapitalization = KeyboardCapitalization.None,
    textoAcento: Boolean = false,
    prefijo: String? = null,
    onCampoTocado: (() -> Unit)? = null
) {
    val idCampo = "prod_form_${etiqueta.hashCode()}"
    val tfValue = rememberCampoTextoViora(idCampo, valor)
    var enfocado by remember { mutableStateOf(false) }

    val colorBorde by animateColorAsState(
        targetValue = when {
            !error.isNullOrBlank() -> EstiloApple.ambar
            enfocado -> EstiloApple.acento
            else -> EstiloApple.bordeSubbloque
        },
        animationSpec = tween(130, easing = FastOutSlowInEasing),
        label = "borde_campo_texto"
    )
    val fondoCampo by animateColorAsState(
        targetValue = if (enfocado) EstiloApple.fondoTarjeta else EstiloApple.fondoPista,
        animationSpec = tween(130, easing = FastOutSlowInEasing),
        label = "fondo_campo_texto"
    )

    Column(
        modifier = modifier.visibleSobreTeclado(74.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            color = EstiloApple.textoSecundario,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        BasicTextFieldAutoAjustable(
            value = tfValue.value,
            onValueChange = { nuevo ->
                val textoAnterior = tfValue.value.text
                tfValue.onValueChange(nuevo)
                if (nuevo.text != textoAnterior) onValorChange(nuevo.text)
            },
            enabled = habilitado,
            singleLine = true,
            textStyle = TextStyle(
                color = when {
                    !habilitado -> EstiloApple.textoMuted
                    textoAcento -> EstiloApple.acento
                    else -> EstiloApple.textoTitulo
                },
                fontSize = if (prefijo != null) 18.sp else 15.sp,
                fontWeight = when {
                    prefijo != null -> FontWeight.Bold
                    textoAcento -> FontWeight.SemiBold
                    else -> FontWeight.Normal
                },
                fontFeatureSettings = if (keyboardType == KeyboardType.Decimal) "tnum" else null
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                capitalization = capitalizacion,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next
            ),
            // Tocar el campo también fija el campo activo del teclado físico:
            // lo tecleado cae donde la persona ve el cursor (R33).
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { estado ->
                    enfocado = estado.isFocused
                    if (estado.isFocused) onCampoTocado?.invoke()
                }
                .vioraKeyboard(
                    idCampo = idCampo,
                    etiqueta = etiqueta,
                    valorActual = valor,
                    modo = keyboardType.aModoTecladoViora(),
                    habilitado = habilitado,
                    placeholder = placeholder,
                    alCambiarValor = onValorChange,
                    cursorInicial = tfValue.value.selection.start
                ),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (prefijo != null) 50.dp else 46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(fondoCampo)
                        .border(
                            width = if (enfocado || !error.isNullOrBlank()) 1.5.dp else 0.75.dp,
                            color = colorBorde,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!prefijo.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(EstiloApple.fondoPista)
                                .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(8.dp))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = prefijo,
                                color = EstiloApple.textoSecundario,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (valor.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = EstiloApple.textoMuted,
                                fontSize = if (prefijo != null) 18.sp else 15.sp,
                                fontWeight = if (prefijo != null) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            }
        )
    }
}

@Composable
private fun CampoCodigoConAutoApple(
    etiqueta: String,
    valor: String,
    onValorChange: (String) -> Unit,
    onAutoClick: () -> Unit,
    error: String? = null,
    habilitado: Boolean = true,
    modifier: Modifier = Modifier,
    onCampoTocado: (() -> Unit)? = null
) {
    val idCampo = "prod_form_codigo_${etiqueta.hashCode()}"
    val tfValue = rememberCampoTextoViora(idCampo, valor)
    var enfocado by remember { mutableStateOf(false) }

    val colorBorde by animateColorAsState(
        targetValue = when {
            !error.isNullOrBlank() -> EstiloApple.ambar
            enfocado -> EstiloApple.acento
            else -> EstiloApple.bordeSubbloque
        },
        animationSpec = tween(130, easing = FastOutSlowInEasing),
        label = "borde_codigo"
    )
    val fondoCampo by animateColorAsState(
        targetValue = if (enfocado) EstiloApple.fondoTarjeta else EstiloApple.fondoPista,
        animationSpec = tween(130, easing = FastOutSlowInEasing),
        label = "fondo_codigo"
    )

    Column(
        modifier = modifier.visibleSobreTeclado(74.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            color = EstiloApple.textoSecundario,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(fondoCampo)
                .border(
                    width = if (enfocado || !error.isNullOrBlank()) 1.5.dp else 0.75.dp,
                    color = colorBorde,
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(start = 13.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BasicTextFieldAutoAjustable(
                value = tfValue.value,
                onValueChange = { nuevo ->
                    val textoAnterior = tfValue.value.text
                    tfValue.onValueChange(nuevo)
                    if (nuevo.text != textoAnterior) onValorChange(nuevo.text)
                },
                enabled = habilitado,
                singleLine = true,
                textStyle = TextStyle(
                    color = if (habilitado) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                    fontSize = 14.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                cursorBrush = SolidColor(EstiloApple.acento),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next
                ),
                // Tocar el campo también fija el campo activo del teclado físico:
                // lo tecleado cae donde la persona ve el cursor (R33).
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { estado ->
                        enfocado = estado.isFocused
                        if (estado.isFocused) onCampoTocado?.invoke()
                    }
                    .vioraKeyboard(
                        idCampo = idCampo,
                        etiqueta = etiqueta,
                        valorActual = valor,
                        modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                        habilitado = habilitado,
                        placeholder = "Opcional",
                        alCambiarValor = onValorChange,
                        cursorInicial = tfValue.value.selection.start
                    ),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (valor.isEmpty()) {
                            Text(
                                text = "Opcional",
                                color = EstiloApple.textoMuted,
                                fontSize = 14.5.sp,
                                maxLines = 1
                            )
                        }
                        innerTextField()
                    }
                }
            )

            if (habilitado) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(EstiloApple.acento.copy(alpha = 0.10f))
                        .clickable { onAutoClick() }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.Zap,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Generar",
                        color = EstiloApple.acento,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Pista que abre el catálogo de principios activos y lo dibuja como popover.
 *
 * No es un campo de texto: el valor sale del catálogo global y la persona lo
 * elige de la lista canónica (o lo crea desde el mismo popover), evitando
 * variantes de escritura que nadie puede buscar después (R25). La apertura la
 * gobierna la pantalla padre —dueña del teclado físico— para que lo tecleado
 * escriba en la búsqueda del popover y no en el campo activo del formulario.
 *
 * @param etiqueta Rótulo del campo.
 * @param valor Nombre canónico elegido (vacío al iniciar).
 * @param placeholder Guía mientras no se elige nada.
 * @param error Mensaje de error del campo, si aplica.
 * @param habilitado false cuando la identidad física está bloqueada.
 * @param onAbrirChange Aviso al pedir abrir o cerrar el catálogo.
 * @param popover Catálogo flotante anclado a esta pista.
 */
@Composable
private fun CampoSelectorCatalogoApple(
    etiqueta: String,
    valor: String,
    placeholder: String,
    error: String?,
    habilitado: Boolean,
    onLimpiar: (() -> Unit)? = null,
    onAbrirChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    popover: @Composable () -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            color = EstiloApple.textoSecundario,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.fondoPista)
                    .border(
                        width = if (error.isNullOrBlank()) 0.75.dp else 1.5.dp,
                        color = if (error.isNullOrBlank()) EstiloApple.bordeSubbloque else EstiloApple.ambar,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .toqueApple(enabled = habilitado) { onAbrirChange(true) }
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = valor.ifBlank { placeholder },
                    color = if (valor.isBlank()) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onLimpiar != null && valor.isNotBlank()) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Quitar principio activo",
                        tint = EstiloApple.textoSecundario,
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onLimpiar)
                    )
                }
                Icon(
                    imageVector = FeatherIcons.ChevronDown,
                    contentDescription = null,
                    tint = EstiloApple.textoSecundario,
                    modifier = Modifier.size(16.dp)
                )
            }
            popover()
        }
    }
}

/**
 * Fila compacta para un principio activo adicional con su concentración propia.
 */
@Composable
private fun FilaPrincipioAdicionalApple(
    orden: Int,
    nombre: String,
    concentracion: String,
    onConcentracionChange: (String) -> Unit,
    habilitadoDosis: Boolean,
    puedeQuitar: Boolean,
    onCampoTocado: (() -> Unit)? = null,
    onQuitar: () -> Unit
) {
    val idCampo = "prod_form_conc_extra_${nombre.hashCode()}"
    val tfValue = rememberCampoTextoViora(idCampo, concentracion)
    var enfocado by remember { mutableStateOf(false) }

    val colorBorde by animateColorAsState(
        targetValue = if (enfocado) EstiloApple.acento else EstiloApple.bordeSubbloque,
        animationSpec = tween(130, easing = FastOutSlowInEasing),
        label = "borde_dosis_adicional"
    )
    val fondoCampo by animateColorAsState(
        targetValue = if (enfocado) EstiloApple.fondoTarjeta else EstiloApple.fondoPista,
        animationSpec = tween(130, easing = FastOutSlowInEasing),
        label = "fondo_dosis_adicional"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .visibleSobreTeclado(48.dp)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1.35f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista)
                    .border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$orden",
                    color = EstiloApple.textoSecundario,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = nombre,
                color = EstiloApple.textoTitulo,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        BasicTextFieldAutoAjustable(
            value = tfValue.value,
            onValueChange = { nuevo ->
                val textoAnterior = tfValue.value.text
                tfValue.onValueChange(nuevo)
                if (nuevo.text != textoAnterior) onConcentracionChange(nuevo.text)
            },
            enabled = habilitadoDosis,
            singleLine = true,
            textStyle = TextStyle(
                color = if (habilitadoDosis) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                imeAction = ImeAction.Next
            ),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(fondoCampo)
                        .border(
                            width = if (enfocado) 1.5.dp else 0.75.dp,
                            color = colorBorde,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (concentracion.isEmpty()) {
                        Text(
                            text = "Ej. 125 mg",
                            color = EstiloApple.textoMuted,
                            fontSize = 13.5.sp
                        )
                    }
                    innerTextField()
                }
            },
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { estado ->
                    enfocado = estado.isFocused
                    if (estado.isFocused) onCampoTocado?.invoke()
                }
                .vioraKeyboard(
                    idCampo = idCampo,
                    etiqueta = "Concentración ($nombre)",
                    valorActual = concentracion,
                    modo = ModoTecladoViora.ALFANUMERICO,
                    habilitado = habilitadoDosis,
                    placeholder = "Ej. 125 mg",
                    alCambiarValor = onConcentracionChange,
                    cursorInicial = tfValue.value.selection.start
                )
        )

        if (puedeQuitar) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.fondoPista)
                    .clickable(onClick = onQuitar),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.X,
                    contentDescription = "Quitar $nombre",
                    tint = EstiloApple.textoSecundario,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Selector visual de una lista de opciones.
 *
 * La apertura la gobierna la pantalla cuando recibe [abiertoExterno], de modo que
 * pueda cerrar el teclado antes de mostrar el panel. Las opciones crecen justo
 * debajo del campo y la ficha se desplaza suavemente para dejarles espacio; nunca
 * se superponen al selector que las abrió.
 */
@Composable
private fun SelectorDesplegableApple(
    etiqueta: String,
    valorActual: String,
    opciones: List<String>,
    placeholder: String,
    error: String? = null,
    habilitado: Boolean = true,
    permitirBuscar: Boolean = false,
    permitirCrear: Boolean = false,
    placeholderBusqueda: String = "Buscar…",
    tituloCrear: String = "Crear nuevo",
    mensajeVacio: String = "No hay opciones disponibles",
    idCampoBusqueda: String = "popover_busqueda_selector",
    abiertoExterno: Boolean? = null,
    onAbrirChange: ((Boolean) -> Unit)? = null,
    onSeleccionar: (String) -> Unit,
    scrollState: ScrollState,
    modifier: Modifier = Modifier
) {
    var abiertoLocal by remember { mutableStateOf(false) }
    val abierto = abiertoExterno ?: abiertoLocal
    val rotacion by animateFloatAsState(
        targetValue = if (abierto) 180f else 0f,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "flecha_selector"
    )
    val densidad = LocalDensity.current
    var posicionYVentana by remember { mutableFloatStateOf(0f) }

    fun cambiarAbierto(nuevo: Boolean) {
        if (onAbrirChange != null) onAbrirChange(nuevo) else abiertoLocal = nuevo
    }

    LaunchedEffect(abierto) {
        if (!abierto) return@LaunchedEffect
        delay(32)
        val destino = with(densidad) { POSICION_VERTICAL_SELECTOR.toPx() }
        val desplazamiento = (posicionYVentana - destino).coerceAtLeast(0f)
        if (desplazamiento > 1f) scrollState.animateScrollBy(desplazamiento)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            color = EstiloApple.textoSecundario,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val anchoMenu = maxWidth.coerceAtLeast(340.dp)
            val desplazamientoYPx = with(densidad) { 6.dp.roundToPx() }
            val margenPx = with(densidad) { 8.dp.roundToPx() }
            val posicionPopup = remember(desplazamientoYPx, margenPx) {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: IntRect,
                        windowSize: IntSize,
                        layoutDirection: LayoutDirection,
                        popupContentSize: IntSize
                    ): IntOffset {
                        val maxX = (windowSize.width - popupContentSize.width - margenPx)
                            .coerceAtLeast(margenPx)
                        return IntOffset(
                            x = anchorBounds.left.coerceIn(margenPx, maxX),
                            y = anchorBounds.bottom + desplazamientoYPx
                        )
                    }
                }
            }

            val bordeSelector by animateColorAsState(
                targetValue = when {
                    !error.isNullOrBlank() -> EstiloApple.ambar
                    abierto -> EstiloApple.acento
                    else -> EstiloApple.bordeSubbloque
                },
                animationSpec = tween(130, easing = FastOutSlowInEasing),
                label = "borde_selector"
            )
            val fondoSelector by animateColorAsState(
                targetValue = if (abierto) EstiloApple.fondoTarjeta else EstiloApple.fondoPista,
                animationSpec = tween(130, easing = FastOutSlowInEasing),
                label = "fondo_selector"
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(fondoSelector)
                    .border(
                        width = if (abierto || !error.isNullOrBlank()) 1.5.dp else 0.75.dp,
                        color = bordeSelector,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable(enabled = habilitado) { cambiarAbierto(!abierto) }
                    .onGloballyPositioned { posicionYVentana = it.positionInWindow().y }
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = valorActual.ifBlank { placeholder },
                    color = when {
                        !habilitado -> EstiloApple.textoMuted
                        valorActual.isBlank() -> EstiloApple.textoMuted
                        else -> EstiloApple.textoTitulo
                    },
                    fontSize = 15.sp,
                    fontWeight = if (valorActual.isBlank()) FontWeight.Normal else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = FeatherIcons.ChevronDown,
                    contentDescription = null,
                    tint = if (abierto) EstiloApple.acento else EstiloApple.textoSecundario,
                    modifier = Modifier
                        .size(17.dp)
                        .rotate(rotacion)
                )
            }

            if (abierto) {
                val usarTecladoViora by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
                val tecladoVioraAbierto = LocalVioraKeyboardController.current?.visible == true
                Popup(
                    popupPositionProvider = posicionPopup,
                    onDismissRequest = { cambiarAbierto(false) },
                    properties = PopupProperties(
                        focusable = permitirBuscar && !usarTecladoViora,
                        dismissOnBackPress = true,
                        dismissOnClickOutside = !permitirBuscar || !tecladoVioraAbierto
                    )
                ) {
                    PanelOpcionesSelectorApple(
                        opciones = opciones,
                        seleccionada = valorActual,
                        permitirBuscar = permitirBuscar,
                        permitirCrear = permitirCrear,
                        placeholderBusqueda = placeholderBusqueda,
                        tituloCrear = tituloCrear,
                        mensajeVacio = mensajeVacio,
                        idCampoBusqueda = idCampoBusqueda,
                        onCerrar = { cambiarAbierto(false) },
                        onSeleccionar = { opcion ->
                            cambiarAbierto(false)
                            onSeleccionar(opcion)
                        },
                        modifier = Modifier.width(anchoMenu)
                    )
                }
            }
        }
    }
}

@Composable
private fun FilaSwitchApple(
    etiqueta: String,
    checked: Boolean,
    habilitado: Boolean = true,
    subtitulo: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    var mostrarAvisoBloqueo by remember(habilitado) { mutableStateOf(false) }
    LaunchedEffect(mostrarAvisoBloqueo) {
        if (mostrarAvisoBloqueo) {
            kotlinx.coroutines.delay(4000)
            mostrarAvisoBloqueo = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    if (habilitado) {
                        onCheckedChange(!checked)
                    } else {
                        mostrarAvisoBloqueo = true
                    }
                }
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = etiqueta,
                    color = if (habilitado) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!subtitulo.isNullOrBlank()) {
                    Text(
                        text = subtitulo,
                        color = EstiloApple.textoSecundario,
                        fontSize = 12.5.sp
                    )
                }
            }
            if (habilitado) {
                Switch(
                    checked = checked,
                    enabled = true,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = EstiloApple.verde,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = EstiloApple.fondoCampo,
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            } else {
                Surface(
                    color = EstiloApple.fondoCampo.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Lock,
                            contentDescription = null,
                            tint = EstiloApple.textoMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "No aplica",
                            color = EstiloApple.textoMuted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !habilitado && mostrarAvisoBloqueo,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                color = EstiloApple.ambar.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.AlertCircle,
                        contentDescription = null,
                        tint = EstiloApple.ambar,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "No admite fraccionamiento: solo se fraccionan envases con unidades contables (tabletas, cápsulas, sobres o unidades).",
                        color = EstiloApple.textoTitulo,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
