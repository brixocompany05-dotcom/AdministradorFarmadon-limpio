package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrecioCompartido
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaVidrioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupoTarjeta
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.OpcionesPresentacionPrecios
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel derecho: editor de la presentación activa y política de precios.
 *
 * Estructura de iOS:
 * 1. Encabezado fijo con el formato abierto (envase maestro o fracción).
 * 2. Formulario que se desliza: datos del formato y precio de venta.
 * 3. Barra de acciones **fija al pie**: descartar y guardar siempre a la
 *    vista, sin tener que bajar hasta el final de la lista.
 *
 * @param selectedPres Presentación actualmente seleccionada para edición.
 * @param selectedIndex Índice en la lista de presentaciones.
 * @param product Ficha del producto en inventario.
 * @param isPrivileged Indica si el usuario tiene permisos de edición.
 * @param precioCompartido Rastro de la cédula maestra: sedes y último cambio.
 * @param precioCompartidoError Causa real si el rastro compartido no se pudo leer.
 * @param empaqueBase Nombre del envase base maestro.
 * @param unitMaster Unidad física maestra.
 * @param cantMaster Contenido numérico del envase maestro.
 * @param contenidoMaestroTexto Contenido del envase tal como lo declara la ficha ("1.5 L").
 * @param limiteContenido Cantidad máxima permitida por envase maestro.
 * @param costoUnitarioBase Costo real de compra de la unidad base.
 * @param revisionFormulario Clave de invalidación de estado para recomposición forzada.
 * @param empaquesDisponibles Lista de envases compatibles disponibles.
 * @param unidadesDisponibles Lista de unidades compatibles disponibles.
 * @param selectorAbierto Selector que está abierto ("empaque", "unidad" o null).
 * @param onSelectorAbiertoChange Aviso al abrir o cerrar un selector.
 * @param validacion Resultado consolidado del validador de precios.
 * @param hayCambios Indica si existen modificaciones locales no guardadas.
 * @param presentacionesGuardadasVacias Indica si el producto aún no tiene presentaciones en la base de datos.
 * @param estadoGuardado Estado actual del proceso de guardado.
 * @param onUpdatePresentacion Callback cuando se modifica algún campo de la presentación.
 * @param onDescartar Callback para revertir los cambios locales.
 * @param onGuardarClick Callback para iniciar el guardado en Firebase.
 * @param modifier Modificador de Compose para el contenedor.
 */
@Composable
internal fun PanelDetallePresentacion(
    selectedPres: PresentacionProducto?,
    selectedIndex: Int,
    product: MoldeProductos,
    isPrivileged: Boolean,
    precioCompartido: PrecioCompartido = PrecioCompartido(),
    precioCompartidoError: String? = null,
    mostrarAlcanceMultisede: Boolean = false,
    empaqueBase: String,
    unitMaster: String,
    @Suppress("UNUSED_PARAMETER") cantMaster: Double,
    contenidoMaestroTexto: String = "",
    limiteContenido: Double,
    costoUnitarioBase: Double,
    revisionFormulario: Int,
    empaquesDisponibles: List<String>,
    unidadesDisponibles: List<String>,
    selectorAbierto: String? = null,
    onSelectorAbiertoChange: (String?) -> Unit = {},
    validacion: PreciosYFraccionamientoValidator.ResultadoValidacion,
    hayCambios: Boolean,
    presentacionesGuardadasVacias: Boolean,
    estadoGuardado: EstadoGuardadoPrecios,
    onQuitarPresentacion: (() -> Unit)? = null,
    onUpdatePresentacion: (
        nombre: String,
        empaque: String,
        cantidad: Double,
        unidadMedida: String,
        precio: Double,
        padreId: String,
        esSoloConteo: Boolean
    ) -> Unit,
    onDescartar: () -> Unit,
    onGuardarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedPres == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Elige un formato de venta para editarlo.",
                style = EstiloApple.cuerpoPequeno,
                color = FDColors.TextSecondary
            )
        }
        return
    }

    val isBase = if (product.presentacionPrincipalId.isNotBlank()) {
        selectedPres.presentacionId == product.presentacionPrincipalId
    } else {
        selectedIndex == 0
    }
    val esNuevaSinDatos = selectedPres.nombre.isBlank() &&
        selectedPres.empaque.isBlank() &&
        selectedPres.cantidad <= 0.0 &&
        selectedPres.unidadMedida.isBlank() &&
        selectedPres.precioventa <= 0.0

    var mensajeFlotante by remember(selectedPres.presentacionId) { mutableStateOf<String?>(null) }
    LaunchedEffect(mensajeFlotante) {
        if (mensajeFlotante != null) {
            delay(5200)
            mensajeFlotante = null
        }
    }
    val primerErrorBloqueante = validacion.erroresPorId[selectedPres.presentacionId]
        .orEmpty()
        .firstOrNull { it.esBloqueante }
        ?.mensaje
        ?: validacion.erroresPorId.values
            .flatten()
            .firstOrNull { it.esBloqueante }
            ?.mensaje
    val motivoPendiente = when {
        !isPrivileged -> "No tienes permiso para cambiar los precios."
        estadoGuardado == EstadoGuardadoPrecios.GUARDANDO -> "Espera a que termine el guardado."
        esNuevaSinDatos -> "Completa el envase, el contenido, la unidad y el precio para guardar."
        primerErrorBloqueante != null -> primerErrorBloqueante
        else -> "Completa los datos de la presentación para poder guardar."
    }

    val tecladoVioraVisible = LocalVioraKeyboardController.current?.visible == true

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 2.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth().wrapContentHeight()) {
            Column(modifier = Modifier.fillMaxWidth().wrapContentHeight()) {

                // ── 1. ENCABEZADO ESTILO INSPECTOR APPLE ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when {
                            isBase -> "Precio principal"
                            esNuevaSinDatos -> "Nueva presentación"
                            else -> selectedPres.nombre.ifBlank { "Presentación ${selectedIndex + 1}" }
                        },
                        style = EstiloApple.tituloSeccion.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isBase) {
                        Text(
                            text = "Principal",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = EstiloApple.textoSecundario
                        )
                    } else if (esNuevaSinDatos) {
                        Text(
                            text = "Sin completar",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = EstiloApple.textoMuted
                        )
                    }
                    if (!isBase && isPrivileged && onQuitarPresentacion != null) {
                        var confirmarQuitar by remember(selectedPres.presentacionId) { mutableStateOf(false) }
                        Text(
                            text = "Quitar",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = EstiloApple.rojo,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { confirmarQuitar = true }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        if (confirmarQuitar) {
                            DialogoAppleConfirmacion(
                                titulo = "¿Quitar \"${selectedPres.nombre.ifBlank { "esta presentación" }}\"?",
                                mensaje = "Dejará de mostrarse en caja y mostrador cuando guardes los cambios.",
                                textoConfirmar = "Quitar",
                                textoCancelar = "Cancelar",
                                esDestructivo = true,
                                icono = Icons.Outlined.WarningAmber,
                                onConfirmar = {
                                    confirmarQuitar = false
                                    onQuitarPresentacion()
                                },
                                onCancelar = { confirmarQuitar = false }
                            )
                        }
                    }
                }

                LineaFina()

                // ── 2. FILAS ESTILO iOS AJUSTES (ADAPTABLES AL CONTENIDO) ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    if (mostrarAlcanceMultisede && !precioCompartidoError.isNullOrBlank()) {
                        PrecioCompartidoBanner(
                            precioCompartido = precioCompartido,
                            error = precioCompartidoError,
                            isPrivileged = isPrivileged
                        )
                    }

                    key(selectedPres.presentacionId, revisionFormulario) {
                        val contextoForma = if (
                            OpcionesPresentacionPrecios.esMedicamento(
                                product.tipoProducto,
                                product.principioActivo
                            )
                        ) {
                            product.formaFarmaceutica
                        } else {
                            ""
                        }
                        TarjetaEditorFormulario(
                            pres = selectedPres,
                            isBase = isBase,
                            empaqueBase = empaqueBase,
                            unitMaster = unitMaster,
                            contenidoMaestroTexto = contenidoMaestroTexto,
                            editable = isPrivileged,
                            empaquesDisponibles = empaquesDisponibles,
                            unidadesDisponibles = unidadesDisponibles,
                            contextoForma = contextoForma,
                            selectorAbierto = selectorAbierto,
                            onSelectorAbiertoChange = onSelectorAbiertoChange,
                            onUpdate = onUpdatePresentacion
                        )
                    }

                    val rentabilidad = PreciosYFraccionamientoValidator.calcularRentabilidad(
                        costoBaseUnitario = costoUnitarioBase,
                        limiteContenidoMaestro = limiteContenido,
                        cantidad = selectedPres.cantidad,
                        precioVenta = selectedPres.precioventa,
                        unidadCantidad = selectedPres.unidadMedida,
                        unidadMaestra = unitMaster
                    )
                    val contenidoUnidadTexto = buildString {
                        val emp = selectedPres.empaque.ifBlank { if (isBase) empaqueBase else "" }
                        val cant = if (selectedPres.cantidad > 0.0) formatearCantidadPresentacion(selectedPres.cantidad) else ""
                        val uni = selectedPres.unidadMedida.ifBlank { if (isBase) unitMaster else "" }
                        if (emp.isNotBlank()) append(emp)
                        if (cant.isNotBlank() && uni.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append("$cant $uni")
                        }
                    }.ifBlank { "Sin definir" }
                    val fechaCambioTexto = remember(precioCompartido.actualizadoEnMs) {
                        if (precioCompartido.tieneCambioRegistrado) {
                            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                                .format(Date(precioCompartido.actualizadoEnMs))
                        } else ""
                    }

                    ResumenDetallesPresentacion(
                        isBase = isBase,
                        formatoTexto = contenidoUnidadTexto,
                        esSoloConteo = selectedPres.esSoloConteo,
                        precioVenta = selectedPres.precioventa,
                        costoProporcional = rentabilidad.costoProporcional,
                        ganancia = rentabilidad.ganancia,
                        margen = rentabilidad.margenPorcentual,
                        cantidad = selectedPres.cantidad,
                        mostrarAlcanceMultisede = mostrarAlcanceMultisede,
                        sedesCount = precioCompartido.sedes.coerceAtLeast(1),
                        ultimaEdicionTexto = if (mostrarAlcanceMultisede && isBase && precioCompartido.tieneCambioRegistrado) {
                            "${precioCompartido.responsableVisible} · ${precioCompartido.sedeVisible} · $fechaCambioTexto"
                        } else null
                    )

                    if (tecladoVioraVisible && (hayCambios || estadoGuardado == EstadoGuardadoPrecios.GUARDANDO)) {
                        LineaFina(modifier = Modifier.padding(top = 8.dp))
                        BarraAccionesPrecios(
                            hayCambios = hayCambios,
                            presentacionesGuardadasVacias = presentacionesGuardadasVacias,
                            estadoGuardado = estadoGuardado,
                            botonHabilitado = isPrivileged &&
                                estadoGuardado == EstadoGuardadoPrecios.INACTIVO &&
                                validacion.esValidoParaGuardar,
                            onDescartar = onDescartar,
                            onGuardar = onGuardarClick,
                            onAvisoPendiente = { mensajeFlotante = motivoPendiente }
                        )
                    }
                }

                // ── 3. BARRA DE ACCIONES SOLO CUANDO HAY CAMBIOS ──
                if (!tecladoVioraVisible && (hayCambios || estadoGuardado == EstadoGuardadoPrecios.GUARDANDO)) {
                    LineaFina()
                    BarraAccionesPrecios(
                        hayCambios = hayCambios,
                        presentacionesGuardadasVacias = presentacionesGuardadasVacias,
                        estadoGuardado = estadoGuardado,
                        botonHabilitado = isPrivileged &&
                            estadoGuardado == EstadoGuardadoPrecios.INACTIVO &&
                            validacion.esValidoParaGuardar,
                        onDescartar = onDescartar,
                        onGuardar = onGuardarClick,
                        onAvisoPendiente = { mensajeFlotante = motivoPendiente }
                    )
                }
            }

        AnimatedVisibility(
            visible = mensajeFlotante != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut()
        ) {
            mensajeFlotante?.let { mensaje ->
                BannerFlotanteError(mensaje)
            }
        }
        }
    }
}

/**
 * Aviso flotante que explica por qué no se puede guardar sin obligar a bajar.
 *
 * @param mensaje Causa concreta del bloqueo.
 */
@Composable
private fun BannerFlotanteError(mensaje: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color.White,
        border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.28f)),
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = EstiloApple.rojo,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = mensaje,
                style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = FDColors.TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Barra de acción al pie del editor: descartar y guardar, siempre visibles.
 *
 * @param hayCambios true si hay cambios locales sin guardar.
 * @param presentacionesGuardadasVacias true si el producto aún no tiene precios.
 * @param estadoGuardado Estado actual del guardado.
 * @param botonHabilitado true si se puede guardar ahora mismo.
 * @param onDescartar Callback para descartar los cambios.
 * @param onGuardar Callback para guardar.
 * @param onAvisoPendiente Aviso cuando se toca Guardar con datos incompletos.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun BarraAccionesPrecios(
    hayCambios: Boolean,
    presentacionesGuardadasVacias: Boolean,
    estadoGuardado: EstadoGuardadoPrecios,
    botonHabilitado: Boolean,
    onDescartar: () -> Unit,
    onGuardar: () -> Unit,
    onAvisoPendiente: () -> Unit,
    modifier: Modifier = Modifier
) {
    val guardando = estadoGuardado == EstadoGuardadoPrecios.GUARDANDO

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (hayCambios || guardando) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!presentacionesGuardadasVacias) {
                    BotonPiePrecios(
                        texto = "Descartar",
                        onClick = onDescartar,
                        habilitado = estadoGuardado == EstadoGuardadoPrecios.INACTIVO
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    BotonPiePrecios(
                        texto = when {
                            guardando -> "Guardando…"
                            presentacionesGuardadasVacias -> "Guardar política de precios"
                            else -> "Guardar cambios"
                        },
                        onClick = onGuardar,
                        principal = true,
                        habilitado = botonHabilitado,
                        cargando = guardando,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!botonHabilitado && !guardando) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable { onAvisoPendiente() }
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (!presentacionesGuardadasVacias) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (!presentacionesGuardadasVacias) {
                        "Política de precios al día · sin cambios pendientes"
                    } else {
                        "Ingresa el precio de venta para activar la política comercial"
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun BotonPiePrecios(
    texto: String,
    onClick: () -> Unit,
    principal: Boolean = false,
    habilitado: Boolean = true,
    cargando: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fondo = when {
        cargando -> if (principal) EstiloApple.acento.copy(alpha = 0.72f) else EstiloApple.fondoPista
        !habilitado -> EstiloApple.fondoPista
        principal -> EstiloApple.acento
        else -> EstiloApple.fondoPista
    }
    val colorTexto = when {
        !habilitado && !cargando -> FDColors.TextTertiary
        principal -> Color.White
        else -> EstiloApple.textoTitulo
    }

    Surface(
        color = fondo,
        shape = CircleShape,
        modifier = modifier
            .clip(CircleShape)
            .clickable(enabled = habilitado && !cargando, onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = texto,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorTexto,
                maxLines = 1
            )
        }
    }
}

/**
 * Sección limpia de detalles ordenados de la presentación activa (estilo iOS Ajustes:
 * etiqueta a la izquierda, valor a la derecha, sin subtarjetas ni barras).
 */
@Composable
private fun ResumenDetallesPresentacion(
    isBase: Boolean,
    formatoTexto: String,
    esSoloConteo: Boolean,
    precioVenta: Double,
    costoProporcional: Double,
    ganancia: Double,
    margen: Double,
    cantidad: Double,
    mostrarAlcanceMultisede: Boolean,
    sedesCount: Int,
    ultimaEdicionTexto: String?,
    modifier: Modifier = Modifier
) {
    val tieneContenido = cantidad > 0.0001
    val tienePrecio = precioVenta > 0.0001
    val tieneCosto = tieneContenido && costoProporcional > 0.0001
    val enPerdida = tienePrecio && tieneCosto && ganancia < 0
    val sinGanancia = tienePrecio && tieneCosto && !enPerdida && ganancia <= 0.001

    if (!isBase && (esSoloConteo || !tieneCosto)) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!esSoloConteo) {
            val prefijoGanancia = if (ganancia > 0.001) "+" else ""
            val colorGanancia = when {
                enPerdida -> EstiloApple.rojo
                sinGanancia -> EstiloApple.textoSecundario
                else -> EstiloApple.verde
            }
            val margenTexto = if (tienePrecio && tieneCosto) {
                "${String.format(Locale.US, "%.0f", margen)}%"
            } else if (tienePrecio && !tieneCosto) {
                "100%"
            } else {
                "—"
            }
            val gananciaTexto = if (tienePrecio) {
                val montoG = "$prefijoGanancia${MonedaHelper.formatearSimple(if (tieneCosto) ganancia else precioVenta)}"
                if (margenTexto != "—") "$montoG · $margenTexto" else montoG
            } else "—"

            Column(modifier = Modifier.fillMaxWidth()) {
                LineaFina()
                FilaDetallePresentacion(
                    etiqueta = "Te cuesta",
                    valor = if (tieneCosto) MonedaHelper.formatearSimple(costoProporcional) else MonedaHelper.formatear(0.0)
                )
                LineaFina()
                FilaDetallePresentacion(
                    etiqueta = "Ganas por venta",
                    valor = gananciaTexto,
                    colorValor = if (tienePrecio) colorGanancia else EstiloApple.textoSecundario
                )
                if (isBase) {
                    LineaFina()
                    FilaDetallePresentacion(
                        etiqueta = "Se vende por",
                        valor = formatoTexto
                    )
                }
                if (mostrarAlcanceMultisede && isBase) {
                    LineaFina()
                    FilaDetallePresentacion(
                        etiqueta = "Alcance",
                        valor = if (sedesCount > 1) "$sedesCount sedes sincronizadas" else "Solo esta sede"
                    )
                    if (!ultimaEdicionTexto.isNullOrBlank()) {
                        LineaFina()
                        FilaDetallePresentacion(
                            etiqueta = "Último cambio",
                            valor = ultimaEdicionTexto
                        )
                    }
                }
            }
        } else if (isBase) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LineaFina()
                FilaDetallePresentacion(
                    etiqueta = "Se vende por",
                    valor = formatoTexto
                )
                if (mostrarAlcanceMultisede) {
                    LineaFina()
                    FilaDetallePresentacion(
                        etiqueta = "Alcance",
                        valor = if (sedesCount > 1) "$sedesCount sedes sincronizadas" else "Solo esta sede"
                    )
                    if (!ultimaEdicionTexto.isNullOrBlank()) {
                        LineaFina()
                        FilaDetallePresentacion(
                            etiqueta = "Último cambio",
                            valor = ultimaEdicionTexto
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaDetallePresentacion(
    etiqueta: String,
    valor: String,
    colorValor: Color = EstiloApple.textoTitulo
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Normal),
            color = EstiloApple.textoSecundario,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = colorValor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Aviso compacto del precio compartido de la cédula maestra.
 *
 * No es un párrafo: muestra el impacto en una línea, la cantidad de sedes y,
 * si existe, el último cambio con su responsable y su sede. Si la persona no
 * puede operar dinero, lo dice antes de que intente editar.
 *
 * @param precioCompartido Rastro real leído de la cédula.
 * @param error Causa real si el rastro no se pudo leer.
 * @param isPrivileged Verdadero si el rol puede cambiar el precio compartido.
 */
@Composable
private fun PrecioCompartidoBanner(
    precioCompartido: PrecioCompartido,
    error: String?,
    isPrivileged: Boolean
) {
    if (precioCompartido.sedes <= 0 && error == null) return
    val sedes = precioCompartido.sedes.coerceAtLeast(1)
    val sedesTexto = if (sedes == 1) "esta sede" else "$sedes sedes"
    val titulo = if (sedes > 1) {
        "Precio compartido en $sedesTexto"
    } else {
        "Precio de la cédula maestra"
    }
    val detalle = if (precioCompartido.tieneCambioRegistrado) {
        val antes = MonedaHelper.formatearSimple(precioCompartido.precioAnterior)
        val ahora = MonedaHelper.formatearSimple(precioCompartido.precioActual)
        val fecha = remember(precioCompartido.actualizadoEnMs) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                .format(Date(precioCompartido.actualizadoEnMs))
        }
        "Último cambio: $antes → $ahora · ${precioCompartido.responsableVisible} · ${precioCompartido.sedeVisible} · $fecha"
    } else if (sedes > 1) {
        "Un cambio aquí se aplica a las $sedesTexto que tienen este producto."
    } else {
        "Un cambio aquí se aplica a esta sede y a las próximas que tengan el producto."
    }
    val colorAcento = if (isPrivileged) EstiloApple.acento else FDColors.TextSecondary

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colorAcento.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPrivileged) Icons.Outlined.Info else Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = colorAcento,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detalle,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isPrivileged) {
                    Text(
                        text = "Solo Dueño, Administrador o Supervisor pueden cambiarlo.",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = EstiloApple.ambar
                    )
                }
                if (error != null) {
                    Text(
                        text = error,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = EstiloApple.rojo,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
