package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaInformativaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupoTarjeta
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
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
 * @param presentacionesCount Total de presentaciones configuradas.
 * @param isPrivileged Indica si el usuario tiene permisos de edición.
 * @param empaqueBase Nombre del envase base maestro.
 * @param unitMaster Unidad física maestra.
 * @param cantMaster Contenido numérico del envase maestro.
 * @param contenidoMaestroTexto Contenido del envase tal como lo declara la ficha ("1.5 L").
 * @param limiteContenido Cantidad máxima permitida por envase maestro.
 * @param costoUnitarioBase Costo real de compra de la unidad base.
 * @param revisionFormulario Clave de invalidación de estado para recomposición forzada.
 * @param empaquesDisponibles Lista de envases compatibles disponibles.
 * @param unidadesDisponibles Lista de unidades compatibles disponibles.
 * @param validacion Resultado consolidado del validador de precios.
 * @param hayCambios Indica si existen modificaciones locales no guardadas.
 * @param presentacionesGuardadasVacias Indica si el producto aún no tiene presentaciones en la base de datos.
 * @param estadoGuardado Estado actual del proceso de guardado.
 * @param onEliminarSeleccionada Callback para solicitar la eliminación de la presentación.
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
    presentacionesCount: Int,
    isPrivileged: Boolean,
    empaqueBase: String,
    unitMaster: String,
    cantMaster: Double,
    contenidoMaestroTexto: String = "",
    limiteContenido: Double,
    costoUnitarioBase: Double,
    revisionFormulario: Int,
    empaquesDisponibles: List<String>,
    unidadesDisponibles: List<String>,
    validacion: PreciosYFraccionamientoValidator.ResultadoValidacion,
    hayCambios: Boolean,
    presentacionesGuardadasVacias: Boolean,
    estadoGuardado: EstadoGuardadoPrecios,
    onEliminarSeleccionada: () -> Unit,
    onUpdatePresentacion: (String, String, Double, String, Double) -> Unit,
    onDescartar: () -> Unit,
    onGuardarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        if (selectedPres == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Elige un formato de venta para editarlo.",
                    style = EstiloApple.cuerpoPequeno,
                    color = FDColors.TextSecondary
                )
            }
            return@Surface
        }

        val isBase = if (product.presentacionPrincipalId.isNotBlank()) {
            selectedPres.presentacionId == product.presentacionPrincipalId
        } else {
            selectedIndex == 0
        }

        Column(modifier = Modifier.fillMaxSize()) {

            // ── 1. ENCABEZADO FIJO ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isBase) "Formato principal de compra" else "Fracción de mostrador #${selectedIndex + 1}",
                            style = EstiloApple.tituloSeccion.copy(fontSize = 19.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        InsigniaCapsula(
                            texto = if (isBase) "ENVASE MAESTRO" else "FRACCIÓN",
                            color = if (isBase) EstiloApple.acento else FDColors.TextSecondary
                        )
                    }
                    Text(
                        text = if (isBase) {
                            "Envase maestro registrado. Define el precio oficial al consumidor."
                        } else {
                            "Configura el envase al menudeo, su contenido físico y su precio de venta."
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }

                if (!isBase && isPrivileged && presentacionesCount > 1) {
                    Spacer(modifier = Modifier.width(10.dp))
                    BotonPastilla(
                        texto = "Quitar",
                        onClick = onEliminarSeleccionada,
                        icono = Icons.Default.DeleteOutline,
                        colorTexto = EstiloApple.rojo
                    )
                }
            }

            LineaFina()

            // ── 2. CONTENIDO QUE SE DESLIZA ──
            // El formulario no se estira infinito: en tablet grande los campos
            // mantienen una medida cómoda de lectura (como en iPad).
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                key(selectedPres.presentacionId, revisionFormulario) {
                    TarjetaEditorFormulario(
                        pres = selectedPres,
                        isBase = isBase,
                        empaqueBase = empaqueBase,
                        unitMaster = unitMaster,
                        contenidoMaestroTexto = contenidoMaestroTexto,
                        editable = isPrivileged,
                        empaquesDisponibles = empaquesDisponibles,
                        unidadesDisponibles = unidadesDisponibles,
                        onUpdate = onUpdatePresentacion
                    )
                }

                val rentabilidad = PreciosYFraccionamientoValidator.calcularRentabilidad(
                    costoBaseUnitario = costoUnitarioBase,
                    limiteContenidoMaestro = limiteContenido,
                    cantidad = selectedPres.cantidad,
                    precioVenta = selectedPres.precioventa
                )
                val costo = rentabilidad.costoProporcional
                val ganancia = rentabilidad.ganancia
                val margen = rentabilidad.margenPorcentual
                val cNum = selectedPres.cantidad
                val unitTxt = selectedPres.unidadMedida.ifBlank { unitMaster }

                RentabilidadPresentacionSection(
                    costo = costo,
                    ganancia = ganancia,
                    margen = margen,
                    cNum = cNum,
                    unitTxt = unitTxt,
                    empaqueBase = empaqueBase,
                    cantMaster = cantMaster
                )

                // Errores de la fila seleccionada: en palabras, con su color.
                val erroresFila = validacion.erroresPorId[selectedPres.presentacionId] ?: emptyList()
                erroresFila.forEach { err ->
                    NotaInformativaApple(
                        icono = Icons.Outlined.WarningAmber,
                        titulo = if (err.esBloqueante) "Revisa este formato" else "Aviso de este formato",
                        texto = err.mensaje,
                        colorIcono = if (err.esBloqueante) EstiloApple.rojo else EstiloApple.ambar
                    )
                }

                if (validacion.hayVentaAPerdida) {
                    NotaInformativaApple(
                        icono = Icons.Outlined.WarningAmber,
                        titulo = "Estás vendiendo a pérdida",
                        texto = "Una o más presentaciones tienen un precio menor a su costo real de adquisición.",
                        colorIcono = EstiloApple.ambar
                    )
                } else if (costoUnitarioBase <= 0.0) {
                    NotaInformativaApple(
                        icono = Icons.Outlined.Info,
                        titulo = "Falta el costo de compra",
                        texto = "Registra el costo en «Agregar stock» para ver la utilidad real de este formato.",
                        colorIcono = EstiloApple.ambar
                    )
                }
            }

            // ── 3. BARRA DE ACCIONES FIJA ──
            LineaFina()
            BarraAccionesPrecios(
                hayCambios = hayCambios,
                presentacionesGuardadasVacias = presentacionesGuardadasVacias,
                estadoGuardado = estadoGuardado,
                botonHabilitado = isPrivileged &&
                    estadoGuardado == EstadoGuardadoPrecios.INACTIVO &&
                    validacion.esValidoParaGuardar,
                onDescartar = onDescartar,
                onGuardar = onGuardarClick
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
    modifier: Modifier = Modifier
) {
    val guardando = estadoGuardado == EstadoGuardadoPrecios.GUARDANDO

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (hayCambios || guardando) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!presentacionesGuardadasVacias) {
                    BotonPastilla(
                        texto = "Descartar",
                        onClick = onDescartar,
                        habilitado = estadoGuardado == EstadoGuardadoPrecios.INACTIVO
                    )
                }
                BotonPastilla(
                    texto = when {
                        guardando -> "Guardando…"
                        presentacionesGuardadasVacias -> "Guardar política de precios"
                        else -> "Guardar cambios"
                    },
                    onClick = onGuardar,
                    principal = true,
                    habilitado = botonHabilitado,
                    cargando = guardando,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (!presentacionesGuardadasVacias) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = if (!presentacionesGuardadasVacias) EstiloApple.verde else FDColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (!presentacionesGuardadasVacias) {
                        "Política de precios al día · sin cambios pendientes"
                    } else {
                        "Ingresa el precio de venta para activar la política comercial"
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                    color = if (!presentacionesGuardadasVacias) EstiloApple.verde else FDColors.TextSecondary
                )
            }
        }
    }
}

/**
 * Bloque de rentabilidad y consumo en mostrador de la presentación activa.
 *
 * Muestra el costo base proporcional, la ganancia bruta por venta, el margen
 * y la regla física de consumo sobre el lote activo.
 *
 * @param costo Costo proporcional de la presentación.
 * @param ganancia Ganancia bruta por venta.
 * @param margen Margen comercial en porcentaje.
 * @param cNum Cantidad física de la presentación.
 * @param unitTxt Unidad de medida de la presentación.
 * @param empaqueBase Nombre del envase maestro.
 * @param cantMaster Contenido del envase maestro.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun RentabilidadPresentacionSection(
    costo: Double,
    ganancia: Double,
    margen: Double,
    cNum: Double,
    unitTxt: String,
    empaqueBase: String,
    cantMaster: Double,
    modifier: Modifier = Modifier
) {
    val tieneCosto = costo > 0.0001
    val enPerdida = ganancia < 0
    val cTxt = formatearCantidadPresentacion(cNum)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TituloGrupoTarjeta("Rentabilidad del formato")
                if (tieneCosto) {
                    InsigniaCapsula(
                        texto = if (enPerdida) "VENTA A PÉRDIDA" else "MARGEN POSITIVO",
                        color = if (enPerdida) EstiloApple.rojo else EstiloApple.verde
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricaRentabilidad(
                    titulo = "Costo base",
                    valor = if (tieneCosto) MonedaHelper.formatearSimple(costo) else "Sin costo",
                    detalle = if (cNum > 1) "Proporcional ($cTxt $unitTxt)" else "Por unidad",
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                MetricaRentabilidad(
                    titulo = "Ganancia bruta",
                    valor = if (tieneCosto) MonedaHelper.formatearSimple(ganancia) else "—",
                    detalle = if (!tieneCosto) "Sin costo base" else if (enPerdida) "Pérdida por venta" else "Por dispensación",
                    color = when {
                        !tieneCosto -> FDColors.TextSecondary
                        enPerdida -> EstiloApple.rojo
                        else -> EstiloApple.verde
                    },
                    modifier = Modifier.weight(1f)
                )
                MetricaRentabilidad(
                    titulo = "Margen",
                    valor = if (tieneCosto) "${String.format(Locale.US, "%.1f", margen)}%" else "—",
                    detalle = if (tieneCosto) "Sobre precio final" else "Sin costo base",
                    color = when {
                        !tieneCosto -> FDColors.TextSecondary
                        enPerdida -> EstiloApple.rojo
                        else -> EstiloApple.verde
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            LineaFina()

            val tipoConsumoTexto = when {
                cNum >= cantMaster && cantMaster > 1 -> " (equivale a 1 $empaqueBase completo)"
                cNum == 1.0 -> " (venta fraccionada al menudeo)"
                else -> " (fracción de $cTxt $unitTxt)"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Inventory2,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Dispensación en caja: descuenta $cTxt $unitTxt físicas del lote activo$tipoConsumoTexto.",
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}

/**
 * Métrica de rentabilidad dentro de la tarjeta de análisis.
 *
 * @param titulo Nombre de la métrica.
 * @param valor Cifra o porcentaje.
 * @param detalle Explicación breve bajo la cifra.
 * @param color Color de la cifra.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun MetricaRentabilidad(
    titulo: String,
    valor: String,
    detalle: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = titulo.uppercase(),
            style = EstiloApple.tituloColumna.copy(fontSize = 10.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = detalle,
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextTertiary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
