package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Lock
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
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
 * @param onUpdate Notifica cambios en los campos del formulario hacia el estado padre.
 */
@Composable
internal fun TarjetaEditorFormulario(
    pres: PresentacionProducto,
    isBase: Boolean = false,
    empaqueBase: String,
    unitMaster: String,
    contenidoMaestroTexto: String = "",
    editable: Boolean,
    empaquesDisponibles: List<String>,
    unidadesDisponibles: List<String>,
    onUpdate: (nombre: String, empaque: String, cantidad: Double, unidadMedida: String, precioventa: Double) -> Unit) {
    var empaqueState by remember(pres.presentacionId) { mutableStateOf(pres.empaque.ifBlank { empaqueBase }) }
    var nombreState by remember(pres.presentacionId) { mutableStateOf(pres.nombre) }
    // El contenido se muestra como se lee ("1500", no "1500.0"): el texto que se
    // ve es el mismo que se vuelve a escribir, sin multiplicar por diez al teclear.
    var cantStr by remember(pres.presentacionId) {
        mutableStateOf(if (pres.cantidad > 0) formatearCantidadPresentacion(pres.cantidad) else "")
    }
    var unidadState by remember(pres.presentacionId) { mutableStateOf(pres.unidadMedida.ifBlank { unitMaster }) }
    var precioStr by remember(pres.presentacionId) {
        mutableStateOf(if (pres.precioventa > 0) String.format(Locale.US, "%.2f", pres.precioventa) else "")
    }

    val cNum = cantStr.toDoubleOrNull() ?: 0.0
    val pNum = precioStr.toDoubleOrNull() ?: 0.0

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isBase) {
            TarjetaEspecificacionMaestra(
                empaque = empaqueState,
                contenido = contenidoMaestroTexto.ifBlank {
                    "${formatearCantidadPresentacion(cNum)} ${unidadState.ifBlank { unitMaster }}".trim()
                },
                unidad = unidadState.ifBlank { unitMaster }
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloGrupoTarjeta("Envase y contenido")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SelectorEmpaqueCampoApple(
                        etiqueta = "Envase de expendio",
                        empaqueSeleccionado = empaqueState,
                        onEmpaqueSeleccionado = { nuevoEmp, uniSugerida ->
                            empaqueState = nuevoEmp
                            val nuevaUnidad = if (unidadState.isBlank() || unidadState == unitMaster) uniSugerida else unidadState
                            unidadState = nuevaUnidad
                            val autoNombre = if (nombreState.isBlank() || nombreState.startsWith("Fracción") || (empaqueState.isNotBlank() && nombreState.startsWith(empaqueState))) {
                                if (cNum > 0) "$nuevoEmp x ${formatearCantidadPresentacion(cNum)}" else nuevoEmp
                            } else nombreState
                            nombreState = autoNombre
                            onUpdate(nombreState, empaqueState, cNum, unidadState, pNum)
                        },
                        habilitado = editable,
                        modifier = Modifier.weight(1f)
                    )
                    CampoConEtiqueta(
                        etiqueta = "Contenido físico",
                        valor = cantStr,
                        onValorChange = {
                            val limpio = filtrarCantidadFisica(it)
                            cantStr = limpio
                            val c = limpio.toDoubleOrNull() ?: 0.0
                            val autoNombre = if (nombreState.isBlank() || nombreState.startsWith("Fracción") || (empaqueState.isNotBlank() && nombreState.startsWith(empaqueState))) {
                                if (c > 0) "$empaqueState x ${formatearCantidadPresentacion(c)}" else empaqueState
                            } else nombreState
                            nombreState = autoNombre
                            onUpdate(nombreState, empaqueState, c, unidadState, pNum)
                        },
                        marcador = "Ej: 10",
                        teclado = KeyboardType.Decimal,
                        habilitado = editable,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SelectorUnidadCampoApple(
                        etiqueta = "Unidad de medida",
                        unidadSeleccionada = unidadState,
                        empaqueActual = empaqueState,
                        onUnidadSeleccionada = { nuevaUnidad ->
                            unidadState = nuevaUnidad
                            onUpdate(nombreState, empaqueState, cNum, unidadState, pNum)
                        },
                        habilitado = editable,
                        modifier = Modifier.weight(1f)
                    )
                    CampoConEtiqueta(
                        etiqueta = "Nombre comercial",
                        valor = nombreState,
                        onValorChange = {
                            nombreState = it
                            onUpdate(nombreState, empaqueState, cNum, unidadState, pNum)
                        },
                        marcador = "Ej: Blíster x 10",
                        habilitado = editable,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TituloGrupoTarjeta("Precio de venta al público")
            CampoInsetApple(
                valor = precioStr,
                onValorChange = {
                    // El precio se escribe con dos decimales exactos: lo que se ve en
                    // el campo es EXACTAMENTE lo que se guarda (antes se podía
                    // escribir 12.999 y el servidor grababa 13.00 sin avisar).
                    val limpio = filtrarPrecioMoneda(it)
                    precioStr = limpio
                    onUpdate(nombreState, empaqueState, cNum, unidadState, limpio.toDoubleOrNull() ?: 0.0)
                },
                placeholder = "0.00",
                prefijo = MonedaHelper.simboloMoneda(),
                teclado = KeyboardType.Decimal,
                habilitado = editable,
                estiloTexto = EstiloApple.cuerpo.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp
                ),
                alto = 58.dp
            )
            NotaGrupo("Es el precio que verá el cliente en el mostrador.")
        }
    }
}

/**
 * Ficha de solo lectura del envase maestro: qué es y por qué no se cambia.
 *
 * @param empaque Envase maestro registrado.
 * @param contenido Contenido físico del envase.
 * @param unidad Unidad de medida que se dispensa.
 */
@Composable
private fun TarjetaEspecificacionMaestra(
    empaque: String,
    contenido: String,
    unidad: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Especificación maestra del envase",
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Fijo por ficha maestra",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextTertiary
                )
            }

            LineaFina()

            FilaDatoFijo("Envase maestro", if (empaque.isNotBlank()) "${obtenerIconoEmpaque(empaque)} $empaque" else empaque)
            LineaFina()
            FilaDatoFijo("Contenido físico", contenido)
            LineaFina()
            FilaDatoFijo("Unidad dispensada", if (unidad.isNotBlank()) "${obtenerIconoUnidad(unidad)} $unidad" else unidad)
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

/**
 * Fila etiqueta → valor de un dato que no se puede editar.
 *
 * @param etiqueta Nombre del dato.
 * @param valor Valor mostrado.
 */
@Composable
private fun FilaDatoFijo(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno,
            color = FDColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Campo de texto con etiqueta, usando el "inset" de iOS.
 *
 * @param etiqueta Nombre del campo.
 * @param valor Texto actual.
 * @param onValorChange Aviso con el texto nuevo.
 * @param marcador Texto de ayuda cuando está vacío.
 * @param teclado Tipo de teclado.
 * @param habilitado false si el campo es de solo lectura.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun CampoConEtiqueta(
    etiqueta: String,
    valor: String,
    onValorChange: (String) -> Unit,
    marcador: String,
    modifier: Modifier = Modifier,
    teclado: KeyboardType = KeyboardType.Text,
    habilitado: Boolean = true
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        CampoInsetApple(
            valor = valor,
            onValorChange = onValorChange,
            placeholder = marcador,
            teclado = teclado,
            habilitado = habilitado
        )
    }
}


