package com.app.administradorfarmadon.inventario.compartido.ui.producto.secciones

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraSeccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEntradaStudio
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorCatalogoPopoverPadreApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CampoActivoCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.FocosCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.SelectorCondicionComercialApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.SelectorCondicionVentaApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.SelectorPrincipioActivoPopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.TextoConCursorParpadeante
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.FarmacologicoProductoUi

/**
 * Ficha clínica y farmacológica compartida por Crear y Editar Producto.
 *
 * La sección es una sola: principio activo, concentración, principios extra,
 * forma farmacéutica, laboratorio, registro sanitario, condición de
 * dispensación, régimen comercial y cadena de frío. Cada pantalla solo cambia
 * los datos y los callbacks; el diseño no se duplica.
 *
 * @param ui Datos ya resueltos por el adaptador de cada pantalla.
 * @param focos Referencias para llevar el campo activo a la vista.
 * @param campoActivo Campo que está recibiendo el teclado.
 * @param indiceConcentracionAdicionalActivo Índice del principio extra activo.
 * @param onCambiarCampoActivo Aviso al tocar un campo.
 * @param onActivarConcentracion Aviso al activar una dosis.
 * @param onQuitarPrincipioAdicional Aviso al quitar un principio extra.
 * @param onQuitarPrincipioPrincipal Aviso al limpiar el principio principal.
 * @param onConcentracionChange Aviso con la dosis principal.
 * @param onConcentracionAdicionalChange Aviso con la dosis de un principio extra.
 * @param onLaboratorioChange Aviso con el laboratorio elegido o creado.
 * @param onFormaFarmaceuticaChange Aviso con la forma elegida.
 * @param onCondicionVentaChange Aviso con la condición de dispensación.
 * @param onCondicionComercialChange Aviso con el régimen comercial.
 * @param onEsRefrigeradoChange Aviso del interruptor de cadena de frío.
 * @param busquedaPrincipio Texto de búsqueda del principio activo.
 * @param onBusquedaPrincipioChange Aviso al cambiar esa búsqueda.
 * @param onPrincipioActivoGlobalSelected Aviso al elegir el principio principal.
 * @param onAgregarPrincipioActivo Aviso al agregar un principio extra.
 * @param onCrearPrincipioActivoGlobal Aviso al crear un principio nuevo.
 * @param permitirQuitarPrincipios Si la ficha puede quitar principios. En un
 *        producto con stock o historial se ocultan las X: el stock ya está
 *        registrado con esos datos.
 * @param busquedaForma Búsqueda externa de formas; null usa la búsqueda local.
 * @param onBusquedaFormaChange Aviso de esa búsqueda; null usa la local.
 * @param busquedaLaboratorio Búsqueda externa de laboratorios; null usa la local.
 * @param onBusquedaLaboratorioChange Aviso de esa búsqueda; null usa la local.
 * @param selectorAbiertoId Selector que está abierto, si hay alguno.
 * @param onCambiarSelectorAbierto Aviso al abrir o cerrar un selector.
 * @param onCerrarSelectorSiEs Aviso para cerrar solo el selector indicado.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SeccionFarmacologicaProductoApple(
    ui: FarmacologicoProductoUi,
    focos: FocosCrearProducto,
    campoActivo: CampoActivoCrearProducto,
    indiceConcentracionAdicionalActivo: Int?,
    onCambiarCampoActivo: (CampoActivoCrearProducto) -> Unit,
    onActivarConcentracion: (Int?) -> Unit,
    onQuitarPrincipioAdicional: (Int) -> Unit,
    onQuitarPrincipioPrincipal: () -> Unit,
    onConcentracionChange: (String) -> Unit,
    onConcentracionAdicionalChange: (Int, String) -> Unit,
    onLaboratorioChange: (String) -> Unit,
    onFormaFarmaceuticaChange: (String) -> Unit,
    onCondicionVentaChange: (CondicionVenta) -> Unit,
    onCondicionComercialChange: (String) -> Unit,
    onEsRefrigeradoChange: (Boolean) -> Unit,
    busquedaPrincipio: String,
    onBusquedaPrincipioChange: (String) -> Unit,
    onPrincipioActivoGlobalSelected: (PrincipioActivoGlobal) -> Unit,
    onAgregarPrincipioActivo: (PrincipioActivoGlobal) -> Unit,
    onCrearPrincipioActivoGlobal: (String, Boolean, Boolean) -> Unit,
    permitirQuitarPrincipios: Boolean = true,
    busquedaForma: String? = null,
    onBusquedaFormaChange: ((String) -> Unit)? = null,
    busquedaLaboratorio: String? = null,
    onBusquedaLaboratorioChange: ((String) -> Unit)? = null,
    selectorAbiertoId: String? = null,
    onCambiarSelectorAbierto: (String?) -> Unit = {},
    onCerrarSelectorSiEs: (String) -> Unit = {},
    mostrarPopoverFlotante: Boolean = true,
    usarSelectorInline: Boolean = false,
    onLimpiarRegistro: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(focos.farmaceutico),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CabeceraSeccionApple(
            numero = "DIGEMID",
            titulo = "Información Farmacológica",
            etiqueta = "Modo Médico",
            etiquetaComoTexto = true,
            etiquetaColor = EstiloApple.verde,
            numeroFondo = EstiloApple.verde.copy(alpha = 0.16f),
            numeroColor = EstiloApple.verde
        )

        // Fila 1: Principio Activo Principal + Concentración / Dosis
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                CampoEntradaStudio(
                    label = "Principio Activo *",
                    subLabel = null,
                    activo = if (usarSelectorInline) selectorAbiertoId == "principio_activo"
                    else campoActivo == CampoActivoCrearProducto.PRINCIPIO_ACTIVO,
                    error = ui.errorPrincipioActivo,
                    onClick = {
                        if (!usarSelectorInline) {
                            onCambiarCampoActivo(CampoActivoCrearProducto.PRINCIPIO_ACTIVO)
                        }
                        onCambiarSelectorAbierto(
                            if (selectorAbiertoId == "principio_activo") null else "principio_activo"
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SelectionContainer(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = ui.principioActivo.ifBlank { "Seleccionar principio activo" },
                                style = FDType.Body.copy(
                                    fontSize = 14.sp,
                                    fontWeight = if (ui.principioActivo.isBlank()) FontWeight.Normal else FontWeight.Medium,
                                    color = if (ui.principioActivo.isBlank()) FDColors.TextTertiary else FDColors.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (ui.principioActivo.isNotEmpty()) {
                                val clipboardManager = LocalClipboardManager.current
                                var copiado by remember { mutableStateOf(false) }

                                LaunchedEffect(copiado) {
                                    if (copiado) {
                                        delay(1500)
                                        copiado = false
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = if (copiado) EstiloApple.verde.copy(alpha = 0.2f)
                                    else if (FDColors.isDark) Color(0x35FFFFFF) else Color(0x18000000),
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            clipboardManager.setText(AnnotatedString(ui.principioActivo))
                                            copiado = true
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (copiado) Icons.Default.Check else Icons.Outlined.ContentCopy,
                                            contentDescription = "Copiar principio activo",
                                            tint = if (copiado) EstiloApple.verde else if (FDColors.isDark) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.65f),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                            if (permitirQuitarPrincipios && ui.principioActivo.isNotEmpty()) {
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

                SelectorPrincipioActivoPopoverApple(
                    abierto = selectorAbiertoId == "principio_activo",
                    onCerrar = { onCerrarSelectorSiEs("principio_activo") },
                    estado = ui.estadoPrincipiosActivosGlobales,
                    seleccionado = ui.principioActivo,
                    principiosSeleccionados = remember(ui.principioActivo, ui.principiosAdicionales) {
                        buildSet {
                            if (ui.principioActivo.isNotBlank()) add(ui.principioActivo)
                            ui.principiosAdicionales.forEach { add(it.nombre) }
                        }
                    },
                    onSeleccionar = { principio ->
                        if (ui.principioActivo.isBlank()) {
                            onPrincipioActivoGlobalSelected(principio)
                        } else {
                            onAgregarPrincipioActivo(principio)
                        }
                        onCambiarSelectorAbierto(null)
                    },
                    onCrear = { nombre, requiereRevision ->
                        onCrearPrincipioActivoGlobal(nombre, ui.principioActivo.isNotBlank(), requiereRevision)
                        onCambiarSelectorAbierto(null)
                    },
                    busqueda = busquedaPrincipio,
                    onLimpiarBusqueda = { onBusquedaPrincipioChange("") },
                    onBuscarChange = onBusquedaPrincipioChange,
                    creando = ui.creandoPrincipioActivoGlobal,
                    error = ui.errorPrincipioActivoGlobal,
                    mostrarPopoverFlotante = if (usarSelectorInline) true else mostrarPopoverFlotante
                )
            }

            val (dosisVal, dosisUni) = CatalogoFarmaceutico.separarDosis(ui.concentracionFarmaceutica)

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
                        activo = campoActivo == CampoActivoCrearProducto.CONCENTRACION &&
                            indiceConcentracionAdicionalActivo == null,
                        error = ui.errorConcentracion,
                        onClick = { onActivarConcentracion(null) },
                        modifier = Modifier.weight(1f)
                    ) {
                        TextoConCursorParpadeante(
                            texto = dosisVal,
                            placeholder = "Ej. 500",
                            activo = campoActivo == CampoActivoCrearProducto.CONCENTRACION &&
                                indiceConcentracionAdicionalActivo == null,
                            onLimpiarTodo = { onConcentracionChange(CatalogoFarmaceutico.unirDosis("", dosisUni)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    SelectorCatalogoPopoverPadreApple(
                        valor = dosisUni,
                        placeholder = "Unidad",
                        titulo = "Unidad",
                        items = ui.unidadesConcentracionDisponibles,
                        onSeleccionar = { nuevaUni ->
                            onConcentracionChange(CatalogoFarmaceutico.unirDosis(dosisVal, nuevaUni))
                            onCambiarSelectorAbierto(null)
                        },
                        anchoMenu = 140.dp,
                        activo = if (usarSelectorInline) selectorAbiertoId == "dosis_unidad_principal"
                        else campoActivo == CampoActivoCrearProducto.UNIDAD_CONCENTRACION,
                        onClickCampo = {
                            if (usarSelectorInline) {
                                onCambiarSelectorAbierto(
                                    if (selectorAbiertoId == "dosis_unidad_principal") null else "dosis_unidad_principal"
                                )
                            } else {
                                onCambiarCampoActivo(CampoActivoCrearProducto.UNIDAD_CONCENTRACION)
                            }
                        },
                        abiertoExterno = selectorAbiertoId == "dosis_unidad_principal",
                        onAbrirChange = { nuevo ->
                            if (nuevo) onCambiarSelectorAbierto("dosis_unidad_principal")
                            else onCerrarSelectorSiEs("dosis_unidad_principal")
                        },
                        mostrarPopoverFlotante = if (usarSelectorInline) true else mostrarPopoverFlotante,
                        onLimpiar = { onConcentracionChange(CatalogoFarmaceutico.unirDosis(dosisVal, "")) },
                        modifier = Modifier.width(105.dp)
                    )
                }
            }
        }

        // Principios activos adicionales.
        ui.principiosAdicionales.forEachIndexed { index, principio ->
            val (dosisAdiVal, dosisAdiUni) = CatalogoFarmaceutico.separarDosis(principio.concentracion)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7))
                    .border(
                        0.5.dp,
                        if (FDColors.isDark) Color(0x22FFFFFF) else Color(0x0E000000),
                        RoundedCornerShape(12.dp)
                    )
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
                        activo = campoActivo == CampoActivoCrearProducto.CONCENTRACION &&
                            indiceConcentracionAdicionalActivo == index,
                        onClick = { onActivarConcentracion(index) },
                        modifier = Modifier.width(82.dp)
                    )
                    SelectorCatalogoPopoverPadreApple(
                        valor = dosisAdiUni,
                        placeholder = "Unidad",
                        titulo = "Unidad de ${principio.nombre}",
                        items = ui.unidadesConcentracionDisponibles,
                        onSeleccionar = { nuevaUni ->
                            onConcentracionAdicionalChange(
                                index,
                                CatalogoFarmaceutico.unirDosis(dosisAdiVal, nuevaUni)
                            )
                            onCambiarSelectorAbierto(null)
                        },
                        anchoMenu = 140.dp,
                        abiertoExterno = selectorAbiertoId == "dosis_unidad_adicional_$index",
                        onAbrirChange = { nuevo ->
                            if (nuevo) onCambiarSelectorAbierto("dosis_unidad_adicional_$index")
                            else onCerrarSelectorSiEs("dosis_unidad_adicional_$index")
                        },
                        mostrarPopoverFlotante = if (usarSelectorInline) true else mostrarPopoverFlotante,
                        onLimpiar = {
                            onConcentracionAdicionalChange(
                                index,
                                CatalogoFarmaceutico.unirDosis(dosisAdiVal, "")
                            )
                        },
                        modifier = Modifier.width(100.dp)
                    )
                    if (permitirQuitarPrincipios) {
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
        }

        ui.errorPrincipiosAdicionales?.let { errAdicionales ->
            Text(
                text = errAdicionales,
                style = FDType.Caption.copy(
                    fontSize = 11.sp,
                    color = FDColors.Error
                ),
                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
            )
        }

        // Fila 2A: Forma Farmacéutica y Laboratorio Oficial (máx. 2 campos por fila para amplitud)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SelectorCatalogoPopoverPadreApple(
                label = "Forma Farmacéutica *",
                subLabel = null,
                valor = ui.formaFarmaceutica,
                placeholder = "Seleccionar forma",
                titulo = "Forma farmacéutica",
                items = ui.formasDisponibles,
                onSeleccionar = { ff ->
                    onFormaFarmaceuticaChange(ff)
                    onCambiarSelectorAbierto(null)
                },
                error = ui.errorFormaFarmaceutica,
                activo = if (usarSelectorInline) selectorAbiertoId == "forma_farmaceutica"
                else campoActivo == CampoActivoCrearProducto.FORMA_FARMACEUTICA,
                busquedaExterna = busquedaForma,
                onBusquedaExternaChange = onBusquedaFormaChange,
                onClickCampo = {
                    if (usarSelectorInline) {
                        onCambiarSelectorAbierto(
                            if (selectorAbiertoId == "forma_farmaceutica") null else "forma_farmaceutica"
                        )
                    } else {
                        onCambiarCampoActivo(CampoActivoCrearProducto.FORMA_FARMACEUTICA)
                    }
                },
                abiertoExterno = selectorAbiertoId == "forma_farmaceutica",
                onAbrirChange = { nuevo ->
                    if (nuevo) onCambiarSelectorAbierto("forma_farmaceutica")
                    else onCerrarSelectorSiEs("forma_farmaceutica")
                },
                mostrarPopoverFlotante = if (usarSelectorInline) true else mostrarPopoverFlotante,
                onLimpiar = { onFormaFarmaceuticaChange("") },
                modifier = Modifier.weight(1f)
            )

            SelectorCatalogoPopoverPadreApple(
                label = "Laboratorio Oficial *",
                subLabel = null,
                valor = ui.laboratorio,
                placeholder = "Elegir laboratorio",
                titulo = "Laboratorio",
                items = ui.laboratoriosDisponibles,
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
                error = ui.errorLaboratorio,
                activo = if (usarSelectorInline) selectorAbiertoId == "laboratorio"
                else campoActivo == CampoActivoCrearProducto.LABORATORIO,
                busquedaExterna = busquedaLaboratorio,
                onBusquedaExternaChange = onBusquedaLaboratorioChange,
                onClickCampo = {
                    if (usarSelectorInline) {
                        onCambiarSelectorAbierto(
                            if (selectorAbiertoId == "laboratorio") null else "laboratorio"
                        )
                    } else {
                        onCambiarCampoActivo(CampoActivoCrearProducto.LABORATORIO)
                    }
                },
                abiertoExterno = selectorAbiertoId == "laboratorio",
                onAbrirChange = { nuevo ->
                    if (nuevo) onCambiarSelectorAbierto("laboratorio")
                    else onCerrarSelectorSiEs("laboratorio")
                },
                mostrarPopoverFlotante = if (usarSelectorInline) true else mostrarPopoverFlotante,
                onLimpiar = { onLaboratorioChange("") },
                modifier = Modifier.weight(1f)
            )
        }

        // Fila 2B: Registro Sanitario en ancho amplio
        CampoEntradaStudio(
            label = if (ui.registroRequerido) "Registro Sanitario *" else "Registro Sanitario",
            subLabel = null,
            activo = campoActivo == CampoActivoCrearProducto.REGISTRO_SANITARIO,
            error = ui.errorRegistroSanitario,
            onClick = { onCambiarCampoActivo(CampoActivoCrearProducto.REGISTRO_SANITARIO) },
            modifier = Modifier.fillMaxWidth()
        ) {
            TextoConCursorParpadeante(
                texto = ui.registroSanitario,
                placeholder = "Ej. EE-01234",
                activo = campoActivo == CampoActivoCrearProducto.REGISTRO_SANITARIO,
                onLimpiarTodo = onLimpiarRegistro,
                modifier = Modifier.fillMaxWidth()
            )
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
                    condicion = ui.condicionVenta,
                    error = ui.errorCondicionVenta,
                    resaltadoIa = ui.resaltadoCondicionVenta,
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
                    condicionComercial = ui.condicionComercial,
                    error = ui.errorCondicionComercial,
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

        // Cadena de frío al pie de la ficha farmacológica.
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
                    text = if (ui.esRefrigerado) {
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
                activo = ui.esRefrigerado,
                onToggle = { onEsRefrigeradoChange(!ui.esRefrigerado) }
            )
        }
    }
}

/**
 * Muestra una concentración como texto de solo lectura para principios adicionales.
 *
 * @param valor Dosis ya separada de su unidad.
 * @param placeholder Texto de apoyo cuando no hay dosis.
 * @param activo true si la dosis está recibiendo el teclado.
 * @param onClick Aviso al tocar la dosis.
 * @param modifier Modificador del contenedor.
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
        SelectionContainer {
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
}
