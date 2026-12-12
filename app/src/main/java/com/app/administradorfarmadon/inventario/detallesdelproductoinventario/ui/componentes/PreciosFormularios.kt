package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.CrearContrato
import com.app.administradorfarmadon.inventario.compartido.logica.JerarquiaEmpaques
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import java.util.Locale

/**
 * Editor de la presentación activa con lenguaje visual de iOS.
 *
 * Dos situaciones, un mismo orden de lectura:
 * 1. **Envase maestro**: la ficha del envase se muestra como datos fijos
 *    (envase, contenido físico y unidad dispensada) y lo único editable es el
 *    precio de venta, que es el dato protagonista.
 * 2. **Fracción**: se editan envase, contenido, unidad y nombre comercial, y
 *    el precio de venta cierra el formulario.
 *
 * Los campos usan el mismo "inset" de iOS que el resto del inventario (fondo
 * gris, anillo azul al enfocar y siempre visibles sobre el teclado).
 *
 * @param pres Presentación cuyos datos se están editando.
 * @param isBase true si corresponde a la presentación principal o base del producto.
 * @param empaqueBase Empaque maestro registrado en la ficha del producto.
 * @param unitMaster Unidad de medida maestra del producto.
 * @param editable true si el usuario cuenta con permisos de edición.
 * @param empaquesDisponibles Lista de opciones para el selector de empaques.
 * @param unidadesDisponibles Lista de opciones para el selector de unidades.
 * @param contextoForma Forma clínica que explica el filtro ("Tableta", "Jarabe").
 * @param selectorAbierto Selector que está abierto ("empaque", "unidad" o null).
 * @param onSelectorAbiertoChange Aviso al abrir o cerrar un selector.
 * @param onUpdate Notifica cambios en los campos del formulario hacia el estado padre.
 */
@Composable
internal fun TarjetaEditorFormulario(
    pres: PresentacionProducto,
    isBase: Boolean = false,
    empaqueBase: String,
    unitMaster: String,
    @Suppress("UNUSED_PARAMETER") contenidoMaestroTexto: String = "",
    editable: Boolean,
    empaquesDisponibles: List<String>,
    unidadesDisponibles: List<String>,
    contextoForma: String = "",
    selectorAbierto: String? = null,
    onSelectorAbiertoChange: (String?) -> Unit = {},
    onUpdate: (
        nombre: String,
        empaque: String,
        cantidad: Double,
        unidadMedida: String,
        precioventa: Double,
        presentacionPadreId: String,
        esSoloConteo: Boolean
    ) -> Unit) {
    var empaqueState by remember(pres.presentacionId) {
        mutableStateOf(if (isBase) pres.empaque.ifBlank { empaqueBase } else pres.empaque)
    }
    var padreState by remember(pres.presentacionId, pres.presentacionPadreId) {
        mutableStateOf(if (isBase) "" else pres.presentacionPadreId)
    }
    var nombreState by remember(pres.presentacionId) { mutableStateOf(pres.nombre) }
    // El contenido se muestra como se lee ("1500", no "1500.0"): el texto que se
    // ve es el mismo que se vuelve a escribir, sin multiplicar por diez al teclear.
    var cantStr by remember(pres.presentacionId) {
        mutableStateOf(if (pres.cantidad > 0) formatearCantidadPresentacion(pres.cantidad) else "")
    }
    // La unidad dispensada es identidad física del producto (R13): si la ficha
    // aún no la registró (presentación nueva), se precarga la unidad maestra
    // confirmada en vez de obligar a elegirla de nuevo (R33, dato real con origen).
    var unidadState by remember(pres.presentacionId) {
        mutableStateOf(pres.unidadMedida.ifBlank { unitMaster })
    }
    var precioStr by remember(pres.presentacionId) {
        mutableStateOf(if (pres.precioventa > 0) String.format(Locale.US, "%.2f", pres.precioventa) else "")
    }

    val cNum = cantStr.toDoubleOrNull() ?: 0.0
    val pNum = precioStr.toDoubleOrNull() ?: 0.0
    val actualizarPrecio: (String) -> Unit = { texto ->
        val limpio = filtrarPrecioMoneda(texto)
        precioStr = limpio
        onUpdate(
            nombreState,
            empaqueState,
            cNum,
            unidadState,
            limpio.toDoubleOrNull() ?: 0.0,
            padreState,
            false
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isBase) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Precio al público",
                    style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                    color = FDColors.TextPrimary
                )
                CampoInsetApple(
                    valor = precioStr,
                    onValorChange = actualizarPrecio,
                    placeholder = "—",
                    prefijo = MonedaHelper.simboloMoneda(),
                    teclado = KeyboardType.Decimal,
                    habilitado = editable,
                    estiloTexto = EstiloApple.tituloSeccion.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        textAlign = TextAlign.End
                    ),
                    estiloPrefijo = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextSecondary
                    ),
                    fondo = EstiloApple.fondoPista,
                    alto = 38.dp,
                    modifier = Modifier.widthIn(min = 96.dp, max = 128.dp),
                    contenidoFinal = {
                        if (editable) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Editar precio",
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                )
            }
        } else {
            // 1. Envase (selector limpio estilo iOS sin botón [x])
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Envase",
                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    color = FDColors.TextPrimary
                )
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = editable) {
                                onSelectorAbiertoChange(if (selectorAbierto == "empaque") null else "empaque")
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = empaqueState.ifBlank { "Elegir" },
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.sp,
                                fontWeight = if (empaqueState.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (empaqueState.isNotBlank()) EstiloApple.acento else FDColors.TextTertiary
                            )
                        )
                        Icon(
                            imageVector = Icons.Outlined.UnfoldMore,
                            contentDescription = null,
                            tint = EstiloApple.grisIcono,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    if (editable) {
                        SelectorEmpaquePopoverApple(
                            abierto = selectorAbierto == "empaque",
                            onCerrar = { onSelectorAbiertoChange(null) },
                            empaqueSeleccionado = empaqueState,
                            empaquesDisponibles = empaquesDisponibles,
                            unidadesDisponibles = unidadesDisponibles,
                            contextoForma = contextoForma,
                            onSeleccionar = { nuevoEmp, uniSugerida ->
                                val unidadPermitida = unidadState.isNotBlank() &&
                                    CatalogoEmpaques.combinaEnvaseYUnidad(nuevoEmp, unidadState) &&
                                    (unidadesDisponibles.isEmpty() ||
                                        unidadesDisponibles.any { it.equals(unidadState, ignoreCase = true) })
                                val nuevaUnidad = if (unidadPermitida) unidadState else uniSugerida
                                empaqueState = nuevoEmp
                                unidadState = nuevaUnidad
                                val autoNombre = if (
                                    nombreState.isBlank() ||
                                    nombreState.startsWith("Fracción") ||
                                    (empaqueState.isNotBlank() && nombreState.startsWith(empaqueState))
                                ) {
                                    if (cNum > 0) CrearContrato.nombrePresentacion(nuevoEmp, cNum, nuevaUnidad) else ""
                                } else nombreState
                                nombreState = autoNombre
                                onUpdate(nombreState, empaqueState, cNum, unidadState, pNum, padreState, false)
                                onSelectorAbiertoChange(null)
                            }
                        )
                    }
                }
            }

            LineaFina()

            // 2. Contenido numérico + unidad estilo iOS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Contenido",
                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    color = FDColors.TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CampoInsetApple(
                        valor = cantStr,
                        onValorChange = { nuevo ->
                            val limpio = filtrarCantidadFisica(nuevo)
                            cantStr = limpio
                            val c = limpio.toDoubleOrNull() ?: 0.0
                            val autoNombre = if (
                                nombreState.isBlank() ||
                                nombreState.startsWith("Fracción") ||
                                (empaqueState.isNotBlank() && nombreState.startsWith(empaqueState))
                            ) {
                                if (c > 0) CrearContrato.nombrePresentacion(empaqueState, c, unidadState) else ""
                            } else nombreState
                            nombreState = autoNombre
                            onUpdate(nombreState, empaqueState, c, unidadState, pNum, padreState, false)
                        },
                        placeholder = "0",
                        teclado = KeyboardType.Decimal,
                        habilitado = editable,
                        estiloTexto = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                            textAlign = TextAlign.End
                        ),
                        alto = 32.dp,
                        modifier = Modifier.width(68.dp)
                    )
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = editable) {
                                    onSelectorAbiertoChange(if (selectorAbierto == "unidad") null else "unidad")
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = unidadState.ifBlank { "Unidad" },
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = if (unidadState.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (unidadState.isNotBlank()) EstiloApple.acento else FDColors.TextTertiary
                                )
                            )
                            Icon(
                                imageVector = Icons.Outlined.UnfoldMore,
                                contentDescription = null,
                                tint = EstiloApple.grisIcono,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        if (editable) {
                            SelectorUnidadPopoverApple(
                                abierto = selectorAbierto == "unidad",
                                onCerrar = { onSelectorAbiertoChange(null) },
                                unidadSeleccionada = unidadState,
                                empaqueActual = empaqueState,
                                unidadesDisponibles = unidadesDisponibles,
                                onSeleccionar = { nuevaUnidad ->
                                    unidadState = nuevaUnidad
                                    val autoNombre = if (
                                        nombreState.isBlank() ||
                                        nombreState.startsWith("Fracción") ||
                                        (empaqueState.isNotBlank() && nombreState.startsWith(empaqueState))
                                    ) {
                                        if (cNum > 0) CrearContrato.nombrePresentacion(empaqueState, cNum, nuevaUnidad) else ""
                                    } else nombreState
                                    nombreState = autoNombre
                                    onUpdate(nombreState, empaqueState, cNum, unidadState, pNum, padreState, false)
                                    onSelectorAbiertoChange(null)
                                }
                            )
                        }
                    }
                }
            }

            LineaFina()

            // 3. Nombre comercial en línea
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Nombre",
                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    color = FDColors.TextPrimary
                )
                CampoInsetApple(
                    valor = nombreState,
                    onValorChange = {
                        nombreState = it
                        onUpdate(nombreState, empaqueState, cNum, unidadState, pNum, padreState, false)
                    },
                    placeholder = "Ej: Blíster x 10",
                    habilitado = editable,
                    estiloTexto = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End
                    ),
                    fondo = Color.Transparent,
                    alto = 34.dp,
                    modifier = Modifier.weight(1f)
                )
            }

            LineaFina()

            // 4. Precio de venta en mostrador (siempre obligatorio en Precios)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Precio de venta",
                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    color = FDColors.TextPrimary
                )
                CampoInsetApple(
                    valor = precioStr,
                    onValorChange = actualizarPrecio,
                    placeholder = "—",
                    prefijo = MonedaHelper.simboloMoneda(),
                    teclado = KeyboardType.Decimal,
                    habilitado = editable,
                    estiloTexto = EstiloApple.tituloSeccion.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        textAlign = TextAlign.End
                    ),
                    estiloPrefijo = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextSecondary
                    ),
                    fondo = Color.Transparent,
                    alto = 36.dp,
                    modifier = Modifier.widthIn(min = 120.dp, max = 180.dp),
                    contenidoFinal = {
                        if (editable) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Editar precio",
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                )
            }
        }
    }
}

/**
 * Filtra el texto de un precio mientras se escribe.
 *
 * Acepta coma o punto como separador (teclado local), deja un solo separador,
 * hasta 7 enteros y **máximo dos decimales**. Al no admitir un tercer decimal,
 * el número que la persona ve es el mismo que se guarda en Firebase: cero
 * sorpresas de centavos.
 *
 * @param texto Texto crudo que llega del teclado.
 * @return Texto limpio listo para mostrar y parsear.
 */
private fun filtrarPrecioMoneda(texto: String): String {
    val normalizado = texto.replace(',', '.').filter { c -> c.isDigit() || c == '.' }
    val partes = normalizado.split(".")
    val enteros = partes.firstOrNull().orEmpty().take(7)
    val decimales = partes.drop(1).joinToString("").take(2)
    return when {
        partes.size == 1 -> enteros
        else -> "$enteros.$decimales"
    }
}

/**
 * Filtra el texto del contenido físico de una presentación.
 *
 * Acepta coma o punto, un solo separador y hasta 4 decimales (fracciones reales:
 * media tableta, 0.5 g, 1.5 L). Antes solo admitía dígitos y cualquier punto que
 * arrastraba el [Double] multiplicaba el contenido por diez al teclear.
 *
 * @param texto Texto crudo que llega del teclado.
 * @return Texto limpio listo para mostrar y parsear.
 */
private fun filtrarCantidadFisica(texto: String): String {
    val normalizado = texto.replace(',', '.').filter { c -> c.isDigit() || c == '.' }
    val partes = normalizado.split(".")
    val enteros = partes.firstOrNull().orEmpty().take(8)
    val decimales = partes.drop(1).joinToString("").take(4)
    return when {
        partes.size == 1 -> enteros
        else -> "$enteros.$decimales"
    }
}


